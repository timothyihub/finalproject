package com.example.finalproject.data.repository

import kotlinx.coroutines.delay

//class FakeAuthRepository : AuthRepository {
//    override suspend fun login(email: String, password: String): Result<Unit> {
//        delay(800L)
//
//        return if (password == "wrongpass") {
//            Result.failure(IllegalArgumentException("Invalid email or password"))
//        } else {
//            Result.success(Unit)
//        }
//    }
//}