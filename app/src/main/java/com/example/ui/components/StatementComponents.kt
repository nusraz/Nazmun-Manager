package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.EditCalendar
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.RestaurantMenu
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.example.model.ReportCategoryFilter
import com.example.ui.theme.BajarAmber
import com.example.ui.theme.BajarAmberBg
import com.example.ui.theme.ExpenseCoral
import com.example.ui.theme.ExpenseCoralBg
import com.example.ui.theme.IncomeGreen
import com.example.ui.theme.IncomeGreenBg
import com.example.ui.theme.MealTeal
import com.example.ui.theme.MealTealBg
import com.example.ui.theme.MonoLabelMediumBold
import com.example.ui.theme.MonoLabelSmallNormal
import com.example.ui.theme.MonoTitleSmallBold
import com.example.ui.theme.adaptiveBadgeBg
import com.example.ui.theme.adaptiveBajarColor
import com.example.ui.theme.adaptiveExpenseColor
import com.example.ui.theme.adaptiveIncomeColor
import com.example.ui.theme.adaptiveMealColor
import com.example.util.DateUtils
import com.example.util.FinancialStatementData
import com.example.util.LocalIsDarkTheme
import com.example.util.StatementEntryKind
import com.example.util.StatementLedgerRow
import com.example.util.StatementMealRow
import com.example.util.StatementTransferRow
import com.example.util.rememberAppStrings

@Composable
fun PdfStatementActionsCard(
    statement: FinancialStatementData,
    selectedCategory: ReportCategoryFilter,
    onSelectCategory: (ReportCategoryFilter) -> Unit,
    isGenerating: Boolean,
    onPreviewPdf: () -> Unit,
    onSharePdf: () -> Unit,
) {
    val strings = rememberAppStrings()
    val isDark = LocalIsDarkTheme.current
    val incomeColor = adaptiveIncomeColor(isDark)
    val expenseColor = adaptiveExpenseColor(isDark)
    var categoryDropdownExpanded by remember { mutableStateOf(false) }

    val summaryLine = remember(
        selectedCategory,
        statement.periodTitle,
        statement.ledgerRows.size,
        statement.meals.size,
        statement.transferRows.size
    ) {
        when (selectedCategory) {
            ReportCategoryFilter.ALL -> "${statement.periodTitle} • ${statement.ledgerRows.size} ledger, ${statement.meals.size} meals, ${statement.transferRows.size} transfers"
            ReportCategoryFilter.ENTRIES -> "${statement.periodTitle} • ${statement.ledgerRows.size} ledger entries"
            ReportCategoryFilter.INCOME -> "${statement.periodTitle} • ${statement.ledgerRows.size} income entries"
            ReportCategoryFilter.KHOROCH -> "${statement.periodTitle} • ${statement.ledgerRows.size} expense entries"
            ReportCategoryFilter.LOAN -> "${statement.periodTitle} • ${statement.ledgerRows.size} loan entries"
            ReportCategoryFilter.MEALS -> "${statement.periodTitle} • ${statement.meals.size} meal days"
            ReportCategoryFilter.INTER_TRANSFER -> "${statement.periodTitle} • ${statement.transferRows.size} inter transfers"
        }
    }

    val cardBg = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
    val cardBorder = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
    val surfaceColor = MaterialTheme.colorScheme.surface
    val outlineColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .fastRoundedCard(cardBg, cardBorder, cornerRadiusDp = 22.dp)
            .padding(16.dp)
            .testTag("pdf_statement_card"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .fastRoundedBg(MaterialTheme.colorScheme.primary, cornerRadiusDp = 14.dp),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.PictureAsPdf,
                    contentDescription = "PDF Statement",
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(24.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                FastText(
                    text = strings.officialPdfStatement,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                FastText(
                    text = summaryLine,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (isGenerating) {
                CircularProgressIndicator(
                    modifier = Modifier.size(22.dp),
                    strokeWidth = 2.5.dp
                )
            }
        }

        Box(modifier = Modifier.fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(14.dp))
                    .fastRoundedCard(surfaceColor, outlineColor, cornerRadiusDp = 14.dp)
                    .clickable(
                        interactionSource = null,
                        indication = InstantPressIndication,
                        role = Role.DropdownList,
                        onClick = { categoryDropdownExpanded = true }
                    )
                    .padding(horizontal = 14.dp, vertical = 12.dp)
                    .testTag("report_category_dropdown")
            ) {
                Icon(
                    imageVector = when (selectedCategory) {
                        ReportCategoryFilter.ALL -> Icons.Rounded.FilterList
                        ReportCategoryFilter.ENTRIES -> Icons.Rounded.ReceiptLong
                        ReportCategoryFilter.INCOME -> Icons.Rounded.ArrowDownward
                        ReportCategoryFilter.KHOROCH -> Icons.Rounded.ArrowUpward
                        ReportCategoryFilter.LOAN -> Icons.Rounded.AccountBalance
                        ReportCategoryFilter.MEALS -> Icons.Rounded.RestaurantMenu
                        ReportCategoryFilter.INTER_TRANSFER -> Icons.Rounded.SwapHoriz
                    },
                    contentDescription = null,
                    tint = when (selectedCategory) {
                        ReportCategoryFilter.INCOME -> incomeColor
                        ReportCategoryFilter.KHOROCH -> expenseColor
                        else -> MaterialTheme.colorScheme.primary
                    },
                    modifier = Modifier.size(20.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    FastText(
                        text = strings.reportCategoryLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FastText(
                        text = selectedCategory.label,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.ArrowDropDown,
                    contentDescription = "Choose report category",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (categoryDropdownExpanded) {
                Popup(
                    alignment = Alignment.TopStart,
                    onDismissRequest = { categoryDropdownExpanded = false },
                    properties = PopupProperties(focusable = true)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(14.dp),
                        tonalElevation = 0.dp,
                        shadowElevation = 8.dp,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .padding(top = 4.dp)
                            .widthIn(min = 240.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .heightIn(max = 320.dp)
                                .verticalScroll(rememberScrollState())
                                .padding(vertical = 4.dp)
                        ) {
                            ReportCategoryFilter.entries.forEach { option ->
                                val isSelected = selectedCategory == option
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .then(
                                            if (isSelected) {
                                                Modifier.background(
                                                    MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
                                                )
                                            } else {
                                                Modifier
                                            }
                                        )
                                        .clickable(
                                            interactionSource = null,
                                            indication = InstantPressIndication,
                                            role = Role.Button,
                                            onClick = {
                                                onSelectCategory(option)
                                                categoryDropdownExpanded = false
                                            }
                                        )
                                        .padding(horizontal = 14.dp, vertical = 10.dp)
                                        .testTag("report_category_${option.name.lowercase()}")
                                ) {
                                    Icon(
                                        imageVector = when (option) {
                                            ReportCategoryFilter.ALL -> Icons.Rounded.FilterList
                                            ReportCategoryFilter.ENTRIES -> Icons.Rounded.ReceiptLong
                                            ReportCategoryFilter.INCOME -> Icons.Rounded.ArrowDownward
                                            ReportCategoryFilter.KHOROCH -> Icons.Rounded.ArrowUpward
                                            ReportCategoryFilter.LOAN -> Icons.Rounded.AccountBalance
                                            ReportCategoryFilter.MEALS -> Icons.Rounded.RestaurantMenu
                                            ReportCategoryFilter.INTER_TRANSFER -> Icons.Rounded.SwapHoriz
                                        },
                                        contentDescription = null,
                                        tint = when {
                                            option == ReportCategoryFilter.INCOME -> incomeColor
                                            option == ReportCategoryFilter.KHOROCH -> expenseColor
                                            isSelected -> MaterialTheme.colorScheme.primary
                                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier.size(20.dp)
                                    )
                                    FastText(
                                        text = option.label,
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (isSelected) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = "Selected",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        Button(
            onClick = onPreviewPdf,
            enabled = !isGenerating,
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("generate_view_pdf_button")
        ) {
            Icon(
                imageVector = Icons.Rounded.PictureAsPdf,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(if (isGenerating) "Preparing PDF Preview..." else strings.previewPdf)
        }

        OutlinedButton(
            onClick = onSharePdf,
            enabled = !isGenerating,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("share_pdf_button")
        ) {
            Icon(
                imageVector = Icons.Rounded.Share,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(strings.sharePdf)
        }
    }
}

@Composable
fun StatementLedgerRowCard(
    row: StatementLedgerRow,
    metrics: FastCardMetrics = rememberFastCardMetrics(),
) {
    val isDark = LocalIsDarkTheme.current
    val incomeColor = adaptiveIncomeColor(isDark)
    val expenseColor = adaptiveExpenseColor(isDark)
    val bajarColor = adaptiveBajarColor(isDark)
    val badgeBg = when (row.kind) {
        StatementEntryKind.INCOME -> adaptiveBadgeBg(IncomeGreenBg, incomeColor, isDark)
        StatementEntryKind.EXPENSE -> adaptiveBadgeBg(ExpenseCoralBg, expenseColor, isDark)
        StatementEntryKind.BAJAR -> adaptiveBadgeBg(BajarAmberBg, bajarColor, isDark)
    }
    val badgeFg = when (row.kind) {
        StatementEntryKind.INCOME -> incomeColor
        StatementEntryKind.EXPENSE -> expenseColor
        StatementEntryKind.BAJAR -> bajarColor
    }
    val surfaceColor = MaterialTheme.colorScheme.surface
    val borderColor = MaterialTheme.colorScheme.outlineVariant
    val titleColor = MaterialTheme.colorScheme.onSurface
    val mutedColor = MaterialTheme.colorScheme.onSurfaceVariant

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .fastCardSurface(surfaceColor, borderColor, metrics.corner14, metrics.stroke1)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .fastBgRect(badgeBg, metrics.corner6)
                    .padding(horizontal = 7.dp, vertical = 3.dp)
            ) {
                FastText(
                    text = row.kind.label,
                    style = MonoLabelSmallNormal,
                    color = badgeFg
                )
            }

            Spacer(modifier = Modifier.width(8.dp))
            AutoFitAmountText(
                text = row.signedAmountLabel,
                style = MonoTitleSmallBold,
                color = badgeFg,
                modifier = Modifier.widthIn(max = 156.dp),
                textAlign = TextAlign.End
            )
        }

        FastText(
            text = row.particulars,
            style = MaterialTheme.typography.titleSmall,
            color = titleColor
        )

        if (row.details.isNotBlank()) {
            FastText(
                text = row.details,
                style = MaterialTheme.typography.bodySmall,
                color = mutedColor
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            FastText(
                text = row.dateAndBankLabel,
                style = MaterialTheme.typography.labelSmall,
                color = mutedColor,
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp)
            )
            FastText(
                text = row.runningNetLabel,
                style = MonoLabelSmallNormal,
                color = if (row.runningNet >= 0) incomeColor else expenseColor
            )
        }
    }
}

@Composable
fun StatementMealRowCard(
    meal: StatementMealRow,
    metrics: FastCardMetrics = rememberFastCardMetrics(),
) {
    val isDark = LocalIsDarkTheme.current
    val mealColor = adaptiveMealColor(isDark)
    val mealBg = adaptiveBadgeBg(MealTealBg, mealColor, isDark)
    val surfaceColor = MaterialTheme.colorScheme.surface
    val borderColor = MaterialTheme.colorScheme.outlineVariant
    val titleColor = MaterialTheme.colorScheme.onSurface
    val mutedColor = MaterialTheme.colorScheme.onSurfaceVariant

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .fastCardSurface(surfaceColor, borderColor, metrics.corner14, metrics.stroke1)
            .padding(14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 10.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            FastText(
                text = meal.dateLabel,
                style = MaterialTheme.typography.titleSmall,
                color = titleColor
            )
            FastText(
                text = meal.breakdownLabel,
                style = MaterialTheme.typography.bodySmall,
                color = mutedColor
            )
            if (meal.note != null) {
                FastText(
                    text = "Note: ${meal.note}",
                    style = MaterialTheme.typography.labelSmall,
                    color = mealColor
                )
            }
        }
        Box(
            modifier = Modifier
                .fastBgRect(mealBg, metrics.corner8)
                .padding(horizontal = 10.dp, vertical = 5.dp)
        ) {
            AutoFitAmountText(
                text = meal.totalLabel,
                style = MonoLabelMediumBold,
                color = mealColor,
                minFontSize = 9.5.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(max = 110.dp)
            )
        }
    }
}

@Composable
fun StatementTransferRowCard(
    transfer: StatementTransferRow,
    metrics: FastCardMetrics = rememberFastCardMetrics(),
) {
    val surfaceColor = MaterialTheme.colorScheme.surface
    val borderColor = MaterialTheme.colorScheme.outlineVariant
    val titleColor = MaterialTheme.colorScheme.onSurface
    val mutedColor = MaterialTheme.colorScheme.onSurfaceVariant
    val primaryColor = MaterialTheme.colorScheme.primary

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .fastCardSurface(surfaceColor, borderColor, metrics.corner14, metrics.stroke1)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .fastBgRect(MaterialTheme.colorScheme.primaryContainer, metrics.corner6)
                    .padding(horizontal = 7.dp, vertical = 3.dp)
            ) {
                FastText(
                    text = "TRANSFER",
                    style = MonoLabelSmallNormal,
                    color = primaryColor
                )
            }

            Spacer(modifier = Modifier.width(8.dp))
            AutoFitAmountText(
                text = transfer.formattedAmount,
                style = MonoTitleSmallBold,
                color = primaryColor,
                modifier = Modifier.widthIn(max = 156.dp),
                textAlign = TextAlign.End
            )
        }

        FastText(
            text = transfer.transferLabel,
            style = MaterialTheme.typography.titleSmall,
            color = titleColor
        )

        if (!transfer.note.isNullOrBlank()) {
            FastText(
                text = transfer.note,
                style = MaterialTheme.typography.bodySmall,
                color = mutedColor
            )
        }

        FastText(
            text = transfer.dateLabel,
            style = MaterialTheme.typography.labelSmall,
            color = mutedColor
        )
    }
}

@Composable
fun EmptyStatementCard(periodTitle: String) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.ReceiptLong,
                contentDescription = "No entries in statement",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(32.dp)
            )
            Text(
                text = "No entries found for $periodTitle",
                style = MaterialTheme.typography.titleSmall
            )
            Text(
                text = "Add income, expenses, bajar, or meal records to populate this statement.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateRangeSelectorSection(
    startEpochDay: Long,
    endEpochDay: Long,
    onSelectStart: (Long) -> Unit,
    onSelectEnd: (Long) -> Unit,
    onApplyPreset: (start: Long, end: Long) -> Unit,
) {
    val today = remember { DateUtils.todayEpochDay() }
    val monthStart = remember { DateUtils.currentMonthStartEpochDay() }
    val last7Start = today - 6L
    val last30Start = today - 29L

    var showRangePicker by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .clickable { showRangePicker = true }
                .testTag("date_range_bar")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DateRange,
                        contentDescription = "Select custom date range",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Custom Date Range (Tap to Pick)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "${DateUtils.epochDayToDisplayDate(startEpochDay)}  →  ${DateUtils.epochDayToDisplayDate(endEpochDay)}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.EditCalendar,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Pick",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            DatePickerField(
                epochDay = startEpochDay,
                onDateSelected = onSelectStart,
                label = "From Date",
                dialogTitle = "Select From Date",
                testTag = "range_from_date_field",
                modifier = Modifier.weight(1f)
            )
            DatePickerField(
                epochDay = endEpochDay,
                onDateSelected = onSelectEnd,
                label = "To Date",
                dialogTitle = "Select To Date",
                testTag = "range_to_date_field",
                modifier = Modifier.weight(1f)
            )
        }

        val presetScroll = rememberScrollState()
        val silkyFling = rememberSilkyFlingBehavior()
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(presetScroll, flingBehavior = silkyFling)
        ) {
            InstantChoiceChip(
                selected = startEpochDay == last7Start && endEpochDay == today,
                label = "Last 7 Days",
                onClick = { onApplyPreset(last7Start, today) },
                modifier = Modifier.testTag("range_preset_7d")
            )
            InstantChoiceChip(
                selected = startEpochDay == monthStart && endEpochDay == today,
                label = "This Month",
                onClick = { onApplyPreset(monthStart, today) },
                modifier = Modifier.testTag("range_preset_month")
            )
            InstantChoiceChip(
                selected = startEpochDay == last30Start && endEpochDay == today,
                label = "Last 30 Days",
                onClick = { onApplyPreset(last30Start, today) },
                modifier = Modifier.testTag("range_preset_30d")
            )
        }
    }

    if (showRangePicker) {
        val rangeState = rememberDateRangePickerState(
            initialSelectedStartDateMillis = DateUtils.epochDayToUtcMillis(startEpochDay),
            initialSelectedEndDateMillis = DateUtils.epochDayToUtcMillis(endEpochDay)
        )
        DatePickerDialog(
            onDismissRequest = { showRangePicker = false },
            confirmButton = {
                TextButton(
                    enabled = rangeState.selectedStartDateMillis != null,
                    onClick = {
                        val s = rangeState.selectedStartDateMillis
                        val e = rangeState.selectedEndDateMillis ?: s
                        if (s != null && e != null) {
                            onApplyPreset(
                                DateUtils.utcMillisToEpochDay(s),
                                DateUtils.utcMillisToEpochDay(e)
                            )
                        }
                        showRangePicker = false
                    },
                    modifier = Modifier.testTag("range_picker_confirm_button")
                ) {
                    Text("Apply")
                }
            },
            dismissButton = {
                TextButton(onClick = { showRangePicker = false }) {
                    Text(rememberAppStrings().cancelLabel)
                }
            }
        ) {
            DateRangePicker(
                state = rangeState,
                title = {
                    Text(
                        text = "Select From & To Date Range",
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(start = 24.dp, end = 12.dp, top = 16.dp)
                    )
                },
                showModeToggle = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .heightIn(max = 480.dp)
            )
        }
    }
}
