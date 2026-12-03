package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.ShoppingBasket
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.AdaptiveModalDialog
import com.example.ui.components.AutoFitAmountText
import com.example.ui.components.BajarColorFilter
import com.example.ui.components.FastCardMetrics
import com.example.ui.components.FastText
import com.example.ui.components.InstantPressIndication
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
import com.example.ui.theme.adaptiveBadgeBg
import com.example.ui.theme.adaptiveBajarColor
import com.example.ui.theme.adaptiveIncomeColor
import com.example.ui.theme.adaptiveMealColor
import com.example.util.DateUtils
import com.example.util.LocalAppLanguage
import com.example.util.LocalIsDarkTheme
import com.example.util.rememberAppStrings
import com.example.viewmodel.LedgerDataBundle

@Immutable
private data class MealRowDisplay(
    val id: String,
    val dateLabel: String,
    val breakfastLabel: String,
    val lunchLabel: String,
    val dinnerLabel: String,
    val detailLabel: String,
    val totalLabel: String,
    val note: String?,
)

@Immutable
private data class BajarRowDisplay(
    val id: String,
    val title: String,
    val dateLabel: String,
    val bankName: String,
    val subtitle: String,
    val note: String?,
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MealBajarScreen(
    bundle: LedgerDataBundle,
    selectedYearMonth: String,
    isRefreshing: Boolean = false,
    onRefresh: () -> Unit = {},
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onQuickAddMeal: () -> Unit,
    onQuickAddBajar: () -> Unit,
) {
    val strings = rememberAppStrings()
    val currentLanguage = LocalAppLanguage.current
    val isDark = LocalIsDarkTheme.current
    val mealTint = adaptiveMealColor(isDark)
    val bajarTint = adaptiveBajarColor(isDark)
    val incomeTint = adaptiveIncomeColor(isDark)
    val mealBadgeBg = adaptiveBadgeBg(MealTealBg, mealTint, isDark)
    val bajarBadgeBg = adaptiveBadgeBg(BajarAmberBg, bajarTint, isDark)
    val incomeBadgeBg = adaptiveBadgeBg(IncomeGreenBg, incomeTint, isDark)

    var subTab by remember { mutableIntStateOf(0) } // 0 = Meals, 1 = Bajar
    var selectedMeal by remember { mutableStateOf<MealRowDisplay?>(null) }
    var selectedBajar by remember { mutableStateOf<BajarRowDisplay?>(null) }

    val summary = remember(bundle.meals, bundle.bajar, selectedYearMonth, currentLanguage, strings) {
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
                val bStr = DateUtils.formatMealCount(m.breakfastCount)
                val lStr = DateUtils.formatMealCount(m.lunchCount)
                val dStr = DateUtils.formatMealCount(m.dinnerCount)
                mList.add(
                    MealRowDisplay(
                        id = m.id,
                        dateLabel = DateUtils.epochDayToDisplayDate(m.dateEpochDay),
                        breakfastLabel = bStr,
                        lunchLabel = lStr,
                        dinnerLabel = dStr,
                        detailLabel = "B: $bStr  •  L: $lStr  •  D: $dStr",
                        totalLabel = "${DateUtils.formatMealCount(m.totalMeals)} ${strings.mealsUnit}",
                        note = m.note?.trim()?.takeIf { it.isNotEmpty() }
                    )
                )
            }
        }
        val bList = ArrayList<BajarRowDisplay>()
        var bajarSum = 0.0
        for (b in bundle.bajar) {
            if (b.yearMonth == selectedYearMonth) {
                bajarSum += b.amount
                bList.add(
                    BajarRowDisplay(
                        id = b.id,
                        title = b.itemTitle,
                        dateLabel = DateUtils.epochDayToDisplayDate(b.dateEpochDay),
                        bankName = b.bankName.ifBlank { "No Bank" },
                        subtitle = "${DateUtils.epochDayToShortDate(b.dateEpochDay)} • ${b.bankName}",
                        note = b.quantityNote?.trim()?.takeIf { it.isNotEmpty() },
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
            breakfastLabel = "B: ${DateUtils.formatMealCount(breakfastSum)}",
            lunchLabel = "L: ${DateUtils.formatMealCount(lunchSum)}",
            dinnerLabel = "D: ${DateUtils.formatMealCount(dinnerSum)}",
            mealsTabLabel = "${strings.mealCountsTab} (${mList.size})",
            bajarTabLabel = "${strings.bajarExpensesTab} (${bList.size})",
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
            val pillAccent = if (subTab == 0) mealTint else bajarTint
            val pillBg = if (subTab == 0) mealBadgeBg else bajarBadgeBg
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                    FastText(strings.mealAndBajarTitle, MaterialTheme.typography.headlineMedium, titleColor)
                    FastText(
                        text = strings.mealAndBajarSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = mutedColor
                    )
                }
                Surface(
                    onClick = {
                        if (subTab == 0) onQuickAddMeal() else onQuickAddBajar()
                    },
                    color = pillBg,
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, pillAccent.copy(alpha = 0.28f)),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .heightIn(min = 44.dp)
                        .testTag("meal_bajar_quick_add")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = if (subTab == 0) "Add Meal" else "Add Bajar",
                            tint = pillAccent,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        FastText(
                            text = if (subTab == 0) strings.tabMeal else strings.tabBajar,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = pillAccent
                        )
                    }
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
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SummaryBadge(
                        label = strings.totalMeals,
                        value = summary.totalMealsLabel,
                        fg = mealTint,
                        bg = mealBadgeBg,
                        metrics = cardMetrics,
                        modifier = Modifier.weight(1f)
                    )
                    SummaryBadge(
                        label = strings.bajarCost,
                        value = summary.totalBajarCostLabel,
                        fg = bajarTint,
                        bg = bajarBadgeBg,
                        metrics = cardMetrics,
                        modifier = Modifier.weight(1f)
                    )
                    SummaryBadge(
                        label = strings.mealRate,
                        value = summary.mealRateLabel,
                        fg = incomeTint,
                        bg = incomeBadgeBg,
                        metrics = cardMetrics,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AutoFitAmountText(
                        text = summary.breakfastLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = mutedColor,
                        minFontSize = 9.5.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                    AutoFitAmountText(
                        text = summary.lunchLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = mutedColor,
                        minFontSize = 9.5.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                    AutoFitAmountText(
                        text = summary.dinnerLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = mutedColor,
                        minFontSize = 9.5.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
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
                            .heightIn(min = 74.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .drawBehind {
                                drawRoundRect(color = surfaceColor, cornerRadius = cardMetrics.corner16)
                                drawRoundRect(color = borderColor, cornerRadius = cardMetrics.corner16, style = cardMetrics.stroke1)
                                drawLeftBadgeWithPainter(
                                    badgeLeftPx = cardMetrics.badgeLeft14Px,
                                    badgeSize = cardMetrics.badgeSize44,
                                    badgeCorner = cardMetrics.corner12,
                                    badgeBg = mealBadgeBg,
                                    painter = mealPainter,
                                    iconSize = cardMetrics.iconSize24,
                                    iconFilter = MealColorFilter
                                )
                            }
                            .clickable(
                                interactionSource = null,
                                indication = InstantPressIndication,
                                role = Role.Button,
                                onClick = { selectedMeal = meal }
                            )
                            .padding(start = 70.dp, top = 12.dp, bottom = 12.dp, end = 14.dp)
                            .testTag("meal_entry_${meal.id}"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            FastText(
                                text = meal.dateLabel,
                                style = MaterialTheme.typography.titleSmall,
                                color = titleColor
                            )
                            FastText(
                                text = meal.detailLabel,
                                style = MaterialTheme.typography.bodySmall,
                                color = mutedColor
                            )
                            if (meal.note != null) {
                                FastText(
                                    text = "Note: ${meal.note}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = mealTint
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        AutoFitAmountText(
                            text = meal.totalLabel,
                            style = MonoTitleSmallBold,
                            color = mealTint,
                            minFontSize = 9.5.sp,
                            textAlign = TextAlign.End,
                            modifier = Modifier.widthIn(max = 112.dp)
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
                            .heightIn(min = 74.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .drawBehind {
                                drawRoundRect(color = surfaceColor, cornerRadius = cardMetrics.corner16)
                                drawRoundRect(color = borderColor, cornerRadius = cardMetrics.corner16, style = cardMetrics.stroke1)
                                drawLeftBadgeWithPainter(
                                    badgeLeftPx = cardMetrics.badgeLeft14Px,
                                    badgeSize = cardMetrics.badgeSize44,
                                    badgeCorner = cardMetrics.corner12,
                                    badgeBg = bajarBadgeBg,
                                    painter = bajarPainter,
                                    iconSize = cardMetrics.iconSize24,
                                    iconFilter = BajarColorFilter
                                )
                            }
                            .clickable(
                                interactionSource = null,
                                indication = InstantPressIndication,
                                role = Role.Button,
                                onClick = { selectedBajar = bajar }
                            )
                            .padding(start = 70.dp, top = 12.dp, bottom = 12.dp, end = 14.dp)
                            .testTag("bajar_entry_${bajar.id}"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            FastText(
                                text = bajar.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = titleColor
                            )
                            FastText(
                                text = bajar.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = mutedColor
                            )
                            if (bajar.note != null) {
                                FastText(
                                    text = "Note: ${bajar.note}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = bajarTint
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        AutoFitAmountText(
                            text = bajar.amountLabel,
                            style = MonoTitleSmallBold,
                            color = bajarTint,
                            minFontSize = 9.5.sp,
                            textAlign = TextAlign.End,
                            modifier = Modifier.widthIn(max = 118.dp)
                        )
                    }
                }
            }
        }
        }
    }

    selectedMeal?.let { meal ->
        AdaptiveModalDialog(
            onDismissRequest = { selectedMeal = null },
            maxWidth = 480.dp,
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Restaurant,
                        contentDescription = null,
                        tint = MealTeal,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Meal Entry Details", style = MaterialTheme.typography.titleMedium)
                }
            },
            content = {
                MealDetailLine("Date", meal.dateLabel)
                HorizontalDivider()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MealCountMiniPill("Breakfast", meal.breakfastLabel, Modifier.weight(1f))
                    MealCountMiniPill("Lunch", meal.lunchLabel, Modifier.weight(1f))
                    MealCountMiniPill("Dinner", meal.dinnerLabel, Modifier.weight(1f))
                }
                Surface(
                    color = mealBadgeBg,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(strings.totalMeals, style = MaterialTheme.typography.labelLarge, color = mealTint)
                        Text(meal.totalLabel, style = MonoTitleSmallBold, color = mealTint)
                    }
                }
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Note",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = meal.note ?: "No note added for this entry.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (meal.note != null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            buttons = {
                TextButton(
                    onClick = { selectedMeal = null },
                    modifier = Modifier.testTag("close_meal_details_button")
                ) {
                    Text(strings.closeLabel)
                }
            }
        )
    }

    selectedBajar?.let { bajar ->
        AdaptiveModalDialog(
            onDismissRequest = { selectedBajar = null },
            maxWidth = 480.dp,
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.ShoppingBasket,
                        contentDescription = null,
                        tint = bajarTint,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Bajar Expense Details", style = MaterialTheme.typography.titleMedium)
                }
            },
            content = {
                MealDetailLine(strings.bajarItems, bajar.title)
                MealDetailLine(strings.entryDate, bajar.dateLabel)
                MealDetailLine(strings.accountSection, bajar.bankName)
                Surface(
                    color = bajarBadgeBg,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(strings.amountLabel, style = MaterialTheme.typography.labelLarge, color = bajarTint)
                        Text(bajar.amountLabel, style = MonoTitleSmallBold, color = bajarTint)
                    }
                }
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Quantity / Note",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = bajar.note ?: "No details or note added.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (bajar.note != null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            buttons = {
                TextButton(
                    onClick = { selectedBajar = null },
                    modifier = Modifier.testTag("close_bajar_details_button")
                ) {
                    Text(strings.closeLabel)
                }
            }
        )
    }
}

@Composable
private fun MealDetailLine(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(end = 12.dp)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun MealCountMiniPill(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
        shape = RoundedCornerShape(10.dp),
        modifier = modifier
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp)
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(modifier = Modifier.height(2.dp))
            Text(value, style = MonoTitleSmallBold, color = MealTeal)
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
            .padding(horizontal = 10.dp, vertical = 11.dp)
    ) {
        AutoFitAmountText(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = fg,
            minFontSize = 9.5.sp,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(3.dp))
        AutoFitAmountText(
            text = value,
            style = MonoTitleMediumBold,
            color = fg,
            minFontSize = 9.5.sp,
            modifier = Modifier.fillMaxWidth()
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
