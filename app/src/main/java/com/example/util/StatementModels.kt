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
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.abs

enum class StatementEntryKind(val label: String) {
    INCOME("INCOME"),
    EXPENSE("KHOROCH"),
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
)

@Immutable
data class CategoryBreakdownItem(
    val category: String,
    val totalAmount: Double,
    val entryCount: Int,
    val sharePercent: Double,
    val entries: List<StatementLedgerRow>,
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

    private val pdfAmountFmtLocal = ThreadLocal.withInitial {
        DecimalFormat("#,##0.##", DecimalFormatSymbols.getInstance(Locale.US))
    }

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
                .thenByDescending { it.createdAt.epochMillisFast }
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
        val formatted = pdfAmountFmtLocal.get()!!.format(abs(amount))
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
