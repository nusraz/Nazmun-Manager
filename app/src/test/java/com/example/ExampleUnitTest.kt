package com.example

import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import com.example.model.BajarLog
import com.example.model.BankAccount
import com.example.model.BankAccountType
import com.example.model.FinanceTransaction
import com.example.model.LedgerConstants
import com.example.model.MealLog
import com.example.model.ReportPeriodMode
import com.example.model.TransactionType
import com.example.model.TransferLog
import com.example.ui.components.SmoothVerticalScrollController
import com.example.ui.components.filterSimilarCategories
import com.example.ui.components.joinCategorySelection
import com.example.ui.components.parseCategorySelection
import com.example.ui.components.toggleCategorySelection
import com.example.ui.screens.computeDashboardMonthlyStats
import com.example.ui.screens.formatSearchNumericTokens
import com.example.ui.screens.matchesModifySearch
import com.example.ui.screens.stepMealHalf
import com.example.util.AppConfig
import com.example.util.AppLanguage
import com.example.util.DateUtils
import com.example.util.StatementBuilder
import com.example.util.StatementEntryKind
import com.example.util.appStringsFor
import com.example.viewmodel.LedgerDataBundle
import com.example.viewmodel.OptimisticLedgerPatch
import com.example.viewmodel.applyOptimisticLedgerPatch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun addition_isCorrect() {
        assertEquals(4, 2 + 2)
    }

    @Test
    fun multiBankBalances_recalculateAccurately_fromIncomeExpenseAndBajar() {
        val cash = BankAccount(
            id = "cash_1",
            name = "Cash",
            accountType = BankAccountType.CASH.name,
            openingBalance = 5000.0
        )
        val bkash = BankAccount(
            id = "bkash_1",
            name = "bKash",
            accountType = BankAccountType.MFS.name,
            openingBalance = 2000.0
        )
        val txs = listOf(
            FinanceTransaction(
                id = "t1",
                type = TransactionType.INCOME.name,
                amount = 15000.0,
                bankId = "bkash_1",
                bankName = "bKash"
            ),
            FinanceTransaction(
                id = "t2",
                type = TransactionType.EXPENSE.name,
                amount = 1200.0,
                bankId = "cash_1",
                bankName = "Cash"
            )
        )
        val bajar = listOf(
            BajarLog(
                id = "b1",
                itemTitle = "Chal & Fish",
                amount = 850.0,
                bankId = "cash_1",
                bankName = "Cash"
            )
        )

        val bundle = LedgerDataBundle(
            banks = listOf(cash, bkash),
            transactions = txs,
            meals = emptyList(),
            bajar = bajar
        )

        val cashSummary = bundle.bankSummaries.first { it.bank.id == "cash_1" }
        val bkashSummary = bundle.bankSummaries.first { it.bank.id == "bkash_1" }

        assertEquals(2950.0, cashSummary.currentBalance, 0.01)
        assertEquals(17000.0, bkashSummary.currentBalance, 0.01)
        assertEquals(19950.0, bundle.totalBalanceAllBanks, 0.01)
    }

    @Test
    fun dateUtils_epochDayRoundTrip() {
        val day = DateUtils.calendarToEpochDay(2026, 10, 27)
        assertEquals("2026-11", DateUtils.epochDayToYearMonth(day))
        assertEquals(2026L, DateUtils.epochDayToYear(day))
        assertEquals("2026-11-27", DateUtils.epochDayToIsoDate(day))
        assertEquals(day, DateUtils.isoDateToEpochDay("2026-11-27"))
    }

    @Test
    fun statementBuilder_ordersChronologically_andComputesRunningNetAndMealRate() {
        val d1 = DateUtils.calendarToEpochDay(2026, 10, 1)
        val d2 = DateUtils.calendarToEpochDay(2026, 10, 5)
        val d3 = DateUtils.calendarToEpochDay(2026, 10, 3)

        val txs = listOf(
            FinanceTransaction(
                id = "t_exp",
                type = TransactionType.EXPENSE.name,
                amount = 1200.0,
                category = "Rent",
                bankName = "bKash",
                dateEpochDay = d2
            ),
            FinanceTransaction(
                id = "t_inc",
                type = TransactionType.INCOME.name,
                amount = 10000.0,
                category = "Salary",
                bankName = "DBBL",
                dateEpochDay = d1
            )
        )
        val bajar = listOf(
            BajarLog(
                id = "b1",
                itemTitle = "Vegetables & Meat",
                amount = 800.0,
                bankName = "Cash",
                dateEpochDay = d3
            )
        )
        val meals = listOf(
            MealLog(
                id = "m1",
                dateEpochDay = d3,
                breakfastCount = 1.0,
                lunchCount = 1.0,
                dinnerCount = 2.0,
                totalMeals = 4.0
            )
        )

        val statement = StatementBuilder.build(
            periodMode = ReportPeriodMode.MONTH,
            periodTitle = "November 2026",
            accountHolder = "Nazmun",
            transactions = txs,
            bajar = bajar,
            meals = meals,
            bankSummaries = emptyList()
        )

        assertEquals(3, statement.ledgerRows.size)
        // Newest entry first (d2), then d3, then oldest (d1), with chronological runningNet preserved
        assertEquals(StatementEntryKind.EXPENSE, statement.ledgerRows[0].kind)
        assertEquals(8000.0, statement.ledgerRows[0].runningNet, 0.01)

        assertEquals(StatementEntryKind.BAJAR, statement.ledgerRows[1].kind)
        assertEquals(9200.0, statement.ledgerRows[1].runningNet, 0.01)

        assertEquals(StatementEntryKind.INCOME, statement.ledgerRows[2].kind)
        assertEquals(10000.0, statement.ledgerRows[2].runningNet, 0.01)

        assertEquals(8000.0, statement.netCashflow, 0.01)
        assertEquals(200.0, statement.mealRate, 0.01)
        assertEquals(
            "Nazmun_Manager_Statement_month_November_2026.pdf",
            StatementBuilder.suggestedPdfFileName(statement)
        )
    }

    @Test
    fun rangeStatement_buildsCustomRangeFileName_andIncludesRangeEntries() {
        val d1 = DateUtils.calendarToEpochDay(2026, 10, 2)
        val d2 = DateUtils.calendarToEpochDay(2026, 10, 10)
        val txs = listOf(
            FinanceTransaction(
                id = "t1",
                type = TransactionType.INCOME.name,
                amount = 5000.0,
                category = "Bonus",
                bankName = "Cash",
                dateEpochDay = d1
            ),
            FinanceTransaction(
                id = "t2",
                type = TransactionType.EXPENSE.name,
                amount = 1500.0,
                category = "Transport",
                bankName = "Cash",
                dateEpochDay = d2
            )
        )
        val statement = StatementBuilder.build(
            periodMode = ReportPeriodMode.RANGE,
            periodTitle = "02 Nov 2026 - 10 Nov 2026",
            accountHolder = "Nazmun",
            transactions = txs,
            bajar = emptyList(),
            meals = emptyList(),
            bankSummaries = emptyList()
        )
        assertEquals(2, statement.ledgerRows.size)
        assertEquals(3500.0, statement.netCashflow, 0.01)
        assertEquals(
            "Nazmun_Manager_Statement_range_02_Nov_2026_-_10_Nov_2026.pdf",
            StatementBuilder.suggestedPdfFileName(statement)
        )
    }

    @Test
    fun categoryBreakdowns_groupsExpenseAndBajarEntries_forSelectedPeriod() {
        val d1 = DateUtils.calendarToEpochDay(2026, 10, 4)
        val d2 = DateUtils.calendarToEpochDay(2026, 10, 9)
        val txs = listOf(
            FinanceTransaction(
                id = "t1",
                type = TransactionType.EXPENSE.name,
                amount = 600.0,
                category = "Transport",
                bankName = "Cash",
                note = "Rickshaw & Bus",
                dateEpochDay = d1
            ),
            FinanceTransaction(
                id = "t2",
                type = TransactionType.EXPENSE.name,
                amount = 400.0,
                category = "Transport",
                bankName = "bKash",
                note = "Uber",
                dateEpochDay = d2
            )
        )
        val bajar = listOf(
            BajarLog(
                id = "b1",
                itemTitle = "Rice & Fish",
                amount = 1000.0,
                bankName = "Cash",
                dateEpochDay = d2
            )
        )
        val statement = StatementBuilder.build(
            periodMode = ReportPeriodMode.MONTH,
            periodTitle = "November 2026",
            accountHolder = "Nazmun",
            transactions = txs,
            bajar = bajar,
            meals = emptyList(),
            bankSummaries = emptyList()
        )
        assertEquals(2, statement.categoryBreakdowns.size)
        val transport = statement.categoryBreakdowns.first { it.category == "Transport" }
        assertEquals(1000.0, transport.totalAmount, 0.01)
        assertEquals(2, transport.entryCount)
        assertEquals(50.0, transport.sharePercent, 0.01)
        assertEquals(2, transport.entries.size)

        val bajarCat = statement.categoryBreakdowns.first { it.category == "Bajar (Grocery)" }
        assertEquals(1000.0, bajarCat.totalAmount, 0.01)
        assertEquals(1, bajarCat.entryCount)
    }

    @Test
    fun categoryFilter_setsDistinctFileNames_andEntryCounts() {
        val d1 = DateUtils.calendarToEpochDay(2026, 10, 4)
        val txs = listOf(
            FinanceTransaction(
                id = "t_inc",
                type = TransactionType.INCOME.name,
                amount = 2000.0,
                category = "Salary",
                bankName = "bKash",
                dateEpochDay = d1
            ),
            FinanceTransaction(
                id = "t_exp",
                type = TransactionType.EXPENSE.name,
                amount = 500.0,
                category = "Bills",
                bankName = "bKash",
                dateEpochDay = d1
            )
        )
        val bajar = listOf(
            BajarLog(
                id = "b1",
                itemTitle = "Rice",
                amount = 300.0,
                bankName = "Cash",
                dateEpochDay = d1
            )
        )
        val meals = listOf(
            MealLog(
                id = "m1",
                dateEpochDay = d1,
                breakfastCount = 1.0,
                lunchCount = 1.0,
                dinnerCount = 1.0,
                totalMeals = 3.0
            )
        )

        val entriesOnly = StatementBuilder.build(
            periodMode = ReportPeriodMode.MONTH,
            periodTitle = "November 2026",
            accountHolder = "Nazmun",
            transactions = txs,
            bajar = bajar,
            meals = meals,
            bankSummaries = emptyList(),
            categoryFilter = com.example.model.ReportCategoryFilter.ENTRIES
        )
        assertEquals(3, entriesOnly.totalEntryCount)
        assertEquals(
            "Nazmun_Manager_Statement_entries_month_November_2026.pdf",
            StatementBuilder.suggestedPdfFileName(entriesOnly)
        )

        val incomeOnly = StatementBuilder.build(
            periodMode = ReportPeriodMode.MONTH,
            periodTitle = "November 2026",
            accountHolder = "Nazmun",
            transactions = txs,
            bajar = bajar,
            meals = meals,
            bankSummaries = emptyList(),
            categoryFilter = com.example.model.ReportCategoryFilter.INCOME
        )
        assertEquals(1, incomeOnly.totalEntryCount)
        assertEquals(2000.0, incomeOnly.totalIncome, 0.01)
        assertEquals(0.0, incomeOnly.totalOutflow, 0.01)
        assertEquals(1, incomeOnly.ledgerRows.size)
        assertEquals(com.example.util.StatementEntryKind.INCOME, incomeOnly.ledgerRows.first().kind)
        assertEquals(
            "Nazmun_Manager_Statement_income_month_November_2026.pdf",
            StatementBuilder.suggestedPdfFileName(incomeOnly)
        )

        val khorochOnly = StatementBuilder.build(
            periodMode = ReportPeriodMode.MONTH,
            periodTitle = "November 2026",
            accountHolder = "Nazmun",
            transactions = txs,
            bajar = bajar,
            meals = meals,
            bankSummaries = emptyList(),
            categoryFilter = com.example.model.ReportCategoryFilter.KHOROCH
        )
        assertEquals(2, khorochOnly.totalEntryCount)
        assertEquals(0.0, khorochOnly.totalIncome, 0.01)
        assertEquals(800.0, khorochOnly.totalOutflow, 0.01)
        assertEquals(2, khorochOnly.ledgerRows.size)
        assertTrue(khorochOnly.ledgerRows.none { it.kind == com.example.util.StatementEntryKind.INCOME })
        assertEquals(
            "Nazmun_Manager_Statement_expenses_month_November_2026.pdf",
            StatementBuilder.suggestedPdfFileName(khorochOnly)
        )

        val mealsOnly = StatementBuilder.build(
            periodMode = ReportPeriodMode.MONTH,
            periodTitle = "November 2026",
            accountHolder = "Nazmun",
            transactions = txs,
            bajar = bajar,
            meals = meals,
            bankSummaries = emptyList(),
            categoryFilter = com.example.model.ReportCategoryFilter.MEALS
        )
        assertEquals(1, mealsOnly.totalEntryCount)
        assertEquals(
            "Nazmun_Manager_Statement_meals_month_November_2026.pdf",
            StatementBuilder.suggestedPdfFileName(mealsOnly)
        )
    }

    @Test
    fun statementBuilder_filtersLoanEntriesAndCalculatesLoanStatement() {
        val d1 = DateUtils.calendarToEpochDay(2026, 10, 1)
        val txs = listOf(
            FinanceTransaction(
                id = "t1",
                type = TransactionType.INCOME.name,
                amount = 5000.0,
                category = "Loan",
                bankName = "bKash",
                dateEpochDay = d1
            ),
            FinanceTransaction(
                id = "t2",
                type = TransactionType.EXPENSE.name,
                amount = 1500.0,
                category = "Loan",
                bankName = "Cash",
                dateEpochDay = d1
            ),
            FinanceTransaction(
                id = "t3",
                type = TransactionType.EXPENSE.name,
                amount = 400.0,
                category = "Transport",
                bankName = "Cash",
                dateEpochDay = d1
            )
        )

        val allStatement = StatementBuilder.build(
            periodMode = ReportPeriodMode.MONTH,
            periodTitle = "November 2026",
            accountHolder = "Nazmun",
            transactions = txs,
            bajar = emptyList(),
            meals = emptyList(),
            bankSummaries = emptyList(),
            categoryFilter = com.example.model.ReportCategoryFilter.ALL
        )
        assertEquals(2, allStatement.loanRows.size)
        assertEquals(5000.0, allStatement.loanIncome, 0.01)
        assertEquals(1500.0, allStatement.loanExpense, 0.01)
        assertEquals(3500.0, allStatement.availableLoanAmount, 0.01)

        val loanOnly = StatementBuilder.applyCategoryFilter(
            allStatement,
            com.example.model.ReportCategoryFilter.LOAN
        )
        assertEquals(2, loanOnly.totalEntryCount)
        assertEquals(5000.0, loanOnly.totalIncome, 0.01)
        assertEquals(1500.0, loanOnly.totalOutflow, 0.01)
        assertEquals(3500.0, loanOnly.netCashflow, 0.01)
        assertEquals(3500.0, loanOnly.availableLoanAmount, 0.01)
        assertEquals(
            "Nazmun_Manager_Statement_loan_month_November_2026.pdf",
            StatementBuilder.suggestedPdfFileName(loanOnly)
        )
    }

    @Test
    fun categorySearch_filtersSimilarMatchesCharacterByCharacter() {
        val categories = listOf(
            "Salary",
            "Transport",
            "Food",
            "Loan",
            "Hand koroch",
            "Medical",
            "Education"
        )

        val lMatches = filterSimilarCategories(categories, "l")
        assertEquals("Loan", lMatches.first())
        assertTrue(lMatches.containsAll(listOf("Loan", "Salary", "Medical")))

        val loMatches = filterSimilarCategories(categories, "lo")
        assertEquals(listOf("Loan"), loMatches)

        val korMatches = filterSimilarCategories(categories, "kor")
        assertTrue(korMatches.contains("Hand koroch"))

        val typoMatches = filterSimilarCategories(categories, "fod")
        assertTrue(typoMatches.contains("Food"))
    }

    @Test
    fun smoothScrollController_dampsDragDeltasAndCancelsJitter() {
        var offset = 100f
        val maxScroll = 1000f
        val state = ScrollableState { delta ->
            val next = (offset + delta).coerceIn(0f, maxScroll)
            val consumed = next - offset
            offset = next
            consumed
        }
        val controller = SmoothVerticalScrollController(
            state = state,
            dragBlendAlpha = 0.58f,
            reversalDeadbandPx = 12f
        )

        // Finger drags UP (-60f) -> controller passes partial immediate delta (-34.8f) and buffers -25.2f
        val consumedDrag = controller.onPreScroll(Offset(0f, -60f), NestedScrollSource.UserInput)
        val emitted = -60f - consumedDrag.y
        assertEquals(-34.8f, emitted, 0.05f)
        assertEquals(-25.2f, controller.pendingRawY, 0.05f)

        // Small opposing thumb tremor (+3f < 12f deadband) is 100% swallowed so list never shakes backwards
        val swallowedJitter = controller.onPreScroll(Offset(0f, 3f), NestedScrollSource.UserInput)
        assertEquals(3f, swallowedJitter.y, 0.001f)
        assertEquals(-25.2f, controller.pendingRawY, 0.05f)

        // Fling handoff receives the buffered negative pointer-space delta and clears pendingRawY
        val handoff = controller.takePendingDeltaForFling()
        assertEquals(-25.2f, handoff, 0.05f)
        assertEquals(0f, controller.pendingRawY, 0.001f)

        // Intentional reverse swipe past deadband (+20f total) flips direction smoothly
        controller.onPreScroll(Offset(0f, -20f), NestedScrollSource.UserInput)
        val reverseStart = controller.onPreScroll(Offset(0f, 8f), NestedScrollSource.UserInput)
        assertEquals(8f, reverseStart.y, 0.001f) // still inside 12f deadband
        val reverseBreakthrough = controller.onPreScroll(Offset(0f, 8f), NestedScrollSource.UserInput)
        val reverseEmitted = 8f - reverseBreakthrough.y
        assertTrue("Reverse past deadband should emit positive scroll, got $reverseEmitted", reverseEmitted > 0f)
    }

    @Test
    fun categoryOnlyEntry_withoutSelectedBank_leavesBankBalancesUntouched_andCountsInStatements() {
        val cash = BankAccount(
            id = "cash_1",
            name = "Cash",
            accountType = BankAccountType.CASH.name,
            openingBalance = 5000.0
        )
        val day = DateUtils.calendarToEpochDay(2026, 10, 15)
        val txs = listOf(
            FinanceTransaction(
                id = "t_no_bank",
                type = TransactionType.EXPENSE.name,
                amount = 750.0,
                category = "Loan",
                bankId = LedgerConstants.NO_BANK_ID,
                bankName = LedgerConstants.NO_BANK_LABEL,
                note = "Given to friend without bank",
                dateEpochDay = day
            )
        )
        val bundle = LedgerDataBundle(
            banks = listOf(cash),
            transactions = txs,
            meals = emptyList(),
            bajar = emptyList()
        )

        val cashSummary = bundle.bankSummaries.first { it.bank.id == "cash_1" }
        assertEquals(5000.0, cashSummary.currentBalance, 0.01)
        assertEquals(5000.0, bundle.totalBalanceAllBanks, 0.01)

        val statement = StatementBuilder.build(
            periodMode = ReportPeriodMode.MONTH,
            periodTitle = "November 2026",
            accountHolder = "Nazmun",
            transactions = txs,
            bajar = emptyList(),
            meals = emptyList(),
            bankSummaries = bundle.bankSummaries
        )
        assertEquals(1, statement.totalEntryCount)
        assertEquals(750.0, statement.totalOutflow, 0.01)
        assertEquals(750.0, statement.loanExpense, 0.01)
        assertEquals(-750.0, statement.availableLoanAmount, 0.01)
        assertEquals("Loan", statement.categoryBreakdowns.first().category)
        assertEquals(750.0, statement.categoryBreakdowns.first().totalAmount, 0.01)
    }

    @Test
    fun defaultFastScrollController_hasZeroDragLag() {
        var offset = 100f
        val state = ScrollableState { delta ->
            val next = (offset + delta).coerceIn(0f, 1000f)
            val consumed = next - offset
            offset = next
            consumed
        }
        val controller = SmoothVerticalScrollController(state = state)

        val consumedPre = controller.onPreScroll(Offset(0f, -80f), NestedScrollSource.UserInput)
        assertEquals(0f, consumedPre.y, 0.001f)
        assertEquals(0f, controller.pendingRawY, 0.001f)
    }

    @Test
    fun incomeCategoryBreakdowns_groupsAndRanksIncomeCategories_andRespectsFilters() {
        val d1 = DateUtils.calendarToEpochDay(2026, 10, 1)
        val d2 = DateUtils.calendarToEpochDay(2026, 10, 5)
        val txs = listOf(
            FinanceTransaction(
                id = "inc1",
                type = TransactionType.INCOME.name,
                amount = 30000.0,
                category = "Salary",
                bankName = "DBBL",
                dateEpochDay = d1
            ),
            FinanceTransaction(
                id = "inc2",
                type = TransactionType.INCOME.name,
                amount = 10000.0,
                category = "Freelance",
                bankName = "bKash",
                dateEpochDay = d2
            ),
            FinanceTransaction(
                id = "exp1",
                type = TransactionType.EXPENSE.name,
                amount = 2000.0,
                category = "Transport",
                bankName = "Cash",
                dateEpochDay = d2
            )
        )

        val allStatement = StatementBuilder.build(
            periodMode = ReportPeriodMode.MONTH,
            periodTitle = "November 2026",
            accountHolder = "Nazmun",
            transactions = txs,
            bajar = emptyList(),
            meals = emptyList(),
            bankSummaries = emptyList()
        )
        assertEquals(2, allStatement.incomeCategoryBreakdowns.size)
        val topIncome = allStatement.incomeCategoryBreakdowns[0]
        assertEquals("Salary", topIncome.category)
        assertEquals(30000.0, topIncome.totalAmount, 0.01)
        assertEquals(75.0, topIncome.sharePercent, 0.01)
        assertTrue(topIncome.isIncome)

        val secondIncome = allStatement.incomeCategoryBreakdowns[1]
        assertEquals("Freelance", secondIncome.category)
        assertEquals(25.0, secondIncome.sharePercent, 0.01)
        assertTrue(secondIncome.isIncome)

        val incomeOnly = StatementBuilder.applyCategoryFilter(
            allStatement,
            com.example.model.ReportCategoryFilter.INCOME
        )
        assertEquals(2, incomeOnly.incomeCategoryBreakdowns.size)
        assertTrue(incomeOnly.categoryBreakdowns.isEmpty())

        val expensesOnly = StatementBuilder.applyCategoryFilter(
            allStatement,
            com.example.model.ReportCategoryFilter.KHOROCH
        )
        assertTrue(expensesOnly.incomeCategoryBreakdowns.isEmpty())
        assertEquals(1, expensesOnly.categoryBreakdowns.size)
    }

    @Test
    fun multiBankBalances_recalculateAccurately_withInterTransfers() {
        val cash = BankAccount(
            id = "cash_1",
            name = "Cash",
            accountType = BankAccountType.CASH.name,
            openingBalance = 5000.0
        )
        val bkash = BankAccount(
            id = "bkash_1",
            name = "bKash",
            accountType = BankAccountType.MFS.name,
            openingBalance = 2000.0
        )
        val txs = listOf(
            FinanceTransaction(
                id = "t1",
                type = TransactionType.INCOME.name,
                amount = 15000.0,
                bankId = "bkash_1",
                bankName = "bKash"
            ),
            FinanceTransaction(
                id = "t2",
                type = TransactionType.EXPENSE.name,
                amount = 1200.0,
                bankId = "cash_1",
                bankName = "Cash"
            )
        )
        val bajar = listOf(
            BajarLog(
                id = "b1",
                itemTitle = "Chal & Fish",
                amount = 850.0,
                bankId = "cash_1",
                bankName = "Cash"
            )
        )
        val transfers = listOf(
            com.example.model.TransferLog(
                id = "tr1",
                fromBankId = "bkash_1",
                fromBankName = "bKash",
                toBankId = "cash_1",
                toBankName = "Cash",
                amount = 3000.0,
                note = "Cash out from bKash"
            )
        )

        val bundle = LedgerDataBundle(
            banks = listOf(cash, bkash),
            transactions = txs,
            meals = emptyList(),
            bajar = bajar,
            transfers = transfers
        )

        val cashSummary = bundle.bankSummaries.first { it.bank.id == "cash_1" }
        val bkashSummary = bundle.bankSummaries.first { it.bank.id == "bkash_1" }

        assertEquals(5950.0, cashSummary.currentBalance, 0.01)
        assertEquals(14000.0, bkashSummary.currentBalance, 0.01)
        // Total across all banks remains unchanged by inter-bank transfer
        assertEquals(19950.0, bundle.totalBalanceAllBanks, 0.01)
    }

    @Test
    fun statementBuilder_excludesInterTransfersFromIncomeAndExpenses_andReconcilesBalance() {
        val novStart = DateUtils.calendarToEpochDay(2026, 10, 1)
        val octDay = DateUtils.calendarToEpochDay(2026, 9, 15)
        val novDay = DateUtils.calendarToEpochDay(2026, 10, 10)

        val cash = BankAccount(id = "cash_1", name = "Cash", openingBalance = 1000.0)
        val bank = BankAccount(id = "bank_1", name = "DBBL", openingBalance = 4000.0)

        val allTx = listOf(
            FinanceTransaction(
                id = "t_oct",
                type = TransactionType.INCOME.name,
                amount = 2000.0,
                category = "Salary",
                bankId = "bank_1",
                bankName = "DBBL",
                dateEpochDay = octDay,
                yearMonth = "2026-10",
                year = 2026L
            ),
            FinanceTransaction(
                id = "t_nov",
                type = TransactionType.EXPENSE.name,
                amount = 500.0,
                category = "Transport",
                bankId = "cash_1",
                bankName = "Cash",
                dateEpochDay = novDay,
                yearMonth = "2026-11",
                year = 2026L
            )
        )
        val transfers = listOf(
            com.example.model.TransferLog(
                id = "tr_nov",
                fromBankId = "bank_1",
                fromBankName = "DBBL",
                toBankId = "cash_1",
                toBankName = "Cash",
                amount = 1500.0,
                dateEpochDay = novDay,
                yearMonth = "2026-11",
                year = 2026L
            )
        )
        val bundle = LedgerDataBundle(
            banks = listOf(cash, bank),
            transactions = allTx,
            meals = emptyList(),
            bajar = emptyList(),
            transfers = transfers
        )

        val statement = StatementBuilder.build(
            periodMode = ReportPeriodMode.MONTH,
            periodTitle = "November 2026",
            accountHolder = "Test User",
            transactions = allTx.filter { it.yearMonth == "2026-11" },
            bajar = emptyList(),
            meals = emptyList(),
            transfers = transfers,
            bankSummaries = bundle.bankSummaries,
            categoryFilter = com.example.model.ReportCategoryFilter.ALL,
            periodStartEpochDay = novStart,
            allTransactions = allTx,
            allBajar = emptyList()
        )

        // Transfers do not inflate income or expenses
        assertEquals(0.0, statement.totalIncome, 0.01)
        assertEquals(500.0, statement.totalOutflow, 0.01)
        assertEquals(1500.0, statement.totalTransfers, 0.01)
        assertEquals(1, statement.transferRows.size)

        // Opening (1000 + 4000) + Oct Income (2000) = 7000 brought forward; -500 Nov expense = 6500
        assertEquals(7000.0, statement.broughtForwardBalance, 0.01)
        assertEquals(6500.0, statement.closingPeriodBalance, 0.01)
        assertEquals(6500.0, statement.totalBankBalance, 0.01)
    }

    @Test
    fun statementBuilder_reconcilesUnbankedEntries_withAvailableBankBalance() {
        val novStart = DateUtils.calendarToEpochDay(2026, 10, 1)
        val novDay = DateUtils.calendarToEpochDay(2026, 10, 10)
        val cash = BankAccount(id = "cash_1", name = "Cash", openingBalance = 5000.0)

        val txs = listOf(
            FinanceTransaction(
                id = "t_bank",
                type = TransactionType.EXPENSE.name,
                amount = 1000.0,
                category = "Rent",
                bankId = "cash_1",
                bankName = "Cash",
                dateEpochDay = novDay,
                yearMonth = "2026-11",
                year = 2026L
            ),
            FinanceTransaction(
                id = "t_nobank",
                type = TransactionType.EXPENSE.name,
                amount = 500.0,
                category = "Loan",
                bankId = LedgerConstants.NO_BANK_ID,
                bankName = LedgerConstants.NO_BANK_LABEL,
                dateEpochDay = novDay,
                yearMonth = "2026-11",
                year = 2026L
            )
        )
        val bundle = LedgerDataBundle(
            banks = listOf(cash),
            transactions = txs,
            meals = emptyList(),
            bajar = emptyList()
        )
        val statement = StatementBuilder.build(
            periodMode = ReportPeriodMode.MONTH,
            periodTitle = "November 2026",
            accountHolder = "Test User",
            transactions = txs,
            bajar = emptyList(),
            meals = emptyList(),
            transfers = emptyList(),
            bankSummaries = bundle.bankSummaries,
            categoryFilter = com.example.model.ReportCategoryFilter.ALL,
            periodStartEpochDay = novStart,
            allTransactions = txs,
            allBajar = emptyList()
        )

        assertEquals(-1500.0, statement.netCashflow, 0.01)
        assertEquals(3500.0, statement.closingPeriodBalance, 0.01)
        assertEquals(4000.0, statement.totalBankBalance, 0.01)
        assertEquals(-500.0, statement.unbankedNetAmount, 0.01)
        assertEquals(3500.0, statement.allTimeExpectedBalance, 0.01)
    }

    @Test
    fun appVersion_matchesV32SingleSourceOfTruth() {
        assertEquals("3.2", BuildConfig.VERSION_NAME)
        assertEquals("V3.2", AppConfig.VERSION_LABEL)
    }

    @Test
    fun languageSwitch_updatesCurrencySymbolCodeAndTranslationsAutomatically() {
        try {
            DateUtils.applyLanguageConfig(AppLanguage.ENGLISH_BD)
            assertEquals("৳", DateUtils.currencySymbol)
            assertEquals("BDT", DateUtils.pdfCurrencyCode)
            assertTrue(DateUtils.formatMoney(1250.0).startsWith("৳"))

            DateUtils.applyLanguageConfig(AppLanguage.ENGLISH_US)
            assertEquals("$", DateUtils.currencySymbol)
            assertEquals("USD", DateUtils.pdfCurrencyCode)
            assertTrue(DateUtils.formatMoney(1250.0).startsWith("$"))

            DateUtils.applyLanguageConfig(AppLanguage.ENGLISH_GB)
            assertEquals("£", DateUtils.currencySymbol)
            assertEquals("GBP", DateUtils.pdfCurrencyCode)
            assertTrue(DateUtils.formatMoney(1250.0).startsWith("£"))

            DateUtils.applyLanguageConfig(AppLanguage.HINDI)
            assertEquals("₹", DateUtils.currencySymbol)
            assertEquals("INR", DateUtils.pdfCurrencyCode)

            DateUtils.applyLanguageConfig(AppLanguage.SPANISH)
            assertEquals("€", DateUtils.currencySymbol)
            assertEquals("EUR", DateUtils.pdfCurrencyCode)

            AppLanguage.entries.forEach { lang ->
                DateUtils.applyLanguageConfig(lang)
                assertEquals(lang.currencySymbol, DateUtils.currencySymbol)
                assertEquals(lang.pdfCurrencyCode, DateUtils.pdfCurrencyCode)
                val strings = appStringsFor(lang)
                assertTrue(strings.appTitle.isNotBlank())
                assertTrue(strings.menuTitle.isNotBlank())
                assertTrue(strings.signOutLabel.isNotBlank())
                assertTrue(strings.darkModeLabel.isNotBlank())
                assertTrue(strings.versionPrefix.isNotBlank())
                assertTrue(strings.updateRequiredTitle.isNotBlank())
                assertTrue(strings.updateRequiredDesc.isNotBlank())
                assertTrue(strings.updateNowButton.isNotBlank())
                assertTrue(strings.updateNotificationTitle.isNotBlank())
                assertTrue(strings.updateNotificationBody.isNotBlank())
            }
        } finally {
            DateUtils.applyLanguageConfig(AppLanguage.ENGLISH_BD)
        }
    }

    @Test
    fun versionComparison_detectsOutdatedVersionsAccurately() {
        assertEquals(3_002_000L, AppConfig.parseVersionNumeric("3.2"))
        assertEquals(3_002_000L, AppConfig.parseVersionNumeric("V3.2"))
        assertEquals(3_003_000L, AppConfig.parseVersionNumeric("3.3"))
        assertEquals(3_010_000L, AppConfig.parseVersionNumeric("3.10"))
        assertEquals(3_002_001L, AppConfig.parseVersionNumeric("3.2.1"))

        assertTrue(AppConfig.parseVersionNumeric("3.10") > AppConfig.parseVersionNumeric("3.3"))
        assertTrue(AppConfig.parseVersionNumeric("3.2.1") > AppConfig.parseVersionNumeric("3.2"))

        // Older installed build is blocked when required version is higher (name or code)
        assertTrue(
            AppConfig.isUpdateRequired(
                installedNumeric = AppConfig.parseVersionNumeric("3.2"),
                installedCode = 1L,
                requiredNumeric = AppConfig.parseVersionNumeric("3.3"),
                requiredCode = 1L
            )
        )
        assertTrue(
            AppConfig.isUpdateRequired(
                installedNumeric = AppConfig.parseVersionNumeric("3.2"),
                installedCode = 1L,
                requiredNumeric = AppConfig.parseVersionNumeric("3.2"),
                requiredCode = 2L
            )
        )
        // Same or newer installed build is NOT blocked
        assertTrue(
            !AppConfig.isUpdateRequired(
                installedNumeric = AppConfig.parseVersionNumeric("3.2"),
                installedCode = 1L,
                requiredNumeric = AppConfig.parseVersionNumeric("3.2"),
                requiredCode = 1L
            )
        )
        assertTrue(
            !AppConfig.isUpdateRequired(
                installedNumeric = AppConfig.parseVersionNumeric("3.3"),
                installedCode = 2L,
                requiredNumeric = AppConfig.parseVersionNumeric("3.2"),
                requiredCode = 1L
            )
        )
    }

    @Test
    fun optimisticLedgerPatch_updatesAllBalancesImmediatelyWithoutWaitingForRemote() {
        val bankA = BankAccount(id = "b_a", name = "Cash", openingBalance = 1000.0)
        val bankB = BankAccount(id = "b_b", name = "Bkash", openingBalance = 500.0)
        val base = LedgerDataBundle(banks = listOf(bankA, bankB))
        assertEquals(1500.0, base.totalBalanceAllBanks, 0.01)

        val day = DateUtils.calendarToEpochDay(2026, 10, 10)
        val txInc = FinanceTransaction(
            id = "tx_1",
            type = TransactionType.INCOME.name,
            amount = 2000.0,
            category = "Salary",
            bankId = bankA.id,
            bankName = bankA.name,
            dateEpochDay = day,
            yearMonth = "2026-11",
            year = 2026L
        )
        val bajar = BajarLog(
            id = "bj_1",
            itemTitle = "Rice",
            amount = 300.0,
            bankId = bankB.id,
            bankName = bankB.name,
            dateEpochDay = day,
            yearMonth = "2026-11",
            year = 2026L
        )
        val transfer = TransferLog(
            id = "tr_1",
            fromBankId = bankA.id,
            fromBankName = bankA.name,
            toBankId = bankB.id,
            toBankName = bankB.name,
            amount = 400.0,
            dateEpochDay = day,
            yearMonth = "2026-11",
            year = 2026L
        )

        val patched = applyOptimisticLedgerPatch(
            base,
            OptimisticLedgerPatch(
                addedTxs = listOf(txInc),
                addedBajar = listOf(bajar),
                addedTransfers = listOf(transfer)
            )
        )
        // bankA: 1000 + 2000 - 400 = 2600; bankB: 500 - 300 + 400 = 600; total = 3200
        assertEquals(3200.0, patched.totalBalanceAllBanks, 0.01)
        assertEquals(2600.0, patched.bankSummaries.first { it.bank.id == bankA.id }.currentBalance, 0.01)
        assertEquals(600.0, patched.bankSummaries.first { it.bank.id == bankB.id }.currentBalance, 0.01)

        // When Firestore snapshot catches up with tx_1 already included, patch deduplicates cleanly
        val remoteCaughtUp = LedgerDataBundle(banks = listOf(bankA, bankB), transactions = listOf(txInc))
        val reconciled = applyOptimisticLedgerPatch(
            remoteCaughtUp,
            OptimisticLedgerPatch(addedTxs = listOf(txInc))
        )
        assertEquals(1, reconciled.transactions.size)
        assertEquals(3500.0, reconciled.totalBalanceAllBanks, 0.01)

        // Deleting tx_1 via optimistic patch immediately subtracts it
        val deleted = applyOptimisticLedgerPatch(
            remoteCaughtUp,
            OptimisticLedgerPatch(deletedTxIds = setOf("tx_1"))
        )
        assertTrue(deleted.transactions.isEmpty())
        assertEquals(1500.0, deleted.totalBalanceAllBanks, 0.01)
    }

    @Test
    fun categoryMultiSelect_parsesJoinsTogglesAndEnforcesFirestoreMaxLength() {
        val parsed = parseCategorySelection("Food, Transport, food,  ")
        assertEquals(listOf("Food", "Transport"), parsed)

        val (added, ok1) = toggleCategorySelection(parsed, "Loan")
        assertTrue(ok1)
        assertEquals("Food, Transport, Loan", joinCategorySelection(added))

        val (removed, ok2) = toggleCategorySelection(added, "Transport")
        assertTrue(ok2)
        assertEquals(listOf("Food", "Loan"), removed)

        // Exceeding 50 chars returns unchanged list + false
        val longBase = listOf("VeryLongCategoryNameOne", "VeryLongCategoryNameTwo")
        val (rejected, okLimit) = toggleCategorySelection(longBase, "ThirdExtraLongCategory")
        assertFalse(okLimit)
        assertEquals(longBase, rejected)
    }

    @Test
    fun modifySearch_matchesAmountsDigitsGroupedAndCurrencyInputs() {
        val tokens = formatSearchNumericTokens(1500.0, 2.5)
        val searchText = "grocery\neastern bank\n$tokens"

        assertTrue(matchesModifySearch(searchText, "500"))
        assertTrue(matchesModifySearch(searchText, "1500"))
        assertTrue(matchesModifySearch(searchText, "1,500"))
        assertTrue(matchesModifySearch(searchText, "৳1,500"))
        assertTrue(matchesModifySearch(searchText, "১৫০০"))
        assertTrue(matchesModifySearch(searchText, "৳১,৫০০"))
        assertTrue(matchesModifySearch(searchText, "2.5"))
        assertTrue(matchesModifySearch(searchText, "eastern"))
        assertFalse(matchesModifySearch(searchText, "9999"))
    }

    @Test
    fun pdfChronologicalHelpers_orderEntriesSeriallyFromStartToEndOfPeriod() {
        val bank = BankAccount(id = "b1", name = "Main", openingBalance = 0.0)
        val day1 = DateUtils.calendarToEpochDay(2026, 10, 1)
        val day10 = DateUtils.calendarToEpochDay(2026, 10, 10)
        val day25 = DateUtils.calendarToEpochDay(2026, 10, 25)

        val txs = listOf(
            FinanceTransaction(id = "t_late", type = TransactionType.EXPENSE.name, amount = 400.0, category = "Loan", bankId = bank.id, bankName = bank.name, dateEpochDay = day25, yearMonth = "2026-11", year = 2026L),
            FinanceTransaction(id = "t_early", type = TransactionType.INCOME.name, amount = 1000.0, category = "Salary", bankId = bank.id, bankName = bank.name, dateEpochDay = day1, yearMonth = "2026-11", year = 2026L),
            FinanceTransaction(id = "t_mid", type = TransactionType.EXPENSE.name, amount = 200.0, category = "Food, Loan", bankId = bank.id, bankName = bank.name, dateEpochDay = day10, yearMonth = "2026-11", year = 2026L)
        )
        val meals = listOf(
            MealLog(id = "m_late", breakfastCount = 1.0, lunchCount = 1.0, dinnerCount = 0.0, totalMeals = 2.0, dateEpochDay = day25, yearMonth = "2026-11", year = 2026L),
            MealLog(id = "m_early", breakfastCount = 1.0, lunchCount = 0.0, dinnerCount = 0.0, totalMeals = 1.0, dateEpochDay = day1, yearMonth = "2026-11", year = 2026L)
        )
        val transfers = listOf(
            TransferLog(id = "tr_late", fromBankId = bank.id, fromBankName = bank.name, toBankId = "b2", toBankName = "Bkash", amount = 250.0, dateEpochDay = day25, yearMonth = "2026-11", year = 2026L),
            TransferLog(id = "tr_early", fromBankId = bank.id, fromBankName = bank.name, toBankId = "b2", toBankName = "Bkash", amount = 100.0, dateEpochDay = day1, yearMonth = "2026-11", year = 2026L)
        )

        val bundle = LedgerDataBundle(banks = listOf(bank), transactions = txs, meals = meals, transfers = transfers)
        val statement = StatementBuilder.build(
            periodMode = ReportPeriodMode.MONTH,
            periodTitle = "November 2026",
            accountHolder = "Test",
            transactions = txs,
            bajar = emptyList(),
            meals = meals,
            transfers = transfers,
            bankSummaries = bundle.bankSummaries
        )

        val pdfRows = StatementBuilder.pdfChronologicalLedgerRows(statement)
        assertEquals(listOf("tx_t_early", "tx_t_mid", "tx_t_late"), pdfRows.map { it.id })
        assertEquals(1000.0, pdfRows[0].runningNet, 0.01)
        assertEquals(800.0, pdfRows[1].runningNet, 0.01)
        assertEquals(400.0, pdfRows[2].runningNet, 0.01)

        val pdfLoans = StatementBuilder.pdfChronologicalLoanRows(statement)
        assertEquals(listOf("tx_t_mid", "tx_t_late"), pdfLoans.map { it.id })

        val pdfMeals = StatementBuilder.pdfChronologicalMeals(statement)
        assertEquals(listOf("m_early", "m_late"), pdfMeals.map { it.id })

        val pdfTransfers = StatementBuilder.pdfChronologicalTransferRows(statement)
        assertEquals(listOf("tr_early", "tr_late"), pdfTransfers.map { it.id })
    }

    @Test
    fun statementBuilder_availableLoanAmountSumsAllMonthsAcrossIncomeAndExpense() {
        val bank = BankAccount(id = "b1", name = "Main", openingBalance = 0.0)
        val octDay = DateUtils.calendarToEpochDay(2026, 9, 5)
        val novDay = DateUtils.calendarToEpochDay(2026, 10, 12)
        val decDay = DateUtils.calendarToEpochDay(2026, 11, 3)

        val allTxs = listOf(
            FinanceTransaction(id = "oct_inc", type = TransactionType.INCOME.name, amount = 5000.0, category = "Loan", bankId = bank.id, bankName = bank.name, dateEpochDay = octDay, yearMonth = "2026-10", year = 2026L),
            FinanceTransaction(id = "nov_inc", type = TransactionType.INCOME.name, amount = 3000.0, category = "Loan", bankId = bank.id, bankName = bank.name, dateEpochDay = novDay, yearMonth = "2026-11", year = 2026L),
            FinanceTransaction(id = "nov_exp", type = TransactionType.EXPENSE.name, amount = 1500.0, category = "Loan", bankId = bank.id, bankName = bank.name, dateEpochDay = novDay, yearMonth = "2026-11", year = 2026L),
            FinanceTransaction(id = "dec_exp", type = TransactionType.EXPENSE.name, amount = 2500.0, category = "Loan", bankId = bank.id, bankName = bank.name, dateEpochDay = decDay, yearMonth = "2026-12", year = 2026L),
            FinanceTransaction(id = "dec_food", type = TransactionType.EXPENSE.name, amount = 400.0, category = "Food", bankId = bank.id, bankName = bank.name, dateEpochDay = decDay, yearMonth = "2026-12", year = 2026L)
        )
        val decOnlyTxs = allTxs.filter { it.yearMonth == "2026-12" }
        val bundle = LedgerDataBundle(banks = listOf(bank), transactions = allTxs)

        val decAllStatement = StatementBuilder.build(
            periodMode = ReportPeriodMode.MONTH,
            periodTitle = "December 2026",
            accountHolder = "Nazmun",
            transactions = decOnlyTxs,
            bajar = emptyList(),
            meals = emptyList(),
            bankSummaries = bundle.bankSummaries,
            categoryFilter = com.example.model.ReportCategoryFilter.ALL,
            allTransactions = allTxs
        )

        // Period loan values stay scoped to December, while availableLoanAmount sums ALL months
        assertEquals(0.0, decAllStatement.loanIncome, 0.01)
        assertEquals(2500.0, decAllStatement.loanExpense, 0.01)
        assertEquals(8000.0, decAllStatement.allTimeLoanIncome, 0.01)
        assertEquals(4000.0, decAllStatement.allTimeLoanExpense, 0.01)
        assertEquals(4000.0, decAllStatement.availableLoanAmount, 0.01)

        val decLoanFilter = StatementBuilder.applyCategoryFilter(
            decAllStatement,
            com.example.model.ReportCategoryFilter.LOAN
        )
        assertEquals(4000.0, decLoanFilter.availableLoanAmount, 0.01)

        val decExpenseFilter = StatementBuilder.applyCategoryFilter(
            decAllStatement,
            com.example.model.ReportCategoryFilter.KHOROCH
        )
        assertEquals(4000.0, decExpenseFilter.availableLoanAmount, 0.01)
    }

    @Test
    fun statementBuilder_rangeAvailableLoanAmountMatchesSelectedDatesWhilePreservingAllMonths() {
        val bank = BankAccount(id = "b1", name = "Main", openingBalance = 0.0)
        val nov5 = DateUtils.calendarToEpochDay(2026, 10, 5)
        val nov12 = DateUtils.calendarToEpochDay(2026, 10, 12)
        val nov20 = DateUtils.calendarToEpochDay(2026, 10, 20)
        val dec3 = DateUtils.calendarToEpochDay(2026, 11, 3)

        val allTxs = listOf(
            FinanceTransaction(id = "l1", type = TransactionType.INCOME.name, amount = 5000.0, category = "Loan", bankId = bank.id, bankName = bank.name, dateEpochDay = nov5, yearMonth = "2026-11", year = 2026L),
            FinanceTransaction(id = "l2", type = TransactionType.INCOME.name, amount = 3000.0, category = "Loan", bankId = bank.id, bankName = bank.name, dateEpochDay = nov12, yearMonth = "2026-11", year = 2026L),
            FinanceTransaction(id = "l3", type = TransactionType.EXPENSE.name, amount = 1200.0, category = "Loan", bankId = bank.id, bankName = bank.name, dateEpochDay = nov20, yearMonth = "2026-11", year = 2026L),
            FinanceTransaction(id = "l4", type = TransactionType.EXPENSE.name, amount = 2500.0, category = "Loan", bankId = bank.id, bankName = bank.name, dateEpochDay = dec3, yearMonth = "2026-12", year = 2026L)
        )
        // Selected range: nov10 .. nov25 -> includes l2 (+3000) and l3 (-1200) => +1800
        val nov10 = DateUtils.calendarToEpochDay(2026, 10, 10)
        val nov25 = DateUtils.calendarToEpochDay(2026, 10, 25)
        val rangeTxs = allTxs.filter { it.dateEpochDay in nov10..nov25 }
        val bundle = LedgerDataBundle(banks = listOf(bank), transactions = allTxs)

        val rangeStatement = StatementBuilder.build(
            periodMode = ReportPeriodMode.RANGE,
            periodTitle = "10 Nov 2026 - 25 Nov 2026",
            accountHolder = "Nazmun",
            transactions = rangeTxs,
            bajar = emptyList(),
            meals = emptyList(),
            bankSummaries = bundle.bankSummaries,
            categoryFilter = com.example.model.ReportCategoryFilter.ALL,
            periodStartEpochDay = nov10,
            allTransactions = allTxs
        )

        assertEquals(3000.0, rangeStatement.loanIncome, 0.01)
        assertEquals(1200.0, rangeStatement.loanExpense, 0.01)
        assertEquals(1800.0, rangeStatement.rangeAvailableLoanAmount, 0.01)
        // All-months balance remains intact (8000 - 3700 = 4300)
        assertEquals(4300.0, rangeStatement.availableLoanAmount, 0.01)

        val rangeLoanFilter = StatementBuilder.applyCategoryFilter(
            rangeStatement,
            com.example.model.ReportCategoryFilter.LOAN
        )
        assertEquals(1800.0, rangeLoanFilter.rangeAvailableLoanAmount, 0.01)
        assertEquals(4300.0, rangeLoanFilter.availableLoanAmount, 0.01)
    }

    @Test
    fun dashboardMonthlyStats_netCarriesForwardOpeningAndPreviousMonthsExpenses() {
        val cash = BankAccount(id = "cash", name = "Cash", openingBalance = 10000.0)
        val bkash = BankAccount(id = "bkash", name = "bKash", openingBalance = 5000.0)
        val novDay = DateUtils.calendarToEpochDay(2026, 10, 15)
        val decDay = DateUtils.calendarToEpochDay(2026, 11, 3)

        val txs = listOf(
            FinanceTransaction(id = "nov_inc", type = TransactionType.INCOME.name, amount = 20000.0, category = "Salary", bankId = cash.id, bankName = cash.name, dateEpochDay = novDay, yearMonth = "2026-11", year = 2026L),
            FinanceTransaction(id = "nov_exp", type = TransactionType.EXPENSE.name, amount = 8000.0, category = "Rent", bankId = cash.id, bankName = cash.name, dateEpochDay = novDay, yearMonth = "2026-11", year = 2026L),
            FinanceTransaction(id = "dec_exp", type = TransactionType.EXPENSE.name, amount = 3000.0, category = "Bills", bankId = bkash.id, bankName = bkash.name, dateEpochDay = decDay, yearMonth = "2026-12", year = 2026L)
        )
        val bajar = listOf(
            BajarLog(id = "nov_baj", itemTitle = "Nov Bajar", amount = 2000.0, bankId = cash.id, bankName = cash.name, dateEpochDay = novDay, yearMonth = "2026-11", year = 2026L),
            BajarLog(id = "dec_baj", itemTitle = "Dec Bajar", amount = 1500.0, bankId = bkash.id, bankName = bkash.name, dateEpochDay = decDay, yearMonth = "2026-12", year = 2026L)
        )
        val bundle = LedgerDataBundle(banks = listOf(cash, bkash), transactions = txs, bajar = bajar)

        // December 2026 has 0 income and 4,500 expense, but carryover = 15,000 (opening) + 20,000 - 10,000 = 25,000.
        // Net for Dec = 25,000 + 0 - 4,500 = +20,500 (matching totalBalanceAllBanks), NOT -4,500!
        val decStats = computeDashboardMonthlyStats(bundle, "2026-12", "meal days", "bajar trips")
        assertEquals(0.0, decStats.income, 0.01)
        assertEquals(4500.0, decStats.totalExpense, 0.01)
        assertEquals(20500.0, decStats.net, 0.01)
        assertEquals(bundle.totalBalanceAllBanks, decStats.net, 0.01)

        // November 2026 ignores December and equals 15,000 + 20,000 - 8,000 - 2,000 = +25,000
        val novStats = computeDashboardMonthlyStats(bundle, "2026-11", "meal days", "bajar trips")
        assertEquals(20000.0, novStats.income, 0.01)
        assertEquals(10000.0, novStats.totalExpense, 0.01)
        assertEquals(25000.0, novStats.net, 0.01)
    }

    @Test
    fun loanCategoryReview_matchesMultilingualMultiSelectAndCaseInsensitiveOldAndNewEntries() {
        assertTrue(StatementBuilder.isLoanCategory("Loan"))
        assertTrue(StatementBuilder.isLoanCategory("Personal Loan"))
        assertTrue(StatementBuilder.isLoanCategory("Food, Loan"))
        assertTrue(StatementBuilder.isLoanCategory("লোন"))
        assertTrue(StatementBuilder.isLoanCategory("বন্ধু থেকে লোন"))
        assertTrue(StatementBuilder.isLoanCategory("ঋণ"))
        assertTrue(StatementBuilder.isLoanCategory("ধার"))
        assertTrue(StatementBuilder.isLoanCategory("Family, কর্জ"))
        assertTrue(StatementBuilder.isLoanCategory("Hand Borrow"))
        assertFalse(StatementBuilder.isLoanCategory("Drink"))
        assertFalse(StatementBuilder.isLoanCategory("Food, Transport"))
        assertFalse(StatementBuilder.isLoanCategory("Salary"))

        val bank = BankAccount(id = "b1", name = "Main", openingBalance = 0.0)
        val sepDay = DateUtils.calendarToEpochDay(2026, 8, 10)
        val octDay = DateUtils.calendarToEpochDay(2026, 9, 15)
        val novDay = DateUtils.calendarToEpochDay(2026, 10, 20)

        val allTxs = listOf(
            FinanceTransaction(id = "old_inc_1", type = "Income", amount = 10000.0, category = "লোন", bankId = bank.id, bankName = bank.name, dateEpochDay = sepDay, yearMonth = "2026-09", year = 2026L),
            FinanceTransaction(id = "old_inc_2", type = TransactionType.INCOME.name, amount = 5000.0, category = "Personal Loan", bankId = bank.id, bankName = bank.name, dateEpochDay = octDay, yearMonth = "2026-10", year = 2026L),
            FinanceTransaction(id = "old_exp_1", type = TransactionType.EXPENSE.name, amount = 4000.0, category = "Food, Loan", bankId = bank.id, bankName = bank.name, dateEpochDay = octDay, yearMonth = "2026-10", year = 2026L),
            FinanceTransaction(id = "new_exp_1", type = "expense", amount = 2500.0, category = "ঋণ", bankId = bank.id, bankName = bank.name, dateEpochDay = novDay, yearMonth = "2026-11", year = 2026L),
            FinanceTransaction(id = "non_loan", type = TransactionType.EXPENSE.name, amount = 900.0, category = "Drink", bankId = bank.id, bankName = bank.name, dateEpochDay = novDay, yearMonth = "2026-11", year = 2026L)
        )
        val novTxs = allTxs.filter { it.yearMonth == "2026-11" }
        val bundle = LedgerDataBundle(banks = listOf(bank), transactions = allTxs)

        val novStatement = StatementBuilder.build(
            periodMode = ReportPeriodMode.MONTH,
            periodTitle = "November 2026",
            accountHolder = "Nazmun",
            transactions = novTxs,
            bajar = emptyList(),
            meals = emptyList(),
            bankSummaries = bundle.bankSummaries,
            categoryFilter = com.example.model.ReportCategoryFilter.ALL,
            allTransactions = allTxs
        )

        // All-time Loan: +10,000 (লোন) +5,000 (Personal Loan) -4,000 (Food, Loan) -2,500 (ঋণ) = 8,500; "Drink" excluded!
        assertEquals(15000.0, novStatement.allTimeLoanIncome, 0.01)
        assertEquals(6500.0, novStatement.allTimeLoanExpense, 0.01)
        assertEquals(8500.0, novStatement.availableLoanAmount, 0.01)

        // Period Loan for November only includes ঋণ repayment (-2,500)
        assertEquals(1, novStatement.loanRows.size)
        assertEquals(0.0, novStatement.loanIncome, 0.01)
        assertEquals(2500.0, novStatement.loanExpense, 0.01)

        val loanOnly = StatementBuilder.applyCategoryFilter(
            novStatement,
            com.example.model.ReportCategoryFilter.LOAN
        )
        assertEquals(1, loanOnly.loanRows.size)
        assertEquals(8500.0, loanOnly.availableLoanAmount, 0.01)
    }

    @Test
    fun formatSearchNumericTokens_formatsExactFixedDecimalTokensAndMatchesSearch() {
        val zeroTokens = formatSearchNumericTokens(0.0)
        assertTrue(zeroTokens.contains(" 0 "))
        assertTrue(zeroTokens.contains(" 0.00 "))
        assertTrue(zeroTokens.contains(" 0.0 "))

        val halfTokens = formatSearchNumericTokens(2.5)
        assertTrue(halfTokens.contains(" 2.5 "))
        assertTrue(halfTokens.contains(" 2.50 "))

        val largeTokens = formatSearchNumericTokens(1500.0, 100.05, 100.06)
        assertTrue(largeTokens.contains(" 1500 "))
        assertTrue(largeTokens.contains(" 1500.00 "))
        assertTrue(largeTokens.contains(" 1500.0 "))
        assertTrue(largeTokens.contains(" 100.05 "))
        assertTrue(largeTokens.contains(" 100.06 "))
        assertTrue(largeTokens.contains(" 100.1 "))

        assertTrue(matchesModifySearch(largeTokens, "1500"))
        assertTrue(matchesModifySearch(largeTokens, "1,500.00"))
        assertTrue(matchesModifySearch(largeTokens, "100.05"))
    }

    @Test
    fun optimisticPatch_prunesLandedAdditionsAndReusesBaseWhenAlreadySynced() {
        val bank = BankAccount(id = "b1", name = "Main", openingBalance = 1000.0)
        val landedTx = FinanceTransaction(
            id = "tx_landed",
            type = TransactionType.EXPENSE.name,
            amount = 200.0,
            category = "Food",
            bankId = bank.id,
            bankName = bank.name,
            dateEpochDay = 20000L,
            yearMonth = "2024-10",
            year = 2024L
        )
        val pendingTx = FinanceTransaction(
            id = "tx_pending",
            type = TransactionType.EXPENSE.name,
            amount = 150.0,
            category = "Travel",
            bankId = bank.id,
            bankName = bank.name,
            dateEpochDay = 20001L,
            yearMonth = "2024-10",
            year = 2024L
        )
        val remote = LedgerDataBundle(banks = listOf(bank), transactions = listOf(landedTx))

        val patchBoth = OptimisticLedgerPatch(addedTxs = listOf(landedTx, pendingTx))
        val pruned = com.example.viewmodel.pruneSatisfiedOptimisticAdditions(remote, patchBoth)
        assertEquals(listOf(pendingTx), pruned.addedTxs)

        val patchLandedOnly = OptimisticLedgerPatch(addedTxs = listOf(landedTx))
        val fullyPruned = com.example.viewmodel.pruneSatisfiedOptimisticAdditions(remote, patchLandedOnly)
        assertTrue(fullyPruned.isEmpty)

        // When patch contains only an already-present addition, applyOptimisticLedgerPatch reuses remote lists/summaries
        val appliedAlreadySynced = applyOptimisticLedgerPatch(remote, patchLandedOnly)
        assertTrue(appliedAlreadySynced.transactions === remote.transactions)
        assertTrue(appliedAlreadySynced.bankSummaries === remote.bankSummaries)
        assertEquals(800.0, appliedAlreadySynced.totalBalanceAllBanks, 0.01)

        // When patch includes a pending addition, balances and transactions update immediately
        val appliedWithPending = applyOptimisticLedgerPatch(remote, pruned)
        assertEquals(2, appliedWithPending.transactions.size)
        assertEquals(650.0, appliedWithPending.totalBalanceAllBanks, 0.01)
    }

    @Test
    fun accountMigrationPlan_skipsDuplicatesOrOverwritesAndRemapsBankReferences() {
        val validBank = BankAccount(id = "bank_1", name = "Main Bank", accountType = BankAccountType.BANK.name, openingBalance = 5000.0)
        val unsafeIdBank = BankAccount(id = "bank with spaces!", name = "Wallet Two", accountType = BankAccountType.MFS.name, openingBalance = 1200.0)

        val validTx = FinanceTransaction(
            id = "tx_existing",
            type = TransactionType.EXPENSE.name,
            amount = 250.0,
            category = "Food",
            bankId = validBank.id,
            bankName = validBank.name,
            dateEpochDay = 20010L,
            yearMonth = "2024-10",
            year = 2024L
        )
        val newTxForUnsafeBank = FinanceTransaction(
            id = "tx_new",
            type = TransactionType.INCOME.name,
            amount = 900.0,
            category = "Salary",
            bankId = unsafeIdBank.id,
            bankName = unsafeIdBank.name,
            dateEpochDay = 20011L,
            yearMonth = "2024-10",
            year = 2024L
        )
        val invalidZeroTx = FinanceTransaction(
            id = "tx_zero",
            type = TransactionType.EXPENSE.name,
            amount = 0.0,
            category = "Food",
            bankId = validBank.id,
            bankName = validBank.name,
            dateEpochDay = 20012L,
            yearMonth = "2024-10",
            year = 2024L
        )
        val meal = MealLog(id = "meal_1", dateEpochDay = 20010L, yearMonth = "2024-10", year = 2024L, breakfastCount = 1.0, lunchCount = 1.0, dinnerCount = 0.0, totalMeals = 2.0)
        val bajar = BajarLog(id = "bajar_1", itemTitle = "Rice", amount = 600.0, bankId = unsafeIdBank.id, bankName = unsafeIdBank.name, dateEpochDay = 20010L, yearMonth = "2024-10", year = 2024L)
        val transfer = TransferLog(id = "tr_1", fromBankId = validBank.id, fromBankName = validBank.name, toBankId = unsafeIdBank.id, toBankName = unsafeIdBank.name, amount = 300.0, dateEpochDay = 20011L, yearMonth = "2024-10", year = 2024L)

        // Safe Merge (overwriteExisting = false): existing tx_existing & bank_1 skipped; rest created with valid remapped IDs
        val skipPlan = com.example.data.buildAccountMigrationWritePlan(
            banks = listOf(validBank, unsafeIdBank),
            transactions = listOf(validTx, newTxForUnsafeBank, invalidZeroTx),
            meals = listOf(meal),
            bajar = listOf(bajar),
            transfers = listOf(transfer),
            existingBankIds = setOf("bank_1"),
            existingTxIds = setOf("tx_existing"),
            existingMealIds = emptySet(),
            existingBajarIds = emptySet(),
            existingTransferIds = emptySet(),
            overwriteExisting = false,
            sourceSalt = "uid_a"
        )
        assertEquals(3, skipPlan.skippedCount) // validBank + validTx + invalidZeroTx
        assertEquals(1, skipPlan.bankWrites.size)
        val remappedBankId = skipPlan.bankWrites[0].docId
        assertFalse(skipPlan.bankWrites[0].isUpdate)
        assertTrue(com.example.data.sanitizeMigrationDocId(remappedBankId) != null)
        assertEquals(1, skipPlan.transactionWrites.size)
        assertEquals(remappedBankId, skipPlan.transactionWrites[0].record.bankId)
        assertEquals(remappedBankId, skipPlan.bajarWrites[0].record.bankId)
        assertEquals("bank_1", skipPlan.transferWrites[0].record.fromBankId)
        assertEquals(remappedBankId, skipPlan.transferWrites[0].record.toBankId)

        // Overwrite Matching (overwriteExisting = true): existing docs emit Update writes
        val overwritePlan = com.example.data.buildAccountMigrationWritePlan(
            banks = listOf(validBank, unsafeIdBank),
            transactions = listOf(validTx, newTxForUnsafeBank),
            meals = listOf(meal),
            bajar = listOf(bajar),
            transfers = listOf(transfer),
            existingBankIds = setOf("bank_1"),
            existingTxIds = setOf("tx_existing"),
            existingMealIds = emptySet(),
            existingBajarIds = emptySet(),
            existingTransferIds = emptySet(),
            overwriteExisting = true,
            sourceSalt = "uid_a"
        )
        assertEquals(0, overwritePlan.skippedCount)
        assertEquals(2, overwritePlan.bankWrites.size)
        assertTrue(overwritePlan.bankWrites.first { it.docId == "bank_1" }.isUpdate)
        assertFalse(overwritePlan.bankWrites.first { it.docId == remappedBankId }.isUpdate)
        assertTrue(overwritePlan.transactionWrites.first { it.docId == "tx_existing" }.isUpdate)
        assertFalse(overwritePlan.transactionWrites.first { it.docId == "tx_new" }.isUpdate)
    }

    @Test
    fun stepMealHalf_decrementsCleanlyDownToZeroWithoutFloatDrift() {
        var count = 1.0
        count = stepMealHalf(count, -1)
        assertEquals(0.5, count, 0.0001)
        assertEquals("0.5", DateUtils.formatMealCount(count))

        count = stepMealHalf(count, -1)
        assertEquals(0.0, count, 0.0001)
        assertEquals("0", DateUtils.formatMealCount(count))

        // Clamps at 0.0 when minus clicked repeatedly
        count = stepMealHalf(count, -1)
        assertEquals(0.0, count, 0.0001)

        // Increments cleanly back up
        count = stepMealHalf(count, 1)
        assertEquals(0.5, count, 0.0001)
        count = stepMealHalf(count, 1)
        assertEquals(1.0, count, 0.0001)
    }

    @Test
    fun optimisticPatch_updatesSelectedBankCounterImmediatelyOnIncomeAndExpenseSave() {
        val bkash = BankAccount(
            id = "bkash_1",
            name = "bKash",
            accountType = BankAccountType.MFS.name,
            openingBalance = 5000.0
        )
        val cash = BankAccount(
            id = "cash_1",
            name = "Cash",
            accountType = BankAccountType.CASH.name,
            openingBalance = 2000.0
        )
        val base = LedgerDataBundle(
            banks = listOf(bkash, cash),
            transactions = emptyList(),
            meals = emptyList(),
            bajar = emptyList()
        )
        assertEquals(5000.0, base.bankSummaries.first { it.bank.id == "bkash_1" }.currentBalance, 0.01)

        val day = DateUtils.calendarToEpochDay(2026, 11, 1)
        val expTx = FinanceTransaction(
            id = "opt_exp_1",
            type = TransactionType.EXPENSE.name,
            amount = 450.0,
            category = "Food",
            bankId = "bkash_1",
            bankName = "bKash",
            dateEpochDay = day,
            yearMonth = DateUtils.epochDayToYearMonth(day),
            year = DateUtils.epochDayToYear(day)
        )
        val afterExpense = applyOptimisticLedgerPatch(base, OptimisticLedgerPatch(addedTxs = listOf(expTx)))
        assertEquals(4550.0, afterExpense.bankSummaries.first { it.bank.id == "bkash_1" }.currentBalance, 0.01)
        assertEquals(6550.0, afterExpense.totalBalanceAllBanks, 0.01)

        val incTx = FinanceTransaction(
            id = "opt_inc_1",
            type = TransactionType.INCOME.name,
            amount = 1000.0,
            category = "Salary",
            bankId = "bkash_1",
            bankName = "bKash",
            dateEpochDay = day,
            yearMonth = DateUtils.epochDayToYearMonth(day),
            year = DateUtils.epochDayToYear(day)
        )
        val afterIncome = applyOptimisticLedgerPatch(base, OptimisticLedgerPatch(addedTxs = listOf(expTx, incTx)))
        assertEquals(5550.0, afterIncome.bankSummaries.first { it.bank.id == "bkash_1" }.currentBalance, 0.01)
        assertEquals(7550.0, afterIncome.totalBalanceAllBanks, 0.01)
    }
}


