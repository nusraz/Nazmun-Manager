package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.ShoppingBasket
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.model.BankAccount
import com.example.model.BankAccountType
import com.example.model.TransactionType
import com.example.ui.components.AddEditBankDialog
import com.example.ui.components.BankSelectorStrip
import com.example.ui.components.DatePickerField
import com.example.ui.components.InstantChoiceChip
import com.example.ui.components.InstantSegmentedBar
import com.example.ui.components.rememberSilkyFlingBehavior
import com.example.ui.components.rememberSmoothScrollConnection
import com.example.ui.theme.BajarAmber
import com.example.ui.theme.ExpenseCoral
import com.example.ui.theme.IncomeGreen
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.MealTeal
import com.example.ui.theme.MealTealBg
import com.example.util.DateUtils
import com.example.viewmodel.LedgerDataBundle

import com.example.data.CategoryDefaults
import com.example.ui.components.AddCategoryDialog
import com.example.ui.components.CategoryMultiSelectSection

enum class EntryTab(val label: String) {
    INCOME_EXPENSE("Income / Khoroch"),
    MEAL("Meal Hishab"),
    BAJAR("Bajar")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EntryScreen(
    bundle: LedgerDataBundle,
    isBusy: Boolean,
    initialTab: EntryTab = EntryTab.INCOME_EXPENSE,
    entryTabNonce: Int = 0,
    customIncomeCategories: Set<String> = emptySet(),
    customExpenseCategories: Set<String> = emptySet(),
    onAddCustomCategory: (TransactionType, String, (String) -> Unit) -> Unit = { _, _, _ -> },
    onAddBank: (String, BankAccountType, Double, String) -> Unit,
    onSaveTransaction: (TransactionType, Double, String, BankAccount, String?, Long, () -> Unit) -> Unit,
    onSaveMeal: (Long, Double, Double, Double, String?, () -> Unit) -> Unit,
    onSaveBajar: (String, Double, BankAccount, String?, Long, () -> Unit) -> Unit,
) {
    val activeTabState = remember { mutableStateOf(initialTab) }
    LaunchedEffect(initialTab, entryTabNonce) {
        activeTabState.value = initialTab
    }
    var showAddBankDialog by remember { mutableStateOf(false) }
    var showAddCategoryDialog by remember { mutableStateOf(false) }

    // Shared selected bank ID across Income/Expense & Bajar
    var selectedBankId by remember { mutableStateOf(bundle.banks.firstOrNull()?.id) }
    LaunchedEffect(bundle.banks) {
        if (selectedBankId == null || bundle.banks.none { it.id == selectedBankId }) {
            selectedBankId = bundle.banks.firstOrNull()?.id
        }
    }
    val selectedSummary = bundle.bankSummaries.firstOrNull { it.bank.id == selectedBankId }

    // Income / Expense states
    var txType by remember { mutableStateOf(TransactionType.EXPENSE) }
    var txAmount by remember { mutableStateOf("") }
    var selectedCategories by remember(txType) {
        mutableStateOf(
            if (txType == TransactionType.INCOME) setOf("Salary") else setOf("Transport")
        )
    }
    var txNote by remember { mutableStateOf("") }
    var txEpochDay by remember { mutableLongStateOf(DateUtils.todayEpochDay()) }
    var txError by remember { mutableStateOf<String?>(null) }

    // Meal states
    var mealEpochDay by remember { mutableLongStateOf(DateUtils.todayEpochDay()) }
    var breakfast by remember { mutableDoubleStateOf(1.0) }
    var lunch by remember { mutableDoubleStateOf(1.0) }
    var dinner by remember { mutableDoubleStateOf(1.0) }
    var mealNote by remember { mutableStateOf("") }
    var mealError by remember { mutableStateOf<String?>(null) }

    // Bajar states
    var bajarTitle by remember { mutableStateOf("") }
    var bajarAmount by remember { mutableStateOf("") }
    var bajarQty by remember { mutableStateOf("") }
    var bajarEpochDay by remember { mutableLongStateOf(DateUtils.todayEpochDay()) }
    var bajarError by remember { mutableStateOf<String?>(null) }

    val scrollState = rememberScrollState()
    val smoothScroll = rememberSmoothScrollConnection(scrollState)
    val silkyFling = rememberSilkyFlingBehavior(smoothScroll)

    Column(
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier
            .fillMaxSize()
            .nestedScroll(smoothScroll)
            .verticalScroll(scrollState, flingBehavior = silkyFling)
            .padding(16.dp)
    ) {
        Column {
            Text("New Entry", style = MaterialTheme.typography.headlineMedium)
            Text(
                text = "Log daily Income, Khoroch, Meal counts, or Bajar expenses",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        EntryTabBar(
            activeTabState = activeTabState,
            onSelectTab = { activeTabState.value = it }
        )

        when (activeTabState.value) {
            EntryTab.INCOME_EXPENSE -> {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(22.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            InstantSegmentedBar(
                                options = TransactionType.entries,
                                selected = txType,
                                labelProvider = { if (it == TransactionType.INCOME) "Income (+)" else "Khoroch (-)" },
                                onSelect = { type ->
                                    txType = type
                                    selectedCategories = if (type == TransactionType.INCOME) setOf("Salary") else setOf("Transport")
                                },
                                testTagProvider = { "tx_type_${it.name.lowercase()}" }
                            )

                            OutlinedTextField(
                                value = txAmount,
                                onValueChange = { txAmount = it; txError = null },
                                label = { Text("Amount (৳)") },
                                placeholder = { Text("0") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("tx_amount_input")
                            )

                            DatePickerField(
                                epochDay = txEpochDay,
                                onDateSelected = { txEpochDay = it },
                                label = "Entry Date"
                            )

                            BankSelectorStrip(
                                bankSummaries = bundle.bankSummaries,
                                selectedBankId = selectedBankId,
                                onSelectBank = { selectedBankId = it.id; txError = null },
                                onAddNewBank = { showAddBankDialog = true }
                            )

                            // Live projected balance preview!
                            val parsedAmt = txAmount.toDoubleOrNull()?.takeIf { it.isFinite() }
                            if (selectedSummary != null && parsedAmt != null && parsedAmt > 0) {
                                val projected = if (txType == TransactionType.INCOME) {
                                    selectedSummary.currentBalance + parsedAmt
                                } else {
                                    selectedSummary.currentBalance - parsedAmt
                                }
                                Surface(
                                    color = if (txType == TransactionType.INCOME) {
                                        IncomeGreen.copy(alpha = 0.1f)
                                    } else {
                                        ExpenseCoral.copy(alpha = 0.1f)
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "${selectedSummary.bank.name} after entry:",
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                        Text(
                                            text = DateUtils.formatMoney(projected),
                                            style = MaterialTheme.typography.titleSmall.copy(
                                                fontFamily = JetBrainsMono,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = if (txType == TransactionType.INCOME) IncomeGreen else ExpenseCoral
                                        )
                                    }
                                }
                            }

                            val availableCategories = remember(txType, customIncomeCategories, customExpenseCategories, bundle.transactions) {
                                val base = if (txType == TransactionType.INCOME) CategoryDefaults.DEFAULT_INCOME_CATEGORIES else CategoryDefaults.DEFAULT_EXPENSE_CATEGORIES
                                val custom = if (txType == TransactionType.INCOME) customIncomeCategories else customExpenseCategories
                                val used = bundle.transactions
                                    .filter { it.type == txType.name }
                                    .flatMap { it.category.split(",") }
                                    .map { it.trim() }
                                    .filter { it.isNotEmpty() }
                                (base + custom + used).distinct()
                            }

                            CategoryMultiSelectSection(
                                txType = txType,
                                availableCategories = availableCategories,
                                selectedCategories = selectedCategories,
                                onToggleCategory = { cat ->
                                    selectedCategories = if (selectedCategories.contains(cat)) {
                                        if (selectedCategories.size > 1) selectedCategories - cat else selectedCategories
                                    } else {
                                        selectedCategories + cat
                                    }
                                    txError = null
                                },
                                onAddNewCategory = { showAddCategoryDialog = true }
                            )

                            if (showAddCategoryDialog) {
                                AddCategoryDialog(
                                    type = txType,
                                    onDismiss = { showAddCategoryDialog = false },
                                    onConfirm = { name ->
                                        onAddCustomCategory(txType, name) { added ->
                                            selectedCategories = selectedCategories + added
                                            showAddCategoryDialog = false
                                        }
                                    }
                                )
                            }

                            OutlinedTextField(
                                value = txNote,
                                onValueChange = { txNote = it },
                                label = { Text("Note (Optional)") },
                                placeholder = { Text("Details about this entry...") },
                                maxLines = 2,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("tx_note_input")
                            )

                            if (txError != null) {
                                Text(txError!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                            }

                            Button(
                                onClick = {
                                    val amt = txAmount.toDoubleOrNull()
                                    val bank = selectedSummary?.bank
                                    when {
                                        amt == null || !amt.isFinite() || amt <= 0.0 -> txError = "Enter a valid amount greater than 0."
                                        amt > 1_000_000_000.0 -> txError = "Amount cannot exceed 1,000,000,000."
                                        selectedCategories.isEmpty() -> txError = "Please select at least one category."
                                        bank == null -> txError = "Please add and select a bank/wallet first."
                                        else -> onSaveTransaction(
                                            txType,
                                            amt,
                                            selectedCategories.joinToString(", ").take(50),
                                            bank,
                                            txNote,
                                            txEpochDay
                                        ) {
                                            txAmount = ""
                                            txNote = ""
                                            selectedCategories = if (txType == TransactionType.INCOME) setOf("Salary") else setOf("Transport")
                                        }
                                    }
                                },
                                enabled = !isBusy,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (txType == TransactionType.INCOME) IncomeGreen else ExpenseCoral
                                ),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("save_tx_button")
                            ) {
                                Icon(Icons.Rounded.SwapHoriz, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Save ${txType.label}")
                            }
                    }
                }
            }
            EntryTab.MEAL -> {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(22.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            DatePickerField(
                                epochDay = mealEpochDay,
                                onDateSelected = { mealEpochDay = it },
                                label = "Meal Date"
                            )

                            Surface(
                                color = MealTealBg,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(16.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Rounded.Restaurant, contentDescription = null, tint = MealTeal)
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Total Meals for Day", style = MaterialTheme.typography.titleSmall, color = MealTeal)
                                    }
                                    Text(
                                        text = DateUtils.formatMealCount(breakfast + lunch + dinner),
                                        style = MaterialTheme.typography.headlineMedium.copy(
                                            fontFamily = JetBrainsMono,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = MealTeal
                                    )
                                }
                            }

                            MealStepperRow(
                                label = "Breakfast (Shokal)",
                                count = breakfast,
                                onChange = { breakfast = it; mealError = null },
                                tagPrefix = "breakfast"
                            )
                            MealStepperRow(
                                label = "Lunch (Dupur)",
                                count = lunch,
                                onChange = { lunch = it; mealError = null },
                                tagPrefix = "lunch"
                            )
                            MealStepperRow(
                                label = "Dinner (Raat)",
                                count = dinner,
                                onChange = { dinner = it; mealError = null },
                                tagPrefix = "dinner"
                            )

                            OutlinedTextField(
                                value = mealNote,
                                onValueChange = { mealNote = it },
                                label = { Text("Note (Optional)") },
                                placeholder = { Text("e.g., Guest +1 at lunch") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("meal_note_input")
                            )

                            if (mealError != null) {
                                Text(mealError!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                            }

                            Button(
                                onClick = {
                                    val total = breakfast + lunch + dinner
                                    if (total <= 0.0) {
                                        mealError = "Total meal count must be greater than 0."
                                    } else {
                                        onSaveMeal(mealEpochDay, breakfast, lunch, dinner, mealNote) {
                                            mealNote = ""
                                        }
                                    }
                                },
                                enabled = !isBusy,
                                colors = ButtonDefaults.buttonColors(containerColor = MealTeal),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("save_meal_button")
                            ) {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Save Meal Hishab")
                            }
                    }
                }
            }
            EntryTab.BAJAR -> {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(22.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            OutlinedTextField(
                                value = bajarTitle,
                                onValueChange = { bajarTitle = it; bajarError = null },
                                label = { Text("Bajar Items") },
                                placeholder = { Text("e.g., Chal, Dal, Rui Fish, Vegetables") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("bajar_title_input")
                            )

                            OutlinedTextField(
                                value = bajarAmount,
                                onValueChange = { bajarAmount = it; bajarError = null },
                                label = { Text("Bajar Khoroch (৳)") },
                                placeholder = { Text("0") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("bajar_amount_input")
                            )

                            OutlinedTextField(
                                value = bajarQty,
                                onValueChange = { bajarQty = it },
                                label = { Text("Quantity / Details (Optional)") },
                                placeholder = { Text("e.g., 5 kg rice + 1.5 kg fish") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("bajar_qty_input")
                            )

                            DatePickerField(
                                epochDay = bajarEpochDay,
                                onDateSelected = { bajarEpochDay = it },
                                label = "Bajar Date"
                            )

                            BankSelectorStrip(
                                bankSummaries = bundle.bankSummaries,
                                selectedBankId = selectedBankId,
                                onSelectBank = { selectedBankId = it.id; bajarError = null },
                                onAddNewBank = { showAddBankDialog = true }
                            )

                            val parsedBajar = bajarAmount.toDoubleOrNull()?.takeIf { it.isFinite() }
                            if (selectedSummary != null && parsedBajar != null && parsedBajar > 0) {
                                Surface(
                                    color = BajarAmber.copy(alpha = 0.1f),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("${selectedSummary.bank.name} after bajar:", style = MaterialTheme.typography.bodySmall)
                                        Text(
                                            text = DateUtils.formatMoney(selectedSummary.currentBalance - parsedBajar),
                                            style = MaterialTheme.typography.titleSmall.copy(
                                                fontFamily = JetBrainsMono,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = BajarAmber
                                        )
                                    }
                                }
                            }

                            if (bajarError != null) {
                                Text(bajarError!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                            }

                            Button(
                                onClick = {
                                    val amt = bajarAmount.toDoubleOrNull()
                                    val bank = selectedSummary?.bank
                                    when {
                                        bajarTitle.trim().isEmpty() -> bajarError = "Enter what you bought in bajar."
                                        amt == null || !amt.isFinite() || amt <= 0.0 -> bajarError = "Enter a valid amount greater than 0."
                                        amt > 1_000_000_000.0 -> bajarError = "Amount cannot exceed 1,000,000,000."
                                        bank == null -> bajarError = "Please add and select a bank/wallet first."
                                        else -> onSaveBajar(bajarTitle.trim(), amt, bank, bajarQty, bajarEpochDay) {
                                            bajarTitle = ""
                                            bajarAmount = ""
                                            bajarQty = ""
                                        }
                                    }
                                },
                                enabled = !isBusy,
                                colors = ButtonDefaults.buttonColors(containerColor = BajarAmber),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("save_bajar_button")
                            ) {
                                Icon(Icons.Rounded.ShoppingBasket, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Save Bajar Khoroch")
                            }
                    }
                }
            }
        }
    }

    if (showAddBankDialog) {
        AddEditBankDialog(
            onDismiss = { showAddBankDialog = false },
            onSave = { name, type, openingBal, colorKey ->
                onAddBank(name, type, openingBal, colorKey)
                showAddBankDialog = false
            }
        )
    }
}

@Composable
fun MealStepperRow(
    label: String,
    count: Double,
    onChange: (Double) -> Unit,
    tagPrefix: String,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(label, style = MaterialTheme.typography.titleSmall)
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = { onChange((count - 0.5).coerceAtLeast(0.0)) },
                    modifier = Modifier.testTag("${tagPrefix}_minus")
                ) {
                    Icon(Icons.Rounded.Remove, contentDescription = "Decrease $label")
                }
                Text(
                    text = DateUtils.formatMealCount(count),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.Bold
                    ),
                    modifier = Modifier.padding(horizontal = 10.dp)
                )
                IconButton(
                    onClick = { onChange((count + 0.5).coerceAtMost(50.0)) },
                    modifier = Modifier.testTag("${tagPrefix}_plus")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Increase $label")
                }
            }
        }
    }
}

@Composable
private fun EntryTabBar(
    activeTabState: State<EntryTab>,
    onSelectTab: (EntryTab) -> Unit,
) {
    InstantSegmentedBar(
        options = EntryTab.entries,
        selected = activeTabState.value,
        labelProvider = { it.label },
        onSelect = onSelectTab,
        testTagProvider = { "entry_tab_${it.name.lowercase()}" }
    )
}
