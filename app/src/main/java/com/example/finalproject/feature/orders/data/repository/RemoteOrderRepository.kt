package com.example.finalproject.feature.orders.data.repository

import com.example.finalproject.core.helper.toFailureResult
import com.example.finalproject.core.helper.toHttpException
import com.example.finalproject.feature.orders.data.OrderApiService
import com.example.finalproject.feature.orders.data.dto.PickingRequestDto
import com.example.finalproject.feature.orders.data.dto.UndoPickRequestDto
import com.example.finalproject.feature.orders.data.mapper.toDomain
import com.example.finalproject.feature.orders.model.Order
import com.example.finalproject.feature.orders.model.OrderActivityLog
import com.example.finalproject.feature.orders.model.PickingRequest
import com.example.finalproject.feature.orders.model.UndoPickingRequest
import kotlinx.coroutines.CancellationException

class RemoteOrderRepository(
    private val apiService: OrderApiService
) : OrderRepository {

    override suspend fun getOrders(): Result<List<Order>> {
        return try {
            val response = apiService.getOrders()
            if (response.isSuccessful && response.body() != null) {
                Result.success(response.body()!!.map { it.toDomain() })
            } else {
                Result.failure(response.toHttpException("Failed to load orders"))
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
                Result.failure(response.toHttpException("Failed to load order details"))
            }
        } catch (e: Exception) {
            e.toFailureResult()
        }
    }

    override suspend fun confirmPicking(request: PickingRequest): Result<Order> {
        return try {
            val dto = PickingRequestDto(
                requestId = request.requestId,
                orderId = request.orderId,
                orderLineId = request.orderLineId,
                pickedQuantity = request.pickedQuantity
            )
            val response = apiService.confirmPicking(
                orderId = request.orderId,
                request = dto
            )
            if (response.isSuccessful && response.body() != null) {
                Result.success(response.body()!!.toDomain())
            } else {
                Result.failure(response.toHttpException("Failed to confirm pick"))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            e.toFailureResult()
        }
    }

    override suspend fun undoPicking(request: UndoPickingRequest): Result<Order> {
        return try {
            val dto = UndoPickRequestDto(
                requestId = request.requestId,
                orderId = request.orderId,
                orderLineId = request.orderLineId,
            )
            val response = apiService.undoPicking(
                orderId = request.orderId,
                request = dto
            )
            if (response.isSuccessful && response.body() != null) {
                Result.success(response.body()!!.toDomain())
            } else {
                Result.failure(response.toHttpException("Failed to undo pick"))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            e.toFailureResult()
        }
    }

    override suspend fun getOrderActivityLog(orderId: String): Result<List<OrderActivityLog>> {
        return try {
            val response = apiService.getOrderActivityLog(orderId)
            val body = response.body()
            if (response.isSuccessful && body != null) {
                Result.success(body.map { it.toDomain() })
            } else {
                Result.failure(response.toHttpException("Failed to load order activity log"))
            }
        } catch (e: Exception) {
            e.toFailureResult()
        }
    }

    override suspend fun getActivities(): Result<List<OrderActivityLog>> {
        return try {
            val response = apiService.getActivities()
            val body = response.body()
            if (response.isSuccessful && body != null) {
                Result.success(body.map { it.toDomain() })
            } else {
                Result.failure(response.toHttpException("Failed to load activity logs "))
            }
        } catch (e: Exception) {
            e.toFailureResult()
        }
    }
}
