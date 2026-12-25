package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class UserRole(val value: String) {
    ADMIN("ADMIN"),
    SALESMAN("SALESMAN");

    companion object {
        fun from(raw: String?): UserRole =
            entries.firstOrNull { it.value.equals(raw, ignoreCase = true) } ?: SALESMAN
    }
}

enum class OrderStatus(val value: String) {
    PENDING("PENDING"),
    APPROVED("APPROVED"),
    REJECTED("REJECTED"),
    DELIVERED("DELIVERED");

    companion object {
        fun from(raw: String?): OrderStatus =
            entries.firstOrNull { it.value.equals(raw, ignoreCase = true) } ?: PENDING
    }
}

enum class PaymentStatus(val value: String) {
    PENDING("PENDING"),
    PARTIAL("PARTIAL"),
    PAID("PAID");

    companion object {
        fun from(raw: String?): PaymentStatus =
            entries.firstOrNull { it.value.equals(raw, ignoreCase = true) } ?: PENDING
    }
}

enum class ReportPeriod {
    DAILY, WEEKLY, MONTHLY
}

object ProductCategories {
    val ALL = listOf(
        "Dog Food",
        "Cat Food",
        "Treats",
        "Grooming",
        "Health & Care",
        "Accessories",
        "Toys"
    )
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val phone: String = "",
    val role: String = UserRole.SALESMAN.value,
    val territory: String = "",
    val status: String = "ACTIVE",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SalesmanRecord(
    @DocumentId val id: String = "",
    val name: String = "",
    val username: String = "",
    val email: String = "",
    val phone: String = "",
    val territory: String = "",
    val monthlyTarget: Double = 0.0,
    val status: String = "ACTIVE",
    val linkedUserId: String = "",
    val createdByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Product(
    @DocumentId val id: String = "",
    val name: String = "",
    val brand: String = "",
    val category: String = "Dog Food",
    val sku: String = "",
    val unit: String = "1kg",
    val mrp: Double = 0.0,
    val purchasePrice: Double = 0.0,
    val sellingPrice: Double = 0.0,
    val stockQty: Long = 0L,
    val lowStockThreshold: Long = 10L,
    val imageUrl: String = "",
    val description: String = "",
    val status: String = "ACTIVE",
    val createdByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val isOutOfStockFlag: Boolean get() = stockQty <= 0L
    val isLowStockFlag: Boolean get() = stockQty in 1..lowStockThreshold
}

@Keep
@IgnoreExtraProperties
data class Customer(
    @DocumentId val id: String = "",
    val name: String = "",
    val businessName: String = "",
    val mobile: String = "",
    val address: String = "",
    val city: String = "",
    val gstNumber: String = "",
    val createdByUid: String = "",
    val createdByName: String = "",
    val totalOrders: Long = 0L,
    val totalSpent: Double = 0.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class OrderItem(
    val productId: String = "",
    val productName: String = "",
    val brand: String = "",
    val quantity: Long = 1L,
    val mrp: Double = 0.0,
    val sellingPrice: Double = 0.0,
    val lineTotal: Double = 0.0
)

@Keep
@IgnoreExtraProperties
data class Order(
    @DocumentId val id: String = "",
    val orderNumber: String = "",
    val orderDateMillis: Long = 0L,
    val salesmanUid: String = "",
    val salesmanName: String = "",
    val customerId: String = "",
    val customerName: String = "",
    val customerMobile: String = "",
    val customerAddress: String = "",
    val customerGst: String = "",
    val items: List<OrderItem> = emptyList(),
    val primaryProductName: String = "",
    val primaryBrand: String = "",
    val totalQuantity: Long = 0L,
    val totalMrp: Double = 0.0,
    val totalAmount: Double = 0.0,
    val discountAmount: Double = 0.0,
    val finalAmount: Double = 0.0,
    val amountPaid: Double = 0.0,
    val paymentStatus: String = PaymentStatus.PENDING.value,
    val orderStatus: String = OrderStatus.PENDING.value,
    val notes: String = "",
    val rejectionReason: String = "",
    @ServerTimestamp val approvedAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val balanceDue: Double get() = (finalAmount - amountPaid).coerceAtLeast(0.0)
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
