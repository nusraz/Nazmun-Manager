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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.ShoppingBasket
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.BajarLog
import com.example.model.BankAccount
import com.example.model.BankAccountType
import com.example.model.BankSummary
import com.example.model.FinanceTransaction
import com.example.model.MealLog
import com.example.model.TransactionType
import com.example.model.epochMillisFast
import com.example.ui.components.AddEditBankDialog
import com.example.ui.components.BankSelectorStrip
import com.example.ui.components.DatePickerField
import com.example.ui.components.bankTypeIcon
import com.example.ui.theme.BajarAmber
import com.example.ui.theme.BajarAmberBg
import com.example.ui.theme.ExpenseCoral
import com.example.ui.theme.ExpenseCoralBg
import com.example.ui.theme.IncomeGreen
import com.example.ui.theme.IncomeGreenBg
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.MealTeal
import com.example.ui.theme.MealTealBg
import com.example.ui.theme.bankAccentColors
import com.example.util.DateUtils
import com.example.viewmodel.LedgerDataBundle

enum class ModifyFilter(val label: String) {
    ALL("All"),
    INCOME("Income"),
    EXPENSE("Expense"),
    MEAL("Meals"),
    BAJAR("Bajar"),
    BANKS("Banks")
}

private sealed interface ModifiableRow {
    val sortDay: Long
    val sortMillis: Long
    val uniqueKey: String

    data class TxRow(val tx: FinanceTransaction) : ModifiableRow {
        override val sortDay = tx.dateEpochDay
        override val sortMillis = tx.createdAt.epochMillisFast
        override val uniqueKey = "tx_${tx.id}"
    }

    data class MealRow(val meal: MealLog) : ModifiableRow {
        override val sortDay = meal.dateEpochDay
        override val sortMillis = meal.createdAt.epochMillisFast
        override val uniqueKey = "meal_${meal.id}"
    }

    data class BajarRow(val bajar: BajarLog) : ModifiableRow {
        override val sortDay = bajar.dateEpochDay
        override val sortMillis = bajar.createdAt.epochMillisFast
        override val uniqueKey = "bajar_${bajar.id}"
    }

    data class BankRow(val summary: BankSummary) : ModifiableRow {
        override val sortDay = Long.MAX_VALUE
        override val sortMillis = Long.MAX_VALUE
        override val uniqueKey = "bank_${summary.bank.id}"
    }
}

private data class IndexedModifiableRow(
    val row: ModifiableRow,
    val filterCategory: ModifyFilter,
    val searchText: String,
)

private fun buildIndexedModifiableRows(bundle: LedgerDataBundle): List<IndexedModifiableRow> {
    val dateCache = HashMap<Long, String>()
    fun dateLower(epochDay: Long): String = dateCache.getOrPut(epochDay) {
        DateUtils.epochDayToDisplayDate(epochDay).lowercase()
    }

    val list = ArrayList<IndexedModifiableRow>(
        bundle.transactions.size + bundle.meals.size + bundle.bajar.size + bundle.bankSummaries.size
    )
    bundle.bankSummaries.forEach { bs ->
        list.add(
            IndexedModifiableRow(
                row = ModifiableRow.BankRow(bs),
                filterCategory = ModifyFilter.BANKS,
                searchText = bs.bank.name.lowercase()
            )
        )
    }
    bundle.transactions.forEach { tx ->
        val cat = if (tx.type == TransactionType.INCOME.name) ModifyFilter.INCOME else ModifyFilter.EXPENSE
        val text = buildString {
            append(tx.category.lowercase())
            append('\n')
            append(tx.bankName.lowercase())
            if (!tx.note.isNullOrBlank()) {
                append('\n')
                append(tx.note.lowercase())
            }
            append('\n')
            append(dateLower(tx.dateEpochDay))
        }
        list.add(IndexedModifiableRow(ModifiableRow.TxRow(tx), cat, text))
    }
    bundle.meals.forEach { m ->
        val text = buildString {
            if (!m.note.isNullOrBlank()) {
                append(m.note.lowercase())
                append('\n')
            }
            append(dateLower(m.dateEpochDay))
        }
        list.add(IndexedModifiableRow(ModifiableRow.MealRow(m), ModifyFilter.MEAL, text))
    }
    bundle.bajar.forEach { b ->
        val text = buildString {
            append(b.itemTitle.lowercase())
            append('\n')
            append(b.bankName.lowercase())
            if (!b.quantityNote.isNullOrBlank()) {
                append('\n')
                append(b.quantityNote.lowercase())
            }
            append('\n')
            append(dateLower(b.dateEpochDay))
        }
        list.add(IndexedModifiableRow(ModifiableRow.BajarRow(b), ModifyFilter.BAJAR, text))
    }
    list.sortWith(
        compareByDescending<IndexedModifiableRow> { it.row is ModifiableRow.BankRow }
            .thenByDescending { it.row.sortDay }
            .thenByDescending { it.row.sortMillis }
    )
    return list
}

private fun filterIndexedRows(
    indexed: List<IndexedModifiableRow>,
    activeFilter: ModifyFilter,
    searchQuery: String,
): List<ModifiableRow> {
    val q = searchQuery.trim().lowercase()
    val out = ArrayList<ModifiableRow>(indexed.size)
    for (entry in indexed) {
        if (activeFilter != ModifyFilter.ALL && entry.filterCategory != activeFilter) continue
        if (q.isEmpty() || entry.searchText.contains(q)) {
            out.add(entry.row)
        }
    }
    return out
}

@Composable
fun ModifyScreen(
    bundle: LedgerDataBundle,
    onAddBank: (String, BankAccountType, Double, String) -> Unit,
    onUpdateBank: (String, String, BankAccountType, Double, String) -> Unit,
    onDeleteBank: (String) -> Unit,
    onUpdateTransaction: (String, TransactionType, Double, String, BankAccount, String?, Long) -> Unit,
    onDeleteTransaction: (String) -> Unit,
    onUpdateMeal: (String, Long, Double, Double, Double, String?) -> Unit,
    onDeleteMeal: (String) -> Unit,
    onUpdateBajar: (String, String, Double, BankAccount, String?, Long) -> Unit,
    onDeleteBajar: (String) -> Unit,
) {
    var searchQuery by remember { mutableStateOf("") }
    var activeFilter by remember { mutableStateOf(ModifyFilter.ALL) }

    var editingTx by remember { mutableStateOf<FinanceTransaction?>(null) }
    var editingMeal by remember { mutableStateOf<MealLog?>(null) }
    var editingBajar by remember { mutableStateOf<BajarLog?>(null) }
    var editingBank by remember { mutableStateOf<BankAccount?>(null) }
    var showNewBankInEditor by remember { mutableStateOf(false) }

    var pendingDelete by remember { mutableStateOf<ModifiableRow?>(null) }

    val indexedRows = remember(bundle) { buildIndexedModifiableRows(bundle) }
    val rows = remember(indexedRows, activeFilter, searchQuery) {
        filterIndexedRows(indexedRows, activeFilter, searchQuery)
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Column {
                Text("Modify Entries", style = MaterialTheme.typography.headlineMedium)
                Text(
                    text = "Edit or delete any Income, Khoroch, Meal, Bajar, or Bank",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                placeholder = { Text("Search category, bank, item, date...") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("modify_search_input")
            )
        }

        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
            ) {
                ModifyFilter.entries.forEach { filter ->
                    FilterChip(
                        selected = activeFilter == filter,
                        onClick = { activeFilter = filter },
                        label = { Text(filter.label) },
                        modifier = Modifier.testTag("modify_filter_${filter.name.lowercase()}")
                    )
                }
            }
        }

        if (rows.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("No matching records", style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            "Try clearing the search or choosing another filter.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(
                items = rows,
                key = { it.uniqueKey },
                contentType = { row ->
                    when (row) {
                        is ModifiableRow.TxRow -> "tx"
                        is ModifiableRow.MealRow -> "meal"
                        is ModifiableRow.BajarRow -> "bajar"
                        is ModifiableRow.BankRow -> "bank"
                    }
                }
            ) { row ->
                ModifiableItemCard(
                    row = row,
                    onEdit = {
                        when (row) {
                            is ModifiableRow.TxRow -> editingTx = row.tx
                            is ModifiableRow.MealRow -> editingMeal = row.meal
                            is ModifiableRow.BajarRow -> editingBajar = row.bajar
                            is ModifiableRow.BankRow -> editingBank = row.summary.bank
                        }
                    },
                    onDelete = { pendingDelete = row }
                )
            }
        }
    }

    // Confirm Delete Dialog
    pendingDelete?.let { target ->
        val label = when (target) {
            is ModifiableRow.TxRow -> "${target.tx.category} (${DateUtils.formatMoney(target.tx.amount)})"
            is ModifiableRow.MealRow -> "Meal on ${DateUtils.epochDayToDisplayDate(target.meal.dateEpochDay)}"
            is ModifiableRow.BajarRow -> "${target.bajar.itemTitle} (${DateUtils.formatMoney(target.bajar.amount)})"
            is ModifiableRow.BankRow -> "Bank ${target.summary.bank.name}"
        }
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Delete Entry?") },
            text = { Text("Are you sure you want to delete \"$label\"? Bank balances and reports will recalculate automatically.") },
            confirmButton = {
                Button(
                    onClick = {
                        when (target) {
                            is ModifiableRow.TxRow -> onDeleteTransaction(target.tx.id)
                            is ModifiableRow.MealRow -> onDeleteMeal(target.meal.id)
                            is ModifiableRow.BajarRow -> onDeleteBajar(target.bajar.id)
                            is ModifiableRow.BankRow -> onDeleteBank(target.summary.bank.id)
                        }
                        pendingDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("confirm_delete_button")
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Edit Transaction Dialog
    editingTx?.let { tx ->
        EditTransactionDialog(
            tx = tx,
            bankSummaries = bundle.bankSummaries,
            onDismiss = { editingTx = null },
            onAddNewBank = { showNewBankInEditor = true },
            onSave = { type, amount, cat, bank, note, epochDay ->
                onUpdateTransaction(tx.id, type, amount, cat, bank, note, epochDay)
                editingTx = null
            }
        )
    }

    // Edit Meal Dialog
    editingMeal?.let { meal ->
        EditMealDialog(
            meal = meal,
            onDismiss = { editingMeal = null },
            onSave = { epochDay, b, l, d, note ->
                onUpdateMeal(meal.id, epochDay, b, l, d, note)
                editingMeal = null
            }
        )
    }

    // Edit Bajar Dialog
    editingBajar?.let { bajar ->
        EditBajarDialog(
            bajar = bajar,
            bankSummaries = bundle.bankSummaries,
            onDismiss = { editingBajar = null },
            onAddNewBank = { showNewBankInEditor = true },
            onSave = { title, amount, bank, qty, epochDay ->
                onUpdateBajar(bajar.id, title, amount, bank, qty, epochDay)
                editingBajar = null
            }
        )
    }

    // Edit Bank Dialog
    editingBank?.let { bank ->
        AddEditBankDialog(
            initialBank = bank,
            onDismiss = { editingBank = null },
            onSave = { name, type, bal, color ->
                onUpdateBank(bank.id, name, type, bal, color)
                editingBank = null
            }
        )
    }

    if (showNewBankInEditor) {
        AddEditBankDialog(
            onDismiss = { showNewBankInEditor = false },
            onSave = { name, type, bal, color ->
                onAddBank(name, type, bal, color)
                showNewBankInEditor = false
            }
        )
    }
}

@Composable
private fun ModifiableItemCard(
    row: ModifiableRow,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val (icon, tint, bg) = when (row) {
        is ModifiableRow.TxRow -> if (row.tx.type == TransactionType.INCOME.name) {
            Triple(Icons.Rounded.ArrowDownward, IncomeGreen, IncomeGreenBg)
        } else {
            Triple(Icons.Rounded.ArrowUpward, ExpenseCoral, ExpenseCoralBg)
        }
        is ModifiableRow.MealRow -> Triple(Icons.Rounded.Restaurant, MealTeal, MealTealBg)
        is ModifiableRow.BajarRow -> Triple(Icons.Rounded.ShoppingBasket, BajarAmber, BajarAmberBg)
        is ModifiableRow.BankRow -> {
            val (c, _) = bankAccentColors(row.summary.bank.accentColorKey)
            Triple(bankTypeIcon(row.summary.bank.accountType), c, c.copy(alpha = 0.14f))
        }
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(start = 14.dp, top = 12.dp, bottom = 12.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = bg,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.size(42.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, tint = tint)
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                val title = when (row) {
                    is ModifiableRow.TxRow -> row.tx.category
                    is ModifiableRow.MealRow -> "Meal (${DateUtils.formatMealCount(row.meal.totalMeals)})"
                    is ModifiableRow.BajarRow -> row.bajar.itemTitle
                    is ModifiableRow.BankRow -> row.summary.bank.name
                }
                val subtitle = when (row) {
                    is ModifiableRow.TxRow -> "${DateUtils.epochDayToShortDate(row.tx.dateEpochDay)} • ${row.tx.bankName}" +
                        if (!row.tx.note.isNullOrBlank()) " • ${row.tx.note}" else ""
                    is ModifiableRow.MealRow -> "${DateUtils.epochDayToShortDate(row.meal.dateEpochDay)} • B:${DateUtils.formatMealCount(row.meal.breakfastCount)} L:${DateUtils.formatMealCount(row.meal.lunchCount)} D:${DateUtils.formatMealCount(row.meal.dinnerCount)}"
                    is ModifiableRow.BajarRow -> "${DateUtils.epochDayToShortDate(row.bajar.dateEpochDay)} • ${row.bajar.bankName}"
                    is ModifiableRow.BankRow -> "${row.summary.bank.accountType} • Balance: ${DateUtils.formatMoney(row.summary.currentBalance)}"
                }
                val amountLabel = when (row) {
                    is ModifiableRow.TxRow -> if (row.tx.type == TransactionType.INCOME.name) {
                        "+${DateUtils.formatMoney(row.tx.amount)}"
                    } else {
                        "-${DateUtils.formatMoney(row.tx.amount)}"
                    }
                    is ModifiableRow.MealRow -> "${DateUtils.formatMealCount(row.meal.totalMeals)}x"
                    is ModifiableRow.BajarRow -> "-${DateUtils.formatMoney(row.bajar.amount)}"
                    is ModifiableRow.BankRow -> DateUtils.formatMoney(row.summary.currentBalance)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = amountLabel,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontFamily = JetBrainsMono,
                            fontWeight = FontWeight.Bold
                        ),
                        color = tint
                    )
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(
                onClick = onEdit,
                modifier = Modifier.testTag("edit_${row.uniqueKey}")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = "Edit entry",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier.testTag("delete_${row.uniqueKey}")
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Delete entry",
                    tint = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

@Composable
private fun EditTransactionDialog(
    tx: FinanceTransaction,
    bankSummaries: List<BankSummary>,
    onDismiss: () -> Unit,
    onAddNewBank: () -> Unit,
    onSave: (TransactionType, Double, String, BankAccount, String?, Long) -> Unit,
) {
    var type by remember { mutableStateOf(TransactionType.fromRaw(tx.type)) }
    var amountText by remember { mutableStateOf(tx.amount.toString()) }
    var category by remember { mutableStateOf(tx.category) }
    var note by remember { mutableStateOf(tx.note.orEmpty()) }
    var epochDay by remember { mutableLongStateOf(tx.dateEpochDay) }
    var selectedBankId by remember { mutableStateOf(tx.bankId) }
    var err by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Entry") },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    TransactionType.entries.forEachIndexed { idx, t ->
                        SegmentedButton(
                            selected = type == t,
                            onClick = { type = t },
                            shape = SegmentedButtonDefaults.itemShape(idx, TransactionType.entries.size)
                        ) {
                            Text(t.label)
                        }
                    }
                }
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it; err = null },
                    label = { Text("Amount (৳)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = category,
                    onValueChange = { category = it; err = null },
                    label = { Text("Category") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                DatePickerField(epochDay = epochDay, onDateSelected = { epochDay = it })
                BankSelectorStrip(
                    bankSummaries = bankSummaries,
                    selectedBankId = selectedBankId,
                    onSelectBank = { selectedBankId = it.id; err = null },
                    onAddNewBank = onAddNewBank
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Note") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (err != null) {
                    Text(err!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amt = amountText.toDoubleOrNull()
                    val bank = bankSummaries.firstOrNull { it.bank.id == selectedBankId }?.bank
                        ?: bankSummaries.firstOrNull()?.bank
                    when {
                        amt == null || !amt.isFinite() || amt <= 0.0 -> err = "Enter a valid positive amount."
                        amt > 1_000_000_000.0 -> err = "Amount cannot exceed 1,000,000,000."
                        category.trim().isEmpty() -> err = "Enter a category."
                        bank == null -> err = "Select a bank/wallet."
                        else -> onSave(type, amt, category.trim(), bank, note, epochDay)
                    }
                }
            ) { Text("Update") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun EditMealDialog(
    meal: MealLog,
    onDismiss: () -> Unit,
    onSave: (Long, Double, Double, Double, String?) -> Unit,
) {
    var epochDay by remember { mutableLongStateOf(meal.dateEpochDay) }
    var b by remember { mutableDoubleStateOf(meal.breakfastCount) }
    var l by remember { mutableDoubleStateOf(meal.lunchCount) }
    var d by remember { mutableDoubleStateOf(meal.dinnerCount) }
    var note by remember { mutableStateOf(meal.note.orEmpty()) }
    var err by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Meal Hishab") },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                DatePickerField(epochDay = epochDay, onDateSelected = { epochDay = it })
                MealStepperRow("Breakfast", b, { b = it; err = null }, "edit_b")
                MealStepperRow("Lunch", l, { l = it; err = null }, "edit_l")
                MealStepperRow("Dinner", d, { d = it; err = null }, "edit_d")
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Note") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (err != null) {
                    Text(err!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (b + l + d <= 0.0) {
                        err = "Total meals must be greater than 0."
                    } else {
                        onSave(epochDay, b, l, d, note)
                    }
                }
            ) { Text("Update") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun EditBajarDialog(
    bajar: BajarLog,
    bankSummaries: List<BankSummary>,
    onDismiss: () -> Unit,
    onAddNewBank: () -> Unit,
    onSave: (String, Double, BankAccount, String?, Long) -> Unit,
) {
    var title by remember { mutableStateOf(bajar.itemTitle) }
    var amountText by remember { mutableStateOf(bajar.amount.toString()) }
    var qty by remember { mutableStateOf(bajar.quantityNote.orEmpty()) }
    var epochDay by remember { mutableLongStateOf(bajar.dateEpochDay) }
    var selectedBankId by remember { mutableStateOf(bajar.bankId) }
    var err by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Bajar Khoroch") },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it; err = null },
                    label = { Text("Bajar Items") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it; err = null },
                    label = { Text("Amount (৳)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = qty,
                    onValueChange = { qty = it },
                    label = { Text("Quantity / Details") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                DatePickerField(epochDay = epochDay, onDateSelected = { epochDay = it })
                BankSelectorStrip(
                    bankSummaries = bankSummaries,
                    selectedBankId = selectedBankId,
                    onSelectBank = { selectedBankId = it.id; err = null },
                    onAddNewBank = onAddNewBank
                )
                if (err != null) {
                    Text(err!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amt = amountText.toDoubleOrNull()
                    val bank = bankSummaries.firstOrNull { it.bank.id == selectedBankId }?.bank
                        ?: bankSummaries.firstOrNull()?.bank
                    when {
                        title.trim().isEmpty() -> err = "Enter bajar item title."
                        amt == null || !amt.isFinite() || amt <= 0.0 -> err = "Enter a valid positive amount."
                        amt > 1_000_000_000.0 -> err = "Amount cannot exceed 1,000,000,000."
                        bank == null -> err = "Select a bank/wallet."
                        else -> onSave(title.trim(), amt, bank, qty, epochDay)
                    }
                }
            ) { Text("Update") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
