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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.Expense
import com.example.data.model.Party
import com.example.data.model.PartyType
import com.example.data.model.Store
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.formatMoney
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.JetBrainsMono

@Composable
fun BusinessScreen(
    profileState: UiState<UserProfile?>,
    storesState: UiState<List<Store>>,
    partiesState: UiState<List<Party>>,
    expensesState: UiState<List<Expense>>,
    currencySymbol: String,
    userEmail: String,
    onSaveParty: (String?, String, PartyType, String, String, String, Double, String) -> Unit,
    onSettleParty: (Party, Double) -> Unit,
    onDeleteParty: (String) -> Unit,
    onSaveExpense: (String?, String, String, Double, Store?, String) -> Unit,
    onDeleteExpense: (String) -> Unit,
    onSaveStore: (String?, String, String, Boolean) -> Unit,
    onDeleteStore: (String) -> Unit,
    onUpdateProfile: (String, String) -> Unit,
    onSignOutClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedSection by remember { mutableIntStateOf(0) } // 0: Contacts, 1: Expenses, 2: Stores, 3: Settings
    val stores = (storesState as? UiState.Success)?.data.orEmpty()
    val parties = (partiesState as? UiState.Success)?.data.orEmpty()
    val expenses = (expensesState as? UiState.Success)?.data.orEmpty()
    val profile = (profileState as? UiState.Success)?.data

    var showPartyDialog by remember { mutableStateOf<Party?>(null) }
    var creatingParty by remember { mutableStateOf(false) }
    var settlingParty by remember { mutableStateOf<Party?>(null) }
    var creatingExpense by remember { mutableStateOf(false) }
    var creatingStore by remember { mutableStateOf(false) }

    Box(modifier = modifier.fillMaxSize()) {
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
                    Text(
                        text = "Business Ledgers",
                        style = MaterialTheme.typography.headlineMedium
                    )

                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        val tabs = listOf("Contacts", "Expenses", "Stores", "Settings")
                        tabs.forEachIndexed { idx, label ->
                            SegmentedButton(
                                selected = selectedSection == idx,
                                onClick = { selectedSection = idx },
                                shape = SegmentedButtonDefaults.itemShape(index = idx, count = tabs.size),
                                modifier = Modifier.testTag("business_tab_${label.lowercase()}")
                            ) {
                                Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }

            when (selectedSection) {
                0 -> { // Customers & Suppliers
                    item {
                        val receivables = parties.filter { it.parsedType == PartyType.CUSTOMER }.sumOf { it.balanceDue }
                        val payables = parties.filter { it.parsedType == PartyType.SUPPLIER }.sumOf { it.balanceDue }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                modifier = Modifier.weight(1f),
                                shape = MaterialTheme.shapes.medium,
                                color = MaterialTheme.colorScheme.tertiaryContainer
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text("To Receive", style = MaterialTheme.typography.bodySmall)
                                    Text(
                                        text = formatMoney(receivables, currencySymbol),
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontFamily = JetBrainsMono,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = MaterialTheme.colorScheme.onTertiaryContainer
                                    )
                                }
                            }
                            Surface(
                                modifier = Modifier.weight(1f),
                                shape = MaterialTheme.shapes.medium,
                                color = MaterialTheme.colorScheme.secondaryContainer
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text("To Pay", style = MaterialTheme.typography.bodySmall)
                                    Text(
                                        text = formatMoney(payables, currencySymbol),
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontFamily = JetBrainsMono,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                }
                            }
                        }
                    }

                    item {
                        Button(
                            onClick = { creatingParty = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("add_party_button")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Add Customer or Supplier")
                        }
                    }

                    if (parties.isEmpty()) {
                        item {
                            EmptyStatePanel(
                                title = "No customers or suppliers yet",
                                subtitle = "Add contacts to track credit sales, partial payments, and supplier payables.",
                                icon = Icons.Filled.People
                            )
                        }
                    } else {
                        items(parties, key = { it.id }) { party ->
                            OutlinedCard(
                                onClick = { showPartyDialog = party },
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
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(party.name, style = MaterialTheme.typography.titleSmall)
                                            Surface(
                                                shape = MaterialTheme.shapes.extraSmall,
                                                color = if (party.parsedType == PartyType.CUSTOMER)
                                                    MaterialTheme.colorScheme.primaryContainer
                                                else MaterialTheme.colorScheme.secondaryContainer
                                            ) {
                                                Text(
                                                    text = party.parsedType.label,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                        if (party.phone.isNotBlank()) {
                                            Text(
                                                text = party.phone,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text(
                                                text = formatMoney(party.balanceDue, currencySymbol),
                                                style = MaterialTheme.typography.titleSmall.copy(
                                                    fontFamily = JetBrainsMono,
                                                    fontWeight = FontWeight.Bold
                                                ),
                                                color = if (party.balanceDue > 0.0) MaterialTheme.colorScheme.error
                                                else MaterialTheme.colorScheme.tertiary
                                            )
                                            Text(
                                                text = if (party.balanceDue > 0.0) "Due" else "Settled",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        if (party.balanceDue > 0.0) {
                                            IconButton(onClick = { settlingParty = party }) {
                                                Icon(
                                                    Icons.Filled.Payments,
                                                    contentDescription = "Settle balance",
                                                    tint = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                        }
                                        IconButton(onClick = { onDeleteParty(party.id) }) {
                                            Icon(
                                                Icons.Filled.DeleteOutline,
                                                contentDescription = "Delete contact",
                                                tint = MaterialTheme.colorScheme.error
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                1 -> { // Expenses
                    item {
                        val totalExp = expenses.sumOf { it.amount }
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Total Operating Expenses", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = formatMoney(totalExp, currencySymbol),
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontFamily = JetBrainsMono,
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                            }
                        }
                    }

                    item {
                        Button(
                            onClick = { creatingExpense = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("add_expense_button")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Record Expense")
                        }
                    }

                    if (expenses.isEmpty()) {
                        item {
                            EmptyStatePanel(
                                title = "No expenses logged",
                                subtitle = "Track rent, electricity, salaries, shipping, and other overhead costs.",
                                icon = Icons.AutoMirrored.Filled.ReceiptLong
                            )
                        }
                    } else {
                        items(expenses, key = { it.id }) { exp ->
                            OutlinedCard(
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
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(exp.title, style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            text = "${exp.category}${if (exp.storeName.isNotBlank()) " • ${exp.storeName}" else ""} • ${formatTimestamp(exp.createdAt)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = formatMoney(exp.amount, currencySymbol),
                                            style = MaterialTheme.typography.titleSmall.copy(
                                                fontFamily = JetBrainsMono,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = MaterialTheme.colorScheme.error
                                        )
                                        IconButton(onClick = { onDeleteExpense(exp.id) }) {
                                            Icon(
                                                Icons.Filled.DeleteOutline,
                                                contentDescription = "Delete expense",
                                                tint = MaterialTheme.colorScheme.error
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                2 -> { // Stores / Warehouses
                    item {
                        Button(
                            onClick = { creatingStore = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("add_store_button")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Add Store / Warehouse")
                        }
                    }

                    if (stores.isEmpty()) {
                        item {
                            EmptyStatePanel(
                                title = "No stores configured",
                                subtitle = "Create a warehouse or retail shop location to organize your stock.",
                                icon = Icons.Filled.Storefront
                            )
                        }
                    } else {
                        items(stores, key = { it.id }) { store ->
                            OutlinedCard(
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
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text(store.name, style = MaterialTheme.typography.titleSmall)
                                            if (store.primaryStore) {
                                                Surface(
                                                    shape = MaterialTheme.shapes.extraSmall,
                                                    color = MaterialTheme.colorScheme.primaryContainer
                                                ) {
                                                    Text(
                                                        text = "Primary",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                        }
                                        if (store.location.isNotBlank()) {
                                            Text(
                                                text = store.location,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    if (stores.size > 1) {
                                        IconButton(onClick = { onDeleteStore(store.id) }) {
                                            Icon(
                                                Icons.Filled.DeleteOutline,
                                                contentDescription = "Delete store",
                                                tint = MaterialTheme.colorScheme.error
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                3 -> { // Settings & Account
                    item {
                        var bizName by remember(profile?.businessName) {
                            mutableStateOf(profile?.businessName ?: "My Inventory Store")
                        }
                        var curr by remember(profile?.currencySymbol) {
                            mutableStateOf(profile?.currencySymbol ?: "$")
                        }
                        val currencies = listOf("$", "₹", "Rs", "€", "£", "AED")

                        OutlinedCard(
                            shape = MaterialTheme.shapes.medium,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Filled.Settings, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Text("Business Profile", style = MaterialTheme.typography.titleMedium)
                                }

                                OutlinedTextField(
                                    value = bizName,
                                    onValueChange = { bizName = it },
                                    label = { Text("Business / Shop Name") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )

                                Text("Currency Symbol", style = MaterialTheme.typography.labelLarge)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    currencies.forEach { sym ->
                                        FilterChip(
                                            selected = curr == sym,
                                            onClick = { curr = sym },
                                            label = { Text(sym) }
                                        )
                                    }
                                }

                                Button(
                                    onClick = {
                                        if (bizName.isNotBlank() && curr.isNotBlank()) {
                                            onUpdateProfile(bizName, curr)
                                        }
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("save_profile_button")
                                ) {
                                    Text("Save Business Settings")
                                }
                            }
                        }
                    }

                    item {
                        OutlinedCard(
                            shape = MaterialTheme.shapes.medium,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text("Cloud Account", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "Signed in as ${userEmail.ifBlank { "Google User" }}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                OutlinedButton(
                                    onClick = onSignOutClick,
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("sign_out_button")
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Sign Out")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Dialogs
    if (creatingParty || showPartyDialog != null) {
        PartyEditorDialog(
            editingParty = showPartyDialog,
            onDismiss = { creatingParty = false; showPartyDialog = null },
            onSave = { name, type, phone, email, address, balance, notes ->
                onSaveParty(showPartyDialog?.id, name, type, phone, email, address, balance, notes)
                creatingParty = false
                showPartyDialog = null
            }
        )
    }

    if (settlingParty != null) {
        val party = settlingParty!!
        var payText by remember(party) { mutableStateOf(party.balanceDue.toString()) }
        AlertDialog(
            onDismissRequest = { settlingParty = null },
            title = { Text("Record Payment — ${party.name}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Outstanding Balance: ${formatMoney(party.balanceDue, currencySymbol)}")
                    OutlinedTextField(
                        value = payText,
                        onValueChange = { payText = it },
                        label = { Text("Payment Amount ($currencySymbol)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    val amt = payText.toDoubleOrNull() ?: 0.0
                    if (amt > 0.0) {
                        onSettleParty(party, amt)
                        settlingParty = null
                    }
                }) {
                    Text("Apply Payment")
                }
            },
            dismissButton = {
                TextButton(onClick = { settlingParty = null }) { Text("Cancel") }
            }
        )
    }

    if (creatingExpense) {
        ExpenseEditorDialog(
            stores = stores,
            currencySymbol = currencySymbol,
            onDismiss = { creatingExpense = false },
            onSave = { title, category, amount, store, notes ->
                onSaveExpense(null, title, category, amount, store, notes)
                creatingExpense = false
            }
        )
    }

    if (creatingStore) {
        StoreEditorDialog(
            onDismiss = { creatingStore = false },
            onSave = { name, location, primary ->
                onSaveStore(null, name, location, primary)
                creatingStore = false
            }
        )
    }
}

@Composable
private fun PartyEditorDialog(
    editingParty: Party?,
    onDismiss: () -> Unit,
    onSave: (String, PartyType, String, String, String, Double, String) -> Unit
) {
    var name by remember(editingParty) { mutableStateOf(editingParty?.name ?: "") }
    var partyType by remember(editingParty) { mutableStateOf(editingParty?.parsedType ?: PartyType.CUSTOMER) }
    var phone by remember(editingParty) { mutableStateOf(editingParty?.phone ?: "") }
    var balanceText by remember(editingParty) { mutableStateOf(editingParty?.balanceDue?.toString() ?: "0") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (editingParty == null) "Add Contact" else "Edit Contact") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    PartyType.entries.forEachIndexed { idx, type ->
                        SegmentedButton(
                            selected = partyType == type,
                            onClick = { partyType = type },
                            shape = SegmentedButtonDefaults.itemShape(index = idx, count = 2)
                        ) {
                            Text(type.label)
                        }
                    }
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Name *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("Phone (optional)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = balanceText,
                    onValueChange = { balanceText = it },
                    label = { Text("Opening Balance Due") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = {
                val bal = (balanceText.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)
                if (name.isNotBlank()) {
                    onSave(name, partyType, phone, editingParty?.email ?: "", editingParty?.address ?: "", bal, editingParty?.notes ?: "")
                }
            }) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun ExpenseEditorDialog(
    stores: List<Store>,
    currencySymbol: String,
    onDismiss: () -> Unit,
    onSave: (String, String, Double, Store?, String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Rent") }
    var amountText by remember { mutableStateOf("") }
    var selectedStore by remember { mutableStateOf(stores.firstOrNull { it.primaryStore } ?: stores.firstOrNull()) }
    var notes by remember { mutableStateOf("") }
    val categories = listOf("Rent", "Utilities", "Salaries", "Logistics", "Supplies", "Other")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Record Business Expense") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Expense Title *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Amount ($currencySymbol) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    categories.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat) }
                        )
                    }
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = {
                val amt = amountText.toDoubleOrNull() ?: 0.0
                if (title.isNotBlank() && amt > 0.0) {
                    onSave(title, category, amt, selectedStore, notes)
                }
            }) {
                Text("Save Expense")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun StoreEditorDialog(
    onDismiss: () -> Unit,
    onSave: (String, String, Boolean) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var location by remember { mutableStateOf("") }
    var primaryStore by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Store / Warehouse") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Store Name *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = location,
                    onValueChange = { location = it },
                    label = { Text("Location / Address") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = primaryStore, onCheckedChange = { primaryStore = it })
                    Text("Set as primary warehouse", style = MaterialTheme.typography.bodyMedium)
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                if (name.isNotBlank()) {
                    onSave(name, location, primaryStore)
                }
            }) {
                Text("Add Store")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
