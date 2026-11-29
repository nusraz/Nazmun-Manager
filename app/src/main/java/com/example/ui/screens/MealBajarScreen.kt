package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.ShoppingBasket
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.components.MonthSelectorBar
import com.example.ui.theme.BajarAmber
import com.example.ui.theme.BajarAmberBg
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.IncomeGreenBg
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.MealTeal
import com.example.ui.theme.MealTealBg
import com.example.util.DateUtils
import com.example.viewmodel.LedgerDataBundle

private data class MealBajarMonthlySummary(
    val monthMeals: List<com.example.model.MealLog>,
    val monthBajar: List<com.example.model.BajarLog>,
    val totalMeals: Double,
    val totalBreakfast: Double,
    val totalLunch: Double,
    val totalDinner: Double,
    val totalBajarCost: Double,
) {
    val mealRate: Double get() = if (totalMeals > 0.0) totalBajarCost / totalMeals else 0.0
}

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
        val mList = ArrayList<com.example.model.MealLog>()
        var mealsSum = 0.0
        var breakfastSum = 0.0
        var lunchSum = 0.0
        var dinnerSum = 0.0
        for (m in bundle.meals) {
            if (m.yearMonth == selectedYearMonth) {
                mList.add(m)
                mealsSum += m.totalMeals
                breakfastSum += m.breakfastCount
                lunchSum += m.lunchCount
                dinnerSum += m.dinnerCount
            }
        }
        val bList = ArrayList<com.example.model.BajarLog>()
        var bajarSum = 0.0
        for (b in bundle.bajar) {
            if (b.yearMonth == selectedYearMonth) {
                bList.add(b)
                bajarSum += b.amount
            }
        }
        MealBajarMonthlySummary(
            monthMeals = mList,
            monthBajar = bList,
            totalMeals = mealsSum,
            totalBreakfast = breakfastSum,
            totalLunch = lunchSum,
            totalDinner = dinnerSum,
            totalBajarCost = bajarSum,
        )
    }
    val monthMeals = summary.monthMeals
    val monthBajar = summary.monthBajar
    val totalMeals = summary.totalMeals
    val totalBreakfast = summary.totalBreakfast
    val totalLunch = summary.totalLunch
    val totalDinner = summary.totalDinner
    val totalBajarCost = summary.totalBajarCost
    val mealRate = summary.mealRate

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Meal & Bajar", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        text = "Month-wise count, bajar cost & per-meal rate",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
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

        item {
            MonthSelectorBar(
                yearMonth = selectedYearMonth,
                onPrevMonth = onPrevMonth,
                onNextMonth = onNextMonth,
                modifier = Modifier.fillMaxWidth()
            )
        }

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
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SummaryBadge(
                            label = "Total Meals",
                            value = DateUtils.formatMealCount(totalMeals),
                            fg = MealTeal,
                            bg = MealTealBg,
                            modifier = Modifier.weight(1f)
                        )
                        SummaryBadge(
                            label = "Bajar Cost",
                            value = DateUtils.formatMoney(totalBajarCost),
                            fg = BajarAmber,
                            bg = BajarAmberBg,
                            modifier = Modifier.weight(1f)
                        )
                        SummaryBadge(
                            label = "Meal Rate",
                            value = DateUtils.formatMoney(mealRate),
                            fg = EmeraldPrimary,
                            bg = IncomeGreenBg,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        Text(
                            text = "Breakfast: ${DateUtils.formatMealCount(totalBreakfast)}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Lunch: ${DateUtils.formatMealCount(totalLunch)}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Dinner: ${DateUtils.formatMealCount(totalDinner)}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        item {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                val options = listOf("Meal Counts (${monthMeals.size})", "Bajar Khoroch (${monthBajar.size})")
                options.forEachIndexed { index, title ->
                    SegmentedButton(
                        selected = subTab == index,
                        onClick = { subTab = index },
                        shape = SegmentedButtonDefaults.itemShape(index, options.size),
                        modifier = Modifier.testTag("meal_bajar_tab_$index")
                    ) {
                        Text(title)
                    }
                }
            }
        }

        if (subTab == 0) {
            if (monthMeals.isEmpty()) {
                item {
                    EmptyMealBajarCard(
                        title = "No meals logged for ${DateUtils.yearMonthToDisplay(selectedYearMonth)}",
                        subtitle = "Tap + Meal to record Breakfast, Lunch, and Dinner counts."
                    )
                }
            } else {
                items(monthMeals, key = { it.id }, contentType = { "meal" }) { meal ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                color = MealTealBg,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.size(44.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Rounded.Restaurant, contentDescription = null, tint = MealTeal)
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = DateUtils.epochDayToDisplayDate(meal.dateEpochDay),
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = "B: ${DateUtils.formatMealCount(meal.breakfastCount)}  •  L: ${DateUtils.formatMealCount(meal.lunchCount)}  •  D: ${DateUtils.formatMealCount(meal.dinnerCount)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (!meal.note.isNullOrBlank()) {
                                    Text(
                                        text = meal.note,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MealTeal
                                    )
                                }
                            }
                            Text(
                                text = "${DateUtils.formatMealCount(meal.totalMeals)} meals",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontFamily = JetBrainsMono,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = MealTeal
                            )
                        }
                    }
                }
            }
        } else {
            if (monthBajar.isEmpty()) {
                item {
                    EmptyMealBajarCard(
                        title = "No bajar logged for ${DateUtils.yearMonthToDisplay(selectedYearMonth)}",
                        subtitle = "Tap + Bajar to record market/grocery expenses and link a bank."
                    )
                }
            } else {
                items(monthBajar, key = { it.id }, contentType = { "bajar" }) { bajar ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                color = BajarAmberBg,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.size(44.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Rounded.ShoppingBasket, contentDescription = null, tint = BajarAmber)
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = bajar.itemTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${DateUtils.epochDayToShortDate(bajar.dateEpochDay)} • ${bajar.bankName}" +
                                        if (!bajar.quantityNote.isNullOrBlank()) " • ${bajar.quantityNote}" else "",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = DateUtils.formatMoney(bajar.amount),
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontFamily = JetBrainsMono,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = BajarAmber
                            )
                        }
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
    modifier: Modifier = Modifier,
) {
    Surface(
        color = bg,
        shape = RoundedCornerShape(14.dp),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = fg)
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = JetBrainsMono,
                    fontWeight = FontWeight.Bold
                ),
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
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
