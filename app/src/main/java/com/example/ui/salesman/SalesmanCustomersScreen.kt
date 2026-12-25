package com.example.ui.salesman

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.Formatters
import com.example.core.LocalAppStrings
import com.example.data.Customer
import com.example.data.Order
import com.example.data.UiState
import com.example.ui.components.CenteredErrorState
import com.example.ui.components.CenteredLoadingState
import com.example.ui.components.EmptyListState
import com.example.ui.components.MonoIdTag
import com.example.ui.components.OrderStatusPill
import com.example.ui.theme.JetBrainsMonoFontFamily

@Composable
fun SalesmanCustomersScreen(
    customersState: UiState<List<Customer>>,
    ordersState: UiState<List<Order>>,
    onSaveCustomer: (String?, Customer, (String) -> Unit) -> Unit
) {
    val strings = LocalAppStrings.current
    var showForm by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Customer?>(null) }
    var historyCustomer by remember { mutableStateOf<Customer?>(null) }

    val orders = (ordersState as? UiState.Success)?.data ?: emptyList()

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = { editing = null; showForm = true },
                modifier = Modifier.testTag("add_customer_fab")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = strings.addCustomer)
            }
        }
    ) { inner ->
        Column(modifier = Modifier.fillMaxSize().padding(bottom = inner.calculateBottomPadding())) {
            when (customersState) {
                is UiState.Loading -> CenteredLoadingState()
                is UiState.Error -> CenteredErrorState(customersState.message)
                is UiState.Success -> {
                    if (customersState.data.isEmpty()) {
                        EmptyListState(
                            message = strings.noCustomersYet,
                            icon = Icons.Outlined.Groups,
                            actionLabel = strings.addCustomer,
                            onAction = { editing = null; showForm = true }
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 92.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(customersState.data, key = { it.id }) { c ->
                                val cOrders = orders.filter { it.customerId == c.id }
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(c.name, style = MaterialTheme.typography.titleSmall)
                                            if (c.businessName.isNotBlank()) {
                                                Text(c.businessName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                                            }
                                            Text(c.mobile, style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily))
                                            Text(
                                                "${c.address}${if (c.city.isNotBlank()) ", ${c.city}" else ""}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 2
                                            )
                                            if (c.gstNumber.isNotBlank()) {
                                                Text("GST: ${c.gstNumber}", style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily))
                                            }
                                            Spacer(Modifier.height(2.dp))
                                            Text(
                                                "${cOrders.size} orders · ${Formatters.rupee(cOrders.sumOf { it.finalAmount })}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        IconButton(onClick = { historyCustomer = c }) {
                                            Icon(Icons.Outlined.History, contentDescription = strings.orderHistory)
                                        }
                                        IconButton(onClick = { editing = c; showForm = true }) {
                                            Icon(Icons.Outlined.Edit, contentDescription = strings.editCustomer)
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

    if (showForm) {
        CustomerFormDialog(
            initial = editing,
            onDismiss = { showForm = false },
            onSave = { cust -> onSaveCustomer(editing?.id, cust) { showForm = false } }
        )
    }

    historyCustomer?.let { c ->
        val hist = orders.filter { it.customerId == c.id }
        AlertDialog(
            onDismissRequest = { historyCustomer = null },
            title = { Text("${c.name} · ${strings.orderHistory}") },
            text = {
                if (hist.isEmpty()) {
                    Text(strings.noOrdersYet, style = MaterialTheme.typography.bodyMedium)
                } else {
                    Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        hist.forEach { o ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        MonoIdTag(o.orderNumber)
                                        Text(Formatters.shortDate(o.orderDateMillis), style = MaterialTheme.typography.bodySmall)
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(Formatters.rupee(o.finalAmount), style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFontFamily))
                                        OrderStatusPill(o.orderStatus)
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { historyCustomer = null }) { Text("OK") } }
        )
    }
}

@Composable
private fun CustomerFormDialog(
    initial: Customer?,
    onDismiss: () -> Unit,
    onSave: (Customer) -> Unit
) {
    val strings = LocalAppStrings.current
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var shop by remember { mutableStateOf(initial?.businessName ?: "") }
    var mobile by remember { mutableStateOf(initial?.mobile ?: "") }
    var address by remember { mutableStateOf(initial?.address ?: "") }
    var city by remember { mutableStateOf(initial?.city ?: "") }
    var gst by remember { mutableStateOf(initial?.gstNumber ?: "") }
    var err by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) strings.addCustomer else strings.editCustomer) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(strings.customerName) }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("customer_name_input"))
                OutlinedTextField(value = shop, onValueChange = { shop = it }, label = { Text(strings.shopName) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = mobile, onValueChange = { mobile = it }, label = { Text(strings.mobileNumber) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true, modifier = Modifier.fillMaxWidth().testTag("customer_mobile_input"))
                OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text(strings.address) }, maxLines = 2, modifier = Modifier.fillMaxWidth().testTag("customer_address_input"))
                OutlinedTextField(value = city, onValueChange = { city = it }, label = { Text(strings.city) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = gst, onValueChange = { gst = it.uppercase() }, label = { Text(strings.gstNumber) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                err?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isBlank() || mobile.trim().length < 7 || address.trim().length < 2) {
                        err = "Enter name, valid mobile number, and address."
                    } else {
                        onSave(
                            Customer(
                                name = name.trim(),
                                businessName = shop.trim(),
                                mobile = mobile.trim(),
                                address = address.trim(),
                                city = city.trim(),
                                gstNumber = gst.trim().uppercase()
                            )
                        )
                    }
                },
                modifier = Modifier.testTag("save_customer_button")
            ) { Text(strings.save) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(strings.cancel) } }
    )
}
