package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.ShoppingBasket
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.BankAccount
import com.example.model.BankAccountType
import com.example.model.BankSummary
import com.example.model.TransactionType
import com.example.model.epochMillisFast
import com.example.ui.components.AddEditBankDialog
import com.example.ui.components.MonthSelectorBar
import com.example.ui.components.bankTypeIcon
import com.example.ui.theme.BajarAmber
import com.example.ui.theme.BajarAmberBg
import com.example.ui.theme.EmeraldDeep
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.ExpenseCoral
import com.example.ui.theme.ExpenseCoralBg
import com.example.ui.theme.IncomeGreen
import com.example.ui.theme.IncomeGreenBg
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.MealTeal
import com.example.ui.theme.MealTealBg
import com.example.ui.theme.bankAccentColors
import com.example.util.DateUtils
import com.example.viewmodel.LedgerDataBundle

private data class DashboardMonthlyStats(
    val income: Double,
    val generalExpense: Double,
    val bajarExpense: Double,
    val totalMeals: Double,
    val mealDaysCount: Int,
    val bajarTripsCount: Int,
) {
    val totalExpense: Double get() = generalExpense + bajarExpense
    val net: Double get() = income - totalExpense
    val mealRate: Double get() = if (totalMeals > 0.0) bajarExpense / totalMeals else 0.0
}

private sealed interface RecentFeedItem {
    val epochDay: Long
    val createdMillis: Long
    val key: String

    data class Tx(
        val title: String,
        val subtitle: String,
        val amount: Double,
        val isIncome: Boolean,
        override val epochDay: Long,
        override val createdMillis: Long,
        override val key: String,
    ) : RecentFeedItem

    data class Bajar(
        val title: String,
        val subtitle: String,
        val amount: Double,
        override val epochDay: Long,
        override val createdMillis: Long,
        override val key: String,
    ) : RecentFeedItem

    data class Meal(
        val totalMeals: Double,
        val detail: String,
        override val epochDay: Long,
        override val createdMillis: Long,
        override val key: String,
    ) : RecentFeedItem
}

@Composable
fun DashboardScreen(
    bundle: LedgerDataBundle,
    selectedYearMonth: String,
    userName: String?,
    hasSheetsConfigured: Boolean,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onAddBank: (String, BankAccountType, Double, String) -> Unit,
    onUpdateBank: (String, String, BankAccountType, Double, String) -> Unit,
    onOpenEntry: () -> Unit,
    onOpenMeals: () -> Unit,
    onOpenSheetsDialog: () -> Unit,
    onSignOut: () -> Unit,
) {
    var showBankDialog by remember { mutableStateOf(false) }
    var editingBank by remember { mutableStateOf<BankAccount?>(null) }

    val stats = remember(bundle.transactions, bundle.bajar, bundle.meals, selectedYearMonth) {
        var income = 0.0
        var genExp = 0.0
        for (tx in bundle.transactions) {
            if (tx.yearMonth == selectedYearMonth) {
                if (tx.type == TransactionType.INCOME.name) income += tx.amount else genExp += tx.amount
            }
        }
        var bajarExp = 0.0
        var bajarCount = 0
        for (b in bundle.bajar) {
            if (b.yearMonth == selectedYearMonth) {
                bajarExp += b.amount
                bajarCount++
            }
        }
        var mealsSum = 0.0
        var mealCount = 0
        for (m in bundle.meals) {
            if (m.yearMonth == selectedYearMonth) {
                mealsSum += m.totalMeals
                mealCount++
            }
        }
        DashboardMonthlyStats(
            income = income,
            generalExpense = genExp,
            bajarExpense = bajarExp,
            totalMeals = mealsSum,
            mealDaysCount = mealCount,
            bajarTripsCount = bajarCount,
        )
    }
    val monthIncome = stats.income
    val monthGeneralExpense = stats.generalExpense
    val monthBajarExpense = stats.bajarExpense
    val monthTotalExpense = stats.totalExpense
    val monthNet = stats.net
    val totalMeals = stats.totalMeals
    val mealRate = stats.mealRate

    val recentItems = remember(bundle.transactions, bundle.bajar, bundle.meals) {
        val list = ArrayList<RecentFeedItem>(14)
        bundle.transactions.take(6).forEach { tx ->
            list += RecentFeedItem.Tx(
                title = tx.category,
                subtitle = "${tx.bankName}${if (!tx.note.isNullOrBlank()) " • ${tx.note}" else ""}",
                amount = tx.amount,
                isIncome = tx.type == TransactionType.INCOME.name,
                epochDay = tx.dateEpochDay,
                createdMillis = tx.createdAt.epochMillisFast,
                key = "tx_${tx.id}"
            )
        }
        bundle.bajar.take(4).forEach { b ->
            list += RecentFeedItem.Bajar(
                title = b.itemTitle,
                subtitle = "Bajar • ${b.bankName}",
                amount = b.amount,
                epochDay = b.dateEpochDay,
                createdMillis = b.createdAt.epochMillisFast,
                key = "bajar_${b.id}"
            )
        }
        bundle.meals.take(4).forEach { m ->
            list += RecentFeedItem.Meal(
                totalMeals = m.totalMeals,
                detail = "B:${DateUtils.formatMealCount(m.breakfastCount)} • L:${DateUtils.formatMealCount(m.lunchCount)} • D:${DateUtils.formatMealCount(m.dinnerCount)}",
                epochDay = m.dateEpochDay,
                createdMillis = m.createdAt.epochMillisFast,
                key = "meal_${m.id}"
            )
        }
        list.sortedWith(
            compareByDescending<RecentFeedItem> { it.epochDay }
                .thenByDescending { it.createdMillis }
        ).take(8)
    }

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        // Top Editorial Bar
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (!userName.isNullOrBlank()) "Hi, ${userName.substringBefore(" ")}" else "Nazmun Manager",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Your financial & meal command center",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        color = if (hasSheetsConfigured) IncomeGreenBg else MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onOpenSheetsDialog() }
                            .testTag("dashboard_sheets_button")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.TableChart,
                                contentDescription = "Google Sheets Sync",
                                tint = if (hasSheetsConfigured) IncomeGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Sheets",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (hasSheetsConfigured) IncomeGreen else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    IconButton(
                        onClick = onSignOut,
                        modifier = Modifier.testTag("sign_out_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Logout,
                            contentDescription = "Sign out",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Month Selector
        item {
            MonthSelectorBar(
                yearMonth = selectedYearMonth,
                onPrevMonth = onPrevMonth,
                onNextMonth = onNextMonth,
                modifier = Modifier.fillMaxWidth()
            )
        }

        // Hero Net Balance Card
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(
                        Brush.linearGradient(listOf(EmeraldDeep, EmeraldPrimary))
                    )
                    .drawBehind {
                        drawCircle(
                            color = Color.White.copy(alpha = 0.08f),
                            radius = size.minDimension * 0.55f,
                            center = Offset(size.width * 0.92f, size.height * 0.15f)
                        )
                        drawCircle(
                            color = Color.White.copy(alpha = 0.05f),
                            radius = size.minDimension * 0.35f,
                            center = Offset(size.width * 0.1f, size.height * 0.95f)
                        )
                    }
                    .padding(20.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Total Balance Across ${bundle.banks.size} Bank(s)",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White.copy(alpha = 0.8f)
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = DateUtils.formatMoney(bundle.totalBalanceAllBanks),
                                style = MaterialTheme.typography.displaySmall.copy(
                                    fontFamily = JetBrainsMono,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = Color.White
                            )
                        }
                        FilledTonalButton(
                            onClick = onOpenEntry,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.testTag("hero_quick_entry_button")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Entry")
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        HeroStatPill(
                            label = "Month Income",
                            value = DateUtils.formatMoney(monthIncome),
                            modifier = Modifier.weight(1f)
                        )
                        HeroStatPill(
                            label = "Month Khoroch",
                            value = DateUtils.formatMoney(monthTotalExpense),
                            modifier = Modifier.weight(1f)
                        )
                        HeroStatPill(
                            label = "Net",
                            value = DateUtils.formatMoney(monthNet, showSign = true),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Multi-Bank Balances Section
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Banks & Wallets",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    TextButton(
                        onClick = {
                            editingBank = null
                            showBankDialog = true
                        },
                        modifier = Modifier.testTag("dashboard_add_bank_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Add Bank")
                    }
                }

                if (bundle.bankSummaries.isEmpty()) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                editingBank = null
                                showBankDialog = true
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = CircleShape,
                                modifier = Modifier.size(44.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Rounded.Add, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text("Add your first Bank or Wallet", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "Create Cash, bKash, Nagad, or Bank accounts to auto-track balances.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(bundle.bankSummaries, key = { it.bank.id }) { summary ->
                            BankAccountCard(
                                summary = summary,
                                onClick = {
                                    editingBank = summary.bank
                                    showBankDialog = true
                                }
                            )
                        }
                    }
                }
            }
        }

        // Separate Monthly Cashflow Breakdown Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Monthly Expense Breakdown",
                        style = MaterialTheme.typography.titleMedium
                    )
                    val denominator = maxOf(monthIncome, monthTotalExpense, 1.0)
                    BreakdownProgressRow(
                        label = "General Khoroch",
                        amount = monthGeneralExpense,
                        progress = (monthGeneralExpense / denominator).toFloat().coerceIn(0f, 1f),
                        color = ExpenseCoral
                    )
                    BreakdownProgressRow(
                        label = "Bajar Khoroch",
                        amount = monthBajarExpense,
                        progress = (monthBajarExpense / denominator).toFloat().coerceIn(0f, 1f),
                        color = BajarAmber
                    )
                    BreakdownProgressRow(
                        label = "Income Received",
                        amount = monthIncome,
                        progress = (monthIncome / denominator).toFloat().coerceIn(0f, 1f),
                        color = IncomeGreen
                    )
                }
            }
        }

        // Separate Meal & Bajar Hishab Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .clickable { onOpenMeals() }
                    .testTag("dashboard_meal_card")
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                color = MealTealBg,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.size(38.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Rounded.Restaurant, contentDescription = null, tint = MealTeal)
                                }
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text("Meal & Bajar Hishab", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "${stats.mealDaysCount} meal days • ${stats.bajarTripsCount} bajar trips",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        TextButton(onClick = onOpenMeals) {
                            Text("View All")
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MiniMetricTile(
                            label = "Total Meals",
                            value = DateUtils.formatMealCount(totalMeals),
                            accentColor = MealTeal,
                            bgColor = MealTealBg,
                            modifier = Modifier.weight(1f)
                        )
                        MiniMetricTile(
                            label = "Bajar Cost",
                            value = DateUtils.formatMoney(monthBajarExpense),
                            accentColor = BajarAmber,
                            bgColor = BajarAmberBg,
                            modifier = Modifier.weight(1f)
                        )
                        MiniMetricTile(
                            label = "Meal Rate",
                            value = if (totalMeals > 0) DateUtils.formatMoney(mealRate) else "৳ 0",
                            accentColor = EmeraldPrimary,
                            bgColor = IncomeGreenBg,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Recent Activity Header
        item {
            Text(
                text = "Recent Activity",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        if (recentItems.isEmpty()) {
            item {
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
                        Text("No entries yet", style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            "Tap Entry below to add your first Income, Khoroch, Meal, or Bajar.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(
                items = recentItems,
                key = { it.key },
                contentType = { item ->
                    when (item) {
                        is RecentFeedItem.Tx -> "tx"
                        is RecentFeedItem.Bajar -> "bajar"
                        is RecentFeedItem.Meal -> "meal"
                    }
                }
            ) { item ->
                RecentItemRow(item)
            }
        }
    }

    if (showBankDialog) {
        AddEditBankDialog(
            initialBank = editingBank,
            onDismiss = { showBankDialog = false },
            onSave = { name, type, openingBalance, colorKey ->
                val target = editingBank
                if (target == null) {
                    onAddBank(name, type, openingBalance, colorKey)
                } else {
                    onUpdateBank(target.id, name, type, openingBalance, colorKey)
                }
                showBankDialog = false
            }
        )
    }
}

@Composable
private fun HeroStatPill(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        color = Color.White.copy(alpha = 0.14f),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.8f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontFamily = JetBrainsMono,
                    fontWeight = FontWeight.Bold
                ),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun BankAccountCard(summary: BankSummary, onClick: () -> Unit) {
    val (start, end) = bankAccentColors(summary.bank.accentColorKey)
    Box(
        modifier = Modifier
            .width(196.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(Brush.linearGradient(listOf(start, end)))
            .clickable { onClick() }
            .padding(16.dp)
            .testTag("bank_card_${summary.bank.id}")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = Color.White.copy(alpha = 0.2f),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = BankAccountType.fromRaw(summary.bank.accountType).label,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                Icon(
                    imageVector = bankTypeIcon(summary.bank.accountType),
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.9f),
                    modifier = Modifier.size(20.dp)
                )
            }

            Text(
                text = summary.bank.name,
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = DateUtils.formatMoney(summary.currentBalance),
                style = MaterialTheme.typography.titleLarge.copy(
                    fontFamily = JetBrainsMono,
                    fontWeight = FontWeight.Bold
                ),
                color = Color.White
            )
            Text(
                text = "+${DateUtils.formatMoney(summary.totalIncome)}  -${DateUtils.formatMoney(summary.totalGeneralExpense + summary.totalBajarExpense)}",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.85f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun BreakdownProgressRow(
    label: String,
    amount: Double,
    progress: Float,
    color: Color,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, style = MaterialTheme.typography.bodyMedium)
            Text(
                text = DateUtils.formatMoney(amount),
                style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMono),
                color = color
            )
        }
        LinearProgressIndicator(
            progress = { progress },
            color = color,
            trackColor = color.copy(alpha = 0.15f),
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp))
        )
    }
}

@Composable
private fun MiniMetricTile(
    label: String,
    value: String,
    accentColor: Color,
    bgColor: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = bgColor,
        shape = RoundedCornerShape(14.dp),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = accentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = JetBrainsMono,
                    fontWeight = FontWeight.Bold
                ),
                color = accentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun RecentItemRow(item: RecentFeedItem) {
    val (icon, tint, bg) = when (item) {
        is RecentFeedItem.Tx -> if (item.isIncome) {
            Triple(Icons.Rounded.ArrowDownward, IncomeGreen, IncomeGreenBg)
        } else {
            Triple(Icons.Rounded.ArrowUpward, ExpenseCoral, ExpenseCoralBg)
        }
        is RecentFeedItem.Bajar -> Triple(Icons.Rounded.ShoppingBasket, BajarAmber, BajarAmberBg)
        is RecentFeedItem.Meal -> Triple(Icons.Rounded.Restaurant, MealTeal, MealTealBg)
    }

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
                color = bg,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.size(42.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, tint = tint)
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = when (item) {
                        is RecentFeedItem.Tx -> item.title
                        is RecentFeedItem.Bajar -> item.title
                        is RecentFeedItem.Meal -> "Daily Meal Count"
                    },
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = when (item) {
                        is RecentFeedItem.Tx -> "${DateUtils.epochDayToShortDate(item.epochDay)} • ${item.subtitle}"
                        is RecentFeedItem.Bajar -> "${DateUtils.epochDayToShortDate(item.epochDay)} • ${item.subtitle}"
                        is RecentFeedItem.Meal -> "${DateUtils.epochDayToShortDate(item.epochDay)} • ${item.detail}"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = when (item) {
                    is RecentFeedItem.Tx -> if (item.isIncome) "+${DateUtils.formatMoney(item.amount)}" else "-${DateUtils.formatMoney(item.amount)}"
                    is RecentFeedItem.Bajar -> "-${DateUtils.formatMoney(item.amount)}"
                    is RecentFeedItem.Meal -> "${DateUtils.formatMealCount(item.totalMeals)} meals"
                },
                style = MaterialTheme.typography.titleSmall.copy(
                    fontFamily = JetBrainsMono,
                    fontWeight = FontWeight.Bold
                ),
                color = tint
            )
        }
    }
}
