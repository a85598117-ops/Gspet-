package com.example.ui.salesman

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.ExportManager
import com.example.core.Formatters
import com.example.core.LocalAppStrings
import com.example.data.OrderStatus
import com.example.data.Order
import com.example.data.UiState
import com.example.ui.components.CenteredErrorState
import com.example.ui.components.CenteredLoadingState
import com.example.ui.components.EmptyListState
import com.example.ui.components.MonoIdTag
import com.example.ui.components.OrderStatusPill
import com.example.ui.components.PaymentStatusPill
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.WhatsAppGreen

@Composable
fun SalesmanOrdersScreen(ordersState: UiState<List<Order>>) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    var filter by remember { mutableStateOf("ALL") }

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
                FilterChip(selected = filter == code, onClick = { filter = code }, label = { Text(label) })
            }
        }

        when (ordersState) {
            is UiState.Loading -> CenteredLoadingState()
            is UiState.Error -> CenteredErrorState(ordersState.message)
            is UiState.Success -> {
                val filtered = remember(ordersState.data, filter) {
                    if (filter == "ALL") ordersState.data else ordersState.data.filter { it.orderStatus == filter }
                }
                if (filtered.isEmpty()) {
                    EmptyListState(strings.noOrdersYet, Icons.Outlined.ReceiptLong)
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(filtered, key = { it.id }) { order ->
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        MonoIdTag(order.orderNumber)
                                        Text(Formatters.shortDate(order.orderDateMillis), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Text(order.customerName, style = MaterialTheme.typography.titleMedium)
                                    Text("${order.primaryProductName} (${order.primaryBrand}) · ${order.totalQuantity} qty", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Spacer(Modifier.height(8.dp))
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            OrderStatusPill(order.orderStatus)
                                            PaymentStatusPill(order.paymentStatus)
                                        }
                                        Text(
                                            Formatters.rupee(order.finalAmount),
                                            style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    if (order.rejectionReason.isNotBlank() && order.orderStatus == OrderStatus.REJECTED.value) {
                                        Spacer(Modifier.height(6.dp))
                                        Text("Reason: ${order.rejectionReason}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                                    }
                                    Spacer(Modifier.height(10.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                        OutlinedButton(
                                            onClick = { ExportManager.generateAndShareOrderInvoicePdf(context, order) },
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.weight(1f).height(48.dp)
                                        ) {
                                            Icon(Icons.Outlined.PictureAsPdf, contentDescription = null, modifier = Modifier.size(17.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text(strings.pdfInvoice, maxLines = 1)
                                        }
                                        OutlinedButton(
                                            onClick = { ExportManager.shareOrderOnWhatsApp(context, order) },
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
                    }
                }
            }
        }
    }
}
