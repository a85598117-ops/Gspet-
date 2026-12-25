package com.example.data

import com.example.core.Formatters
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

private const val BOOTSTRAPPED_ADMIN_EMAIL = "anishk802211@gmail.com"

class GspetRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google to continue.")

    private fun isBootstrappedAdmin(): Boolean {
        val user = auth.currentUser ?: return false
        return user.isEmailVerified &&
            user.email?.equals(BOOTSTRAPPED_ADMIN_EMAIL, ignoreCase = true) == true
    }

    private fun <T> Flow<T>.logFirestoreErrors(
        uid: String,
        operationType: OperationType,
        path: String
    ): Flow<T> = catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: (error as? Exception)
        if (rootError != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(rootError, operationType, path)
        }
        throw error
    }

    suspend fun ensureUserProfile(): Result<UserProfile> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val user = auth.currentUser!!
        val docRef = db.collection("users").document(uid)
        return try {
            val isAdminDoc = try {
                db.collection("admins").document(uid).get().await().exists()
            } catch (_: Exception) {
                false
            }
            val isAdminUser = isBootstrappedAdmin() || isAdminDoc
            val snapshot = docRef.get().await()
            if (snapshot.exists()) {
                val existing = snapshot.toObject(
                    UserProfile::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ) ?: UserProfile(userId = uid)
                val effectiveRole = if (isAdminUser) UserRole.ADMIN.value else existing.role
                if (isAdminUser && existing.role != UserRole.ADMIN.value) {
                    docRef.update(
                        mapOf(
                            "role" to UserRole.ADMIN.value,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
                Result.success(existing.copy(role = effectiveRole))
            } else {
                val role = if (isAdminUser) UserRole.ADMIN.value else UserRole.SALESMAN.value
                val displayName = (user.displayName ?: user.email?.substringBefore("@") ?: "GSPET User")
                    .take(100)
                    .ifBlank { "GSPET User" }
                val email = (user.email ?: "user@gspet.in").take(160)
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to displayName,
                    "email" to email,
                    "role" to role,
                    "status" to "ACTIVE",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
                Result.success(
                    UserProfile(
                        id = uid,
                        userId = uid,
                        displayName = displayName,
                        email = email,
                        role = role,
                        status = "ACTIVE"
                    )
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    // --- Real-time Observers ---
    fun observeProducts(isAdmin: Boolean): Flow<List<Product>> = flow {
        val uid = requireUserId()
        val query = if (isAdmin) {
            db.collection("products")
        } else {
            db.collection("products").whereEqualTo("status", "ACTIVE")
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(Product::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.name.lowercase() }
                }
                .logFirestoreErrors(uid, OperationType.LIST, "products")
        )
    }

    fun observeCustomers(isAdmin: Boolean): Flow<List<Customer>> = flow {
        val uid = requireUserId()
        val query = if (isAdmin) {
            db.collection("customers")
        } else {
            db.collection("customers").whereEqualTo("createdByUid", uid)
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(Customer::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.name.lowercase() }
                }
                .logFirestoreErrors(uid, OperationType.LIST, "customers")
        )
    }

    fun observeOrders(isAdmin: Boolean): Flow<List<Order>> = flow {
        val uid = requireUserId()
        val query = if (isAdmin) {
            db.collection("orders")
        } else {
            db.collection("orders").whereEqualTo("salesmanUid", uid)
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(Order::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.orderDateMillis }
                }
                .logFirestoreErrors(uid, OperationType.LIST, "orders")
        )
    }

    fun observeSalesmen(isAdmin: Boolean): Flow<List<SalesmanRecord>> = flow {
        val uid = requireUserId()
        val query = if (isAdmin) {
            db.collection("salesmen")
        } else {
            db.collection("salesmen").whereEqualTo("linkedUserId", uid)
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(SalesmanRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.name.lowercase() }
                }
                .logFirestoreErrors(uid, OperationType.LIST, "salesmen")
        )
    }

    // --- Products CRUD (Admin Only) ---
    suspend fun saveProduct(existingId: String?, product: Product): Result<Unit> {
        var path = "products"
        return try {
            val uid = requireUserId()
            val cleanName = product.name.trim().take(140)
            val cleanBrand = product.brand.trim().take(80)
            val cleanUnit = product.unit.trim().ifBlank { "1 unit" }.take(40)
            require(cleanName.isNotEmpty()) { "Product name is required." }
            require(cleanBrand.isNotEmpty()) { "Brand is required." }
            require(product.mrp >= 0.0 && product.sellingPrice >= 0.0 && product.purchasePrice >= 0.0) {
                "Prices must be 0 or higher."
            }
            require(product.stockQty >= 0L) { "Stock quantity cannot be negative." }

            val docRef = if (existingId.isNullOrBlank()) {
                db.collection("products").document()
            } else {
                db.collection("products").document(existingId)
            }
            path = docRef.path

            val cleanSku = product.sku.trim().take(60)
            val cleanDesc = product.description.trim().take(600)
            val cleanImage = product.imageUrl.trim().take(150000)
            val safeCategory = if (product.category in ProductCategories.ALL) product.category else "Dog Food"

            if (existingId.isNullOrBlank()) {
                val payload = mapOf(
                    "name" to cleanName,
                    "brand" to cleanBrand,
                    "category" to safeCategory,
                    "sku" to cleanSku.ifEmpty { null },
                    "unit" to cleanUnit,
                    "mrp" to product.mrp,
                    "purchasePrice" to product.purchasePrice,
                    "sellingPrice" to product.sellingPrice,
                    "stockQty" to product.stockQty,
                    "lowStockThreshold" to product.lowStockThreshold.coerceIn(0L, 100000L),
                    "imageUrl" to cleanImage.ifEmpty { null },
                    "description" to cleanDesc.ifEmpty { null },
                    "status" to if (product.status == "INACTIVE") "INACTIVE" else "ACTIVE",
                    "createdByUid" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
            } else {
                val updates = mutableMapOf<String, Any>(
                    "name" to cleanName,
                    "brand" to cleanBrand,
                    "category" to safeCategory,
                    "unit" to cleanUnit,
                    "mrp" to product.mrp,
                    "purchasePrice" to product.purchasePrice,
                    "sellingPrice" to product.sellingPrice,
                    "stockQty" to product.stockQty,
                    "lowStockThreshold" to product.lowStockThreshold.coerceIn(0L, 100000L),
                    "status" to if (product.status == "INACTIVE") "INACTIVE" else "ACTIVE",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (cleanSku.isNotEmpty()) updates["sku"] = cleanSku
                if (cleanDesc.isNotEmpty()) updates["description"] = cleanDesc
                if (cleanImage.isNotEmpty()) updates["imageUrl"] = cleanImage
                docRef.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (existingId.isNullOrBlank()) OperationType.CREATE else OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adjustProductStock(productId: String, newStockQty: Long): Result<Unit> {
        val path = "products/$productId"
        return try {
            requireUserId()
            require(productId.isNotBlank() && newStockQty >= 0L) { "Invalid stock quantity." }
            db.collection("products").document(productId).update(
                mapOf(
                    "stockQty" to newStockQty,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteProduct(productId: String): Result<Unit> {
        val path = "products/$productId"
        return try {
            requireUserId()
            db.collection("products").document(productId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun seedStarterCatalog(): Result<Unit> {
        return try {
            val uid = requireUserId()
            val batch = db.batch()
            val starters = listOf(
                Product(name = "Focus Puppy Super Premium", brand = "Drools", category = "Dog Food", sku = "DR-FP-3K", unit = "3kg", mrp = 1150.0, purchasePrice = 820.0, sellingPrice = 980.0, stockQty = 45, lowStockThreshold = 10, description = "Complete balanced nutrition for puppies with real chicken."),
                Product(name = "Adult Chicken & Vegetables", brand = "Pedigree", category = "Dog Food", sku = "PD-ACV-3K", unit = "3kg", mrp = 799.0, purchasePrice = 590.0, sellingPrice = 695.0, stockQty = 60, lowStockThreshold = 12, description = "Everyday dry dog food for strong immunity & shiny coat."),
                Product(name = "Maxi Adult Dry Food", brand = "Royal Canin", category = "Dog Food", sku = "RC-MA-4K", unit = "4kg", mrp = 3250.0, purchasePrice = 2480.0, sellingPrice = 2890.0, stockQty = 8, lowStockThreshold = 10, description = "Tailored nutrition for large breed adult dogs."),
                Product(name = "Ocean Fish Adult Cat Food", brand = "Whiskas", category = "Cat Food", sku = "WH-OF-1.2K", unit = "1.2kg", mrp = 460.0, purchasePrice = 340.0, sellingPrice = 405.0, stockQty = 38, lowStockThreshold = 10, description = "Omega 3 & 6 enriched crunchy pockets for adult cats."),
                Product(name = "Real Chicken Jerky Treats", brand = "Meat Up", category = "Treats", sku = "MU-CJ-150G", unit = "150g", mrp = 249.0, purchasePrice = 155.0, sellingPrice = 205.0, stockQty = 75, lowStockThreshold = 15, description = "High-protein dog training jerky strips."),
                Product(name = "Erina-EP Herbal Shampoo", brand = "Himalaya", category = "Grooming", sku = "HM-EEP-200M", unit = "200ml", mrp = 290.0, purchasePrice = 200.0, sellingPrice = 250.0, stockQty = 6, lowStockThreshold = 10, description = "Anti-tick & flea herbal grooming shampoo for pets."),
                Product(name = "Calcipet Calcium Syrup", brand = "Virbac", category = "Health & Care", sku = "VB-CAL-200M", unit = "200ml", mrp = 240.0, purchasePrice = 165.0, sellingPrice = 210.0, stockQty = 30, lowStockThreshold = 8, description = "Bone & teeth strength supplement for dogs & cats."),
                Product(name = "Braided Cotton Rope Toy", brand = "Trixie", category = "Toys", sku = "TX-RP-M", unit = "Medium", mrp = 350.0, purchasePrice = 210.0, sellingPrice = 295.0, stockQty = 24, lowStockThreshold = 8, description = "Durable chew rope for dental cleaning and fetch play.")
            )
            starters.forEach { p ->
                val ref = db.collection("products").document()
                val payload = mapOf(
                    "name" to p.name,
                    "brand" to p.brand,
                    "category" to p.category,
                    "sku" to p.sku,
                    "unit" to p.unit,
                    "mrp" to p.mrp,
                    "purchasePrice" to p.purchasePrice,
                    "sellingPrice" to p.sellingPrice,
                    "stockQty" to p.stockQty,
                    "lowStockThreshold" to p.lowStockThreshold,
                    "description" to p.description,
                    "status" to "ACTIVE",
                    "createdByUid" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                batch.set(ref, payload)
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "products")
            Result.failure(e)
        }
    }

    // --- Customers CRUD ---
    suspend fun saveCustomer(existingId: String?, customer: Customer, actorName: String): Result<String> {
        var path = "customers"
        return try {
            val uid = requireUserId()
            val cleanName = customer.name.trim().take(120)
            val cleanMobile = customer.mobile.trim().take(20)
            val cleanAddress = customer.address.trim().take(300)
            require(cleanName.isNotEmpty()) { "Customer name is required." }
            require(cleanMobile.length >= 7) { "Enter a valid mobile number." }
            require(cleanAddress.length >= 2) { "Address is required." }

            val docRef = if (existingId.isNullOrBlank()) {
                db.collection("customers").document()
            } else {
                db.collection("customers").document(existingId)
            }
            path = docRef.path

            val cleanShop = customer.businessName.trim().take(140)
            val cleanCity = customer.city.trim().take(80)
            val cleanGst = customer.gstNumber.trim().uppercase().take(20)

            if (existingId.isNullOrBlank()) {
                val payload = mapOf(
                    "name" to cleanName,
                    "businessName" to cleanShop.ifEmpty { null },
                    "mobile" to cleanMobile,
                    "address" to cleanAddress,
                    "city" to cleanCity.ifEmpty { null },
                    "gstNumber" to cleanGst.ifEmpty { null },
                    "createdByUid" to uid,
                    "createdByName" to actorName.ifBlank { "GSPET User" }.take(100),
                    "totalOrders" to 0L,
                    "totalSpent" to 0.0,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
            } else {
                val updates = mutableMapOf<String, Any>(
                    "name" to cleanName,
                    "mobile" to cleanMobile,
                    "address" to cleanAddress,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (cleanShop.isNotEmpty()) updates["businessName"] = cleanShop
                if (cleanCity.isNotEmpty()) updates["city"] = cleanCity
                if (cleanGst.isNotEmpty()) updates["gstNumber"] = cleanGst
                docRef.update(updates).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (existingId.isNullOrBlank()) OperationType.CREATE else OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteCustomer(customerId: String): Result<Unit> {
        val path = "customers/$customerId"
        return try {
            requireUserId()
            db.collection("customers").document(customerId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Salesmen Management (Admin Only) ---
    suspend fun saveSalesman(existingId: String?, record: SalesmanRecord): Result<Unit> {
        var path = "salesmen"
        return try {
            val uid = requireUserId()
            val cleanName = record.name.trim().take(100)
            val cleanUsername = record.username.trim().take(60)
            val cleanEmail = record.email.trim().lowercase().take(160)
            val cleanPhone = record.phone.trim().take(20)
            val cleanTerritory = record.territory.trim().take(100)
            require(cleanName.isNotEmpty()) { "Salesman name is required." }
            require(cleanUsername.length >= 2) { "Username must be at least 2 characters." }
            require(cleanEmail.contains("@")) { "Enter a valid Google email." }
            require(cleanPhone.length >= 6) { "Enter a valid mobile number." }
            require(cleanTerritory.isNotEmpty()) { "Territory is required." }

            val docRef = if (existingId.isNullOrBlank()) {
                db.collection("salesmen").document()
            } else {
                db.collection("salesmen").document(existingId)
            }
            path = docRef.path

            val safeStatus = if (record.status == "INACTIVE") "INACTIVE" else "ACTIVE"
            if (existingId.isNullOrBlank()) {
                val payload = mapOf(
                    "name" to cleanName,
                    "username" to cleanUsername,
                    "email" to cleanEmail,
                    "phone" to cleanPhone,
                    "territory" to cleanTerritory,
                    "monthlyTarget" to record.monthlyTarget.coerceAtLeast(0.0),
                    "status" to safeStatus,
                    "linkedUserId" to record.linkedUserId.trim().take(128).ifEmpty { null },
                    "createdByUid" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
            } else {
                val updates = mutableMapOf<String, Any>(
                    "name" to cleanName,
                    "username" to cleanUsername,
                    "email" to cleanEmail,
                    "phone" to cleanPhone,
                    "territory" to cleanTerritory,
                    "monthlyTarget" to record.monthlyTarget.coerceAtLeast(0.0),
                    "status" to safeStatus,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (record.linkedUserId.isNotBlank()) updates["linkedUserId"] = record.linkedUserId.trim().take(128)
                docRef.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (existingId.isNullOrBlank()) OperationType.CREATE else OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteSalesman(salesmanId: String): Result<Unit> {
        val path = "salesmen/$salesmanId"
        return try {
            requireUserId()
            db.collection("salesmen").document(salesmanId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Orders Workflow ---
    suspend fun createOrder(
        customer: Customer,
        items: List<OrderItem>,
        discountAmount: Double,
        notes: String,
        salesmanName: String
    ): Result<String> {
        var path = "orders"
        return try {
            val uid = requireUserId()
            require(customer.id.isNotBlank()) { "Please select a valid customer." }
            require(items.isNotEmpty() && items.size <= 30) { "Order must have between 1 and 30 items." }

            val totalQty = items.sumOf { it.quantity.coerceAtLeast(1L) }
            val totalMrp = items.sumOf { it.mrp * it.quantity }
            val totalAmount = items.sumOf { it.sellingPrice * it.quantity }
            val safeDiscount = discountAmount.coerceIn(0.0, totalAmount)
            val finalAmount = (totalAmount - safeDiscount).coerceAtLeast(0.0)
            val primary = items.first()
            val orderNumber = Formatters.generateOrderNumber()

            val docRef = db.collection("orders").document()
            path = docRef.path

            val itemMaps = items.map { item ->
                mapOf(
                    "productId" to item.productId,
                    "productName" to item.productName.take(140),
                    "brand" to item.brand.take(80),
                    "quantity" to item.quantity.coerceAtLeast(1L),
                    "mrp" to item.mrp.coerceAtLeast(0.0),
                    "sellingPrice" to item.sellingPrice.coerceAtLeast(0.0),
                    "lineTotal" to (item.sellingPrice * item.quantity).coerceAtLeast(0.0)
                )
            }

            val payload = mapOf(
                "orderNumber" to orderNumber,
                "orderDateMillis" to System.currentTimeMillis(),
                "salesmanUid" to uid,
                "salesmanName" to salesmanName.ifBlank { "GSPET Sales" }.take(100),
                "customerId" to customer.id,
                "customerName" to customer.name.take(120),
                "customerMobile" to customer.mobile.take(20).ifEmpty { null },
                "customerAddress" to customer.address.take(300).ifEmpty { null },
                "customerGst" to customer.gstNumber.take(20).ifEmpty { null },
                "items" to itemMaps,
                "primaryProductName" to primary.productName.take(140),
                "primaryBrand" to primary.brand.take(80),
                "totalQuantity" to totalQty,
                "totalMrp" to totalMrp,
                "totalAmount" to totalAmount,
                "discountAmount" to safeDiscount,
                "finalAmount" to finalAmount,
                "amountPaid" to 0.0,
                "paymentStatus" to PaymentStatus.PENDING.value,
                "orderStatus" to OrderStatus.PENDING.value,
                "notes" to notes.trim().take(500).ifEmpty { null },
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            docRef.set(payload).await()
            Result.success(orderNumber)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    /**
     * Atomically approves a PENDING order, deducts stock for every ordered product,
     * and increments customer order statistics. Admin only (enforced by Firestore rules).
     */
    suspend fun approveOrderWithStockDeduction(orderId: String): Result<Unit> {
        val path = "orders/$orderId"
        return try {
            requireUserId()
            db.runTransaction { tx ->
                val orderRef = db.collection("orders").document(orderId)
                val orderSnap = tx.get(orderRef)
                val order = orderSnap.toObject(
                    Order::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ) ?: error("Order not found.")
                check(order.orderStatus == OrderStatus.PENDING.value) {
                    "Only pending orders can be approved."
                }

                // Read all product snapshots first (Firestore transaction invariant)
                val productUpdates = mutableListOf<Pair<com.google.firebase.firestore.DocumentReference, Long>>()
                for (item in order.items) {
                    if (item.productId.isBlank()) continue
                    val pRef = db.collection("products").document(item.productId)
                    val pSnap = tx.get(pRef)
                    if (pSnap.exists()) {
                        val currentStock = pSnap.getLong("stockQty") ?: 0L
                        val newStock = currentStock - item.quantity
                        check(newStock >= 0L) {
                            "Insufficient stock for ${item.productName}. Available: $currentStock, Ordered: ${item.quantity}"
                        }
                        productUpdates.add(pRef to newStock)
                    }
                }

                // Read customer snapshot before any writes
                val custRef = db.collection("customers").document(order.customerId)
                val custSnap = tx.get(custRef)

                // Perform writes
                productUpdates.forEach { (pRef, newStock) ->
                    tx.update(
                        pRef,
                        mapOf("stockQty" to newStock, "updatedAt" to FieldValue.serverTimestamp())
                    )
                }

                if (custSnap.exists()) {
                    val prevOrders = custSnap.getLong("totalOrders") ?: 0L
                    val prevSpent = custSnap.getDouble("totalSpent") ?: 0.0
                    tx.update(
                        custRef,
                        mapOf(
                            "totalOrders" to (prevOrders + 1L),
                            "totalSpent" to (prevSpent + order.finalAmount),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                tx.update(
                    orderRef,
                    mapOf(
                        "orderStatus" to OrderStatus.APPROVED.value,
                        "approvedAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun rejectOrder(orderId: String, reason: String): Result<Unit> {
        val path = "orders/$orderId"
        return try {
            requireUserId()
            val updates = mutableMapOf<String, Any>(
                "orderStatus" to OrderStatus.REJECTED.value,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (reason.isNotBlank()) updates["rejectionReason"] = reason.trim().take(300)
            db.collection("orders").document(orderId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun markOrderDelivered(orderId: String): Result<Unit> {
        val path = "orders/$orderId"
        return try {
            requireUserId()
            db.collection("orders").document(orderId).update(
                mapOf(
                    "orderStatus" to OrderStatus.DELIVERED.value,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateOrderPayment(orderId: String, amountPaid: Double, finalAmount: Double): Result<Unit> {
        val path = "orders/$orderId"
        return try {
            requireUserId()
            val safePaid = amountPaid.coerceIn(0.0, finalAmount)
            val status = when {
                safePaid <= 0.0 -> PaymentStatus.PENDING.value
                safePaid + 0.01 >= finalAmount -> PaymentStatus.PAID.value
                else -> PaymentStatus.PARTIAL.value
            }
            db.collection("orders").document(orderId).update(
                mapOf(
                    "amountPaid" to safePaid,
                    "paymentStatus" to status,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }
}
