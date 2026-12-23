package com.example.finalproject.core.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import com.example.finalproject.core.di.AppContainer
import com.example.finalproject.core.ui.components.Navbar
import com.example.finalproject.feature.orders.ui.detail.OrderDetailsScreen
import com.example.finalproject.feature.orders.ui.detail.OrderDetailsViewModel
import com.example.finalproject.feature.orders.ui.detail.OrderDetailsViewModelFactory
import com.example.finalproject.feature.orders.ui.list.OrderListScreen
import com.example.finalproject.feature.orders.ui.list.OrderListViewModel
import com.example.finalproject.feature.orders.ui.list.OrderListViewModelFactory
import com.example.finalproject.feature.orders.ui.log.OrderActivityLogScreen
import com.example.finalproject.feature.orders.ui.log.OrderActivityLogViewModel
import com.example.finalproject.feature.orders.ui.log.OrderActivityLogViewModelFactory
import com.example.finalproject.feature.orders.ui.picking.OrderPickingScreen
import com.example.finalproject.feature.orders.ui.picking.OrderPickingViewModel
import com.example.finalproject.feature.orders.ui.picking.OrderPickingViewModelFactory
import com.example.finalproject.ui.login.LoginViewModel
import com.example.finalproject.ui.login.LoginViewModelFactory
import com.example.finalproject.ui.screens.LoginScreen
import kotlinx.coroutines.launch

@Composable
fun AppNavigation(appContainer: AppContainer, modifier: Modifier = Modifier) {
    val startDestination = remember {
        if (!appContainer.tokenManager.getToken().isNullOrBlank()) OrderList else Login
    }
    val backStack = rememberNavBackStack(startDestination)

    // 2. Listen for 401 session expiry from AuthInterceptor
    LaunchedEffect(appContainer.tokenManager) {
        appContainer.tokenManager.sessionExpired.collect {
            backStack.clear()
            backStack.add(Login)
        }
    }
    val scope = rememberCoroutineScope()
    val isLoggedIn = backStack.lastOrNull() != Login

    Navbar(
        showTopBar = isLoggedIn,
        onHomeClick = {
            if (backStack.lastOrNull() != OrderList) {
                backStack.clear()
                backStack.add(OrderList)
            }
        },
        onLogoutClick = {
            scope.launch {
                appContainer.authRepository.logout()
                backStack.clear()
                backStack.add(Login)
            }
        }
    ) {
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
                    val factory =
                        remember(appContainer.authRepository) { LoginViewModelFactory(appContainer.authRepository) }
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
                    val factory = remember(appContainer.orderRepository) {
                        OrderListViewModelFactory(appContainer.orderRepository)
                    }
                    val viewModel: OrderListViewModel = viewModel(factory = factory)
                    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

                    val topEntry = backStack.lastOrNull()
                    LaunchedEffect(topEntry) {
                        if (topEntry == OrderList) {
                            viewModel.loadOrders()
                        }
                    }

                    OrderListScreen(
                        uiState = uiState,
                        onNavigateDetails = { orderId -> backStack.add(OrderDetail(orderId)) },
                        onRetry = { viewModel.loadOrders() },
                        onRefresh = { viewModel.loadOrders(isRefresh = true) },
                        onStatusFilterChange = { status -> viewModel.onStatusFilterChange(status) }
                    )
                }

                entry<OrderDetail> { key ->
                    val factory = remember(appContainer.orderRepository) {
                        OrderDetailsViewModelFactory(
                            key.orderId,
                            appContainer.orderRepository
                        )
                    }
                    val viewModel: OrderDetailsViewModel = viewModel(factory = factory)
                    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

                    val topEntry = backStack.lastOrNull()
                    LaunchedEffect(topEntry) {
                        if (topEntry == key) {
                            viewModel.loadOrder()
                        }
                    }

                    OrderDetailsScreen(
                        uiState = uiState,
                        onNavigateBack = { backStack.removeLastOrNull() },
                        onStartPicking = { backStack.add(OrderPicking(key.orderId)) },
                        onRetry = { viewModel.loadOrder() },
                        onRefresh = { viewModel.loadOrder(isRefresh = true) }
                    )
                }

                entry<OrderPicking> { key ->
                    val factory = remember(appContainer.orderRepository) {
                        OrderPickingViewModelFactory(key.orderId, appContainer.orderRepository)
                    }
                    val viewModel: OrderPickingViewModel = viewModel(factory = factory)
                    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

                    OrderPickingScreen(
                        uiState = uiState,
                        onQuantityChange = viewModel::onQuantityChange,
                        onConfirmLinePick = viewModel::onConfirmLinePick,
                        onNavigateBack = { backStack.removeLastOrNull() },
                        onPickMax = viewModel::onPickMax,
                        onRetry = viewModel::loadOrder,
                        onMenuDismiss = viewModel::onMenuDismiss,
                        onMenuToggle = viewModel::onMenuToggle,
                        onNavigateToActivityLog = { backStack.add(OrderActivityLog(key.orderId)) },
                        onUndoLinePick = viewModel::onUndoLinePick
                    )
                }

                entry<OrderActivityLog> { key ->
                    val factory = remember(key.orderId, appContainer.orderRepository) {
                        OrderActivityLogViewModelFactory(
                            orderId = key.orderId,
                            orderRepository = appContainer.orderRepository
                        )
                    }
                    val viewModel: OrderActivityLogViewModel = viewModel(
                        key = "order_activity_log_${key.orderId}",
                        factory = factory
                    )
                    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

                    LaunchedEffect(key.orderId) {
                        viewModel.loadOrderActivityLogs()
                    }

                    OrderActivityLogScreen(
                        uiState = uiState,
                        onNavigateBack = { backStack.removeLastOrNull() },
                        onRefresh = { viewModel.loadOrderActivityLogs(isRefresh = true) },
                        onRetry = { viewModel.loadOrderActivityLogs() },
                        onSelectActionFilter = viewModel::onActionFilterSelected
                    )
                }
            }
        )
    }


}