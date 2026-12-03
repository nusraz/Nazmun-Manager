package com.example.util

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.core.content.FileProvider
import com.example.model.BajarLog
import com.example.model.BankSummary
import com.example.model.FinanceTransaction
import com.example.model.MealLog
import com.example.model.TransactionType
import com.example.model.TransferLog
import com.example.model.epochMillisFast
import java.io.File

object ReportExporter {

    fun buildTextSummary(
        periodTitle: String,
        income: Double,
        generalExpense: Double,
        bajarExpense: Double,
        totalMeals: Double,
        mealRate: Double,
        bankSummaries: List<BankSummary>,
        transactions: List<FinanceTransaction>,
        meals: List<MealLog>,
        bajar: List<BajarLog>,
        transfers: List<TransferLog> = emptyList(),
        availableLoanAmount: Double? = null,
        rangeAvailableLoanAmount: Double? = null,
    ): String {
        val totalExpense = generalExpense + bajarExpense
        val net = income - totalExpense
        val totalTransferAmt = transfers.sumOf { it.amount }
        return buildString {
            appendLine("Nazmun Manager Report — $periodTitle")
            appendLine("====================================")
            appendLine("Total Income:      ${DateUtils.formatMoney(income)}")
            appendLine("General Expense:   ${DateUtils.formatMoney(generalExpense)}")
            appendLine("Bajar Expense:     ${DateUtils.formatMoney(bajarExpense)}")
            appendLine("Total Outflow:     ${DateUtils.formatMoney(totalExpense)}")
            appendLine("Net Balance:       ${DateUtils.formatMoney(net, showSign = true)}")
            appendLine("Inter Transfer:    ${DateUtils.formatMoney(totalTransferAmt)} (${transfers.size} transfers, neutral)")
            if (rangeAvailableLoanAmount != null) {
                appendLine("Available Loan:    ${DateUtils.formatMoney(rangeAvailableLoanAmount)} (Date Range)")
            }
            if (availableLoanAmount != null) {
                appendLine("Available Loan:    ${DateUtils.formatMoney(availableLoanAmount)} (All Months)")
            }
            appendLine()
            appendLine("Meal & Bajar Hishab")
            appendLine("------------------------------------")
            appendLine("Total Meals:       ${DateUtils.formatMealCount(totalMeals)}")
            appendLine("Per-Meal Rate:     ${DateUtils.formatMoney(mealRate)}")
            appendLine()
            if (bankSummaries.isNotEmpty()) {
                appendLine("Bank & Wallet Balances")
                appendLine("------------------------------------")
                bankSummaries.forEach { bs ->
                    appendLine("${bs.bank.name} (${bs.bank.accountType}): ${DateUtils.formatMoney(bs.currentBalance)}")
                }
                appendLine()
            }
            appendLine("Entries: ${transactions.size} transactions, ${meals.size} meal days, ${bajar.size} bajar entries, ${transfers.size} inter transfers")
        }
    }

    fun shareTextReport(context: Context, title: String, content: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Nazmun Manager Report - $title")
            putExtra(Intent.EXTRA_TEXT, content)
        }
        try {
            context.startActivity(Intent.createChooser(intent, "Share Report"))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, "No app available to share report.", Toast.LENGTH_SHORT).show()
        }
    }

    fun exportCsvAndShare(
        context: Context,
        periodTitle: String,
        transactions: List<FinanceTransaction>,
        meals: List<MealLog>,
        bajar: List<BajarLog>,
        bankSummaries: List<BankSummary>,
        transfers: List<TransferLog> = emptyList(),
    ) {
        val reportsDir = File(context.cacheDir, "reports").apply { mkdirs() }
        val safeName = periodTitle.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        val csvFile = File(reportsDir, "Nazmun_Manager_$safeName.csv")

        val orderedTx = transactions.sortedWith(
            compareBy<FinanceTransaction> { it.dateEpochDay }
                .thenBy { it.createdAt.epochMillisFast }
                .thenBy { it.id }
        )
        val orderedBajar = bajar.sortedWith(
            compareBy<BajarLog> { it.dateEpochDay }
                .thenBy { it.createdAt.epochMillisFast }
                .thenBy { it.id }
        )
        val orderedTransfers = transfers.sortedWith(
            compareBy<TransferLog> { it.dateEpochDay }
                .thenBy { it.createdAt.epochMillisFast }
                .thenBy { it.id }
        )
        val orderedMeals = meals.sortedWith(
            compareBy<MealLog> { it.dateEpochDay }
                .thenBy { it.createdAt.epochMillisFast }
                .thenBy { it.id }
        )

        val csv = buildString {
            appendLine("Section,Date,TypeOrMeal,TitleOrCategory,Bank,AmountOrTotalMeals,Details")
            orderedTx.forEach { tx ->
                appendLine(
                    listOf(
                        "Transaction",
                        DateUtils.epochDayToIsoDate(tx.dateEpochDay),
                        tx.type,
                        escapeCsv(tx.category),
                        escapeCsv(tx.bankName),
                        tx.amount.toString(),
                        escapeCsv(tx.note.orEmpty())
                    ).joinToString(",")
                )
            }
            orderedBajar.forEach { b ->
                appendLine(
                    listOf(
                        "Bajar",
                        DateUtils.epochDayToIsoDate(b.dateEpochDay),
                        TransactionType.EXPENSE.name,
                        escapeCsv(b.itemTitle),
                        escapeCsv(b.bankName),
                        b.amount.toString(),
                        escapeCsv(b.quantityNote.orEmpty())
                    ).joinToString(",")
                )
            }
            orderedTransfers.forEach { tr ->
                appendLine(
                    listOf(
                        "InterTransfer",
                        DateUtils.epochDayToIsoDate(tr.dateEpochDay),
                        "TRANSFER",
                        escapeCsv("${tr.fromBankName} -> ${tr.toBankName}"),
                        escapeCsv(tr.toBankName),
                        tr.amount.toString(),
                        escapeCsv(tr.note.orEmpty())
                    ).joinToString(",")
                )
            }
            orderedMeals.forEach { m ->
                appendLine(
                    listOf(
                        "Meal",
                        DateUtils.epochDayToIsoDate(m.dateEpochDay),
                        "B:${m.breakfastCount} L:${m.lunchCount} D:${m.dinnerCount}",
                        "Daily Meal",
                        "-",
                        m.totalMeals.toString(),
                        escapeCsv(m.note.orEmpty())
                    ).joinToString(",")
                )
            }
            bankSummaries.forEach { bs ->
                appendLine(
                    listOf(
                        "BankBalance",
                        DateUtils.epochDayToIsoDate(DateUtils.todayEpochDay()),
                        bs.bank.accountType,
                        escapeCsv(bs.bank.name),
                        escapeCsv(bs.bank.name),
                        bs.currentBalance.toString(),
                        "Opening: ${bs.bank.openingBalance}"
                    ).joinToString(",")
                )
            }
        }

        csvFile.writeText(csv)
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            csvFile
        )
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/csv"
            putExtra(Intent.EXTRA_SUBJECT, "Nazmun Manager CSV - $periodTitle")
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        try {
            context.startActivity(Intent.createChooser(shareIntent, "Export CSV for Google Sheets"))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, "No app available to export CSV.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun escapeCsv(raw: String): String {
        val escaped = raw.replace("\"", "\"\"")
        return "\"$escaped\""
    }
}
