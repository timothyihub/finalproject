package com.example.finalproject.feature.orders.data

import com.example.finalproject.feature.orders.data.dto.OrderDto
import com.example.finalproject.feature.orders.data.dto.PickingRequestDto
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

interface OrderApiService {

    @GET("api/orders")
    suspend fun getOrders(
        @Query("status") status: String? = null
    ): Response<List<OrderDto>>

    @GET("api/orders/{id}")
    suspend fun getOrder(
        @Path("id") orderId: String
    ): Response<OrderDto>

    @POST("api/orders/{id}/picks")
    suspend fun confirmPicking(
        @Path("id") orderId: String,
        @Body request: PickingRequestDto
    ): Response<OrderDto>
}
