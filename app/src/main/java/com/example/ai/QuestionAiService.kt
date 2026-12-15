package com.example.ai

import com.example.model.DifficultyLevel
import com.example.model.NeetSubject
import com.example.model.PracticeQuestion
import com.example.model.ResourceChunk
import com.example.repository.StudentDataRepository
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException

/**
 * Dedicated AI Question Generation, Explanation, and Optional Insights Service.
 * Supports:
 * 1. Syllabus-aligned NEET UG MCQ generation in controlled batches.
 * 2. Resource-grounded MCQ generation retrieving ONLY relevant indexed chunks from Shared Study Resources.
 * 3. Deep conceptual explanations for any NEET question.
 * 4. Optional on-demand performance insights.
 */
class QuestionAiService(
    private val studentDataRepository: StudentDataRepository
) {
    private val questionBatchSchema = Schema.obj(
        properties = mapOf(
            "insufficientSourceInfo" to Schema.boolean("True ONLY if resource-grounded mode lacks enough text to form accurate questions"),
            "notice" to Schema.string("Short note to student if source text was partial or insufficient"),
            "questions" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "questionText" to Schema.string("Clear, unambiguous NEET UG objective MCQ stem"),
                        "options" to Schema.array(
                            items = Schema.string(),
                            description = "Exactly 4 distinct plausible options"
                        ),
                        "correctOptionIndex" to Schema.integer("0-based index (0, 1, 2, or 3) of the single correct answer"),
                        "explanation" to Schema.string("Step-by-step scientifically verified explanation with formulas/units or NCERT concept"),
                        "subject" to Schema.enumeration(listOf("Physics", "Chemistry", "Biology")),
                        "chapter" to Schema.string("Chapter name"),
                        "topic" to Schema.string("Specific topic name"),
                        "difficulty" to Schema.enumeration(listOf("EASY", "MEDIUM", "HARD")),
                        "sourceResourceTitle" to Schema.string("Title of shared study resource if source-grounded, else empty"),
                        "sourcePageNumber" to Schema.integer("Page number from resource chunk if source-grounded, else 0"),
                        "sourceExcerpt" to Schema.string("Brief reference phrase from chunk if source-grounded, else empty")
                    ),
                    optionalProperties = listOf("sourceResourceTitle", "sourcePageNumber", "sourceExcerpt")
                )
            )
        ),
        optionalProperties = listOf("notice")
    )

    private fun mcqConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = questionBatchSchema
        maxOutputTokens = 8192
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val mcqSystemPrompt = content {
        text(
            "You are a senior NEET UG academic examiner for Physics, Chemistry, and Biology. " +
                "Ensure 100% scientific accuracy: verify numerical calculations, SI units, and formulas for Physics; " +
                "verify balanced reactions, formulas, and IUPAC nomenclature for Chemistry; verify NCERT Biology terminology. " +
                "Every MCQ must have 4 distinct options and a non-contradictory answer key. " +
                "NEVER fabricate or label generated questions as official NEET PYQs. " +
                "When resource chunks are provided, ground every question strictly in those chunks and cite resourceTitle and pageNumber. " +
                "If the provided chunks lack sufficient information, set insufficientSourceInfo=true and explain clearly."
        )
    }

    private val primaryMcqModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = AiModelConfig.PRIMARY_MODEL_ID,
            generationConfig = mcqConfig(AiModelConfig.PRIMARY_THINKING_LEVEL),
            systemInstruction = mcqSystemPrompt
        )
    }

    private val fallbackMcqModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = AiModelConfig.FALLBACK_MODEL_ID,
            generationConfig = mcqConfig(AiModelConfig.FALLBACK_THINKING_LEVEL),
            systemInstruction = mcqSystemPrompt
        )
    }

    private fun textConfig(level: ThinkingLevel) = generationConfig {
        maxOutputTokens = 2048
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryTextModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = AiModelConfig.PRIMARY_MODEL_ID,
            generationConfig = textConfig(AiModelConfig.PRIMARY_THINKING_LEVEL)
        )
    }

    private val fallbackTextModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = AiModelConfig.FALLBACK_MODEL_ID,
            generationConfig = textConfig(AiModelConfig.FALLBACK_THINKING_LEVEL)
        )
    }

    suspend fun generateQuestions(
        subject: NeetSubject?,
        chapter: String,
        topic: String,
        difficulty: DifficultyLevel,
        count: Int,
        sourceResourceId: String = "",
        retrievedChunks: List<ResourceChunk> = emptyList(),
        forceRefresh: Boolean = false,
        onProgress: (String) -> Unit = {}
    ): Result<ValidatedQuestionBatch> {
        val boundedCount = count.coerceIn(3, 15)
        val sourceGrounded = sourceResourceId.isNotBlank()
        val subjectKey = subject?.name ?: "MIXED_PCB"
        val subjectLabel = subject?.displayName ?: "Mixed (Physics, Chemistry, Biology)"

        if (sourceGrounded && retrievedChunks.isEmpty()) {
            return Result.success(
                ValidatedQuestionBatch(
                    insufficientSourceInfo = true,
                    notice = "The selected study resource has no extracted text chunks available for this chapter yet. Please select another resource with extracted text or switch to Syllabus mode.",
                    questions = emptyList()
                )
            )
        }

        val cacheKey = "${subjectKey}_${chapter.lowercase().take(40)}_${topic.lowercase().take(30)}_${difficulty.name}_${boundedCount}_${sourceResourceId}"
            .replace(Regex("[^a-zA-Z0-9_]"), "_")

        if (!forceRefresh) {
            val cached = studentDataRepository.getCachedQuestionSet(cacheKey)
            if (!cached.isNullOrEmpty()) {
                studentDataRepository.logAiUsage(
                    feature = if (sourceGrounded) "RESOURCE_QUESTION_GEN" else "QUESTION_GEN",
                    modelId = "LOCAL_ROOM_CACHE",
                    estimatedInputTokens = 0,
                    estimatedOutputTokens = 0,
                    latencyMs = 5L,
                    status = "CACHE_HIT"
                )
                return Result.success(
                    ValidatedQuestionBatch(
                        insufficientSourceInfo = false,
                        notice = "Loaded cached question set instantly.",
                        questions = cached
                    )
                )
            }
        }

        val prompt = buildString {
            appendLine("Generate $boundedCount NEET UG single-choice MCQs.")
            if (subject != null) {
                appendLine("Subject: ${subject.displayName}")
            } else {
                appendLine("Subject: Balanced mix of Physics, Chemistry, and Biology (distribute questions across all 3 NEET UG subjects and label each question's subject accurately).")
            }
            appendLine("Chapter: $chapter")
            if (topic.isNotBlank()) appendLine("Topic: $topic")
            appendLine("Difficulty: ${difficulty.name}")
            if (sourceGrounded) {
                appendLine("MODE: STRICTLY RESOURCE-GROUNDED. Use ONLY the excerpts below and cite sourceResourceTitle and sourcePageNumber.")
                retrievedChunks.take(5).forEach { chunk ->
                    appendLine("[Resource: ${chunk.resourceTitle} | Page ${chunk.pageNumber}]")
                    appendLine(chunk.content.take(1500))
                }
            } else {
                appendLine("MODE: NEET UG syllabus-aligned conceptual and numerical MCQs.")
            }
        }

        val featureName = if (sourceGrounded) "RESOURCE_QUESTION_GEN" else "QUESTION_GEN"
        val estIn = AiModelConfig.estimateTokens(prompt)
        val started = System.currentTimeMillis()

        return try {
            onProgress("Generating $boundedCount ${difficulty.label} NEET MCQs...")
            val outcome = AiModelConfig.runWithFallback(primaryMcqModel, fallbackMcqModel) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                    }
                }
                buffer.toString()
            }

            if (outcome.data.isBlank()) {
                studentDataRepository.logAiUsage(featureName, outcome.modelUsed, estIn, 0, outcome.latencyMs, "FAILED", "EMPTY_RESPONSE")
                return Result.failure(IllegalStateException("AI returned an empty question response."))
            }

            onProgress("Validating options and answer keys...")
            val validated = AiResponseValidator.parseAndValidateQuestions(
                rawJson = outcome.data,
                requestedSubject = subject?.displayName ?: "Biology",
                requestedChapter = chapter,
                requestedTopic = topic,
                requestedDifficulty = difficulty.name,
                sourceGrounded = sourceGrounded
            )

            val estOut = AiModelConfig.estimateTokens(outcome.data)
            studentDataRepository.logAiUsage(
                feature = featureName,
                modelId = outcome.modelUsed,
                estimatedInputTokens = estIn,
                estimatedOutputTokens = estOut,
                latencyMs = outcome.latencyMs,
                status = if (validated.isSuccess) "SUCCESS" else "FAILED",
                errorCategory = if (validated.isSuccess) "" else "VALIDATION_ERROR"
            )

            validated.getOrNull()?.let { batch ->
                if (batch.questions.isNotEmpty()) {
                    studentDataRepository.cacheQuestionSet(
                        cacheKey = cacheKey,
                        subject = subjectLabel,
                        chapter = chapter,
                        topic = topic,
                        difficulty = difficulty.name,
                        sourceResourceId = sourceResourceId,
                        questions = batch.questions
                    )
                }
            }
            validated
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val status = if (AiModelConfig.isQuotaError(e)) "QUOTA_EXCEEDED" else "FAILED"
            studentDataRepository.logAiUsage(
                feature = featureName,
                modelId = AiModelConfig.PRIMARY_MODEL_ID,
                estimatedInputTokens = estIn,
                estimatedOutputTokens = 0,
                latencyMs = System.currentTimeMillis() - started,
                status = status,
                errorCategory = e.javaClass.simpleName
            )
            Result.failure(IllegalStateException(AiModelConfig.userFriendlyAiError(e), e))
        }
    }

    suspend fun generateDeepExplanation(question: PracticeQuestion): Result<String> {
        val prompt = buildString {
            appendLine("Provide a clear, concise NEET UG conceptual explanation for this question:")
            appendLine("Subject: ${question.subject} | Chapter: ${question.chapter}")
            appendLine("Q: ${question.questionText}")
            question.options.forEachIndexed { idx, opt ->
                appendLine("${'A' + idx}) $opt")
            }
            appendLine("Correct Answer: ${'A' + question.correctOptionIndex}")
            appendLine("Explain why the correct option is right, why common distractors are wrong, and give 1 quick memory tip or formula.")
        }
        val estIn = AiModelConfig.estimateTokens(prompt)
        val started = System.currentTimeMillis()
        return try {
            val outcome = AiModelConfig.runWithFallback(primaryTextModel, fallbackTextModel) { model ->
                val sb = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    sb.append(chunk.text.orEmpty())
                }
                sb.toString().trim()
            }
            studentDataRepository.logAiUsage(
                feature = "EXPLANATION",
                modelId = outcome.modelUsed,
                estimatedInputTokens = estIn,
                estimatedOutputTokens = AiModelConfig.estimateTokens(outcome.data),
                latencyMs = outcome.latencyMs,
                status = if (outcome.data.isNotBlank()) "SUCCESS" else "FAILED"
            )
            if (outcome.data.isBlank()) Result.failure(IllegalStateException("Empty explanation received."))
            else Result.success(outcome.data)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val status = if (AiModelConfig.isQuotaError(e)) "QUOTA_EXCEEDED" else "FAILED"
            studentDataRepository.logAiUsage("EXPLANATION", AiModelConfig.PRIMARY_MODEL_ID, estIn, 0, System.currentTimeMillis() - started, status, e.javaClass.simpleName)
            Result.failure(IllegalStateException(AiModelConfig.userFriendlyAiError(e), e))
        }
    }

    suspend fun generatePerformanceInsights(analyticsSummary: String): Result<String> {
        val prompt = buildString {
            appendLine("You are a NEET UG academic mentor. Based strictly on this verified student performance data, give 4 concise, actionable study recommendations focusing on Physics, Chemistry, and Biology:")
            appendLine(analyticsSummary)
            appendLine("Do not invent statistics that are not provided. Keep response under 220 words.")
        }
        val estIn = AiModelConfig.estimateTokens(prompt)
        val started = System.currentTimeMillis()
        return try {
            val outcome = AiModelConfig.runWithFallback(primaryTextModel, fallbackTextModel) { model ->
                val sb = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    sb.append(chunk.text.orEmpty())
                }
                sb.toString().trim()
            }
            studentDataRepository.logAiUsage(
                feature = "INSIGHTS",
                modelId = outcome.modelUsed,
                estimatedInputTokens = estIn,
                estimatedOutputTokens = AiModelConfig.estimateTokens(outcome.data),
                latencyMs = outcome.latencyMs,
                status = if (outcome.data.isNotBlank()) "SUCCESS" else "FAILED"
            )
            if (outcome.data.isBlank()) Result.failure(IllegalStateException("Empty insights received."))
            else Result.success(outcome.data)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val status = if (AiModelConfig.isQuotaError(e)) "QUOTA_EXCEEDED" else "FAILED"
            studentDataRepository.logAiUsage("INSIGHTS", AiModelConfig.PRIMARY_MODEL_ID, estIn, 0, System.currentTimeMillis() - started, status, e.javaClass.simpleName)
            Result.failure(IllegalStateException(AiModelConfig.userFriendlyAiError(e), e))
        }
    }
}
