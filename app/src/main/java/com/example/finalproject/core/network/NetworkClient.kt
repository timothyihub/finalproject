package com.example.finalproject.core.network

import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.ResponseBody.Companion.toResponseBody
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit

class NetworkClient(tokenManager: TokenManager) {

    private val BASE_URL = "http://localhost:3000/"

    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
    }

    private val loggingInterceptor = HttpLoggingInterceptor().apply {
        level = HttpLoggingInterceptor.Level.BODY
    }

    private val okHttpClient = OkHttpClient.Builder()
        .addInterceptor(AuthInterceptor(tokenManager))
        .addInterceptor(loggingInterceptor)
        // tc-07
//        .addInterceptor { chain ->
//            if (chain.request().method == "POST") {
//                Thread.sleep(3000) // Simulates 3s mobile network latency
//            }
//            chain.proceed(chain.request())
//        }
        //tc-08
//        .addInterceptor { chain ->
//            val request = chain.request()
//            if (request.url.encodedPath.contains("/orders")) {
//                okhttp3.Response.Builder()
//                    .request(request)
//                    .protocol(okhttp3.Protocol.HTTP_1_1)
//                    .code(401)
//                    .message("Unauthorized")
//                    .body("""{"message":"Token expired"}""".toResponseBody("application/json".toMediaType()))
//                    .build()
//            } else {
//                chain.proceed(request)
//            }
//        }

        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    val retrofit: Retrofit by lazy {
        val contentType = "application/json".toMediaType()
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(json.asConverterFactory(contentType))
            .build()
    }

    fun <T> createService(serviceClass: Class<T>): T {
        return retrofit.create(serviceClass)
    }

}
