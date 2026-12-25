package com.example.ui.salesman

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.PendingActions
import androidx.compose.material.icons.outlined.Today
import androidx.compose.material.icons.rounded.AddShoppingCart
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.Formatters
import com.example.core.LocalAppStrings
import com.example.data.Order
import com.example.data.OrderStatus
import com.example.data.UiState
import com.example.ui.components.CenteredErrorState
import com.example.ui.components.CenteredLoadingState
import com.example.ui.components.KpiCard
import com.example.ui.components.MonoIdTag
import com.example.ui.components.OrderStatusPill
import com.example.ui.components.SectionHeader
import com.example.ui.theme.AmberBright
import com.example.ui.theme.EmeraldDeep
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusInfoContainer
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusSuccessContainer
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningContainer

@Composable
fun SalesmanHomeScreen(
    salesmanName: String,
    ordersState: UiState<List<Order>>,
    onCreateOrder: () -> Unit,
    onViewOrders: () -> Unit
) {
    val strings = LocalAppStrings.current
    if (ordersState is UiState.Loading) {
        CenteredLoadingState()
        return
    }
    if (ordersState is UiState.Error) {
        CenteredErrorState(ordersState.message)
        return
    }
    val orders = (ordersState as? UiState.Success)?.data ?: emptyList()

    val startToday = remember { Formatters.startOfTodayMillis() }
    val startMonth = remember { Formatters.startOfMonthMillis() }
    val todaysOrders = remember(orders) { orders.count { it.orderDateMillis >= startToday } }
    val monthlyOrders = remember(orders) { orders.count { it.orderDateMillis >= startMonth } }
    val totalSales = remember(orders) { orders.filter { it.orderStatus != OrderStatus.REJECTED.value }.sumOf { it.finalAmount } }
    val pendingOrders = remember(orders) { orders.count { it.orderStatus == OrderStatus.PENDING.value } }
    val approvedOrders = remember(orders) {
        orders.count { it.orderStatus == OrderStatus.APPROVED.value || it.orderStatus == OrderStatus.DELIVERED.value }
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.linearGradient(listOf(EmeraldDeep, EmeraldPrimary)))
                        .padding(20.dp)
                ) {
                    Column {
                        Text("Namaste, ${salesmanName.substringBefore(" ")}", style = MaterialTheme.typography.labelLarge, color = AmberBright)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            Formatters.rupee(totalSales),
                            style = MaterialTheme.typography.displaySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = Color.White
                        )
                        Text(strings.totalSales, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.85f))
                        Spacer(Modifier.height(14.dp))
                        Button(
                            onClick = onCreateOrder,
                            colors = ButtonDefaults.buttonColors(containerColor = AmberBright, contentColor = EmeraldDeep),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.height(48.dp).testTag("salesman_create_order_cta")
                        ) {
                            Icon(Icons.Rounded.AddShoppingCart, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(strings.createOrder)
                        }
                    }
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    KpiCard(
                        title = strings.todaysOrders,
                        value = todaysOrders.toString(),
                        icon = Icons.Outlined.Today,
                        accent = StatusInfo,
                        accentContainer = StatusInfoContainer,
                        onClick = onViewOrders,
                        modifier = Modifier.weight(1f)
                    )
                    KpiCard(
                        title = strings.monthlyOrders,
                        value = monthlyOrders.toString(),
                        icon = Icons.Outlined.CalendarMonth,
                        accent = MaterialTheme.colorScheme.primary,
                        accentContainer = MaterialTheme.colorScheme.primaryContainer,
                        onClick = onViewOrders,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    KpiCard(
                        title = strings.pendingOrders,
                        value = pendingOrders.toString(),
                        icon = Icons.Outlined.PendingActions,
                        accent = StatusWarning,
                        accentContainer = StatusWarningContainer,
                        onClick = onViewOrders,
                        modifier = Modifier.weight(1f)
                    )
                    KpiCard(
                        title = strings.approvedOrders,
                        value = approvedOrders.toString(),
                        icon = Icons.Outlined.CheckCircle,
                        accent = StatusSuccess,
                        accentContainer = StatusSuccessContainer,
                        onClick = onViewOrders,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        item {
            SectionHeader(title = strings.recentOrders, actionLabel = strings.all, onAction = onViewOrders)
        }
        items(orders.take(5), key = { "sh_${it.id}" }) { order ->
            Surface(
                onClick = onViewOrders,
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        MonoIdTag(order.orderNumber)
                        Text(order.customerName, style = MaterialTheme.typography.titleSmall)
                        Text("${order.totalQuantity} qty · ${Formatters.shortDate(order.orderDateMillis)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(Formatters.rupee(order.finalAmount), style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFontFamily))
                        Spacer(Modifier.height(4.dp))
                        OrderStatusPill(order.orderStatus)
                    }
                }
            }
        }
        item { Spacer(Modifier.height(72.dp)) }
    }
}
