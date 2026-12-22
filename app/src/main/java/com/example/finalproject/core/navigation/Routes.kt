package com.example.finalproject.core.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

@Serializable
data object Login : NavKey

@Serializable
data object OrderList : NavKey

@Serializable
data class OrderDetail(val orderId: String) : NavKey

@Serializable
data class OrderPicking(val orderId: String) : NavKey

@Serializable
data class OrderActivityLog(val orderId: String) : NavKey