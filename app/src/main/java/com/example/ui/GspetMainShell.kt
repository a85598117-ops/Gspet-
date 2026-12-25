package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.AppLanguage
import com.example.core.LocalAppStrings
import com.example.data.UiState
import com.example.data.UserRole
import com.example.ui.admin.AdminDashboardScreen
import com.example.ui.admin.AdminMoreScreen
import com.example.ui.admin.AdminOrdersScreen
import com.example.ui.admin.AdminProductsScreen
import com.example.ui.components.CenteredErrorState
import com.example.ui.components.CenteredLoadingState
import com.example.ui.components.GspetLogoBadge
import com.example.ui.salesman.SalesmanCatalogScreen
import com.example.ui.salesman.SalesmanCustomersScreen
import com.example.ui.salesman.SalesmanHomeScreen
import com.example.ui.salesman.SalesmanOrdersScreen
import com.example.ui.viewmodel.GspetViewModel

private data class NavDest(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GspetMainShell(
    viewModel: GspetViewModel,
    language: AppLanguage,
    onToggleLanguage: () -> Unit,
    onSignOut: () -> Unit
) {
    val strings = LocalAppStrings.current
    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val productsState by viewModel.productsState.collectAsStateWithLifecycle()
    val customersState by viewModel.customersState.collectAsStateWithLifecycle()
    val ordersState by viewModel.ordersState.collectAsStateWithLifecycle()
    val salesmenState by viewModel.salesmenState.collectAsStateWithLifecycle()
    val adminPreviewSalesman by viewModel.adminPreviewSalesman.collectAsStateWithLifecycle()
    val cart by viewModel.cart.collectAsStateWithLifecycle()
    val selectedCustomerId by viewModel.selectedCustomerId.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(Unit) {
        viewModel.events.collect { msg -> snackbarHostState.showSnackbar(msg) }
    }

    val profile = (profileState as? UiState.Success)?.data
    val isRealAdmin = profile?.let { UserRole.from(it.role) == UserRole.ADMIN } ?: false
    // Strictly enforced: Salesman accounts NEVER see Admin panel even if state changed
    val showAdminUi = isRealAdmin && !adminPreviewSalesman

    var adminTab by remember { mutableIntStateOf(0) }
    var adminMoreInitialTab by remember { mutableIntStateOf(0) }
    var salesmanTab by remember { mutableIntStateOf(0) }

    val activeTab = if (showAdminUi) adminTab else salesmanTab
    if (activeTab != 0) {
        BackHandler {
            if (showAdminUi) adminTab = 0 else salesmanTab = 0
        }
    }

    val adminDests = listOf(
        NavDest(strings.navDashboard, Icons.Rounded.Dashboard, Icons.Outlined.Dashboard),
        NavDest(strings.navProducts, Icons.Rounded.Inventory2, Icons.Outlined.Inventory2),
        NavDest(strings.navOrders, Icons.Rounded.ReceiptLong, Icons.Outlined.ReceiptLong),
        NavDest(strings.navMore, Icons.Rounded.Menu, Icons.Outlined.Menu)
    )
    val salesmanDests = listOf(
        NavDest(strings.navHome, Icons.Rounded.Home, Icons.Outlined.Home),
        NavDest(strings.navCatalog, Icons.Rounded.Storefront, Icons.Outlined.Storefront),
        NavDest(strings.navOrders, Icons.Rounded.ReceiptLong, Icons.Outlined.ReceiptLong),
        NavDest(strings.navCustomers, Icons.Rounded.Groups, Icons.Outlined.Groups)
    )
    val dests = if (showAdminUi) adminDests else salesmanDests

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    ),
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            GspetLogoBadge(size = 32.dp)
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "GSPET",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (showAdminUi) strings.adminPanel else strings.salesmanPanel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    },
                    actions = {
                        if (isRealAdmin) {
                            IconButton(
                                onClick = {
                                    viewModel.setAdminPreviewSalesman(!adminPreviewSalesman)
                                },
                                modifier = Modifier.testTag("toggle_role_preview_btn")
                            ) {
                                Icon(
                                    Icons.Outlined.SwapHoriz,
                                    contentDescription = if (adminPreviewSalesman) strings.backToAdmin else strings.previewSalesman,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        Surface(
                            onClick = onToggleLanguage,
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.testTag("shell_language_toggle")
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = language.badge,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        IconButton(
                            onClick = onSignOut,
                            modifier = Modifier.testTag("sign_out_btn")
                        ) {
                            Icon(Icons.AutoMirrored.Outlined.Logout, contentDescription = strings.signOut)
                        }
                    }
                )
            },
            bottomBar = {
                if (!useRail && profileState is UiState.Success) {
                    NavigationBar {
                        dests.forEachIndexed { idx, d ->
                            val selected = activeTab == idx
                            NavigationBarItem(
                                selected = selected,
                                onClick = { if (showAdminUi) adminTab = idx else salesmanTab = idx },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) d.selectedIcon else d.unselectedIcon,
                                        contentDescription = d.label,
                                        modifier = Modifier.size(22.dp)
                                    )
                                },
                                label = { Text(d.label, maxLines = 1) }
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail && profileState is UiState.Success) {
                    NavigationRail(modifier = Modifier.fillMaxHeight()) {
                        dests.forEachIndexed { idx, d ->
                            val selected = activeTab == idx
                            NavigationRailItem(
                                selected = selected,
                                onClick = { if (showAdminUi) adminTab = idx else salesmanTab = idx },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) d.selectedIcon else d.unselectedIcon,
                                        contentDescription = d.label
                                    )
                                },
                                label = { Text(d.label) }
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 900.dp),
                    contentAlignment = Alignment.TopCenter
                ) {
                    when (val pState = profileState) {
                        is UiState.Loading -> CenteredLoadingState()
                        is UiState.Error -> CenteredErrorState(pState.message, onRetry = { viewModel.loadProfile() })
                        is UiState.Success -> {
                            val userName = pState.data.displayName
                            if (showAdminUi) {
                                when (adminTab) {
                                    0 -> AdminDashboardScreen(
                                        productsState = productsState,
                                        customersState = customersState,
                                        ordersState = ordersState,
                                        adminName = userName,
                                        onGoToProducts = { adminTab = 1 },
                                        onGoToOrders = { adminTab = 2 },
                                        onGoToReports = { adminMoreInitialTab = 0; adminTab = 3 },
                                        onSeedStarterCatalog = { viewModel.seedStarterCatalog() }
                                    )
                                    1 -> AdminProductsScreen(
                                        productsState = productsState,
                                        onSaveProduct = { id, p, done -> viewModel.saveProduct(id, p, done) },
                                        onAdjustStock = { id, qty -> viewModel.adjustStock(id, qty) },
                                        onDeleteProduct = { id -> viewModel.deleteProduct(id) },
                                        onSeedStarterCatalog = { viewModel.seedStarterCatalog() }
                                    )
                                    2 -> AdminOrdersScreen(
                                        ordersState = ordersState,
                                        onApproveOrder = { viewModel.approveOrder(it) },
                                        onRejectOrder = { id, reason -> viewModel.rejectOrder(id, reason) },
                                        onMarkDelivered = { viewModel.markDelivered(it) },
                                        onUpdatePayment = { id, paid, finalAmt -> viewModel.updatePayment(id, paid, finalAmt) }
                                    )
                                    3 -> AdminMoreScreen(
                                        productsState = productsState,
                                        customersState = customersState,
                                        ordersState = ordersState,
                                        salesmenState = salesmenState,
                                        onSaveSalesman = { id, rec, done -> viewModel.saveSalesman(id, rec, done) },
                                        onDeleteSalesman = { viewModel.deleteSalesman(it) },
                                        onDeleteCustomer = { viewModel.deleteCustomer(it) },
                                        initialTab = adminMoreInitialTab
                                    )
                                }
                            } else {
                                when (salesmanTab) {
                                    0 -> SalesmanHomeScreen(
                                        salesmanName = userName,
                                        ordersState = ordersState,
                                        onCreateOrder = { salesmanTab = 1 },
                                        onViewOrders = { salesmanTab = 2 }
                                    )
                                    1 -> SalesmanCatalogScreen(
                                        productsState = productsState,
                                        customersState = customersState,
                                        cart = cart,
                                        selectedCustomerId = selectedCustomerId,
                                        onSetCartQty = { pid, qty -> viewModel.setCartQty(pid, qty) },
                                        onSelectCustomer = { viewModel.selectCustomer(it) },
                                        onGoToAddCustomer = { salesmanTab = 3 },
                                        onSubmitOrder = { cust, prods, disc, notes, done ->
                                            viewModel.submitOrder(cust, prods, disc, notes) {
                                                done()
                                                salesmanTab = 2
                                            }
                                        }
                                    )
                                    2 -> SalesmanOrdersScreen(ordersState = ordersState)
                                    3 -> SalesmanCustomersScreen(
                                        customersState = customersState,
                                        ordersState = ordersState,
                                        onSaveCustomer = { id, cust, done -> viewModel.saveCustomer(id, cust, done) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
