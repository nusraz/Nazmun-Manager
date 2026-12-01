package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import com.example.ui.theme.adaptiveBadgeBg
import com.example.ui.theme.adaptiveBajarColor
import com.example.ui.theme.adaptiveExpenseColor
import com.example.ui.theme.adaptiveIncomeColor
import com.example.ui.theme.adaptiveMealColor
import com.example.util.AppStrings
import com.example.util.DateUtils
import com.example.util.LocalAppLanguage
import com.example.util.LocalIsDarkTheme
import com.example.util.rememberAppStrings
import com.example.viewmodel.LedgerDataBundle

import com.example.data.CategoryDefaults
import com.example.ui.components.AddCategoryDialog
import com.example.ui.components.AutoFitAmountText
import com.example.ui.components.CategorySelectorSection

enum class EntryTab(val label: String) {
    INCOME_EXPENSE("Income/Exp"),
    MEAL("Meal"),
    BAJAR("Bajar"),
    INTER_TRANSFER("Transfer")
}

private fun EntryTab.localizedLabel(strings: AppStrings): String = when (this) {
    EntryTab.INCOME_EXPENSE -> strings.tabIncomeExp
    EntryTab.MEAL -> strings.tabMeal
    EntryTab.BAJAR -> strings.tabBajar
    EntryTab.INTER_TRANSFER -> strings.tabTransfer
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EntryScreen(
    bundle: LedgerDataBundle,
    isBusy: Boolean,
    initialTab: EntryTab = EntryTab.INCOME_EXPENSE,
    entryTabNonce: Int = 0,
    customCategories: Set<String> = emptySet(),
    onAddCustomCategory: (String, (String) -> Unit) -> Unit = { _, _ -> },
    onAddBank: (String, BankAccountType, Double, String) -> Unit,
    onSaveTransaction: (TransactionType, Double, String, BankAccount?, String?, Long, () -> Unit) -> Unit,
    onSaveMeal: (Long, Double, Double, Double, String?, () -> Unit) -> Unit,
    onSaveBajar: (String, Double, BankAccount?, String?, Long, () -> Unit) -> Unit,
    onSaveTransfer: (BankAccount?, BankAccount?, Double, String?, Long, () -> Unit) -> Unit,
) {
    val strings = rememberAppStrings()
    val currentLanguage = LocalAppLanguage.current
    val isDark = LocalIsDarkTheme.current
    val currencySymbol = remember(currentLanguage) { DateUtils.currencySymbol }
    val incomeTint = adaptiveIncomeColor(isDark)
    val expenseTint = adaptiveExpenseColor(isDark)
    val bajarTint = adaptiveBajarColor(isDark)
    val mealTint = adaptiveMealColor(isDark)
    val mealBadgeBg = adaptiveBadgeBg(MealTealBg, mealTint, isDark)

    val activeTabState = remember { mutableStateOf(initialTab) }
    LaunchedEffect(initialTab, entryTabNonce) {
        activeTabState.value = initialTab
    }
    var showAddBankDialog by remember { mutableStateOf(false) }
    var showAddCategoryDialog by remember { mutableStateOf(false) }

    // Shared selected bank ID across Income/Expense & Bajar (tapping selected card deselects it)
    var hasUserTouchedBank by remember { mutableStateOf(false) }
    var selectedBankId by remember { mutableStateOf(bundle.banks.firstOrNull()?.id) }
    LaunchedEffect(bundle.banks) {
        val currentId = selectedBankId
        if (!hasUserTouchedBank && currentId == null) {
            selectedBankId = bundle.banks.firstOrNull()?.id
        } else if (currentId != null && bundle.banks.none { it.id == currentId }) {
            selectedBankId = if (hasUserTouchedBank) null else bundle.banks.firstOrNull()?.id
        }
    }
    val selectedSummary = bundle.bankSummaries.firstOrNull { it.bank.id == selectedBankId }

    // Income / Expense states
    var txType by remember { mutableStateOf(TransactionType.EXPENSE) }
    var txAmount by remember { mutableStateOf("") }
    var txCategory by remember(txType) {
        mutableStateOf(
            if (txType == TransactionType.INCOME) "Salary" else "Transport"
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

    // Inter Transfer states
    var transferFromBankId by remember { mutableStateOf(bundle.banks.firstOrNull()?.id) }
    var transferToBankId by remember { mutableStateOf(bundle.banks.getOrNull(1)?.id) }
    var transferAmount by remember { mutableStateOf("") }
    var transferNote by remember { mutableStateOf("") }
    var transferEpochDay by remember { mutableLongStateOf(DateUtils.todayEpochDay()) }
    var transferError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(bundle.banks) {
        if (transferFromBankId == null || bundle.banks.none { it.id == transferFromBankId }) {
            transferFromBankId = bundle.banks.firstOrNull()?.id
        }
        if (transferToBankId == null || bundle.banks.none { it.id == transferToBankId }) {
            transferToBankId = bundle.banks.firstOrNull { it.id != transferFromBankId }?.id
        }
    }

    val scrollState = rememberScrollState()
    val smoothScroll = rememberSmoothScrollConnection(scrollState)
    val silkyFling = rememberSilkyFlingBehavior(smoothScroll)

    Column(
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier
            .fillMaxSize()
            .nestedScroll(smoothScroll)
            .verticalScroll(scrollState, flingBehavior = silkyFling)
            .padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 36.dp)
    ) {
        Column {
            Text(strings.newEntry, style = MaterialTheme.typography.headlineMedium)
            Text(
                text = strings.newEntrySubtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        EntryTabBar(
            activeTabState = activeTabState,
            strings = strings,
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
                                labelProvider = { if (it == TransactionType.INCOME) strings.incomePlus else strings.expensesMinus },
                                onSelect = { type ->
                                    txType = type
                                    txCategory = if (type == TransactionType.INCOME) "Salary" else "Transport"
                                },
                                testTagProvider = { "tx_type_${it.name.lowercase()}" }
                            )

                            OutlinedTextField(
                                value = txAmount,
                                onValueChange = { txAmount = it; txError = null },
                                label = { Text("${strings.amountLabel} ($currencySymbol)") },
                                placeholder = { Text("0") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("tx_amount_input")
                            )

                            OutlinedTextField(
                                value = txNote,
                                onValueChange = { txNote = it },
                                label = { Text(strings.noteOptional) },
                                placeholder = { Text(strings.notePlaceholder) },
                                maxLines = 2,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("tx_note_input")
                            )

                            DatePickerField(
                                epochDay = txEpochDay,
                                onDateSelected = { txEpochDay = it },
                                label = strings.entryDate
                            )

                            BankSelectorStrip(
                                bankSummaries = bundle.bankSummaries,
                                selectedBankId = selectedBankId,
                                onSelectBank = { bank ->
                                    hasUserTouchedBank = true
                                    selectedBankId = if (selectedBankId == bank.id) null else bank.id
                                    txError = null
                                },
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
                                            color = if (txType == TransactionType.INCOME) incomeTint else expenseTint
                                        )
                                    }
                                }
                            }

                            val availableCategories = remember(customCategories, bundle.transactions) {
                                val used = bundle.transactions
                                    .flatMap { it.category.split(",") }
                                    .map { it.trim() }
                                    .filter { it.isNotEmpty() }
                                (CategoryDefaults.DEFAULT_CATEGORIES + customCategories + used).distinct()
                            }

                            CategorySelectorSection(
                                availableCategories = availableCategories,
                                selectedCategory = txCategory,
                                onSelectCategory = { cat ->
                                    txCategory = cat
                                    txError = null
                                },
                                onAddNewCategory = { showAddCategoryDialog = true }
                            )

                            if (showAddCategoryDialog) {
                                AddCategoryDialog(
                                    onDismiss = { showAddCategoryDialog = false },
                                    onConfirm = { name ->
                                        onAddCustomCategory(name) { added ->
                                            txCategory = added
                                            showAddCategoryDialog = false
                                        }
                                    }
                                )
                            }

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
                                        txCategory.trim().isEmpty() -> txError = "Please select a category."
                                        else -> onSaveTransaction(
                                            txType,
                                            amt,
                                            txCategory.trim().take(50),
                                            bank,
                                            txNote,
                                            txEpochDay
                                        ) {
                                            txAmount = ""
                                            txNote = ""
                                            txCategory = if (txType == TransactionType.INCOME) "Salary" else "Transport"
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
                                Text(if (txType == TransactionType.INCOME) strings.saveIncome else strings.saveExpense)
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
                                label = strings.mealDate
                            )

                            Surface(
                                color = mealBadgeBg,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(16.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Rounded.Restaurant, contentDescription = null, tint = mealTint)
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(strings.totalMealsForDay, style = MaterialTheme.typography.titleSmall, color = mealTint)
                                    }
                                    Text(
                                        text = DateUtils.formatMealCount(breakfast + lunch + dinner),
                                        style = MaterialTheme.typography.headlineMedium.copy(
                                            fontFamily = JetBrainsMono,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = mealTint
                                    )
                                }
                            }

                            MealStepperRow(
                                label = strings.breakfastLabel,
                                count = breakfast,
                                onChange = { breakfast = it; mealError = null },
                                tagPrefix = "breakfast"
                            )
                            MealStepperRow(
                                label = strings.lunchLabel,
                                count = lunch,
                                onChange = { lunch = it; mealError = null },
                                tagPrefix = "lunch"
                            )
                            MealStepperRow(
                                label = strings.dinnerLabel,
                                count = dinner,
                                onChange = { dinner = it; mealError = null },
                                tagPrefix = "dinner"
                            )

                            OutlinedTextField(
                                value = mealNote,
                                onValueChange = { mealNote = it },
                                label = { Text(strings.noteOptional) },
                                placeholder = { Text(strings.notePlaceholder) },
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
                                Text(strings.saveMealHishab)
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
                                label = { Text(strings.bajarItems) },
                                placeholder = { Text("e.g., Chal, Dal, Rui Fish, Vegetables") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("bajar_title_input")
                            )

                            OutlinedTextField(
                                value = bajarAmount,
                                onValueChange = { bajarAmount = it; bajarError = null },
                                label = { Text("${strings.bajarExpensesLabel} ($currencySymbol)") },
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
                                label = { Text(strings.qtyDetailsOptional) },
                                placeholder = { Text("e.g., 5 kg rice + 1.5 kg fish") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("bajar_qty_input")
                            )

                            DatePickerField(
                                epochDay = bajarEpochDay,
                                onDateSelected = { bajarEpochDay = it },
                                label = strings.bajarDate
                            )

                            BankSelectorStrip(
                                bankSummaries = bundle.bankSummaries,
                                selectedBankId = selectedBankId,
                                onSelectBank = { bank ->
                                    hasUserTouchedBank = true
                                    selectedBankId = if (selectedBankId == bank.id) null else bank.id
                                    bajarError = null
                                },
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
                                            color = bajarTint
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
                                Text(strings.saveBajarExpenses)
                            }
                    }
                }
            }
            EntryTab.INTER_TRANSFER -> {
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
                        Text(strings.interBankTransferTitle, style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = strings.interTransferDesc,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        if (bundle.banks.size < 2) {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Add at least 2 bank/wallet accounts to transfer between them.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier
                                            .weight(1f)
                                            .padding(end = 8.dp)
                                    )
                                    androidx.compose.material3.TextButton(
                                        onClick = { showAddBankDialog = true },
                                        modifier = Modifier.testTag("transfer_add_bank_prompt_button")
                                    ) {
                                        Text("Add Account")
                                    }
                                }
                            }
                        }

                        Text(strings.fromAccountSource, style = MaterialTheme.typography.labelMedium)
                        BankSelectorStrip(
                            bankSummaries = bundle.bankSummaries,
                            selectedBankId = transferFromBankId,
                            onSelectBank = { bank ->
                                transferFromBankId = if (transferFromBankId == bank.id) null else bank.id
                                transferError = null
                            },
                            onAddNewBank = { showAddBankDialog = true }
                        )

                        Text(strings.toAccountDest, style = MaterialTheme.typography.labelMedium)
                        BankSelectorStrip(
                            bankSummaries = bundle.bankSummaries,
                            selectedBankId = transferToBankId,
                            onSelectBank = { bank ->
                                transferToBankId = if (transferToBankId == bank.id) null else bank.id
                                transferError = null
                            },
                            onAddNewBank = { showAddBankDialog = true }
                        )

                        if (transferFromBankId != null && transferFromBankId == transferToBankId) {
                            Text(
                                text = "Source and destination accounts must be different.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }

                        OutlinedTextField(
                            value = transferAmount,
                            onValueChange = { transferAmount = it; transferError = null },
                            label = { Text("${strings.transferAmountLabel} ($currencySymbol)") },
                            placeholder = { Text("0") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("transfer_amount_input")
                        )

                        OutlinedTextField(
                            value = transferNote,
                            onValueChange = { transferNote = it },
                            label = { Text(strings.noteOptional) },
                            placeholder = { Text(strings.notePlaceholder) },
                            maxLines = 2,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("transfer_note_input")
                        )

                        DatePickerField(
                            epochDay = transferEpochDay,
                            onDateSelected = { transferEpochDay = it },
                            label = strings.transferDate
                        )

                        val fromSummary = bundle.bankSummaries.firstOrNull { it.bank.id == transferFromBankId }
                        val toSummary = bundle.bankSummaries.firstOrNull { it.bank.id == transferToBankId }
                        val parsedTransferAmt = transferAmount.toDoubleOrNull()?.takeIf { it.isFinite() && it > 0.0 }
                        if (fromSummary != null && toSummary != null && fromSummary.bank.id != toSummary.bank.id && parsedTransferAmt != null) {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("${fromSummary.bank.name} after transfer:", style = MaterialTheme.typography.bodySmall)
                                        Text(
                                            text = DateUtils.formatMoney(fromSummary.currentBalance - parsedTransferAmt),
                                            style = MaterialTheme.typography.titleSmall.copy(
                                                fontFamily = JetBrainsMono,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = ExpenseCoral
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("${toSummary.bank.name} after transfer:", style = MaterialTheme.typography.bodySmall)
                                        Text(
                                            text = DateUtils.formatMoney(toSummary.currentBalance + parsedTransferAmt),
                                            style = MaterialTheme.typography.titleSmall.copy(
                                                fontFamily = JetBrainsMono,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = IncomeGreen
                                        )
                                    }
                                }
                            }
                        }

                        if (transferError != null) {
                            Text(transferError!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                        }

                        Button(
                            onClick = {
                                val amt = transferAmount.toDoubleOrNull()
                                val fromBank = bundle.bankSummaries.firstOrNull { it.bank.id == transferFromBankId }?.bank
                                val toBank = bundle.bankSummaries.firstOrNull { it.bank.id == transferToBankId }?.bank
                                when {
                                    fromBank == null -> transferError = "Please select a source account."
                                    toBank == null -> transferError = "Please select a destination account."
                                    fromBank.id == toBank.id -> transferError = "Source and destination accounts must be different."
                                    amt == null || !amt.isFinite() || amt <= 0.0 -> transferError = "Enter a valid amount greater than 0."
                                    amt > 1_000_000_000.0 -> transferError = "Amount cannot exceed 1,000,000,000."
                                    else -> onSaveTransfer(
                                        fromBank,
                                        toBank,
                                        amt,
                                        transferNote,
                                        transferEpochDay
                                    ) {
                                        transferAmount = ""
                                        transferNote = ""
                                    }
                                }
                            },
                            enabled = !isBusy,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("save_transfer_button")
                        ) {
                            Icon(Icons.Rounded.SwapHoriz, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(strings.executeInterTransfer)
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
    val isDark = LocalIsDarkTheme.current
    val mealTint = adaptiveMealColor(isDark)
    val mealBadgeBg = adaptiveBadgeBg(MealTealBg, mealTint, isDark)
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp)
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = { onChange((count - 0.5).coerceAtLeast(0.0)) },
                    modifier = Modifier.testTag("${tagPrefix}_minus")
                ) {
                    Surface(
                        color = mealBadgeBg,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, mealTint.copy(alpha = 0.25f)),
                        modifier = Modifier.size(34.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Remove,
                                contentDescription = "Decrease $label",
                                tint = mealTint,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
                AutoFitAmountText(
                    text = DateUtils.formatMealCount(count),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.Bold
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    minFontSize = 11.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .widthIn(min = 38.dp, max = 56.dp)
                        .padding(horizontal = 4.dp)
                )
                IconButton(
                    onClick = { onChange((count + 0.5).coerceAtMost(50.0)) },
                    modifier = Modifier.testTag("${tagPrefix}_plus")
                ) {
                    Surface(
                        color = MealTeal,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.size(34.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "Increase $label",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EntryTabBar(
    activeTabState: State<EntryTab>,
    strings: AppStrings,
    onSelectTab: (EntryTab) -> Unit,
) {
    InstantSegmentedBar(
        options = EntryTab.entries,
        selected = activeTabState.value,
        labelProvider = { it.localizedLabel(strings) },
        onSelect = onSelectTab,
        testTagProvider = { "entry_tab_${it.name.lowercase()}" }
    )
}
