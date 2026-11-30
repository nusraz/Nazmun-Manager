package com.example.util

import androidx.compose.runtime.Immutable
import com.example.model.BajarLog
import com.example.model.BankSummary
import com.example.model.FinanceTransaction
import com.example.model.MealLog
import com.example.model.ReportCategoryFilter
import com.example.model.ReportPeriodMode
import com.example.model.TransactionType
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
    val availableLoanAmount: Double = loanIncome - loanExpense,
    val formattedIncome: String = DateUtils.formatMoney(totalIncome),
    val formattedGeneralExpense: String = DateUtils.formatMoney(totalGeneralExpense),
    val formattedBajarExpense: String = DateUtils.formatMoney(totalBajarExpense),
    val formattedNetCashflow: String = DateUtils.formatMoney(netCashflow, showSign = true),
    val formattedAvailableLoanAmount: String = DateUtils.formatMoney(availableLoanAmount),
    val formattedTotalMeals: String = DateUtils.formatMealCount(totalMeals),
    val formattedMealDays: String = "${meals.size} days",
    val formattedMealRate: String = if (totalMeals > 0) "${DateUtils.formatMoney(mealRate)} / meal" else "N/A",
) {
    val totalOutflow: Double get() = totalGeneralExpense + totalBajarExpense
    val totalEntryCount: Int
        get() = when (categoryFilter) {
            ReportCategoryFilter.ALL -> ledgerRows.size + meals.size
            ReportCategoryFilter.ENTRIES,
            ReportCategoryFilter.INCOME,
            ReportCategoryFilter.KHOROCH,
            ReportCategoryFilter.LOAN -> ledgerRows.size
            ReportCategoryFilter.MEALS -> meals.size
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
        bankSummaries: List<BankSummary>,
        categoryFilter: ReportCategoryFilter = ReportCategoryFilter.ALL,
    ): FinancialStatementData {
        var totalIncome = 0.0
        var totalGeneralExpense = 0.0
        var totalBajarExpense = 0.0
        var totalMeals = 0.0

        val combinedUnsorted = ArrayList<RawStatementItem>(transactions.size + bajar.size)
        transactions.forEach { tx ->
            val isIncome = tx.type == TransactionType.INCOME.name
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
        val availableLoanAmount = loanIncome - loanExpense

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
            availableLoanAmount = availableLoanAmount,
            formattedIncome = DateUtils.formatMoney(totalIncome),
            formattedGeneralExpense = DateUtils.formatMoney(totalGeneralExpense),
            formattedBajarExpense = DateUtils.formatMoney(totalBajarExpense),
            formattedNetCashflow = DateUtils.formatMoney(netCashflow, showSign = true),
            formattedAvailableLoanAmount = DateUtils.formatMoney(availableLoanAmount),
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
        }
    }

    private fun isLoanRow(row: StatementLedgerRow): Boolean {
        return row.kind != StatementEntryKind.BAJAR &&
            row.particulars.contains("loan", ignoreCase = true)
    }

    fun formatPdfAmount(amount: Double, showSign: Boolean = false): String {
        val formatted = DateUtils.formatGroupedNumber(amount, 2)
        return when {
            amount < 0 && formatted != "0" -> "-Tk $formatted"
            showSign && amount > 0 && formatted != "0" -> "+Tk $formatted"
            else -> "Tk $formatted"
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
