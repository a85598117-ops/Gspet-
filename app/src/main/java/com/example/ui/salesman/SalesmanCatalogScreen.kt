package com.example.ui.salesman

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.ShoppingCartCheckout
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.Formatters
import com.example.core.LocalAppStrings
import com.example.data.Customer
import com.example.data.Product
import com.example.data.UiState
import com.example.ui.components.CenteredErrorState
import com.example.ui.components.CenteredLoadingState
import com.example.ui.components.EmptyListState
import com.example.ui.components.PricePairRow
import com.example.ui.components.ProductThumbnail
import com.example.ui.components.StockBadge
import com.example.ui.theme.JetBrainsMonoFontFamily

@Composable
fun SalesmanCatalogScreen(
    productsState: UiState<List<Product>>,
    customersState: UiState<List<Customer>>,
    cart: Map<String, Long>,
    selectedCustomerId: String?,
    onSetCartQty: (String, Long) -> Unit,
    onSelectCustomer: (String?) -> Unit,
    onGoToAddCustomer: () -> Unit,
    onSubmitOrder: (Customer, List<Product>, Double, String, () -> Unit) -> Unit
) {
    val strings = LocalAppStrings.current
    var search by remember { mutableStateOf("") }
    var showCheckout by remember { mutableStateOf(false) }

    val products = (productsState as? UiState.Success)?.data ?: emptyList()
    val customers = (customersState as? UiState.Success)?.data ?: emptyList()

    val cartTotalQty = remember(cart) { cart.values.sum() }
    val cartSubtotal = remember(cart, products) {
        cart.entries.sumOf { (pid, qty) ->
            (products.firstOrNull { it.id == pid }?.sellingPrice ?: 0.0) * qty
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text(strings.searchProducts) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .testTag("salesman_catalog_search")
            )

            when (productsState) {
                is UiState.Loading -> CenteredLoadingState()
                is UiState.Error -> CenteredErrorState(productsState.message)
                is UiState.Success -> {
                    val filtered = remember(productsState.data, search) {
                        productsState.data.filter { p ->
                            search.isBlank() ||
                                p.name.contains(search, true) ||
                                p.brand.contains(search, true) ||
                                p.category.contains(search, true)
                        }
                    }
                    if (filtered.isEmpty()) {
                        EmptyListState(strings.noProductsYet, Icons.Outlined.Inventory2)
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                end = 16.dp,
                                top = 4.dp,
                                bottom = if (cartTotalQty > 0) 104.dp else 24.dp
                            ),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(filtered, key = { it.id }) { p ->
                                val qty = cart[p.id] ?: 0L
                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(
                                        1.dp,
                                        if (qty > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        ProductThumbnail(
                                            imageUrl = p.imageUrl,
                                            category = p.category,
                                            contentDescription = p.name,
                                            size = 72.dp
                                        )
                                        Spacer(Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(p.brand.uppercase(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                            Text(p.name, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                            Text(p.unit, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            Spacer(Modifier.height(4.dp))
                                            PricePairRow(mrp = p.mrp, sellingPrice = p.sellingPrice)
                                            Spacer(Modifier.height(4.dp))
                                            StockBadge(p.stockQty, p.lowStockThreshold)
                                        }
                                        Spacer(Modifier.width(6.dp))
                                        if (qty <= 0L) {
                                            Button(
                                                onClick = { onSetCartQty(p.id, 1L) },
                                                enabled = p.stockQty > 0L,
                                                shape = RoundedCornerShape(12.dp),
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                                modifier = Modifier.height(48.dp)
                                            ) {
                                                Text(strings.addToCart)
                                            }
                                        } else {
                                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                FilledTonalIconButton(
                                                    onClick = {
                                                        if (qty < p.stockQty) onSetCartQty(p.id, qty + 1L)
                                                    }
                                                ) {
                                                    Icon(Icons.Rounded.Add, contentDescription = "Increase quantity")
                                                }
                                                Text(
                                                    qty.toString(),
                                                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFontFamily)
                                                )
                                                FilledTonalIconButton(onClick = { onSetCartQty(p.id, qty - 1L) }) {
                                                    Icon(Icons.Rounded.Remove, contentDescription = "Decrease quantity")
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

        // Sticky Cart Checkout Bar
        if (cartTotalQty > 0) {
            Surface(
                onClick = { showCheckout = true },
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.primary,
                shadowElevation = 8.dp,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(16.dp)
                    .testTag("view_cart_bar")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            "$cartTotalQty items · ${Formatters.rupee(cartSubtotal)}",
                            style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Text(
                            strings.viewCart,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(strings.createOrder, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimary)
                        Spacer(Modifier.width(6.dp))
                        Icon(Icons.Rounded.ShoppingCartCheckout, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary)
                    }
                }
            }
        }
    }

    if (showCheckout) {
        CheckoutOrderDialog(
            products = products,
            customers = customers,
            cart = cart,
            selectedCustomerId = selectedCustomerId,
            onSelectCustomer = onSelectCustomer,
            onGoToAddCustomer = { showCheckout = false; onGoToAddCustomer() },
            onDismiss = { showCheckout = false },
            onConfirm = { customer, discount, notes ->
                onSubmitOrder(customer, products, discount, notes) { showCheckout = false }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CheckoutOrderDialog(
    products: List<Product>,
    customers: List<Customer>,
    cart: Map<String, Long>,
    selectedCustomerId: String?,
    onSelectCustomer: (String?) -> Unit,
    onGoToAddCustomer: () -> Unit,
    onDismiss: () -> Unit,
    onConfirm: (Customer, Double, String) -> Unit
) {
    val strings = LocalAppStrings.current
    var expanded by remember { mutableStateOf(false) }
    var discountText by remember { mutableStateOf("0") }
    var notes by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    val selectedCustomer = customers.firstOrNull { it.id == selectedCustomerId } ?: customers.firstOrNull()
    val subtotal = cart.entries.sumOf { (pid, qty) ->
        (products.firstOrNull { it.id == pid }?.sellingPrice ?: 0.0) * qty
    }
    val discount = (discountText.toDoubleOrNull() ?: 0.0).coerceIn(0.0, subtotal)
    val finalTotal = (subtotal - discount).coerceAtLeast(0.0)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.cartSummary) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (customers.isEmpty()) {
                    Text(strings.noCustomersYet, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    Button(onClick = onGoToAddCustomer, modifier = Modifier.fillMaxWidth()) {
                        Text(strings.addCustomer)
                    }
                } else {
                    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = !expanded }) {
                        OutlinedTextField(
                            value = selectedCustomer?.let { "${it.name} (${it.mobile})" } ?: "",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text(strings.selectCustomer) },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                            modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                        )
                        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                            customers.forEach { c ->
                                DropdownMenuItem(
                                    text = { Text("${c.name} · ${c.mobile}") },
                                    onClick = { onSelectCustomer(c.id); expanded = false }
                                )
                            }
                        }
                    }
                }

                HorizontalDivider()
                cart.entries.forEach { (pid, qty) ->
                    val p = products.firstOrNull { it.id == pid } ?: return@forEach
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${p.name} × $qty", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        Text(Formatters.rupee(p.sellingPrice * qty), style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily))
                    }
                }
                HorizontalDivider()
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(strings.subtotal, style = MaterialTheme.typography.bodyMedium)
                    Text(Formatters.rupee(subtotal), style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFontFamily))
                }
                OutlinedTextField(
                    value = discountText,
                    onValueChange = { discountText = it },
                    label = { Text(strings.discount) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(strings.finalAmount, style = MaterialTheme.typography.titleMedium)
                    Text(
                        Formatters.rupee(finalTotal),
                        style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text(strings.notes) },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            Button(
                enabled = selectedCustomer != null,
                onClick = {
                    if (selectedCustomer == null) error = "Please add/select a customer first."
                    else onConfirm(selectedCustomer, discount, notes)
                },
                modifier = Modifier.testTag("submit_order_btn")
            ) { Text(strings.submitOrder) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(strings.cancel) } }
    )
}
