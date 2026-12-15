package com.example.ai

import android.util.Log
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout

object AiModelConfig {
    // Centralized model configuration — free-tier compatible Gemini models only.
    const val PRIMARY_MODEL_ID = "gemini-4-hydrogen"
    val PRIMARY_THINKING_LEVEL = ThinkingLevel.LOW

    const val FALLBACK_MODEL_ID = "gemini-3.5-flash-lite"
    val FALLBACK_THINKING_LEVEL = ThinkingLevel.MINIMAL

    const val PRIMARY_TIMEOUT_MS = 25_000L
    const val FALLBACK_TIMEOUT_MS = 35_000L

    private const val TAG = "AiModelConfig"

    private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
    private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
    private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
        "unavailable",
        "overloaded",
        "high demand",
        "resource exhausted",
        "resource_exhausted",
        "quota",
        "rate limit",
        "too many requests",
        "deadline exceeded"
    )

    fun estimateTokens(text: String): Int =
        if (text.isBlank()) 0 else (text.length / 4).coerceAtLeast(1)

    fun isQuotaError(e: Throwable): Boolean {
        if (e is QuotaExceededException) return true
        val msg = e.message.orEmpty().lowercase()
        return "quota" in msg || "resource_exhausted" in msg || "resource exhausted" in msg || "429" in msg
    }

    fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in msg }
        }
        return false
    }

    fun userFriendlyAiError(e: Throwable): String {
        val msg = e.message.orEmpty().lowercase()
        return when {
            e is TimeoutCancellationException ->
                "AI response timed out. Your saved schedules, cached questions, and offline progress remain intact. Please try again shortly."
            isQuotaError(e) ->
                "Free-tier AI quota is currently exhausted. Saved schedules, cached practice sets, syllabus, and focus timer remain fully available."
            "app check" in msg || "403" in msg ->
                "App Check attestation failed (HTTP 403). Please relaunch the app or verify Firebase App Check configuration."
            "unable to resolve host" in msg || "network" in msg || "offline" in msg ->
                "No internet connection. AI generation requires network access, while saved schedules and cached features work offline."
            else ->
                e.localizedMessage?.take(180) ?: "AI generation could not be completed. Please try again."
        }
    }

    data class AiCallOutcome<T>(
        val data: T,
        val modelUsed: String,
        val latencyMs: Long
    )

    suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): AiCallOutcome<T> {
        val started = System.currentTimeMillis()
        try {
            val result = withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
            return AiCallOutcome(result, PRIMARY_MODEL_ID, System.currentTimeMillis() - started)
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back to $FALLBACK_MODEL_ID")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error (${e.javaClass.simpleName}); falling back to $FALLBACK_MODEL_ID")
        }

        val fallbackStart = System.currentTimeMillis()
        val result = withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
        return AiCallOutcome(result, FALLBACK_MODEL_ID, System.currentTimeMillis() - fallbackStart)
    }
}
