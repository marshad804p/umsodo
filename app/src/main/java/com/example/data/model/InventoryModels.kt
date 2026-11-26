package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class TransactionType(val label: String) {
    SALE("Sale"),
    PURCHASE("Purchase"),
    ADJUSTMENT_IN("Stock In"),
    ADJUSTMENT_OUT("Stock Out"),
    TRANSFER("Transfer");

    companion object {
        fun fromRaw(raw: String?): TransactionType =
            entries.firstOrNull { it.name == raw } ?: ADJUSTMENT_IN
    }
}

enum class PartyType(val label: String) {
    CUSTOMER("Customer"),
    SUPPLIER("Supplier");

    companion object {
        fun fromRaw(raw: String?): PartyType =
            entries.firstOrNull { it.name == raw } ?: CUSTOMER
    }
}

enum class StockStatusFilter(val label: String) {
    ALL("All Items"),
    LOW_STOCK("Low Stock"),
    OUT_OF_STOCK("Out of Stock")
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val businessName: String = "My Inventory Store",
    val currencySymbol: String = "$",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Store(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val location: String = "",
    val primaryStore: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Product(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val sku: String = "",
    val category: String = "General",
    val storeId: String = "",
    val storeName: String = "",
    val unit: String = "pcs",
    val quantity: Double = 0.0,
    val minStockAlert: Double = 5.0,
    val costPrice: Double = 0.0,
    val sellPrice: Double = 0.0,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val stockCostValue: Double get() = quantity * costPrice
    val stockRetailValue: Double get() = quantity * sellPrice
    val unitProfit: Double get() = sellPrice - costPrice
    val profitMarginPercent: Double
        get() = if (sellPrice > 0.0) ((sellPrice - costPrice) / sellPrice) * 100.0 else 0.0
    val markupPercent: Double
        get() = if (costPrice > 0.0) ((sellPrice - costPrice) / costPrice) * 100.0 else 0.0
    val lowStock: Boolean get() = quantity > 0.0 && quantity <= minStockAlert
    val outOfStock: Boolean get() = quantity <= 0.0
}

@Keep
@IgnoreExtraProperties
data class StockTransaction(
    @DocumentId val id: String = "",
    val userId: String = "",
    val type: String = TransactionType.SALE.name,
    val productId: String = "",
    val productName: String = "",
    val storeId: String = "",
    val storeName: String = "",
    val targetStoreId: String = "",
    val targetStoreName: String = "",
    val partyId: String = "",
    val partyName: String = "",
    val quantity: Double = 0.0,
    val unitPrice: Double = 0.0,
    val discount: Double = 0.0,
    val totalAmount: Double = 0.0,
    val paidAmount: Double = 0.0,
    val costPriceAtSale: Double = 0.0,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val txType: TransactionType get() = TransactionType.fromRaw(type)
    val dueAmount: Double get() = (totalAmount - paidAmount).coerceAtLeast(0.0)
    val profitAmount: Double
        get() = if (txType == TransactionType.SALE) {
            ((unitPrice - costPriceAtSale) * quantity - discount)
        } else 0.0
}

@Keep
@IgnoreExtraProperties
data class Party(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val partyType: String = PartyType.CUSTOMER.name,
    val phone: String = "",
    val email: String = "",
    val address: String = "",
    val balanceDue: Double = 0.0,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedType: PartyType get() = PartyType.fromRaw(partyType)
}

@Keep
@IgnoreExtraProperties
data class Expense(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val category: String = "Other",
    val amount: Double = 0.0,
    val storeId: String = "",
    val storeName: String = "",
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class CategoryValueSlice(
    val category: String,
    val value: Double,
    val itemCount: Int
)

data class DashboardMetrics(
    val totalProducts: Int = 0,
    val totalUnits: Double = 0.0,
    val totalStockCostValue: Double = 0.0,
    val totalStockRetailValue: Double = 0.0,
    val lowStockCount: Int = 0,
    val outOfStockCount: Int = 0,
    val totalRevenue: Double = 0.0,
    val totalPurchases: Double = 0.0,
    val grossProfit: Double = 0.0,
    val totalExpenses: Double = 0.0,
    val netProfit: Double = 0.0,
    val totalReceivables: Double = 0.0,
    val totalPayables: Double = 0.0,
    val categoryBreakdown: List<CategoryValueSlice> = emptyList()
)
