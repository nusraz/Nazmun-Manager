package com.example.model

import androidx.annotation.Keep
import androidx.compose.runtime.Immutable
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class BankAccountType(val label: String) {
    BANK("Bank"),
    MFS("Mobile Banking"),
    CASH("Cash Wallet"),
    CARD("Card");

    companion object {
        fun fromRaw(raw: String): BankAccountType =
            entries.firstOrNull { it.name == raw } ?: BANK
    }
}

enum class TransactionType(val label: String) {
    INCOME("Income"),
    EXPENSE("Expense");

    companion object {
        fun fromRaw(raw: String): TransactionType {
            val cleaned = raw.trim()
            return entries.firstOrNull {
                it.name.equals(cleaned, ignoreCase = true) ||
                    it.label.equals(cleaned, ignoreCase = true)
            } ?: EXPENSE
        }

        fun isIncomeRaw(raw: String): Boolean = fromRaw(raw) == INCOME
    }
}

enum class ReportPeriodMode(val label: String, val statementLabel: String) {
    DAY("Day", "Day-wise"),
    MONTH("Month", "Month-wise"),
    YEAR("Year", "Year-wise"),
    RANGE("Range", "Date Range")
}

enum class ReportCategoryFilter(val label: String, val statementTitle: String) {
    ALL("All", "Complete Statement"),
    ENTRIES("Entries Statement", "Entries Statement"),
    INCOME("Income Only", "Income Statement"),
    KHOROCH("Expenses Only", "Expenses Statement"),
    LOAN("Loan", "Loan Statement"),
    MEALS("Meal Statement", "Meal Statement"),
    INTER_TRANSFER("Inter Transfer", "Inter Transfer Statement")
}

val Timestamp?.epochMillisFast: Long
    get() = if (this == null) 0L else seconds * 1000L + nanoseconds / 1_000_000L

@Immutable
@Keep
@IgnoreExtraProperties
data class BankAccount(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val accountType: String = BankAccountType.BANK.name,
    val openingBalance: Double = 0.0,
    val accentColorKey: String = "EMERALD",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Immutable
@Keep
@IgnoreExtraProperties
data class FinanceTransaction(
    @DocumentId val id: String = "",
    val userId: String = "",
    val type: String = TransactionType.EXPENSE.name,
    val amount: Double = 0.0,
    val category: String = "",
    val bankId: String = "",
    val bankName: String = "",
    val note: String? = null,
    val dateEpochDay: Long = 0L,
    val yearMonth: String = "",
    val year: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Immutable
@Keep
@IgnoreExtraProperties
data class MealLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val dateEpochDay: Long = 0L,
    val yearMonth: String = "",
    val year: Long = 0L,
    val breakfastCount: Double = 0.0,
    val lunchCount: Double = 0.0,
    val dinnerCount: Double = 0.0,
    val totalMeals: Double = 0.0,
    val note: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Immutable
@Keep
@IgnoreExtraProperties
data class BajarLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val itemTitle: String = "",
    val amount: Double = 0.0,
    val bankId: String = "",
    val bankName: String = "",
    val quantityNote: String? = null,
    val dateEpochDay: Long = 0L,
    val yearMonth: String = "",
    val year: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Immutable
@Keep
@IgnoreExtraProperties
data class TransferLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val fromBankId: String = "",
    val fromBankName: String = "",
    val toBankId: String = "",
    val toBankName: String = "",
    val amount: Double = 0.0,
    val note: String? = null,
    val dateEpochDay: Long = 0L,
    val yearMonth: String = "",
    val year: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Immutable
data class BankSummary(
    val bank: BankAccount,
    val totalIncome: Double,
    val totalGeneralExpense: Double,
    val totalBajarExpense: Double,
    val totalTransfersIn: Double = 0.0,
    val totalTransfersOut: Double = 0.0,
) {
    val currentBalance: Double
        get() = bank.openingBalance + totalIncome - totalGeneralExpense - totalBajarExpense + totalTransfersIn - totalTransfersOut
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

object LedgerConstants {
    const val NO_BANK_ID = "no_bank"
    const val NO_BANK_LABEL = "No Bank"
}
