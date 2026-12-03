package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.BajarAmber
import com.example.ui.theme.BajarAmberBg
import com.example.ui.theme.ExpenseCoral
import com.example.ui.theme.ExpenseCoralBg
import com.example.ui.theme.IncomeGreen
import com.example.ui.theme.IncomeGreenBg
import com.example.ui.theme.MonoTitleMediumBold
import com.example.ui.theme.MonoTitleSmallBold
import com.example.ui.theme.adaptiveBadgeBg
import com.example.ui.theme.adaptiveBajarColor
import com.example.ui.theme.adaptiveExpenseColor
import com.example.ui.theme.adaptiveIncomeColor
import com.example.util.CategoryBreakdownItem
import com.example.util.DateUtils
import com.example.util.LocalIsDarkTheme
import com.example.util.StatementEntryKind
import com.example.util.StatementLedgerRow
import com.example.util.rememberAppStrings

@Composable
fun OutflowCategoryCard(
    item: CategoryBreakdownItem,
    onClick: () -> Unit,
    metrics: FastCardMetrics = rememberFastCardMetrics(),
) {
    val isDark = LocalIsDarkTheme.current
    val isBajar = !item.isIncome && item.category == "Bajar (Grocery)"
    val accent = when {
        item.isIncome -> adaptiveIncomeColor(isDark)
        isBajar -> adaptiveBajarColor(isDark)
        else -> adaptiveExpenseColor(isDark)
    }
    val trackBg = when {
        item.isIncome -> adaptiveBadgeBg(IncomeGreenBg, accent, isDark)
        isBajar -> adaptiveBadgeBg(BajarAmberBg, accent, isDark)
        else -> adaptiveBadgeBg(ExpenseCoralBg, accent, isDark)
    }
    val surfaceColor = MaterialTheme.colorScheme.surface
    val borderColor = MaterialTheme.colorScheme.outlineVariant
    val titleColor = MaterialTheme.colorScheme.onSurface
    val mutedColor = MaterialTheme.colorScheme.onSurfaceVariant
    val arrowPainter = rememberVectorPainter(Icons.AutoMirrored.Rounded.KeyboardArrowRight)
    val arrowFilter = androidx.compose.runtime.remember(mutedColor) { ColorFilter.tint(mutedColor) }
    val tagPrefix = if (item.isIncome) "inflow_category_" else "outflow_category_"

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .fastCardSurface(surfaceColor, borderColor, metrics.corner16, metrics.stroke1)
            .clickable(
                interactionSource = null,
                indication = InstantPressIndication,
                role = Role.Button,
                onClick = onClick
            )
            .padding(14.dp)
            .testTag("$tagPrefix${item.category.lowercase().replace(" ", "_")}"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                FastText(
                    text = item.category,
                    style = MaterialTheme.typography.titleSmall,
                    color = titleColor
                )
                FastText(
                    text = item.summarySubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = mutedColor
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                AutoFitAmountText(
                    text = item.formattedTotal,
                    style = MonoTitleSmallBold,
                    color = accent,
                    modifier = Modifier.widthIn(max = 128.dp),
                    textAlign = TextAlign.End
                )
                Spacer(modifier = Modifier.width(4.dp))
                Spacer(
                    modifier = Modifier
                        .size(20.dp)
                        .drawBehind {
                            drawCenteredPainter(arrowPainter, metrics.iconSize20, arrowFilter)
                        }
                )
            }
        }

        FastProgressBar(
            progress = item.progressFraction,
            fillColor = accent,
            trackColor = trackBg,
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
        )
    }
}

@Composable
fun CategoryDetailsBottomSheet(
    item: CategoryBreakdownItem,
    periodTitle: String,
    onDismiss: () -> Unit,
) {
    val isDark = LocalIsDarkTheme.current
    val strings = rememberAppStrings()
    val isBajar = !item.isIncome && item.category == "Bajar (Grocery)"
    val accent = when {
        item.isIncome -> adaptiveIncomeColor(isDark)
        isBajar -> adaptiveBajarColor(isDark)
        else -> adaptiveExpenseColor(isDark)
    }
    val badgeBg = when {
        item.isIncome -> adaptiveBadgeBg(IncomeGreenBg, accent, isDark)
        isBajar -> adaptiveBadgeBg(BajarAmberBg, accent, isDark)
        else -> adaptiveBadgeBg(ExpenseCoralBg, accent, isDark)
    }
    val sheetShape = RoundedCornerShape(24.dp)

    BackHandler(onBack = onDismiss)

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.45f))
            .clickable(
                interactionSource = null,
                indication = null,
                onClick = onDismiss
            )
            .padding(horizontal = 14.dp, vertical = 18.dp),
        contentAlignment = Alignment.Center
    ) {
        val maxSheetHeight = (maxHeight * 0.90f).coerceAtLeast(240.dp)
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = sheetShape,
            tonalElevation = 0.dp,
            shadowElevation = 10.dp,
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxWidth()
                .heightIn(max = maxSheetHeight)
                .clip(sheetShape)
                .clickable(
                    interactionSource = null,
                    indication = null,
                    onClick = {}
                )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp, bottom = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .width(36.dp)
                                .height(4.dp)
                                .fastRoundedBg(
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
                                    cornerRadiusDp = 999.dp
                                )
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.category,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Period: $periodTitle",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("close_category_details_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Close category details"
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Surface(
                        color = badgeBg,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                                Text(
                                    text = "Category Total (${item.entryCount} ${if (item.entryCount == 1) "entry" else "entries"})",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = accent
                                )
                                Text(
                                    text = "${DateUtils.formatGroupedNumber(item.sharePercent, 1)}% of selected period ${if (item.isIncome) "inflow" else "outflow"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            AutoFitAmountText(
                                text = item.formattedTotal,
                                style = MonoTitleMediumBold,
                                color = accent,
                                modifier = Modifier.widthIn(max = 148.dp),
                                textAlign = androidx.compose.ui.text.style.TextAlign.End
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    HorizontalDivider()

                    val sheetMetrics = rememberFastCardMetrics()
                    val sheetListState = rememberLazyListState()
                    val smoothScroll = rememberSmoothScrollConnection(sheetListState)
                    val silkyFling = rememberSilkyFlingBehavior(smoothScroll)

                    LazyColumn(
                        state = sheetListState,
                        flingBehavior = silkyFling,
                        contentPadding = PaddingValues(top = 12.dp, bottom = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .nestedScroll(smoothScroll)
                            .testTag("category_details_entry_list")
                    ) {
                        items(
                            items = item.entries,
                            key = { it.id },
                            contentType = { "category_detail" }
                        ) { row ->
                            CategoryDetailEntryRow(row = row, metrics = sheetMetrics)
                        }
                    }

                    HorizontalDivider()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${item.entryCount} ${if (item.entryCount == 1) "entry" else "entries"}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        TextButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("category_details_bottom_close_button")
                        ) {
                            Text(strings.closeLabel)
                        }
                    }
                }
            }
        }
    }


@Composable
private fun CategoryDetailEntryRow(
    row: StatementLedgerRow,
    metrics: FastCardMetrics,
) {
    val isDark = LocalIsDarkTheme.current
    val isIncome = row.kind == StatementEntryKind.INCOME
    val isBajar = row.kind == StatementEntryKind.BAJAR
    val accent = when {
        isIncome -> adaptiveIncomeColor(isDark)
        isBajar -> adaptiveBajarColor(isDark)
        else -> adaptiveExpenseColor(isDark)
    }
    val bg = when {
        isIncome -> adaptiveBadgeBg(IncomeGreenBg, accent, isDark)
        isBajar -> adaptiveBadgeBg(BajarAmberBg, accent, isDark)
        else -> adaptiveBadgeBg(ExpenseCoralBg, accent, isDark)
    }
    val surfaceColor = MaterialTheme.colorScheme.surface
    val borderColor = MaterialTheme.colorScheme.outlineVariant
    val titleColor = MaterialTheme.colorScheme.onSurface
    val mutedColor = MaterialTheme.colorScheme.onSurfaceVariant

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .fastCardSurface(surfaceColor, borderColor, metrics.corner14, metrics.stroke1)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .fastBgRect(bg, metrics.corner6)
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                FastText(
                    text = row.kind.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = accent
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            AutoFitAmountText(
                text = if (isIncome) row.signedAmountLabel else row.debitLabel,
                style = MonoTitleSmallBold,
                color = accent,
                minFontSize = 10.sp,
                textAlign = TextAlign.End,
                modifier = Modifier.widthIn(max = 144.dp)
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

        FastText(
            text = row.dateAndBankLabel,
            style = MaterialTheme.typography.labelSmall,
            color = mutedColor
        )
    }
}
