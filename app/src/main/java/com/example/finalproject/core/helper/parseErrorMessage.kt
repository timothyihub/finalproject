package com.example.finalproject.core.helper

import org.json.JSONObject
import retrofit2.Response
import java.io.IOException
import java.net.SocketTimeoutException

sealed class AppException(message: String) : Exception(message) {
    class HttpError(val code: Int, message: String) : AppException(message)
    class NetworkError(message: String) : AppException(message)
}

fun Response<*>.toHttpException(fallback: String = "Request failed (${code()})"): AppException.HttpError {
    val serverMessage = try {
        val raw = errorBody()?.string()
        if (!raw.isNullOrBlank()) {
            JSONObject(raw).optString("message").ifBlank { null }
                ?: JSONObject(raw).optString("error").ifBlank { null }
        } else null
    } catch (_: Exception) {
        null
    }

    val friendlyMessage = when (code()) {
        401 -> serverMessage ?: "Session expired. Please log in again."
        403 -> serverMessage ?: "Access denied (403). You lack permission for this action."
        409 -> serverMessage
            ?: "Conflict (409). Quantities changed or request conflicted—order refreshed."

        in 500..599 -> "Server error (${code()}). Please try again shortly."
        else -> serverMessage ?: fallback
    }

    return AppException.HttpError(code = code(), message = friendlyMessage)
}

fun <T> Throwable.toFailureResult(): Result<T> {
    val appException = when (this) {
        is AppException -> this
        is SocketTimeoutException -> AppException.NetworkError("Request timed out. Checking server state before retry.")
        is IOException -> AppException.NetworkError("Connection lost. Check your network and try again.")
        else -> AppException.NetworkError(message ?: "An unexpected error occurred.")
    }
    return Result.failure(appException)
}
