package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.BajarLog
import com.example.model.FinanceTransaction
import com.example.model.MealLog
import com.example.model.ReportCategoryFilter
import com.example.model.ReportPeriodMode
import com.example.ui.components.CategoryDetailsBottomSheet
import com.example.ui.components.DatePickerField
import com.example.ui.components.DateRangeSelectorSection
import com.example.ui.components.EmptyStatementCard
import com.example.ui.components.MonthSelectorBar
import com.example.ui.components.OutflowCategoryCard
import com.example.ui.components.PdfStatementActionsCard
import com.example.ui.components.StatementLedgerRowCard
import com.example.ui.components.StatementMealRowCard
import com.example.ui.theme.BajarAmber
import com.example.ui.theme.ExpenseCoral
import com.example.ui.theme.IncomeGreen
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.MealTeal
import com.example.util.CategoryBreakdownItem
import com.example.util.DateUtils
import com.example.util.FinancialStatementData
import com.example.util.PdfStatementGenerator
import com.example.util.ReportExporter
import com.example.util.StatementBuilder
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
            ReportPeriodMode.MONTH -> tx.yearMonth == selectedYearMonth
            ReportPeriodMode.YEAR -> tx.year == selectedYear
            ReportPeriodMode.RANGE -> tx.dateEpochDay in effectiveStart..effectiveEnd
        }
    }
    val filteredBajar = bundle.bajar.filter { b ->
        when (mode) {
            ReportPeriodMode.DAY -> b.dateEpochDay == selectedEpochDay
            ReportPeriodMode.MONTH -> b.yearMonth == selectedYearMonth
            ReportPeriodMode.YEAR -> b.year == selectedYear
            ReportPeriodMode.RANGE -> b.dateEpochDay in effectiveStart..effectiveEnd
        }
    }
    val filteredMeals = bundle.meals.filter { m ->
        when (mode) {
            ReportPeriodMode.DAY -> m.dateEpochDay == selectedEpochDay
            ReportPeriodMode.MONTH -> m.yearMonth == selectedYearMonth
            ReportPeriodMode.YEAR -> m.year == selectedYear
            ReportPeriodMode.RANGE -> m.dateEpochDay in effectiveStart..effectiveEnd
        }
    }
    val statement = StatementBuilder.build(
        periodMode = mode,
        periodTitle = periodTitle,
        accountHolder = userName,
        transactions = filteredTx,
        bajar = filteredBajar,
        meals = filteredMeals,
        bankSummaries = bundle.bankSummaries,
        categoryFilter = categoryFilter
    )
    return ComputedReportState(
        filteredTx = filteredTx,
        filteredBajar = filteredBajar,
        filteredMeals = filteredMeals,
        statement = statement
    )
}

@Composable
fun ReportsScreen(
    bundle: LedgerDataBundle,
    selectedEpochDay: Long,
    selectedYearMonth: String,
    selectedYear: Long,
    rangeStartEpochDay: Long,
    rangeEndEpochDay: Long,
    userName: String?,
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
        ReportPeriodMode.YEAR -> "Year $selectedYear"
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
        effectiveEnd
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
    val statement = remember(baseReport, categoryFilter) {
        if (baseReport.statement.categoryFilter == categoryFilter) baseReport.statement
        else baseReport.statement.copy(categoryFilter = categoryFilter)
    }
    var cachedPdfForStatement by remember { mutableStateOf<Pair<FinancialStatementData, File>?>(null) }

    var showAllStatementEntries by remember(mode, categoryFilter, periodTitle) { mutableStateOf(false) }
    var showAllMealEntries by remember(mode, categoryFilter, periodTitle) { mutableStateOf(false) }
    val visibleLedgerRows = remember(statement.ledgerRows, showAllStatementEntries) {
        if (showAllStatementEntries) statement.ledgerRows else statement.ledgerRows.take(3)
    }
    val visibleMeals = remember(statement.meals, showAllMealEntries) {
        if (showAllMealEntries) statement.meals else statement.meals.take(3)
    }

    val savePdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            isGeneratingPdf = true
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    val cached = previewPdfFile
                    context.contentResolver.openOutputStream(uri)?.use { stream ->
                        if (cached != null && cached.exists()) {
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

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.fillMaxSize()
        ) {
        item {
            Column {
                Text("Reports & Statements", style = MaterialTheme.typography.headlineMedium)
                Text(
                    text = "Day, Month, Year & Date Range PDF statements, CSV & backups",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                ReportPeriodMode.entries.forEachIndexed { index, m ->
                    SegmentedButton(
                        selected = mode == m,
                        onClick = { mode = m },
                        shape = SegmentedButtonDefaults.itemShape(index, ReportPeriodMode.entries.size),
                        modifier = Modifier.testTag("report_mode_${m.name.lowercase()}")
                    ) {
                        Text(m.label)
                    }
                }
            }
        }

        item {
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
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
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
        item {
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

        val includeEntries = categoryFilter == ReportCategoryFilter.ALL || categoryFilter == ReportCategoryFilter.ENTRIES
        val includeMeals = categoryFilter == ReportCategoryFilter.ALL || categoryFilter == ReportCategoryFilter.MEALS

        // Visual Bar Chart Card (shown when entries are included)
        if (includeEntries) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(22.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Cashflow Visual — $periodTitle",
                            style = MaterialTheme.typography.titleMedium
                        )

                        ReportComparisonChart(
                            income = statement.totalIncome,
                            generalExpense = statement.totalGeneralExpense,
                            bajarExpense = statement.totalBajarExpense,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(140.dp)
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            ChartLegendDot("Income", IncomeGreen)
                            ChartLegendDot("Khoroch", ExpenseCoral)
                            ChartLegendDot("Bajar", BajarAmber)
                        }
                    }
                }
            }
        }

        // Numeric Ledger / Meal Summary Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = when (categoryFilter) {
                            ReportCategoryFilter.ALL -> "Statement Summary"
                            ReportCategoryFilter.ENTRIES -> "Entries Summary"
                            ReportCategoryFilter.MEALS -> "Meal Summary"
                        },
                        style = MaterialTheme.typography.titleMedium
                    )
                    if (includeEntries) {
                        ReportMetricLine("Total Income", DateUtils.formatMoney(statement.totalIncome), IncomeGreen)
                        ReportMetricLine("General Khoroch", DateUtils.formatMoney(statement.totalGeneralExpense), ExpenseCoral)
                        ReportMetricLine("Bajar Khoroch", DateUtils.formatMoney(statement.totalBajarExpense), BajarAmber)
                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                        ReportMetricLine(
                            "Net Savings / Balance",
                            DateUtils.formatMoney(statement.netCashflow, showSign = true),
                            if (statement.netCashflow >= 0) IncomeGreen else ExpenseCoral
                        )
                    } else {
                        ReportMetricLine("Bajar Khoroch", DateUtils.formatMoney(statement.totalBajarExpense), BajarAmber)
                    }
                    if (includeMeals) {
                        if (includeEntries) {
                            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                        }
                        ReportMetricLine("Total Meals", DateUtils.formatMealCount(statement.totalMeals), MealTeal)
                        ReportMetricLine("Meal Days", "${statement.meals.size} days", MealTeal)
                        ReportMetricLine(
                            "Calculated Meal Rate",
                            if (statement.totalMeals > 0) "${DateUtils.formatMoney(statement.mealRate)} / meal" else "N/A",
                            MealTeal
                        )
                    }
                }
            }
        }

        // Outflow by Category (clickable for period-scoped entry details)
        if (includeEntries && statement.categoryBreakdowns.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Outflow by Category", style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = "${statement.categoryBreakdowns.size} categories",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            items(
                items = statement.categoryBreakdowns,
                key = { "cat_${it.category}" },
                contentType = { "outflow_category" }
            ) { item ->
                OutflowCategoryCard(
                    item = item,
                    onClick = { selectedCategory = item }
                )
            }
        }

        // Statement Ledger Entries Preview
        if (includeEntries) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Statement Entries", style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = "${statement.ledgerRows.size} items",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (statement.ledgerRows.isEmpty()) {
                item {
                    EmptyStatementCard(periodTitle = periodTitle)
                }
            } else {
                items(
                    items = visibleLedgerRows,
                    key = { it.id },
                    contentType = { "ledger_row" }
                ) { row ->
                    StatementLedgerRowCard(row = row)
                }
                if (statement.ledgerRows.size > 3) {
                    item {
                        val remaining = statement.ledgerRows.size - 3
                        OutlinedButton(
                            onClick = { showAllStatementEntries = !showAllStatementEntries },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag(
                                    if (showAllStatementEntries) "statement_entries_show_less_button"
                                    else "statement_entries_view_more_button"
                                )
                        ) {
                            Icon(
                                imageVector = if (showAllStatementEntries) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                if (showAllStatementEntries) "Show Less"
                                else "View More ($remaining more)"
                            )
                        }
                    }
                }
            }
        }

        // Meal Entries in Statement
        if (includeMeals && (statement.meals.isNotEmpty() || categoryFilter == ReportCategoryFilter.MEALS)) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Meal Statement", style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = "${statement.meals.size} days",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (statement.meals.isEmpty()) {
                item {
                    EmptyStatementCard(periodTitle = periodTitle)
                }
            } else {
                items(
                    items = visibleMeals,
                    key = { "meal_${it.id}" },
                    contentType = { "meal_row" }
                ) { meal ->
                    StatementMealRowCard(meal = meal)
                }
                if (statement.meals.size > 3) {
                    item {
                        val remainingMeals = statement.meals.size - 3
                        OutlinedButton(
                            onClick = { showAllMealEntries = !showAllMealEntries },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag(
                                    if (showAllMealEntries) "meal_statement_show_less_button"
                                    else "meal_statement_view_more_button"
                                )
                        ) {
                            Icon(
                                imageVector = if (showAllMealEntries) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                if (showAllMealEntries) "Show Less"
                                else "View More ($remainingMeals more)"
                            )
                        }
                    }
                }
            }
        }

        // Live Bank Balances Snapshot
        if (includeEntries && bundle.bankSummaries.isNotEmpty()) {
            item {
                Text("Current Bank Balances", style = MaterialTheme.typography.titleLarge)
            }
            items(
                items = bundle.bankSummaries,
                key = { it.bank.id },
                contentType = { "bank_balance" }
            ) { bs ->
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(bs.bank.name, style = MaterialTheme.typography.titleSmall)
                            Text(
                                bs.bank.accountType,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = DateUtils.formatMoney(bs.currentBalance),
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontFamily = JetBrainsMono,
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        // Secondary Export & Google Sheets Backup
        item {
            Text("Other Exports & Cloud Backup", style = MaterialTheme.typography.titleLarge)
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        ReportExporter.exportCsvAndShare(
                            context = context,
                            periodTitle = periodTitle,
                            transactions = filteredTx,
                            meals = filteredMeals,
                            bajar = filteredBajar,
                            bankSummaries = bundle.bankSummaries
                        )
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("export_csv_button")
                ) {
                    Icon(Icons.Rounded.TableChart, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Export CSV")
                }

                OutlinedButton(
                    onClick = {
                        val summary = ReportExporter.buildTextSummary(
                            periodTitle = periodTitle,
                            income = statement.totalIncome,
                            generalExpense = statement.totalGeneralExpense,
                            bajarExpense = statement.totalBajarExpense,
                            totalMeals = statement.totalMeals,
                            mealRate = statement.mealRate,
                            bankSummaries = bundle.bankSummaries,
                            transactions = filteredTx,
                            meals = filteredMeals,
                            bajar = filteredBajar
                        )
                        ReportExporter.shareTextReport(context, periodTitle, summary)
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("share_report_button")
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Share Text")
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedButton(
                onClick = onOpenSheetsDialog,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("reports_open_sheets_button")
            ) {
                Icon(Icons.Rounded.TableChart, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Google Sheets Live Backup & Restore")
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
    modifier: Modifier = Modifier,
) {
    val gridColor = MaterialTheme.colorScheme.outlineVariant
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

        val bars = listOf(
            income to IncomeGreen,
            generalExpense to ExpenseCoral,
            bajarExpense to BajarAmber
        )
        val slotWidth = size.width / bars.size
        bars.forEachIndexed { index, (value, color) ->
            val ratio = (value / maxVal).toFloat().coerceIn(0f, 1f)
            val barH = maxOf(ratio * maxBarHeight, if (value > 0) 10f else 4f)
            val left = slotWidth * index + (slotWidth - barWidth) / 2f
            drawRoundRect(
                color = color,
                topLeft = Offset(left, baseY - barH),
                size = Size(barWidth, barH),
                cornerRadius = CornerRadius(14f, 14f)
            )
        }
    }
}

@Composable
private fun ChartLegendDot(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Surface(
            color = color,
            shape = RoundedCornerShape(4.dp),
            modifier = Modifier.size(10.dp)
        ) {}
        Spacer(modifier = Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun ReportMetricLine(label: String, value: String, valueColor: Color) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.copy(
                fontFamily = JetBrainsMono,
                fontWeight = FontWeight.Bold
            ),
            color = valueColor
        )
    }
}
