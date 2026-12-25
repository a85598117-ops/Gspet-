package com.example.ui.admin

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.ExportManager
import com.example.core.Formatters
import com.example.core.LocalAppStrings
import com.example.data.Customer
import com.example.data.Order
import com.example.data.OrderStatus
import com.example.data.Product
import com.example.data.ReportPeriod
import com.example.data.SalesmanRecord
import com.example.data.UiState
import com.example.ui.components.CenteredErrorState
import com.example.ui.components.CenteredLoadingState
import com.example.ui.components.EmptyListState
import com.example.ui.components.StatusPill
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusErrorContainer
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusSuccessContainer

@Composable
fun AdminMoreScreen(
    productsState: UiState<List<Product>>,
    customersState: UiState<List<Customer>>,
    ordersState: UiState<List<Order>>,
    salesmenState: UiState<List<SalesmanRecord>>,
    onSaveSalesman: (String?, SalesmanRecord, () -> Unit) -> Unit,
    onDeleteSalesman: (String) -> Unit,
    onDeleteCustomer: (String) -> Unit,
    initialTab: Int = 0
) {
    val strings = LocalAppStrings.current
    var tab by remember { mutableIntStateOf(initialTab) }
    val tabs = listOf(strings.navReports, strings.navCustomers, strings.navTeam)

    Column(modifier = Modifier.fillMaxSize()) {
        SingleChoiceSegmentedButtonRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            tabs.forEachIndexed { idx, label ->
                SegmentedButton(
                    selected = tab == idx,
                    onClick = { tab = idx },
                    shape = SegmentedButtonDefaults.itemShape(index = idx, count = tabs.size),
                    label = { Text(label, maxLines = 1) }
                )
            }
        }

        val products = (productsState as? UiState.Success)?.data ?: emptyList()
        val customers = (customersState as? UiState.Success)?.data ?: emptyList()
        val orders = (ordersState as? UiState.Success)?.data ?: emptyList()

        when (tab) {
            0 -> AdminReportsTab(products = products, orders = orders)
            1 -> AdminCustomersTab(customersState = customersState, orders = orders, onDelete = onDeleteCustomer)
            2 -> AdminSalesmenTab(salesmenState = salesmenState, orders = orders, onSave = onSaveSalesman, onDelete = onDeleteSalesman)
        }
    }
}

@Composable
private fun AdminReportsTab(products: List<Product>, orders: List<Order>) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    var period by remember { mutableStateOf(ReportPeriod.MONTHLY) }

    val startMillis = remember(period) {
        when (period) {
            ReportPeriod.DAILY -> Formatters.startOfTodayMillis()
            ReportPeriod.WEEKLY -> Formatters.startOfWeekMillis()
            ReportPeriod.MONTHLY -> Formatters.startOfMonthMillis()
        }
    }
    val periodLabel = when (period) {
        ReportPeriod.DAILY -> strings.daily
        ReportPeriod.WEEKLY -> strings.weekly
        ReportPeriod.MONTHLY -> strings.monthly
    }
    val filtered = remember(orders, startMillis) { orders.filter { it.orderDateMillis >= startMillis } }
    val valid = remember(filtered) { filtered.filter { it.orderStatus != OrderStatus.REJECTED.value } }
    val revenue = remember(valid) { valid.sumOf { it.finalAmount } }
    val collected = remember(valid) { valid.sumOf { it.amountPaid } }
    val pendingPay = remember(valid) { valid.sumOf { it.balanceDue } }
    val totalUnits = remember(valid) { valid.sumOf { it.totalQuantity } }
    val lowStock = remember(products) { products.filter { it.stockQty <= it.lowStockThreshold } }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = period == ReportPeriod.DAILY, onClick = { period = ReportPeriod.DAILY }, label = { Text(strings.daily) })
                FilterChip(selected = period == ReportPeriod.WEEKLY, onClick = { period = ReportPeriod.WEEKLY }, label = { Text(strings.weekly) })
                FilterChip(selected = period == ReportPeriod.MONTHLY, onClick = { period = ReportPeriod.MONTHLY }, label = { Text(strings.monthly) })
            }
        }
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Assessment, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text("$periodLabel Sales Summary", style = MaterialTheme.typography.titleMedium)
                    }
                    SummaryLine(strings.totalOrders, "${filtered.size} ($totalUnits units)")
                    SummaryLine(strings.totalSales, Formatters.rupee(revenue))
                    SummaryLine("Collected", Formatters.rupee(collected))
                    SummaryLine(strings.pendingPayments, Formatters.rupee(pendingPay), highlightError = pendingPay > 0)
                    SummaryLine(strings.lowStockProducts, "${lowStock.size} SKUs")
                }
            }
        }
        item {
            Button(
                onClick = { ExportManager.exportOrdersCsv(context, periodLabel, filtered) },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("export_excel_btn")
            ) {
                Icon(Icons.Outlined.TableChart, contentDescription = null, modifier = Modifier.size(19.dp))
                Spacer(Modifier.width(8.dp))
                Text(strings.exportExcel)
            }
        }
        item {
            OutlinedButton(
                onClick = { ExportManager.generateAndShareSalesReportPdf(context, periodLabel, filtered, products) },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("export_pdf_btn")
            ) {
                Icon(Icons.Outlined.PictureAsPdf, contentDescription = null, modifier = Modifier.size(19.dp))
                Spacer(Modifier.width(8.dp))
                Text(strings.exportPdf)
            }
        }
        item {
            OutlinedButton(
                onClick = { ExportManager.exportInventoryCsv(context, products) },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(50.dp)
            ) {
                Icon(Icons.Outlined.TableChart, contentDescription = null, modifier = Modifier.size(19.dp))
                Spacer(Modifier.width(8.dp))
                Text(strings.inventoryCsv)
            }
        }
    }
}

@Composable
private fun SummaryLine(label: String, value: String, highlightError: Boolean = false) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            value,
            style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.SemiBold),
            color = if (highlightError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun AdminCustomersTab(
    customersState: UiState<List<Customer>>,
    orders: List<Order>,
    onDelete: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    when (customersState) {
        is UiState.Loading -> CenteredLoadingState()
        is UiState.Error -> CenteredErrorState(customersState.message)
        is UiState.Success -> {
            if (customersState.data.isEmpty()) {
                EmptyListState(strings.noCustomersYet, Icons.Outlined.Groups)
            } else {
                LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(customersState.data, key = { it.id }) { c ->
                        val cOrders = orders.filter { it.customerId == c.id }
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(c.name, style = MaterialTheme.typography.titleSmall)
                                    if (c.businessName.isNotBlank()) Text(c.businessName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                                    Text("${c.mobile} · ${c.city.ifBlank { c.address.take(28) }}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    if (c.gstNumber.isNotBlank()) Text("GST: ${c.gstNumber}", style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily))
                                    Text("${cOrders.size} orders · ${Formatters.rupee(cOrders.sumOf { it.finalAmount })}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                IconButton(onClick = { onDelete(c.id) }) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete customer", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminSalesmenTab(
    salesmenState: UiState<List<SalesmanRecord>>,
    orders: List<Order>,
    onSave: (String?, SalesmanRecord, () -> Unit) -> Unit,
    onDelete: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    var showForm by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<SalesmanRecord?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        Button(
            onClick = { editing = null; showForm = true },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp)
                .height(48.dp)
                .testTag("add_salesman_btn")
        ) {
            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(strings.addSalesman)
        }

        when (salesmenState) {
            is UiState.Loading -> CenteredLoadingState()
            is UiState.Error -> CenteredErrorState(salesmenState.message)
            is UiState.Success -> {
                if (salesmenState.data.isEmpty()) {
                    EmptyListState("No salesman accounts added yet.", Icons.Outlined.Badge)
                } else {
                    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(salesmenState.data, key = { it.id }) { s ->
                            val sOrders = orders.count { it.salesmanName.equals(s.name, true) }
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Text(s.name, style = MaterialTheme.typography.titleSmall)
                                            StatusPill(
                                                label = if (s.status == "ACTIVE") strings.active else strings.inactive,
                                                textColor = if (s.status == "ACTIVE") StatusSuccess else StatusError,
                                                bgColor = if (s.status == "ACTIVE") StatusSuccessContainer else StatusErrorContainer
                                            )
                                        }
                                        Text("@${s.username} · ${s.phone}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text("${s.territory} · Target: ${Formatters.rupee(s.monthlyTarget)} · $sOrders orders", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                    }
                                    IconButton(onClick = { editing = s; showForm = true }) {
                                        Icon(Icons.Outlined.Edit, contentDescription = "Edit salesman")
                                    }
                                    IconButton(onClick = { onDelete(s.id) }) {
                                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete salesman", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showForm) {
        var name by remember { mutableStateOf(editing?.name ?: "") }
        var username by remember { mutableStateOf(editing?.username ?: "") }
        var email by remember { mutableStateOf(editing?.email ?: "") }
        var phone by remember { mutableStateOf(editing?.phone ?: "") }
        var territory by remember { mutableStateOf(editing?.territory ?: "") }
        var target by remember { mutableStateOf(editing?.monthlyTarget?.takeIf { it > 0 }?.toString() ?: "50000") }
        var isActive by remember { mutableStateOf((editing?.status ?: "ACTIVE") == "ACTIVE") }
        var err by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { showForm = false },
            title = { Text(strings.addSalesman) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(strings.salesmanName) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = username, onValueChange = { username = it }, label = { Text(strings.username) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text(strings.email) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text(strings.mobileNumber) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = territory, onValueChange = { territory = it }, label = { Text(strings.territory) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = target, onValueChange = { target = it }, label = { Text(strings.monthlyTarget) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text(if (isActive) strings.active else strings.inactive)
                        Switch(checked = isActive, onCheckedChange = { isActive = it })
                    }
                    err?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (name.isBlank() || username.length < 2 || !email.contains("@") || phone.length < 6 || territory.isBlank()) {
                        err = "Please fill all required salesman fields."
                    } else {
                        onSave(
                            editing?.id,
                            SalesmanRecord(
                                name = name.trim(),
                                username = username.trim(),
                                email = email.trim(),
                                phone = phone.trim(),
                                territory = territory.trim(),
                                monthlyTarget = target.toDoubleOrNull() ?: 0.0,
                                status = if (isActive) "ACTIVE" else "INACTIVE"
                            )
                        ) { showForm = false }
                    }
                }) { Text(strings.save) }
            },
            dismissButton = { TextButton(onClick = { showForm = false }) { Text(strings.cancel) } }
        )
    }
}
