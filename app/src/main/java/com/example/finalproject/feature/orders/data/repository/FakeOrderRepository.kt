package com.example.finalproject.feature.orders.data.repository

import com.example.finalproject.data.model.Order
import com.example.finalproject.data.model.SampleOrders
import com.example.finalproject.feature.orders.data.OrderRepository
import kotlinx.coroutines.delay

class FakeOrderRepository : OrderRepository {
    override suspend fun getOrders(): Result<List<Order>> {
        delay(1000)
        return Result.success(SampleOrders.sampleList)
    }
}