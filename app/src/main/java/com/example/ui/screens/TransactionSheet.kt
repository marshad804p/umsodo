package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.Party
import com.example.data.model.PartyType
import com.example.data.model.Product
import com.example.data.model.TransactionType
import com.example.ui.components.formatMoney
import com.example.ui.components.formatQty
import com.example.ui.theme.JetBrainsMono

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecordTransactionSheet(
    initialType: TransactionType,
    initialProduct: Product?,
    products: List<Product>,
    parties: List<Party>,
    currencySymbol: String,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (
        type: TransactionType,
        product: Product,
        quantity: Double,
        unitPrice: Double,
        discount: Double,
        paidAmount: Double,
        party: Party?,
        notes: String
    ) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var txType by remember { mutableStateOf(if (initialType == TransactionType.PURCHASE) TransactionType.PURCHASE else TransactionType.SALE) }
    var selectedProduct by remember { mutableStateOf(initialProduct ?: products.firstOrNull()) }

    var qtyText by remember { mutableStateOf("1") }
    var unitPriceText by remember(selectedProduct, txType) {
        val defaultPrice = if (txType == TransactionType.SALE) {
            selectedProduct?.sellPrice ?: 0.0
        } else {
            selectedProduct?.costPrice ?: 0.0
        }
        mutableStateOf(if (defaultPrice > 0.0) defaultPrice.toString() else "0")
    }
    var discountText by remember { mutableStateOf("0") }
    var paidAmountText by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    val matchingParties = parties.filter {
        if (txType == TransactionType.SALE) it.parsedType == PartyType.CUSTOMER
        else it.parsedType == PartyType.SUPPLIER
    }
    var selectedParty by remember(txType) { mutableStateOf<Party?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val qty = qtyText.toDoubleOrNull() ?: 0.0
    val unitPrice = unitPriceText.toDoubleOrNull() ?: 0.0
    val discount = discountText.toDoubleOrNull() ?: 0.0
    val computedTotal = ((qty * unitPrice) - discount).coerceAtLeast(0.0)
    val paidVal = if (paidAmountText.isBlank()) computedTotal else (paidAmountText.toDoubleOrNull() ?: 0.0)
    val dueBalance = (computedTotal - paidVal).coerceAtLeast(0.0)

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
                text = "Record Stock Movement",
                style = MaterialTheme.typography.headlineSmall
            )

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                listOf(TransactionType.SALE, TransactionType.PURCHASE).forEachIndexed { idx, type ->
                    SegmentedButton(
                        selected = txType == type,
                        onClick = { txType = type; errorMsg = null },
                        shape = SegmentedButtonDefaults.itemShape(index = idx, count = 2)
                    ) {
                        Text(if (type == TransactionType.SALE) "Sale (Stock Out)" else "Purchase (Stock In)")
                    }
                }
            }

            if (products.isEmpty()) {
                Text(
                    text = "Add a product in Inventory first before recording a sale or purchase.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error
                )
            } else {
                Text("Select Product", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    products.forEach { product ->
                        FilterChip(
                            selected = selectedProduct?.id == product.id,
                            onClick = { selectedProduct = product; errorMsg = null },
                            label = {
                                Text("${product.name} (${formatQty(product.quantity, product.unit)})")
                            }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = qtyText,
                        onValueChange = { qtyText = it; errorMsg = null },
                        label = { Text("Quantity") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("tx_quantity_input")
                    )
                    OutlinedTextField(
                        value = unitPriceText,
                        onValueChange = { unitPriceText = it; errorMsg = null },
                        label = { Text("Unit Price ($currencySymbol)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("tx_unit_price_input")
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = discountText,
                        onValueChange = { discountText = it },
                        label = { Text("Discount ($currencySymbol)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = paidAmountText,
                        onValueChange = { paidAmountText = it },
                        placeholder = { Text(formatMoney(computedTotal, currencySymbol)) },
                        label = { Text("Paid ($currencySymbol)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                if (matchingParties.isNotEmpty()) {
                    Text(
                        text = if (txType == TransactionType.SALE) "Customer (Optional, tracks credit due)"
                        else "Supplier (Optional, tracks payable due)",
                        style = MaterialTheme.typography.labelLarge
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = selectedParty == null,
                            onClick = { selectedParty = null },
                            label = { Text("Walk-in / None") }
                        )
                        matchingParties.forEach { party ->
                            FilterChip(
                                selected = selectedParty?.id == party.id,
                                onClick = { selectedParty = party },
                                label = { Text(party.name) }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Invoice / Note (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                // Total Preview
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Net Total", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = formatMoney(computedTotal, currencySymbol),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = JetBrainsMono,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        if (dueBalance > 0.01) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Unpaid Credit / Due", style = MaterialTheme.typography.bodySmall)
                                Text(
                                    text = formatMoney(dueBalance, currencySymbol),
                                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMono),
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }

            if (errorMsg != null) {
                Text(errorMsg!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) { Text("Cancel") }
                Button(
                    onClick = {
                        val prod = selectedProduct
                        when {
                            prod == null -> errorMsg = "Select a product."
                            qty <= 0.0 -> errorMsg = "Quantity must be greater than zero."
                            txType == TransactionType.SALE && qty > prod.quantity -> {
                                errorMsg = "Only ${formatQty(prod.quantity, prod.unit)} available in stock."
                            }
                            unitPrice < 0.0 || discount < 0.0 -> errorMsg = "Prices and discount cannot be negative."
                            else -> {
                                onSubmit(
                                    txType,
                                    prod,
                                    qty,
                                    unitPrice,
                                    discount,
                                    paidVal.coerceIn(0.0, computedTotal),
                                    selectedParty,
                                    notes
                                )
                                onDismiss()
                            }
                        }
                    },
                    enabled = !isSubmitting && products.isNotEmpty(),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("submit_transaction_button")
                ) {
                    Text(if (txType == TransactionType.SALE) "Confirm Sale" else "Confirm Purchase")
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
