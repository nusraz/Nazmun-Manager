package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.BajarLog
import com.example.model.FinanceTransaction
import com.example.model.MealLog
import com.example.model.ReportCategoryFilter
import com.example.model.ReportPeriodMode
import com.example.model.TransactionType
import com.example.model.TransferLog
import com.example.ui.components.AutoFitAmountText
import com.example.ui.components.CategoryDetailsBottomSheet
import com.example.ui.components.DatePickerField
import com.example.ui.components.DateRangeSelectorSection
import com.example.ui.components.EmptyStatementCard
import com.example.ui.components.FastText
import com.example.ui.components.InstantPressIndication
import com.example.ui.components.InstantSegmentedBar
import com.example.ui.components.MonthSelectorBar
import com.example.ui.components.OutflowCategoryCard
import com.example.ui.components.PdfStatementActionsCard
import com.example.ui.components.StatementLedgerRowCard
import com.example.ui.components.StatementMealRowCard
import com.example.ui.components.StatementTransferRowCard
import com.example.ui.components.fastBgRect
import com.example.ui.components.fastCardSurface
import com.example.ui.components.rememberFastCardMetrics
import com.example.ui.components.rememberSilkyFlingBehavior
import com.example.ui.components.rememberSmoothScrollConnection
import com.example.ui.theme.BajarAmber
import com.example.ui.theme.ExpenseCoral
import com.example.ui.theme.IncomeGreen
import com.example.ui.theme.MealTeal
import com.example.ui.theme.MonoTitleSmallBold
import com.example.ui.theme.adaptiveBajarColor
import com.example.ui.theme.adaptiveExpenseColor
import com.example.ui.theme.adaptiveIncomeColor
import com.example.ui.theme.adaptiveMealColor
import com.example.util.CategoryBreakdownItem
import com.example.util.DateUtils
import com.example.util.FinancialStatementData
import com.example.util.LocalAppLanguage
import com.example.util.LocalIsDarkTheme
import com.example.util.PdfStatementGenerator
import com.example.util.ReportExporter
import com.example.util.StatementBuilder
import com.example.util.rememberAppStrings
import com.example.viewmodel.LedgerDataBundle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Immutable
private data class ComputedReportState(
    val filteredTx: List<FinanceTransaction>,
    val filteredBajar: List<BajarLog>,
    val filteredMeals: List<MealLog>,
    val filteredTransfers: List<TransferLog>,
    val statement: FinancialStatementData,
)

private fun computeReportState(
    bundle: LedgerDataBundle,
    mode: ReportPeriodMode,
    categoryFilter: ReportCategoryFilter,
    periodTitle: String,
    userName: String?,
    selectedEpochDay: Long,
    selectedYearMonth: String,
    selectedYear: Long,
    effectiveStart: Long,
    effectiveEnd: Long,
): ComputedReportState {
    val filteredTx = bundle.transactions.filter { tx ->
        when (mode) {
            ReportPeriodMode.DAY -> tx.dateEpochDay == selectedEpochDay
            ReportPeriodMode.MONTH -> tx.yearMonth.ifBlank { DateUtils.epochDayToYearMonth(tx.dateEpochDay) } == selectedYearMonth
            ReportPeriodMode.YEAR -> (if (tx.year > 0L) tx.year else DateUtils.epochDayToYear(tx.dateEpochDay)) == selectedYear
            ReportPeriodMode.RANGE -> tx.dateEpochDay in effectiveStart..effectiveEnd
        }
    }
    val filteredBajar = bundle.bajar.filter { b ->
        when (mode) {
            ReportPeriodMode.DAY -> b.dateEpochDay == selectedEpochDay
            ReportPeriodMode.MONTH -> b.yearMonth.ifBlank { DateUtils.epochDayToYearMonth(b.dateEpochDay) } == selectedYearMonth
            ReportPeriodMode.YEAR -> (if (b.year > 0L) b.year else DateUtils.epochDayToYear(b.dateEpochDay)) == selectedYear
            ReportPeriodMode.RANGE -> b.dateEpochDay in effectiveStart..effectiveEnd
        }
    }
    val filteredMeals = bundle.meals.filter { m ->
        when (mode) {
            ReportPeriodMode.DAY -> m.dateEpochDay == selectedEpochDay
            ReportPeriodMode.MONTH -> m.yearMonth.ifBlank { DateUtils.epochDayToYearMonth(m.dateEpochDay) } == selectedYearMonth
            ReportPeriodMode.YEAR -> (if (m.year > 0L) m.year else DateUtils.epochDayToYear(m.dateEpochDay)) == selectedYear
            ReportPeriodMode.RANGE -> m.dateEpochDay in effectiveStart..effectiveEnd
        }
    }
    val filteredTransfers = bundle.transfers.filter { tr ->
        when (mode) {
            ReportPeriodMode.DAY -> tr.dateEpochDay == selectedEpochDay
            ReportPeriodMode.MONTH -> tr.yearMonth.ifBlank { DateUtils.epochDayToYearMonth(tr.dateEpochDay) } == selectedYearMonth
            ReportPeriodMode.YEAR -> (if (tr.year > 0L) tr.year else DateUtils.epochDayToYear(tr.dateEpochDay)) == selectedYear
            ReportPeriodMode.RANGE -> tr.dateEpochDay in effectiveStart..effectiveEnd
        }
    }
    val periodStartEpochDay = when (mode) {
        ReportPeriodMode.DAY -> selectedEpochDay
        ReportPeriodMode.MONTH -> DateUtils.yearMonthStartEpochDay(selectedYearMonth)
        ReportPeriodMode.YEAR -> DateUtils.calendarToEpochDay(selectedYear.toInt(), 0, 1)
        ReportPeriodMode.RANGE -> effectiveStart
    }
    val statement = StatementBuilder.build(
        periodMode = mode,
        periodTitle = periodTitle,
        accountHolder = userName,
        transactions = filteredTx,
        bajar = filteredBajar,
        meals = filteredMeals,
        transfers = filteredTransfers,
        bankSummaries = bundle.bankSummaries,
        categoryFilter = categoryFilter,
        periodStartEpochDay = periodStartEpochDay,
        allTransactions = bundle.transactions,
        allBajar = bundle.bajar,
        allTransfers = bundle.transfers
    )
    return ComputedReportState(
        filteredTx = filteredTx,
        filteredBajar = filteredBajar,
        filteredMeals = filteredMeals,
        filteredTransfers = filteredTransfers,
        statement = statement
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportsScreen(
    bundle: LedgerDataBundle,
    selectedEpochDay: Long,
    selectedYearMonth: String,
    selectedYear: Long,
    rangeStartEpochDay: Long,
    rangeEndEpochDay: Long,
    userName: String?,
    isRefreshing: Boolean = false,
    onRefresh: () -> Unit = {},
    onSelectEpochDay: (Long) -> Unit,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onShiftYear: (Int) -> Unit,
    onSelectRangeStart: (Long) -> Unit,
    onSelectRangeEnd: (Long) -> Unit,
    onApplyPresetRange: (Long, Long) -> Unit,
    onOpenSheetsDialog: () -> Unit,
    onShowMessage: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val currentLanguage = LocalAppLanguage.current
    val isDark = LocalIsDarkTheme.current
    val strings = rememberAppStrings()
    var mode by remember { mutableStateOf(ReportPeriodMode.MONTH) }
    var categoryFilter by remember { mutableStateOf(ReportCategoryFilter.ALL) }
    var isGeneratingPdf by remember { mutableStateOf(false) }
    var previewPdfFile by remember { mutableStateOf<File?>(null) }
    var selectedCategory by remember { mutableStateOf<CategoryBreakdownItem?>(null) }

    val effectiveStart = minOf(rangeStartEpochDay, rangeEndEpochDay)
    val effectiveEnd = maxOf(rangeStartEpochDay, rangeEndEpochDay)

    val periodTitle = when (mode) {
        ReportPeriodMode.DAY -> DateUtils.epochDayToDisplayDate(selectedEpochDay)
        ReportPeriodMode.MONTH -> DateUtils.yearMonthToDisplay(selectedYearMonth)
        ReportPeriodMode.YEAR -> "${strings.modeYear} $selectedYear"
        ReportPeriodMode.RANGE -> if (effectiveStart == effectiveEnd) {
            DateUtils.epochDayToDisplayDate(effectiveStart)
        } else {
            "${DateUtils.epochDayToDisplayDate(effectiveStart)} - ${DateUtils.epochDayToDisplayDate(effectiveEnd)}"
        }
    }

    val baseReport = remember(
        bundle,
        mode,
        periodTitle,
        userName,
        selectedEpochDay,
        selectedYearMonth,
        selectedYear,
        effectiveStart,
        effectiveEnd,
        currentLanguage
    ) {
        computeReportState(
            bundle = bundle,
            mode = mode,
            categoryFilter = ReportCategoryFilter.ALL,
            periodTitle = periodTitle,
            userName = userName,
            selectedEpochDay = selectedEpochDay,
            selectedYearMonth = selectedYearMonth,
            selectedYear = selectedYear,
            effectiveStart = effectiveStart,
            effectiveEnd = effectiveEnd
        )
    }
    val filteredTx = baseReport.filteredTx
    val filteredBajar = baseReport.filteredBajar
    val filteredMeals = baseReport.filteredMeals
    val filteredTransfers = baseReport.filteredTransfers
    val statement = remember(baseReport, categoryFilter, currentLanguage) {
        StatementBuilder.applyCategoryFilter(baseReport.statement, categoryFilter)
    }
    var cachedPdfForStatement by remember { mutableStateOf<Pair<FinancialStatementData, File>?>(null) }

    var showAllOutflowCategories by remember(mode, categoryFilter, periodTitle) { mutableStateOf(false) }
    var showAllInflowCategories by remember(mode, categoryFilter, periodTitle) { mutableStateOf(false) }
    var showAllStatementEntries by remember(mode, categoryFilter, periodTitle) { mutableStateOf(false) }
    var showAllMealEntries by remember(mode, categoryFilter, periodTitle) { mutableStateOf(false) }
    var showAllLoanEntries by remember(mode, categoryFilter, periodTitle) { mutableStateOf(false) }
    var showAllTransferEntries by remember(mode, categoryFilter, periodTitle) { mutableStateOf(false) }
    val visibleOutflowCategories = remember(statement.categoryBreakdowns, showAllOutflowCategories) {
        if (showAllOutflowCategories) statement.categoryBreakdowns else statement.categoryBreakdowns.take(3)
    }
    val visibleInflowCategories = remember(statement.incomeCategoryBreakdowns, showAllInflowCategories) {
        if (showAllInflowCategories) statement.incomeCategoryBreakdowns else statement.incomeCategoryBreakdowns.take(3)
    }
    val visibleLedgerRows = remember(statement.ledgerRows, showAllStatementEntries) {
        if (showAllStatementEntries) statement.ledgerRows else statement.ledgerRows.take(3)
    }
    val visibleMeals = remember(statement.mealRows, showAllMealEntries) {
        if (showAllMealEntries) statement.mealRows else statement.mealRows.take(3)
    }
    val visibleLoanRows = remember(statement.loanRows, showAllLoanEntries) {
        if (showAllLoanEntries) statement.loanRows else statement.loanRows.take(3)
    }
    val visibleTransferRows = remember(statement.transferRows, showAllTransferEntries) {
        if (showAllTransferEntries) statement.transferRows else statement.transferRows.take(3)
    }
    val listState = rememberLazyListState()
    val smoothScroll = rememberSmoothScrollConnection(listState)
    val silkyFling = rememberSilkyFlingBehavior(smoothScroll)

    val savePdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            isGeneratingPdf = true
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    val cached = cachedPdfForStatement
                        ?.takeIf { it.first == statement && it.second.exists() }
                        ?.second
                        ?: previewPdfFile?.takeIf { cachedPdfForStatement?.first == statement && it.exists() }
                    context.contentResolver.openOutputStream(uri)?.use { stream ->
                        if (cached != null) {
                            cached.inputStream().use { input -> input.copyTo(stream) }
                        } else {
                            PdfStatementGenerator.writePdfToStream(statement, stream)
                        }
                    } ?: error("Could not open destination file")
                }
            }
            isGeneratingPdf = false
            result.onSuccess {
                onShowMessage("PDF statement saved to device")
            }.onFailure { err ->
                onShowMessage(err.localizedMessage ?: "Failed to save PDF statement")
            }
        }
    }

    val surfaceColor = MaterialTheme.colorScheme.surface
    val borderColor = MaterialTheme.colorScheme.outlineVariant
    val titleColor = MaterialTheme.colorScheme.onSurface
    val mutedColor = MaterialTheme.colorScheme.onSurfaceVariant
    val primaryColor = MaterialTheme.colorScheme.primary
    val primarySoftBg = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
    val primarySoftBorder = primaryColor.copy(alpha = 0.25f)
    val countPillBg = MaterialTheme.colorScheme.surfaceVariant
    val incomeColor = adaptiveIncomeColor(isDark)
    val expenseColor = adaptiveExpenseColor(isDark)
    val bajarColor = adaptiveBajarColor(isDark)
    val mealColor = adaptiveMealColor(isDark)
    val cardMetrics = rememberFastCardMetrics()

    Box(modifier = Modifier.fillMaxSize()) {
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
            item(key = "header", contentType = "header") {
                Column {
                    FastText(strings.reportsTitle, MaterialTheme.typography.headlineMedium, titleColor)
                    FastText(
                        text = strings.reportsSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = mutedColor
                    )
                }
            }

            item(key = "mode_selector", contentType = "mode_selector") {
                InstantSegmentedBar(
                    options = ReportPeriodMode.entries,
                    selected = mode,
                    labelProvider = {
                        when (it) {
                            ReportPeriodMode.DAY -> strings.modeDay
                            ReportPeriodMode.MONTH -> strings.modeMonth
                            ReportPeriodMode.YEAR -> strings.modeYear
                            ReportPeriodMode.RANGE -> strings.modeRange
                        }
                    },
                    onSelect = { mode = it },
                    testTagProvider = { "report_mode_${it.name.lowercase()}" }
                )
            }

            item(key = "period_selector", contentType = "period_selector") {
                when (mode) {
                    ReportPeriodMode.DAY -> DatePickerField(
                        epochDay = selectedEpochDay,
                        onDateSelected = onSelectEpochDay,
                        label = "Statement Date"
                    )
                    ReportPeriodMode.MONTH -> MonthSelectorBar(
                        yearMonth = selectedYearMonth,
                        onPrevMonth = onPrevMonth,
                        onNextMonth = onNextMonth,
                        modifier = Modifier.fillMaxWidth()
                    )
                    ReportPeriodMode.YEAR -> Surface(
                        color = surfaceColor,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, borderColor),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            IconButton(onClick = { onShiftYear(-1) }) {
                                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Previous year")
                            }
                            Text(
                                text = selectedYear.toString(),
                                style = MaterialTheme.typography.titleMedium
                            )
                            IconButton(onClick = { onShiftYear(1) }) {
                                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Next year")
                            }
                        }
                    }
                    ReportPeriodMode.RANGE -> DateRangeSelectorSection(
                        startEpochDay = effectiveStart,
                        endEpochDay = effectiveEnd,
                        onSelectStart = onSelectRangeStart,
                        onSelectEnd = onSelectRangeEnd,
                        onApplyPreset = onApplyPresetRange
                    )
                }
            }

            // Professional PDF Statement Card
            item(key = "pdf_actions", contentType = "pdf_actions") {
                PdfStatementActionsCard(
                    statement = statement,
                    selectedCategory = categoryFilter,
                    onSelectCategory = { categoryFilter = it },
                    isGenerating = isGeneratingPdf,
                    onPreviewPdf = {
                        val existing = cachedPdfForStatement
                            ?.takeIf { it.first == statement && it.second.exists() }
                            ?.second
                        if (existing != null) {
                            previewPdfFile = existing
                        } else {
                            scope.launch {
                                isGeneratingPdf = true
                                val fileRes = runCatching {
                                    withContext(Dispatchers.IO) {
                                        PdfStatementGenerator.generateCachedPdf(context, statement)
                                    }
                                }
                                isGeneratingPdf = false
                                fileRes.onSuccess { file ->
                                    cachedPdfForStatement = statement to file
                                    previewPdfFile = file
                                }.onFailure { err ->
                                    onShowMessage(err.localizedMessage ?: "Failed to generate PDF")
                                }
                            }
                        }
                    },
                    onSharePdf = {
                        val existing = cachedPdfForStatement
                            ?.takeIf { it.first == statement && it.second.exists() }
                            ?.second
                        if (existing != null) {
                            PdfStatementGenerator.sharePdf(context, existing, periodTitle)
                        } else {
                            scope.launch {
                                isGeneratingPdf = true
                                val fileRes = runCatching {
                                    withContext(Dispatchers.IO) {
                                        PdfStatementGenerator.generateCachedPdf(context, statement)
                                    }
                                }
                                isGeneratingPdf = false
                                fileRes.onSuccess { file ->
                                    cachedPdfForStatement = statement to file
                                    PdfStatementGenerator.sharePdf(context, file, periodTitle)
                                }.onFailure { err ->
                                    onShowMessage(err.localizedMessage ?: "Failed to share PDF")
                                }
                            }
                        }
                    }
                )
            }

            val includeEntries = categoryFilter != ReportCategoryFilter.MEALS &&
                categoryFilter != ReportCategoryFilter.LOAN &&
                categoryFilter != ReportCategoryFilter.INTER_TRANSFER
            val includeCashflowComparison = categoryFilter == ReportCategoryFilter.ALL || categoryFilter == ReportCategoryFilter.ENTRIES
            val includeExpenses = categoryFilter == ReportCategoryFilter.ALL ||
                categoryFilter == ReportCategoryFilter.ENTRIES ||
                categoryFilter == ReportCategoryFilter.KHOROCH
            val includeIncomeCategories = categoryFilter == ReportCategoryFilter.ALL ||
                categoryFilter == ReportCategoryFilter.ENTRIES ||
                categoryFilter == ReportCategoryFilter.INCOME
            val includeMeals = categoryFilter == ReportCategoryFilter.ALL || categoryFilter == ReportCategoryFilter.MEALS
            val includeLoanStatement = categoryFilter == ReportCategoryFilter.ALL || categoryFilter == ReportCategoryFilter.LOAN
            val includeTransferStatement = categoryFilter == ReportCategoryFilter.ALL || categoryFilter == ReportCategoryFilter.INTER_TRANSFER

            // Visual Bar Chart Card (shown when full entries are included)
            if (includeCashflowComparison) {
                item(key = "cashflow_chart", contentType = "chart") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .fastCardSurface(surfaceColor, borderColor, cardMetrics.corner22, cardMetrics.stroke1)
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        FastText(
                            text = "${strings.cashflowVisual} — $periodTitle",
                            style = MaterialTheme.typography.titleMedium,
                            color = titleColor
                        )

                        ReportComparisonChart(
                            income = statement.totalIncome,
                            generalExpense = statement.totalGeneralExpense,
                            bajarExpense = statement.totalBajarExpense,
                            incomeBarColor = incomeColor,
                            expenseBarColor = expenseColor,
                            bajarBarColor = bajarColor,
                            gridColor = borderColor,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(140.dp)
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            ChartLegendDot(strings.filterIncome, incomeColor, titleColor, cardMetrics.corner6)
                            ChartLegendDot(strings.filterExpenses, expenseColor, titleColor, cardMetrics.corner6)
                            ChartLegendDot(strings.filterBajar, bajarColor, titleColor, cardMetrics.corner6)
                        }
                    }
                }
            }

            // Numeric Ledger / Meal Summary Card
            item(key = "summary_card", contentType = "summary") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fastCardSurface(surfaceColor, borderColor, cardMetrics.corner22, cardMetrics.stroke1)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FastText(
                        text = when (categoryFilter) {
                            ReportCategoryFilter.ALL -> strings.statementSummary
                            ReportCategoryFilter.ENTRIES -> strings.statementSummary
                            ReportCategoryFilter.INCOME -> strings.incomeEntries
                            ReportCategoryFilter.KHOROCH -> strings.expensesEntries
                            ReportCategoryFilter.LOAN -> strings.loanStatement
                            ReportCategoryFilter.MEALS -> strings.mealStatement
                            ReportCategoryFilter.INTER_TRANSFER -> strings.interTransferStatement
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = titleColor
                    )
                    when (categoryFilter) {
                        ReportCategoryFilter.ALL,
                        ReportCategoryFilter.ENTRIES -> {
                            ReportMetricLine(strings.totalIncome, statement.formattedIncome, incomeColor, mutedColor)
                            ReportMetricLine(strings.generalExpenses, statement.formattedGeneralExpense, expenseColor, mutedColor)
                            ReportMetricLine(strings.bajarExpenses, statement.formattedBajarExpense, bajarColor, mutedColor)
                            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                            ReportMetricLine(strings.totalExpenses, DateUtils.formatMoney(statement.totalOutflow), expenseColor, mutedColor)
                            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                            ReportMetricLine(
                                strings.netSavingsBalance,
                                DateUtils.formatMoney(statement.totalBankBalance),
                                if (statement.totalBankBalance >= 0) incomeColor else expenseColor,
                                mutedColor
                            )
                            ReportMetricLine(
                                strings.interTransfer,
                                statement.formattedTotalTransfers,
                                primaryColor,
                                mutedColor
                            )
                            if (statement.periodMode == ReportPeriodMode.RANGE) {
                                ReportMetricLine(
                                    strings.availableLoanRange,
                                    statement.formattedRangeAvailableLoanAmount,
                                    if (statement.rangeAvailableLoanAmount >= 0) primaryColor else expenseColor,
                                    mutedColor
                                )
                                if (statement.loanIncome != 0.0 || statement.loanExpense != 0.0) {
                                    FastText(
                                        text = "+${DateUtils.formatMoney(statement.loanIncome)}  −  ${DateUtils.formatMoney(statement.loanExpense)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = mutedColor
                                    )
                                }
                            }
                            ReportMetricLine(
                                strings.availableLoanAmount,
                                statement.formattedAvailableLoanAmount,
                                if (statement.availableLoanAmount >= 0) primaryColor else expenseColor,
                                mutedColor
                            )
                            if (statement.allTimeLoanIncome != 0.0 || statement.allTimeLoanExpense != 0.0) {
                                FastText(
                                    text = "+${DateUtils.formatMoney(statement.allTimeLoanIncome)}  −  ${DateUtils.formatMoney(statement.allTimeLoanExpense)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = mutedColor
                                )
                            }
                        }
                        ReportCategoryFilter.INCOME -> {
                            ReportMetricLine(strings.totalIncome, statement.formattedIncome, incomeColor, mutedColor)
                            ReportMetricLine(strings.incomeEntries, "${statement.ledgerRows.size} items", titleColor, mutedColor)
                            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                            ReportMetricLine(
                                strings.netSavingsBalance,
                                DateUtils.formatMoney(statement.totalBankBalance),
                                primaryColor,
                                mutedColor
                            )
                        }
                        ReportCategoryFilter.KHOROCH -> {
                            ReportMetricLine(strings.generalExpenses, statement.formattedGeneralExpense, expenseColor, mutedColor)
                            ReportMetricLine(strings.bajarExpenses, statement.formattedBajarExpense, bajarColor, mutedColor)
                            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                            ReportMetricLine(
                                strings.expensesEntries,
                                DateUtils.formatMoney(statement.totalOutflow),
                                expenseColor,
                                mutedColor
                            )
                            if (statement.periodMode == ReportPeriodMode.RANGE &&
                                (statement.loanIncome != 0.0 || statement.loanExpense != 0.0)
                            ) {
                                ReportMetricLine(
                                    strings.availableLoanRange,
                                    statement.formattedRangeAvailableLoanAmount,
                                    if (statement.rangeAvailableLoanAmount >= 0) primaryColor else expenseColor,
                                    mutedColor
                                )
                                FastText(
                                    text = "+${DateUtils.formatMoney(statement.loanIncome)}  −  ${DateUtils.formatMoney(statement.loanExpense)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = mutedColor
                                )
                            }
                            if (statement.allTimeLoanIncome != 0.0 || statement.allTimeLoanExpense != 0.0) {
                                ReportMetricLine(
                                    strings.availableLoanAmount,
                                    statement.formattedAvailableLoanAmount,
                                    if (statement.availableLoanAmount >= 0) primaryColor else expenseColor,
                                    mutedColor
                                )
                                FastText(
                                    text = "+${DateUtils.formatMoney(statement.allTimeLoanIncome)}  −  ${DateUtils.formatMoney(statement.allTimeLoanExpense)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = mutedColor
                                )
                            }
                        }
                        ReportCategoryFilter.LOAN -> {
                            ReportMetricLine("Loan ${strings.filterIncome}", statement.formattedIncome, incomeColor, mutedColor)
                            ReportMetricLine("Loan ${strings.filterExpenses}", statement.formattedGeneralExpense, expenseColor, mutedColor)
                            if (statement.allTimeLoanIncome != statement.totalIncome ||
                                statement.allTimeLoanExpense != statement.totalGeneralExpense
                            ) {
                                ReportMetricLine(
                                    "All-Months Loan ${strings.filterIncome}",
                                    DateUtils.formatMoney(statement.allTimeLoanIncome),
                                    incomeColor,
                                    mutedColor
                                )
                                ReportMetricLine(
                                    "All-Months Loan ${strings.filterExpenses}",
                                    DateUtils.formatMoney(statement.allTimeLoanExpense),
                                    expenseColor,
                                    mutedColor
                                )
                            }
                            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                            if (statement.periodMode == ReportPeriodMode.RANGE) {
                                ReportMetricLine(
                                    strings.availableLoanRange,
                                    statement.formattedRangeAvailableLoanAmount,
                                    if (statement.rangeAvailableLoanAmount >= 0) primaryColor else expenseColor,
                                    mutedColor
                                )
                                if (statement.loanIncome != 0.0 || statement.loanExpense != 0.0) {
                                    FastText(
                                        text = "+${DateUtils.formatMoney(statement.loanIncome)}  −  ${DateUtils.formatMoney(statement.loanExpense)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = mutedColor
                                    )
                                }
                            }
                            ReportMetricLine(
                                strings.availableLoanAmount,
                                statement.formattedAvailableLoanAmount,
                                if (statement.availableLoanAmount >= 0) primaryColor else expenseColor,
                                mutedColor
                            )
                            if (statement.allTimeLoanIncome != 0.0 || statement.allTimeLoanExpense != 0.0) {
                                FastText(
                                    text = "+${DateUtils.formatMoney(statement.allTimeLoanIncome)}  −  ${DateUtils.formatMoney(statement.allTimeLoanExpense)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = mutedColor
                                )
                            }
                        }
                        ReportCategoryFilter.MEALS -> {
                            ReportMetricLine(strings.bajarExpenses, statement.formattedBajarExpense, bajarColor, mutedColor)
                        }
                        ReportCategoryFilter.INTER_TRANSFER -> {
                            ReportMetricLine(strings.interTransfer, statement.formattedTotalTransfers, primaryColor, mutedColor)
                            ReportMetricLine(strings.filterTransfers, "${statement.transferRows.size} items", titleColor, mutedColor)
                            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                            ReportMetricLine(
                                strings.netSavingsBalance,
                                DateUtils.formatMoney(statement.totalBankBalance),
                                primaryColor,
                                mutedColor
                            )
                            FastText(
                                text = strings.interTransferDesc,
                                style = MaterialTheme.typography.bodySmall,
                                color = mutedColor
                            )
                        }
                    }
                    if (includeMeals) {
                        if (includeEntries) {
                            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                        }
                        ReportMetricLine(strings.totalMeals, statement.formattedTotalMeals, mealColor, mutedColor)
                        ReportMetricLine(strings.mealDaysLabel, statement.formattedMealDays, mealColor, mutedColor)
                        ReportMetricLine(strings.calculatedMealRate, statement.formattedMealRate, mealColor, mutedColor)
                    }
                }
            }

            // Outflow by Category (top 3 + View More)
            if (includeExpenses && statement.categoryBreakdowns.isNotEmpty()) {
                item(key = "cat_header", contentType = "section_header") {
                    ReportSectionHeader(
                        title = strings.outflowByCategory,
                        countLabel = "${statement.categoryBreakdowns.size}",
                        titleColor = titleColor,
                        pillBg = countPillBg,
                        pillTextColor = mutedColor,
                        cornerRadius = cardMetrics.corner8
                    )
                }
                items(
                    items = visibleOutflowCategories,
                    key = { "cat_${it.category}" },
                    contentType = { "outflow_category" }
                ) { item ->
                    OutflowCategoryCard(
                        item = item,
                        metrics = cardMetrics,
                        onClick = { selectedCategory = item }
                    )
                }
                if (statement.categoryBreakdowns.size > 3) {
                    item(key = "outflow_cat_toggle", contentType = "toggle_button") {
                        val remaining = statement.categoryBreakdowns.size - 3
                        ReportViewMoreButton(
                            expanded = showAllOutflowCategories,
                            remainingCount = remaining,
                            viewMoreLabel = strings.viewMore,
                            showLessLabel = strings.showLess,
                            bg = primarySoftBg,
                            border = primarySoftBorder,
                            tint = primaryColor,
                            cornerRadius = cardMetrics.corner14,
                            stroke = cardMetrics.stroke1,
                            tag = if (showAllOutflowCategories) "outflow_categories_show_less_button" else "outflow_categories_view_more_button",
                            onClick = { showAllOutflowCategories = !showAllOutflowCategories }
                        )
                    }
                }
            }

            // Inflow by Category directly below Outflow by Category (top 3 + View More)
            if (includeIncomeCategories && statement.incomeCategoryBreakdowns.isNotEmpty()) {
                item(key = "inflow_cat_header", contentType = "section_header") {
                    ReportSectionHeader(
                        title = strings.inflowByCategory,
                        countLabel = "${statement.incomeCategoryBreakdowns.size}",
                        titleColor = titleColor,
                        pillBg = countPillBg,
                        pillTextColor = mutedColor,
                        cornerRadius = cardMetrics.corner8
                    )
                }
                items(
                    items = visibleInflowCategories,
                    key = { "inflow_cat_${it.category}" },
                    contentType = { "inflow_category" }
                ) { item ->
                    OutflowCategoryCard(
                        item = item,
                        metrics = cardMetrics,
                        onClick = { selectedCategory = item }
                    )
                }
                if (statement.incomeCategoryBreakdowns.size > 3) {
                    item(key = "inflow_cat_toggle", contentType = "toggle_button") {
                        val remaining = statement.incomeCategoryBreakdowns.size - 3
                        ReportViewMoreButton(
                            expanded = showAllInflowCategories,
                            remainingCount = remaining,
                            viewMoreLabel = strings.viewMore,
                            showLessLabel = strings.showLess,
                            bg = primarySoftBg,
                            border = primarySoftBorder,
                            tint = primaryColor,
                            cornerRadius = cardMetrics.corner14,
                            stroke = cardMetrics.stroke1,
                            tag = if (showAllInflowCategories) "inflow_categories_show_less_button" else "inflow_categories_view_more_button",
                            onClick = { showAllInflowCategories = !showAllInflowCategories }
                        )
                    }
                }
            }

            // Statement Ledger Entries Preview
            if (includeEntries) {
                item(key = "entries_header", contentType = "section_header") {
                    ReportSectionHeader(
                        title = when (categoryFilter) {
                            ReportCategoryFilter.INCOME -> strings.incomeEntries
                            ReportCategoryFilter.KHOROCH -> strings.expensesEntries
                            else -> strings.statementEntries
                        },
                        countLabel = "${statement.ledgerRows.size} items",
                        titleColor = titleColor,
                        pillBg = countPillBg,
                        pillTextColor = mutedColor,
                        cornerRadius = cardMetrics.corner8
                    )
                }

                if (statement.ledgerRows.isEmpty()) {
                    item(key = "empty_ledger", contentType = "empty") {
                        EmptyStatementCard(periodTitle = periodTitle)
                    }
                } else {
                    items(
                        items = visibleLedgerRows,
                        key = { it.id },
                        contentType = { "ledger_row" }
                    ) { row ->
                        StatementLedgerRowCard(row = row, metrics = cardMetrics)
                    }
                    if (statement.ledgerRows.size > 3) {
                        item(key = "ledger_toggle", contentType = "toggle_button") {
                            ReportViewMoreButton(
                                expanded = showAllStatementEntries,
                                remainingCount = statement.ledgerRows.size - 3,
                                viewMoreLabel = strings.viewMore,
                                showLessLabel = strings.showLess,
                                bg = primarySoftBg,
                                border = primarySoftBorder,
                                tint = primaryColor,
                                cornerRadius = cardMetrics.corner14,
                                stroke = cardMetrics.stroke1,
                                tag = if (showAllStatementEntries) "statement_entries_show_less_button" else "statement_entries_view_more_button",
                                onClick = { showAllStatementEntries = !showAllStatementEntries }
                            )
                        }
                    }
                }
            }

            // Meal Entries in Statement
            if (includeMeals && (statement.meals.isNotEmpty() || categoryFilter == ReportCategoryFilter.MEALS)) {
                item(key = "meals_header", contentType = "section_header") {
                    ReportSectionHeader(
                        title = strings.mealStatement,
                        countLabel = "${statement.meals.size}",
                        titleColor = titleColor,
                        pillBg = countPillBg,
                        pillTextColor = mutedColor,
                        cornerRadius = cardMetrics.corner8
                    )
                }
                if (statement.meals.isEmpty()) {
                    item(key = "empty_meals", contentType = "empty") {
                        EmptyStatementCard(periodTitle = periodTitle)
                    }
                } else {
                    items(
                        items = visibleMeals,
                        key = { it.id },
                        contentType = { "meal_row" }
                    ) { meal ->
                        StatementMealRowCard(meal = meal, metrics = cardMetrics)
                    }
                    if (statement.meals.size > 3) {
                        item(key = "meals_toggle", contentType = "toggle_button") {
                            ReportViewMoreButton(
                                expanded = showAllMealEntries,
                                remainingCount = statement.meals.size - 3,
                                viewMoreLabel = strings.viewMore,
                                showLessLabel = strings.showLess,
                                bg = primarySoftBg,
                                border = primarySoftBorder,
                                tint = primaryColor,
                                cornerRadius = cardMetrics.corner14,
                                stroke = cardMetrics.stroke1,
                                tag = if (showAllMealEntries) "meal_statement_show_less_button" else "meal_statement_view_more_button",
                                onClick = { showAllMealEntries = !showAllMealEntries }
                            )
                        }
                    }
                }
            }

            // Loan Statement Section (below Meal Statement)
            if (includeLoanStatement) {
                item(key = "loan_header", contentType = "section_header") {
                    ReportSectionHeader(
                        title = strings.loanStatement,
                        countLabel = "${statement.loanRows.size} items",
                        titleColor = titleColor,
                        pillBg = countPillBg,
                        pillTextColor = mutedColor,
                        cornerRadius = cardMetrics.corner8
                    )
                }
                if (statement.loanRows.isEmpty()) {
                    item(key = "empty_loan", contentType = "empty") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            EmptyStatementCard(periodTitle = periodTitle)
                            if (statement.allTimeLoanIncome != 0.0 || statement.allTimeLoanExpense != 0.0) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .fastCardSurface(surfaceColor, borderColor, cardMetrics.corner16, cardMetrics.stroke1)
                                        .padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    ReportMetricLine(
                                        strings.availableLoanAmount,
                                        statement.formattedAvailableLoanAmount,
                                        if (statement.availableLoanAmount >= 0) primaryColor else expenseColor,
                                        mutedColor
                                    )
                                    FastText(
                                        text = "+${DateUtils.formatMoney(statement.allTimeLoanIncome)}  −  ${DateUtils.formatMoney(statement.allTimeLoanExpense)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = mutedColor
                                    )
                                }
                            }
                        }
                    }
                } else {
                    items(
                        items = visibleLoanRows,
                        key = { "loan_${it.id}" },
                        contentType = { "loan_row" }
                    ) { row ->
                        StatementLedgerRowCard(row = row, metrics = cardMetrics)
                    }
                    if (statement.loanRows.size > 3) {
                        item(key = "loan_toggle", contentType = "toggle_button") {
                            ReportViewMoreButton(
                                expanded = showAllLoanEntries,
                                remainingCount = statement.loanRows.size - 3,
                                viewMoreLabel = strings.viewMore,
                                showLessLabel = strings.showLess,
                                bg = primarySoftBg,
                                border = primarySoftBorder,
                                tint = primaryColor,
                                cornerRadius = cardMetrics.corner14,
                                stroke = cardMetrics.stroke1,
                                tag = if (showAllLoanEntries) "loan_statement_show_less_button" else "loan_statement_view_more_button",
                                onClick = { showAllLoanEntries = !showAllLoanEntries }
                            )
                        }
                    }
                }
            }

            // Inter Transfer Statement Section (below Loan Statement, 3 items + View More)
            if (includeTransferStatement) {
                item(key = "transfer_header", contentType = "section_header") {
                    ReportSectionHeader(
                        title = strings.interTransferStatement,
                        countLabel = "${statement.transferRows.size} items",
                        titleColor = titleColor,
                        pillBg = countPillBg,
                        pillTextColor = mutedColor,
                        cornerRadius = cardMetrics.corner8
                    )
                }
                if (statement.transferRows.isEmpty()) {
                    item(key = "empty_transfer", contentType = "empty") {
                        EmptyStatementCard(periodTitle = periodTitle)
                    }
                } else {
                    items(
                        items = visibleTransferRows,
                        key = { "transfer_${it.id}" },
                        contentType = { "transfer_row" }
                    ) { row ->
                        StatementTransferRowCard(transfer = row, metrics = cardMetrics)
                    }
                    if (statement.transferRows.size > 3) {
                        item(key = "transfer_toggle", contentType = "toggle_button") {
                            ReportViewMoreButton(
                                expanded = showAllTransferEntries,
                                remainingCount = statement.transferRows.size - 3,
                                viewMoreLabel = strings.viewMore,
                                showLessLabel = strings.showLess,
                                bg = primarySoftBg,
                                border = primarySoftBorder,
                                tint = primaryColor,
                                cornerRadius = cardMetrics.corner14,
                                stroke = cardMetrics.stroke1,
                                tag = if (showAllTransferEntries) "transfer_statement_show_less_button" else "transfer_statement_view_more_button",
                                onClick = { showAllTransferEntries = !showAllTransferEntries }
                            )
                        }
                    }
                }
            }

            // Live Bank Balances Snapshot
            if (categoryFilter != ReportCategoryFilter.MEALS && statement.bankRows.isNotEmpty()) {
                item(key = "banks_header", contentType = "section_header") {
                    FastText(strings.currentBankBalances, MaterialTheme.typography.titleLarge, titleColor)
                }
                items(
                    items = statement.bankRows,
                    key = { it.id },
                    contentType = { "bank_balance" }
                ) { bankRow ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .fastCardSurface(surfaceColor, borderColor, cardMetrics.corner14, cardMetrics.stroke1)
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                            FastText(
                                text = bankRow.name,
                                style = MaterialTheme.typography.titleSmall,
                                color = titleColor
                            )
                            FastText(bankRow.accountType, MaterialTheme.typography.bodySmall, mutedColor)
                        }
                        AutoFitAmountText(
                            text = bankRow.formattedBalance,
                            style = MonoTitleSmallBold,
                            color = primaryColor,
                            modifier = Modifier.widthIn(max = 152.dp),
                            textAlign = TextAlign.End
                        )
                    }
                }
            }

            // Secondary Export & Google Sheets Backup
            item(key = "other_exports", contentType = "exports") {
                Column {
                    FastText(strings.otherExportsBackup, MaterialTheme.typography.titleLarge, titleColor)
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .fastCardSurface(surfaceColor, borderColor, cardMetrics.corner14, cardMetrics.stroke1)
                                .clickable(
                                    interactionSource = null,
                                    indication = InstantPressIndication,
                                    role = Role.Button,
                                    onClick = {
                                        val exportTx = when (categoryFilter) {
                                            ReportCategoryFilter.INCOME -> filteredTx.filter { TransactionType.isIncomeRaw(it.type) }
                                            ReportCategoryFilter.KHOROCH -> filteredTx.filter { !TransactionType.isIncomeRaw(it.type) }
                                            ReportCategoryFilter.LOAN -> filteredTx.filter { StatementBuilder.isLoanCategory(it.category) }
                                            ReportCategoryFilter.MEALS,
                                            ReportCategoryFilter.INTER_TRANSFER -> emptyList()
                                            else -> filteredTx
                                        }
                                        val exportBajar = when (categoryFilter) {
                                            ReportCategoryFilter.INCOME,
                                            ReportCategoryFilter.LOAN,
                                            ReportCategoryFilter.MEALS,
                                            ReportCategoryFilter.INTER_TRANSFER -> emptyList()
                                            else -> filteredBajar
                                        }
                                        val exportMeals = if (includeMeals) filteredMeals else emptyList()
                                        val exportTransfers = if (includeTransferStatement) filteredTransfers else emptyList()
                                        ReportExporter.exportCsvAndShare(
                                            context = context,
                                            periodTitle = periodTitle,
                                            transactions = exportTx,
                                            meals = exportMeals,
                                            bajar = exportBajar,
                                            bankSummaries = bundle.bankSummaries,
                                            transfers = exportTransfers
                                        )
                                    }
                                )
                                .testTag("export_csv_button")
                        ) {
                            Icon(Icons.Rounded.TableChart, contentDescription = null, tint = primaryColor, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            FastText(strings.exportCsv, MaterialTheme.typography.labelLarge, primaryColor)
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .fastCardSurface(surfaceColor, borderColor, cardMetrics.corner14, cardMetrics.stroke1)
                                .clickable(
                                    interactionSource = null,
                                    indication = InstantPressIndication,
                                    role = Role.Button,
                                    onClick = {
                                        val exportTx = when (categoryFilter) {
                                            ReportCategoryFilter.INCOME -> filteredTx.filter { TransactionType.isIncomeRaw(it.type) }
                                            ReportCategoryFilter.KHOROCH -> filteredTx.filter { !TransactionType.isIncomeRaw(it.type) }
                                            ReportCategoryFilter.LOAN -> filteredTx.filter { StatementBuilder.isLoanCategory(it.category) }
                                            ReportCategoryFilter.MEALS,
                                            ReportCategoryFilter.INTER_TRANSFER -> emptyList()
                                            else -> filteredTx
                                        }
                                        val exportBajar = when (categoryFilter) {
                                            ReportCategoryFilter.INCOME,
                                            ReportCategoryFilter.LOAN,
                                            ReportCategoryFilter.MEALS,
                                            ReportCategoryFilter.INTER_TRANSFER -> emptyList()
                                            else -> filteredBajar
                                        }
                                        val exportMeals = if (includeMeals) filteredMeals else emptyList()
                                        val exportTransfers = if (includeTransferStatement) filteredTransfers else emptyList()
                                        val summary = ReportExporter.buildTextSummary(
                                            periodTitle = periodTitle,
                                            income = statement.totalIncome,
                                            generalExpense = statement.totalGeneralExpense,
                                            bajarExpense = statement.totalBajarExpense,
                                            totalMeals = if (includeMeals) statement.totalMeals else 0.0,
                                            mealRate = if (includeMeals) statement.mealRate else 0.0,
                                            bankSummaries = bundle.bankSummaries,
                                            transactions = exportTx,
                                            meals = exportMeals,
                                            bajar = exportBajar,
                                            transfers = exportTransfers,
                                            availableLoanAmount = statement.availableLoanAmount,
                                            rangeAvailableLoanAmount = if (statement.periodMode == ReportPeriodMode.RANGE) statement.rangeAvailableLoanAmount else null
                                        )
                                        ReportExporter.shareTextReport(context, periodTitle, summary)
                                    }
                                )
                                .testTag("share_report_button")
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = null, tint = primaryColor, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            FastText(strings.shareText, MaterialTheme.typography.labelLarge, primaryColor)
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .fastCardSurface(surfaceColor, borderColor, cardMetrics.corner14, cardMetrics.stroke1)
                            .clickable(
                                interactionSource = null,
                                indication = InstantPressIndication,
                                role = Role.Button,
                                onClick = onOpenSheetsDialog
                            )
                            .testTag("reports_open_sheets_button")
                    ) {
                        Icon(Icons.Rounded.TableChart, contentDescription = null, tint = primaryColor, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        FastText(strings.googleSheetsBackupButton, MaterialTheme.typography.labelLarge, primaryColor)
                    }
                }
            }
        }
        }

        previewPdfFile?.let { file ->
            PdfPreviewScreen(
                pdfFile = file,
                periodTitle = periodTitle,
                isSaving = isGeneratingPdf,
                onDismiss = { previewPdfFile = null },
                onSavePdf = {
                    savePdfLauncher.launch(PdfStatementGenerator.suggestedFileName(statement))
                },
                onSharePdf = {
                    PdfStatementGenerator.sharePdf(context, file, periodTitle)
                },
                onOpenExternal = {
                    PdfStatementGenerator.openPdf(context, file, periodTitle)
                }
            )
        }

        selectedCategory?.let { categoryItem ->
            CategoryDetailsBottomSheet(
                item = categoryItem,
                periodTitle = periodTitle,
                onDismiss = { selectedCategory = null }
            )
        }
    }
}

@Composable
private fun ReportComparisonChart(
    income: Double,
    generalExpense: Double,
    bajarExpense: Double,
    incomeBarColor: Color,
    expenseBarColor: Color,
    bajarBarColor: Color,
    gridColor: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val maxVal = maxOf(income, generalExpense, bajarExpense, 1.0)
        val barWidth = size.width * 0.18f
        val baseY = size.height - 12f
        val maxBarHeight = size.height - 24f

        drawLine(
            color = gridColor,
            start = Offset(0f, baseY),
            end = Offset(size.width, baseY),
            strokeWidth = 2f
        )

        val slotWidth = size.width / 3f
        val corner = CornerRadius(14f, 14f)

        val ratio0 = (income / maxVal).toFloat().coerceIn(0f, 1f)
        val barH0 = maxOf(ratio0 * maxBarHeight, if (income > 0) 10f else 4f)
        val left0 = (slotWidth - barWidth) / 2f
        drawRoundRect(
            color = incomeBarColor,
            topLeft = Offset(left0, baseY - barH0),
            size = Size(barWidth, barH0),
            cornerRadius = corner
        )

        val ratio1 = (generalExpense / maxVal).toFloat().coerceIn(0f, 1f)
        val barH1 = maxOf(ratio1 * maxBarHeight, if (generalExpense > 0) 10f else 4f)
        val left1 = slotWidth + (slotWidth - barWidth) / 2f
        drawRoundRect(
            color = expenseBarColor,
            topLeft = Offset(left1, baseY - barH1),
            size = Size(barWidth, barH1),
            cornerRadius = corner
        )

        val ratio2 = (bajarExpense / maxVal).toFloat().coerceIn(0f, 1f)
        val barH2 = maxOf(ratio2 * maxBarHeight, if (bajarExpense > 0) 10f else 4f)
        val left2 = slotWidth * 2f + (slotWidth - barWidth) / 2f
        drawRoundRect(
            color = bajarBarColor,
            topLeft = Offset(left2, baseY - barH2),
            size = Size(barWidth, barH2),
            cornerRadius = corner
        )
    }
}

@Composable
private fun ChartLegendDot(
    label: String,
    color: Color,
    textColor: Color,
    cornerRadius: CornerRadius,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .fastBgRect(color, cornerRadius)
        )
        Spacer(modifier = Modifier.width(6.dp))
        FastText(label, MaterialTheme.typography.labelMedium, textColor)
    }
}

@Composable
private fun ReportSectionHeader(
    title: String,
    countLabel: String,
    titleColor: Color,
    pillBg: Color,
    pillTextColor: Color,
    cornerRadius: CornerRadius,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        FastText(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = titleColor,
            modifier = Modifier
                .weight(1f)
                .padding(end = 8.dp)
        )
        Box(
            modifier = Modifier
                .fastBgRect(pillBg, cornerRadius)
                .padding(horizontal = 10.dp, vertical = 4.dp)
        ) {
            FastText(
                text = countLabel,
                style = MaterialTheme.typography.labelSmall,
                color = pillTextColor
            )
        }
    }
}

@Composable
private fun ReportViewMoreButton(
    expanded: Boolean,
    remainingCount: Int,
    viewMoreLabel: String,
    showLessLabel: String,
    bg: Color,
    border: Color,
    tint: Color,
    cornerRadius: CornerRadius,
    stroke: androidx.compose.ui.graphics.drawscope.Stroke,
    tag: String,
    onClick: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .fastCardSurface(bg, border, cornerRadius, stroke)
            .clickable(
                interactionSource = null,
                indication = InstantPressIndication,
                role = Role.Button,
                onClick = onClick
            )
            .testTag(tag)
    ) {
        Icon(
            imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        FastText(
            text = if (expanded) showLessLabel else "$viewMoreLabel ($remainingCount)",
            style = MaterialTheme.typography.labelLarge,
            color = tint
        )
    }
}

@Composable
private fun ReportMetricLine(
    label: String,
    value: String,
    valueColor: Color,
    labelColor: Color,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        FastText(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = labelColor,
            modifier = Modifier
                .weight(1f)
                .padding(end = 10.dp)
        )
        AutoFitAmountText(
            text = value,
            style = MonoTitleSmallBold,
            color = valueColor,
            modifier = Modifier.widthIn(max = 160.dp),
            textAlign = TextAlign.End
        )
    }
}
