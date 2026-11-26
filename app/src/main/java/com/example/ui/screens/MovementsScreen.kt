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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.StockTransaction
import com.example.data.model.Store
import com.example.data.model.TransactionType
import com.example.data.model.UiState
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.StoreSelectorBar
import com.example.ui.components.formatMoney
import com.example.ui.theme.JetBrainsMono

@Composable
fun MovementsScreen(
    transactionsState: UiState<List<StockTransaction>>,
    stores: List<Store>,
    currencySymbol: String,
    selectedStoreId: String?,
    selectedTxType: TransactionType?,
    onSelectStore: (String?) -> Unit,
    onSelectTxType: (TransactionType?) -> Unit,
    onRecordSaleClick: () -> Unit,
    onRecordPurchaseClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val allTx = (transactionsState as? UiState.Success)?.data.orEmpty()
    val filteredTx = allTx.filter { tx ->
        val matchesStore = selectedStoreId == null || tx.storeId == selectedStoreId || tx.targetStoreId == selectedStoreId
        val matchesType = selectedTxType == null || tx.txType == selectedTxType
        matchesStore && matchesType
    }

    val salesSum = filteredTx.filter { it.txType == TransactionType.SALE }.sumOf { it.totalAmount }
    val purchaseSum = filteredTx.filter { it.txType == TransactionType.PURCHASE }.sumOf { it.totalAmount }
    val profitSum = filteredTx.filter { it.txType == TransactionType.SALE }.sumOf { it.profitAmount }

    Box(modifier = modifier.fillMaxSize()) {
        when (transactionsState) {
            is UiState.Loading -> {
                CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
            }
            is UiState.Error -> {
                EmptyStatePanel(
                    title = "Couldn't load movements",
                    subtitle = transactionsState.message,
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
                                    text = "Sales & Purchases",
                                    style = MaterialTheme.typography.headlineMedium
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        onClick = onRecordPurchaseClick,
                                        modifier = Modifier.testTag("movements_purchase_btn")
                                    ) {
                                        Text("+ Purchase")
                                    }
                                }
                            }

                            // Summary Strip
                            Surface(
                                shape = MaterialTheme.shapes.medium,
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    MovementStatColumn("Sales", formatMoney(salesSum, currencySymbol), MaterialTheme.colorScheme.tertiary)
                                    MovementStatColumn("Purchases", formatMoney(purchaseSum, currencySymbol), MaterialTheme.colorScheme.primary)
                                    MovementStatColumn("Gross Profit", formatMoney(profitSum, currencySymbol), MaterialTheme.colorScheme.secondary)
                                }
                            }

                            StoreSelectorBar(
                                stores = stores,
                                selectedStoreId = selectedStoreId,
                                onSelectStore = onSelectStore
                            )

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilterChip(
                                    selected = selectedTxType == null,
                                    onClick = { onSelectTxType(null) },
                                    label = { Text("All") }
                                )
                                TransactionType.entries.forEach { type ->
                                    FilterChip(
                                        selected = selectedTxType == type,
                                        onClick = { onSelectTxType(if (selectedTxType == type) null else type) },
                                        label = { Text(type.label) }
                                    )
                                }
                            }
                        }
                    }

                    if (filteredTx.isEmpty()) {
                        item {
                            EmptyStatePanel(
                                title = "No transactions yet",
                                subtitle = "Log customer sales, supplier purchases, stock adjustments, or store transfers.",
                                actionLabel = "Record Sale",
                                onActionClick = onRecordSaleClick,
                                icon = Icons.Filled.SwapHoriz
                            )
                        }
                    } else {
                        items(filteredTx, key = { it.id }) { tx ->
                            TransactionSummaryRow(tx = tx, currencySymbol = currencySymbol)
                        }
                    }

                    item { Spacer(modifier = Modifier.height(16.dp)) }
                }
            }
        }
    }
}

@Composable
private fun MovementStatColumn(
    label: String,
    value: String,
    color: androidx.compose.ui.graphics.Color
) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.copy(
                fontFamily = JetBrainsMono,
                fontWeight = FontWeight.Bold
            ),
            color = color
        )
    }
}
