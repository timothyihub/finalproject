package com.example.finalproject.feature.orders.data

import com.example.finalproject.feature.orders.data.dto.OrderDto
import retrofit2.Response
import retrofit2.http.GET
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
}
