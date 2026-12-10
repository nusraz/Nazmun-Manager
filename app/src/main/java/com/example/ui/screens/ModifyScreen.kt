package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.ShoppingBasket
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.BajarLog
import com.example.model.BankAccount
import com.example.model.BankAccountType
import com.example.model.BankSummary
import com.example.model.FinanceTransaction
import com.example.model.LedgerConstants
import com.example.model.MealLog
import com.example.model.TransactionType
import com.example.model.TransferLog
import com.example.model.epochMillisFast
import com.example.data.CategoryDefaults
import com.example.ui.components.AdaptiveModalDialog
import com.example.ui.components.AddCategoryDialog
import com.example.ui.components.CategorySelectorSection
import com.example.ui.components.joinCategorySelection
import com.example.ui.components.parseCategorySelection
import com.example.ui.components.toggleCategorySelection
import com.example.ui.components.AddEditBankDialog
import com.example.ui.components.AutoFitAmountText
import com.example.ui.components.BajarColorFilter
import com.example.ui.components.BankSelectorStrip
import com.example.ui.components.DatePickerField
import com.example.ui.components.ExpenseColorFilter
import com.example.ui.components.FastCardMetrics
import com.example.ui.components.FastText
import com.example.ui.components.IncomeColorFilter
import com.example.ui.components.InstantChoiceChip
import com.example.ui.components.InstantPressIndication
import com.example.ui.components.InstantSegmentedBar
import com.example.ui.components.MealColorFilter
import com.example.ui.components.drawCenteredPainter
import com.example.ui.components.fastCardSurface
import com.example.ui.components.rememberFastCardMetrics
import com.example.ui.components.rememberSilkyFlingBehavior
import com.example.ui.components.rememberSmoothScrollConnection
import com.example.ui.theme.BajarAmber
import com.example.ui.theme.BajarAmberBg
import com.example.ui.theme.ExpenseCoral
import com.example.ui.theme.ExpenseCoralBg
import com.example.ui.theme.IncomeGreen
import com.example.ui.theme.IncomeGreenBg
import com.example.ui.theme.MealTeal
import com.example.ui.theme.MealTealBg
import com.example.ui.theme.MonoTitleSmallBold
import com.example.ui.theme.adaptiveBadgeBg
import com.example.ui.theme.adaptiveBajarColor
import com.example.ui.theme.adaptiveExpenseColor
import com.example.ui.theme.adaptiveIncomeColor
import com.example.ui.theme.adaptiveMealColor
import com.example.ui.theme.bankAccentColors
import com.example.util.AppStrings
import com.example.util.DateUtils
import com.example.util.LocalAppLanguage
import com.example.util.LocalIsDarkTheme
import com.example.util.rememberAppStrings
import com.example.viewmodel.LedgerDataBundle

enum class ModifyFilter(val label: String) {
    ALL("All"),
    INCOME("Income"),
    EXPENSE("Expenses"),
    MEAL("Meals"),
    BAJAR("Bajar"),
    TRANSFERS("Transfers"),
    BANKS("Banks");

    fun localizedLabel(strings: AppStrings): String = when (this) {
        ALL -> strings.filterAll
        INCOME -> strings.filterIncome
        EXPENSE -> strings.filterExpenses
        MEAL -> strings.filterMeals
        BAJAR -> strings.filterBajar
        TRANSFERS -> strings.filterTransfers
        BANKS -> strings.filterBanks
    }
}

@Immutable
private sealed interface ModifiableRow {
    val sortDay: Long
    val sortMillis: Long
    val uniqueKey: String
    val displayTitle: String
    val displaySubtitle: String
    val displayNote: String?
    val displayAmount: String
    val deleteLabel: String

    @Immutable
    data class TxRow(
        val tx: FinanceTransaction,
        override val displayTitle: String,
        override val displaySubtitle: String,
        override val displayNote: String?,
        override val displayAmount: String,
        override val deleteLabel: String,
    ) : ModifiableRow {
        override val sortDay = tx.dateEpochDay
        override val sortMillis = tx.createdAt.epochMillisFast
        override val uniqueKey = "tx_${tx.id}"
    }

    @Immutable
    data class MealRow(
        val meal: MealLog,
        override val displayTitle: String,
        override val displaySubtitle: String,
        override val displayNote: String?,
        override val displayAmount: String,
        override val deleteLabel: String,
    ) : ModifiableRow {
        override val sortDay = meal.dateEpochDay
        override val sortMillis = meal.createdAt.epochMillisFast
        override val uniqueKey = "meal_${meal.id}"
    }

    @Immutable
    data class BajarRow(
        val bajar: BajarLog,
        override val displayTitle: String,
        override val displaySubtitle: String,
        override val displayNote: String?,
        override val displayAmount: String,
        override val deleteLabel: String,
    ) : ModifiableRow {
        override val sortDay = bajar.dateEpochDay
        override val sortMillis = bajar.createdAt.epochMillisFast
        override val uniqueKey = "bajar_${bajar.id}"
    }

    @Immutable
    data class TransferRow(
        val transfer: TransferLog,
        override val displayTitle: String,
        override val displaySubtitle: String,
        override val displayNote: String?,
        override val displayAmount: String,
        override val deleteLabel: String,
    ) : ModifiableRow {
        override val sortDay = transfer.dateEpochDay
        override val sortMillis = transfer.createdAt.epochMillisFast
        override val uniqueKey = "transfer_${transfer.id}"
    }

    @Immutable
    data class BankRow(
        val summary: BankSummary,
        override val displayTitle: String,
        override val displaySubtitle: String,
        override val displayAmount: String,
        override val deleteLabel: String,
    ) : ModifiableRow {
        override val sortDay = Long.MAX_VALUE
        override val sortMillis = Long.MAX_VALUE
        override val uniqueKey = "bank_${summary.bank.id}"
        override val displayNote: String? = null
    }
}

@Immutable
private data class IndexedModifiableRow(
    val row: ModifiableRow,
    val filterCategory: ModifyFilter,
    val searchText: String,
)

private fun appendFixed2(sb: StringBuilder, absVal: Double) {
    if (absVal > 9_000_000_000_000.0) {
        sb.append(String.format(java.util.Locale.US, "%.2f", absVal))
        return
    }
    val scaled = kotlin.math.round(absVal * 100.0).toLong()
    val whole = scaled / 100L
    val frac = (scaled % 100L).toInt()
    sb.append(whole).append('.')
    if (frac < 10) sb.append('0')
    sb.append(frac)
}

private fun appendFixed1(sb: StringBuilder, absVal: Double) {
    if (absVal > 90_000_000_000_000.0) {
        sb.append(String.format(java.util.Locale.US, "%.1f", absVal))
        return
    }
    val scaled = kotlin.math.round(absVal * 10.0).toLong()
    val whole = scaled / 10L
    val frac = (scaled % 10L).toInt()
    sb.append(whole).append('.').append(frac)
}

internal fun formatSearchNumericTokens(vararg numbers: Double): String {
    if (numbers.isEmpty()) return ""
    val sb = StringBuilder(64)
    for (n in numbers) {
        if (!n.isFinite()) continue
        val absVal = kotlin.math.abs(n)
        val rounded = kotlin.math.round(absVal)
        if (kotlin.math.abs(absVal - rounded) < 1e-6) {
            sb.append(' ').append(rounded.toLong())
        } else {
            sb.append(' ').append(absVal)
        }
        sb.append(' ')
        appendFixed2(sb, absVal)
        sb.append(' ')
        appendFixed1(sb, absVal)
        sb.append(' ').append(DateUtils.formatGroupedNumber(absVal, 0).lowercase())
        sb.append(' ').append(DateUtils.formatGroupedNumber(absVal, 2).lowercase())
        sb.append(' ').append(DateUtils.formatMoney(n).lowercase())
    }
    return sb.toString()
}

private fun normalizeSearchDigits(input: String): String {
    var hasNonAsciiDigit = false
    for (i in 0 until input.length) {
        val ch = input[i]
        if (ch > '\u007f' && Character.isDigit(ch)) {
            hasNonAsciiDigit = true
            break
        }
    }
    if (!hasNonAsciiDigit) return input
    return buildString(input.length) {
        for (i in 0 until input.length) {
            val ch = input[i]
            if (ch > '\u007f' && Character.isDigit(ch)) {
                val dv = Character.getNumericValue(ch)
                if (dv in 0..9) {
                    append(('0'.code + dv).toChar())
                } else {
                    append(ch)
                }
            } else {
                append(ch)
            }
        }
    }
}

private fun normalizeCompactQuery(rawNormalizedQuery: String): String {
    var minusTrimDone = false
    return buildString(rawNormalizedQuery.length) {
        for (ch in rawNormalizedQuery) {
            if (ch != ',' && ch != ' ' && ch != '+' &&
                ch != '৳' && ch != '$' && ch != '£' && ch != '€' && ch != '₹' && ch != '¥'
            ) {
                if (!minusTrimDone && ch == '-') continue
                minusTrimDone = true
                append(ch)
            }
        }
    }
}

private fun matchesNormalizedTarget(
    normalizedTarget: String,
    rawNormalizedQuery: String,
    compactQuery: String,
): Boolean {
    if (rawNormalizedQuery.isEmpty()) return true
    if (normalizedTarget.contains(rawNormalizedQuery)) return true
    return compactQuery.isNotEmpty() && normalizedTarget.contains(compactQuery)
}

internal fun matchesModifySearch(searchText: String, query: String): Boolean {
    val rawQ = normalizeSearchDigits(query.trim().lowercase())
    if (rawQ.isEmpty()) return true
    val normalizedTarget = normalizeSearchDigits(searchText)
    val compactQ = normalizeCompactQuery(rawQ)
    return matchesNormalizedTarget(normalizedTarget, rawQ, compactQ)
}

private fun buildIndexedModifiableRows(
    bundle: LedgerDataBundle,
    strings: AppStrings,
): List<IndexedModifiableRow> {
    val dateCache = HashMap<Long, String>()
    fun dateLower(epochDay: Long): String = dateCache.getOrPut(epochDay) {
        DateUtils.epochDayToDisplayDate(epochDay).lowercase()
    }

    val list = ArrayList<IndexedModifiableRow>(
        bundle.transactions.size + bundle.meals.size + bundle.bajar.size + bundle.transfers.size + bundle.bankSummaries.size
    )
    bundle.bankSummaries.forEach { bs ->
        val balStr = DateUtils.formatMoney(bs.currentBalance)
        val typeLabel = BankAccountType.fromRaw(bs.bank.accountType).label
        val bankSearch = buildString {
            append(bs.bank.name.lowercase())
            append('\n')
            append(typeLabel.lowercase())
            append(
                formatSearchNumericTokens(
                    bs.currentBalance,
                    bs.bank.openingBalance,
                    bs.totalIncome,
                    bs.totalGeneralExpense + bs.totalBajarExpense
                )
            )
        }
        list.add(
            IndexedModifiableRow(
                row = ModifiableRow.BankRow(
                    summary = bs,
                    displayTitle = bs.bank.name,
                    displaySubtitle = "$typeLabel • Opening: ${DateUtils.formatMoney(bs.bank.openingBalance)}",
                    displayAmount = balStr,
                    deleteLabel = "Bank ${bs.bank.name}"
                ),
                filterCategory = ModifyFilter.BANKS,
                searchText = normalizeSearchDigits(bankSearch)
            )
        )
    }
    bundle.transactions.forEach { tx ->
        val isIncome = TransactionType.isIncomeRaw(tx.type)
        val cat = if (isIncome) ModifyFilter.INCOME else ModifyFilter.EXPENSE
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
            append(formatSearchNumericTokens(tx.amount))
        }
        val money = DateUtils.formatMoney(tx.amount)
        val displayDate = DateUtils.epochDayToDisplayDate(tx.dateEpochDay)
        val bankLabel = tx.bankName.ifBlank { LedgerConstants.NO_BANK_LABEL }
        val sub = "$displayDate • $bankLabel"
        val noteText = tx.note?.trim()?.takeIf { it.isNotEmpty() }
        list.add(
            IndexedModifiableRow(
                row = ModifiableRow.TxRow(
                    tx = tx,
                    displayTitle = tx.category,
                    displaySubtitle = sub,
                    displayNote = noteText,
                    displayAmount = if (isIncome) "+$money" else "-$money",
                    deleteLabel = "${tx.category} ($money)"
                ),
                filterCategory = cat,
                searchText = normalizeSearchDigits(text)
            )
        )
    }
    bundle.meals.forEach { m ->
        val text = buildString {
            if (!m.note.isNullOrBlank()) {
                append(m.note.lowercase())
                append('\n')
            }
            append(dateLower(m.dateEpochDay))
            append(formatSearchNumericTokens(m.totalMeals, m.breakfastCount, m.lunchCount, m.dinnerCount))
        }
        val totalStr = DateUtils.formatMealCount(m.totalMeals)
        val displayDate = DateUtils.epochDayToDisplayDate(m.dateEpochDay)
        val sub = "$displayDate • Breakfast: ${DateUtils.formatMealCount(m.breakfastCount)} • Lunch: ${DateUtils.formatMealCount(m.lunchCount)} • Dinner: ${DateUtils.formatMealCount(m.dinnerCount)}"
        val noteText = m.note?.trim()?.takeIf { it.isNotEmpty() }
        list.add(
            IndexedModifiableRow(
                row = ModifiableRow.MealRow(
                    meal = m,
                    displayTitle = strings.dailyMealCount,
                    displaySubtitle = sub,
                    displayNote = noteText,
                    displayAmount = "$totalStr ${strings.mealsUnit}",
                    deleteLabel = "Meal on $displayDate"
                ),
                filterCategory = ModifyFilter.MEAL,
                searchText = normalizeSearchDigits(text)
            )
        )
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
            append(formatSearchNumericTokens(b.amount))
        }
        val money = DateUtils.formatMoney(b.amount)
        val displayDate = DateUtils.epochDayToDisplayDate(b.dateEpochDay)
        val bankLabel = b.bankName.ifBlank { LedgerConstants.NO_BANK_LABEL }
        val noteText = b.quantityNote?.trim()?.takeIf { it.isNotEmpty() }
        list.add(
            IndexedModifiableRow(
                row = ModifiableRow.BajarRow(
                    bajar = b,
                    displayTitle = b.itemTitle,
                    displaySubtitle = "$displayDate • $bankLabel",
                    displayNote = noteText,
                    displayAmount = "-$money",
                    deleteLabel = "${b.itemTitle} ($money)"
                ),
                filterCategory = ModifyFilter.BAJAR,
                searchText = normalizeSearchDigits(text)
            )
        )
    }
    bundle.transfers.forEach { tr ->
        val text = buildString {
            append(tr.fromBankName.lowercase())
            append('\n')
            append(tr.toBankName.lowercase())
            if (!tr.note.isNullOrBlank()) {
                append('\n')
                append(tr.note.lowercase())
            }
            append('\n')
            append(dateLower(tr.dateEpochDay))
            append(formatSearchNumericTokens(tr.amount))
        }
        val money = DateUtils.formatMoney(tr.amount)
        val displayDate = DateUtils.epochDayToDisplayDate(tr.dateEpochDay)
        val sub = "$displayDate • ${tr.fromBankName} ➔ ${tr.toBankName}"
        val noteText = tr.note?.trim()?.takeIf { it.isNotEmpty() }
        list.add(
            IndexedModifiableRow(
                row = ModifiableRow.TransferRow(
                    transfer = tr,
                    displayTitle = strings.interTransfer,
                    displaySubtitle = sub,
                    displayNote = noteText,
                    displayAmount = money,
                    deleteLabel = "${strings.interTransfer} $money"
                ),
                filterCategory = ModifyFilter.TRANSFERS,
                searchText = normalizeSearchDigits(text)
            )
        )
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
    val rawQ = normalizeSearchDigits(searchQuery.trim().lowercase())
    val compactQ = if (rawQ.isEmpty()) "" else normalizeCompactQuery(rawQ)
    val out = ArrayList<ModifiableRow>(indexed.size)
    for (entry in indexed) {
        if (activeFilter != ModifyFilter.ALL && entry.filterCategory != activeFilter) continue
        if (rawQ.isEmpty() || matchesNormalizedTarget(entry.searchText, rawQ, compactQ)) {
            out.add(entry.row)
        }
    }
    return out
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ModifyScreen(
    bundle: LedgerDataBundle,
    isRefreshing: Boolean = false,
    onRefresh: () -> Unit = {},
    customCategories: Set<String> = emptySet(),
    onAddCustomCategory: (String, (String) -> Unit) -> Unit = { _, _ -> },
    onAddBank: (String, BankAccountType, Double, String) -> Unit,
    onUpdateBank: (String, String, BankAccountType, Double, String) -> Unit,
    onDeleteBank: (String) -> Unit,
    onUpdateTransaction: (String, TransactionType, Double, String, BankAccount?, String?, Long) -> Unit,
    onDeleteTransaction: (String) -> Unit,
    onUpdateMeal: (String, Long, Double, Double, Double, String?) -> Unit,
    onDeleteMeal: (String) -> Unit,
    onUpdateBajar: (String, String, Double, BankAccount?, String?, Long) -> Unit,
    onDeleteBajar: (String) -> Unit,
    onUpdateTransfer: (String, BankAccount?, BankAccount?, Double, String?, Long) -> Unit,
    onDeleteTransfer: (String) -> Unit,
) {
    val searchQueryState = remember { mutableStateOf("") }
    val activeFilterState = remember { mutableStateOf(ModifyFilter.ALL) }

    var editingTx by remember { mutableStateOf<FinanceTransaction?>(null) }
    var editingMeal by remember { mutableStateOf<MealLog?>(null) }
    var editingBajar by remember { mutableStateOf<BajarLog?>(null) }
    var editingTransfer by remember { mutableStateOf<TransferLog?>(null) }
    var editingBank by remember { mutableStateOf<BankAccount?>(null) }
    var showNewBankInEditor by remember { mutableStateOf(false) }

    var pendingDelete by remember { mutableStateOf<ModifiableRow?>(null) }

    val currentLanguage = LocalAppLanguage.current
    val isDark = LocalIsDarkTheme.current
    val strings = rememberAppStrings()
    val indexedRows = remember(bundle, currentLanguage, strings) { buildIndexedModifiableRows(bundle, strings) }
    val rowsState = remember(indexedRows) {
        derivedStateOf {
            filterIndexedRows(indexedRows, activeFilterState.value, searchQueryState.value)
        }
    }
    val listState = rememberLazyListState()
    val smoothScroll = rememberSmoothScrollConnection(listState)
    val silkyFling = rememberSilkyFlingBehavior(smoothScroll)
    val onEditRow = remember {
        { row: ModifiableRow ->
            when (row) {
                is ModifiableRow.TxRow -> editingTx = row.tx
                is ModifiableRow.MealRow -> editingMeal = row.meal
                is ModifiableRow.BajarRow -> editingBajar = row.bajar
                is ModifiableRow.TransferRow -> editingTransfer = row.transfer
                is ModifiableRow.BankRow -> editingBank = row.summary.bank
            }
        }
    }
    val onDeleteRow = remember { { row: ModifiableRow -> pendingDelete = row } }

    val surfaceColor = MaterialTheme.colorScheme.surface
    val borderColor = MaterialTheme.colorScheme.outlineVariant
    val titleColor = MaterialTheme.colorScheme.onSurface
    val mutedColor = MaterialTheme.colorScheme.onSurfaceVariant
    val primaryColor = MaterialTheme.colorScheme.primary
    val errorColor = MaterialTheme.colorScheme.error

    val incomeColor = adaptiveIncomeColor(isDark)
    val expenseColor = adaptiveExpenseColor(isDark)
    val bajarColor = adaptiveBajarColor(isDark)
    val mealColor = adaptiveMealColor(isDark)
    val incomeBg = adaptiveBadgeBg(IncomeGreenBg, incomeColor, isDark)
    val expenseBg = adaptiveBadgeBg(ExpenseCoralBg, expenseColor, isDark)
    val bajarBg = adaptiveBadgeBg(BajarAmberBg, bajarColor, isDark)
    val mealBg = adaptiveBadgeBg(MealTealBg, mealColor, isDark)

    val cardMetrics = rememberFastCardMetrics()
    val incomePainter = rememberVectorPainter(Icons.Rounded.ArrowDownward)
    val expensePainter = rememberVectorPainter(Icons.Rounded.ArrowUpward)
    val mealPainter = rememberVectorPainter(Icons.Rounded.Restaurant)
    val bajarPainter = rememberVectorPainter(Icons.Rounded.ShoppingBasket)
    val transferPainter = rememberVectorPainter(Icons.Rounded.SwapHoriz)
    val bankPainter = rememberVectorPainter(Icons.Rounded.AccountBalance)
    val mfsPainter = rememberVectorPainter(Icons.Rounded.PhoneAndroid)
    val cashPainter = rememberVectorPainter(Icons.Rounded.AccountBalanceWallet)
    val cardPainter = rememberVectorPainter(Icons.Rounded.CreditCard)
    val editPainter = rememberVectorPainter(Icons.Rounded.Edit)
    val deletePainter = rememberVectorPainter(Icons.Rounded.DeleteOutline)
    val editColorFilter = remember(primaryColor) { ColorFilter.tint(primaryColor) }
    val deleteColorFilter = remember(errorColor) { ColorFilter.tint(errorColor) }
    val incomeColorFilter = remember(incomeColor) { ColorFilter.tint(incomeColor) }
    val expenseColorFilter = remember(expenseColor) { ColorFilter.tint(expenseColor) }
    val bajarColorFilter = remember(bajarColor) { ColorFilter.tint(bajarColor) }
    val mealColorFilter = remember(mealColor) { ColorFilter.tint(mealColor) }
    val transferBadgeBg = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
    val bankColorFilters = remember { HashMap<String, ColorFilter>(8) }

    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        modifier = Modifier.fillMaxSize()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Pinned compact header, search & filter strip so LazyColumn never disposes BasicTextField during scroll
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FastText(
                        text = strings.modifyTitle,
                        style = MaterialTheme.typography.headlineMedium,
                        color = titleColor,
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 8.dp)
                    )
                    ModifyItemCountLabel(
                        rowsState = rowsState,
                        mutedColor = mutedColor
                    )
                }

                ModifySearchBar(
                    searchQueryState = searchQueryState,
                    placeholder = strings.searchPlaceholder,
                    surfaceColor = surfaceColor,
                    borderColor = borderColor,
                    titleColor = titleColor,
                    mutedColor = mutedColor,
                    primaryColor = primaryColor
                )

                ModifyFilterStrip(
                    activeFilterState = activeFilterState,
                    strings = strings,
                    silkyFling = silkyFling
                )
            }

            ModifyRecordLazyList(
                rowsState = rowsState,
                listState = listState,
                silkyFling = silkyFling,
                smoothScroll = smoothScroll,
                isDark = isDark,
                surfaceColor = surfaceColor,
                borderColor = borderColor,
                titleColor = titleColor,
                mutedColor = mutedColor,
                primaryColor = primaryColor,
                incomeColor = incomeColor,
                expenseColor = expenseColor,
                bajarColor = bajarColor,
                mealColor = mealColor,
                incomeBg = incomeBg,
                expenseBg = expenseBg,
                bajarBg = bajarBg,
                mealBg = mealBg,
                transferBadgeBg = transferBadgeBg,
                cardMetrics = cardMetrics,
                incomePainter = incomePainter,
                expensePainter = expensePainter,
                mealPainter = mealPainter,
                bajarPainter = bajarPainter,
                transferPainter = transferPainter,
                bankPainter = bankPainter,
                mfsPainter = mfsPainter,
                cashPainter = cashPainter,
                cardPainter = cardPainter,
                editPainter = editPainter,
                deletePainter = deletePainter,
                editColorFilter = editColorFilter,
                deleteColorFilter = deleteColorFilter,
                incomeColorFilter = incomeColorFilter,
                expenseColorFilter = expenseColorFilter,
                bajarColorFilter = bajarColorFilter,
                mealColorFilter = mealColorFilter,
                bankColorFilters = bankColorFilters,
                editLabel = strings.editLabel,
                deleteLabel = strings.deleteLabel,
                onEditRow = onEditRow,
                onDeleteRow = onDeleteRow,
                modifier = Modifier.weight(1f)
            )
        }
    }

    // Confirm Delete Dialog
    pendingDelete?.let { target ->
        val label = target.deleteLabel
        AdaptiveModalDialog(
            onDismissRequest = { pendingDelete = null },
            maxWidth = 460.dp,
            title = { Text("${strings.deleteLabel}?", style = MaterialTheme.typography.titleLarge) },
            content = {
                Text("Are you sure you want to delete \"$label\"? Bank balances and reports will recalculate automatically.")
            },
            buttons = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text(strings.cancelLabel)
                }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = {
                        when (target) {
                            is ModifiableRow.TxRow -> onDeleteTransaction(target.tx.id)
                            is ModifiableRow.MealRow -> onDeleteMeal(target.meal.id)
                            is ModifiableRow.BajarRow -> onDeleteBajar(target.bajar.id)
                            is ModifiableRow.TransferRow -> onDeleteTransfer(target.transfer.id)
                            is ModifiableRow.BankRow -> onDeleteBank(target.summary.bank.id)
                        }
                        pendingDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("confirm_delete_button")
                ) {
                    Text(strings.deleteLabel)
                }
            }
        )
    }

    // Edit Transaction Dialog
    editingTx?.let { tx ->
        EditTransactionDialog(
            tx = tx,
            bankSummaries = bundle.bankSummaries,
            customCategories = customCategories,
            allTransactions = bundle.transactions,
            onAddCustomCategory = onAddCustomCategory,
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

    // Edit Transfer Dialog
    editingTransfer?.let { tr ->
        EditTransferDialog(
            transfer = tr,
            bankSummaries = bundle.bankSummaries,
            onDismiss = { editingTransfer = null },
            onAddNewBank = { showNewBankInEditor = true },
            onSave = { fromBank, toBank, amount, note, epochDay ->
                onUpdateTransfer(tr.id, fromBank, toBank, amount, note, epochDay)
                editingTransfer = null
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
private fun ModifyItemCountLabel(
    rowsState: State<List<ModifiableRow>>,
    mutedColor: Color,
) {
    FastText(
        text = "${rowsState.value.size} items",
        style = MaterialTheme.typography.labelMedium,
        color = mutedColor
    )
}

@Composable
private fun ModifySearchBar(
    searchQueryState: MutableState<String>,
    placeholder: String,
    surfaceColor: Color,
    borderColor: Color,
    titleColor: Color,
    mutedColor: Color,
    primaryColor: Color,
) {
    val searchQuery = searchQueryState.value
    val searchFocusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val searchShape = remember { RoundedCornerShape(12.dp) }
    Surface(
        color = surfaceColor,
        shape = searchShape,
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .height(46.dp)
            .clip(searchShape)
            .clickable(
                interactionSource = null,
                indication = null,
                onClick = { searchFocusRequester.requestFocus() }
            )
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 12.dp, end = 4.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                tint = mutedColor,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                contentAlignment = Alignment.CenterStart,
                modifier = Modifier.weight(1f)
            ) {
                BasicTextField(
                    value = searchQuery,
                    onValueChange = { searchQueryState.value = it },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        color = titleColor
                    ),
                    cursorBrush = SolidColor(primaryColor),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(
                        onSearch = {
                            keyboardController?.hide()
                            focusManager.clearFocus()
                        }
                    ),
                    decorationBox = { innerTextField ->
                        Box(
                            contentAlignment = Alignment.CenterStart,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            if (searchQuery.isEmpty()) {
                                Text(
                                    text = placeholder,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = mutedColor,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            innerTextField()
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(searchFocusRequester)
                        .testTag("modify_search_input")
                )
            }
            if (searchQuery.isNotEmpty()) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .clickable(
                            role = Role.Button,
                            onClick = { searchQueryState.value = "" }
                        )
                        .testTag("modify_search_clear_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Clear search",
                        tint = mutedColor,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ModifyFilterStrip(
    activeFilterState: MutableState<ModifyFilter>,
    strings: AppStrings,
    silkyFling: androidx.compose.foundation.gestures.FlingBehavior,
) {
    val activeFilter = activeFilterState.value
    val filterScrollState = rememberScrollState()
    val filterFling = rememberSilkyFlingBehavior()
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(filterScrollState, flingBehavior = filterFling)
    ) {
        ModifyFilter.entries.forEach { filter ->
            InstantChoiceChip(
                selected = activeFilter == filter,
                label = filter.localizedLabel(strings),
                onClick = { activeFilterState.value = filter },
                modifier = Modifier.testTag("modify_filter_${filter.name.lowercase()}")
            )
        }
    }
}

@Composable
private fun ModifyRecordLazyList(
    rowsState: State<List<ModifiableRow>>,
    listState: androidx.compose.foundation.lazy.LazyListState,
    silkyFling: androidx.compose.foundation.gestures.FlingBehavior,
    smoothScroll: androidx.compose.ui.input.nestedscroll.NestedScrollConnection,
    isDark: Boolean,
    surfaceColor: Color,
    borderColor: Color,
    titleColor: Color,
    mutedColor: Color,
    primaryColor: Color,
    incomeColor: Color,
    expenseColor: Color,
    bajarColor: Color,
    mealColor: Color,
    incomeBg: Color,
    expenseBg: Color,
    bajarBg: Color,
    mealBg: Color,
    transferBadgeBg: Color,
    cardMetrics: FastCardMetrics,
    incomePainter: Painter,
    expensePainter: Painter,
    mealPainter: Painter,
    bajarPainter: Painter,
    transferPainter: Painter,
    bankPainter: Painter,
    mfsPainter: Painter,
    cashPainter: Painter,
    cardPainter: Painter,
    editPainter: Painter,
    deletePainter: Painter,
    editColorFilter: ColorFilter,
    deleteColorFilter: ColorFilter,
    incomeColorFilter: ColorFilter,
    expenseColorFilter: ColorFilter,
    bajarColorFilter: ColorFilter,
    mealColorFilter: ColorFilter,
    bankColorFilters: HashMap<String, ColorFilter>,
    editLabel: String,
    deleteLabel: String,
    onEditRow: (ModifiableRow) -> Unit,
    onDeleteRow: (ModifiableRow) -> Unit,
    modifier: Modifier = Modifier,
) {
    val rows = rowsState.value
    LazyColumn(
        state = listState,
        flingBehavior = silkyFling,
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier
            .fillMaxWidth()
            .nestedScroll(smoothScroll)
    ) {
        if (rows.isEmpty()) {
            item(key = "empty_state", contentType = "empty") {
                Card(
                    colors = CardDefaults.cardColors(containerColor = surfaceColor),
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
                            color = mutedColor
                        )
                    }
                }
            }
        } else {
            items(
                items = rows,
                key = { it.uniqueKey },
                contentType = { "mod_row" }
            ) { row ->
                val rowPainter: Painter
                val rowTint: Color
                val rowBg: Color
                val rowFilter: ColorFilter
                when (row) {
                    is ModifiableRow.TxRow -> if (TransactionType.isIncomeRaw(row.tx.type)) {
                        rowPainter = incomePainter
                        rowTint = incomeColor
                        rowBg = incomeBg
                        rowFilter = incomeColorFilter
                    } else {
                        rowPainter = expensePainter
                        rowTint = expenseColor
                        rowBg = expenseBg
                        rowFilter = expenseColorFilter
                    }
                    is ModifiableRow.MealRow -> {
                        rowPainter = mealPainter
                        rowTint = mealColor
                        rowBg = mealBg
                        rowFilter = mealColorFilter
                    }
                    is ModifiableRow.BajarRow -> {
                        rowPainter = bajarPainter
                        rowTint = bajarColor
                        rowBg = bajarBg
                        rowFilter = bajarColorFilter
                    }
                    is ModifiableRow.TransferRow -> {
                        rowPainter = transferPainter
                        rowTint = primaryColor
                        rowBg = transferBadgeBg
                        rowFilter = editColorFilter
                    }
                    is ModifiableRow.BankRow -> {
                        val accentKey = row.summary.bank.accentColorKey
                        val accent = bankAccentColors(accentKey).first
                        rowPainter = when (BankAccountType.fromRaw(row.summary.bank.accountType)) {
                            BankAccountType.BANK -> bankPainter
                            BankAccountType.MFS -> mfsPainter
                            BankAccountType.CASH -> cashPainter
                            BankAccountType.CARD -> cardPainter
                        }
                        rowTint = accent
                        rowBg = accent.copy(alpha = if (isDark) 0.24f else 0.14f)
                        rowFilter = bankColorFilters.getOrPut(accentKey) { ColorFilter.tint(accent) }
                    }
                }
                ModifiableItemCard(
                    row = row,
                    metrics = cardMetrics,
                    surfaceColor = surfaceColor,
                    borderColor = borderColor,
                    titleColor = titleColor,
                    mutedColor = mutedColor,
                    tint = rowTint,
                    badgeBg = rowBg,
                    iconPainter = rowPainter,
                    iconColorFilter = rowFilter,
                    editPainter = editPainter,
                    deletePainter = deletePainter,
                    editColorFilter = editColorFilter,
                    deleteColorFilter = deleteColorFilter,
                    editLabel = editLabel,
                    deleteLabel = deleteLabel,
                    onEdit = onEditRow,
                    onDelete = onDeleteRow
                )
            }
        }
    }
}

@Composable
private fun ModifiableItemCard(
    row: ModifiableRow,
    metrics: FastCardMetrics,
    surfaceColor: Color,
    borderColor: Color,
    titleColor: Color,
    mutedColor: Color,
    tint: Color,
    badgeBg: Color,
    iconPainter: Painter,
    iconColorFilter: ColorFilter,
    editPainter: Painter,
    deletePainter: Painter,
    editColorFilter: ColorFilter,
    deleteColorFilter: ColorFilter,
    editLabel: String,
    deleteLabel: String,
    onEdit: (ModifiableRow) -> Unit,
    onDelete: (ModifiableRow) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .fastCardSurface(surfaceColor, borderColor, metrics.corner16, metrics.stroke1)
            .padding(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top
        ) {
            Spacer(
                modifier = Modifier
                    .size(42.dp)
                    .drawBehind {
                        drawRoundRect(color = badgeBg, cornerRadius = metrics.corner12)
                        drawCenteredPainter(
                            painter = iconPainter,
                            targetSize = metrics.iconSize24,
                            colorFilter = iconColorFilter
                        )
                    }
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    FastText(
                        text = row.displayTitle,
                        style = MaterialTheme.typography.titleSmall,
                        color = titleColor,
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 10.dp)
                    )
                    AutoFitAmountText(
                        text = row.displayAmount,
                        style = MonoTitleSmallBold,
                        color = tint,
                        minFontSize = 10.sp,
                        textAlign = TextAlign.End,
                        modifier = Modifier.widthIn(max = 128.dp)
                    )
                }
                FastText(
                    text = row.displaySubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = mutedColor
                )
            }
        }

        row.displayNote?.let { noteText ->
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                FastText(
                    text = "Note: $noteText",
                    style = MaterialTheme.typography.bodySmall,
                    color = titleColor.copy(alpha = 0.9f),
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(borderColor.copy(alpha = 0.45f))
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(
                        interactionSource = null,
                        indication = InstantPressIndication,
                        role = Role.Button,
                        onClick = { onEdit(row) }
                    )
                    .padding(horizontal = 14.dp, vertical = 10.dp)
                    .semantics { contentDescription = "Edit entry" }
                    .testTag("edit_${row.uniqueKey}")
            ) {
                Spacer(
                    modifier = Modifier
                        .size(18.dp)
                        .drawBehind {
                            drawCenteredPainter(
                                painter = editPainter,
                                targetSize = metrics.iconSize20,
                                colorFilter = editColorFilter
                            )
                        }
                )
                Spacer(modifier = Modifier.width(6.dp))
                FastText(
                    text = editLabel,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(
                        interactionSource = null,
                        indication = InstantPressIndication,
                        role = Role.Button,
                        onClick = { onDelete(row) }
                    )
                    .padding(horizontal = 14.dp, vertical = 10.dp)
                    .semantics { contentDescription = "Delete entry" }
                    .testTag("delete_${row.uniqueKey}")
            ) {
                Spacer(
                    modifier = Modifier
                        .size(18.dp)
                        .drawBehind {
                            drawCenteredPainter(
                                painter = deletePainter,
                                targetSize = metrics.iconSize20,
                                colorFilter = deleteColorFilter
                            )
                        }
                )
                Spacer(modifier = Modifier.width(6.dp))
                FastText(
                    text = deleteLabel,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

@Composable
private fun EditTransactionDialog(
    tx: FinanceTransaction,
    bankSummaries: List<BankSummary>,
    customCategories: Set<String>,
    allTransactions: List<FinanceTransaction>,
    onAddCustomCategory: (String, (String) -> Unit) -> Unit,
    onDismiss: () -> Unit,
    onAddNewBank: () -> Unit,
    onSave: (TransactionType, Double, String, BankAccount?, String?, Long) -> Unit,
) {
    var type by remember { mutableStateOf(TransactionType.fromRaw(tx.type)) }
    var amountText by remember { mutableStateOf(tx.amount.toString()) }
    var selectedCategories by remember(tx) {
        mutableStateOf(
            parseCategorySelection(tx.category).ifEmpty {
                listOf(if (TransactionType.fromRaw(tx.type) == TransactionType.INCOME) "Salary" else "Transport")
            }
        )
    }
    var showAddCategoryDialog by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf(tx.note.orEmpty()) }
    var epochDay by remember { mutableLongStateOf(tx.dateEpochDay) }
    var selectedBankId by remember {
        mutableStateOf<String?>(tx.bankId.takeIf { it.isNotBlank() && it != LedgerConstants.NO_BANK_ID })
    }
    var err by remember { mutableStateOf<String?>(null) }

    val strings = rememberAppStrings()
    AdaptiveModalDialog(
        onDismissRequest = onDismiss,
        maxWidth = 520.dp,
        title = { Text("${strings.editLabel} Entry", style = MaterialTheme.typography.titleLarge) },
        content = {
            InstantSegmentedBar(
                options = TransactionType.entries,
                selected = type,
                labelProvider = {
                    if (it == TransactionType.INCOME) strings.incomePlus else strings.expensesMinus
                },
                onSelect = { type = it }
            )
            OutlinedTextField(
                value = amountText,
                onValueChange = { amountText = it; err = null },
                label = { Text("${strings.amountLabel} (${DateUtils.currencySymbol})") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text(strings.noteOptional) },
                maxLines = 3,
                modifier = Modifier.fillMaxWidth()
            )

            val availableCategories = remember(customCategories, allTransactions, selectedCategories) {
                val seenLower = HashSet<String>(CategoryDefaults.DEFAULT_CATEGORIES.size + customCategories.size + 16)
                val out = ArrayList<String>(CategoryDefaults.DEFAULT_CATEGORIES.size + customCategories.size + 16)
                fun addCat(raw: String) {
                    val trimmed = raw.trim()
                    if (trimmed.isNotEmpty() && seenLower.add(trimmed.lowercase())) {
                        out.add(trimmed)
                    }
                }
                for (c in CategoryDefaults.DEFAULT_CATEGORIES) addCat(c)
                for (c in customCategories) addCat(c)
                for (tx in allTransactions) {
                    val cat = tx.category
                    val len = cat.length
                    var start = 0
                    while (start <= len) {
                        val comma = cat.indexOf(',', start)
                        val end = if (comma < 0) len else comma
                        if (end > start) addCat(cat.substring(start, end))
                        if (comma < 0) break
                        start = comma + 1
                    }
                }
                for (c in selectedCategories) addCat(c)
                out
            }

            CategorySelectorSection(
                availableCategories = availableCategories,
                selectedCategories = selectedCategories,
                onUpdateSelectedCategories = { cats ->
                    selectedCategories = cats
                    err = null
                },
                onAddNewCategory = { showAddCategoryDialog = true }
            )

            if (showAddCategoryDialog) {
                AddCategoryDialog(
                    onDismiss = { showAddCategoryDialog = false },
                    onConfirm = { name ->
                        onAddCustomCategory(name) { added ->
                            val (next, ok) = toggleCategorySelection(selectedCategories, added)
                            selectedCategories = if (ok) next else listOf(added)
                            showAddCategoryDialog = false
                        }
                    }
                )
            }

            DatePickerField(epochDay = epochDay, onDateSelected = { epochDay = it })
            BankSelectorStrip(
                bankSummaries = bankSummaries,
                selectedBankId = selectedBankId,
                onSelectBank = { bank ->
                    selectedBankId = if (selectedBankId == bank.id) null else bank.id
                    err = null
                },
                onAddNewBank = onAddNewBank
            )
            if (err != null) {
                Text(err!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
        },
        buttons = {
            TextButton(onClick = onDismiss) { Text(strings.cancelLabel) }
            Spacer(modifier = Modifier.width(8.dp))
            com.example.ui.components.InstantActionButton(
                onClick = {
                    val amt = amountText.toDoubleOrNull()
                    val bank = bankSummaries.firstOrNull { it.bank.id == selectedBankId }?.bank
                    val joinedCategory = joinCategorySelection(selectedCategories)
                    when {
                        amt == null || !amt.isFinite() || amt <= 0.0 -> err = "Enter a valid positive amount."
                        amt > 1_000_000_000.0 -> err = "Amount cannot exceed 1,000,000,000."
                        joinedCategory.isEmpty() -> err = "Please select at least one category."
                        else -> onSave(type, amt, joinedCategory, bank, note, epochDay)
                    }
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                cornerRadiusDp = 999.dp,
            ) { Text(strings.updateLabel) }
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

    val strings = rememberAppStrings()
    AdaptiveModalDialog(
        onDismissRequest = onDismiss,
        maxWidth = 520.dp,
        title = { Text("${strings.editLabel} ${strings.dailyMealCount}", style = MaterialTheme.typography.titleLarge) },
        content = {
            DatePickerField(epochDay = epochDay, onDateSelected = { epochDay = it }, label = strings.mealDate)
            MealStepperRow(strings.breakfastLabel, b, { b = it; err = null }, "edit_b")
            MealStepperRow(strings.lunchLabel, l, { l = it; err = null }, "edit_l")
            MealStepperRow(strings.dinnerLabel, d, { d = it; err = null }, "edit_d")
            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text(strings.noteOptional) },
                maxLines = 3,
                modifier = Modifier.fillMaxWidth()
            )
            if (err != null) {
                Text(err!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
        },
        buttons = {
            TextButton(onClick = onDismiss) { Text(strings.cancelLabel) }
            Spacer(modifier = Modifier.width(8.dp))
            com.example.ui.components.InstantActionButton(
                onClick = {
                    if (b + l + d <= 0.0) {
                        err = "Total meals must be greater than 0."
                    } else {
                        onSave(epochDay, b, l, d, note)
                    }
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                cornerRadiusDp = 999.dp,
            ) { Text(strings.updateLabel) }
        }
    )
}

@Composable
private fun EditBajarDialog(
    bajar: BajarLog,
    bankSummaries: List<BankSummary>,
    onDismiss: () -> Unit,
    onAddNewBank: () -> Unit,
    onSave: (String, Double, BankAccount?, String?, Long) -> Unit,
) {
    val strings = rememberAppStrings()
    var title by remember { mutableStateOf(bajar.itemTitle) }
    var amountText by remember { mutableStateOf(bajar.amount.toString()) }
    var qty by remember { mutableStateOf(bajar.quantityNote.orEmpty()) }
    var epochDay by remember { mutableLongStateOf(bajar.dateEpochDay) }
    var selectedBankId by remember {
        mutableStateOf<String?>(bajar.bankId.takeIf { it.isNotBlank() && it != LedgerConstants.NO_BANK_ID })
    }
    var err by remember { mutableStateOf<String?>(null) }

    AdaptiveModalDialog(
        onDismissRequest = onDismiss,
        maxWidth = 520.dp,
        title = { Text("${strings.editLabel} ${strings.bajarExpenses}", style = MaterialTheme.typography.titleLarge) },
        content = {
            OutlinedTextField(
                value = title,
                onValueChange = { title = it; err = null },
                label = { Text(strings.bajarItems) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = amountText,
                onValueChange = { amountText = it; err = null },
                label = { Text("${strings.amountLabel} (${DateUtils.currencySymbol})") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = qty,
                onValueChange = { qty = it },
                label = { Text(strings.qtyDetailsOptional) },
                maxLines = 3,
                modifier = Modifier.fillMaxWidth()
            )
            DatePickerField(epochDay = epochDay, onDateSelected = { epochDay = it }, label = strings.bajarDate)
            BankSelectorStrip(
                bankSummaries = bankSummaries,
                selectedBankId = selectedBankId,
                onSelectBank = { bank ->
                    selectedBankId = if (selectedBankId == bank.id) null else bank.id
                    err = null
                },
                onAddNewBank = onAddNewBank
            )
            if (err != null) {
                Text(err!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
        },
        buttons = {
            TextButton(onClick = onDismiss) { Text(strings.cancelLabel) }
            Spacer(modifier = Modifier.width(8.dp))
            com.example.ui.components.InstantActionButton(
                onClick = {
                    val amt = amountText.toDoubleOrNull()
                    val bank = bankSummaries.firstOrNull { it.bank.id == selectedBankId }?.bank
                    when {
                        title.trim().isEmpty() -> err = "Enter bajar item title."
                        amt == null || !amt.isFinite() || amt <= 0.0 -> err = "Enter a valid positive amount."
                        amt > 1_000_000_000.0 -> err = "Amount cannot exceed 1,000,000,000."
                        else -> onSave(title.trim(), amt, bank, qty, epochDay)
                    }
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                cornerRadiusDp = 999.dp,
            ) { Text(strings.updateLabel) }
        }
    )
}

@Composable
private fun EditTransferDialog(
    transfer: TransferLog,
    bankSummaries: List<BankSummary>,
    onDismiss: () -> Unit,
    onAddNewBank: () -> Unit,
    onSave: (BankAccount?, BankAccount?, Double, String?, Long) -> Unit,
) {
    var fromBankId by remember {
        mutableStateOf<String?>(
            (bankSummaries.firstOrNull { it.bank.id == transfer.fromBankId }
                ?: bankSummaries.firstOrNull { it.bank.name == transfer.fromBankName })?.bank?.id
        )
    }
    var toBankId by remember {
        mutableStateOf<String?>(
            (bankSummaries.firstOrNull { it.bank.id == transfer.toBankId }
                ?: bankSummaries.firstOrNull { it.bank.name == transfer.toBankName })?.bank?.id
        )
    }
    var amountText by remember { mutableStateOf(transfer.amount.toString()) }
    var note by remember { mutableStateOf(transfer.note.orEmpty()) }
    var epochDay by remember { mutableLongStateOf(transfer.dateEpochDay) }
    var err by remember { mutableStateOf<String?>(null) }

    val strings = rememberAppStrings()
    AdaptiveModalDialog(
        onDismissRequest = onDismiss,
        maxWidth = 520.dp,
        title = { Text("${strings.editLabel} ${strings.interTransfer}", style = MaterialTheme.typography.titleLarge) },
        content = {
            Text(strings.fromAccountSource, style = MaterialTheme.typography.labelMedium)
            BankSelectorStrip(
                bankSummaries = bankSummaries,
                selectedBankId = fromBankId,
                onSelectBank = { bank ->
                    fromBankId = if (fromBankId == bank.id) null else bank.id
                    err = null
                },
                onAddNewBank = onAddNewBank
            )

            Text(strings.toAccountDest, style = MaterialTheme.typography.labelMedium)
            BankSelectorStrip(
                bankSummaries = bankSummaries,
                selectedBankId = toBankId,
                onSelectBank = { bank ->
                    toBankId = if (toBankId == bank.id) null else bank.id
                    err = null
                },
                onAddNewBank = onAddNewBank
            )

            OutlinedTextField(
                value = amountText,
                onValueChange = { amountText = it; err = null },
                label = { Text("${strings.transferAmountLabel} (${DateUtils.currencySymbol})") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text(strings.noteOptional) },
                maxLines = 3,
                modifier = Modifier.fillMaxWidth()
            )

            DatePickerField(epochDay = epochDay, onDateSelected = { epochDay = it }, label = strings.transferDate)

            if (err != null) {
                Text(err!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
        },
        buttons = {
            TextButton(onClick = onDismiss) { Text(strings.cancelLabel) }
            Spacer(modifier = Modifier.width(8.dp))
            com.example.ui.components.InstantActionButton(
                onClick = {
                    val amt = amountText.toDoubleOrNull()
                    val fromBank = bankSummaries.firstOrNull { it.bank.id == fromBankId }?.bank
                    val toBank = bankSummaries.firstOrNull { it.bank.id == toBankId }?.bank
                    when {
                        fromBank == null -> err = "Please select a source account."
                        toBank == null -> err = "Please select a destination account."
                        fromBank.id == toBank.id -> err = "Source and destination accounts must be different."
                        amt == null || !amt.isFinite() || amt <= 0.0 -> err = "Enter a valid positive amount."
                        amt > 1_000_000_000.0 -> err = "Amount cannot exceed 1,000,000,000."
                        else -> onSave(fromBank, toBank, amt, note, epochDay)
                    }
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                cornerRadiusDp = 999.dp,
            ) { Text(strings.updateLabel) }
        }
    )
}
