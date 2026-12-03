package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.ShoppingBasket
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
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
import com.example.ui.components.AutoFitLabelText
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
import com.example.ui.theme.adaptiveBadgeBg
import com.example.ui.theme.adaptiveBajarColor
import com.example.ui.theme.adaptiveExpenseColor
import com.example.ui.theme.adaptiveIncomeColor
import com.example.ui.theme.adaptiveMealColor
import com.example.ui.theme.bankAccentColors
import com.example.util.DateUtils
import com.example.util.LocalAppLanguage
import com.example.util.LocalIsDarkTheme
import com.example.util.rememberAppStrings
import com.example.viewmodel.LedgerDataBundle

private val HeroGradientBrush = Brush.linearGradient(listOf(EmeraldDeep, EmeraldPrimary))
private val HeroCardShape = RoundedCornerShape(24.dp)
private val BankCardShape = RoundedCornerShape(20.dp)
private val HeroOverlayWhite = Color.White.copy(alpha = 0.14f)
private val HeroBadgeWhite = Color.White.copy(alpha = 0.2f)
private val HeroCircleLight = Color.White.copy(alpha = 0.08f)
private val HeroCircleSoft = Color.White.copy(alpha = 0.05f)

@Immutable
internal data class DashboardMonthlyStats(
    val income: Double,
    val generalExpense: Double,
    val bajarExpense: Double,
    val totalExpense: Double,
    val net: Double,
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

internal fun computeDashboardMonthlyStats(
    bundle: LedgerDataBundle,
    selectedYearMonth: String,
    mealDaysUnit: String,
    bajarTripsUnit: String,
): DashboardMonthlyStats {
    val openingBalance = bundle.banks.sumOf { it.openingBalance }
    var priorIncome = 0.0
    var priorExpense = 0.0
    var income = 0.0
    var genExp = 0.0
    for (tx in bundle.transactions) {
        val ym = tx.yearMonth.ifBlank { DateUtils.epochDayToYearMonth(tx.dateEpochDay) }
        val isInc = tx.type == TransactionType.INCOME.name
        if (ym == selectedYearMonth) {
            if (isInc) income += tx.amount else genExp += tx.amount
        } else if (ym < selectedYearMonth) {
            if (isInc) priorIncome += tx.amount else priorExpense += tx.amount
        }
    }
    var priorBajar = 0.0
    var bajarExp = 0.0
    var bajarCount = 0
    for (b in bundle.bajar) {
        val ym = b.yearMonth.ifBlank { DateUtils.epochDayToYearMonth(b.dateEpochDay) }
        if (ym == selectedYearMonth) {
            bajarExp += b.amount
            bajarCount++
        } else if (ym < selectedYearMonth) {
            priorBajar += b.amount
        }
    }
    var mealsSum = 0.0
    var mealCount = 0
    for (m in bundle.meals) {
        val ym = m.yearMonth.ifBlank { DateUtils.epochDayToYearMonth(m.dateEpochDay) }
        if (ym == selectedYearMonth) {
            mealsSum += m.totalMeals
            mealCount++
        }
    }
    val activeBankIds = bundle.banks.map { it.id }.toSet()
    var orphanedTransferMismatch = 0.0
    if (activeBankIds.isNotEmpty()) {
        for (tr in bundle.transfers) {
            val ym = tr.yearMonth.ifBlank { DateUtils.epochDayToYearMonth(tr.dateEpochDay) }
            if (ym <= selectedYearMonth) {
                val fromActive = tr.fromBankId in activeBankIds
                val toActive = tr.toBankId in activeBankIds
                if (fromActive != toActive) {
                    orphanedTransferMismatch += if (toActive) tr.amount else -tr.amount
                }
            }
        }
    }
    val totalExpense = genExp + bajarExp
    val carriedForwardBalance = openingBalance + priorIncome - priorExpense - priorBajar + orphanedTransferMismatch
    val net = carriedForwardBalance + income - totalExpense
    val mealRate = if (mealsSum > 0.0) bajarExp / mealsSum else 0.0
    val denominator = maxOf(income, totalExpense, 1.0)
    return DashboardMonthlyStats(
        income = income,
        generalExpense = genExp,
        bajarExpense = bajarExp,
        totalExpense = totalExpense,
        net = net,
        formattedIncome = DateUtils.formatMoney(income),
        formattedGeneralExpense = DateUtils.formatMoney(genExp),
        formattedBajarExpense = DateUtils.formatMoney(bajarExp),
        formattedTotalExpense = DateUtils.formatMoney(totalExpense),
        formattedNet = DateUtils.formatMoney(net, showSign = true),
        formattedTotalMeals = DateUtils.formatMealCount(mealsSum),
        formattedMealRate = if (mealsSum > 0.0) DateUtils.formatMoney(mealRate) else DateUtils.formatMoney(0.0),
        mealSubLabel = "$mealCount $mealDaysUnit • $bajarCount $bajarTripsUnit",
        incomeProgress = (income / denominator).toFloat().coerceIn(0f, 1f),
        generalExpenseProgress = (genExp / denominator).toFloat().coerceIn(0f, 1f),
        bajarExpenseProgress = (bajarExp / denominator).toFloat().coerceIn(0f, 1f),
    )
}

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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    bundle: LedgerDataBundle,
    selectedYearMonth: String,
    userName: String?,
    hasSheetsConfigured: Boolean,
    isRefreshing: Boolean = false,
    onRefresh: () -> Unit = {},
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onAddBank: (String, BankAccountType, Double, String) -> Unit,
    onUpdateBank: (String, String, BankAccountType, Double, String) -> Unit,
    onOpenEntry: () -> Unit,
    onOpenMeals: () -> Unit,
    onOpenSheetsDialog: () -> Unit,
    onOpenMenu: () -> Unit,
) {
    val strings = rememberAppStrings()
    val currentLanguage = LocalAppLanguage.current
    val isDark = LocalIsDarkTheme.current

    var showBankDialog by remember { mutableStateOf(false) }
    var editingBank by remember { mutableStateOf<BankAccount?>(null) }

    val totalBalanceFormatted = remember(bundle.totalBalanceAllBanks, currentLanguage) {
        DateUtils.formatMoney(bundle.totalBalanceAllBanks)
    }

    val stats = remember(
        bundle.banks,
        bundle.transactions,
        bundle.bajar,
        bundle.meals,
        bundle.transfers,
        selectedYearMonth,
        currentLanguage,
        strings
    ) {
        computeDashboardMonthlyStats(
            bundle = bundle,
            selectedYearMonth = selectedYearMonth,
            mealDaysUnit = strings.mealDaysUnit,
            bajarTripsUnit = strings.bajarTripsUnit,
        )
    }

    val bankCardItems = remember(bundle.bankSummaries, currentLanguage) {
        bundle.bankSummaries.map { summary ->
            DashboardBankCardItem(
                bank = summary.bank,
                typeLabel = BankAccountType.fromRaw(summary.bank.accountType).label,
                formattedBalance = DateUtils.formatMoney(summary.currentBalance),
                formattedFlowSummary = "+${DateUtils.formatMoney(summary.totalIncome)}  -${DateUtils.formatMoney(summary.totalGeneralExpense + summary.totalBajarExpense)}",
            )
        }
    }

    val recentItems = remember(bundle.transactions, bundle.bajar, bundle.meals, bundle.transfers, currentLanguage, strings) {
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
                displaySubtitle = "${DateUtils.epochDayToShortDate(b.dateEpochDay)} • ${strings.tabBajar} • ${b.bankName}",
                displayAmount = "-${DateUtils.formatMoney(b.amount)}",
                epochDay = b.dateEpochDay,
                createdMillis = b.createdAt.epochMillisFast,
                key = "bajar_${b.id}"
            )
        }
        bundle.meals.take(4).forEach { m ->
            val shortDate = DateUtils.epochDayToShortDate(m.dateEpochDay)
            list += RecentFeedItem.Meal(
                displayTitle = strings.dailyMealCount,
                displaySubtitle = "$shortDate • B:${DateUtils.formatMealCount(m.breakfastCount)} • L:${DateUtils.formatMealCount(m.lunchCount)} • D:${DateUtils.formatMealCount(m.dinnerCount)}",
                displayAmount = "${DateUtils.formatMealCount(m.totalMeals)} ${strings.mealsUnit}",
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
                displayTitle = strings.interTransfer,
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

    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        modifier = Modifier.fillMaxSize()
    ) {
    Column(
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier
            .fillMaxSize()
            .nestedScroll(smoothScroll)
            .verticalScroll(scrollState, flingBehavior = silkyFling)
            .padding(start = 16.dp, top = 14.dp, end = 16.dp, bottom = 36.dp)
    ) {
        // Top Editorial Bar
        val incomeTint = adaptiveIncomeColor(isDark)
        val expenseTint = adaptiveExpenseColor(isDark)
        val bajarTint = adaptiveBajarColor(isDark)
        val mealTint = adaptiveMealColor(isDark)
        val incomeBadgeBg = adaptiveBadgeBg(IncomeGreenBg, incomeTint, isDark)
        val expenseBadgeBg = adaptiveBadgeBg(ExpenseCoralBg, expenseTint, isDark)
        val bajarBadgeBg = adaptiveBadgeBg(BajarAmberBg, bajarTint, isDark)
        val mealBadgeBg = adaptiveBadgeBg(MealTealBg, mealTint, isDark)

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (!userName.isNullOrBlank()) "${strings.hiPrefix}, ${userName.substringBefore(" ")}" else strings.appTitle,
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = strings.dashboardSubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = mutedColor
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(12.dp))
                        .fastRoundedBg(
                            if (hasSheetsConfigured) incomeBadgeBg else MaterialTheme.colorScheme.surfaceVariant,
                            cornerRadiusDp = 12.dp
                        )
                        .clickable(
                            interactionSource = null,
                            indication = InstantPressIndication,
                            role = Role.Button,
                            onClick = onOpenSheetsDialog
                        )
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                        .testTag("dashboard_sheets_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.TableChart,
                        contentDescription = strings.googleSheetsBackup,
                        tint = if (hasSheetsConfigured) incomeTint else mutedColor,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    FastText(
                        text = strings.sheetsShort,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (hasSheetsConfigured) incomeTint else mutedColor
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                IconButton(
                    onClick = onOpenMenu,
                    modifier = Modifier.testTag("open_navigation_menu_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Menu,
                        contentDescription = strings.menuTitle,
                        tint = MaterialTheme.colorScheme.onSurface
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
                .padding(horizontal = 16.dp, vertical = 18.dp)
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
                            text = "${strings.totalBalanceBanks} ${bundle.banks.size} ${strings.banksUnit}",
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
                        Text(strings.navEntry)
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HeroStatPill(
                        label = strings.monthIncome,
                        value = stats.formattedIncome,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                    HeroStatPill(
                        label = strings.monthExpenses,
                        value = stats.formattedTotalExpense,
                        modifier = Modifier
                            .weight(1.1f)
                            .fillMaxHeight()
                    )
                    HeroStatPill(
                        label = strings.netLabel,
                        value = stats.formattedNet,
                        modifier = Modifier
                            .weight(0.95f)
                            .fillMaxHeight()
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
                    text = strings.banksAndWallets,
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
                    Text(strings.addBank)
                }
            }

            if (bankCardItems.isEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .fastCardSurface(surfaceColor, borderColor, cardMetrics.corner16, cardMetrics.stroke1)
                        .clickable(
                            interactionSource = null,
                            indication = InstantPressIndication,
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
                        FastText(strings.addFirstBankTitle, MaterialTheme.typography.titleSmall, onSurfaceColor)
                        FastText(
                            strings.addFirstBankDesc,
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
                        key(item.bank.id) {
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
                        .fastBgRect(expenseBadgeBg, cardMetrics.corner12),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PieChart,
                        contentDescription = null,
                        tint = expenseTint,
                        modifier = Modifier.size(18.dp)
                    )
                }
                FastText(
                    text = strings.monthlyExpenseBreakdown,
                    style = MaterialTheme.typography.titleMedium,
                    color = onSurfaceColor
                )
            }
            BreakdownProgressRow(
                label = strings.generalExpenses,
                formattedAmount = stats.formattedGeneralExpense,
                progress = stats.generalExpenseProgress,
                color = expenseTint,
                labelColor = onSurfaceColor
            )
            BreakdownProgressRow(
                label = strings.bajarExpenses,
                formattedAmount = stats.formattedBajarExpense,
                progress = stats.bajarExpenseProgress,
                color = bajarTint,
                labelColor = onSurfaceColor
            )
            BreakdownProgressRow(
                label = strings.incomeReceived,
                formattedAmount = stats.formattedIncome,
                progress = stats.incomeProgress,
                color = incomeTint,
                labelColor = onSurfaceColor
            )
        }

        // Separate Meal & Bajar Hishab Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .fastCardSurface(surfaceColor, borderColor, cardMetrics.corner20, cardMetrics.stroke1)
                .clickable(
                    interactionSource = null,
                    indication = InstantPressIndication,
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
                            .fastBgRect(mealBadgeBg, cardMetrics.corner12),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Restaurant, contentDescription = null, tint = mealTint)
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        FastText(strings.mealAndBajarHishab, MaterialTheme.typography.titleMedium, onSurfaceColor)
                        FastText(stats.mealSubLabel, MaterialTheme.typography.bodySmall, mutedColor)
                    }
                }
                TextButton(onClick = onOpenMeals) {
                    Text(strings.viewAll)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MiniMetricTile(
                    label = strings.totalMeals,
                    value = stats.formattedTotalMeals,
                    accentColor = mealTint,
                    bgColor = mealBadgeBg,
                    metrics = cardMetrics,
                    modifier = Modifier.weight(1f)
                )
                MiniMetricTile(
                    label = strings.bajarCost,
                    value = stats.formattedBajarExpense,
                    accentColor = bajarTint,
                    bgColor = bajarBadgeBg,
                    metrics = cardMetrics,
                    modifier = Modifier.weight(1f)
                )
                MiniMetricTile(
                    label = strings.mealRate,
                    value = stats.formattedMealRate,
                    accentColor = incomeTint,
                    bgColor = incomeBadgeBg,
                    metrics = cardMetrics,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Recent Activity Header
        Text(
            text = strings.recentActivity,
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
                FastText(strings.noEntriesYet, MaterialTheme.typography.titleMedium, onSurfaceColor)
                Spacer(modifier = Modifier.height(4.dp))
                FastText(
                    strings.noEntriesTip,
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
                        incomeTint = incomeTint,
                        expenseTint = expenseTint,
                        bajarTint = bajarTint,
                        mealTint = mealTint,
                        incomeBg = incomeBadgeBg,
                        expenseBg = expenseBadgeBg,
                        bajarBg = bajarBadgeBg,
                        mealBg = mealBadgeBg,
                        transferTint = primaryColor,
                        transferBg = transferBadgeBg
                    )
                }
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
        verticalArrangement = Arrangement.SpaceBetween,
        modifier = modifier
            .fastRoundedBg(HeroOverlayWhite, cornerRadiusDp = 14.dp)
            .padding(horizontal = 8.dp, vertical = 10.dp)
    ) {
        AutoFitLabelText(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = Color.White.copy(alpha = 0.88f),
            minFontSize = 8.5.sp,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(3.dp))
        AutoFitAmountText(
            text = value,
            style = MonoLabelLargeBold,
            color = Color.White,
            minFontSize = 8.sp,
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
            .clip(RoundedCornerShape(20.dp))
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
                indication = InstantPressIndication,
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
    incomeTint: Color,
    expenseTint: Color,
    bajarTint: Color,
    mealTint: Color,
    incomeBg: Color,
    expenseBg: Color,
    bajarBg: Color,
    mealBg: Color,
    transferTint: Color,
    transferBg: Color,
) {
    val tint = when (item) {
        is RecentFeedItem.Tx -> if (item.isIncome) incomeTint else expenseTint
        is RecentFeedItem.Bajar -> bajarTint
        is RecentFeedItem.Meal -> mealTint
        is RecentFeedItem.Transfer -> transferTint
    }
    val bg = when (item) {
        is RecentFeedItem.Tx -> if (item.isIncome) incomeBg else expenseBg
        is RecentFeedItem.Bajar -> bajarBg
        is RecentFeedItem.Meal -> mealBg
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
