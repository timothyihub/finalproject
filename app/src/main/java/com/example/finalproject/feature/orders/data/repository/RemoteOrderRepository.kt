package com.example.finalproject.feature.orders.data.repository

import com.example.finalproject.core.helper.toFailureResult
import com.example.finalproject.core.helper.toHttpException
import com.example.finalproject.feature.orders.data.OrderApiService
import com.example.finalproject.feature.orders.data.dto.PickingRequestDto
import com.example.finalproject.feature.orders.data.mapper.toDomain
import com.example.finalproject.feature.orders.model.Order
import com.example.finalproject.feature.orders.model.PickingRequest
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
                Result.failure(Exception(response.toHttpException("Failed to load orders")))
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
                Result.failure(Exception(response.toHttpException("Failed to load order details")))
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
                Result.failure(Exception(response.toHttpException("Failed to confirm pick")))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            e.toFailureResult()
        }
    }

}
