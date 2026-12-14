package com.example.finalproject.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.finalproject.R
import com.example.finalproject.core.helper.dateFormatter
import com.example.finalproject.data.model.Order
import com.example.finalproject.data.model.OrderStatus
import com.example.finalproject.data.model.SampleOrders

@Composable
fun OrderPickingScreen(
    order: Order,
    onCompletePicking: (String) -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pickedItemIds = remember {
        mutableStateListOf<String>().apply {
            if (order.status == OrderStatus.COMPLETED) {
                addAll(order.items.map { it.id })
            }
        }
    }

    val allItemsPicked = order.items.isNotEmpty() && pickedItemIds.size == order.items.size

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            IconButton(onClick = onNavigateBack) {
                Icon(
                    painter = painterResource(R.drawable.arrow_back_24px),
                    contentDescription = "Back"
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = "Pick Order #${order.id}",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(Modifier.height(12.dp))
        Card(
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Status: ${order.status.displayName}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Due: ${dateFormatter(order.deliveryDate)}",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Total: $${"%.2f".format(order.totalPrice)}",
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = "Items to Pick (${pickedItemIds.size} of ${order.items.size})",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold
        )

        Spacer(Modifier.height(8.dp))

        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f)
        ) {
            items(order.items, key = { it.id }) { item ->
                val isPicked = pickedItemIds.contains(item.id)

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            if (isPicked) pickedItemIds.remove(item.id)
                            else pickedItemIds.add(item.id)
                        }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.name,
                                style = MaterialTheme.typography.titleMedium,
                                textDecoration = if (isPicked) TextDecoration.LineThrough else null
                            )
                            Text(
                                text = "Qty: ${item.quantity}  •  $${"%.2f".format(item.price)} each",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Checkbox(
                            checked = isPicked,
                            onCheckedChange = { checked ->
                                if (checked) pickedItemIds.add(item.id)
                                else pickedItemIds.remove(item.id)
                            }
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        Button(
            onClick = { onCompletePicking(order.id) },
            enabled = allItemsPicked && order.status != OrderStatus.COMPLETED,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = if (order.status == OrderStatus.COMPLETED) {
                    "Order Already Completed"
                } else {
                    "Complete Picking (${pickedItemIds.size}/${order.items.size})"
                }
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
fun OrderPickingScreenPreview() {
    OrderPickingScreen(
        order = SampleOrders.sampleList.first(),
        onCompletePicking = {},
        onNavigateBack = {}
    )
}
