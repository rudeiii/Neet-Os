package com.example.firebase

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import org.json.JSONArray
import org.json.JSONObject

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write")
}

fun handleFirestoreError(
    exception: Throwable,
    operationType: OperationType,
    path: String?
): String {
    val causes = generateSequence(exception) { it.cause }
    val rootError = causes.firstOrNull { it is FirebaseFirestoreException }
        ?: causes.firstOrNull { it !is CancellationException }
        ?: exception

    val currentUser = try {
        Firebase.auth.currentUser
    } catch (_: Exception) {
        null
    }

    val providerInfoList = currentUser?.providerData?.map { provider ->
        JSONObject().apply {
            put("providerId", provider.providerId)
            put("email", provider.email)
        }
    } ?: emptyList()

    val authInfoJson = JSONObject().apply {
        put("userId", currentUser?.uid)
        put("email", currentUser?.email)
        put("emailVerified", currentUser?.isEmailVerified)
        put("tenantId", currentUser?.tenantId)
        put("providerInfo", JSONArray(providerInfoList))
    }

    val errorInfoJson = JSONObject().apply {
        put("error", rootError.message ?: rootError.toString())
        put("operationType", operationType.value)
        put("path", path)
        put("authInfo", authInfoJson)
    }

    val jsonString = errorInfoJson.toString()
    Log.e("FirestoreError", "Firestore Error: $jsonString")
    return jsonString
}

fun friendlyErrorMessage(error: Throwable, fallback: String): String {
    val rootError = generateSequence(error) { it.cause }
        .filterIsInstance<FirebaseFirestoreException>()
        .firstOrNull()
    val codeLabel = rootError?.code?.name
    val rawMessage = (rootError?.message ?: error.localizedMessage ?: error.message).orEmpty().trim()
    val msg = rawMessage.lowercase()

    return when {
        "app check" in msg || "app attestation" in msg || "403" in msg ->
            "Firebase App Check failed ($rawMessage). Register this debug device's App Check debug token in Firebase Console → App Check → Manage debug tokens."
        rootError?.code == FirebaseFirestoreException.Code.UNAUTHENTICATED || "unauthenticated" in msg ->
            "Firebase Auth session rejected ([UNAUTHENTICATED]). Sign out and sign in with Google again."
        rootError?.code == FirebaseFirestoreException.Code.NOT_FOUND ->
            "Firestore database or document not found ([NOT_FOUND]): ${rawMessage.take(160)}"
        rootError?.code == FirebaseFirestoreException.Code.FAILED_PRECONDITION ->
            "Firestore precondition failed ([FAILED_PRECONDITION]): ${rawMessage.take(160)}"
        rootError?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED || "permission_denied" in msg || "permission denied" in msg ->
            "Firestore permission denied ([PERMISSION_DENIED]): ${rawMessage.take(160).ifBlank { "Check sign-in status, App Check, and firestore.rules." }}"
        rootError?.code == FirebaseFirestoreException.Code.RESOURCE_EXHAUSTED || "quota" in msg || "resource_exhausted" in msg ->
            "Daily free-tier quota reached ([RESOURCE_EXHAUSTED]). Your saved local data remains available offline."
        rootError?.code == FirebaseFirestoreException.Code.UNAVAILABLE || "unavailable" in msg || "network" in msg || "unable to resolve host" in msg ->
            "Cannot reach Firebase ([UNAVAILABLE]). Check internet connection; offline cache remains available."
        codeLabel != null ->
            "Firestore error [$codeLabel]: ${rawMessage.take(160).ifBlank { fallback }}"
        rawMessage.isNotBlank() ->
            "$fallback (${rawMessage.take(160)})"
        else -> fallback
    }
}
