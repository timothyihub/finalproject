//package com.example.finalproject.feature.orders.data.repository
//
//import com.example.finalproject.feature.orders.model.Order
//import com.example.finalproject.feature.orders.model.OrderStatus
//import com.example.finalproject.feature.orders.model.SampleOrders
//import com.example.finalproject.feature.orders.model.PickingRequest
//import kotlinx.coroutines.delay
//
//class FakeOrderRepository : OrderRepository {
//    private val orders = SampleOrders.sampleList.toMutableList()
//    private val processedRequestIds = mutableSetOf<String>()
//
//    override suspend fun getOrders(): Result<List<Order>> {
//        delay(1000)
//        return Result.success(SampleOrders.sampleList)
//    }
//
//    override suspend fun getOrder(orderId: String): Result<Order> {
//        delay(1000)
//        return SampleOrders.sampleList.find { it.id == orderId }
//            ?.let { Result.success(it) }
//            ?: Result.failure(NoSuchElementException("Order $orderId not found"))
//    }
//
//    override suspend fun confirmPicking(request: PickingRequest): Result<Order> {
//        delay(300)
//
//        val orderIndex = orders.indexOfFirst { it.id == request.orderId }
//        if (orderIndex == -1) {
//            return Result.failure(Exception("Order #${request.orderId} not found"))
//        }
//
//        val currentOrder = orders[orderIndex]
//
//        if (processedRequestIds.contains(request.requestId)) {
//            return Result.success(currentOrder)
//        }
//
//        val targetLine = currentOrder.lines.find { it.id == request.orderLineId }
//            ?: return Result.failure(Exception("Order line #${request.orderLineId} not found"))
//
//        if (request.pickedQuantity <= 0 || request.pickedQuantity > targetLine.remainingQuantity) {
//            return Result.failure(
//                Exception("Invalid quantity: ${request.pickedQuantity} (remaining: ${targetLine.remainingQuantity})")
//            )
//        }
//
//        val updatedLines = currentOrder.lines.map { line ->
//            if (line.id == request.orderLineId) {
//                line.copy(pickedQuantity = line.pickedQuantity + request.pickedQuantity)
//            } else {
//                line
//            }
//        }
//
//        val updatedStatus = when {
//            updatedLines.all { it.isCompleted } -> OrderStatus.COMPLETED
//            updatedLines.any { it.pickedQuantity > 0 } -> OrderStatus.PICKING
//            else -> OrderStatus.PENDING
//        }
//
//        val updatedOrder = currentOrder.copy(
//            lines = updatedLines,
//            status = updatedStatus
//        )
//
//        orders[orderIndex] = updatedOrder
//        processedRequestIds.add(request.requestId)
//
//        return Result.success(updatedOrder)
//    }
//}