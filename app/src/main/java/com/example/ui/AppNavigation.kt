package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.auth.signOut
import com.example.data.InventoryRepository
import com.example.data.model.Product
import com.example.data.model.StockStatusFilter
import com.example.data.model.TransactionType
import com.example.data.model.UiState
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BusinessScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.ExpenseEditorDialog
import com.example.ui.screens.InventoryScreen
import com.example.ui.screens.MovementsScreen
import com.example.ui.screens.ProductDetailSheet
import com.example.ui.screens.ProductEditorSheet
import com.example.ui.screens.RecordTransactionSheet
import com.example.ui.screens.StockTransferSheet
import com.example.ui.screens.StoreEditorDialog
import com.example.ui.viewmodel.InventoryViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private enum class MainTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    DASHBOARD("Dashboard", Icons.Filled.Dashboard, Icons.Outlined.Dashboard),
    INVENTORY("Inventory", Icons.Filled.Inventory2, Icons.Outlined.Inventory2),
    MOVEMENTS("Movements", Icons.Filled.SwapHoriz, Icons.Outlined.SwapHoriz),
    LEDGERS("Ledgers", Icons.Filled.Storefront, Icons.Outlined.Storefront)
}

@Composable
fun AppNavigation() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        val uid = user.uid
        val displayBusiness = user.displayName?.let { "$it's Store" } ?: "My Inventory Store"
        key(uid) {
            StockVaultShell(
                currentUserId = uid,
                userEmail = user.email ?: "",
                defaultBusinessName = displayBusiness
            )
        }
    }
}

@Composable
private fun StockVaultShell(
    currentUserId: String,
    userEmail: String,
    defaultBusinessName: String
) {
    val viewModel: InventoryViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                InventoryViewModel(
                    repository = InventoryRepository(db),
                    currentUserId = currentUserId,
                    defaultBusinessName = defaultBusinessName
                )
            }
        }
    )

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viewModel) {
        viewModel.snackbarMessages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val storesState by viewModel.storesState.collectAsStateWithLifecycle()
    val productsState by viewModel.productsState.collectAsStateWithLifecycle()
    val transactionsState by viewModel.transactionsState.collectAsStateWithLifecycle()
    val partiesState by viewModel.partiesState.collectAsStateWithLifecycle()
    val expensesState by viewModel.expensesState.collectAsStateWithLifecycle()
    val metrics by viewModel.dashboardMetrics.collectAsStateWithLifecycle()
    val currencySymbol by viewModel.currencySymbol.collectAsStateWithLifecycle()

    val selectedStoreId by viewModel.selectedStoreId.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val stockFilter by viewModel.stockFilter.collectAsStateWithLifecycle()
    val selectedCategory by viewModel.selectedCategory.collectAsStateWithLifecycle()
    val txTypeFilter by viewModel.txTypeFilter.collectAsStateWithLifecycle()
    val isSubmitting by viewModel.isSubmitting.collectAsStateWithLifecycle()

    val stores = (storesState as? UiState.Success)?.data.orEmpty()
    val products = (productsState as? UiState.Success)?.data.orEmpty()
    val parties = (partiesState as? UiState.Success)?.data.orEmpty()

    var currentTab by rememberSaveable { mutableStateOf(MainTab.DASHBOARD) }
    var showProductEditor by remember { mutableStateOf(false) }
    var editingProduct by remember { mutableStateOf<Product?>(null) }
    var inspectingProduct by remember { mutableStateOf<Product?>(null) }
    var transferringProduct by remember { mutableStateOf<Product?>(null) }
    var showTransactionSheet by remember { mutableStateOf<Pair<TransactionType, Product?>?>(null) }
    var showExpenseDialog by remember { mutableStateOf(false) }
    var showStoreDialog by remember { mutableStateOf(false) }

    // Keep inspectingProduct synced with real-time snapshot updates
    val liveInspectingProduct = inspectingProduct?.let { selected ->
        products.firstOrNull { it.id == selected.id } ?: selected
    }

    if (currentTab != MainTab.DASHBOARD) {
        BackHandler {
            currentTab = MainTab.DASHBOARD
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar {
                        MainTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag("nav_${tab.name.lowercase()}")
                            )
                        }
                    }
                }
            },
            floatingActionButton = {
                when (currentTab) {
                    MainTab.INVENTORY -> {
                        FloatingActionButton(
                            onClick = {
                                editingProduct = null
                                showProductEditor = true
                            },
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.testTag("fab_add_product")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = "Add product")
                        }
                    }
                    MainTab.MOVEMENTS -> {
                        FloatingActionButton(
                            onClick = { showTransactionSheet = TransactionType.SALE to null },
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.testTag("fab_record_sale")
                        ) {
                            Icon(Icons.Filled.PointOfSale, contentDescription = "Record sale")
                        }
                    }
                    else -> {}
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail {
                        MainTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag("rail_${tab.name.lowercase()}")
                            )
                        }
                    }
                }

                when (currentTab) {
                    MainTab.DASHBOARD -> {
                        DashboardScreen(
                            profileState = profileState,
                            storesState = storesState,
                            productsState = productsState,
                            transactionsState = transactionsState,
                            metrics = metrics,
                            currencySymbol = currencySymbol,
                            selectedStoreId = selectedStoreId,
                            onSelectStore = viewModel::selectStoreFilter,
                            onAddStoreClick = { showStoreDialog = true },
                            onAddProductClick = {
                                editingProduct = null
                                showProductEditor = true
                            },
                            onRecordSaleClick = { showTransactionSheet = TransactionType.SALE to null },
                            onRecordPurchaseClick = { showTransactionSheet = TransactionType.PURCHASE to null },
                            onAddExpenseClick = { showExpenseDialog = true },
                            onViewLowStockClick = {
                                viewModel.selectStockFilter(StockStatusFilter.LOW_STOCK)
                                currentTab = MainTab.INVENTORY
                            },
                            onViewAllMovementsClick = { currentTab = MainTab.MOVEMENTS },
                            onProductClick = { inspectingProduct = it }
                        )
                    }
                    MainTab.INVENTORY -> {
                        InventoryScreen(
                            productsState = productsState,
                            stores = stores,
                            currencySymbol = currencySymbol,
                            selectedStoreId = selectedStoreId,
                            searchQuery = searchQuery,
                            stockFilter = stockFilter,
                            selectedCategory = selectedCategory,
                            onSelectStore = viewModel::selectStoreFilter,
                            onSearchChange = viewModel::updateSearchQuery,
                            onStockFilterChange = viewModel::selectStockFilter,
                            onCategoryChange = viewModel::selectCategory,
                            onAddProductClick = {
                                editingProduct = null
                                showProductEditor = true
                            },
                            onProductClick = { inspectingProduct = it },
                            onQuickAdjust = { prod, delta ->
                                viewModel.adjustProductStock(prod, delta, "Quick adjust")
                            }
                        )
                    }
                    MainTab.MOVEMENTS -> {
                        MovementsScreen(
                            transactionsState = transactionsState,
                            stores = stores,
                            currencySymbol = currencySymbol,
                            selectedStoreId = selectedStoreId,
                            selectedTxType = txTypeFilter,
                            onSelectStore = viewModel::selectStoreFilter,
                            onSelectTxType = viewModel::selectTxTypeFilter,
                            onRecordSaleClick = { showTransactionSheet = TransactionType.SALE to null },
                            onRecordPurchaseClick = { showTransactionSheet = TransactionType.PURCHASE to null }
                        )
                    }
                    MainTab.LEDGERS -> {
                        BusinessScreen(
                            profileState = profileState,
                            storesState = storesState,
                            partiesState = partiesState,
                            expensesState = expensesState,
                            currencySymbol = currencySymbol,
                            userEmail = userEmail,
                            onSaveParty = viewModel::saveParty,
                            onSettleParty = viewModel::settlePartyBalance,
                            onDeleteParty = viewModel::deleteParty,
                            onSaveExpense = viewModel::saveExpense,
                            onDeleteExpense = viewModel::deleteExpense,
                            onSaveStore = viewModel::saveStore,
                            onDeleteStore = viewModel::deleteStore,
                            onUpdateProfile = viewModel::updateBusinessProfile,
                            onSignOutClick = {
                                signOut(credentialManager = credentialManager, scope = scope)
                            }
                        )
                    }
                }
            }
        }
    }

    // Modal Sheets & Dialogs
    if (showProductEditor) {
        ProductEditorSheet(
            editingProduct = editingProduct,
            stores = stores,
            defaultStoreId = selectedStoreId,
            currencySymbol = currencySymbol,
            isSubmitting = isSubmitting,
            onDismiss = { showProductEditor = false; editingProduct = null },
            onSave = { id, name, sku, cat, store, unit, qty, minAlert, cost, sell, notes ->
                viewModel.saveProduct(id, name, sku, cat, store, unit, qty, minAlert, cost, sell, notes)
            }
        )
    }

    if (liveInspectingProduct != null) {
        ProductDetailSheet(
            product = liveInspectingProduct,
            stores = stores,
            currencySymbol = currencySymbol,
            onDismiss = { inspectingProduct = null },
            onEditClick = {
                editingProduct = liveInspectingProduct
                inspectingProduct = null
                showProductEditor = true
            },
            onDeleteClick = {
                viewModel.deleteProduct(liveInspectingProduct.id)
                inspectingProduct = null
            },
            onAdjustStock = { delta, reason ->
                viewModel.adjustProductStock(liveInspectingProduct, delta, reason)
            },
            onSellClick = {
                val prod = liveInspectingProduct
                inspectingProduct = null
                showTransactionSheet = TransactionType.SALE to prod
            },
            onTransferClick = {
                val prod = liveInspectingProduct
                inspectingProduct = null
                transferringProduct = prod
            }
        )
    }

    if (transferringProduct != null) {
        val src = transferringProduct!!
        StockTransferSheet(
            sourceProduct = src,
            stores = stores,
            onDismiss = { transferringProduct = null },
            onConfirmTransfer = { targetStore, qty, notes ->
                val existingTarget = products.firstOrNull {
                    it.storeId == targetStore.id &&
                        ((src.sku.isNotBlank() && it.sku == src.sku) || it.name.equals(src.name, ignoreCase = true))
                }
                viewModel.transferStock(src, targetStore, existingTarget, qty, notes)
            }
        )
    }

    if (showTransactionSheet != null) {
        val (initialType, initialProd) = showTransactionSheet!!
        val storeFilteredProducts = if (selectedStoreId == null) products else products.filter { it.storeId == selectedStoreId }
        RecordTransactionSheet(
            initialType = initialType,
            initialProduct = initialProd,
            products = storeFilteredProducts.ifEmpty { products },
            parties = parties,
            currencySymbol = currencySymbol,
            isSubmitting = isSubmitting,
            onDismiss = { showTransactionSheet = null },
            onSubmit = { type, prod, qty, unitPrice, discount, paid, party, notes ->
                viewModel.recordSaleOrPurchase(type, prod, qty, unitPrice, discount, paid, party, notes)
            }
        )
    }

    if (showExpenseDialog) {
        ExpenseEditorDialog(
            stores = stores,
            currencySymbol = currencySymbol,
            onDismiss = { showExpenseDialog = false },
            onSave = { title, cat, amount, store, notes ->
                viewModel.saveExpense(null, title, cat, amount, store, notes)
                showExpenseDialog = false
            }
        )
    }

    if (showStoreDialog) {
        StoreEditorDialog(
            onDismiss = { showStoreDialog = false },
            onSave = { name, location, primary ->
                viewModel.saveStore(null, name, location, primary)
                showStoreDialog = false
            }
        )
    }
}
