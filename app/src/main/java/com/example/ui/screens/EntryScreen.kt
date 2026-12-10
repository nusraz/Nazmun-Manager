package com.example.ui.screens

import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.ShoppingBasket
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.CategoryDefaults
import com.example.model.BajarLog
import com.example.model.BankAccount
import com.example.model.BankAccountType
import com.example.model.BankSummary
import com.example.model.FinanceTransaction
import com.example.model.MealLog
import com.example.model.TransactionType
import com.example.model.TransferLog
import com.example.ui.components.AddCategoryDialog
import com.example.ui.components.AddEditBankDialog
import com.example.ui.components.AutoFitAmountText
import com.example.ui.components.BankSelectorStrip
import com.example.ui.components.CategorySelectorSection
import com.example.ui.components.DatePickerField
import com.example.ui.components.FastCardMetrics
import com.example.ui.components.FastText
import com.example.ui.components.InstantActionButton
import com.example.ui.components.InstantPressIndication
import com.example.ui.components.InstantSegmentedBar
import com.example.ui.components.fastBgRect
import com.example.ui.components.fastCardSurface
import com.example.ui.components.fastRoundedBg
import com.example.ui.components.fastRoundedCard
import com.example.ui.components.joinCategorySelection
import com.example.ui.components.rememberFastCardMetrics
import com.example.ui.components.rememberSilkyFlingBehavior
import com.example.ui.components.rememberSmoothScrollConnection
import com.example.ui.components.toggleCategorySelection
import com.example.ui.theme.BajarAmber
import com.example.ui.theme.BajarAmberBg
import com.example.ui.theme.ExpenseCoral
import com.example.ui.theme.ExpenseCoralBg
import com.example.ui.theme.IncomeGreen
import com.example.ui.theme.IncomeGreenBg
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.MealTeal
import com.example.ui.theme.MealTealBg
import com.example.ui.theme.MonoTitleSmallBold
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
import kotlin.math.roundToInt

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

internal fun stepMealHalf(current: Double, deltaHalfSteps: Int): Double {
    val currentSteps = (current * 2.0).roundToInt()
    val nextSteps = (currentSteps + deltaHalfSteps).coerceIn(0, 100)
    return nextSteps / 2.0
}

private fun parseAmountInput(raw: String): Double? {
    val cleaned = buildString(raw.length) {
        for (ch in raw.trim()) {
            when {
                ch == ',' || ch == ' ' -> Unit
                ch > '\u007f' && Character.isDigit(ch) -> {
                    val dv = Character.getNumericValue(ch)
                    if (dv in 0..9) append(('0'.code + dv).toChar()) else append(ch)
                }
                else -> append(ch)
            }
        }
    }
    return cleaned.toDoubleOrNull()?.takeIf { it.isFinite() }
}

private fun collectUsedCategoriesSinglePass(
    customCategories: Set<String>,
    transactions: List<FinanceTransaction>,
): List<String> {
    val seenLower = HashSet<String>(CategoryDefaults.DEFAULT_CATEGORIES.size + customCategories.size + 16)
    val result = ArrayList<String>(CategoryDefaults.DEFAULT_CATEGORIES.size + customCategories.size + 16)
    fun addUnique(raw: String) {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return
        if (seenLower.add(trimmed.lowercase())) {
            result.add(trimmed)
        }
    }
    for (c in CategoryDefaults.DEFAULT_CATEGORIES) addUnique(c)
    for (c in customCategories) addUnique(c)
    for (tx in transactions) {
        val cat = tx.category
        val len = cat.length
        var start = 0
        while (start <= len) {
            val comma = cat.indexOf(',', start)
            val end = if (comma < 0) len else comma
            if (end > start) {
                addUnique(cat.substring(start, end))
            }
            if (comma < 0) break
            start = comma + 1
        }
    }
    return result
}

@Stable
private class IncomeExpenseFormState {
    var txType by mutableStateOf(TransactionType.EXPENSE)
    var txAmount by mutableStateOf("")
    var txSelectedCategories by mutableStateOf(listOf("Transport"))
    var txNote by mutableStateOf("")
    var txEpochDay by mutableLongStateOf(DateUtils.todayEpochDay())
    var txError by mutableStateOf<String?>(null)
}

@Stable
private class MealFormState {
    var mealEpochDay by mutableLongStateOf(DateUtils.todayEpochDay())
    var breakfast by mutableDoubleStateOf(1.0)
    var lunch by mutableDoubleStateOf(1.0)
    var dinner by mutableDoubleStateOf(1.0)
    var mealNote by mutableStateOf("")
    var mealError by mutableStateOf<String?>(null)
}

@Stable
private class BajarFormState {
    var bajarTitle by mutableStateOf("")
    var bajarAmount by mutableStateOf("")
    var bajarQty by mutableStateOf("")
    var bajarEpochDay by mutableLongStateOf(DateUtils.todayEpochDay())
    var bajarError by mutableStateOf<String?>(null)
}

@Stable
private class TransferFormState(
    initialFromBankId: String?,
    initialToBankId: String?,
) {
    var fromBankId by mutableStateOf(initialFromBankId)
    var toBankId by mutableStateOf(initialToBankId)
    var transferAmount by mutableStateOf("")
    var transferNote by mutableStateOf("")
    var transferEpochDay by mutableLongStateOf(DateUtils.todayEpochDay())
    var transferError by mutableStateOf<String?>(null)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EntryScreen(
    bundle: LedgerDataBundle,
    isBusy: Boolean,
    isRefreshing: Boolean = false,
    onRefresh: () -> Unit = {},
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

    val activeTabState = remember { mutableStateOf(initialTab) }
    LaunchedEffect(initialTab, entryTabNonce) {
        activeTabState.value = initialTab
    }
    var showAddBankDialog by remember { mutableStateOf(false) }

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
    val selectedSummary = remember(bundle.bankSummaries, selectedBankId) {
        bundle.bankSummaries.firstOrNull { it.bank.id == selectedBankId }
    }

    val incomeExpenseForm = remember { IncomeExpenseFormState() }
    val mealForm = remember { MealFormState() }
    val bajarForm = remember { BajarFormState() }
    val transferForm = remember {
        TransferFormState(
            initialFromBankId = bundle.banks.firstOrNull()?.id,
            initialToBankId = bundle.banks.getOrNull(1)?.id
        )
    }

    LaunchedEffect(bundle.banks) {
        if (transferForm.fromBankId == null || bundle.banks.none { it.id == transferForm.fromBankId }) {
            transferForm.fromBankId = bundle.banks.firstOrNull()?.id
        }
        if (transferForm.toBankId == null || bundle.banks.none { it.id == transferForm.toBankId }) {
            transferForm.toBankId = bundle.banks.firstOrNull { it.id != transferForm.fromBankId }?.id
        }
    }

    val availableCategories = remember(customCategories, bundle.transactions) {
        collectUsedCategoriesSinglePass(customCategories, bundle.transactions)
    }
    val recentTransactions = remember(bundle.transactions) { bundle.transactions.take(4) }
    val recentMeals = remember(bundle.meals) { bundle.meals.take(4) }
    val recentBajar = remember(bundle.bajar) { bundle.bajar.take(4) }
    val recentTransfers = remember(bundle.transfers) { bundle.transfers.take(4) }

    val listState = rememberLazyListState()
    val smoothScroll = rememberSmoothScrollConnection(listState)
    val silkyFling = rememberSilkyFlingBehavior(smoothScroll)
    val cardMetrics = rememberFastCardMetrics()
    val surfaceColor = MaterialTheme.colorScheme.surface
    val borderColor = MaterialTheme.colorScheme.outlineVariant
    val onSurfaceColor = MaterialTheme.colorScheme.onSurface
    val mutedColor = MaterialTheme.colorScheme.onSurfaceVariant

    val incomeTint = adaptiveIncomeColor(isDark)
    val expenseTint = adaptiveExpenseColor(isDark)
    val incomeBg = adaptiveBadgeBg(IncomeGreenBg, incomeTint, isDark)
    val expenseBg = adaptiveBadgeBg(ExpenseCoralBg, expenseTint, isDark)
    val mealTint = adaptiveMealColor(isDark)
    val mealBg = adaptiveBadgeBg(MealTealBg, mealTint, isDark)
    val bajarTint = adaptiveBajarColor(isDark)
    val bajarBg = adaptiveBadgeBg(BajarAmberBg, bajarTint, isDark)
    val primaryColor = MaterialTheme.colorScheme.primary
    val primaryBg = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)

    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        modifier = Modifier.fillMaxSize()
    ) {
        LazyColumn(
            state = listState,
            flingBehavior = silkyFling,
            contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxSize()
                .nestedScroll(smoothScroll)
        ) {
            item(key = "entry_header", contentType = "header") {
                EntryScreenHeader(
                    strings = strings,
                    bankCount = bundle.banks.size,
                    totalBalanceAllBanks = bundle.totalBalanceAllBanks
                )
            }

            item(key = "entry_tab_bar", contentType = "tab_bar") {
                EntryTabBar(
                    activeTabState = activeTabState,
                    strings = strings,
                    onSelectTab = { activeTabState.value = it }
                )
            }

            when (activeTabState.value) {
                EntryTab.INCOME_EXPENSE -> {
                    item(key = "tx_form_card", contentType = "tx_form") {
                        IncomeExpenseFormCard(
                            form = incomeExpenseForm,
                            bankSummaries = bundle.bankSummaries,
                            selectedBankId = selectedBankId,
                            selectedSummary = selectedSummary,
                            availableCategories = availableCategories,
                            currencySymbol = currencySymbol,
                            isBusy = isBusy,
                            incomeTint = incomeTint,
                            expenseTint = expenseTint,
                            strings = strings,
                            onSelectBank = { bank ->
                                hasUserTouchedBank = true
                                selectedBankId = if (selectedBankId == bank.id) null else bank.id
                                incomeExpenseForm.txError = null
                            },
                            onAddNewBank = { showAddBankDialog = true },
                            onAddCustomCategory = onAddCustomCategory,
                            onSaveTransaction = onSaveTransaction
                        )
                    }

                    item(key = "tx_recent_title", contentType = "section_title") {
                        RecentEntriesTitle(
                            title = "${strings.tabIncomeExp} • ${strings.recentEntriesTitle}",
                            testTag = "recent_entries_income_exp"
                        )
                    }

                    if (recentTransactions.isEmpty()) {
                        item(key = "tx_recent_empty", contentType = "recent_empty") {
                            RecentEmptyBanner(
                                message = strings.recentIncomeExpEmpty,
                                surfaceColor = surfaceColor,
                                borderColor = borderColor,
                                mutedColor = mutedColor,
                                metrics = cardMetrics
                            )
                        }
                    } else {
                        items(
                            items = recentTransactions,
                            key = { "tx_${it.id}" },
                            contentType = { "recent_row" }
                        ) { tx ->
                            val isInc = TransactionType.isIncomeRaw(tx.type)
                            val tint = if (isInc) incomeTint else expenseTint
                            val bg = if (isInc) incomeBg else expenseBg
                            val sub = buildString {
                                append(DateUtils.epochDayToDisplayDate(tx.dateEpochDay))
                                append(" • ")
                                append(tx.bankName)
                                tx.note?.trim()?.takeIf { it.isNotEmpty() }?.let {
                                    append(" • ")
                                    append(it)
                                }
                            }
                            val amt = DateUtils.formatMoney(tx.amount)
                            RecentEntryItemRow(
                                icon = if (isInc) Icons.Rounded.ArrowDownward else Icons.Rounded.ArrowUpward,
                                iconTint = tint,
                                badgeBg = bg,
                                title = tx.category,
                                subtitle = sub,
                                trailingText = if (isInc) "+$amt" else "-$amt",
                                trailingColor = tint,
                                surfaceColor = surfaceColor,
                                borderColor = borderColor,
                                onSurfaceColor = onSurfaceColor,
                                mutedColor = mutedColor,
                                metrics = cardMetrics
                            )
                        }
                    }
                }

                EntryTab.MEAL -> {
                    item(key = "meal_form_card", contentType = "meal_form") {
                        MealFormCard(
                            form = mealForm,
                            isBusy = isBusy,
                            mealTint = mealTint,
                            mealBadgeBg = mealBg,
                            strings = strings,
                            onSaveMeal = onSaveMeal
                        )
                    }

                    item(key = "meal_recent_title", contentType = "section_title") {
                        RecentEntriesTitle(
                            title = "${strings.tabMeal} • ${strings.recentEntriesTitle}",
                            testTag = "recent_entries_meal"
                        )
                    }

                    if (recentMeals.isEmpty()) {
                        item(key = "meal_recent_empty", contentType = "recent_empty") {
                            RecentEmptyBanner(
                                message = strings.recentMealEmpty,
                                surfaceColor = surfaceColor,
                                borderColor = borderColor,
                                mutedColor = mutedColor,
                                metrics = cardMetrics
                            )
                        }
                    } else {
                        items(
                            items = recentMeals,
                            key = { "meal_${it.id}" },
                            contentType = { "recent_row" }
                        ) { m ->
                            val bStr = DateUtils.formatMealCount(m.breakfastCount)
                            val lStr = DateUtils.formatMealCount(m.lunchCount)
                            val dStr = DateUtils.formatMealCount(m.dinnerCount)
                            val sub = buildString {
                                append("B: $bStr • L: $lStr • D: $dStr")
                                m.note?.trim()?.takeIf { it.isNotEmpty() }?.let {
                                    append(" • ")
                                    append(it)
                                }
                            }
                            RecentEntryItemRow(
                                icon = Icons.Rounded.Restaurant,
                                iconTint = mealTint,
                                badgeBg = mealBg,
                                title = DateUtils.epochDayToDisplayDate(m.dateEpochDay),
                                subtitle = sub,
                                trailingText = "${DateUtils.formatMealCount(m.totalMeals)} ${strings.mealsUnit}",
                                trailingColor = mealTint,
                                surfaceColor = surfaceColor,
                                borderColor = borderColor,
                                onSurfaceColor = onSurfaceColor,
                                mutedColor = mutedColor,
                                metrics = cardMetrics
                            )
                        }
                    }
                }

                EntryTab.BAJAR -> {
                    item(key = "bajar_form_card", contentType = "bajar_form") {
                        BajarFormCard(
                            form = bajarForm,
                            bankSummaries = bundle.bankSummaries,
                            selectedBankId = selectedBankId,
                            selectedSummary = selectedSummary,
                            currencySymbol = currencySymbol,
                            isBusy = isBusy,
                            bajarTint = bajarTint,
                            strings = strings,
                            onSelectBank = { bank ->
                                hasUserTouchedBank = true
                                selectedBankId = if (selectedBankId == bank.id) null else bank.id
                                bajarForm.bajarError = null
                            },
                            onAddNewBank = { showAddBankDialog = true },
                            onSaveBajar = onSaveBajar
                        )
                    }

                    item(key = "bajar_recent_title", contentType = "section_title") {
                        RecentEntriesTitle(
                            title = "${strings.tabBajar} • ${strings.recentEntriesTitle}",
                            testTag = "recent_entries_bajar"
                        )
                    }

                    if (recentBajar.isEmpty()) {
                        item(key = "bajar_recent_empty", contentType = "recent_empty") {
                            RecentEmptyBanner(
                                message = strings.recentBajarEmpty,
                                surfaceColor = surfaceColor,
                                borderColor = borderColor,
                                mutedColor = mutedColor,
                                metrics = cardMetrics
                            )
                        }
                    } else {
                        items(
                            items = recentBajar,
                            key = { "bajar_${it.id}" },
                            contentType = { "recent_row" }
                        ) { b ->
                            val sub = buildString {
                                append(DateUtils.epochDayToDisplayDate(b.dateEpochDay))
                                append(" • ")
                                append(b.bankName)
                                b.quantityNote?.trim()?.takeIf { it.isNotEmpty() }?.let {
                                    append(" • ")
                                    append(it)
                                }
                            }
                            RecentEntryItemRow(
                                icon = Icons.Rounded.ShoppingBasket,
                                iconTint = bajarTint,
                                badgeBg = bajarBg,
                                title = b.itemTitle,
                                subtitle = sub,
                                trailingText = "-${DateUtils.formatMoney(b.amount)}",
                                trailingColor = bajarTint,
                                surfaceColor = surfaceColor,
                                borderColor = borderColor,
                                onSurfaceColor = onSurfaceColor,
                                mutedColor = mutedColor,
                                metrics = cardMetrics
                            )
                        }
                    }
                }

                EntryTab.INTER_TRANSFER -> {
                    item(key = "transfer_form_card", contentType = "transfer_form") {
                        TransferFormCard(
                            form = transferForm,
                            bankSummaries = bundle.bankSummaries,
                            bankCount = bundle.banks.size,
                            currencySymbol = currencySymbol,
                            isBusy = isBusy,
                            strings = strings,
                            onAddNewBank = { showAddBankDialog = true },
                            onSaveTransfer = onSaveTransfer
                        )
                    }

                    item(key = "transfer_recent_title", contentType = "section_title") {
                        RecentEntriesTitle(
                            title = "${strings.tabTransfer} • ${strings.recentEntriesTitle}",
                            testTag = "recent_entries_transfer"
                        )
                    }

                    if (recentTransfers.isEmpty()) {
                        item(key = "transfer_recent_empty", contentType = "recent_empty") {
                            RecentEmptyBanner(
                                message = strings.recentTransferEmpty,
                                surfaceColor = surfaceColor,
                                borderColor = borderColor,
                                mutedColor = mutedColor,
                                metrics = cardMetrics
                            )
                        }
                    } else {
                        items(
                            items = recentTransfers,
                            key = { "tr_${it.id}" },
                            contentType = { "recent_row" }
                        ) { tr ->
                            val sub = buildString {
                                append(DateUtils.epochDayToDisplayDate(tr.dateEpochDay))
                                tr.note?.trim()?.takeIf { it.isNotEmpty() }?.let {
                                    append(" • ")
                                    append(it)
                                }
                            }
                            RecentEntryItemRow(
                                icon = Icons.Rounded.SwapHoriz,
                                iconTint = primaryColor,
                                badgeBg = primaryBg,
                                title = "${tr.fromBankName} ➔ ${tr.toBankName}",
                                subtitle = sub,
                                trailingText = DateUtils.formatMoney(tr.amount),
                                trailingColor = primaryColor,
                                surfaceColor = surfaceColor,
                                borderColor = borderColor,
                                onSurfaceColor = onSurfaceColor,
                                mutedColor = mutedColor,
                                metrics = cardMetrics
                            )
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
private fun EntryScreenHeader(
    strings: AppStrings,
    bankCount: Int,
    totalBalanceAllBanks: Double,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(strings.newEntry, style = MaterialTheme.typography.headlineMedium)
            Text(
                text = strings.newEntrySubtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (bankCount > 0) {
            Column(
                horizontalAlignment = Alignment.End,
                modifier = Modifier
                    .fastRoundedCard(
                        backgroundColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                        borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.28f),
                        cornerRadiusDp = 14.dp,
                        borderWidthDp = 1.dp,
                    )
                    .padding(horizontal = 12.dp, vertical = 7.dp)
                    .testTag("entry_live_total_balance_badge")
            ) {
                FastText(
                    text = "${strings.totalBalanceBanks} $bankCount",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                AutoFitAmountText(
                    text = DateUtils.formatMoney(totalBalanceAllBanks),
                    style = MonoTitleSmallBold,
                    color = MaterialTheme.colorScheme.primary,
                    minFontSize = 11.sp,
                    textAlign = TextAlign.End
                )
            }
        }
    }
}

@Composable
private fun IncomeExpenseFormCard(
    form: IncomeExpenseFormState,
    bankSummaries: List<BankSummary>,
    selectedBankId: String?,
    selectedSummary: BankSummary?,
    availableCategories: List<String>,
    currencySymbol: String,
    isBusy: Boolean,
    incomeTint: Color,
    expenseTint: Color,
    strings: AppStrings,
    onSelectBank: (BankAccount) -> Unit,
    onAddNewBank: () -> Unit,
    onAddCustomCategory: (String, (String) -> Unit) -> Unit,
    onSaveTransaction: (TransactionType, Double, String, BankAccount?, String?, Long, () -> Unit) -> Unit,
) {
    var showAddCategoryDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .fastRoundedCard(
                backgroundColor = MaterialTheme.colorScheme.surface,
                borderColor = MaterialTheme.colorScheme.outlineVariant,
                cornerRadiusDp = 22.dp,
                borderWidthDp = 1.dp,
            )
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        InstantSegmentedBar(
            options = TransactionType.entries,
            selected = form.txType,
            labelProvider = { if (it == TransactionType.INCOME) strings.incomePlus else strings.expensesMinus },
            onSelect = { type ->
                form.txType = type
                form.txSelectedCategories = listOf(
                    if (type == TransactionType.INCOME) "Salary" else "Transport"
                )
            },
            testTagProvider = { "tx_type_${it.name.lowercase()}" }
        )

        TxAmountAndNoteInputs(
            form = form,
            currencySymbol = currencySymbol,
            strings = strings
        )

        DatePickerField(
            epochDay = form.txEpochDay,
            onDateSelected = { form.txEpochDay = it },
            label = strings.entryDate
        )

        BankSelectorStrip(
            bankSummaries = bankSummaries,
            selectedBankId = selectedBankId,
            onSelectBank = onSelectBank,
            onAddNewBank = onAddNewBank
        )

        TxProjectedBalancePreview(
            form = form,
            selectedSummary = selectedSummary,
            incomeTint = incomeTint,
            expenseTint = expenseTint
        )

        CategorySelectorSection(
            availableCategories = availableCategories,
            selectedCategories = form.txSelectedCategories,
            onUpdateSelectedCategories = { cats ->
                form.txSelectedCategories = cats
                form.txError = null
            },
            onAddNewCategory = { showAddCategoryDialog = true }
        )

        if (showAddCategoryDialog) {
            AddCategoryDialog(
                onDismiss = { showAddCategoryDialog = false },
                onConfirm = { name ->
                    onAddCustomCategory(name) { added ->
                        val (next, ok) = toggleCategorySelection(form.txSelectedCategories, added)
                        form.txSelectedCategories = if (ok) next else listOf(added)
                        showAddCategoryDialog = false
                    }
                }
            )
        }

        if (form.txError != null) {
            Text(form.txError!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }

        InstantActionButton(
            onClick = {
                val amt = parseAmountInput(form.txAmount)
                val bank = selectedSummary?.bank
                val joinedCategory = joinCategorySelection(form.txSelectedCategories)
                when {
                    amt == null || !amt.isFinite() || amt <= 0.0 -> form.txError = "Enter a valid amount greater than 0."
                    amt > 1_000_000_000.0 -> form.txError = "Amount cannot exceed 1,000,000,000."
                    joinedCategory.isEmpty() -> form.txError = "Please select at least one category."
                    else -> onSaveTransaction(
                        form.txType,
                        amt,
                        joinedCategory,
                        bank,
                        form.txNote,
                        form.txEpochDay
                    ) {
                        form.txAmount = ""
                        form.txNote = ""
                        form.txSelectedCategories = listOf(
                            if (form.txType == TransactionType.INCOME) "Salary" else "Transport"
                        )
                    }
                }
            },
            enabled = !isBusy,
            containerColor = if (form.txType == TransactionType.INCOME) IncomeGreen else ExpenseCoral,
            contentColor = Color.White,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("save_tx_button")
        ) {
            Icon(Icons.Rounded.SwapHoriz, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text(if (form.txType == TransactionType.INCOME) strings.saveIncome else strings.saveExpense)
        }
    }
}

@Composable
private fun TxAmountAndNoteInputs(
    form: IncomeExpenseFormState,
    currencySymbol: String,
    strings: AppStrings,
) {
    OutlinedTextField(
        value = form.txAmount,
        onValueChange = { form.txAmount = it; form.txError = null },
        label = { Text("${strings.amountLabel} ($currencySymbol)") },
        placeholder = { Text("0") },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        singleLine = true,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("tx_amount_input")
    )

    OutlinedTextField(
        value = form.txNote,
        onValueChange = { form.txNote = it },
        label = { Text(strings.noteOptional) },
        placeholder = { Text(strings.notePlaceholder) },
        maxLines = 2,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("tx_note_input")
    )
}

@Composable
private fun TxProjectedBalancePreview(
    form: IncomeExpenseFormState,
    selectedSummary: BankSummary?,
    incomeTint: Color,
    expenseTint: Color,
) {
    val parsedAmt = parseAmountInput(form.txAmount)
    if (selectedSummary != null && parsedAmt != null && parsedAmt > 0) {
        val projected = if (form.txType == TransactionType.INCOME) {
            selectedSummary.currentBalance + parsedAmt
        } else {
            selectedSummary.currentBalance - parsedAmt
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .fastRoundedBg(
                    backgroundColor = if (form.txType == TransactionType.INCOME) {
                        IncomeGreen.copy(alpha = 0.1f)
                    } else {
                        ExpenseCoral.copy(alpha = 0.1f)
                    },
                    cornerRadiusDp = 12.dp,
                )
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            FastText(
                text = "${selectedSummary.bank.name} after entry:",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            FastText(
                text = DateUtils.formatMoney(projected),
                style = MaterialTheme.typography.titleSmall.copy(
                    fontFamily = JetBrainsMono,
                    fontWeight = FontWeight.Bold
                ),
                color = if (form.txType == TransactionType.INCOME) incomeTint else expenseTint
            )
        }
    }
}

@Composable
private fun MealFormCard(
    form: MealFormState,
    isBusy: Boolean,
    mealTint: Color,
    mealBadgeBg: Color,
    strings: AppStrings,
    onSaveMeal: (Long, Double, Double, Double, String?, () -> Unit) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .fastRoundedCard(
                backgroundColor = MaterialTheme.colorScheme.surface,
                borderColor = MaterialTheme.colorScheme.outlineVariant,
                cornerRadiusDp = 22.dp,
                borderWidthDp = 1.dp,
            )
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        DatePickerField(
            epochDay = form.mealEpochDay,
            onDateSelected = { form.mealEpochDay = it },
            label = strings.mealDate
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .fastRoundedBg(backgroundColor = mealBadgeBg, cornerRadiusDp = 16.dp)
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Restaurant, contentDescription = null, tint = mealTint)
                Spacer(modifier = Modifier.width(8.dp))
                FastText(strings.totalMealsForDay, MaterialTheme.typography.titleSmall, mealTint)
            }
            AutoFitAmountText(
                text = DateUtils.formatMealCount(form.breakfast + form.lunch + form.dinner),
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontFamily = JetBrainsMono,
                    fontWeight = FontWeight.Bold
                ),
                color = mealTint,
                textAlign = TextAlign.End
            )
        }

        MealStepperRow(
            label = strings.breakfastLabel,
            count = form.breakfast,
            onChange = { form.breakfast = it; form.mealError = null },
            tagPrefix = "breakfast"
        )
        MealStepperRow(
            label = strings.lunchLabel,
            count = form.lunch,
            onChange = { form.lunch = it; form.mealError = null },
            tagPrefix = "lunch"
        )
        MealStepperRow(
            label = strings.dinnerLabel,
            count = form.dinner,
            onChange = { form.dinner = it; form.mealError = null },
            tagPrefix = "dinner"
        )

        OutlinedTextField(
            value = form.mealNote,
            onValueChange = { form.mealNote = it },
            label = { Text(strings.noteOptional) },
            placeholder = { Text(strings.notePlaceholder) },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("meal_note_input")
        )

        if (form.mealError != null) {
            Text(form.mealError!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }

        InstantActionButton(
            onClick = {
                val total = form.breakfast + form.lunch + form.dinner
                if (total <= 0.0) {
                    form.mealError = "Total meal count must be greater than 0."
                } else {
                    onSaveMeal(form.mealEpochDay, form.breakfast, form.lunch, form.dinner, form.mealNote) {
                        form.mealNote = ""
                    }
                }
            },
            enabled = !isBusy,
            containerColor = MealTeal,
            contentColor = Color.White,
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

@Composable
private fun BajarFormCard(
    form: BajarFormState,
    bankSummaries: List<BankSummary>,
    selectedBankId: String?,
    selectedSummary: BankSummary?,
    currencySymbol: String,
    isBusy: Boolean,
    bajarTint: Color,
    strings: AppStrings,
    onSelectBank: (BankAccount) -> Unit,
    onAddNewBank: () -> Unit,
    onSaveBajar: (String, Double, BankAccount?, String?, Long, () -> Unit) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .fastRoundedCard(
                backgroundColor = MaterialTheme.colorScheme.surface,
                borderColor = MaterialTheme.colorScheme.outlineVariant,
                cornerRadiusDp = 22.dp,
                borderWidthDp = 1.dp,
            )
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        BajarTextInputs(
            form = form,
            currencySymbol = currencySymbol,
            strings = strings
        )

        DatePickerField(
            epochDay = form.bajarEpochDay,
            onDateSelected = { form.bajarEpochDay = it },
            label = strings.bajarDate
        )

        BankSelectorStrip(
            bankSummaries = bankSummaries,
            selectedBankId = selectedBankId,
            onSelectBank = onSelectBank,
            onAddNewBank = onAddNewBank
        )

        BajarProjectedBalancePreview(
            form = form,
            selectedSummary = selectedSummary,
            bajarTint = bajarTint
        )

        if (form.bajarError != null) {
            Text(form.bajarError!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }

        InstantActionButton(
            onClick = {
                val amt = parseAmountInput(form.bajarAmount)
                val bank = selectedSummary?.bank
                when {
                    form.bajarTitle.trim().isEmpty() -> form.bajarError = "Enter what you bought in bajar."
                    amt == null || !amt.isFinite() || amt <= 0.0 -> form.bajarError = "Enter a valid amount greater than 0."
                    amt > 1_000_000_000.0 -> form.bajarError = "Amount cannot exceed 1,000,000,000."
                    else -> onSaveBajar(form.bajarTitle.trim(), amt, bank, form.bajarQty, form.bajarEpochDay) {
                        form.bajarTitle = ""
                        form.bajarAmount = ""
                        form.bajarQty = ""
                    }
                }
            },
            enabled = !isBusy,
            containerColor = BajarAmber,
            contentColor = Color.White,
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

@Composable
private fun BajarTextInputs(
    form: BajarFormState,
    currencySymbol: String,
    strings: AppStrings,
) {
    OutlinedTextField(
        value = form.bajarTitle,
        onValueChange = { form.bajarTitle = it; form.bajarError = null },
        label = { Text(strings.bajarItems) },
        placeholder = { Text("e.g., Chal, Dal, Rui Fish, Vegetables") },
        singleLine = true,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("bajar_title_input")
    )

    OutlinedTextField(
        value = form.bajarAmount,
        onValueChange = { form.bajarAmount = it; form.bajarError = null },
        label = { Text("${strings.bajarExpensesLabel} ($currencySymbol)") },
        placeholder = { Text("0") },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        singleLine = true,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("bajar_amount_input")
    )

    OutlinedTextField(
        value = form.bajarQty,
        onValueChange = { form.bajarQty = it },
        label = { Text(strings.qtyDetailsOptional) },
        placeholder = { Text("e.g., 5 kg rice + 1.5 kg fish") },
        singleLine = true,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("bajar_qty_input")
    )
}

@Composable
private fun BajarProjectedBalancePreview(
    form: BajarFormState,
    selectedSummary: BankSummary?,
    bajarTint: Color,
) {
    val parsedBajar = parseAmountInput(form.bajarAmount)
    if (selectedSummary != null && parsedBajar != null && parsedBajar > 0) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .fastRoundedBg(
                    backgroundColor = BajarAmber.copy(alpha = 0.1f),
                    cornerRadiusDp = 12.dp,
                )
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            FastText(
                text = "${selectedSummary.bank.name} after bajar:",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            FastText(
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

@Composable
private fun TransferFormCard(
    form: TransferFormState,
    bankSummaries: List<BankSummary>,
    bankCount: Int,
    currencySymbol: String,
    isBusy: Boolean,
    strings: AppStrings,
    onAddNewBank: () -> Unit,
    onSaveTransfer: (BankAccount?, BankAccount?, Double, String?, Long, () -> Unit) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .fastRoundedCard(
                backgroundColor = MaterialTheme.colorScheme.surface,
                borderColor = MaterialTheme.colorScheme.outlineVariant,
                cornerRadiusDp = 22.dp,
                borderWidthDp = 1.dp,
            )
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(strings.interBankTransferTitle, style = MaterialTheme.typography.titleMedium)
        Text(
            text = strings.interTransferDesc,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        if (bankCount < 2) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .fastRoundedBg(
                        backgroundColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        cornerRadiusDp = 12.dp,
                    )
                    .padding(horizontal = 12.dp, vertical = 10.dp),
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
                TextButton(
                    onClick = onAddNewBank,
                    modifier = Modifier.testTag("transfer_add_bank_prompt_button")
                ) {
                    Text("Add Account")
                }
            }
        }

        Text(strings.fromAccountSource, style = MaterialTheme.typography.labelMedium)
        BankSelectorStrip(
            bankSummaries = bankSummaries,
            selectedBankId = form.fromBankId,
            onSelectBank = { bank ->
                form.fromBankId = if (form.fromBankId == bank.id) null else bank.id
                form.transferError = null
            },
            onAddNewBank = onAddNewBank
        )

        Text(strings.toAccountDest, style = MaterialTheme.typography.labelMedium)
        BankSelectorStrip(
            bankSummaries = bankSummaries,
            selectedBankId = form.toBankId,
            onSelectBank = { bank ->
                form.toBankId = if (form.toBankId == bank.id) null else bank.id
                form.transferError = null
            },
            onAddNewBank = onAddNewBank
        )

        if (form.fromBankId != null && form.fromBankId == form.toBankId) {
            Text(
                text = "Source and destination accounts must be different.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
        }

        TransferTextInputs(
            form = form,
            currencySymbol = currencySymbol,
            strings = strings
        )

        DatePickerField(
            epochDay = form.transferEpochDay,
            onDateSelected = { form.transferEpochDay = it },
            label = strings.transferDate
        )

        val fromSummary = remember(bankSummaries, form.fromBankId) {
            bankSummaries.firstOrNull { it.bank.id == form.fromBankId }
        }
        val toSummary = remember(bankSummaries, form.toBankId) {
            bankSummaries.firstOrNull { it.bank.id == form.toBankId }
        }
        TransferProjectedBalancePreview(
            form = form,
            fromSummary = fromSummary,
            toSummary = toSummary
        )

        if (form.transferError != null) {
            Text(form.transferError!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }

        InstantActionButton(
            onClick = {
                val amt = parseAmountInput(form.transferAmount)
                val fromBank = fromSummary?.bank
                val toBank = toSummary?.bank
                when {
                    fromBank == null -> form.transferError = "Please select a source account."
                    toBank == null -> form.transferError = "Please select a destination account."
                    fromBank.id == toBank.id -> form.transferError = "Source and destination accounts must be different."
                    amt == null || !amt.isFinite() || amt <= 0.0 -> form.transferError = "Enter a valid amount greater than 0."
                    amt > 1_000_000_000.0 -> form.transferError = "Amount cannot exceed 1,000,000,000."
                    else -> onSaveTransfer(
                        fromBank,
                        toBank,
                        amt,
                        form.transferNote,
                        form.transferEpochDay
                    ) {
                        form.transferAmount = ""
                        form.transferNote = ""
                    }
                }
            },
            enabled = !isBusy,
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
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

@Composable
private fun TransferTextInputs(
    form: TransferFormState,
    currencySymbol: String,
    strings: AppStrings,
) {
    OutlinedTextField(
        value = form.transferAmount,
        onValueChange = { form.transferAmount = it; form.transferError = null },
        label = { Text("${strings.transferAmountLabel} ($currencySymbol)") },
        placeholder = { Text("0") },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        singleLine = true,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("transfer_amount_input")
    )

    OutlinedTextField(
        value = form.transferNote,
        onValueChange = { form.transferNote = it },
        label = { Text(strings.noteOptional) },
        placeholder = { Text(strings.notePlaceholder) },
        maxLines = 2,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("transfer_note_input")
    )
}

@Composable
private fun TransferProjectedBalancePreview(
    form: TransferFormState,
    fromSummary: BankSummary?,
    toSummary: BankSummary?,
) {
    val parsedTransferAmt = parseAmountInput(form.transferAmount)?.takeIf { it > 0.0 }
    if (fromSummary != null && toSummary != null && fromSummary.bank.id != toSummary.bank.id && parsedTransferAmt != null) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fastRoundedBg(
                    backgroundColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    cornerRadiusDp = 12.dp,
                )
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                FastText(
                    text = "${fromSummary.bank.name} after transfer:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                FastText(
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
                FastText(
                    text = "${toSummary.bank.name} after transfer:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                FastText(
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

@Composable
private fun RecentEntriesTitle(
    title: String,
    testTag: String,
) {
    FastText(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp)
            .testTag(testTag)
    )
}

@Composable
private fun RecentEmptyBanner(
    message: String,
    surfaceColor: Color,
    borderColor: Color,
    mutedColor: Color,
    metrics: FastCardMetrics,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .fastCardSurface(
                backgroundColor = surfaceColor,
                borderColor = borderColor,
                cornerRadius = metrics.corner16,
                stroke = metrics.stroke1,
            )
            .padding(14.dp)
    ) {
        FastText(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = mutedColor
        )
    }
}

@Composable
private fun RecentEntryItemRow(
    icon: ImageVector,
    iconTint: Color,
    badgeBg: Color,
    title: String,
    subtitle: String,
    trailingText: String,
    trailingColor: Color,
    surfaceColor: Color,
    borderColor: Color,
    onSurfaceColor: Color,
    mutedColor: Color,
    metrics: FastCardMetrics,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .fastCardSurface(
                backgroundColor = surfaceColor,
                borderColor = borderColor,
                cornerRadius = metrics.corner16,
                stroke = metrics.stroke1,
            )
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(40.dp)
                .fastBgRect(badgeBg, metrics.corner12)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            FastText(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = onSurfaceColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            FastText(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = mutedColor,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        AutoFitAmountText(
            text = trailingText,
            style = MonoTitleSmallBold,
            color = trailingColor,
            minFontSize = 10.sp,
            textAlign = TextAlign.End,
            modifier = Modifier.widthIn(max = 118.dp)
        )
    }
}

private val StepperButtonShape = RoundedCornerShape(10.dp)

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
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .fastRoundedCard(
                backgroundColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                borderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                cornerRadiusDp = 14.dp,
                borderWidthDp = 1.dp,
            )
            .padding(horizontal = 14.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        FastText(
            text = label,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier
                .weight(1f)
                .padding(end = 8.dp)
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(StepperButtonShape)
                    .clickable(
                        interactionSource = null,
                        indication = InstantPressIndication,
                        role = Role.Button,
                        onClick = { onChange(stepMealHalf(count, -1)) }
                    )
                    .testTag("${tagPrefix}_minus")
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(34.dp)
                        .fastRoundedCard(
                            backgroundColor = mealBadgeBg,
                            borderColor = mealTint.copy(alpha = 0.25f),
                            cornerRadiusDp = 10.dp,
                            borderWidthDp = 1.dp,
                        )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Remove,
                        contentDescription = "Decrease $label",
                        tint = mealTint,
                        modifier = Modifier.size(18.dp)
                    )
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
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(StepperButtonShape)
                    .clickable(
                        interactionSource = null,
                        indication = InstantPressIndication,
                        role = Role.Button,
                        onClick = { onChange(stepMealHalf(count, 1)) }
                    )
                    .testTag("${tagPrefix}_plus")
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(34.dp)
                        .fastRoundedBg(
                            backgroundColor = MealTeal,
                            cornerRadiusDp = 10.dp,
                        )
                ) {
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
