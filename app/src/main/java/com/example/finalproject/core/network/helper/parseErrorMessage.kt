package com.example.finalproject.core.network.helper

import retrofit2.Response

fun Response<*>.parseErrorMessage(fallback: String = "Request failed (${code()})"): String {
    val raw = errorBody()?.string() ?: return fallback
    return try {
        org.json.JSONObject(raw).optString("message").ifBlank { fallback }
    } catch (_: Exception) {
        fallback
    }
}
