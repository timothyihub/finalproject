package com.example.finalproject.feature.orders.data.repository

import com.example.finalproject.feature.orders.model.Order
import com.example.finalproject.feature.orders.model.OrderActivityLog
import com.example.finalproject.feature.orders.model.PickingRequest
import com.example.finalproject.feature.orders.model.UndoPickingRequest

interface OrderRepository {
    suspend fun getOrders(): Result<List<Order>>
    suspend fun getOrder(orderId: String): Result<Order>
    suspend fun confirmPicking(request: PickingRequest): Result<Order>
    suspend fun undoPicking(request: UndoPickingRequest): Result<Order>
    suspend fun getOrderActivityLog(orderId: String): Result<List<OrderActivityLog>>
    suspend fun getActivities(): Result<List<OrderActivityLog>>
}