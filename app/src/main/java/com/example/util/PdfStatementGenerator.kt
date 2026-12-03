package com.example.util

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.example.model.BankAccountType
import com.example.model.ReportCategoryFilter
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object PdfStatementGenerator {

    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN_X = 34f
    private const val CONTENT_WIDTH = PAGE_WIDTH - (MARGIN_X * 2f)
    private const val TOP_START_Y = 34f
    private const val CONTINUATION_TOP_Y = 66f
    private const val MAX_CONTENT_Y = 784f
    private const val FOOTER_Y = 814f

    private val BRAND_EMERALD = Color.rgb(11, 110, 79)
    private val BRAND_EMERALD_DARK = Color.rgb(7, 74, 53)
    private val BRAND_EMERALD_TINT = Color.rgb(235, 246, 241)
    private val INK_PRIMARY = Color.rgb(20, 28, 36)
    private val INK_SECONDARY = Color.rgb(90, 102, 114)
    private val BORDER_LIGHT = Color.rgb(214, 222, 228)
    private val ZEBRA_BG = Color.rgb(248, 250, 252)
    private val INCOME_GREEN = Color.rgb(15, 138, 75)
    private val EXPENSE_RED = Color.rgb(198, 40, 40)
    private val BAJAR_AMBER = Color.rgb(180, 98, 12)

    fun suggestedFileName(statement: FinancialStatementData): String =
        StatementBuilder.suggestedPdfFileName(statement)

    fun generateCachedPdf(
        context: Context,
        statement: FinancialStatementData,
    ): File {
        val reportsDir = File(context.cacheDir, "reports").apply { mkdirs() }
        val outFile = File(reportsDir, suggestedFileName(statement))
        reportsDir.listFiles()?.forEach { file ->
            if (file.isFile && file.name != outFile.name) {
                file.delete()
            }
        }
        FileOutputStream(outFile).use { fos ->
            writePdfToStream(statement, fos)
        }
        return outFile
    }

    fun writePdfToStream(
        statement: FinancialStatementData,
        outputStream: OutputStream,
    ) {
        val generatedAt = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US).format(Date())

        // Pass 1: measure total page count cleanly
        val totalPages = renderInternal(
            statement = statement,
            generatedAt = generatedAt,
            document = null,
            totalPages = 1
        )

        // Pass 2: render full PDF with exact Page X of Y footers
        val document = PdfDocument()
        try {
            renderInternal(
                statement = statement,
                generatedAt = generatedAt,
                document = document,
                totalPages = totalPages
            )
            document.writeTo(outputStream)
        } finally {
            document.close()
        }
    }

    fun openPdf(context: Context, file: File, periodTitle: String) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val viewIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/pdf")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(Intent.createChooser(viewIntent, "Open PDF Statement"))
        } catch (_: ActivityNotFoundException) {
            sharePdf(context, file, periodTitle)
        }
    }

    fun sharePdf(context: Context, file: File, periodTitle: String) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_SUBJECT, "Nazmun Manager Account Statement - $periodTitle")
            putExtra(
                Intent.EXTRA_TEXT,
                "Attached is the financial & meal statement from Nazmun Manager for $periodTitle."
            )
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        try {
            context.startActivity(Intent.createChooser(shareIntent, "Share PDF Statement"))
        } catch (_: ActivityNotFoundException) {
            android.widget.Toast.makeText(
                context,
                "No compatible app found to share PDF",
                android.widget.Toast.LENGTH_SHORT
            ).show()
        }
    }

    private fun renderInternal(
        statement: FinancialStatementData,
        generatedAt: String,
        document: PdfDocument?,
        totalPages: Int,
    ): Int {
        val ctx = PdfRenderContext(
            statement = statement,
            generatedAt = generatedAt,
            document = document,
            totalPages = totalPages
        )

        ctx.startFirstPage()
        ctx.drawHeaderBanner()
        ctx.drawSummaryGrid()

        var nextSection = 1
        when (statement.categoryFilter) {
            ReportCategoryFilter.ALL -> {
                if (statement.bankSummaries.isNotEmpty()) {
                    ctx.drawBankBalancesSection(nextSection++)
                }
                ctx.drawStatementLedgerSection(nextSection++)
                if (statement.categoryTotals.isNotEmpty()) {
                    ctx.drawCategoryBreakdownSection(nextSection++)
                }
                if (statement.incomeCategoryBreakdowns.isNotEmpty()) {
                    ctx.drawInflowBreakdownSection(nextSection++)
                }
                if (statement.meals.isNotEmpty()) {
                    ctx.drawMealStatementSection(sectionIndex = nextSection++)
                }
                if (statement.loanRows.isNotEmpty()) {
                    ctx.drawLoanStatementSection(sectionIndex = nextSection++)
                }
                if (statement.transferRows.isNotEmpty()) {
                    ctx.drawInterTransferStatementSection(sectionIndex = nextSection++)
                }
            }
            ReportCategoryFilter.ENTRIES -> {
                if (statement.bankSummaries.isNotEmpty()) {
                    ctx.drawBankBalancesSection(nextSection++)
                }
                ctx.drawStatementLedgerSection(nextSection++)
                if (statement.categoryTotals.isNotEmpty()) {
                    ctx.drawCategoryBreakdownSection(nextSection++)
                }
                if (statement.incomeCategoryBreakdowns.isNotEmpty()) {
                    ctx.drawInflowBreakdownSection(nextSection++)
                }
            }
            ReportCategoryFilter.INCOME -> {
                if (statement.bankSummaries.isNotEmpty()) {
                    ctx.drawBankBalancesSection(nextSection++)
                }
                ctx.drawStatementLedgerSection(nextSection++)
                if (statement.incomeCategoryBreakdowns.isNotEmpty()) {
                    ctx.drawInflowBreakdownSection(nextSection++)
                }
            }
            ReportCategoryFilter.KHOROCH -> {
                if (statement.bankSummaries.isNotEmpty()) {
                    ctx.drawBankBalancesSection(nextSection++)
                }
                ctx.drawStatementLedgerSection(nextSection++)
                if (statement.categoryTotals.isNotEmpty()) {
                    ctx.drawCategoryBreakdownSection(nextSection++)
                }
            }
            ReportCategoryFilter.LOAN -> {
                if (statement.bankSummaries.isNotEmpty()) {
                    ctx.drawBankBalancesSection(nextSection++)
                }
                ctx.drawStatementLedgerSection(nextSection++)
            }
            ReportCategoryFilter.MEALS -> {
                ctx.drawMealStatementSection(forceShowEmpty = true, sectionIndex = nextSection++)
            }
            ReportCategoryFilter.INTER_TRANSFER -> {
                if (statement.bankSummaries.isNotEmpty()) {
                    ctx.drawBankBalancesSection(nextSection++)
                }
                ctx.drawInterTransferStatementSection(forceShowEmpty = true, sectionIndex = nextSection++)
            }
        }

        ctx.finishCurrentPage()
        return ctx.pageNumber
    }

    private class PdfRenderContext(
        val statement: FinancialStatementData,
        val generatedAt: String,
        val document: PdfDocument?,
        val totalPages: Int,
    ) {
        var pageNumber = 0
        var y = TOP_START_Y
        private var currentPage: PdfDocument.Page? = null
        private var canvas: Canvas? = null

        private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 0.8f
        }
        private val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            color = Color.WHITE
            textSize = 18f
        }
        private val sectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            color = BRAND_EMERALD_DARK
            textSize = 11.5f
        }
        private val headerCellPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            color = Color.WHITE
            textSize = 8.5f
        }
        private val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            color = INK_PRIMARY
            textSize = 8.8f
        }
        private val bodyBoldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            color = INK_PRIMARY
            textSize = 8.8f
        }
        private val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            color = INK_SECONDARY
            textSize = 7.8f
        }
        private val monoPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
            color = INK_PRIMARY
            textSize = 8.3f
        }
        private val monoBoldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            color = INK_PRIMARY
            textSize = 8.4f
        }
        private val bannerSubPaint = Paint(mutedPaint).apply {
            color = Color.rgb(218, 240, 231)
            textSize = 9.2f
        }
        private val bannerRightTitlePaint = Paint(bodyBoldPaint).apply {
            color = Color.WHITE
            textSize = 10.5f
            textAlign = Paint.Align.RIGHT
        }
        private val bannerRightMetaPaint = Paint(bannerSubPaint).apply {
            textAlign = Paint.Align.RIGHT
            textSize = 8.4f
        }
        private val kpiLabelPaint = Paint(mutedPaint).apply {
            textSize = 7.3f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        private val kpiValPaint = Paint(monoBoldPaint).apply {
            textSize = 10f
        }
        private val tagPaint = Paint(bodyBoldPaint).apply {
            textSize = 7.4f
        }
        private val ellipsisWidthCache = HashMap<Paint, Float>(16)

        private fun ellipsisWidth(paint: Paint): Float =
            ellipsisWidthCache.getOrPut(paint) { paint.measureText("...") }

        fun startFirstPage() {
            pageNumber = 1
            y = TOP_START_Y
            if (document != null) {
                val info = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
                currentPage = document.startPage(info)
                canvas = currentPage?.canvas
            }
        }

        fun ensureSpace(neededHeight: Float, onPageBreakHeader: (() -> Unit)? = null) {
            if (y + neededHeight <= MAX_CONTENT_Y) return
            finishCurrentPage()
            pageNumber += 1
            y = CONTINUATION_TOP_Y
            if (document != null) {
                val info = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
                currentPage = document.startPage(info)
                canvas = currentPage?.canvas
            }
            drawContinuationHeader()
            onPageBreakHeader?.invoke()
        }

        fun finishCurrentPage() {
            val c = canvas
            if (c != null) {
                strokePaint.color = BORDER_LIGHT
                c.drawLine(MARGIN_X, FOOTER_Y - 14f, PAGE_WIDTH - MARGIN_X, FOOTER_Y - 14f, strokePaint)

                mutedPaint.textAlign = Paint.Align.LEFT
                c.drawText("Nazmun Manager • Official Financial Statement", MARGIN_X, FOOTER_Y, mutedPaint)

                mutedPaint.textAlign = Paint.Align.CENTER
                c.drawText("Period: ${statement.periodTitle}", PAGE_WIDTH / 2f, FOOTER_Y, mutedPaint)

                mutedPaint.textAlign = Paint.Align.RIGHT
                c.drawText("Page $pageNumber of $totalPages", PAGE_WIDTH - MARGIN_X, FOOTER_Y, mutedPaint)
                mutedPaint.textAlign = Paint.Align.LEFT
            }
            if (document != null && currentPage != null) {
                document.finishPage(currentPage)
            }
            currentPage = null
            canvas = null
        }

        private fun drawContinuationHeader() {
            val c = canvas ?: return
            fillPaint.color = BRAND_EMERALD
            c.drawRect(MARGIN_X, 28f, PAGE_WIDTH - MARGIN_X, 31f, fillPaint)

            bodyBoldPaint.color = BRAND_EMERALD_DARK
            bodyBoldPaint.textAlign = Paint.Align.LEFT
            c.drawText("NAZMUN MANAGER", MARGIN_X, 46f, bodyBoldPaint)

            mutedPaint.textAlign = Paint.Align.RIGHT
            c.drawText(
                fitText(
                    "${statement.categoryFilter.statementTitle} • ${statement.periodMode.statementLabel}: ${statement.periodTitle}",
                    mutedPaint,
                    CONTENT_WIDTH - 140f
                ),
                PAGE_WIDTH - MARGIN_X,
                46f,
                mutedPaint
            )
            mutedPaint.textAlign = Paint.Align.LEFT

            strokePaint.color = BORDER_LIGHT
            c.drawLine(MARGIN_X, 54f, PAGE_WIDTH - MARGIN_X, 54f, strokePaint)
        }

        fun drawHeaderBanner() {
            val bannerHeight = 82f
            val c = canvas
            if (c != null) {
                val rect = RectF(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + bannerHeight)
                fillPaint.color = BRAND_EMERALD
                c.drawRoundRect(rect, 8f, 8f, fillPaint)

                // Accent strip at bottom of header banner
                fillPaint.color = BRAND_EMERALD_DARK
                c.drawRect(MARGIN_X, y + bannerHeight - 6f, PAGE_WIDTH - MARGIN_X, y + bannerHeight, fillPaint)

                titlePaint.textAlign = Paint.Align.LEFT
                c.drawText("NAZMUN MANAGER", MARGIN_X + 16f, y + 28f, titlePaint)

                c.drawText("Personal Finance, Multi-Bank, Meal & Bajar Statement", MARGIN_X + 16f, y + 44f, bannerSubPaint)
                c.drawText(
                    "Account Holder: ${fitText(statement.accountHolder, bannerSubPaint, 250f)}",
                    MARGIN_X + 16f,
                    y + 62f,
                    bannerSubPaint
                )

                val rightX = PAGE_WIDTH - MARGIN_X - 16f
                c.drawText(statement.categoryFilter.statementTitle.uppercase(), rightX, y + 26f, bannerRightTitlePaint)
                c.drawText(
                    fitText("${statement.periodMode.statementLabel}: ${statement.periodTitle}", bannerRightMetaPaint, 220f),
                    rightX,
                    y + 42f,
                    bannerRightMetaPaint
                )
                c.drawText("Generated: $generatedAt", rightX, y + 56f, bannerRightMetaPaint)
                c.drawText("Currency: ${DateUtils.pdfCurrencyCode}", rightX, y + 69f, bannerRightMetaPaint)
            }
            y += bannerHeight + 14f
        }

        fun drawSummaryGrid() {
            val singleRowGrid = statement.categoryFilter == ReportCategoryFilter.MEALS ||
                statement.categoryFilter == ReportCategoryFilter.INCOME ||
                statement.categoryFilter == ReportCategoryFilter.KHOROCH ||
                statement.categoryFilter == ReportCategoryFilter.LOAN ||
                statement.categoryFilter == ReportCategoryFilter.INTER_TRANSFER
            val boxHeight = if (singleRowGrid) 52f else 96f
            ensureSpace(boxHeight + 10f)
            val c = canvas
            if (c != null) {
                val rect = RectF(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + boxHeight)
                fillPaint.color = BRAND_EMERALD_TINT
                c.drawRoundRect(rect, 6f, 6f, fillPaint)
                strokePaint.color = BORDER_LIGHT
                c.drawRoundRect(rect, 6f, 6f, strokePaint)

                val colW = CONTENT_WIDTH / 4f
                for (i in 1..3) {
                    val vx = MARGIN_X + colW * i
                    c.drawLine(vx, y + 8f, vx, y + boxHeight - 8f, strokePaint)
                }

                when (statement.categoryFilter) {
                    ReportCategoryFilter.MEALS -> {
                        drawKpiCell(c, 0, y, colW, "TOTAL MEALS", DateUtils.formatMealCount(statement.totalMeals), BRAND_EMERALD_DARK)
                        drawKpiCell(c, 1, y, colW, "MEAL DAYS", "${statement.meals.size} days", INK_PRIMARY)
                        drawKpiCell(c, 2, y, colW, "BAJAR EXPENSES", StatementBuilder.formatPdfAmount(statement.totalBajarExpense), BAJAR_AMBER)
                        drawKpiCell(
                            c,
                            3,
                            y,
                            colW,
                            "PER-MEAL RATE",
                            if (statement.totalMeals > 0) StatementBuilder.formatPdfAmount(statement.mealRate) else "N/A",
                            BRAND_EMERALD_DARK
                        )
                    }
                    ReportCategoryFilter.INCOME -> {
                        drawKpiCell(c, 0, y, colW, "TOTAL INCOME", StatementBuilder.formatPdfAmount(statement.totalIncome), INCOME_GREEN)
                        drawKpiCell(c, 1, y, colW, "INCOME ENTRIES", "${statement.ledgerRows.size} items", INK_PRIMARY)
                        drawKpiCell(c, 2, y, colW, "ACCOUNTS", "${statement.bankSummaries.size} banks", INK_PRIMARY)
                        drawKpiCell(c, 3, y, colW, "ALL BANK BALANCE", StatementBuilder.formatPdfAmount(statement.totalBankBalance), BRAND_EMERALD)
                    }
                    ReportCategoryFilter.KHOROCH -> {
                        drawKpiCell(c, 0, y, colW, "GENERAL EXPENSES", StatementBuilder.formatPdfAmount(statement.totalGeneralExpense), EXPENSE_RED)
                        drawKpiCell(c, 1, y, colW, "BAJAR EXPENSES", StatementBuilder.formatPdfAmount(statement.totalBajarExpense), BAJAR_AMBER)
                        drawKpiCell(c, 2, y, colW, "TOTAL EXPENSES", StatementBuilder.formatPdfAmount(statement.totalOutflow), EXPENSE_RED)
                        drawKpiCell(c, 3, y, colW, "ALL BANK BALANCE", StatementBuilder.formatPdfAmount(statement.totalBankBalance), BRAND_EMERALD)
                    }
                    ReportCategoryFilter.LOAN -> {
                        drawKpiCell(c, 0, y, colW, "LOAN INCOME", StatementBuilder.formatPdfAmount(statement.totalIncome), INCOME_GREEN)
                        drawKpiCell(c, 1, y, colW, "LOAN EXPENSES", StatementBuilder.formatPdfAmount(statement.totalGeneralExpense), EXPENSE_RED)
                        drawKpiCell(c, 2, y, colW, "LOAN ENTRIES", "${statement.ledgerRows.size} items", INK_PRIMARY)
                        drawKpiCell(c, 3, y, colW, "AVAILABLE LOAN", StatementBuilder.formatPdfAmount(statement.availableLoanAmount), if (statement.availableLoanAmount >= 0) BRAND_EMERALD else EXPENSE_RED)
                    }
                    ReportCategoryFilter.INTER_TRANSFER -> {
                        drawKpiCell(c, 0, y, colW, "INTER TRANSFERS", StatementBuilder.formatPdfAmount(statement.totalTransfers), BRAND_EMERALD_DARK)
                        drawKpiCell(c, 1, y, colW, "TRANSFER COUNT", "${statement.transferRows.size} items", INK_PRIMARY)
                        drawKpiCell(c, 2, y, colW, "EXPENSE IMPACT", "${DateUtils.pdfCurrencyCode} 0 (Non-Expense)", INK_SECONDARY)
                        drawKpiCell(c, 3, y, colW, "ALL BANK BALANCE", StatementBuilder.formatPdfAmount(statement.totalBankBalance), BRAND_EMERALD)
                    }
                    ReportCategoryFilter.ALL,
                    ReportCategoryFilter.ENTRIES -> {
                        val midY = y + boxHeight / 2f
                        c.drawLine(MARGIN_X + 8f, midY, PAGE_WIDTH - MARGIN_X - 8f, midY, strokePaint)

                        // Row 1 KPIs
                        drawKpiCell(c, 0, y, colW, "TOTAL INCOME", StatementBuilder.formatPdfAmount(statement.totalIncome), INCOME_GREEN)
                        drawKpiCell(c, 1, y, colW, "GENERAL EXPENSES", StatementBuilder.formatPdfAmount(statement.totalGeneralExpense), EXPENSE_RED)
                        drawKpiCell(c, 2, y, colW, "BAJAR EXPENSES", StatementBuilder.formatPdfAmount(statement.totalBajarExpense), BAJAR_AMBER)
                        drawKpiCell(
                            c,
                            3,
                            y,
                            colW,
                            "PERIOD NET FLOW",
                            StatementBuilder.formatPdfAmount(statement.netCashflow, showSign = true),
                            if (statement.netCashflow >= 0) INCOME_GREEN else EXPENSE_RED
                        )

                        // Row 2 KPIs
                        val loanKpiColor = if (statement.availableLoanAmount >= 0) BRAND_EMERALD else EXPENSE_RED
                        if (statement.categoryFilter == ReportCategoryFilter.ENTRIES) {
                            drawKpiCell(c, 0, midY, colW, "INTER TRANSFERS", StatementBuilder.formatPdfAmount(statement.totalTransfers), BRAND_EMERALD_DARK)
                            drawKpiCell(c, 1, midY, colW, "AVAILABLE LOAN", StatementBuilder.formatPdfAmount(statement.availableLoanAmount), loanKpiColor)
                            drawKpiCell(c, 2, midY, colW, "LEDGER ENTRIES", "${statement.ledgerRows.size} items", INK_PRIMARY)
                            drawKpiCell(c, 3, midY, colW, "AVAILABLE BALANCE", StatementBuilder.formatPdfAmount(statement.totalBankBalance), BRAND_EMERALD)
                        } else {
                            drawKpiCell(c, 0, midY, colW, "INTER TRANSFERS", StatementBuilder.formatPdfAmount(statement.totalTransfers), BRAND_EMERALD_DARK)
                            drawKpiCell(c, 1, midY, colW, "AVAILABLE LOAN", StatementBuilder.formatPdfAmount(statement.availableLoanAmount), loanKpiColor)
                            drawKpiCell(
                                c,
                                2,
                                midY,
                                colW,
                                "MEALS & RATE",
                                if (statement.totalMeals > 0) "${DateUtils.formatMealCount(statement.totalMeals)} (${StatementBuilder.formatPdfAmount(statement.mealRate)})" else "0 meals",
                                BRAND_EMERALD_DARK
                            )
                            drawKpiCell(c, 3, midY, colW, "AVAILABLE BALANCE", StatementBuilder.formatPdfAmount(statement.totalBankBalance), BRAND_EMERALD)
                        }
                    }
                }
            }
            y += boxHeight + 16f
        }

        private fun drawKpiCell(
            c: Canvas,
            colIndex: Int,
            rowTop: Float,
            colW: Float,
            label: String,
            value: String,
            valueColor: Int,
        ) {
            val left = MARGIN_X + colW * colIndex + 10f
            kpiValPaint.color = valueColor
            c.drawText(label, left, rowTop + 18f, kpiLabelPaint)
            c.drawText(fitText(value, kpiValPaint, colW - 18f), left, rowTop + 36f, kpiValPaint)
        }

        fun drawBankBalancesSection(sectionIndex: Int = 1) {
            drawSectionHeading("$sectionIndex. BANK & WALLET BALANCES SNAPSHOT")
            val cols = floatArrayOf(155f, 78f, 72f, 72f, 72f, CONTENT_WIDTH - 449f)
            val drawHeader = {
                drawTableHeader(
                    columns = listOf("Account Name", "Type", "Opening", "Income (+)", "Outflow (-)", "Balance"),
                    widths = cols,
                    rightAlignedFrom = 2
                )
            }
            ensureSpace(38f)
            drawHeader()

            statement.bankSummaries.forEachIndexed { idx, bs ->
                val rowH = 20f
                ensureSpace(rowH, onPageBreakHeader = drawHeader)
                val outflow = bs.totalGeneralExpense + bs.totalBajarExpense
                drawTableRow(
                    cells = listOf(
                        bs.bank.name,
                        BankAccountType.fromRaw(bs.bank.accountType).label,
                        StatementBuilder.formatPdfAmount(bs.bank.openingBalance),
                        StatementBuilder.formatPdfAmount(bs.totalIncome),
                        StatementBuilder.formatPdfAmount(outflow),
                        StatementBuilder.formatPdfAmount(bs.currentBalance)
                    ),
                    widths = cols,
                    rowHeight = rowH,
                    zebra = idx % 2 == 1,
                    rightAlignedFrom = 2,
                    cellColors = mapOf(
                        3 to INCOME_GREEN,
                        4 to EXPENSE_RED,
                        5 to if (bs.currentBalance >= 0) BRAND_EMERALD_DARK else EXPENSE_RED
                    )
                )
            }

            // Total bank balance row
            val totalRowH = 22f
            ensureSpace(totalRowH, onPageBreakHeader = drawHeader)
            drawTotalsRow(
                cells = listOf(
                    "TOTAL LIQUID BALANCE",
                    "${statement.bankSummaries.size} accounts",
                    "",
                    "",
                    "",
                    StatementBuilder.formatPdfAmount(statement.totalBankBalance)
                ),
                widths = cols,
                rowHeight = totalRowH,
                rightAlignedFrom = 2,
                highlightColor = BRAND_EMERALD_DARK
            )
            y += 14f
        }

        fun drawStatementLedgerSection(sectionIndex: Int = 2) {
            val sectionTitle = when (statement.categoryFilter) {
                ReportCategoryFilter.INCOME -> "$sectionIndex. INCOME STATEMENT LEDGER"
                ReportCategoryFilter.KHOROCH -> "$sectionIndex. EXPENSES & BAJAR STATEMENT LEDGER"
                ReportCategoryFilter.LOAN -> "$sectionIndex. LOAN STATEMENT LEDGER"
                else -> "$sectionIndex. ACCOUNT STATEMENT LEDGER (INCOME, EXPENSES & BAJAR)"
            }
            drawSectionHeading(sectionTitle)
            // Width sum = CONTENT_WIDTH (~527)
            val cols = floatArrayOf(68f, 179f, 72f, 66f, 66f, CONTENT_WIDTH - 451f)
            val drawHeader = {
                drawTableHeader(
                    columns = listOf("Date", "Particulars & Notes", "Account", "Debit (-)", "Credit (+)", "Period Net"),
                    widths = cols,
                    rightAlignedFrom = 3
                )
            }

            ensureSpace(38f)
            drawHeader()

            if (statement.ledgerRows.isEmpty()) {
                val emptyH = 28f
                ensureSpace(emptyH)
                val c = canvas
                if (c != null) {
                    fillPaint.color = ZEBRA_BG
                    c.drawRect(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + emptyH, fillPaint)
                    strokePaint.color = BORDER_LIGHT
                    c.drawRect(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + emptyH, strokePaint)
                    mutedPaint.textAlign = Paint.Align.CENTER
                    val emptyMsg = when (statement.categoryFilter) {
                        ReportCategoryFilter.INCOME -> "No income entries recorded for ${statement.periodTitle}."
                        ReportCategoryFilter.KHOROCH -> "No expenses or bajar entries recorded for ${statement.periodTitle}."
                        ReportCategoryFilter.LOAN -> "No loan entries recorded for ${statement.periodTitle}."
                        else -> "No income, expenses, or bajar entries recorded for ${statement.periodTitle}."
                    }
                    c.drawText(
                        emptyMsg,
                        PAGE_WIDTH / 2f,
                        y + 17f,
                        mutedPaint
                    )
                    mutedPaint.textAlign = Paint.Align.LEFT
                }
                y += emptyH + 14f
                return
            }

            StatementBuilder.pdfChronologicalLedgerRows(statement).forEachIndexed { idx, row ->
                val tagLabel = "[${row.kind.label}] "
                val tagWidth = tagPaint.measureText(tagLabel)
                val firstLinePart = fitTextRaw(row.particulars, bodyBoldPaint, cols[1] - tagWidth - 8f)
                val partLines = if (firstLinePart.length < row.particulars.length) {
                    val rest = row.particulars.substring(firstLinePart.length).trimStart()
                    listOf(firstLinePart) + wrapText(rest, bodyBoldPaint, cols[1] - 8f, maxLines = 2)
                } else {
                    listOf(row.particulars)
                }
                val detailLines = if (row.details.isNotBlank()) {
                    wrapText(row.details, mutedPaint, cols[1] - 8f, maxLines = 3)
                } else {
                    emptyList()
                }
                val extraPartLines = (partLines.size - 1).coerceAtLeast(0)
                val rowH = 20f + extraPartLines * 11f + detailLines.size * 10.5f
                ensureSpace(rowH, onPageBreakHeader = drawHeader)

                val c = canvas
                if (c != null) {
                    if (idx % 2 == 1) {
                        fillPaint.color = ZEBRA_BG
                        c.drawRect(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + rowH, fillPaint)
                    }
                    strokePaint.color = BORDER_LIGHT
                    c.drawLine(MARGIN_X, y + rowH, PAGE_WIDTH - MARGIN_X, y + rowH, strokePaint)

                    var colX = MARGIN_X
                    // Col 0: Date
                    bodyPaint.color = INK_PRIMARY
                    bodyPaint.textAlign = Paint.Align.LEFT
                    c.drawText(fitText(row.dateLabel, bodyPaint, cols[0] - 8f), colX + 4f, y + 13f, bodyPaint)
                    colX += cols[0]

                    // Col 1: Tag + Particulars + wrapped lines + detail lines
                    tagPaint.color = when (row.kind) {
                        StatementEntryKind.INCOME -> INCOME_GREEN
                        StatementEntryKind.EXPENSE -> EXPENSE_RED
                        StatementEntryKind.BAJAR -> BAJAR_AMBER
                    }
                    c.drawText(tagLabel, colX + 4f, y + 13f, tagPaint)
                    c.drawText(partLines[0], colX + 4f + tagWidth, y + 13f, bodyBoldPaint)
                    var textY = y + 24f
                    for (lineIdx in 1 until partLines.size) {
                        c.drawText(partLines[lineIdx], colX + 4f, textY, bodyBoldPaint)
                        textY += 11f
                    }
                    detailLines.forEach { detailLine ->
                        c.drawText(detailLine, colX + 4f, textY, mutedPaint)
                        textY += 10.5f
                    }
                    colX += cols[1]

                    // Col 2: Account
                    c.drawText(fitText(row.bankName, bodyPaint, cols[2] - 8f), colX + 4f, y + 13f, bodyPaint)
                    colX += cols[2]

                    // Col 3: Debit
                    monoPaint.textAlign = Paint.Align.RIGHT
                    monoPaint.color = if (row.debit > 0) EXPENSE_RED else INK_SECONDARY
                    c.drawText(
                        if (row.debit > 0) StatementBuilder.formatPdfAmount(row.debit) else "-",
                        colX + cols[3] - 4f,
                        y + 13f,
                        monoPaint
                    )
                    colX += cols[3]

                    // Col 4: Credit
                    monoPaint.color = if (row.credit > 0) INCOME_GREEN else INK_SECONDARY
                    c.drawText(
                        if (row.credit > 0) StatementBuilder.formatPdfAmount(row.credit) else "-",
                        colX + cols[4] - 4f,
                        y + 13f,
                        monoPaint
                    )
                    colX += cols[4]

                    // Col 5: Running Net
                    monoBoldPaint.textAlign = Paint.Align.RIGHT
                    monoBoldPaint.color = if (row.runningNet >= 0) BRAND_EMERALD_DARK else EXPENSE_RED
                    c.drawText(
                        StatementBuilder.formatPdfAmount(row.runningNet, showSign = true),
                        colX + cols[5] - 4f,
                        y + 13f,
                        monoBoldPaint
                    )
                    monoPaint.textAlign = Paint.Align.LEFT
                    monoBoldPaint.textAlign = Paint.Align.LEFT
                }
                y += rowH
            }

            // Ledger Totals Row
            val totalH = 22f
            ensureSpace(totalH, onPageBreakHeader = drawHeader)
            drawTotalsRow(
                cells = listOf(
                    "TOTALS",
                    "${statement.ledgerRows.size} entries",
                    "",
                    StatementBuilder.formatPdfAmount(statement.totalOutflow),
                    StatementBuilder.formatPdfAmount(statement.totalIncome),
                    StatementBuilder.formatPdfAmount(statement.netCashflow, showSign = true)
                ),
                widths = cols,
                rowHeight = totalH,
                rightAlignedFrom = 3,
                highlightColor = if (statement.netCashflow >= 0) INCOME_GREEN else EXPENSE_RED
            )
            y += 14f
        }

        fun drawCategoryBreakdownSection(sectionIndex: Int = 3) {
            drawSectionHeading("$sectionIndex. OUTFLOW BREAKDOWN BY CATEGORY")
            val cols = floatArrayOf(270f, 120f, CONTENT_WIDTH - 390f)
            val drawHeader = {
                drawTableHeader(
                    columns = listOf("Expense Category", "Share of Outflow", "Total Spent"),
                    widths = cols,
                    rightAlignedFrom = 1
                )
            }
            ensureSpace(38f)
            drawHeader()

            val totalOut = statement.totalOutflow.coerceAtLeast(1.0)
            statement.categoryTotals.forEachIndexed { idx, (cat, amt) ->
                val rowH = 19f
                ensureSpace(rowH, onPageBreakHeader = drawHeader)
                val pct = String.format(Locale.US, "%.1f%%", (amt / totalOut) * 100.0)
                drawTableRow(
                    cells = listOf(cat, pct, StatementBuilder.formatPdfAmount(amt)),
                    widths = cols,
                    rowHeight = rowH,
                    zebra = idx % 2 == 1,
                    rightAlignedFrom = 1,
                    cellColors = mapOf(2 to EXPENSE_RED)
                )
            }
            y += 14f
        }

        fun drawInflowBreakdownSection(sectionIndex: Int = 4) {
            drawSectionHeading("$sectionIndex. INFLOW BREAKDOWN BY CATEGORY")
            val cols = floatArrayOf(270f, 120f, CONTENT_WIDTH - 390f)
            val drawHeader = {
                drawTableHeader(
                    columns = listOf("Income Category", "Share of Inflow", "Total Received"),
                    widths = cols,
                    rightAlignedFrom = 1
                )
            }
            ensureSpace(38f)
            drawHeader()

            val totalIn = statement.totalIncome.coerceAtLeast(1.0)
            statement.incomeCategoryBreakdowns.forEachIndexed { idx, item ->
                val rowH = 19f
                ensureSpace(rowH, onPageBreakHeader = drawHeader)
                val pct = String.format(Locale.US, "%.1f%%", (item.totalAmount / totalIn) * 100.0)
                drawTableRow(
                    cells = listOf(item.category, pct, StatementBuilder.formatPdfAmount(item.totalAmount)),
                    widths = cols,
                    rowHeight = rowH,
                    zebra = idx % 2 == 1,
                    rightAlignedFrom = 1,
                    cellColors = mapOf(2 to INCOME_GREEN)
                )
            }
            y += 14f
        }

        fun drawMealStatementSection(
            forceShowEmpty: Boolean = false,
            sectionIndex: Int = 4,
        ) {
            drawSectionHeading("$sectionIndex. MEAL COUNT HISHAB STATEMENT")
            val cols = floatArrayOf(80f, 64f, 64f, 64f, 75f, CONTENT_WIDTH - 347f)
            val drawHeader = {
                drawTableHeader(
                    columns = listOf("Date", "Breakfast", "Lunch", "Dinner", "Total Meals", "Notes"),
                    widths = cols,
                    rightAlignedFrom = 1,
                    rightAlignedUntil = 4
                )
            }
            ensureSpace(38f)
            drawHeader()

            if (statement.meals.isEmpty() && forceShowEmpty) {
                val emptyH = 28f
                ensureSpace(emptyH)
                val c = canvas
                if (c != null) {
                    fillPaint.color = ZEBRA_BG
                    c.drawRect(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + emptyH, fillPaint)
                    strokePaint.color = BORDER_LIGHT
                    c.drawRect(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + emptyH, strokePaint)
                    mutedPaint.textAlign = Paint.Align.CENTER
                    c.drawText(
                        "No meal entries recorded for ${statement.periodTitle}.",
                        PAGE_WIDTH / 2f,
                        y + 17f,
                        mutedPaint
                    )
                    mutedPaint.textAlign = Paint.Align.LEFT
                }
                y += emptyH + 14f
                return
            }

            StatementBuilder.pdfChronologicalMeals(statement).forEachIndexed { idx, m ->
                val noteStr = m.note?.trim().orEmpty().ifBlank { "-" }
                val noteLines = wrapText(noteStr, bodyPaint, cols[5] - 8f, maxLines = 3)
                val rowH = 19f + (noteLines.size - 1).coerceAtLeast(0) * 11f
                ensureSpace(rowH, onPageBreakHeader = drawHeader)
                val c = canvas
                if (c != null) {
                    if (idx % 2 == 1) {
                        fillPaint.color = ZEBRA_BG
                        c.drawRect(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + rowH, fillPaint)
                    }
                    strokePaint.color = BORDER_LIGHT
                    c.drawLine(MARGIN_X, y + rowH, PAGE_WIDTH - MARGIN_X, y + rowH, strokePaint)

                    val rowCells = listOf(
                        DateUtils.epochDayToDisplayDate(m.dateEpochDay),
                        DateUtils.formatMealCount(m.breakfastCount),
                        DateUtils.formatMealCount(m.lunchCount),
                        DateUtils.formatMealCount(m.dinnerCount),
                        DateUtils.formatMealCount(m.totalMeals)
                    )
                    var colX = MARGIN_X
                    rowCells.forEachIndexed { cellIdx, value ->
                        val isRight = cellIdx in 1..4
                        val p = if (isRight) monoPaint else bodyPaint
                        p.color = if (cellIdx == 4) BRAND_EMERALD_DARK else INK_PRIMARY
                        p.textAlign = if (isRight) Paint.Align.RIGHT else Paint.Align.LEFT
                        val drawX = if (isRight) colX + cols[cellIdx] - 4f else colX + 4f
                        c.drawText(fitText(value, p, cols[cellIdx] - 8f), drawX, y + 13f, p)
                        colX += cols[cellIdx]
                    }
                    bodyPaint.color = INK_PRIMARY
                    bodyPaint.textAlign = Paint.Align.LEFT
                    monoPaint.textAlign = Paint.Align.LEFT
                    var noteY = y + 13f
                    noteLines.forEach { nLine ->
                        c.drawText(nLine, colX + 4f, noteY, bodyPaint)
                        noteY += 11f
                    }
                }
                y += rowH
            }

            val totalB = statement.meals.sumOf { it.breakfastCount }
            val totalL = statement.meals.sumOf { it.lunchCount }
            val totalD = statement.meals.sumOf { it.dinnerCount }
            val totalH = 22f
            ensureSpace(totalH, onPageBreakHeader = drawHeader)
            drawTotalsRow(
                cells = listOf(
                    "TOTAL MEALS",
                    DateUtils.formatMealCount(totalB),
                    DateUtils.formatMealCount(totalL),
                    DateUtils.formatMealCount(totalD),
                    DateUtils.formatMealCount(statement.totalMeals),
                    if (statement.totalMeals > 0) {
                        "Rate: ${StatementBuilder.formatPdfAmount(statement.mealRate)}/meal"
                    } else ""
                ),
                widths = cols,
                rowHeight = totalH,
                rightAlignedFrom = 1,
                rightAlignedUntil = 4,
                highlightColor = BRAND_EMERALD_DARK
            )
            y += 12f
        }

        fun drawLoanStatementSection(sectionIndex: Int = 5) {
            drawSectionHeading("$sectionIndex. LOAN STATEMENT LEDGER")
            val cols = floatArrayOf(68f, 179f, 72f, 66f, 66f, CONTENT_WIDTH - 451f)
            val drawHeader = {
                drawTableHeader(
                    columns = listOf("Date", "Particulars & Notes", "Account", "Debit (-)", "Credit (+)", "Period Net"),
                    widths = cols,
                    rightAlignedFrom = 3
                )
            }
            ensureSpace(38f)
            drawHeader()

            StatementBuilder.pdfChronologicalLoanRows(statement).forEachIndexed { idx, row ->
                val tagLabel = "[${row.kind.label}] "
                val tagWidth = tagPaint.measureText(tagLabel)
                val firstLinePart = fitTextRaw(row.particulars, bodyBoldPaint, cols[1] - tagWidth - 8f)
                val partLines = if (firstLinePart.length < row.particulars.length) {
                    val rest = row.particulars.substring(firstLinePart.length).trimStart()
                    listOf(firstLinePart) + wrapText(rest, bodyBoldPaint, cols[1] - 8f, maxLines = 2)
                } else {
                    listOf(row.particulars)
                }
                val detailLines = if (row.details.isNotBlank()) {
                    wrapText(row.details, mutedPaint, cols[1] - 8f, maxLines = 3)
                } else {
                    emptyList()
                }
                val extraPartLines = (partLines.size - 1).coerceAtLeast(0)
                val rowH = 20f + extraPartLines * 11f + detailLines.size * 10.5f
                ensureSpace(rowH, onPageBreakHeader = drawHeader)

                val c = canvas
                if (c != null) {
                    if (idx % 2 == 1) {
                        fillPaint.color = ZEBRA_BG
                        c.drawRect(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + rowH, fillPaint)
                    }
                    strokePaint.color = BORDER_LIGHT
                    c.drawLine(MARGIN_X, y + rowH, PAGE_WIDTH - MARGIN_X, y + rowH, strokePaint)

                    var colX = MARGIN_X
                    bodyPaint.color = INK_PRIMARY
                    bodyPaint.textAlign = Paint.Align.LEFT
                    c.drawText(fitText(row.dateLabel, bodyPaint, cols[0] - 8f), colX + 4f, y + 13f, bodyPaint)
                    colX += cols[0]

                    tagPaint.color = if (row.kind == StatementEntryKind.INCOME) INCOME_GREEN else EXPENSE_RED
                    c.drawText(tagLabel, colX + 4f, y + 13f, tagPaint)
                    c.drawText(partLines[0], colX + 4f + tagWidth, y + 13f, bodyBoldPaint)
                    var textY = y + 24f
                    for (lineIdx in 1 until partLines.size) {
                        c.drawText(partLines[lineIdx], colX + 4f, textY, bodyBoldPaint)
                        textY += 11f
                    }
                    detailLines.forEach { detailLine ->
                        c.drawText(detailLine, colX + 4f, textY, mutedPaint)
                        textY += 10.5f
                    }
                    colX += cols[1]

                    c.drawText(fitText(row.bankName, bodyPaint, cols[2] - 8f), colX + 4f, y + 13f, bodyPaint)
                    colX += cols[2]

                    monoPaint.textAlign = Paint.Align.RIGHT
                    monoPaint.color = if (row.debit > 0) EXPENSE_RED else INK_SECONDARY
                    c.drawText(
                        if (row.debit > 0) StatementBuilder.formatPdfAmount(row.debit) else "-",
                        colX + cols[3] - 4f,
                        y + 13f,
                        monoPaint
                    )
                    colX += cols[3]

                    monoPaint.color = if (row.credit > 0) INCOME_GREEN else INK_SECONDARY
                    c.drawText(
                        if (row.credit > 0) StatementBuilder.formatPdfAmount(row.credit) else "-",
                        colX + cols[4] - 4f,
                        y + 13f,
                        monoPaint
                    )
                    colX += cols[4]

                    monoBoldPaint.textAlign = Paint.Align.RIGHT
                    monoBoldPaint.color = if (row.runningNet >= 0) BRAND_EMERALD_DARK else EXPENSE_RED
                    c.drawText(
                        StatementBuilder.formatPdfAmount(row.runningNet, showSign = true),
                        colX + cols[5] - 4f,
                        y + 13f,
                        monoBoldPaint
                    )
                    monoPaint.textAlign = Paint.Align.LEFT
                    monoBoldPaint.textAlign = Paint.Align.LEFT
                }
                y += rowH
            }

            val loanIn = statement.loanRows.filter { it.kind == StatementEntryKind.INCOME }.sumOf { it.credit }
            val loanOut = statement.loanRows.filter { it.kind != StatementEntryKind.INCOME }.sumOf { it.debit }
            val totalRowH = 22f
            ensureSpace(totalRowH, onPageBreakHeader = drawHeader)
            drawTotalsRow(
                cells = listOf(
                    "LOAN TOTAL",
                    "${statement.loanRows.size} entries",
                    "",
                    StatementBuilder.formatPdfAmount(loanOut),
                    StatementBuilder.formatPdfAmount(loanIn),
                    StatementBuilder.formatPdfAmount(loanIn - loanOut, showSign = true)
                ),
                widths = cols,
                rowHeight = totalRowH,
                rightAlignedFrom = 3,
                highlightColor = if (loanIn - loanOut >= 0) INCOME_GREEN else EXPENSE_RED
            )
            if (statement.allTimeLoanIncome != loanIn || statement.allTimeLoanExpense != loanOut) {
                ensureSpace(totalRowH, onPageBreakHeader = drawHeader)
                drawTotalsRow(
                    cells = listOf(
                        "ALL MONTHS",
                        "Previous + New Combined",
                        "",
                        StatementBuilder.formatPdfAmount(statement.allTimeLoanExpense),
                        StatementBuilder.formatPdfAmount(statement.allTimeLoanIncome),
                        StatementBuilder.formatPdfAmount(statement.availableLoanAmount)
                    ),
                    widths = cols,
                    rowHeight = totalRowH,
                    rightAlignedFrom = 3,
                    highlightColor = if (statement.availableLoanAmount >= 0) BRAND_EMERALD_DARK else EXPENSE_RED
                )
            }
            y += 14f
        }

        fun drawInterTransferStatementSection(
            forceShowEmpty: Boolean = false,
            sectionIndex: Int = 6,
        ) {
            drawSectionHeading("$sectionIndex. INTER-BANK TRANSFER STATEMENT (NON-EXPENSE)")
            val cols = floatArrayOf(72f, 110f, 110f, 150f, CONTENT_WIDTH - 442f)
            val drawHeader = {
                drawTableHeader(
                    columns = listOf("Date", "From Account", "To Account", "Notes", "Amount"),
                    widths = cols,
                    rightAlignedFrom = 4
                )
            }
            ensureSpace(38f)
            drawHeader()

            if (statement.transferRows.isEmpty() && forceShowEmpty) {
                val emptyH = 28f
                ensureSpace(emptyH)
                val c = canvas
                if (c != null) {
                    fillPaint.color = ZEBRA_BG
                    c.drawRect(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + emptyH, fillPaint)
                    strokePaint.color = BORDER_LIGHT
                    c.drawRect(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + emptyH, strokePaint)
                    mutedPaint.textAlign = Paint.Align.CENTER
                    c.drawText(
                        "No inter-bank transfers recorded for ${statement.periodTitle}.",
                        PAGE_WIDTH / 2f,
                        y + 17f,
                        mutedPaint
                    )
                    mutedPaint.textAlign = Paint.Align.LEFT
                }
                y += emptyH + 14f
                return
            }

            StatementBuilder.pdfChronologicalTransferRows(statement).forEachIndexed { idx, row ->
                val noteStr = row.note?.trim().orEmpty().ifBlank { "-" }
                val noteLines = wrapText(noteStr, mutedPaint, cols[3] - 8f, maxLines = 2)
                val rowH = 19f + (noteLines.size - 1).coerceAtLeast(0) * 10.5f
                ensureSpace(rowH, onPageBreakHeader = drawHeader)

                val c = canvas
                if (c != null) {
                    if (idx % 2 == 1) {
                        fillPaint.color = ZEBRA_BG
                        c.drawRect(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + rowH, fillPaint)
                    }
                    strokePaint.color = BORDER_LIGHT
                    c.drawLine(MARGIN_X, y + rowH, PAGE_WIDTH - MARGIN_X, y + rowH, strokePaint)

                    var colX = MARGIN_X
                    bodyPaint.color = INK_PRIMARY
                    bodyPaint.textAlign = Paint.Align.LEFT
                    c.drawText(fitText(row.dateLabel, bodyPaint, cols[0] - 8f), colX + 4f, y + 13f, bodyPaint)
                    colX += cols[0]

                    c.drawText(fitText(row.fromBankName, bodyBoldPaint, cols[1] - 8f), colX + 4f, y + 13f, bodyBoldPaint)
                    colX += cols[1]

                    c.drawText(fitText(row.toBankName, bodyBoldPaint, cols[2] - 8f), colX + 4f, y + 13f, bodyBoldPaint)
                    colX += cols[2]

                    var noteY = y + 13f
                    noteLines.forEach { nLine ->
                        c.drawText(nLine, colX + 4f, noteY, mutedPaint)
                        noteY += 10.5f
                    }
                    colX += cols[3]

                    monoBoldPaint.textAlign = Paint.Align.RIGHT
                    monoBoldPaint.color = BRAND_EMERALD_DARK
                    c.drawText(
                        StatementBuilder.formatPdfAmount(row.amount),
                        colX + cols[4] - 4f,
                        y + 13f,
                        monoBoldPaint
                    )
                    monoBoldPaint.textAlign = Paint.Align.LEFT
                }
                y += rowH
            }

            val totalRowH = 22f
            ensureSpace(totalRowH, onPageBreakHeader = drawHeader)
            drawTotalsRow(
                cells = listOf(
                    "TRANSFER TOTAL",
                    "${statement.transferRows.size} transfers",
                    "",
                    "Excluded from Income/Expenses",
                    StatementBuilder.formatPdfAmount(statement.totalTransfers)
                ),
                widths = cols,
                rowHeight = totalRowH,
                rightAlignedFrom = 4,
                highlightColor = BRAND_EMERALD_DARK
            )
            y += 14f
        }

        private fun drawSectionHeading(title: String) {
            ensureSpace(24f)
            val c = canvas
            if (c != null) {
                sectionPaint.textAlign = Paint.Align.LEFT
                c.drawText(title, MARGIN_X, y + 11f, sectionPaint)
                fillPaint.color = BRAND_EMERALD
                c.drawRect(MARGIN_X, y + 15f, MARGIN_X + 42f, y + 17f, fillPaint)
            }
            y += 22f
        }

        private fun drawTableHeader(
            columns: List<String>,
            widths: FloatArray,
            rightAlignedFrom: Int = Int.MAX_VALUE,
            rightAlignedUntil: Int = Int.MAX_VALUE,
        ) {
            val headerH = 20f
            val c = canvas
            if (c != null) {
                fillPaint.color = BRAND_EMERALD_DARK
                c.drawRect(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + headerH, fillPaint)

                var colX = MARGIN_X
                columns.forEachIndexed { idx, text ->
                    val isRight = idx in rightAlignedFrom..rightAlignedUntil
                    headerCellPaint.textAlign = if (isRight) Paint.Align.RIGHT else Paint.Align.LEFT
                    val drawX = if (isRight) colX + widths[idx] - 4f else colX + 4f
                    c.drawText(fitText(text, headerCellPaint, widths[idx] - 8f), drawX, y + 13f, headerCellPaint)
                    colX += widths[idx]
                }
                headerCellPaint.textAlign = Paint.Align.LEFT
            }
            y += headerH
        }

        private fun drawTableRow(
            cells: List<String>,
            widths: FloatArray,
            rowHeight: Float,
            zebra: Boolean,
            rightAlignedFrom: Int = Int.MAX_VALUE,
            rightAlignedUntil: Int = Int.MAX_VALUE,
            cellColors: Map<Int, Int> = emptyMap(),
        ) {
            val c = canvas
            if (c != null) {
                if (zebra) {
                    fillPaint.color = ZEBRA_BG
                    c.drawRect(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + rowHeight, fillPaint)
                }
                strokePaint.color = BORDER_LIGHT
                c.drawLine(MARGIN_X, y + rowHeight, PAGE_WIDTH - MARGIN_X, y + rowHeight, strokePaint)

                var colX = MARGIN_X
                cells.forEachIndexed { idx, value ->
                    val isRight = idx in rightAlignedFrom..rightAlignedUntil
                    val p = if (isRight) monoPaint else bodyPaint
                    p.color = cellColors[idx] ?: INK_PRIMARY
                    p.textAlign = if (isRight) Paint.Align.RIGHT else Paint.Align.LEFT
                    val drawX = if (isRight) colX + widths[idx] - 4f else colX + 4f
                    c.drawText(fitText(value, p, widths[idx] - 8f), drawX, y + 13f, p)
                    colX += widths[idx]
                }
                bodyPaint.textAlign = Paint.Align.LEFT
                monoPaint.textAlign = Paint.Align.LEFT
            }
            y += rowHeight
        }

        private fun drawTotalsRow(
            cells: List<String>,
            widths: FloatArray,
            rowHeight: Float,
            rightAlignedFrom: Int = Int.MAX_VALUE,
            rightAlignedUntil: Int = Int.MAX_VALUE,
            highlightColor: Int,
        ) {
            val c = canvas
            if (c != null) {
                fillPaint.color = BRAND_EMERALD_TINT
                c.drawRect(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y + rowHeight, fillPaint)
                strokePaint.color = BRAND_EMERALD
                c.drawLine(MARGIN_X, y, PAGE_WIDTH - MARGIN_X, y, strokePaint)
                c.drawLine(MARGIN_X, y + rowHeight, PAGE_WIDTH - MARGIN_X, y + rowHeight, strokePaint)

                var colX = MARGIN_X
                cells.forEachIndexed { idx, value ->
                    val isRight = idx in rightAlignedFrom..rightAlignedUntil
                    val p = if (isRight) monoBoldPaint else bodyBoldPaint
                    p.color = if (idx == cells.lastIndex) highlightColor else INK_PRIMARY
                    p.textAlign = if (isRight) Paint.Align.RIGHT else Paint.Align.LEFT
                    val drawX = if (isRight) colX + widths[idx] - 4f else colX + 4f
                    c.drawText(fitText(value, p, widths[idx] - 8f), drawX, y + 14.5f, p)
                    colX += widths[idx]
                }
                bodyBoldPaint.textAlign = Paint.Align.LEFT
                monoBoldPaint.textAlign = Paint.Align.LEFT
            }
            y += rowHeight
        }

        private fun fitText(text: String, paint: Paint, maxWidth: Float): String {
            if (maxWidth <= 4f || text.isEmpty()) return ""
            if (paint.measureText(text) <= maxWidth) return text
            val ellipsisW = ellipsisWidth(paint)
            val avail = maxWidth - ellipsisW
            if (avail <= 0f) return ""
            val end = paint.breakText(text, true, avail, null)
            return if (end <= 0) "" else text.substring(0, end) + "..."
        }

        private fun fitTextRaw(text: String, paint: Paint, maxWidth: Float): String {
            if (maxWidth <= 4f || text.isEmpty()) return ""
            if (paint.measureText(text) <= maxWidth) return text
            val end = paint.breakText(text, true, maxWidth, null)
            if (end <= 0) return ""
            val slice = text.substring(0, end)
            val spaceIdx = slice.lastIndexOf(' ')
            return if (spaceIdx > 0 && end < text.length) slice.substring(0, spaceIdx) else slice
        }

        private fun wrapText(text: String, paint: Paint, maxWidth: Float, maxLines: Int = 3): List<String> {
            val cleaned = text.trim()
            if (cleaned.isEmpty() || maxWidth <= 4f) return emptyList()
            val lines = ArrayList<String>(maxLines)
            var remaining = cleaned
            while (remaining.isNotEmpty() && lines.size < maxLines - 1) {
                if (paint.measureText(remaining) <= maxWidth) {
                    lines.add(remaining)
                    remaining = ""
                    break
                }
                val piece = fitTextRaw(remaining, paint, maxWidth).trimEnd()
                if (piece.isEmpty()) break
                lines.add(piece)
                remaining = remaining.substring(piece.length).trimStart()
            }
            if (remaining.isNotEmpty()) {
                lines.add(fitText(remaining, paint, maxWidth))
            }
            return lines
        }
    }
}
