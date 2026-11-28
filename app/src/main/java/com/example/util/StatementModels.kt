package com.example.util

import com.example.model.BajarLog
import com.example.model.BankSummary
import com.example.model.FinanceTransaction
import com.example.model.MealLog
import com.example.model.ReportCategoryFilter
import com.example.model.ReportPeriodMode
import com.example.model.TransactionType
import java.text.DecimalFormat
import kotlin.math.abs

enum class StatementEntryKind(val label: String) {
    INCOME("INCOME"),
    EXPENSE("KHOROCH"),
    BAJAR("BAJAR")
}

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
)

data class CategoryBreakdownItem(
    val category: String,
    val totalAmount: Double,
    val entryCount: Int,
    val sharePercent: Double,
    val entries: List<StatementLedgerRow>,
)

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
    val ledgerRows: List<StatementLedgerRow>,
    val meals: List<MealLog>,
) {
    val totalOutflow: Double get() = totalGeneralExpense + totalBajarExpense
    val totalEntryCount: Int
        get() = when (categoryFilter) {
            ReportCategoryFilter.ALL -> ledgerRows.size + meals.size
            ReportCategoryFilter.ENTRIES -> ledgerRows.size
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
        val totalIncome = transactions
            .filter { it.type == TransactionType.INCOME.name }
            .sumOf { it.amount }
        val totalGeneralExpense = transactions
            .filter { it.type == TransactionType.EXPENSE.name }
            .sumOf { it.amount }
        val totalBajarExpense = bajar.sumOf { it.amount }
        val totalOutflow = totalGeneralExpense + totalBajarExpense
        val netCashflow = totalIncome - totalOutflow
        val totalMeals = meals.sumOf { it.totalMeals }
        val mealRate = if (totalMeals > 0.0) totalBajarExpense / totalMeals else 0.0
        val totalBankBalance = bankSummaries.sumOf { it.currentBalance }

        val combinedUnsorted = buildList {
            transactions.forEach { tx ->
                val isIncome = tx.type == TransactionType.INCOME.name
                add(
                    RawStatementItem(
                        id = "tx_${tx.id}",
                        dateEpochDay = tx.dateEpochDay,
                        sortPriority = if (isIncome) 0 else 1,
                        createdMillis = tx.createdAt?.toDate()?.time ?: 0L,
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
                add(
                    RawStatementItem(
                        id = "bj_${b.id}",
                        dateEpochDay = b.dateEpochDay,
                        sortPriority = 2,
                        createdMillis = b.createdAt?.toDate()?.time ?: 0L,
                        kind = StatementEntryKind.BAJAR,
                        particulars = b.itemTitle.ifBlank { "Bajar Item" },
                        details = b.quantityNote?.trim().orEmpty(),
                        bankName = b.bankName.ifBlank { "-" },
                        debit = b.amount,
                        credit = 0.0
                    )
                )
            }
        }.sortedWith(
            compareBy<RawStatementItem>(
                { it.dateEpochDay },
                { it.createdMillis },
                { it.sortPriority },
                { it.id }
            )
        )

        var running = 0.0
        val chronologicalRows = combinedUnsorted.map { item ->
            running += item.credit - item.debit
            StatementLedgerRow(
                id = item.id,
                dateEpochDay = item.dateEpochDay,
                dateLabel = DateUtils.epochDayToDisplayDate(item.dateEpochDay),
                kind = item.kind,
                particulars = item.particulars,
                details = item.details,
                bankName = item.bankName,
                debit = item.debit,
                credit = item.credit,
                runningNet = running
            )
        }

        // Latest entries on top, older entries descending below
        val ledgerRows = chronologicalRows.asReversed()

        val categoryEntriesMap = linkedMapOf<String, MutableList<StatementLedgerRow>>()
        ledgerRows.forEach { row ->
            val catKey = when (row.kind) {
                StatementEntryKind.EXPENSE -> row.particulars
                StatementEntryKind.BAJAR -> "Bajar (Grocery)"
                StatementEntryKind.INCOME -> null
            }
            if (catKey != null) {
                categoryEntriesMap.getOrPut(catKey) { mutableListOf() }.add(row)
            }
        }

        val categoryBreakdowns = categoryEntriesMap.entries
            .map { (cat, rows) ->
                val catTotal = rows.sumOf { it.debit }
                val share = if (totalOutflow > 0.0) (catTotal / totalOutflow) * 100.0 else 0.0
                CategoryBreakdownItem(
                    category = cat,
                    totalAmount = catTotal,
                    entryCount = rows.size,
                    sharePercent = share,
                    entries = rows
                )
            }
            .sortedByDescending { it.totalAmount }

        val categoryTotals = categoryBreakdowns.map { it.category to it.totalAmount }

        val sortedMeals = meals.sortedWith(
            compareByDescending<MealLog> { it.dateEpochDay }
                .thenByDescending { it.createdAt?.toDate()?.time ?: 0L }
                .thenByDescending { it.id }
        )

        return FinancialStatementData(
            periodMode = periodMode,
            categoryFilter = categoryFilter,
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
            ledgerRows = ledgerRows,
            meals = sortedMeals
        )
    }

    fun formatPdfAmount(amount: Double, showSign: Boolean = false): String {
        val df = DecimalFormat("#,##0.##")
        val formatted = df.format(abs(amount))
        return when {
            amount < 0 -> "-Tk $formatted"
            showSign && amount > 0 -> "+Tk $formatted"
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
