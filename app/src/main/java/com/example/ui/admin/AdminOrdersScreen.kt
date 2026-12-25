package com.example.ui.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.ExportManager
import com.example.core.Formatters
import com.example.core.LocalAppStrings
import com.example.data.Order
import com.example.data.OrderStatus
import com.example.data.UiState
import com.example.ui.components.CenteredErrorState
import com.example.ui.components.CenteredLoadingState
import com.example.ui.components.EmptyListState
import com.example.ui.components.MonoIdTag
import com.example.ui.components.OrderStatusPill
import com.example.ui.components.PaymentStatusPill
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.WhatsAppGreen

@Composable
fun AdminOrdersScreen(
    ordersState: UiState<List<Order>>,
    onApproveOrder: (String) -> Unit,
    onRejectOrder: (String, String) -> Unit,
    onMarkDelivered: (String) -> Unit,
    onUpdatePayment: (String, Double, Double) -> Unit
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    var filterStatus by remember { mutableStateOf("ALL") }
    var rejectingOrder by remember { mutableStateOf<Order?>(null) }
    var paymentOrder by remember { mutableStateOf<Order?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(
                "ALL" to strings.all,
                OrderStatus.PENDING.value to strings.pending,
                OrderStatus.APPROVED.value to strings.approved,
                OrderStatus.DELIVERED.value to strings.delivered,
                OrderStatus.REJECTED.value to strings.rejected
            ).forEach { (code, label) ->
                FilterChip(
                    selected = filterStatus == code,
                    onClick = { filterStatus = code },
                    label = { Text(label) }
                )
            }
        }

        when (ordersState) {
            is UiState.Loading -> CenteredLoadingState()
            is UiState.Error -> CenteredErrorState(ordersState.message)
            is UiState.Success -> {
                val filtered = remember(ordersState.data, filterStatus) {
                    if (filterStatus == "ALL") ordersState.data
                    else ordersState.data.filter { it.orderStatus == filterStatus }
                }
                if (filtered.isEmpty()) {
                    EmptyListState(message = strings.noOrdersYet, icon = Icons.Outlined.ReceiptLong)
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 92.dp, top = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(filtered, key = { it.id }) { order ->
                            AdminOrderCard(
                                order = order,
                                onApprove = { onApproveOrder(order.id) },
                                onReject = { rejectingOrder = order },
                                onMarkDelivered = { onMarkDelivered(order.id) },
                                onUpdatePayment = { paymentOrder = order },
                                onShareWhatsApp = { ExportManager.shareOrderOnWhatsApp(context, order) },
                                onPdfInvoice = { ExportManager.generateAndShareOrderInvoicePdf(context, order) }
                            )
                        }
                    }
                }
            }
        }
    }

    rejectingOrder?.let { order ->
        var reason by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { rejectingOrder = null },
            title = { Text(strings.rejectOrder) },
            text = {
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text(strings.rejectionReason) },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = { onRejectOrder(order.id, reason); rejectingOrder = null }
                ) { Text(strings.rejectOrder) }
            },
            dismissButton = { TextButton(onClick = { rejectingOrder = null }) { Text(strings.cancel) } }
        )
    }

    paymentOrder?.let { order ->
        var paidText by remember { mutableStateOf(order.amountPaid.toString()) }
        AlertDialog(
            onDismissRequest = { paymentOrder = null },
            title = { Text(strings.updatePayment) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${order.orderNumber} · ${order.customerName}", style = MaterialTheme.typography.titleSmall)
                    Text("${strings.finalAmount}: ${Formatters.rupee(order.finalAmount)}", style = MaterialTheme.typography.bodyMedium)
                    OutlinedTextField(
                        value = paidText,
                        onValueChange = { paidText = it },
                        label = { Text(strings.amountPaid) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedButton(onClick = { paidText = order.finalAmount.toString() }) {
                        Text("Mark Full Paid (${Formatters.rupee(order.finalAmount)})")
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val value = paidText.toDoubleOrNull() ?: order.amountPaid
                    onUpdatePayment(order.id, value, order.finalAmount)
                    paymentOrder = null
                }) { Text(strings.save) }
            },
            dismissButton = { TextButton(onClick = { paymentOrder = null }) { Text(strings.cancel) } }
        )
    }
}

@Composable
private fun AdminOrderCard(
    order: Order,
    onApprove: () -> Unit,
    onReject: () -> Unit,
    onMarkDelivered: () -> Unit,
    onUpdatePayment: () -> Unit,
    onShareWhatsApp: () -> Unit,
    onPdfInvoice: () -> Unit
) {
    val strings = LocalAppStrings.current
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                MonoIdTag(order.orderNumber)
                Text(Formatters.shortDate(order.orderDateMillis), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(4.dp))
            Text(order.customerName, style = MaterialTheme.typography.titleMedium)
            Text(
                "Salesman: ${order.salesmanName} · ${order.totalQuantity} qty (${order.items.size} items)",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (order.items.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                order.items.take(3).forEach { item ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${item.productName} (${item.brand}) × ${item.quantity}", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        Text(Formatters.rupee(item.lineTotal), style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily))
                    }
                }
                if (order.items.size > 3) {
                    Text("+ ${order.items.size - 3} more items", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp), color = MaterialTheme.colorScheme.outlineVariant)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OrderStatusPill(order.orderStatus)
                    PaymentStatusPill(order.paymentStatus)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        Formatters.rupee(order.finalAmount),
                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (order.balanceDue > 0.01 && order.orderStatus != OrderStatus.REJECTED.value) {
                        Text("Due: ${Formatters.rupee(order.balanceDue)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                    }
                }
            }

            if (order.orderStatus == OrderStatus.PENDING.value) {
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = onApprove,
                        colors = ButtonDefaults.buttonColors(containerColor = StatusSuccess),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1.3f).height(48.dp).testTag("approve_order_btn")
                    ) {
                        Icon(Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.approveOrder, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onReject,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(0.7f).height(48.dp).testTag("reject_order_btn")
                    ) {
                        Icon(Icons.Outlined.Close, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.error)
                    }
                }
            } else if (order.orderStatus == OrderStatus.APPROVED.value) {
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = onMarkDelivered, shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1f).height(48.dp)) {
                        Icon(Icons.Outlined.LocalShipping, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(strings.markDelivered, maxLines = 1)
                    }
                    Button(onClick = onUpdatePayment, shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1f).height(48.dp)) {
                        Icon(Icons.Outlined.Payments, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(strings.updatePayment, maxLines = 1)
                    }
                }
            } else if (order.orderStatus == OrderStatus.DELIVERED.value && order.balanceDue > 0.01) {
                Spacer(Modifier.height(10.dp))
                Button(onClick = onUpdatePayment, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth().height(48.dp)) {
                    Icon(Icons.Outlined.Payments, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.updatePayment)
                }
            }

            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(onClick = onPdfInvoice, shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1f).height(48.dp)) {
                    Icon(Icons.Outlined.PictureAsPdf, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(strings.pdfInvoice, maxLines = 1)
                }
                OutlinedButton(
                    onClick = onShareWhatsApp,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, tint = WhatsAppGreen, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(strings.shareWhatsApp, color = Color(0xFF15803D), maxLines = 1)
                }
            }
        }
    }
}
