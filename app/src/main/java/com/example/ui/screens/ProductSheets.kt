package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.Product
import com.example.data.model.Store
import com.example.ui.components.BarcodePreviewCard
import com.example.ui.components.formatMoney
import com.example.ui.components.formatQty
import com.example.ui.theme.JetBrainsMono
import kotlin.random.Random

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProductEditorSheet(
    editingProduct: Product?,
    stores: List<Store>,
    defaultStoreId: String?,
    currencySymbol: String,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSave: (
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
    ) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var name by remember(editingProduct) { mutableStateOf(editingProduct?.name ?: "") }
    var sku by remember(editingProduct) { mutableStateOf(editingProduct?.sku ?: "") }
    var category by remember(editingProduct) { mutableStateOf(editingProduct?.category ?: "General") }
    var unit by remember(editingProduct) { mutableStateOf(editingProduct?.unit ?: "pcs") }
    var quantityText by remember(editingProduct) {
        mutableStateOf(editingProduct?.quantity?.let { formatQty(it) } ?: "0")
    }
    var minAlertText by remember(editingProduct) {
        mutableStateOf(editingProduct?.minStockAlert?.let { formatQty(it) } ?: "5")
    }
    var costText by remember(editingProduct) {
        mutableStateOf(editingProduct?.costPrice?.toString() ?: "")
    }
    var sellText by remember(editingProduct) {
        mutableStateOf(editingProduct?.sellPrice?.toString() ?: "")
    }
    var notes by remember(editingProduct) { mutableStateOf(editingProduct?.notes ?: "") }

    val initialStore = remember(editingProduct, stores, defaultStoreId) {
        stores.firstOrNull { it.id == (editingProduct?.storeId ?: defaultStoreId) }
            ?: stores.firstOrNull { it.primaryStore }
            ?: stores.firstOrNull()
    }
    var selectedStore by remember(initialStore) { mutableStateOf(initialStore) }
    var validationError by remember { mutableStateOf<String?>(null) }

    val commonCategories = listOf("General", "Electronics", "Groceries", "Apparel", "Hardware", "Cosmetics")
    val commonUnits = listOf("pcs", "kg", "g", "box", "L", "pack", "m")

    val costVal = costText.toDoubleOrNull() ?: 0.0
    val sellVal = sellText.toDoubleOrNull() ?: 0.0
    val marginPct = if (sellVal > 0.0) ((sellVal - costVal) / sellVal) * 100.0 else 0.0

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (editingProduct == null) "Add New Product" else "Edit Product",
                style = MaterialTheme.typography.headlineSmall
            )

            OutlinedTextField(
                value = name,
                onValueChange = { name = it; validationError = null },
                label = { Text("Product Name *") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("product_name_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = sku,
                    onValueChange = { sku = it },
                    label = { Text("SKU / Barcode") },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("product_sku_input")
                )
                OutlinedButton(
                    onClick = {
                        val digits = (1..10).map { Random.nextInt(0, 10) }.joinToString("")
                        sku = "SV-$digits"
                    },
                    modifier = Modifier
                        .height(56.dp)
                        .testTag("generate_sku_button")
                ) {
                    Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Generate")
                }
            }

            // Store Selector
            if (stores.isNotEmpty()) {
                Text(
                    text = "Store / Warehouse",
                    style = MaterialTheme.typography.labelLarge
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    stores.forEach { store ->
                        FilterChip(
                            selected = selectedStore?.id == store.id,
                            onClick = { selectedStore = store },
                            label = { Text(store.name) }
                        )
                    }
                }
            }

            // Category
            OutlinedTextField(
                value = category,
                onValueChange = { category = it },
                label = { Text("Category") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                commonCategories.forEach { cat ->
                    FilterChip(
                        selected = category.equals(cat, ignoreCase = true),
                        onClick = { category = cat },
                        label = { Text(cat) }
                    )
                }
            }

            // Quantity & Low Stock Alert
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = quantityText,
                    onValueChange = { quantityText = it; validationError = null },
                    label = { Text("In Stock Qty") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("product_quantity_input")
                )
                OutlinedTextField(
                    value = minAlertText,
                    onValueChange = { minAlertText = it },
                    label = { Text("Low Stock Alert") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            // Unit
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Unit:", style = MaterialTheme.typography.labelMedium)
                commonUnits.forEach { u ->
                    FilterChip(
                        selected = unit.equals(u, ignoreCase = true),
                        onClick = { unit = u },
                        label = { Text(u) }
                    )
                }
            }

            // Cost Price & Sell Price
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = costText,
                    onValueChange = { costText = it; validationError = null },
                    label = { Text("Cost Price ($currencySymbol)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("product_cost_input")
                )
                OutlinedTextField(
                    value = sellText,
                    onValueChange = { sellText = it; validationError = null },
                    label = { Text("Sell Price ($currencySymbol)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("product_sell_input")
                )
            }

            if (sellVal > 0.0 || costVal > 0.0) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Unit Profit: ${formatMoney(sellVal - costVal, currencySymbol)}",
                            style = MaterialTheme.typography.labelMedium
                        )
                        Text(
                            text = "Margin: ${String.format("%.1f", marginPct)}%",
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMono),
                            color = if (sellVal >= costVal) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Notes (optional)") },
                maxLines = 2,
                modifier = Modifier.fillMaxWidth()
            )

            if (validationError != null) {
                Text(
                    text = validationError!!,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Cancel")
                }
                Button(
                    onClick = {
                        val qty = quantityText.toDoubleOrNull() ?: -1.0
                        val minAlert = minAlertText.toDoubleOrNull() ?: 0.0
                        val cost = costText.toDoubleOrNull() ?: 0.0
                        val sell = sellText.toDoubleOrNull() ?: 0.0
                        val store = selectedStore
                        when {
                            name.isBlank() -> validationError = "Enter a product name."
                            store == null -> validationError = "Create or select a store first."
                            qty < 0.0 -> validationError = "Quantity must be 0 or greater."
                            cost < 0.0 || sell < 0.0 -> validationError = "Prices cannot be negative."
                            else -> {
                                onSave(
                                    editingProduct?.id,
                                    name,
                                    sku,
                                    category,
                                    store,
                                    unit,
                                    qty,
                                    minAlert.coerceAtLeast(0.0),
                                    cost,
                                    sell,
                                    notes
                                )
                                onDismiss()
                            }
                        }
                    },
                    enabled = !isSubmitting,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("save_product_button")
                ) {
                    Text(if (editingProduct == null) "Save Product" else "Update")
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProductDetailSheet(
    product: Product,
    stores: List<Store>,
    currencySymbol: String,
    onDismiss: () -> Unit,
    onEditClick: () -> Unit,
    onDeleteClick: () -> Unit,
    onAdjustStock: (Double, String) -> Unit,
    onSellClick: () -> Unit,
    onTransferClick: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showAdjustDialog by remember { mutableStateOf<Boolean?>(null) } // true = IN, false = OUT
    var confirmDelete by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = product.name, style = MaterialTheme.typography.headlineSmall)
                    Text(
                        text = "${product.category} • ${product.storeName}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = formatQty(product.quantity, product.unit),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = JetBrainsMono,
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }

            if (product.sku.isNotBlank()) {
                BarcodePreviewCard(code = product.sku)
            }

            // Pricing & Valuation breakdown
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DetailMetricRow("Purchase Cost", formatMoney(product.costPrice, currencySymbol))
                    DetailMetricRow("Selling Price", formatMoney(product.sellPrice, currencySymbol))
                    DetailMetricRow(
                        "Margin / Markup",
                        "${String.format("%.1f", product.profitMarginPercent)}% / ${String.format("%.1f", product.markupPercent)}%"
                    )
                    HorizontalDivider()
                    DetailMetricRow("Stock Cost Value", formatMoney(product.stockCostValue, currencySymbol))
                    DetailMetricRow("Stock Retail Value", formatMoney(product.stockRetailValue, currencySymbol))
                    DetailMetricRow("Low-Stock Alert At", formatQty(product.minStockAlert, product.unit))
                }
            }

            if (product.notes.isNotBlank()) {
                Text(
                    text = "Notes: ${product.notes}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Primary Stock Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { showAdjustDialog = true },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("detail_stock_in_btn")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Stock In")
                }
                OutlinedButton(
                    onClick = { showAdjustDialog = false },
                    enabled = product.quantity > 0.0,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("detail_stock_out_btn")
                ) {
                    Icon(Icons.Filled.Remove, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Stock Out")
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onSellClick,
                    enabled = product.quantity > 0.0,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Filled.PointOfSale, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Record Sale")
                }
                if (stores.size > 1) {
                    OutlinedButton(
                        onClick = onTransferClick,
                        enabled = product.quantity > 0.0,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Transfer")
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                TextButton(onClick = onEditClick) {
                    Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Edit Details")
                }
                TextButton(
                    onClick = { confirmDelete = true },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) {
                    Icon(Icons.Filled.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Delete")
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    if (showAdjustDialog != null) {
        val isStockIn = showAdjustDialog!!
        var qtyInput by remember { mutableStateOf("1") }
        var reason by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAdjustDialog = null },
            title = { Text(if (isStockIn) "Add Stock (${product.name})" else "Remove Stock (${product.name})") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = qtyInput,
                        onValueChange = { qtyInput = it },
                        label = { Text("Quantity (${product.unit})") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = reason,
                        onValueChange = { reason = it },
                        label = { Text("Reason / Note (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val q = qtyInput.toDoubleOrNull() ?: 0.0
                        if (q > 0.0 && (isStockIn || q <= product.quantity)) {
                            onAdjustStock(if (isStockIn) q else -q, reason)
                            showAdjustDialog = null
                            onDismiss()
                        }
                    }
                ) {
                    Text("Confirm")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAdjustDialog = null }) { Text("Cancel") }
            }
        )
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete Product?") },
            text = { Text("Remove ${product.name} from ${product.storeName}? This cannot be undone.") },
            confirmButton = {
                Button(
                    onClick = {
                        confirmDelete = false
                        onDeleteClick()
                        onDismiss()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("Cancel") }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StockTransferSheet(
    sourceProduct: Product,
    stores: List<Store>,
    onDismiss: () -> Unit,
    onConfirmTransfer: (targetStore: Store, quantity: Double, notes: String) -> Unit
) {
    val destinationStores = stores.filter { it.id != sourceProduct.storeId }
    var selectedTarget by remember { mutableStateOf(destinationStores.firstOrNull()) }
    var qtyText by remember { mutableStateOf("1") }
    var notes by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(text = "Transfer Stock", style = MaterialTheme.typography.headlineSmall)
            Text(
                text = "${sourceProduct.name} • From ${sourceProduct.storeName} (${formatQty(sourceProduct.quantity, sourceProduct.unit)} available)",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Text("Destination Store", style = MaterialTheme.typography.labelLarge)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                destinationStores.forEach { store ->
                    FilterChip(
                        selected = selectedTarget?.id == store.id,
                        onClick = { selectedTarget = store },
                        label = { Text(store.name) }
                    )
                }
            }

            OutlinedTextField(
                value = qtyText,
                onValueChange = { qtyText = it; errorMsg = null },
                label = { Text("Quantity to Transfer (${sourceProduct.unit})") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Transfer Memo (optional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            if (errorMsg != null) {
                Text(errorMsg!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) { Text("Cancel") }
                Button(
                    onClick = {
                        val qty = qtyText.toDoubleOrNull() ?: 0.0
                        val target = selectedTarget
                        when {
                            target == null -> errorMsg = "No destination store available."
                            qty <= 0.0 || qty > sourceProduct.quantity -> errorMsg = "Enter a valid quantity up to ${formatQty(sourceProduct.quantity)}."
                            else -> {
                                onConfirmTransfer(target, qty, notes)
                                onDismiss()
                            }
                        }
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Transfer")
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun DetailMetricRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMono),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
