package com.example.ui.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.PendingActions
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.core.Formatters
import com.example.core.LocalAppStrings
import com.example.data.Customer
import com.example.data.Order
import com.example.data.OrderStatus
import com.example.data.Product
import com.example.data.UiState
import com.example.ui.components.CenteredErrorState
import com.example.ui.components.CenteredLoadingState
import com.example.ui.components.KpiCard
import com.example.ui.components.MonoIdTag
import com.example.ui.components.OrderStatusPill
import com.example.ui.components.PaymentStatusPill
import com.example.ui.components.SectionHeader
import com.example.ui.components.StockBadge
import com.example.ui.theme.AmberBright
import com.example.ui.theme.EmeraldDeep
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusErrorContainer
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusInfoContainer
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusSuccessContainer
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningContainer
import java.util.Calendar

@Composable
fun AdminDashboardScreen(
    productsState: UiState<List<Product>>,
    customersState: UiState<List<Customer>>,
    ordersState: UiState<List<Order>>,
    adminName: String,
    onGoToProducts: () -> Unit,
    onGoToOrders: () -> Unit,
    onGoToReports: () -> Unit,
    onSeedStarterCatalog: () -> Unit
) {
    val strings = LocalAppStrings.current

    if (productsState is UiState.Loading || ordersState is UiState.Loading || customersState is UiState.Loading) {
        CenteredLoadingState()
        return
    }
    if (ordersState is UiState.Error) {
        CenteredErrorState(ordersState.message)
        return
    }
    val products = (productsState as? UiState.Success)?.data ?: emptyList()
    val customers = (customersState as? UiState.Success)?.data ?: emptyList()
    val orders = (ordersState as? UiState.Success)?.data ?: emptyList()

    val validOrders = remember(orders) { orders.filter { it.orderStatus != OrderStatus.REJECTED.value } }
    val totalSales = remember(validOrders) { validOrders.sumOf { it.finalAmount } }
    val pendingOrdersCount = remember(orders) { orders.count { it.orderStatus == OrderStatus.PENDING.value } }
    val pendingPayments = remember(validOrders) { validOrders.sumOf { it.balanceDue } }
    val lowStockItems = remember(products) { products.filter { it.stockQty <= it.lowStockThreshold } }

    // Build last 7 days revenue series for Canvas chart
    val dailySeries = remember(validOrders) {
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        (6 downTo 0).map { offset ->
            val start = cal.timeInMillis - offset * 86_400_000L
            val end = start + 86_400_000L
            val sum = validOrders.filter { it.orderDateMillis in start until end }.sumOf { it.finalAmount }
            Formatters.dayLabel(start) to sum
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        // Hero Banner
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = EmeraldDeep,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(144.dp)
                ) {
                    val heroPrev = if (LocalInspectionMode.current) {
                        painterResource(R.drawable.img_gspet_hero_1798223253548)
                    } else null
                    AsyncImage(
                        model = R.drawable.img_gspet_hero_1798223253548,
                        contentDescription = "GSPET Business Overview",
                        placeholder = heroPrev,
                        error = heroPrev,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    listOf(EmeraldDeep.copy(alpha = 0.94f), EmeraldPrimary.copy(alpha = 0.7f), Color.Transparent)
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .padding(20.dp)
                            .fillMaxWidth(0.75f)
                    ) {
                        Text(
                            text = "Namaste, ${adminName.substringBefore(" ")}",
                            style = MaterialTheme.typography.labelLarge,
                            color = AmberBright
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = Formatters.rupee(totalSales),
                            style = MaterialTheme.typography.displaySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = Color.White
                        )
                        Text(
                            text = "${strings.totalSales} · ${orders.size} ${strings.totalOrders}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                    }
                }
            }
        }

        // Starter catalog CTA if empty
        if (products.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Quick Start Catalog",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Text(
                                text = "Load 8 popular Indian pet products (Drools, Pedigree, Whiskas, Himalaya…)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Button(
                            onClick = onSeedStarterCatalog,
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                            modifier = Modifier.testTag("seed_catalog_button")
                        ) {
                            Text("Load")
                        }
                    }
                }
            }
        }

        // KPI Grid (2 columns)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    KpiCard(
                        title = strings.totalOrders,
                        value = orders.size.toString(),
                        icon = Icons.Outlined.ReceiptLong,
                        accent = StatusInfo,
                        accentContainer = StatusInfoContainer,
                        onClick = onGoToOrders,
                        modifier = Modifier.weight(1f)
                    )
                    KpiCard(
                        title = strings.pendingOrders,
                        value = pendingOrdersCount.toString(),
                        icon = Icons.Outlined.PendingActions,
                        accent = StatusWarning,
                        accentContainer = StatusWarningContainer,
                        subtitle = if (pendingOrdersCount > 0) "Action" else null,
                        onClick = onGoToOrders,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    KpiCard(
                        title = strings.pendingPayments,
                        value = Formatters.compactRupee(pendingPayments),
                        icon = Icons.Outlined.AccountBalanceWallet,
                        accent = StatusError,
                        accentContainer = StatusErrorContainer,
                        onClick = onGoToOrders,
                        modifier = Modifier.weight(1f)
                    )
                    KpiCard(
                        title = strings.lowStockProducts,
                        value = lowStockItems.size.toString(),
                        icon = Icons.Outlined.WarningAmber,
                        accent = if (lowStockItems.isNotEmpty()) StatusWarning else StatusSuccess,
                        accentContainer = if (lowStockItems.isNotEmpty()) StatusWarningContainer else StatusSuccessContainer,
                        onClick = onGoToProducts,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    KpiCard(
                        title = strings.totalProducts,
                        value = products.size.toString(),
                        icon = Icons.Outlined.Inventory2,
                        accent = MaterialTheme.colorScheme.primary,
                        accentContainer = MaterialTheme.colorScheme.primaryContainer,
                        onClick = onGoToProducts,
                        modifier = Modifier.weight(1f)
                    )
                    KpiCard(
                        title = strings.totalCustomers,
                        value = customers.size.toString(),
                        icon = Icons.Outlined.Groups,
                        accent = StatusSuccess,
                        accentContainer = StatusSuccessContainer,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Quick Actions
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = onGoToProducts,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("dashboard_add_product_btn")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.navProducts, maxLines = 1)
                }
                OutlinedButton(
                    onClick = onGoToReports,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("dashboard_reports_btn")
                ) {
                    Icon(Icons.Rounded.Assessment, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.navReports, maxLines = 1)
                }
            }
        }

        // 7-Day Sales Bar Chart
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.TrendingUp, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text(strings.salesOverview, style = MaterialTheme.typography.titleSmall)
                    }
                    Spacer(Modifier.height(16.dp))
                    val barColor = MaterialTheme.colorScheme.primary
                    val trackColor = MaterialTheme.colorScheme.surfaceContainerLow
                    val maxVal = (dailySeries.maxOfOrNull { it.second } ?: 1.0).coerceAtLeast(100.0)
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(110.dp)
                    ) {
                        val barCount = dailySeries.size
                        val slotW = size.width / barCount
                        val barW = slotW * 0.48f
                        dailySeries.forEachIndexed { i, (_, value) ->
                            val x = i * slotW + (slotW - barW) / 2f
                            drawRoundRect(
                                color = trackColor,
                                topLeft = Offset(x, 0f),
                                size = Size(barW, size.height),
                                cornerRadius = CornerRadius(12f, 12f)
                            )
                            val frac = (value / maxVal).toFloat().coerceIn(0f, 1f)
                            val h = if (value > 0) (frac * size.height).coerceAtLeast(10f) else 0f
                            if (h > 0f) {
                                drawRoundRect(
                                    color = barColor,
                                    topLeft = Offset(x, size.height - h),
                                    size = Size(barW, h),
                                    cornerRadius = CornerRadius(12f, 12f)
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                        dailySeries.forEach { (label, _) ->
                            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }

        // Low Stock Alerts
        if (lowStockItems.isNotEmpty()) {
            item {
                SectionHeader(title = strings.lowStockAlerts, actionLabel = strings.navProducts, onAction = onGoToProducts)
            }
            items(lowStockItems.take(4), key = { "low_${it.id}" }) { p ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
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
                            Text(p.name, style = MaterialTheme.typography.titleSmall, maxLines = 1)
                            Text("${p.brand} · ${p.unit}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        StockBadge(p.stockQty, p.lowStockThreshold)
                    }
                }
            }
        }

        // Recent Orders
        item {
            SectionHeader(title = strings.recentOrders, actionLabel = strings.all, onAction = onGoToOrders)
        }
        items(orders.take(5), key = { "rec_${it.id}" }) { order ->
            Surface(
                onClick = onGoToOrders,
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
                        Text(order.customerName, style = MaterialTheme.typography.titleSmall, maxLines = 1)
                        Text("${order.salesmanName} · ${Formatters.shortDate(order.orderDateMillis)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            Formatters.rupee(order.finalAmount),
                            style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFontFamily)
                        )
                        Spacer(Modifier.height(4.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            OrderStatusPill(order.orderStatus)
                            PaymentStatusPill(order.paymentStatus)
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(72.dp)) }
    }
}
