package com.example.finalproject.feature.orders.data.repository

import com.example.finalproject.core.helper.parseErrorMessage
import com.example.finalproject.core.helper.toFailureResult
import com.example.finalproject.feature.orders.data.OrderApiService
import com.example.finalproject.feature.orders.data.mapper.toDomain
import com.example.finalproject.feature.orders.model.Order
import com.example.finalproject.feature.orders.model.PickingRequest

class RemoteOrderRepository(
    private val apiService: OrderApiService
) : OrderRepository {

    override suspend fun getOrders(): Result<List<Order>> {
        return try {
            val response = apiService.getOrders()
            if (response.isSuccessful && response.body() != null) {
                Result.success(response.body()!!.map { it.toDomain() })
            } else {
                Result.failure(Exception(response.parseErrorMessage("Failed to load orders")))
            }
        } catch (e: Exception) {
            e.toFailureResult()
        }
    }

    override suspend fun getOrder(orderId: String): Result<Order> {
        return try {
            val response = apiService.getOrder(orderId)
            if (response.isSuccessful && response.body() != null) {
                Result.success(response.body()!!.toDomain())
            } else {
                Result.failure(Exception(response.parseErrorMessage("Failed to load order details")))
            }
        } catch (e: Exception) {
            e.toFailureResult()
        }
    }

    // Placeholder until Day 10
    override suspend fun confirmPicking(request: PickingRequest): Result<Order> {
        return Result.failure(NotImplementedError("Picking endpoint comes in Day 10"))
    }
}
