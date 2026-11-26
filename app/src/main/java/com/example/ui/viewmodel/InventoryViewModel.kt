package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.InventoryRepository
import com.example.data.model.CategoryValueSlice
import com.example.data.model.DashboardMetrics
import com.example.data.model.Expense
import com.example.data.model.Party
import com.example.data.model.PartyType
import com.example.data.model.Product
import com.example.data.model.StockStatusFilter
import com.example.data.model.StockTransaction
import com.example.data.model.Store
import com.example.data.model.TransactionType
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class InventoryViewModel(
    private val repository: InventoryRepository,
    private val currentUserId: String,
    defaultBusinessName: String = "My Inventory Store"
) : ViewModel() {

    private fun <T> Flow<T>.asUiStateFlow(tagLabel: String): StateFlow<UiState<T>> {
        return this
            .map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing $tagLabel", rootError)
                emit(UiState.Error(rootError.localizedMessage ?: "Failed to load $tagLabel"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )
    }

    val profileState: StateFlow<UiState<UserProfile?>> =
        repository.observeUserProfile(currentUserId).asUiStateFlow("profile")

    val storesState: StateFlow<UiState<List<Store>>> =
        repository.observeStores(currentUserId).asUiStateFlow("stores")

    val productsState: StateFlow<UiState<List<Product>>> =
        repository.observeProducts(currentUserId).asUiStateFlow("products")

    val transactionsState: StateFlow<UiState<List<StockTransaction>>> =
        repository.observeTransactions(currentUserId).asUiStateFlow("transactions")

    val partiesState: StateFlow<UiState<List<Party>>> =
        repository.observeParties(currentUserId).asUiStateFlow("parties")

    val expensesState: StateFlow<UiState<List<Expense>>> =
        repository.observeExpenses(currentUserId).asUiStateFlow("expenses")

    // Filters
    private val _selectedStoreId = MutableStateFlow<String?>(null) // null = All Stores
    val selectedStoreId: StateFlow<String?> = _selectedStoreId.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _stockFilter = MutableStateFlow(StockStatusFilter.ALL)
    val stockFilter: StateFlow<StockStatusFilter> = _stockFilter.asStateFlow()

    private val _selectedCategory = MutableStateFlow<String?>(null)
    val selectedCategory: StateFlow<String?> = _selectedCategory.asStateFlow()

    private val _txTypeFilter = MutableStateFlow<TransactionType?>(null)
    val txTypeFilter: StateFlow<TransactionType?> = _txTypeFilter.asStateFlow()

    private val _isSubmitting = MutableStateFlow(false)
    val isSubmitting: StateFlow<Boolean> = _isSubmitting.asStateFlow()

    private val _snackbarMessages = Channel<String>(Channel.BUFFERED)
    val snackbarMessages = _snackbarMessages.receiveAsFlow()

    val currencySymbol: StateFlow<String> = profileState
        .map { state -> (state as? UiState.Success)?.data?.currencySymbol ?: "$" }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), "$")

    val dashboardMetrics: StateFlow<DashboardMetrics> = combine(
        productsState,
        transactionsState,
        partiesState,
        expensesState,
        _selectedStoreId
    ) { prodState, txState, partyState, expState, storeFilter ->
        val allProducts = (prodState as? UiState.Success)?.data.orEmpty()
        val products = if (storeFilter == null) allProducts else allProducts.filter { it.storeId == storeFilter }

        val allTx = (txState as? UiState.Success)?.data.orEmpty()
        val txs = if (storeFilter == null) allTx else allTx.filter { it.storeId == storeFilter || it.targetStoreId == storeFilter }

        val parties = (partyState as? UiState.Success)?.data.orEmpty()

        val allExp = (expState as? UiState.Success)?.data.orEmpty()
        val expenses = if (storeFilter == null) allExp else allExp.filter { it.storeId == storeFilter || it.storeId.isBlank() }

        val totalRevenue = txs.filter { it.txType == TransactionType.SALE }.sumOf { it.totalAmount }
        val totalPurchases = txs.filter { it.txType == TransactionType.PURCHASE }.sumOf { it.totalAmount }
        val grossProfit = txs.filter { it.txType == TransactionType.SALE }.sumOf { it.profitAmount }
        val totalExpenses = expenses.sumOf { it.amount }

        val categoryBreakdown = products
            .groupBy { it.category.ifBlank { "General" } }
            .map { (cat, list) ->
                CategoryValueSlice(
                    category = cat,
                    value = list.sumOf { it.stockRetailValue },
                    itemCount = list.size
                )
            }
            .sortedByDescending { it.value }
            .take(5)

        DashboardMetrics(
            totalProducts = products.size,
            totalUnits = products.sumOf { it.quantity },
            totalStockCostValue = products.sumOf { it.stockCostValue },
            totalStockRetailValue = products.sumOf { it.stockRetailValue },
            lowStockCount = products.count { it.lowStock },
            outOfStockCount = products.count { it.outOfStock },
            totalRevenue = totalRevenue,
            totalPurchases = totalPurchases,
            grossProfit = grossProfit,
            totalExpenses = totalExpenses,
            netProfit = grossProfit - totalExpenses,
            totalReceivables = parties.filter { it.parsedType == PartyType.CUSTOMER }.sumOf { it.balanceDue },
            totalPayables = parties.filter { it.parsedType == PartyType.SUPPLIER }.sumOf { it.balanceDue },
            categoryBreakdown = categoryBreakdown
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = DashboardMetrics()
    )

    init {
        viewModelScope.launch {
            repository.ensureBootstrapSetup(defaultBusinessName)
        }
    }

    fun selectStoreFilter(storeId: String?) {
        _selectedStoreId.value = storeId
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun selectStockFilter(filter: StockStatusFilter) {
        _stockFilter.value = filter
    }

    fun selectCategory(category: String?) {
        _selectedCategory.value = category
    }

    fun selectTxTypeFilter(type: TransactionType?) {
        _txTypeFilter.value = type
    }

    private fun runMutation(successMessage: String, block: suspend () -> Result<Unit>) {
        viewModelScope.launch {
            _isSubmitting.value = true
            try {
                val result = block()
                if (result.isSuccess) {
                    _snackbarMessages.send(successMessage)
                } else {
                    val msg = result.exceptionOrNull()?.localizedMessage ?: "Operation failed"
                    _snackbarMessages.send(msg)
                }
            } finally {
                _isSubmitting.value = false
            }
        }
    }

    fun updateBusinessProfile(businessName: String, currencySymbol: String) {
        runMutation("Business settings updated") {
            repository.updateBusinessProfile(businessName, currencySymbol)
        }
    }

    fun saveStore(storeId: String?, name: String, location: String, primaryStore: Boolean) {
        runMutation(if (storeId == null) "Store added" else "Store updated") {
            repository.saveStore(storeId, name, location, primaryStore)
        }
    }

    fun deleteStore(storeId: String) {
        runMutation("Store removed") {
            if (_selectedStoreId.value == storeId) {
                _selectedStoreId.value = null
            }
            repository.deleteStore(storeId)
        }
    }

    fun saveProduct(
        productId: String?,
        name: String,
        sku: String,
        category: String,
        store: Store,
        unit: String,
        quantity: Double,
        minStockAlert: Double,
        costPrice: Double,
        sellPrice: Double,
        notes: String
    ) {
        runMutation(if (productId == null) "Product added to inventory" else "Product updated") {
            repository.saveProduct(
                productId = productId,
                name = name,
                sku = sku,
                category = category,
                store = store,
                unit = unit,
                quantity = quantity,
                minStockAlert = minStockAlert,
                costPrice = costPrice,
                sellPrice = sellPrice,
                notes = notes
            )
        }
    }

    fun deleteProduct(productId: String) {
        runMutation("Product deleted") {
            repository.deleteProduct(productId)
        }
    }

    fun adjustProductStock(product: Product, delta: Double, notes: String) {
        val label = if (delta > 0) "Stock increased" else "Stock reduced"
        runMutation(label) {
            repository.adjustProductStock(product, delta, notes)
        }
    }

    fun recordSaleOrPurchase(
        type: TransactionType,
        product: Product,
        quantity: Double,
        unitPrice: Double,
        discount: Double,
        paidAmount: Double,
        party: Party?,
        notes: String
    ) {
        val label = if (type == TransactionType.SALE) "Sale recorded" else "Purchase recorded"
        runMutation(label) {
            repository.recordSaleOrPurchase(
                type = type,
                product = product,
                quantity = quantity,
                unitPrice = unitPrice,
                discount = discount,
                paidAmount = paidAmount,
                party = party,
                notes = notes
            )
        }
    }

    fun transferStock(
        sourceProduct: Product,
        targetStore: Store,
        existingTargetProduct: Product?,
        quantity: Double,
        notes: String
    ) {
        runMutation("Stock transferred to ${targetStore.name}") {
            repository.transferStock(
                sourceProduct = sourceProduct,
                targetStore = targetStore,
                existingTargetProduct = existingTargetProduct,
                quantity = quantity,
                notes = notes
            )
        }
    }

    fun saveParty(
        partyId: String?,
        name: String,
        partyType: PartyType,
        phone: String,
        email: String,
        address: String,
        balanceDue: Double,
        notes: String
    ) {
        val label = when {
            partyId != null -> "${partyType.label} updated"
            else -> "${partyType.label} added"
        }
        runMutation(label) {
            repository.saveParty(partyId, name, partyType, phone, email, address, balanceDue, notes)
        }
    }

    fun settlePartyBalance(party: Party, paymentAmount: Double) {
        runMutation("Payment recorded for ${party.name}") {
            repository.settlePartyBalance(party, paymentAmount)
        }
    }

    fun deleteParty(partyId: String) {
        runMutation("Contact removed") {
            repository.deleteParty(partyId)
        }
    }

    fun saveExpense(
        expenseId: String?,
        title: String,
        category: String,
        amount: Double,
        store: Store?,
        notes: String
    ) {
        runMutation(if (expenseId == null) "Expense recorded" else "Expense updated") {
            repository.saveExpense(expenseId, title, category, amount, store, notes)
        }
    }

    fun deleteExpense(expenseId: String) {
        runMutation("Expense deleted") {
            repository.deleteExpense(expenseId)
        }
    }

    private companion object {
        const val TAG = "InventoryVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
