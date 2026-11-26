package com.example.ui.screens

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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.Product
import com.example.data.model.StockStatusFilter
import com.example.data.model.Store
import com.example.data.model.UiState
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.StoreSelectorBar
import com.example.ui.components.formatMoney
import com.example.ui.components.formatQty
import com.example.ui.theme.JetBrainsMono

@Composable
fun InventoryScreen(
    productsState: UiState<List<Product>>,
    stores: List<Store>,
    currencySymbol: String,
    selectedStoreId: String?,
    searchQuery: String,
    stockFilter: StockStatusFilter,
    selectedCategory: String?,
    onSelectStore: (String?) -> Unit,
    onSearchChange: (String) -> Unit,
    onStockFilterChange: (StockStatusFilter) -> Unit,
    onCategoryChange: (String?) -> Unit,
    onAddProductClick: () -> Unit,
    onProductClick: (Product) -> Unit,
    onQuickAdjust: (Product, Double) -> Unit,
    modifier: Modifier = Modifier
) {
    val allProducts = (productsState as? UiState.Success)?.data.orEmpty()
    val categories = allProducts.map { it.category.ifBlank { "General" } }.distinct().sorted()

    val filteredProducts = allProducts.filter { product ->
        val matchesStore = selectedStoreId == null || product.storeId == selectedStoreId
        val matchesQuery = searchQuery.isBlank() ||
            product.name.contains(searchQuery, ignoreCase = true) ||
            product.sku.contains(searchQuery, ignoreCase = true) ||
            product.category.contains(searchQuery, ignoreCase = true)
        val matchesStatus = when (stockFilter) {
            StockStatusFilter.ALL -> true
            StockStatusFilter.LOW_STOCK -> product.lowStock
            StockStatusFilter.OUT_OF_STOCK -> product.outOfStock
        }
        val matchesCategory = selectedCategory == null || product.category.equals(selectedCategory, ignoreCase = true)
        matchesStore && matchesQuery && matchesStatus && matchesCategory
    }

    Box(modifier = modifier.fillMaxSize()) {
        when (productsState) {
            is UiState.Loading -> {
                CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
            }
            is UiState.Error -> {
                EmptyStatePanel(
                    title = "Couldn't load inventory",
                    subtitle = productsState.message,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(16.dp)
                )
            }
            is UiState.Success -> {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 840.dp)
                        .align(Alignment.TopCenter),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 88.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Inventory Catalog",
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                Surface(
                                    shape = MaterialTheme.shapes.small,
                                    color = MaterialTheme.colorScheme.primaryContainer
                                ) {
                                    Text(
                                        text = "${filteredProducts.size} items",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = onSearchChange,
                                placeholder = { Text("Search name, SKU, barcode, category...") },
                                leadingIcon = {
                                    Icon(Icons.Filled.Search, contentDescription = "Search products")
                                },
                                trailingIcon = {
                                    if (searchQuery.isNotEmpty()) {
                                        IconButton(onClick = { onSearchChange("") }) {
                                            Icon(Icons.Filled.Clear, contentDescription = "Clear search")
                                        }
                                    }
                                },
                                singleLine = true,
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("inventory_search_input")
                            )

                            StoreSelectorBar(
                                stores = stores,
                                selectedStoreId = selectedStoreId,
                                onSelectStore = onSelectStore
                            )

                            // Stock status filter chips
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                StockStatusFilter.entries.forEach { filter ->
                                    FilterChip(
                                        selected = stockFilter == filter,
                                        onClick = { onStockFilterChange(filter) },
                                        label = { Text(filter.label) },
                                        modifier = Modifier.testTag("stock_filter_${filter.name.lowercase()}")
                                    )
                                }
                            }

                            if (categories.size > 1) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    FilterChip(
                                        selected = selectedCategory == null,
                                        onClick = { onCategoryChange(null) },
                                        label = { Text("All Categories") }
                                    )
                                    categories.forEach { cat ->
                                        FilterChip(
                                            selected = selectedCategory == cat,
                                            onClick = { onCategoryChange(if (selectedCategory == cat) null else cat) },
                                            label = { Text(cat) }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (filteredProducts.isEmpty()) {
                        item {
                            EmptyStatePanel(
                                title = if (allProducts.isEmpty()) "No products yet" else "No matching products",
                                subtitle = if (allProducts.isEmpty()) {
                                    "Add products with SKU barcodes, purchase cost, sell price, and low-stock thresholds."
                                } else {
                                    "Try clearing your search or switching store/stock filters."
                                },
                                actionLabel = if (allProducts.isEmpty()) "Add Product" else null,
                                onActionClick = if (allProducts.isEmpty()) onAddProductClick else null
                            )
                        }
                    } else {
                        items(filteredProducts, key = { it.id }) { product ->
                            ProductCard(
                                product = product,
                                currencySymbol = currencySymbol,
                                onClick = { onProductClick(product) },
                                onQuickDecrement = {
                                    if (product.quantity >= 1.0) onQuickAdjust(product, -1.0)
                                },
                                onQuickIncrement = {
                                    onQuickAdjust(product, 1.0)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProductCard(
    product: Product,
    currencySymbol: String,
    onClick: () -> Unit,
    onQuickDecrement: () -> Unit,
    onQuickIncrement: () -> Unit
) {
    val statusContainerColor = when {
        product.outOfStock -> MaterialTheme.colorScheme.errorContainer
        product.lowStock -> MaterialTheme.colorScheme.secondaryContainer
        else -> MaterialTheme.colorScheme.tertiaryContainer
    }
    val statusContentColor = when {
        product.outOfStock -> MaterialTheme.colorScheme.onErrorContainer
        product.lowStock -> MaterialTheme.colorScheme.onSecondaryContainer
        else -> MaterialTheme.colorScheme.onTertiaryContainer
    }
    val statusText = when {
        product.outOfStock -> "OUT OF STOCK"
        product.lowStock -> "LOW STOCK"
        else -> "IN STOCK"
    }

    OutlinedCard(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("product_card_${product.id}"),
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = product.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "${product.category} • ${product.storeName}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (product.sku.isNotBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.QrCode2,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = product.sku,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = statusContainerColor
                ) {
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelSmall,
                        color = statusContentColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Prices & Margin
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Sell ${formatMoney(product.sellPrice, currencySymbol)}",
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontFamily = JetBrainsMono,
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Cost ${formatMoney(product.costPrice, currencySymbol)}",
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = "Margin ${String.format("%.1f", product.profitMarginPercent)}% • Value ${formatMoney(product.stockRetailValue, currencySymbol)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Quick - / qty / + stepper
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilledTonalIconButton(
                        onClick = onQuickDecrement,
                        enabled = product.quantity >= 1.0,
                        modifier = Modifier
                            .size(38.dp)
                            .testTag("quick_dec_${product.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Remove,
                            contentDescription = "Decrease stock by 1",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Text(
                        text = formatQty(product.quantity, product.unit),
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontFamily = JetBrainsMono,
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                    FilledTonalIconButton(
                        onClick = onQuickIncrement,
                        modifier = Modifier
                            .size(38.dp)
                            .testTag("quick_inc_${product.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = "Increase stock by 1",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}
