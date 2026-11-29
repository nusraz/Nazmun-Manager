package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.ShoppingBasket
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.components.BajarColorFilter
import com.example.ui.components.FastCardMetrics
import com.example.ui.components.FastText
import com.example.ui.components.InstantSegmentedBar
import com.example.ui.components.MealColorFilter
import com.example.ui.components.MonthSelectorBar
import com.example.ui.components.drawLeftBadgeWithPainter
import com.example.ui.components.fastBgRect
import com.example.ui.components.fastCardSurface
import com.example.ui.components.rememberFastCardMetrics
import com.example.ui.components.rememberSilkyFlingBehavior
import com.example.ui.components.rememberSmoothScrollConnection
import com.example.ui.theme.BajarAmber
import com.example.ui.theme.BajarAmberBg
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.IncomeGreenBg
import com.example.ui.theme.MealTeal
import com.example.ui.theme.MealTealBg
import com.example.ui.theme.MonoTitleMediumBold
import com.example.ui.theme.MonoTitleSmallBold
import com.example.util.DateUtils
import com.example.viewmodel.LedgerDataBundle

@Immutable
private data class MealRowDisplay(
    val id: String,
    val dateLabel: String,
    val detailLabel: String,
    val totalLabel: String,
    val note: String?,
)

@Immutable
private data class BajarRowDisplay(
    val id: String,
    val title: String,
    val subtitle: String,
    val amountLabel: String,
)

@Immutable
private data class MealBajarMonthlySummary(
    val monthMeals: List<MealRowDisplay>,
    val monthBajar: List<BajarRowDisplay>,
    val totalMealsLabel: String,
    val totalBajarCostLabel: String,
    val mealRateLabel: String,
    val breakfastLabel: String,
    val lunchLabel: String,
    val dinnerLabel: String,
    val mealsTabLabel: String,
    val bajarTabLabel: String,
)

@Composable
fun MealBajarScreen(
    bundle: LedgerDataBundle,
    selectedYearMonth: String,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onQuickAddMeal: () -> Unit,
    onQuickAddBajar: () -> Unit,
) {
    var subTab by remember { mutableIntStateOf(0) } // 0 = Meals, 1 = Bajar

    val summary = remember(bundle.meals, bundle.bajar, selectedYearMonth) {
        val mList = ArrayList<MealRowDisplay>()
        var mealsSum = 0.0
        var breakfastSum = 0.0
        var lunchSum = 0.0
        var dinnerSum = 0.0
        for (m in bundle.meals) {
            if (m.yearMonth == selectedYearMonth) {
                mealsSum += m.totalMeals
                breakfastSum += m.breakfastCount
                lunchSum += m.lunchCount
                dinnerSum += m.dinnerCount
                mList.add(
                    MealRowDisplay(
                        id = m.id,
                        dateLabel = DateUtils.epochDayToDisplayDate(m.dateEpochDay),
                        detailLabel = "B: ${DateUtils.formatMealCount(m.breakfastCount)}  •  L: ${DateUtils.formatMealCount(m.lunchCount)}  •  D: ${DateUtils.formatMealCount(m.dinnerCount)}",
                        totalLabel = "${DateUtils.formatMealCount(m.totalMeals)} meals",
                        note = m.note?.takeIf { it.isNotBlank() }
                    )
                )
            }
        }
        val bList = ArrayList<BajarRowDisplay>()
        var bajarSum = 0.0
        for (b in bundle.bajar) {
            if (b.yearMonth == selectedYearMonth) {
                bajarSum += b.amount
                val sub = if (!b.quantityNote.isNullOrBlank()) {
                    "${DateUtils.epochDayToShortDate(b.dateEpochDay)} • ${b.bankName} • ${b.quantityNote}"
                } else {
                    "${DateUtils.epochDayToShortDate(b.dateEpochDay)} • ${b.bankName}"
                }
                bList.add(
                    BajarRowDisplay(
                        id = b.id,
                        title = b.itemTitle,
                        subtitle = sub,
                        amountLabel = DateUtils.formatMoney(b.amount)
                    )
                )
            }
        }
        val mealRate = if (mealsSum > 0.0) bajarSum / mealsSum else 0.0
        MealBajarMonthlySummary(
            monthMeals = mList,
            monthBajar = bList,
            totalMealsLabel = DateUtils.formatMealCount(mealsSum),
            totalBajarCostLabel = DateUtils.formatMoney(bajarSum),
            mealRateLabel = DateUtils.formatMoney(mealRate),
            breakfastLabel = "Breakfast: ${DateUtils.formatMealCount(breakfastSum)}",
            lunchLabel = "Lunch: ${DateUtils.formatMealCount(lunchSum)}",
            dinnerLabel = "Dinner: ${DateUtils.formatMealCount(dinnerSum)}",
            mealsTabLabel = "Meal Counts (${mList.size})",
            bajarTabLabel = "Bajar Khoroch (${bList.size})",
        )
    }
    val monthMeals = summary.monthMeals
    val monthBajar = summary.monthBajar
    val listState = rememberLazyListState()
    val smoothScroll = rememberSmoothScrollConnection(listState)
    val silkyFling = rememberSilkyFlingBehavior(smoothScroll)

    val surfaceColor = MaterialTheme.colorScheme.surface
    val borderColor = MaterialTheme.colorScheme.outlineVariant
    val titleColor = MaterialTheme.colorScheme.onSurface
    val mutedColor = MaterialTheme.colorScheme.onSurfaceVariant
    val cardMetrics = rememberFastCardMetrics()
    val mealPainter = rememberVectorPainter(Icons.Rounded.Restaurant)
    val bajarPainter = rememberVectorPainter(Icons.Rounded.ShoppingBasket)

    LazyColumn(
        state = listState,
        flingBehavior = silkyFling,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxSize()
            .nestedScroll(smoothScroll)
    ) {
        item(key = "header", contentType = "header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    FastText("Meal & Bajar", MaterialTheme.typography.headlineMedium, titleColor)
                    FastText(
                        text = "Month-wise count, bajar cost & per-meal rate",
                        style = MaterialTheme.typography.bodySmall,
                        color = mutedColor
                    )
                }
                FilledTonalButton(
                    onClick = { if (subTab == 0) onQuickAddMeal() else onQuickAddBajar() },
                    modifier = Modifier.testTag("meal_bajar_quick_add")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(if (subTab == 0) "Meal" else "Bajar")
                }
            }
        }

        item(key = "month_bar", contentType = "month_bar") {
            MonthSelectorBar(
                yearMonth = selectedYearMonth,
                onPrevMonth = onPrevMonth,
                onNextMonth = onNextMonth,
                modifier = Modifier.fillMaxWidth()
            )
        }

        item(key = "summary_card", contentType = "summary") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .fastCardSurface(surfaceColor, borderColor, cardMetrics.corner22, cardMetrics.stroke1)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SummaryBadge(
                        label = "Total Meals",
                        value = summary.totalMealsLabel,
                        fg = MealTeal,
                        bg = MealTealBg,
                        metrics = cardMetrics,
                        modifier = Modifier.weight(1f)
                    )
                    SummaryBadge(
                        label = "Bajar Cost",
                        value = summary.totalBajarCostLabel,
                        fg = BajarAmber,
                        bg = BajarAmberBg,
                        metrics = cardMetrics,
                        modifier = Modifier.weight(1f)
                    )
                    SummaryBadge(
                        label = "Meal Rate",
                        value = summary.mealRateLabel,
                        fg = EmeraldPrimary,
                        bg = IncomeGreenBg,
                        metrics = cardMetrics,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    FastText(
                        text = summary.breakfastLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = mutedColor
                    )
                    FastText(
                        text = summary.lunchLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = mutedColor
                    )
                    FastText(
                        text = summary.dinnerLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = mutedColor
                    )
                }
            }
        }

        item(key = "tabs", contentType = "tabs") {
            InstantSegmentedBar(
                options = listOf(0, 1),
                selected = subTab,
                labelProvider = { idx -> if (idx == 0) summary.mealsTabLabel else summary.bajarTabLabel },
                onSelect = { subTab = it },
                testTagProvider = { idx -> "meal_bajar_tab_$idx" }
            )
        }

        if (subTab == 0) {
            if (monthMeals.isEmpty()) {
                item(key = "empty_meals", contentType = "empty") {
                    EmptyMealBajarCard(
                        title = "No meals logged for ${DateUtils.yearMonthToDisplay(selectedYearMonth)}",
                        subtitle = "Tap + Meal to record Breakfast, Lunch, and Dinner counts."
                    )
                }
            } else {
                items(monthMeals, key = { it.id }, contentType = { "meal" }) { meal ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 72.dp)
                            .drawBehind {
                                drawRoundRect(color = surfaceColor, cornerRadius = cardMetrics.corner16)
                                drawRoundRect(color = borderColor, cornerRadius = cardMetrics.corner16, style = cardMetrics.stroke1)
                                drawLeftBadgeWithPainter(
                                    badgeLeftPx = cardMetrics.badgeLeft14Px,
                                    badgeSize = cardMetrics.badgeSize44,
                                    badgeCorner = cardMetrics.corner12,
                                    badgeBg = MealTealBg,
                                    painter = mealPainter,
                                    iconSize = cardMetrics.iconSize24,
                                    iconFilter = MealColorFilter
                                )
                            }
                            .padding(start = 70.dp, top = 12.dp, bottom = 12.dp, end = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            FastText(
                                text = meal.dateLabel,
                                style = MaterialTheme.typography.titleSmall,
                                color = titleColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            FastText(
                                text = meal.detailLabel,
                                style = MaterialTheme.typography.bodySmall,
                                color = mutedColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (meal.note != null) {
                                FastText(
                                    text = meal.note,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MealTeal,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        FastText(
                            text = meal.totalLabel,
                            style = MonoTitleSmallBold,
                            color = MealTeal
                        )
                    }
                }
            }
        } else {
            if (monthBajar.isEmpty()) {
                item(key = "empty_bajar", contentType = "empty") {
                    EmptyMealBajarCard(
                        title = "No bajar logged for ${DateUtils.yearMonthToDisplay(selectedYearMonth)}",
                        subtitle = "Tap + Bajar to record market/grocery expenses and link a bank."
                    )
                }
            } else {
                items(monthBajar, key = { it.id }, contentType = { "bajar" }) { bajar ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(72.dp)
                            .drawBehind {
                                drawRoundRect(color = surfaceColor, cornerRadius = cardMetrics.corner16)
                                drawRoundRect(color = borderColor, cornerRadius = cardMetrics.corner16, style = cardMetrics.stroke1)
                                drawLeftBadgeWithPainter(
                                    badgeLeftPx = cardMetrics.badgeLeft14Px,
                                    badgeSize = cardMetrics.badgeSize44,
                                    badgeCorner = cardMetrics.corner12,
                                    badgeBg = BajarAmberBg,
                                    painter = bajarPainter,
                                    iconSize = cardMetrics.iconSize24,
                                    iconFilter = BajarColorFilter
                                )
                            }
                            .padding(start = 70.dp, end = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            FastText(
                                text = bajar.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = titleColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            FastText(
                                text = bajar.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = mutedColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        FastText(
                            text = bajar.amountLabel,
                            style = MonoTitleSmallBold,
                            color = BajarAmber
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryBadge(
    label: String,
    value: String,
    fg: Color,
    bg: Color,
    metrics: FastCardMetrics,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fastBgRect(bg, metrics.corner14)
            .padding(12.dp)
    ) {
        FastText(label, MaterialTheme.typography.bodySmall, fg)
        Spacer(modifier = Modifier.height(2.dp))
        FastText(
            text = value,
            style = MonoTitleMediumBold,
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun EmptyMealBajarCard(title: String, subtitle: String) {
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
            Text(title, style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
