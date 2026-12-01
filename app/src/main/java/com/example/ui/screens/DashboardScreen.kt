package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.ShoppingBasket
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.BankAccount
import com.example.model.BankAccountType
import com.example.model.TransactionType
import com.example.model.epochMillisFast
import com.example.ui.components.AddEditBankDialog
import com.example.ui.components.AutoFitAmountText
import com.example.ui.components.BajarColorFilter
import com.example.ui.components.ExpenseColorFilter
import com.example.ui.components.FastCardMetrics
import com.example.ui.components.FastProgressBar
import com.example.ui.components.FastText
import com.example.ui.components.IncomeColorFilter
import com.example.ui.components.InstantPressIndication
import com.example.ui.components.MealColorFilter
import com.example.ui.components.MonthSelectorBar
import com.example.ui.components.bankTypeIcon
import com.example.ui.components.drawLeftBadgeWithPainter
import com.example.ui.components.fastBgRect
import com.example.ui.components.fastCardSurface
import com.example.ui.components.fastRoundedBg
import com.example.ui.components.rememberFastCardMetrics
import com.example.ui.components.rememberSilkyFlingBehavior
import com.example.ui.components.rememberSmoothScrollConnection
import com.example.ui.theme.BajarAmber
import com.example.ui.theme.BajarAmberBg
import com.example.ui.theme.EmeraldDeep
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.ExpenseCoral
import com.example.ui.theme.ExpenseCoralBg
import com.example.ui.theme.IncomeGreen
import com.example.ui.theme.IncomeGreenBg
import com.example.ui.theme.MealTeal
import com.example.ui.theme.MealTealBg
import com.example.ui.theme.MonoDisplaySmallBold
import com.example.ui.theme.MonoLabelLargeBold
import com.example.ui.theme.MonoTitleLargeBold
import com.example.ui.theme.MonoTitleMediumBold
import com.example.ui.theme.MonoTitleSmallBold
import com.example.ui.theme.bankAccentColors
import com.example.util.DateUtils
import com.example.viewmodel.LedgerDataBundle

private val HeroGradientBrush = Brush.linearGradient(listOf(EmeraldDeep, EmeraldPrimary))
private val HeroCardShape = RoundedCornerShape(24.dp)
private val BankCardShape = RoundedCornerShape(20.dp)
private val HeroOverlayWhite = Color.White.copy(alpha = 0.14f)
private val HeroBadgeWhite = Color.White.copy(alpha = 0.2f)
private val HeroCircleLight = Color.White.copy(alpha = 0.08f)
private val HeroCircleSoft = Color.White.copy(alpha = 0.05f)

@Immutable
private data class DashboardMonthlyStats(
    val formattedIncome: String,
    val formattedGeneralExpense: String,
    val formattedBajarExpense: String,
    val formattedTotalExpense: String,
    val formattedNet: String,
    val formattedTotalMeals: String,
    val formattedMealRate: String,
    val mealSubLabel: String,
    val incomeProgress: Float,
    val generalExpenseProgress: Float,
    val bajarExpenseProgress: Float,
)

@Immutable
private data class DashboardBankCardItem(
    val bank: BankAccount,
    val typeLabel: String,
    val formattedBalance: String,
    val formattedFlowSummary: String,
)

@Immutable
private sealed interface RecentFeedItem {
    val epochDay: Long
    val createdMillis: Long
    val key: String
    val displayTitle: String
    val displaySubtitle: String
    val displayAmount: String

    @Immutable
    data class Tx(
        val isIncome: Boolean,
        override val displayTitle: String,
        override val displaySubtitle: String,
        override val displayAmount: String,
        override val epochDay: Long,
        override val createdMillis: Long,
        override val key: String,
    ) : RecentFeedItem

    @Immutable
    data class Bajar(
        override val displayTitle: String,
        override val displaySubtitle: String,
        override val displayAmount: String,
        override val epochDay: Long,
        override val createdMillis: Long,
        override val key: String,
    ) : RecentFeedItem

    @Immutable
    data class Meal(
        override val displayTitle: String,
        override val displaySubtitle: String,
        override val displayAmount: String,
        override val epochDay: Long,
        override val createdMillis: Long,
        override val key: String,
    ) : RecentFeedItem

    @Immutable
    data class Transfer(
        override val displayTitle: String,
        override val displaySubtitle: String,
        override val displayAmount: String,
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

    val totalBalanceFormatted = remember(bundle.totalBalanceAllBanks) {
        DateUtils.formatMoney(bundle.totalBalanceAllBanks)
    }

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
        val totalExpense = genExp + bajarExp
        val net = income - totalExpense
        val mealRate = if (mealsSum > 0.0) bajarExp / mealsSum else 0.0
        val denominator = maxOf(income, totalExpense, 1.0)
        DashboardMonthlyStats(
            formattedIncome = DateUtils.formatMoney(income),
            formattedGeneralExpense = DateUtils.formatMoney(genExp),
            formattedBajarExpense = DateUtils.formatMoney(bajarExp),
            formattedTotalExpense = DateUtils.formatMoney(totalExpense),
            formattedNet = DateUtils.formatMoney(net, showSign = true),
            formattedTotalMeals = DateUtils.formatMealCount(mealsSum),
            formattedMealRate = if (mealsSum > 0.0) DateUtils.formatMoney(mealRate) else "৳ 0",
            mealSubLabel = "$mealCount meal days • $bajarCount bajar trips",
            incomeProgress = (income / denominator).toFloat().coerceIn(0f, 1f),
            generalExpenseProgress = (genExp / denominator).toFloat().coerceIn(0f, 1f),
            bajarExpenseProgress = (bajarExp / denominator).toFloat().coerceIn(0f, 1f),
        )
    }

    val bankCardItems = remember(bundle.bankSummaries) {
        bundle.bankSummaries.map { summary ->
            DashboardBankCardItem(
                bank = summary.bank,
                typeLabel = BankAccountType.fromRaw(summary.bank.accountType).label,
                formattedBalance = DateUtils.formatMoney(summary.currentBalance),
                formattedFlowSummary = "+${DateUtils.formatMoney(summary.totalIncome)}  -${DateUtils.formatMoney(summary.totalGeneralExpense + summary.totalBajarExpense)}",
            )
        }
    }

    val recentItems = remember(bundle.transactions, bundle.bajar, bundle.meals, bundle.transfers) {
        val list = ArrayList<RecentFeedItem>(18)
        bundle.transactions.take(6).forEach { tx ->
            val isInc = tx.type == TransactionType.INCOME.name
            val shortDate = DateUtils.epochDayToShortDate(tx.dateEpochDay)
            val sub = if (!tx.note.isNullOrBlank()) "$shortDate • ${tx.bankName} • ${tx.note}" else "$shortDate • ${tx.bankName}"
            val amt = DateUtils.formatMoney(tx.amount)
            list += RecentFeedItem.Tx(
                isIncome = isInc,
                displayTitle = tx.category,
                displaySubtitle = sub,
                displayAmount = if (isInc) "+$amt" else "-$amt",
                epochDay = tx.dateEpochDay,
                createdMillis = tx.createdAt.epochMillisFast,
                key = "tx_${tx.id}"
            )
        }
        bundle.bajar.take(4).forEach { b ->
            list += RecentFeedItem.Bajar(
                displayTitle = b.itemTitle,
                displaySubtitle = "${DateUtils.epochDayToShortDate(b.dateEpochDay)} • Bajar • ${b.bankName}",
                displayAmount = "-${DateUtils.formatMoney(b.amount)}",
                epochDay = b.dateEpochDay,
                createdMillis = b.createdAt.epochMillisFast,
                key = "bajar_${b.id}"
            )
        }
        bundle.meals.take(4).forEach { m ->
            val shortDate = DateUtils.epochDayToShortDate(m.dateEpochDay)
            list += RecentFeedItem.Meal(
                displayTitle = "Daily Meal Count",
                displaySubtitle = "$shortDate • B:${DateUtils.formatMealCount(m.breakfastCount)} • L:${DateUtils.formatMealCount(m.lunchCount)} • D:${DateUtils.formatMealCount(m.dinnerCount)}",
                displayAmount = "${DateUtils.formatMealCount(m.totalMeals)} meals",
                epochDay = m.dateEpochDay,
                createdMillis = m.createdAt.epochMillisFast,
                key = "meal_${m.id}"
            )
        }
        bundle.transfers.take(4).forEach { tr ->
            val shortDate = DateUtils.epochDayToShortDate(tr.dateEpochDay)
            val sub = if (!tr.note.isNullOrBlank()) {
                "$shortDate • ${tr.fromBankName} ➔ ${tr.toBankName} • ${tr.note}"
            } else {
                "$shortDate • ${tr.fromBankName} ➔ ${tr.toBankName}"
            }
            list += RecentFeedItem.Transfer(
                displayTitle = "Inter Transfer",
                displaySubtitle = sub,
                displayAmount = DateUtils.formatMoney(tr.amount),
                epochDay = tr.dateEpochDay,
                createdMillis = tr.createdAt.epochMillisFast,
                key = "transfer_${tr.id}"
            )
        }
        list.sortedWith(
            compareByDescending<RecentFeedItem> { it.epochDay }
                .thenByDescending { it.createdMillis }
        ).take(8)
    }

    val scrollState = rememberScrollState()
    val smoothScroll = rememberSmoothScrollConnection(scrollState)
    val silkyFling = rememberSilkyFlingBehavior(smoothScroll)
    val bankScrollState = rememberScrollState()
    val surfaceColor = MaterialTheme.colorScheme.surface
    val borderColor = MaterialTheme.colorScheme.outlineVariant
    val onSurfaceColor = MaterialTheme.colorScheme.onSurface
    val mutedColor = MaterialTheme.colorScheme.onSurfaceVariant
    val cardMetrics = rememberFastCardMetrics()
    val incomePainter = rememberVectorPainter(Icons.Rounded.ArrowDownward)
    val expensePainter = rememberVectorPainter(Icons.Rounded.ArrowUpward)
    val mealPainter = rememberVectorPainter(Icons.Rounded.Restaurant)
    val bajarPainter = rememberVectorPainter(Icons.Rounded.ShoppingBasket)
    val transferPainter = rememberVectorPainter(Icons.Rounded.SwapHoriz)
    val primaryColor = MaterialTheme.colorScheme.primary
    val transferColorFilter = remember(primaryColor) { ColorFilter.tint(primaryColor) }
    val transferBadgeBg = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)

    Column(
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier
            .fillMaxSize()
            .nestedScroll(smoothScroll)
            .verticalScroll(scrollState, flingBehavior = silkyFling)
            .padding(start = 16.dp, top = 14.dp, end = 16.dp, bottom = 36.dp)
    ) {
        // Top Editorial Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (!userName.isNullOrBlank()) "Hi, ${userName.substringBefore(" ")}" else "Nazmun Manager",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Your financial & meal command center",
                    style = MaterialTheme.typography.bodySmall,
                    color = mutedColor
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fastRoundedBg(
                            if (hasSheetsConfigured) IncomeGreenBg else MaterialTheme.colorScheme.surfaceVariant,
                            cornerRadiusDp = 12.dp
                        )
                        .clickable(
                            interactionSource = null,
                            indication = InstantPressIndication,
                            role = Role.Button,
                            onClick = onOpenSheetsDialog
                        )
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                        .testTag("dashboard_sheets_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.TableChart,
                        contentDescription = "Google Sheets Sync",
                        tint = if (hasSheetsConfigured) IncomeGreen else mutedColor,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    FastText(
                        text = "Sheets",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (hasSheetsConfigured) IncomeGreen else mutedColor
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                IconButton(
                    onClick = onSignOut,
                    modifier = Modifier.testTag("sign_out_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Logout,
                        contentDescription = "Sign out",
                        tint = mutedColor
                    )
                }
            }
        }

        // Month Selector
        MonthSelectorBar(
            yearMonth = selectedYearMonth,
            onPrevMonth = onPrevMonth,
            onNextMonth = onNextMonth,
            modifier = Modifier.fillMaxWidth()
        )

        // Hero Net Balance Card
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    shape = HeroCardShape
                    clip = true
                }
                .background(HeroGradientBrush)
                .drawBehind {
                    drawCircle(
                        color = HeroCircleLight,
                        radius = size.minDimension * 0.55f,
                        center = Offset(size.width * 0.92f, size.height * 0.15f)
                    )
                    drawCircle(
                        color = HeroCircleSoft,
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
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 10.dp)
                    ) {
                        FastText(
                            text = "Total Balance Across ${bundle.banks.size} Bank(s)",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        AutoFitAmountText(
                            text = totalBalanceFormatted,
                            style = MonoDisplaySmallBold,
                            color = Color.White,
                            minFontSize = 18.sp,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    FilledTonalButton(
                        onClick = onOpenEntry,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = Color.White,
                            contentColor = EmeraldDeep
                        ),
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
                        value = stats.formattedIncome,
                        modifier = Modifier.weight(1f)
                    )
                    HeroStatPill(
                        label = "Month Expenses",
                        value = stats.formattedTotalExpense,
                        modifier = Modifier.weight(1f)
                    )
                    HeroStatPill(
                        label = "Net",
                        value = stats.formattedNet,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Multi-Bank Balances Section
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

            if (bankCardItems.isEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fastCardSurface(surfaceColor, borderColor, cardMetrics.corner16, cardMetrics.stroke1)
                        .clickable(
                            interactionSource = null,
                            indication = null,
                            role = Role.Button,
                            onClick = {
                                editingBank = null
                                showBankDialog = true
                            }
                        )
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(44.dp)
                            .background(MaterialTheme.colorScheme.primaryContainer, CircleShape)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        FastText("Add your first Bank or Wallet", MaterialTheme.typography.titleSmall, onSurfaceColor)
                        FastText(
                            "Create Cash, bKash, Nagad, or Bank accounts to auto-track balances.",
                            MaterialTheme.typography.bodySmall,
                            mutedColor
                        )
                    }
                }
            } else {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(bankScrollState, flingBehavior = silkyFling)
                ) {
                    bankCardItems.forEach { item ->
                        BankAccountCard(
                            item = item,
                            metrics = cardMetrics,
                            onClick = {
                                editingBank = item.bank
                                showBankDialog = true
                            }
                        )
                    }
                }
            }
        }

        // Separate Monthly Cashflow Breakdown Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fastCardSurface(surfaceColor, borderColor, cardMetrics.corner20, cardMetrics.stroke1)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .fastBgRect(ExpenseCoralBg, cardMetrics.corner12),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PieChart,
                        contentDescription = null,
                        tint = ExpenseCoral,
                        modifier = Modifier.size(18.dp)
                    )
                }
                FastText(
                    text = "Monthly Expense Breakdown",
                    style = MaterialTheme.typography.titleMedium,
                    color = onSurfaceColor
                )
            }
            BreakdownProgressRow(
                label = "General Expenses",
                formattedAmount = stats.formattedGeneralExpense,
                progress = stats.generalExpenseProgress,
                color = ExpenseCoral,
                labelColor = onSurfaceColor
            )
            BreakdownProgressRow(
                label = "Bajar Expenses",
                formattedAmount = stats.formattedBajarExpense,
                progress = stats.bajarExpenseProgress,
                color = BajarAmber,
                labelColor = onSurfaceColor
            )
            BreakdownProgressRow(
                label = "Income Received",
                formattedAmount = stats.formattedIncome,
                progress = stats.incomeProgress,
                color = IncomeGreen,
                labelColor = onSurfaceColor
            )
        }

        // Separate Meal & Bajar Hishab Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fastCardSurface(surfaceColor, borderColor, cardMetrics.corner20, cardMetrics.stroke1)
                .clickable(
                    interactionSource = null,
                    indication = null,
                    role = Role.Button,
                    onClick = onOpenMeals
                )
                .padding(16.dp)
                .testTag("dashboard_meal_card"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .fastBgRect(MealTealBg, cardMetrics.corner12),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Restaurant, contentDescription = null, tint = MealTeal)
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        FastText("Meal & Bajar Hishab", MaterialTheme.typography.titleMedium, onSurfaceColor)
                        FastText(stats.mealSubLabel, MaterialTheme.typography.bodySmall, mutedColor)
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
                    value = stats.formattedTotalMeals,
                    accentColor = MealTeal,
                    bgColor = MealTealBg,
                    metrics = cardMetrics,
                    modifier = Modifier.weight(1f)
                )
                MiniMetricTile(
                    label = "Bajar Cost",
                    value = stats.formattedBajarExpense,
                    accentColor = BajarAmber,
                    bgColor = BajarAmberBg,
                    metrics = cardMetrics,
                    modifier = Modifier.weight(1f)
                )
                MiniMetricTile(
                    label = "Meal Rate",
                    value = stats.formattedMealRate,
                    accentColor = EmeraldPrimary,
                    bgColor = IncomeGreenBg,
                    metrics = cardMetrics,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Recent Activity Header
        Text(
            text = "Recent Activity",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground
        )

        if (recentItems.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .fastCardSurface(surfaceColor, borderColor, cardMetrics.corner16, cardMetrics.stroke1)
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                FastText("No entries yet", MaterialTheme.typography.titleMedium, onSurfaceColor)
                Spacer(modifier = Modifier.height(4.dp))
                FastText(
                    "Tap Entry below to add your first Income, Expenses, Meal, or Bajar.",
                    MaterialTheme.typography.bodySmall,
                    mutedColor
                )
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                recentItems.forEach { item ->
                    val (p, cf) = when (item) {
                        is RecentFeedItem.Tx -> if (item.isIncome) incomePainter to IncomeColorFilter else expensePainter to ExpenseColorFilter
                        is RecentFeedItem.Bajar -> bajarPainter to BajarColorFilter
                        is RecentFeedItem.Meal -> mealPainter to MealColorFilter
                        is RecentFeedItem.Transfer -> transferPainter to transferColorFilter
                    }
                    RecentItemRow(
                        item = item,
                        metrics = cardMetrics,
                        painter = p,
                        colorFilter = cf,
                        surfaceColor = surfaceColor,
                        borderColor = borderColor,
                        titleColor = onSurfaceColor,
                        mutedColor = mutedColor,
                        transferTint = primaryColor,
                        transferBg = transferBadgeBg
                    )
                }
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
    Column(
        modifier = modifier
            .fastRoundedBg(HeroOverlayWhite, cornerRadiusDp = 14.dp)
            .padding(horizontal = 10.dp, vertical = 10.dp)
    ) {
        AutoFitAmountText(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = Color.White.copy(alpha = 0.85f),
            minFontSize = 9.sp,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(2.dp))
        AutoFitAmountText(
            text = value,
            style = MonoLabelLargeBold,
            color = Color.White,
            minFontSize = 9.sp,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun BankAccountCard(
    item: DashboardBankCardItem,
    metrics: FastCardMetrics,
    onClick: () -> Unit,
) {
    val brush = remember(item.bank.accentColorKey) {
        val (start, end) = bankAccentColors(item.bank.accentColorKey)
        Brush.linearGradient(listOf(start, end))
    }
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .width(204.dp)
            .drawBehind {
                drawRoundRect(brush = brush, cornerRadius = metrics.corner20)
                drawCircle(
                    color = HeroCircleLight,
                    radius = size.minDimension * 0.45f,
                    center = Offset(size.width * 0.9f, size.height * 0.16f)
                )
            }
            .clickable(
                interactionSource = null,
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .padding(16.dp)
            .testTag("bank_card_${item.bank.id}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .fastRoundedBg(HeroBadgeWhite, cornerRadiusDp = 8.dp)
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                FastText(
                    text = item.typeLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White
                )
            }
            Icon(
                imageVector = bankTypeIcon(item.bank.accountType),
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.9f),
                modifier = Modifier.size(20.dp)
            )
        }

        FastText(
            text = item.bank.name,
            style = MaterialTheme.typography.titleMedium,
            color = Color.White
        )
        AutoFitAmountText(
            text = item.formattedBalance,
            style = MonoTitleLargeBold,
            color = Color.White,
            minFontSize = 12.sp,
            modifier = Modifier.fillMaxWidth()
        )
        AutoFitAmountText(
            text = item.formattedFlowSummary,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.85f),
            minFontSize = 9.sp,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun BreakdownProgressRow(
    label: String,
    formattedAmount: String,
    progress: Float,
    color: Color,
    labelColor: Color,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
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
                    .padding(end = 8.dp)
            )
            AutoFitAmountText(
                text = formattedAmount,
                style = MonoTitleSmallBold,
                color = color,
                minFontSize = 10.sp,
                textAlign = TextAlign.End,
                modifier = Modifier.widthIn(max = 140.dp)
            )
        }
        FastProgressBar(
            progress = progress,
            fillColor = color,
            trackColor = color.copy(alpha = 0.15f),
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
        )
    }
}

@Composable
private fun MiniMetricTile(
    label: String,
    value: String,
    accentColor: Color,
    bgColor: Color,
    metrics: FastCardMetrics,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fastBgRect(bgColor, metrics.corner14)
            .padding(10.dp)
    ) {
        AutoFitAmountText(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = accentColor,
            minFontSize = 9.sp,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(2.dp))
        AutoFitAmountText(
            text = value,
            style = MonoTitleMediumBold,
            color = accentColor,
            minFontSize = 9.5.sp,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun RecentItemRow(
    item: RecentFeedItem,
    metrics: FastCardMetrics,
    painter: Painter,
    colorFilter: ColorFilter,
    surfaceColor: Color,
    borderColor: Color,
    titleColor: Color,
    mutedColor: Color,
    transferTint: Color,
    transferBg: Color,
) {
    val tint = when (item) {
        is RecentFeedItem.Tx -> if (item.isIncome) IncomeGreen else ExpenseCoral
        is RecentFeedItem.Bajar -> BajarAmber
        is RecentFeedItem.Meal -> MealTeal
        is RecentFeedItem.Transfer -> transferTint
    }
    val bg = when (item) {
        is RecentFeedItem.Tx -> if (item.isIncome) IncomeGreenBg else ExpenseCoralBg
        is RecentFeedItem.Bajar -> BajarAmberBg
        is RecentFeedItem.Meal -> MealTealBg
        is RecentFeedItem.Transfer -> transferBg
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 68.dp)
            .drawBehind {
                drawRoundRect(color = surfaceColor, cornerRadius = metrics.corner16)
                drawRoundRect(color = borderColor, cornerRadius = metrics.corner16, style = metrics.stroke1)
                drawLeftBadgeWithPainter(
                    badgeLeftPx = metrics.badgeLeft14Px,
                    badgeSize = metrics.badgeSize42,
                    badgeCorner = metrics.corner12,
                    badgeBg = bg,
                    painter = painter,
                    iconSize = metrics.iconSize24,
                    iconFilter = colorFilter
                )
            }
            .padding(start = 68.dp, end = 14.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            FastText(
                text = item.displayTitle,
                style = MaterialTheme.typography.titleSmall,
                color = titleColor
            )
            FastText(
                text = item.displaySubtitle,
                style = MaterialTheme.typography.bodySmall,
                color = mutedColor
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        AutoFitAmountText(
            text = item.displayAmount,
            style = MonoTitleSmallBold,
            color = tint,
            minFontSize = 9.5.sp,
            textAlign = TextAlign.End,
            modifier = Modifier.widthIn(max = 128.dp)
        )
    }
}
