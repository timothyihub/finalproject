package com.example.finalproject.feature.orders.ui.picking

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.finalproject.R
import com.example.finalproject.feature.orders.model.OrderLine
import com.example.finalproject.feature.orders.model.OrderStatus
import com.example.finalproject.feature.orders.model.SampleOrders

@Composable
fun OrderPickingScreen(
    uiState: OrderPickingUiState,
    onQuantityChange: (lineId: String, value: String) -> Unit,
    onConfirmLinePick: (OrderLine) -> Unit,
    onUndoLinePick: (OrderLine) -> Unit,
    onNavigateBack: () -> Unit,
    onRetry: () -> Unit,
    onPickMax: (lineId: String) -> Unit,
    onMenuToggle: () -> Unit,
    onMenuDismiss: () -> Unit,
    onNavigateToActivityLog: () -> Unit,
    modifier: Modifier = Modifier
) {
    val order = uiState.order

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
                text = "Order #${uiState.orderId}",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Box {
                IconButton(onClick = onMenuToggle) {
                    Icon(
                        painter = painterResource(R.drawable.more_vert_24px),
                        contentDescription = "More options"
                    )
                }
                DropdownMenu(
                    expanded = uiState.isMenuExpanded,
                    onDismissRequest = onMenuDismiss
                ) {
                    DropdownMenuItem(
                        text = { Text("Activity Log") },
                        onClick = {
                            onMenuDismiss()
                            onNavigateToActivityLog()
                        }
                    )
                }
            }
        }

        uiState.successMessage?.let { msg ->
            Spacer(Modifier.height(8.dp))
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = msg,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        if (uiState.errorMessage != null && order != null) {
            Spacer(Modifier.height(8.dp))
            Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = uiState.errorMessage,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        Box(modifier = Modifier.fillMaxSize()) {
            when {
                uiState.isLoading -> {
                    CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                }

                uiState.errorMessage != null && order == null -> {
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

                order == null -> {
                    Text(
                        text = "Order not found",
                        modifier = Modifier.align(Alignment.Center)
                    )
                }

                else -> {
                    Column(modifier = Modifier.fillMaxSize()) {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            items(order.lines, key = { it.id }) { line ->
                                PickingLineCard(
                                    line = line,
                                    inputValue = uiState.quantityInputs[line.id].orEmpty(),
                                    errorText = uiState.lineErrors[line.id],
                                    isSubmitting = line.id in uiState.submittingLineIds,
                                    isUndoing = line.id in uiState.undoingLineIds,
                                    onInputChange = { onQuantityChange(line.id, it) },
                                    onConfirmClick = { onConfirmLinePick(line) },
                                    onUndoClick = { onUndoLinePick(line) },
                                    onPickMax = onPickMax
                                )
                            }
                        }

                        if (order.status == OrderStatus.COMPLETED) {
                            Spacer(Modifier.height(12.dp))
                            Button(
                                onClick = onNavigateBack,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Order Completed — Done")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PickingLineCard(
    line: OrderLine,
    inputValue: String,
    errorText: String?,
    isSubmitting: Boolean,
    isUndoing: Boolean,
    onInputChange: (String) -> Unit,
    onPickMax: (lineId: String) -> Unit,
    onConfirmClick: () -> Unit,
    onUndoClick: () -> Unit
) {
    val isBusy = isSubmitting || isUndoing

    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (line.isCompleted) {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = line.itemName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                if (line.isCompleted) {
                    Text(
                        text = "COMPLETED",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Text(
                text = "Location: ${line.location}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    "Required: ${line.requiredQuantity}",
                    style = MaterialTheme.typography.bodyMedium
                )
                Text("Picked: ${line.pickedQuantity}", style = MaterialTheme.typography.bodyMedium)
                Text(
                    text = "Remaining: ${line.remainingQuantity}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            if (!line.isCompleted) {
                Row(
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = inputValue,
                        onValueChange = onInputChange,
                        label = { Text("Pick Qty") },
                        singleLine = true,
                        isError = errorText != null,
                        supportingText = errorText?.let { { Text(it) } },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        enabled = !isBusy,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(
                        onClick = { onPickMax(line.id) },
                        enabled = !isBusy && line.remainingQuantity > 0,
                        modifier = Modifier.padding(top = 8.dp)
                    ) {
                        Text("Max")
                    }
                    Button(
                        onClick = onConfirmClick,
                        enabled = !isBusy,
                        modifier = Modifier.padding(top = 8.dp)
                    ) {
                        if (isSubmitting)
                            CircularProgressIndicator(modifier = Modifier.size(18.dp))
                        else Text("Confirm")
                    }
                    if (line.pickedQuantity > 0) {
                        UndoIconButton(
                            isUndoing = isUndoing,
                            enabled = !isBusy,
                            onClick = onUndoClick,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    }
                }
            } else if (line.pickedQuantity > 0) {
                Row(
                    horizontalArrangement = Arrangement.End,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    UndoIconButton(
                        isUndoing = isUndoing,
                        enabled = !isBusy,
                        onClick = onUndoClick
                    )
                }
            }
        }
    }
}

@Composable
private fun UndoIconButton(
    isUndoing: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    FilledTonalIconButton(
        onClick = onClick,
        enabled = enabled,
        colors = IconButtonDefaults.filledTonalIconButtonColors(
            containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.6f),
            contentColor = MaterialTheme.colorScheme.error
        ),
        modifier = modifier
    ) {
        if (isUndoing) {
            CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.error
            )
        } else {
            Icon(
                painter = painterResource(R.drawable.undo_24px),
                contentDescription = "Undo pick"
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
fun OrderPickingScreenPreview() {
    val sampleOrder = SampleOrders.sampleList[1]
    OrderPickingScreen(
        uiState = OrderPickingUiState(
            orderId = sampleOrder.id,
            isLoading = false,
            order = sampleOrder,
            quantityInputs = mapOf("LINE-201" to "4")
        ),
        onQuantityChange = { _, _ -> },
        onConfirmLinePick = {},
        onUndoLinePick = {},
        onNavigateBack = {},
        onPickMax = {},
        onRetry = {},
        onMenuToggle = {},
        onMenuDismiss = {},
        onNavigateToActivityLog = {}
    )
}