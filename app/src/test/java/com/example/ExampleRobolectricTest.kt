package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.model.BajarLog
import com.example.model.BankAccount
import com.example.model.BankAccountType
import com.example.model.FinanceTransaction
import com.example.model.TransactionType
import com.example.util.DateUtils
import com.example.viewmodel.LedgerDataBundle
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `read string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("Nazmun Manager", appName)
    }

    @Test
    fun `multi bank balances recalculate accurately from income expense and bajar`() {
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
    fun `date utils epoch day round trip`() {
        val day = DateUtils.calendarToEpochDay(2026, 10, 27) // Nov 27, 2026
        assertEquals("2026-11", DateUtils.epochDayToYearMonth(day))
        assertEquals(2026L, DateUtils.epochDayToYear(day))
        assertEquals("2026-11-27", DateUtils.epochDayToIsoDate(day))
        assertEquals(day, DateUtils.isoDateToEpochDay("2026-11-27"))
    }
}
