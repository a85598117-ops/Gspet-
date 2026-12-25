package com.example.ui.admin

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.Formatters
import com.example.core.LocalAppStrings
import com.example.data.Product
import com.example.data.ProductCategories
import com.example.data.UiState
import com.example.ui.components.CenteredErrorState
import com.example.ui.components.CenteredLoadingState
import com.example.ui.components.EmptyListState
import com.example.ui.components.PricePairRow
import com.example.ui.components.ProductThumbnail
import com.example.ui.components.StockBadge
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun AdminProductsScreen(
    productsState: UiState<List<Product>>,
    onSaveProduct: (String?, Product, () -> Unit) -> Unit,
    onAdjustStock: (String, Long) -> Unit,
    onDeleteProduct: (String) -> Unit,
    onSeedStarterCatalog: () -> Unit
) {
    val strings = LocalAppStrings.current
    var search by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("ALL") }
    var lowStockOnly by remember { mutableStateOf(false) }
    var editingProduct by remember { mutableStateOf<Product?>(null) }
    var showForm by remember { mutableStateOf(false) }
    var deletingProduct by remember { mutableStateOf<Product?>(null) }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = { editingProduct = null; showForm = true },
                modifier = Modifier.testTag("add_product_fab")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = strings.addProduct)
            }
        }
    ) { inner ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = inner.calculateBottomPadding())
        ) {
            // Search & Filter header
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text(strings.searchProducts) },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("admin_product_search")
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = selectedCategory == "ALL" && !lowStockOnly,
                        onClick = { selectedCategory = "ALL"; lowStockOnly = false },
                        label = { Text(strings.allCategories) }
                    )
                    FilterChip(
                        selected = lowStockOnly,
                        onClick = { lowStockOnly = !lowStockOnly },
                        label = { Text(strings.lowStockOnly) }
                    )
                    ProductCategories.ALL.forEach { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = if (selectedCategory == cat) "ALL" else cat },
                            label = { Text(cat) }
                        )
                    }
                }
            }

            when (productsState) {
                is UiState.Loading -> CenteredLoadingState()
                is UiState.Error -> CenteredErrorState(productsState.message)
                is UiState.Success -> {
                    val filtered = remember(productsState.data, search, selectedCategory, lowStockOnly) {
                        productsState.data.filter { p ->
                            val matchesSearch = search.isBlank() ||
                                p.name.contains(search, true) ||
                                p.brand.contains(search, true) ||
                                p.sku.contains(search, true)
                            val matchesCat = selectedCategory == "ALL" || p.category == selectedCategory
                            val matchesStock = !lowStockOnly || p.stockQty <= p.lowStockThreshold
                            matchesSearch && matchesCat && matchesStock
                        }
                    }

                    if (filtered.isEmpty()) {
                        EmptyListState(
                            message = strings.noProductsYet,
                            icon = Icons.Outlined.Inventory2,
                            actionLabel = if (productsState.data.isEmpty()) strings.loadStarterCatalog else null,
                            onAction = if (productsState.data.isEmpty()) onSeedStarterCatalog else null
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 92.dp, top = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(filtered, key = { it.id }) { p ->
                                AdminProductCard(
                                    product = p,
                                    onEdit = { editingProduct = p; showForm = true },
                                    onDelete = { deletingProduct = p },
                                    onAdjustStock = { delta ->
                                        onAdjustStock(p.id, (p.stockQty + delta).coerceAtLeast(0L))
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showForm) {
        ProductFormDialog(
            initial = editingProduct,
            onDismiss = { showForm = false },
            onSave = { prod ->
                onSaveProduct(editingProduct?.id, prod) { showForm = false }
            }
        )
    }

    deletingProduct?.let { prod ->
        AlertDialog(
            onDismissRequest = { deletingProduct = null },
            title = { Text(strings.deleteProduct) },
            text = { Text("Delete \"${prod.name}\" (${prod.brand})?") },
            confirmButton = {
                Button(onClick = { onDeleteProduct(prod.id); deletingProduct = null }) {
                    Text(strings.delete)
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingProduct = null }) { Text(strings.cancel) }
            }
        )
    }
}

@Composable
private fun AdminProductCard(
    product: Product,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onAdjustStock: (Long) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ProductThumbnail(
                    imageUrl = product.imageUrl,
                    category = product.category,
                    contentDescription = product.name,
                    size = 72.dp
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = product.brand.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = product.name,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${product.category} · ${product.unit}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(4.dp))
                    PricePairRow(mrp = product.mrp, sellingPrice = product.sellingPrice)
                    Text(
                        text = "Cost: ${Formatters.rupee(product.purchasePrice)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                StockBadge(product.stockQty, product.lowStockThreshold)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { onAdjustStock(-1L) }) {
                        Icon(Icons.Rounded.Remove, contentDescription = "Decrease stock", modifier = Modifier.size(20.dp))
                    }
                    IconButton(onClick = { onAdjustStock(1L) }) {
                        Icon(Icons.Rounded.Add, contentDescription = "Increase stock", modifier = Modifier.size(20.dp))
                    }
                    IconButton(onClick = onEdit) {
                        Icon(Icons.Outlined.Edit, contentDescription = "Edit product", modifier = Modifier.size(20.dp))
                    }
                    IconButton(onClick = onDelete) {
                        Icon(
                            Icons.Outlined.DeleteOutline,
                            contentDescription = "Delete product",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProductFormDialog(
    initial: Product?,
    onDismiss: () -> Unit,
    onSave: (Product) -> Unit
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var name by remember { mutableStateOf(initial?.name ?: "") }
    var brand by remember { mutableStateOf(initial?.brand ?: "") }
    var category by remember { mutableStateOf(initial?.category ?: ProductCategories.ALL.first()) }
    var catExpanded by remember { mutableStateOf(false) }
    var unit by remember { mutableStateOf(initial?.unit ?: "1kg") }
    var sku by remember { mutableStateOf(initial?.sku ?: "") }
    var mrp by remember { mutableStateOf(initial?.mrp?.takeIf { it > 0 }?.toString() ?: "") }
    var purchase by remember { mutableStateOf(initial?.purchasePrice?.takeIf { it > 0 }?.toString() ?: "") }
    var selling by remember { mutableStateOf(initial?.sellingPrice?.takeIf { it > 0 }?.toString() ?: "") }
    var stock by remember { mutableStateOf(initial?.stockQty?.toString() ?: "10") }
    var lowLimit by remember { mutableStateOf(initial?.lowStockThreshold?.toString() ?: "10") }
    var imageUrl by remember { mutableStateOf(initial?.imageUrl ?: "") }
    var description by remember { mutableStateOf(initial?.description ?: "") }
    var formError by remember { mutableStateOf<String?>(null) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val compressed = withContext(Dispatchers.IO) {
                    Formatters.compressUriToDataUri(context, uri)
                }
                if (compressed != null) imageUrl = compressed
                else formError = "Could not process selected photo."
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) strings.addProduct else strings.editProduct) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    ProductThumbnail(imageUrl = imageUrl, category = category, contentDescription = "Preview", size = 56.dp)
                    OutlinedButton(
                        onClick = {
                            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }
                    ) {
                        Icon(Icons.Outlined.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.pickFromGallery)
                    }
                }
                OutlinedTextField(
                    value = imageUrl.takeIf { !it.startsWith("data:image") } ?: "",
                    onValueChange = { imageUrl = it },
                    label = { Text(strings.imageUrlOptional) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(strings.productName) }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("product_name_input"))
                OutlinedTextField(value = brand, onValueChange = { brand = it }, label = { Text(strings.brand) }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("product_brand_input"))
                ExposedDropdownMenuBox(expanded = catExpanded, onExpandedChange = { catExpanded = !catExpanded }) {
                    OutlinedTextField(
                        value = category,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text(strings.category) },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = catExpanded) },
                        modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = catExpanded, onDismissRequest = { catExpanded = false }) {
                        ProductCategories.ALL.forEach { c ->
                            DropdownMenuItem(text = { Text(c) }, onClick = { category = c; catExpanded = false })
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = unit, onValueChange = { unit = it }, label = { Text(strings.unit) }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = sku, onValueChange = { sku = it }, label = { Text("SKU") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = mrp, onValueChange = { mrp = it }, label = { Text(strings.mrp) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = purchase, onValueChange = { purchase = it }, label = { Text(strings.purchasePrice) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = selling, onValueChange = { selling = it }, label = { Text(strings.sellingPrice) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = stock, onValueChange = { stock = it }, label = { Text(strings.stockQty) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = lowLimit, onValueChange = { lowLimit = it }, label = { Text(strings.lowStockLimit) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text(strings.description) }, maxLines = 3, modifier = Modifier.fillMaxWidth())
                formError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val mrpV = mrp.toDoubleOrNull()
                    val purV = purchase.toDoubleOrNull()
                    val selV = selling.toDoubleOrNull()
                    val stkV = stock.toLongOrNull()
                    if (name.isBlank() || brand.isBlank() || mrpV == null || purV == null || selV == null || stkV == null) {
                        formError = "Please fill name, brand, prices & stock."
                    } else {
                        onSave(
                            Product(
                                name = name.trim(),
                                brand = brand.trim(),
                                category = category,
                                unit = unit.trim().ifBlank { "1 unit" },
                                sku = sku.trim(),
                                mrp = mrpV,
                                purchasePrice = purV,
                                sellingPrice = selV,
                                stockQty = stkV,
                                lowStockThreshold = lowLimit.toLongOrNull() ?: 10L,
                                imageUrl = imageUrl.trim(),
                                description = description.trim(),
                                status = initial?.status ?: "ACTIVE"
                            )
                        )
                    }
                },
                modifier = Modifier.testTag("save_product_button")
            ) { Text(strings.save) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
        }
    )
}
