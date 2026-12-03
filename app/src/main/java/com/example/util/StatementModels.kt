package com.example.util

import androidx.compose.runtime.Immutable
import com.example.model.BajarLog
import com.example.model.BankSummary
import com.example.model.FinanceTransaction
import com.example.model.LedgerConstants
import com.example.model.MealLog
import com.example.model.ReportCategoryFilter
import com.example.model.ReportPeriodMode
import com.example.model.TransactionType
import com.example.model.TransferLog
import com.example.model.epochMillisFast
import java.util.Locale

enum class StatementEntryKind(val label: String) {
    INCOME("INCOME"),
    EXPENSE("EXPENSES"),
    BAJAR("BAJAR")
}

@Immutable
data class StatementLedgerRow(
    val id: String,
    val dateEpochDay: Long,
    val dateLabel: String,
    val kind: StatementEntryKind,
    val particulars: String,
    val details: String,
    val bankName: String,
    val debit: Double,
    val credit: Double,
    val runningNet: Double,
    val dateAndBankLabel: String = "$dateLabel • $bankName",
    val signedAmountLabel: String = if (kind == StatementEntryKind.INCOME) {
        DateUtils.formatMoney(credit, showSign = true)
    } else {
        DateUtils.formatMoney(-debit)
    },
    val runningNetLabel: String = "Net: ${DateUtils.formatMoney(runningNet, showSign = true)}",
    val debitLabel: String = DateUtils.formatMoney(debit),
)

@Immutable
data class StatementMealRow(
    val id: String,
    val dateLabel: String,
    val breakdownLabel: String,
    val totalLabel: String,
    val note: String?,
)

@Immutable
data class StatementTransferRow(
    val id: String,
    val dateEpochDay: Long,
    val dateLabel: String,
    val fromBankName: String,
    val toBankName: String,
    val amount: Double,
    val note: String?,
    val formattedAmount: String = DateUtils.formatMoney(amount),
    val transferLabel: String = "$fromBankName ➔ $toBankName",
)

@Immutable
data class CategoryBreakdownItem(
    val category: String,
    val totalAmount: Double,
    val entryCount: Int,
    val sharePercent: Double,
    val entries: List<StatementLedgerRow>,
    val isIncome: Boolean = false,
    val formattedTotal: String = DateUtils.formatMoney(totalAmount),
    val summarySubtitle: String = "${if (entryCount == 1) "1 entry" else "$entryCount entries"} • ${String.format(Locale.US, "%.1f%%", sharePercent)} of ${if (isIncome) "inflow" else "outflow"} • Tap for details",
    val progressFraction: Float = (sharePercent / 100.0).toFloat().coerceIn(0f, 1f),
)

@Immutable
data class StatementBankRow(
    val id: String,
    val name: String,
    val accountType: String,
    val formattedBalance: String,
)

@Immutable
data class FinancialStatementData(
    val periodMode: ReportPeriodMode,
    val categoryFilter: ReportCategoryFilter = ReportCategoryFilter.ALL,
    val periodTitle: String,
    val accountHolder: String,
    val totalIncome: Double,
    val totalGeneralExpense: Double,
    val totalBajarExpense: Double,
    val netCashflow: Double,
    val totalMeals: Double,
    val mealRate: Double,
    val totalBankBalance: Double,
    val bankSummaries: List<BankSummary>,
    val categoryTotals: List<Pair<String, Double>>,
    val categoryBreakdowns: List<CategoryBreakdownItem>,
    val incomeCategoryBreakdowns: List<CategoryBreakdownItem> = emptyList(),
    val ledgerRows: List<StatementLedgerRow>,
    val meals: List<MealLog>,
    val mealRows: List<StatementMealRow> = emptyList(),
    val bankRows: List<StatementBankRow> = emptyList(),
    val loanRows: List<StatementLedgerRow> = emptyList(),
    val loanIncome: Double = 0.0,
    val loanExpense: Double = 0.0,
    val allTimeLoanIncome: Double = loanIncome,
    val allTimeLoanExpense: Double = loanExpense,
    val availableLoanAmount: Double = allTimeLoanIncome - allTimeLoanExpense,
    val transfers: List<TransferLog> = emptyList(),
    val transferRows: List<StatementTransferRow> = emptyList(),
    val totalTransfers: Double = 0.0,
    val totalBankOpeningBalance: Double = 0.0,
    val broughtForwardBalance: Double = 0.0,
    val closingPeriodBalance: Double = 0.0,
    val allTimeExpectedBalance: Double = totalBankBalance,
    val unbankedNetAmount: Double = 0.0,
    val formattedIncome: String = DateUtils.formatMoney(totalIncome),
    val formattedGeneralExpense: String = DateUtils.formatMoney(totalGeneralExpense),
    val formattedBajarExpense: String = DateUtils.formatMoney(totalBajarExpense),
    val formattedNetCashflow: String = DateUtils.formatMoney(netCashflow, showSign = true),
    val formattedBroughtForwardBalance: String = DateUtils.formatMoney(broughtForwardBalance),
    val formattedClosingPeriodBalance: String = DateUtils.formatMoney(closingPeriodBalance),
    val formattedAvailableLoanAmount: String = DateUtils.formatMoney(availableLoanAmount),
    val formattedTotalTransfers: String = DateUtils.formatMoney(totalTransfers),
    val formattedTotalMeals: String = DateUtils.formatMealCount(totalMeals),
    val formattedMealDays: String = "${meals.size} days",
    val formattedMealRate: String = if (totalMeals > 0) "${DateUtils.formatMoney(mealRate)} / meal" else "N/A",
) {
    val rangeAvailableLoanAmount: Double get() = loanIncome - loanExpense
    val formattedRangeAvailableLoanAmount: String get() = DateUtils.formatMoney(rangeAvailableLoanAmount)
    val totalOutflow: Double get() = totalGeneralExpense + totalBajarExpense
    val totalEntryCount: Int
        get() = when (categoryFilter) {
            ReportCategoryFilter.ALL -> ledgerRows.size + meals.size + transferRows.size
            ReportCategoryFilter.ENTRIES,
            ReportCategoryFilter.INCOME,
            ReportCategoryFilter.KHOROCH,
            ReportCategoryFilter.LOAN -> ledgerRows.size
            ReportCategoryFilter.MEALS -> meals.size
            ReportCategoryFilter.INTER_TRANSFER -> transferRows.size
        }
}

object StatementBuilder {

    fun build(
        periodMode: ReportPeriodMode,
        periodTitle: String,
        accountHolder: String?,
        transactions: List<FinanceTransaction>,
        bajar: List<BajarLog>,
        meals: List<MealLog>,
        transfers: List<TransferLog> = emptyList(),
        bankSummaries: List<BankSummary>,
        categoryFilter: ReportCategoryFilter = ReportCategoryFilter.ALL,
        periodStartEpochDay: Long? = null,
        allTransactions: List<FinanceTransaction> = transactions,
        allBajar: List<BajarLog> = bajar,
        allTransfers: List<TransferLog> = transfers,
    ): FinancialStatementData {
        var totalIncome = 0.0
        var totalGeneralExpense = 0.0
        var totalBajarExpense = 0.0
        var totalMeals = 0.0

        val combinedUnsorted = ArrayList<RawStatementItem>(transactions.size + bajar.size)
        transactions.forEach { tx ->
            val isIncome = TransactionType.isIncomeRaw(tx.type)
            if (isIncome) {
                totalIncome += tx.amount
            } else {
                totalGeneralExpense += tx.amount
            }
            combinedUnsorted.add(
                RawStatementItem(
                    id = "tx_${tx.id}",
                    dateEpochDay = tx.dateEpochDay,
                    sortPriority = if (isIncome) 0 else 1,
                    createdMillis = tx.createdAt.epochMillisFast,
                    kind = if (isIncome) StatementEntryKind.INCOME else StatementEntryKind.EXPENSE,
                    particulars = tx.category.ifBlank { if (isIncome) "Income" else "Expense" },
                    details = tx.note?.trim().orEmpty(),
                    bankName = tx.bankName.ifBlank { "-" },
                    debit = if (isIncome) 0.0 else tx.amount,
                    credit = if (isIncome) tx.amount else 0.0
                )
            )
        }
        bajar.forEach { b ->
            totalBajarExpense += b.amount
            combinedUnsorted.add(
                RawStatementItem(
                    id = "bj_${b.id}",
                    dateEpochDay = b.dateEpochDay,
                    sortPriority = 2,
                    createdMillis = b.createdAt.epochMillisFast,
                    kind = StatementEntryKind.BAJAR,
                    particulars = b.itemTitle.ifBlank { "Bajar Item" },
                    details = b.quantityNote?.trim().orEmpty(),
                    bankName = b.bankName.ifBlank { "-" },
                    debit = b.amount,
                    credit = 0.0
                )
            )
        }
        meals.forEach { totalMeals += it.totalMeals }

        val totalOutflow = totalGeneralExpense + totalBajarExpense
        val netCashflow = totalIncome - totalOutflow
        val mealRate = if (totalMeals > 0.0) totalBajarExpense / totalMeals else 0.0
        val totalBankBalance = bankSummaries.sumOf { it.currentBalance }

        combinedUnsorted.sortWith(
            compareBy<RawStatementItem>(
                { it.dateEpochDay },
                { it.createdMillis },
                { it.sortPriority },
                { it.id }
            )
        )

        var running = 0.0
        val dateLabelCache = HashMap<Long, String>()
        val chronologicalRows = combinedUnsorted.map { item ->
            running += item.credit - item.debit
            val dateLabel = dateLabelCache.getOrPut(item.dateEpochDay) {
                DateUtils.epochDayToDisplayDate(item.dateEpochDay)
            }
            val signedAmountLabel = if (item.kind == StatementEntryKind.INCOME) {
                DateUtils.formatMoney(item.credit, showSign = true)
            } else {
                DateUtils.formatMoney(-item.debit)
            }
            StatementLedgerRow(
                id = item.id,
                dateEpochDay = item.dateEpochDay,
                dateLabel = dateLabel,
                kind = item.kind,
                particulars = item.particulars,
                details = item.details,
                bankName = item.bankName,
                debit = item.debit,
                credit = item.credit,
                runningNet = running,
                dateAndBankLabel = "$dateLabel • ${item.bankName}",
                signedAmountLabel = signedAmountLabel,
                runningNetLabel = "Net: ${DateUtils.formatMoney(running, showSign = true)}",
                debitLabel = DateUtils.formatMoney(item.debit),
            )
        }

        // Latest entries on top, older entries descending below
        val ledgerRows = chronologicalRows.asReversed()

        val categoryEntriesMap = linkedMapOf<String, MutableList<StatementLedgerRow>>()
        val incomeEntriesMap = linkedMapOf<String, MutableList<StatementLedgerRow>>()
        ledgerRows.forEach { row ->
            when (row.kind) {
                StatementEntryKind.EXPENSE -> {
                    categoryEntriesMap.getOrPut(row.particulars) { mutableListOf() }.add(row)
                }
                StatementEntryKind.BAJAR -> {
                    categoryEntriesMap.getOrPut("Bajar (Grocery)") { mutableListOf() }.add(row)
                }
                StatementEntryKind.INCOME -> {
                    incomeEntriesMap.getOrPut(row.particulars) { mutableListOf() }.add(row)
                }
            }
        }

        val categoryBreakdowns = categoryEntriesMap.entries
            .map { (cat, rows) ->
                val catTotal = rows.sumOf { it.debit }
                val share = if (totalOutflow > 0.0) (catTotal / totalOutflow) * 100.0 else 0.0
                val countStr = if (rows.size == 1) "1 entry" else "${rows.size} entries"
                val shareStr = "${DateUtils.formatGroupedNumber(share, 1)}%"
                CategoryBreakdownItem(
                    category = cat,
                    totalAmount = catTotal,
                    entryCount = rows.size,
                    sharePercent = share,
                    entries = rows,
                    isIncome = false,
                    formattedTotal = DateUtils.formatMoney(catTotal),
                    summarySubtitle = "$countStr • $shareStr of outflow • Tap for details",
                    progressFraction = (share / 100.0).toFloat().coerceIn(0f, 1f),
                )
            }
            .sortedByDescending { it.totalAmount }

        val incomeCategoryBreakdowns = incomeEntriesMap.entries
            .map { (cat, rows) ->
                val catTotal = rows.sumOf { it.credit }
                val share = if (totalIncome > 0.0) (catTotal / totalIncome) * 100.0 else 0.0
                val countStr = if (rows.size == 1) "1 entry" else "${rows.size} entries"
                val shareStr = "${DateUtils.formatGroupedNumber(share, 1)}%"
                CategoryBreakdownItem(
                    category = cat,
                    totalAmount = catTotal,
                    entryCount = rows.size,
                    sharePercent = share,
                    entries = rows,
                    isIncome = true,
                    formattedTotal = DateUtils.formatMoney(catTotal),
                    summarySubtitle = "$countStr • $shareStr of inflow • Tap for details",
                    progressFraction = (share / 100.0).toFloat().coerceIn(0f, 1f),
                )
            }
            .sortedByDescending { it.totalAmount }

        val categoryTotals = categoryBreakdowns.map { it.category to it.totalAmount }

        val sortedMeals = meals.sortedWith(
            compareByDescending<MealLog> { it.dateEpochDay }
                .thenByDescending { it.createdAt.epochMillisFast }
                .thenByDescending { it.id }
        )

        val mealRows = sortedMeals.map { meal ->
            val dateLabel = dateLabelCache.getOrPut(meal.dateEpochDay) {
                DateUtils.epochDayToDisplayDate(meal.dateEpochDay)
            }
            StatementMealRow(
                id = "meal_${meal.id}",
                dateLabel = dateLabel,
                breakdownLabel = "B: ${DateUtils.formatMealCount(meal.breakfastCount)}  •  L: ${DateUtils.formatMealCount(meal.lunchCount)}  •  D: ${DateUtils.formatMealCount(meal.dinnerCount)}",
                totalLabel = "${DateUtils.formatMealCount(meal.totalMeals)} meals",
                note = meal.note?.takeIf { it.isNotBlank() },
            )
        }

        val sortedTransfers = transfers.sortedWith(
            compareByDescending<TransferLog> { it.dateEpochDay }
                .thenByDescending { it.createdAt.epochMillisFast }
                .thenByDescending { it.id }
        )

        val transferRows = sortedTransfers.map { tr ->
            val dateLabel = dateLabelCache.getOrPut(tr.dateEpochDay) {
                DateUtils.epochDayToDisplayDate(tr.dateEpochDay)
            }
            StatementTransferRow(
                id = tr.id,
                dateEpochDay = tr.dateEpochDay,
                dateLabel = dateLabel,
                fromBankName = tr.fromBankName.ifBlank { "Source" },
                toBankName = tr.toBankName.ifBlank { "Destination" },
                amount = tr.amount,
                note = tr.note?.takeIf { it.isNotBlank() },
            )
        }
        val totalTransfers = transfers.sumOf { it.amount }

        val bankRows = bankSummaries.map { bs ->
            StatementBankRow(
                id = bs.bank.id,
                name = bs.bank.name,
                accountType = bs.bank.accountType,
                formattedBalance = DateUtils.formatMoney(bs.currentBalance)
            )
        }

        val loanRowsChrono = chronologicalRows.filter { isLoanRow(it) }
        var loanIncome = 0.0
        var loanExpense = 0.0
        var loanRunning = 0.0
        val loanRows = loanRowsChrono.map { row ->
            if (row.kind == StatementEntryKind.INCOME) {
                loanIncome += row.credit
                loanRunning += row.credit
            } else {
                loanExpense += row.debit
                loanRunning -= row.debit
            }
            row.copy(
                runningNet = loanRunning,
                runningNetLabel = "Net: ${DateUtils.formatMoney(loanRunning, showSign = true)}"
            )
        }.asReversed()

        var allTimeLoanIncome = 0.0
        var allTimeLoanExpense = 0.0
        allTransactions.forEach { tx ->
            if (isLoanCategory(tx.category)) {
                if (TransactionType.isIncomeRaw(tx.type)) {
                    allTimeLoanIncome += tx.amount
                } else {
                    allTimeLoanExpense += tx.amount
                }
            }
        }
        val availableLoanAmount = allTimeLoanIncome - allTimeLoanExpense

        val activeBankIds = bankSummaries.map { it.bank.id }.toSet()
        val totalBankOpeningBalance = bankSummaries.sumOf { it.bank.openingBalance }
        var priorIncome = 0.0
        var priorOutflow = 0.0
        var allTimeIncome = 0.0
        var allTimeOutflow = 0.0
        var unbankedNet = 0.0

        allTransactions.forEach { tx ->
            val isInc = TransactionType.isIncomeRaw(tx.type)
            val isUnlinked = activeBankIds.isNotEmpty() && tx.bankId !in activeBankIds
            if (isInc) {
                allTimeIncome += tx.amount
                if (periodStartEpochDay != null && tx.dateEpochDay < periodStartEpochDay) {
                    priorIncome += tx.amount
                }
                if (isUnlinked) unbankedNet += tx.amount
            } else {
                allTimeOutflow += tx.amount
                if (periodStartEpochDay != null && tx.dateEpochDay < periodStartEpochDay) {
                    priorOutflow += tx.amount
                }
                if (isUnlinked) unbankedNet -= tx.amount
            }
        }
        allBajar.forEach { b ->
            allTimeOutflow += b.amount
            if (periodStartEpochDay != null && b.dateEpochDay < periodStartEpochDay) {
                priorOutflow += b.amount
            }
            if (activeBankIds.isNotEmpty() && b.bankId !in activeBankIds) {
                unbankedNet -= b.amount
            }
        }
        var orphanedTransferMismatch = 0.0
        if (activeBankIds.isNotEmpty()) {
            allTransfers.forEach { tr ->
                val fromActive = tr.fromBankId in activeBankIds
                val toActive = tr.toBankId in activeBankIds
                if (fromActive != toActive) {
                    orphanedTransferMismatch += if (toActive) tr.amount else -tr.amount
                }
            }
        }
        val broughtForwardBalance = totalBankOpeningBalance + priorIncome - priorOutflow
        val closingPeriodBalance = broughtForwardBalance + netCashflow
        val allTimeExpectedBalance = totalBankOpeningBalance + allTimeIncome - allTimeOutflow + orphanedTransferMismatch

        val base = FinancialStatementData(
            periodMode = periodMode,
            categoryFilter = ReportCategoryFilter.ALL,
            periodTitle = periodTitle,
            accountHolder = accountHolder?.takeIf { it.isNotBlank() } ?: "Primary Account",
            totalIncome = totalIncome,
            totalGeneralExpense = totalGeneralExpense,
            totalBajarExpense = totalBajarExpense,
            netCashflow = netCashflow,
            totalMeals = totalMeals,
            mealRate = mealRate,
            totalBankBalance = totalBankBalance,
            bankSummaries = bankSummaries,
            categoryTotals = categoryTotals,
            categoryBreakdowns = categoryBreakdowns,
            incomeCategoryBreakdowns = incomeCategoryBreakdowns,
            ledgerRows = ledgerRows,
            meals = sortedMeals,
            mealRows = mealRows,
            bankRows = bankRows,
            loanRows = loanRows,
            loanIncome = loanIncome,
            loanExpense = loanExpense,
            allTimeLoanIncome = allTimeLoanIncome,
            allTimeLoanExpense = allTimeLoanExpense,
            availableLoanAmount = availableLoanAmount,
            transfers = sortedTransfers,
            transferRows = transferRows,
            totalTransfers = totalTransfers,
            totalBankOpeningBalance = totalBankOpeningBalance,
            broughtForwardBalance = broughtForwardBalance,
            closingPeriodBalance = closingPeriodBalance,
            allTimeExpectedBalance = allTimeExpectedBalance,
            unbankedNetAmount = unbankedNet,
            formattedIncome = DateUtils.formatMoney(totalIncome),
            formattedGeneralExpense = DateUtils.formatMoney(totalGeneralExpense),
            formattedBajarExpense = DateUtils.formatMoney(totalBajarExpense),
            formattedNetCashflow = DateUtils.formatMoney(netCashflow, showSign = true),
            formattedBroughtForwardBalance = DateUtils.formatMoney(broughtForwardBalance),
            formattedClosingPeriodBalance = DateUtils.formatMoney(closingPeriodBalance),
            formattedAvailableLoanAmount = DateUtils.formatMoney(availableLoanAmount),
            formattedTotalTransfers = DateUtils.formatMoney(totalTransfers),
            formattedTotalMeals = DateUtils.formatMealCount(totalMeals),
            formattedMealDays = "${sortedMeals.size} days",
            formattedMealRate = if (totalMeals > 0) "${DateUtils.formatMoney(mealRate)} / meal" else "N/A",
        )
        return applyCategoryFilter(base, categoryFilter)
    }

    fun applyCategoryFilter(
        base: FinancialStatementData,
        categoryFilter: ReportCategoryFilter,
    ): FinancialStatementData {
        if (base.categoryFilter == categoryFilter) return base
        return when (categoryFilter) {
            ReportCategoryFilter.ALL,
            ReportCategoryFilter.ENTRIES,
            ReportCategoryFilter.MEALS -> base.copy(categoryFilter = categoryFilter)

            ReportCategoryFilter.INCOME -> {
                val filteredChrono = base.ledgerRows
                    .asReversed()
                    .filter { it.kind == StatementEntryKind.INCOME }
                var running = 0.0
                val recomputedDesc = ArrayList<StatementLedgerRow>(filteredChrono.size)
                filteredChrono.forEach { row ->
                    running += row.credit
                    recomputedDesc.add(
                        row.copy(
                            runningNet = running,
                            runningNetLabel = "Net: ${DateUtils.formatMoney(running, showSign = true)}"
                        )
                    )
                }
                recomputedDesc.reverse()
                base.copy(
                    categoryFilter = ReportCategoryFilter.INCOME,
                    totalGeneralExpense = 0.0,
                    totalBajarExpense = 0.0,
                    netCashflow = base.totalIncome,
                    categoryTotals = emptyList(),
                    categoryBreakdowns = emptyList(),
                    incomeCategoryBreakdowns = base.incomeCategoryBreakdowns,
                    ledgerRows = recomputedDesc,
                    formattedGeneralExpense = DateUtils.formatMoney(0.0),
                    formattedBajarExpense = DateUtils.formatMoney(0.0),
                    formattedNetCashflow = DateUtils.formatMoney(base.totalIncome, showSign = true)
                )
            }

            ReportCategoryFilter.KHOROCH -> {
                val filteredChrono = base.ledgerRows
                    .asReversed()
                    .filter { it.kind != StatementEntryKind.INCOME }
                var running = 0.0
                val recomputedDesc = ArrayList<StatementLedgerRow>(filteredChrono.size)
                filteredChrono.forEach { row ->
                    running -= row.debit
                    recomputedDesc.add(
                        row.copy(
                            runningNet = running,
                            runningNetLabel = "Net: ${DateUtils.formatMoney(running, showSign = true)}"
                        )
                    )
                }
                recomputedDesc.reverse()
                val outflow = base.totalGeneralExpense + base.totalBajarExpense
                base.copy(
                    categoryFilter = ReportCategoryFilter.KHOROCH,
                    totalIncome = 0.0,
                    netCashflow = -outflow,
                    incomeCategoryBreakdowns = emptyList(),
                    ledgerRows = recomputedDesc,
                    formattedIncome = DateUtils.formatMoney(0.0),
                    formattedNetCashflow = DateUtils.formatMoney(-outflow, showSign = true)
                )
            }

            ReportCategoryFilter.LOAN -> {
                val filteredChrono = base.ledgerRows
                    .asReversed()
                    .filter { isLoanRow(it) }
                var running = 0.0
                val recomputedDesc = ArrayList<StatementLedgerRow>(filteredChrono.size)
                filteredChrono.forEach { row ->
                    val netDelta = if (row.kind == StatementEntryKind.INCOME) row.credit else -row.debit
                    running += netDelta
                    recomputedDesc.add(
                        row.copy(
                            runningNet = running,
                            runningNetLabel = "Net: ${DateUtils.formatMoney(running, showSign = true)}"
                        )
                    )
                }
                recomputedDesc.reverse()
                val loanIncome = filteredChrono.filter { it.kind == StatementEntryKind.INCOME }.sumOf { it.credit }
                val loanExpense = filteredChrono.filter { it.kind != StatementEntryKind.INCOME }.sumOf { it.debit }
                val loanBreakdowns = if (loanExpense > 0.0) {
                    recomputedDesc
                        .filter { it.kind != StatementEntryKind.INCOME }
                        .groupBy { it.particulars }
                        .entries
                        .map { (cat, rows) ->
                            val catTotal = rows.sumOf { it.debit }
                            val share = (catTotal / loanExpense) * 100.0
                            val countStr = if (rows.size == 1) "1 entry" else "${rows.size} entries"
                            val shareStr = "${DateUtils.formatGroupedNumber(share, 1)}%"
                            CategoryBreakdownItem(
                                category = cat,
                                totalAmount = catTotal,
                                entryCount = rows.size,
                                sharePercent = share,
                                entries = rows,
                                isIncome = false,
                                formattedTotal = DateUtils.formatMoney(catTotal),
                                summarySubtitle = "$countStr • $shareStr of outflow • Tap for details",
                                progressFraction = (share / 100.0).toFloat().coerceIn(0f, 1f),
                            )
                        }
                        .sortedByDescending { it.totalAmount }
                } else {
                    emptyList()
                }
                val loanIncomeBreakdowns = if (loanIncome > 0.0) {
                    recomputedDesc
                        .filter { it.kind == StatementEntryKind.INCOME }
                        .groupBy { it.particulars }
                        .entries
                        .map { (cat, rows) ->
                            val catTotal = rows.sumOf { it.credit }
                            val share = (catTotal / loanIncome) * 100.0
                            val countStr = if (rows.size == 1) "1 entry" else "${rows.size} entries"
                            val shareStr = "${DateUtils.formatGroupedNumber(share, 1)}%"
                            CategoryBreakdownItem(
                                category = cat,
                                totalAmount = catTotal,
                                entryCount = rows.size,
                                sharePercent = share,
                                entries = rows,
                                isIncome = true,
                                formattedTotal = DateUtils.formatMoney(catTotal),
                                summarySubtitle = "$countStr • $shareStr of inflow • Tap for details",
                                progressFraction = (share / 100.0).toFloat().coerceIn(0f, 1f),
                            )
                        }
                        .sortedByDescending { it.totalAmount }
                } else {
                    emptyList()
                }
                base.copy(
                    categoryFilter = ReportCategoryFilter.LOAN,
                    totalIncome = loanIncome,
                    totalGeneralExpense = loanExpense,
                    totalBajarExpense = 0.0,
                    netCashflow = loanIncome - loanExpense,
                    categoryTotals = loanBreakdowns.map { it.category to it.totalAmount },
                    categoryBreakdowns = loanBreakdowns,
                    incomeCategoryBreakdowns = loanIncomeBreakdowns,
                    ledgerRows = recomputedDesc,
                    loanRows = recomputedDesc,
                    formattedIncome = DateUtils.formatMoney(loanIncome),
                    formattedGeneralExpense = DateUtils.formatMoney(loanExpense),
                    formattedBajarExpense = DateUtils.formatMoney(0.0),
                    formattedNetCashflow = DateUtils.formatMoney(loanIncome - loanExpense, showSign = true)
                )
            }

            ReportCategoryFilter.INTER_TRANSFER -> {
                base.copy(
                    categoryFilter = ReportCategoryFilter.INTER_TRANSFER,
                    totalIncome = 0.0,
                    totalGeneralExpense = 0.0,
                    totalBajarExpense = 0.0,
                    netCashflow = 0.0,
                    ledgerRows = emptyList(),
                    mealRows = emptyList(),
                    transferRows = base.transferRows,
                    formattedIncome = DateUtils.formatMoney(0.0),
                    formattedGeneralExpense = DateUtils.formatMoney(0.0),
                    formattedBajarExpense = DateUtils.formatMoney(0.0),
                    formattedNetCashflow = DateUtils.formatMoney(0.0)
                )
            }
        }
    }

    private val CATEGORY_TOKEN_SPLIT_REGEX = Regex("[\\s,/;&()\\-_+.:]+")
    private val UNAMBIGUOUS_LOAN_SUBSTRINGS = listOf(
        "loan",
        "borrow",
        "debt",
        "lending",
        "লোন",
        "লোণ",
        "ঋণ",
        "কর্জ",
        "হাওলাত",
        "लोन",
        "कर्ज़",
        "कर्ज",
        "उधार",
        "قرض",
        "préstamo",
        "prestamo",
        "empréstimo",
        "emprestimo",
        "pinjaman",
        "kredi",
        "ローン"
    )
    private val LOAN_EXACT_TOKENS = setOf(
        "ধার",
        "dhar",
        "rin",
        "karja",
        "korjo",
        "hawlat",
        "howlat",
        "emi",
        "lend",
        "lends",
        "lent",
        "prêt",
        "pret",
        "borç",
        "borc",
        "kredit"
    )

    fun isLoanCategory(category: String): Boolean {
        val trimmed = category.trim()
        if (trimmed.isEmpty()) return false
        val lower = trimmed.lowercase(Locale.ROOT)
        if (UNAMBIGUOUS_LOAN_SUBSTRINGS.any { lower.contains(it) }) return true
        val tokens = lower.split(CATEGORY_TOKEN_SPLIT_REGEX).filter { it.isNotEmpty() }
        return tokens.any { it in LOAN_EXACT_TOKENS }
    }

    private fun isLoanRow(row: StatementLedgerRow): Boolean {
        return row.kind != StatementEntryKind.BAJAR &&
            isLoanCategory(row.particulars)
    }

    fun pdfChronologicalLedgerRows(statement: FinancialStatementData): List<StatementLedgerRow> =
        statement.ledgerRows.asReversed()

    fun pdfChronologicalLoanRows(statement: FinancialStatementData): List<StatementLedgerRow> =
        statement.loanRows.asReversed()

    fun pdfChronologicalMeals(statement: FinancialStatementData): List<MealLog> =
        statement.meals.sortedWith(
            compareBy<MealLog> { it.dateEpochDay }
                .thenBy { it.createdAt.epochMillisFast }
                .thenBy { it.id }
        )

    fun pdfChronologicalTransferRows(statement: FinancialStatementData): List<StatementTransferRow> =
        statement.transferRows.asReversed()

    fun formatPdfAmount(amount: Double, showSign: Boolean = false): String {
        val formatted = DateUtils.formatGroupedNumber(amount, 2)
        val code = DateUtils.pdfCurrencyCode
        return when {
            amount < 0 && formatted != "0" -> "-$code $formatted"
            showSign && amount > 0 && formatted != "0" -> "+$code $formatted"
            else -> "$code $formatted"
        }
    }

    fun suggestedPdfFileName(statement: FinancialStatementData): String {
        val safePeriod = statement.periodTitle
            .replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
            .replace(Regex("_+"), "_")
            .trim('_')
        val categorySuffix = when (statement.categoryFilter) {
            ReportCategoryFilter.ALL -> ""
            ReportCategoryFilter.ENTRIES -> "entries_"
            ReportCategoryFilter.INCOME -> "income_"
            ReportCategoryFilter.KHOROCH -> "expenses_"
            ReportCategoryFilter.LOAN -> "loan_"
            ReportCategoryFilter.MEALS -> "meals_"
            ReportCategoryFilter.INTER_TRANSFER -> "inter_transfer_"
        }
        return "Nazmun_Manager_Statement_${categorySuffix}${statement.periodMode.name.lowercase()}_$safePeriod.pdf"
    }

    private data class RawStatementItem(
        val id: String,
        val dateEpochDay: Long,
        val sortPriority: Int,
        val createdMillis: Long,
        val kind: StatementEntryKind,
        val particulars: String,
        val details: String,
        val bankName: String,
        val debit: Double,
        val credit: Double,
    )
}
