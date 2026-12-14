package com.example.finalproject.feature.orders.data.repository

import com.example.finalproject.feature.orders.model.Order
import com.example.finalproject.feature.orders.model.PickingRequest

interface OrderRepository {
    suspend fun getOrders(): Result<List<Order>>
    suspend fun getOrder(orderId: String): Result<Order>
    suspend fun confirmPicking(request: PickingRequest): Result<Order>
}