package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.AddBox
import androidx.compose.material.icons.filled.AddShoppingCart
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.DashboardMetrics
import com.example.data.model.Product
import com.example.data.model.StockStatusFilter
import com.example.data.model.StockTransaction
import com.example.data.model.Store
import com.example.data.model.TransactionType
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.ui.components.CashflowBarChart
import com.example.ui.components.CategoryValueChart
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.KpiStatCard
import com.example.ui.components.StoreSelectorBar
import com.example.ui.components.formatMoney
import com.example.ui.components.formatQty
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.PetrolTeal
import com.example.ui.theme.PetrolTealDark

@Composable
fun DashboardScreen(
    profileState: UiState<UserProfile?>,
    storesState: UiState<List<Store>>,
    productsState: UiState<List<Product>>,
    transactionsState: UiState<List<StockTransaction>>,
    metrics: DashboardMetrics,
    currencySymbol: String,
    selectedStoreId: String?,
    onSelectStore: (String?) -> Unit,
    onAddStoreClick: () -> Unit,
    onAddProductClick: () -> Unit,
    onRecordSaleClick: () -> Unit,
    onRecordPurchaseClick: () -> Unit,
    onAddExpenseClick: () -> Unit,
    onViewLowStockClick: () -> Unit,
    onViewAllMovementsClick: () -> Unit,
    onProductClick: (Product) -> Unit,
    modifier: Modifier = Modifier
) {
    val profile = (profileState as? UiState.Success)?.data
    val stores = (storesState as? UiState.Success)?.data.orEmpty()
    val products = (productsState as? UiState.Success)?.data.orEmpty()
    val transactions = (transactionsState as? UiState.Success)?.data.orEmpty()

    val filteredProducts = if (selectedStoreId == null) products else products.filter { it.storeId == selectedStoreId }
    val lowStockProducts = filteredProducts.filter { it.lowStock || it.outOfStock }.take(4)
    val recentTransactions = (if (selectedStoreId == null) transactions else transactions.filter {
        it.storeId == selectedStoreId || it.targetStoreId == selectedStoreId
    }).take(5)

    val isLoading = productsState is UiState.Loading && storesState is UiState.Loading

    Box(modifier = modifier.fillMaxSize()) {
        if (isLoading) {
            CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 840.dp)
                    .align(Alignment.TopCenter),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Header & Business Name
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = profile?.businessName ?: "StockVault",
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${stores.size} warehouse${if (stores.size == 1) "" else "s"} • Cloud Synced",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (metrics.lowStockCount + metrics.outOfStockCount > 0) {
                                Surface(
                                    onClick = onViewLowStockClick,
                                    shape = MaterialTheme.shapes.small,
                                    color = MaterialTheme.colorScheme.errorContainer,
                                    modifier = Modifier.testTag("low_stock_header_badge")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.WarningAmber,
                                            contentDescription = "Low stock alerts",
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = "${metrics.lowStockCount + metrics.outOfStockCount} Alerts",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onErrorContainer
                                        )
                                    }
                                }
                            }
                        }

                        StoreSelectorBar(
                            stores = stores,
                            selectedStoreId = selectedStoreId,
                            onSelectStore = onSelectStore,
                            onAddStoreClick = onAddStoreClick
                        )
                    }
                }

                // Hero Valuation & Profit Card
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.large,
                        shadowElevation = 2.dp
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.linearGradient(
                                        colors = listOf(PetrolTealDark, PetrolTeal)
                                    )
                                )
                                .padding(18.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Column {
                                        Text(
                                            text = "TOTAL STOCK VALUE (RETAIL)",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White.copy(alpha = 0.78f)
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = formatMoney(metrics.totalStockRetailValue, currencySymbol),
                                            style = MaterialTheme.typography.displaySmall.copy(
                                                fontFamily = JetBrainsMono,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = Color.White
                                        )
                                    }
                                    Surface(
                                        shape = MaterialTheme.shapes.small,
                                        color = Color.White.copy(alpha = 0.16f)
                                    ) {
                                        Text(
                                            text = "Cost: ${formatMoney(metrics.totalStockCostValue, currencySymbol)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                        )
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    HeroSubStat(
                                        label = "Sales Revenue",
                                        value = formatMoney(metrics.totalRevenue, currencySymbol),
                                        modifier = Modifier.weight(1f)
                                    )
                                    HeroSubStat(
                                        label = "Gross Profit",
                                        value = formatMoney(metrics.grossProfit, currencySymbol),
                                        modifier = Modifier.weight(1f)
                                    )
                                    HeroSubStat(
                                        label = "Net Profit",
                                        value = formatMoney(metrics.netProfit, currencySymbol),
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }

                // Quick Actions Row
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Quick Actions",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            QuickActionButton(
                                label = "Add Item",
                                icon = Icons.Filled.AddBox,
                                onClick = onAddProductClick,
                                testTag = "quick_add_product_btn",
                                modifier = Modifier.weight(1f)
                            )
                            QuickActionButton(
                                label = "Sale",
                                icon = Icons.Filled.PointOfSale,
                                onClick = onRecordSaleClick,
                                testTag = "quick_sale_btn",
                                modifier = Modifier.weight(1f)
                            )
                            QuickActionButton(
                                label = "Purchase",
                                icon = Icons.Filled.AddShoppingCart,
                                onClick = onRecordPurchaseClick,
                                testTag = "quick_purchase_btn",
                                modifier = Modifier.weight(1f)
                            )
                            QuickActionButton(
                                label = "Expense",
                                icon = Icons.AutoMirrored.Filled.ReceiptLong,
                                onClick = onAddExpenseClick,
                                testTag = "quick_expense_btn",
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // 2x2 KPI Grid
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            KpiStatCard(
                                title = "In Stock",
                                value = "${metrics.totalProducts}",
                                subtitle = "${formatQty(metrics.totalUnits)} total units",
                                icon = Icons.Filled.Inventory2,
                                accentColor = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.weight(1f)
                            )
                            KpiStatCard(
                                title = "Low / Out Stock",
                                value = "${metrics.lowStockCount + metrics.outOfStockCount}",
                                subtitle = "${metrics.outOfStockCount} out of stock",
                                icon = Icons.Filled.WarningAmber,
                                accentColor = if (metrics.lowStockCount + metrics.outOfStockCount > 0)
                                    MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.tertiary,
                                onClick = onViewLowStockClick,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            KpiStatCard(
                                title = "Receivables",
                                value = formatMoney(metrics.totalReceivables, currencySymbol),
                                subtitle = "Customer credit due",
                                icon = Icons.AutoMirrored.Filled.TrendingUp,
                                accentColor = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.weight(1f)
                            )
                            KpiStatCard(
                                title = "Payables",
                                value = formatMoney(metrics.totalPayables, currencySymbol),
                                subtitle = "Owed to suppliers",
                                icon = Icons.Filled.AccountBalanceWallet,
                                accentColor = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // Charts
                item {
                    CashflowBarChart(
                        revenue = metrics.totalRevenue,
                        purchases = metrics.totalPurchases,
                        expenses = metrics.totalExpenses,
                        currencySymbol = currencySymbol
                    )
                }

                if (metrics.categoryBreakdown.isNotEmpty()) {
                    item {
                        CategoryValueChart(
                            slices = metrics.categoryBreakdown,
                            currencySymbol = currencySymbol
                        )
                    }
                }

                // Low Stock Alerts Section
                if (lowStockProducts.isNotEmpty()) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Attention Needed",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            TextButton(onClick = onViewLowStockClick) {
                                Text("View All")
                            }
                        }
                    }
                    items(lowStockProducts, key = { "low_${it.id}" }) { product ->
                        OutlinedCard(
                            onClick = { onProductClick(product) },
                            shape = MaterialTheme.shapes.medium,
                            border = BorderStroke(
                                1.dp,
                                if (product.outOfStock) MaterialTheme.colorScheme.error.copy(alpha = 0.5f)
                                else MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f)
                            ),
                            colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = product.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${product.storeName} • Min ${formatQty(product.minStockAlert, product.unit)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Surface(
                                    shape = MaterialTheme.shapes.small,
                                    color = if (product.outOfStock) MaterialTheme.colorScheme.errorContainer
                                    else MaterialTheme.colorScheme.secondaryContainer
                                ) {
                                    Text(
                                        text = if (product.outOfStock) "OUT OF STOCK" else formatQty(product.quantity, product.unit),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (product.outOfStock) MaterialTheme.colorScheme.onErrorContainer
                                        else MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Recent Activity or First Launch Empty State
                if (filteredProducts.isEmpty()) {
                    item {
                        EmptyStatePanel(
                            title = "Your StockVault is ready",
                            subtitle = "Add your first product to start tracking stock levels, profit margins, sales, and low-stock alerts.",
                            actionLabel = "Add First Product",
                            onActionClick = onAddProductClick
                        )
                    }
                } else {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Recent Stock Movements",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            TextButton(onClick = onViewAllMovementsClick) {
                                Text("See All")
                            }
                        }
                    }
                    if (recentTransactions.isEmpty()) {
                        item {
                            EmptyStatePanel(
                                title = "No movements logged yet",
                                subtitle = "Record a sale or stock purchase to track revenue and profit.",
                                actionLabel = "Record Sale",
                                onActionClick = onRecordSaleClick,
                                icon = Icons.Filled.SwapHoriz
                            )
                        }
                    } else {
                        items(recentTransactions, key = { "recent_${it.id}" }) { tx ->
                            TransactionSummaryRow(tx = tx, currencySymbol = currencySymbol)
                        }
                    }
                }

                item { Spacer(modifier = Modifier.height(16.dp)) }
            }
        }
    }
}

@Composable
private fun HeroSubStat(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.small,
        color = Color.White.copy(alpha = 0.12f)
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.78f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontFamily = JetBrainsMono,
                    fontWeight = FontWeight.Bold
                ),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun QuickActionButton(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    FilledTonalButton(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 10.dp),
        modifier = modifier.testTag(testTag)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(imageVector = icon, contentDescription = label, modifier = Modifier.size(20.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun TransactionSummaryRow(
    tx: StockTransaction,
    currencySymbol: String,
    modifier: Modifier = Modifier
) {
    val badgeColor = when (tx.txType) {
        TransactionType.SALE -> MaterialTheme.colorScheme.tertiary
        TransactionType.PURCHASE -> MaterialTheme.colorScheme.primary
        TransactionType.ADJUSTMENT_IN -> MaterialTheme.colorScheme.tertiary
        TransactionType.ADJUSTMENT_OUT -> MaterialTheme.colorScheme.error
        TransactionType.TRANSFER -> MaterialTheme.colorScheme.secondary
    }
    OutlinedCard(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(badgeColor.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = when (tx.txType) {
                            TransactionType.SALE -> "OUT"
                            TransactionType.PURCHASE -> "IN"
                            TransactionType.ADJUSTMENT_IN -> "+ADJ"
                            TransactionType.ADJUSTMENT_OUT -> "-ADJ"
                            TransactionType.TRANSFER -> "XFER"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = badgeColor
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = tx.productName,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val detailLine = buildString {
                        append(tx.txType.label)
                        append(" • ")
                        append(formatQty(tx.quantity))
                        if (tx.partyName.isNotBlank()) {
                            append(" • ")
                            append(tx.partyName)
                        } else if (tx.targetStoreName.isNotBlank()) {
                            append(" → ")
                            append(tx.targetStoreName)
                        }
                    }
                    Text(
                        text = detailLine,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = formatTimestamp(tx.createdAt),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = formatMoney(tx.totalAmount, currencySymbol),
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.Bold
                    ),
                    color = badgeColor
                )
                if (tx.dueAmount > 0.01) {
                    Surface(
                        shape = MaterialTheme.shapes.extraSmall,
                        color = MaterialTheme.colorScheme.errorContainer
                    ) {
                        Text(
                            text = "Due ${formatMoney(tx.dueAmount, currencySymbol)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        }
    }
}
