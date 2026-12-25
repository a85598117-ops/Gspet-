package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.Customer
import com.example.data.GspetRepository
import com.example.data.Order
import com.example.data.OrderItem
import com.example.data.Product
import com.example.data.SalesmanRecord
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.data.UserRole
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "GspetVM"
private const val STOP_TIMEOUT_MS = 5000L

@OptIn(ExperimentalCoroutinesApi::class)
class GspetViewModel(
    private val repository: GspetRepository,
    val currentUserId: String
) : ViewModel() {

    private val _profileState = MutableStateFlow<UiState<UserProfile>>(UiState.Loading)
    val profileState: StateFlow<UiState<UserProfile>> = _profileState.asStateFlow()

    // Admin can toggle into Salesman preview to test order booking; Salesmen CANNOT toggle into Admin
    private val _adminPreviewSalesman = MutableStateFlow(false)
    val adminPreviewSalesman: StateFlow<Boolean> = _adminPreviewSalesman.asStateFlow()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events: SharedFlow<String> = _events.asSharedFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    // Cart state for Salesman order creation
    private val _cart = MutableStateFlow<Map<String, Long>>(emptyMap())
    val cart: StateFlow<Map<String, Long>> = _cart.asStateFlow()

    private val _selectedCustomerId = MutableStateFlow<String?>(null)
    val selectedCustomerId: StateFlow<String?> = _selectedCustomerId.asStateFlow()

    private val authenticatedAdminState = _profileState.map { state ->
        when (state) {
            is UiState.Success -> UserRole.from(state.data.role) == UserRole.ADMIN
            else -> null
        }
    }

    val productsState: StateFlow<UiState<List<Product>>> = authenticatedAdminState
        .flatMapLatest { isAdmin ->
            if (isAdmin == null) {
                flowOf(UiState.Loading)
            } else {
                repository.observeProducts(isAdmin)
                    .map<List<Product>, UiState<List<Product>>> { UiState.Success(it) }
                    .catchUnwrapped("Failed to load products")
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val customersState: StateFlow<UiState<List<Customer>>> = authenticatedAdminState
        .flatMapLatest { isAdmin ->
            if (isAdmin == null) {
                flowOf(UiState.Loading)
            } else {
                repository.observeCustomers(isAdmin)
                    .map<List<Customer>, UiState<List<Customer>>> { UiState.Success(it) }
                    .catchUnwrapped("Failed to load customers")
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val ordersState: StateFlow<UiState<List<Order>>> = authenticatedAdminState
        .flatMapLatest { isAdmin ->
            if (isAdmin == null) {
                flowOf(UiState.Loading)
            } else {
                repository.observeOrders(isAdmin)
                    .map<List<Order>, UiState<List<Order>>> { UiState.Success(it) }
                    .catchUnwrapped("Failed to load orders")
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val salesmenState: StateFlow<UiState<List<SalesmanRecord>>> = authenticatedAdminState
        .flatMapLatest { isAdmin ->
            if (isAdmin == null) {
                flowOf(UiState.Loading)
            } else {
                repository.observeSalesmen(isAdmin)
                    .map<List<SalesmanRecord>, UiState<List<SalesmanRecord>>> { UiState.Success(it) }
                    .catchUnwrapped("Failed to load salesmen")
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    init {
        loadProfile()
    }

    fun loadProfile() {
        _profileState.value = UiState.Loading
        viewModelScope.launch {
            repository.ensureUserProfile()
                .onSuccess { profile -> _profileState.value = UiState.Success(profile) }
                .onFailure { error ->
                    _profileState.value = UiState.Error(error.localizedMessage ?: "Failed to load user profile")
                }
        }
    }

    fun setAdminPreviewSalesman(preview: Boolean) {
        val isRealAdmin = (_profileState.value as? UiState.Success)?.data?.let {
            UserRole.from(it.role) == UserRole.ADMIN
        } ?: false
        if (isRealAdmin) {
            _adminPreviewSalesman.value = preview
        }
    }

    private fun <T> kotlinx.coroutines.flow.Flow<UiState<T>>.catchUnwrapped(fallback: String) =
        catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, fallback, rootError)
            emit(UiState.Error(rootError.localizedMessage ?: fallback))
        }

    // --- Cart Management ---
    fun setCartQty(productId: String, qty: Long) {
        val current = _cart.value.toMutableMap()
        if (qty <= 0L) current.remove(productId) else current[productId] = qty.coerceAtMost(999L)
        _cart.value = current
    }

    fun clearCart() {
        _cart.value = emptyMap()
    }

    fun selectCustomer(customerId: String?) {
        _selectedCustomerId.value = customerId
    }

    // --- Mutations ---
    fun saveProduct(existingId: String?, product: Product, onDone: () -> Unit = {}) {
        runAction("Product saved") {
            repository.saveProduct(existingId, product).also { if (it.isSuccess) onDone() }
        }
    }

    fun adjustStock(productId: String, newStock: Long) {
        runAction("Stock updated") { repository.adjustProductStock(productId, newStock) }
    }

    fun deleteProduct(productId: String) {
        runAction("Product deleted") { repository.deleteProduct(productId) }
    }

    fun seedStarterCatalog() {
        runAction("Starter catalog loaded (8 products)") { repository.seedStarterCatalog() }
    }

    fun saveCustomer(existingId: String?, customer: Customer, onDone: (String) -> Unit = {}) {
        val actorName = (_profileState.value as? UiState.Success)?.data?.displayName ?: "GSPET User"
        viewModelScope.launch {
            _isBusy.value = true
            repository.saveCustomer(existingId, customer, actorName)
                .onSuccess { newId ->
                    _selectedCustomerId.value = newId
                    _events.tryEmit("Customer saved")
                    onDone(newId)
                }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Failed to save customer") }
            _isBusy.value = false
        }
    }

    fun deleteCustomer(customerId: String) {
        runAction("Customer deleted") { repository.deleteCustomer(customerId) }
    }

    fun saveSalesman(existingId: String?, record: SalesmanRecord, onDone: () -> Unit = {}) {
        runAction("Salesman account saved") {
            repository.saveSalesman(existingId, record).also { if (it.isSuccess) onDone() }
        }
    }

    fun deleteSalesman(salesmanId: String) {
        runAction("Salesman removed") { repository.deleteSalesman(salesmanId) }
    }

    fun submitOrder(
        customer: Customer,
        products: List<Product>,
        discountAmount: Double,
        notes: String,
        onDone: (String) -> Unit = {}
    ) {
        val salesmanName = (_profileState.value as? UiState.Success)?.data?.displayName ?: "GSPET Sales"
        val items = _cart.value.mapNotNull { (pid, qty) ->
            val p = products.firstOrNull { it.id == pid } ?: return@mapNotNull null
            OrderItem(
                productId = p.id,
                productName = p.name,
                brand = p.brand,
                quantity = qty,
                mrp = p.mrp,
                sellingPrice = p.sellingPrice,
                lineTotal = p.sellingPrice * qty
            )
        }
        if (items.isEmpty()) {
            _events.tryEmit("Cart is empty")
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            repository.createOrder(customer, items, discountAmount, notes, salesmanName)
                .onSuccess { orderNumber ->
                    _cart.value = emptyMap()
                    _events.tryEmit("Order $orderNumber submitted!")
                    onDone(orderNumber)
                }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Could not submit order") }
            _isBusy.value = false
        }
    }

    fun approveOrder(orderId: String) {
        runAction("Order approved & stock deducted") {
            repository.approveOrderWithStockDeduction(orderId)
        }
    }

    fun rejectOrder(orderId: String, reason: String) {
        runAction("Order rejected") { repository.rejectOrder(orderId, reason) }
    }

    fun markDelivered(orderId: String) {
        runAction("Marked as delivered") { repository.markOrderDelivered(orderId) }
    }

    fun updatePayment(orderId: String, amountPaid: Double, finalAmount: Double) {
        runAction("Payment updated") {
            repository.updateOrderPayment(orderId, amountPaid, finalAmount)
        }
    }

    private fun runAction(successMsg: String, block: suspend () -> Result<Unit>) {
        viewModelScope.launch {
            _isBusy.value = true
            block()
                .onSuccess { _events.tryEmit(successMsg) }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Action failed") }
            _isBusy.value = false
        }
    }
}
