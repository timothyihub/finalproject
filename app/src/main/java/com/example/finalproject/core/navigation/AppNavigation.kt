package com.example.finalproject.core.navigation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import com.example.finalproject.data.model.SampleOrders
import com.example.finalproject.data.repository.FakeAuthRepository
import com.example.finalproject.feature.orders.data.repository.FakeOrderRepository
import com.example.finalproject.feature.orders.ui.detail.OrderDetailsViewModel
import com.example.finalproject.feature.orders.ui.detail.OrderDetailsViewModelFactory
import com.example.finalproject.feature.orders.ui.list.OrderListViewModel
import com.example.finalproject.feature.orders.ui.list.OrderListViewModelFactory
import com.example.finalproject.ui.login.LoginViewModel
import com.example.finalproject.ui.login.LoginViewModelFactory
import com.example.finalproject.ui.screens.LoginScreen
import com.example.finalproject.feature.orders.ui.detail.OrderDetailsScreen
import com.example.finalproject.feature.orders.ui.list.OrderListScreen
import com.example.finalproject.ui.screens.OrderPickingScreen


@Composable
fun AppNavigation(modifier: Modifier = Modifier) {
    val backStack = rememberNavBackStack(Login)
    val authRepository = remember { FakeAuthRepository() }
    val orderRepository = remember { FakeOrderRepository() }

    NavDisplay(
        modifier = modifier,
        backStack = backStack,
        onBack = { backStack.removeLastOrNull() },
        entryDecorators = listOf(
            rememberSaveableStateHolderNavEntryDecorator(),
            rememberViewModelStoreNavEntryDecorator()
        ),
        entryProvider = entryProvider {
            entry<Login> {
                val factory = remember(authRepository) { LoginViewModelFactory(authRepository) }
                val viewModel: LoginViewModel = viewModel(factory = factory)
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()

                LaunchedEffect(uiState.isLoginSuccess) {
                    if (uiState.isLoginSuccess) {
                        backStack.clear()
                        backStack.add(OrderList)
                    }
                }

                LoginScreen(
                    uiState = uiState,
                    onEmailChange = viewModel::onEmailChange,
                    onPasswordChange = viewModel::onPasswordChange,
                    onLoginSuccess = viewModel::onLoginClick,
                    modifier = Modifier
                )
            }
            entry<OrderList> {
                val factory =
                    remember(orderRepository) { OrderListViewModelFactory(orderRepository) }
                val viewModel: OrderListViewModel = viewModel(factory = factory)
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()

                OrderListScreen(
                    uiState = uiState,
                    onNavigateDetails = { orderId -> backStack.add(OrderDetail(orderId)) },
                    onRetry = viewModel::loadOrders
                )
            }

            entry<OrderDetail> { key ->
                val factory =
                    remember(orderRepository) { OrderDetailsViewModelFactory(key.orderId, orderRepository) }
                val viewModel: OrderDetailsViewModel = viewModel(factory = factory)
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()

                OrderDetailsScreen(
                    uiState = uiState,
                    onNavigateBack = { backStack.removeLastOrNull() },
                    onStartPicking = {
                        key.orderId.let { orderId ->
                            backStack.add(OrderPicking(orderId))
                        }
                    },
                    onRetry = viewModel::loadOrder
                )
            }

            entry<OrderPicking> { key ->
                val order = SampleOrders.sampleList.find { it.id == key.orderId }

                if (order != null) {
                    OrderPickingScreen(
                        onNavigateBack = { backStack.removeLastOrNull() },
                        onCompletePicking = { /* handle completion */ },
                        order = order
                    )
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("Order not found")
                        Button(onClick = { backStack.removeLastOrNull() }) {
                            Text("Go back")
                        }
                    }
                }
            }
        }
    )
}