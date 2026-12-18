package com.example.finalproject.feature.orders.ui.list

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.finalproject.R
import com.example.finalproject.core.helper.dateFormatter
import com.example.finalproject.core.ui.components.AppRefreshContainer
import com.example.finalproject.feature.orders.model.OrderStatus
import com.example.finalproject.feature.orders.model.SampleOrders

@Composable
fun OrderListScreen(
    modifier: Modifier = Modifier,
    uiState: OrderListUiState,
    onNavigateDetails: (String) -> Unit,
    onRetry: () -> Unit = {},
    onRefresh: () -> Unit = {},
    onStatusFilterChange: (OrderStatus?) -> Unit = {}
) {
    var expanded by remember { mutableStateOf(false) }
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(12.dp)
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Absolute.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Order List",
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.padding(top = 12.dp, bottom = 12.dp)
            )

            Box() {
                Button(
                    onClick = { expanded = true }
                ) {
                    Text("Filter: ${uiState.selectedStatus?.displayName ?: "All"}")
                    Icon(
                        painter = painterResource(R.drawable.arrow_drop_down_24px),
                        contentDescription = null,
                        tint = Color.White
                    )
                }
                DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                    DropdownMenuItem(
                        text = { Text("All") },
                        onClick = {
                            onStatusFilterChange(null)
                            expanded = false
                        }
                    )
                    OrderStatus.entries.forEach { status ->
                        DropdownMenuItem(
                            text = { Text(status.displayName) },
                            onClick = {
                                onStatusFilterChange(status)
                                expanded = false
                            }
                        )
                    }
                }
            }
        }

        Box(modifier = Modifier.fillMaxSize()) {
            when {
                uiState.isLoading -> {
                    CircularProgressIndicator(
                        modifier = Modifier.align(Alignment.Center)
                    )
                }

                uiState.errorMessage != null -> {
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = uiState.errorMessage,
                            color = MaterialTheme.colorScheme.error,
                            textAlign = TextAlign.Center
                        )
                        Button(onClick = onRetry) {
                            Text("Retry")
                        }
                    }
                }

                uiState.filteredOrders.isEmpty() -> {
                    AppRefreshContainer(
                        isRefreshing = uiState.isRefreshing,
                        onRefresh = onRefresh,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState()),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = "No orders found",
                                style = MaterialTheme.typography.bodyLarge
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Button(onClick = onRefresh) {
                                Text("Refresh")
                            }
                        }
                    }
                }

                else -> {
                    AppRefreshContainer(
                        isRefreshing = uiState.isRefreshing,
                        onRefresh = onRefresh,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            stickyHeader {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(MaterialTheme.colorScheme.surfaceVariant)
                                        .padding(12.dp)
                                ) {
                                    Text(
                                        text = "ID",
                                        modifier = Modifier.weight(1.2f),
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Created",
                                        modifier = Modifier.weight(1.3f),
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Delivery",
                                        modifier = Modifier.weight(1.3f),
                                        fontWeight = FontWeight.Bold,
                                        textAlign = TextAlign.End
                                    )
                                    Text(
                                        text = "Total",
                                        modifier = Modifier.weight(1.2f),
                                        fontWeight = FontWeight.Bold,
                                        textAlign = TextAlign.End
                                    )
                                }
                                HorizontalDivider()
                            }

                            items(uiState.filteredOrders, key = { it.id }) { order ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onNavigateDetails(order.id) }
                                        .padding(12.dp)
                                ) {
                                    Column(modifier = Modifier.weight(1.2f)) {
                                        Text(
                                            text = order.id,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = order.status.name,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    Text(
                                        text = dateFormatter(order.creationDate),
                                        modifier = Modifier.weight(1.3f),
                                        maxLines = 1
                                    )
                                    Text(
                                        text = dateFormatter(order.deliveryDate),
                                        modifier = Modifier.weight(1.3f),
                                        textAlign = TextAlign.End,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = "$${"%.2f".format(order.totalPrice)}",
                                        modifier = Modifier.weight(1.2f),
                                        fontWeight = FontWeight.Medium,
                                        textAlign = TextAlign.End,
                                        maxLines = 1
                                    )
                                }
                                HorizontalDivider()
                            }
                        }
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
fun OrderListScreenPreview() {
    OrderListScreen(
        uiState = OrderListUiState(orders = SampleOrders.sampleList),
        onNavigateDetails = {}
    )
}
