package com.example.finalproject.core.helper

import org.json.JSONObject
import retrofit2.Response

fun Response<*>.parseErrorMessage(fallback: String = "Request failed (${code()})"): String {
    val raw = errorBody()?.string() ?: return fallback
    return try {
        JSONObject(raw).optString("message").ifBlank { fallback }
    } catch (_: Exception) {
        fallback
    }
}

fun <T> Throwable.toFailureResult(): Result<T> {
    val msg = when (this) {
        is java.net.SocketTimeoutException -> "Request timed out. Please try again."
        is java.io.IOException -> "Cannot connect to server. Check your connection."
        else -> message ?: "An unexpected error occurred."
    }
    return Result.failure(Exception(msg))
}


