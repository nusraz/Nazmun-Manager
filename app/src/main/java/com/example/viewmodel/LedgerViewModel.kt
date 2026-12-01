package com.example.viewmodel

import android.util.Log
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.CategoryRepository
import com.example.data.GoogleSheetsSyncRepository
import com.example.data.LedgerRepository
import com.example.data.SheetsSyncConfig
import com.example.model.BajarLog
import com.example.model.BankAccount
import com.example.model.BankAccountType
import com.example.model.BankSummary
import com.example.model.FinanceTransaction
import com.example.model.LedgerConstants
import com.example.model.MealLog
import com.example.model.TransactionType
import com.example.model.TransferLog
import com.example.model.UiState
import com.example.util.DateUtils
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@Immutable
data class LedgerDataBundle(
    val banks: List<BankAccount> = emptyList(),
    val transactions: List<FinanceTransaction> = emptyList(),
    val meals: List<MealLog> = emptyList(),
    val bajar: List<BajarLog> = emptyList(),
    val transfers: List<TransferLog> = emptyList(),
    val bankSummaries: List<BankSummary> = computeBankSummaries(banks, transactions, bajar, transfers),
    val totalBalanceAllBanks: Double = bankSummaries.sumOf { it.currentBalance },
)

private fun computeBankSummaries(
    banks: List<BankAccount>,
    transactions: List<FinanceTransaction>,
    bajar: List<BajarLog>,
    transfers: List<TransferLog>,
): List<BankSummary> {
    if (banks.isEmpty()) return emptyList()
    val incomeByBank = HashMap<String, Double>(banks.size * 2)
    val expenseByBank = HashMap<String, Double>(banks.size * 2)
    val bajarByBank = HashMap<String, Double>(banks.size * 2)
    val transfersInByBank = HashMap<String, Double>(banks.size * 2)
    val transfersOutByBank = HashMap<String, Double>(banks.size * 2)

    for (tx in transactions) {
        if (tx.type == TransactionType.INCOME.name) {
            incomeByBank[tx.bankId] = (incomeByBank[tx.bankId] ?: 0.0) + tx.amount
        } else {
            expenseByBank[tx.bankId] = (expenseByBank[tx.bankId] ?: 0.0) + tx.amount
        }
    }
    for (b in bajar) {
        bajarByBank[b.bankId] = (bajarByBank[b.bankId] ?: 0.0) + b.amount
    }
    for (tr in transfers) {
        transfersOutByBank[tr.fromBankId] = (transfersOutByBank[tr.fromBankId] ?: 0.0) + tr.amount
        transfersInByBank[tr.toBankId] = (transfersInByBank[tr.toBankId] ?: 0.0) + tr.amount
    }

    return banks.map { bank ->
        BankSummary(
            bank = bank,
            totalIncome = incomeByBank[bank.id] ?: 0.0,
            totalGeneralExpense = expenseByBank[bank.id] ?: 0.0,
            totalBajarExpense = bajarByBank[bank.id] ?: 0.0,
            totalTransfersIn = transfersInByBank[bank.id] ?: 0.0,
            totalTransfersOut = transfersOutByBank[bank.id] ?: 0.0,
        )
    }
}

class LedgerViewModel(
    private val repository: LedgerRepository,
    private val sheetsRepo: GoogleSheetsSyncRepository,
    private val categoryRepo: CategoryRepository,
    private val currentUserId: String,
) : ViewModel() {

    val customCategories: StateFlow<Set<String>> = categoryRepo.customCategoriesFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = emptySet()
        )

    fun addCustomCategory(name: String, onAdded: (String) -> Unit = {}) {
        viewModelScope.launch {
            val added = categoryRepo.addCustomCategory(name)
            if (added != null) {
                onAdded(added)
                _messages.tryEmit("Category '$added' added")
            }
        }
    }

    private val _selectedYearMonth = MutableStateFlow(DateUtils.currentYearMonth())
    val selectedYearMonth: StateFlow<String> = _selectedYearMonth.asStateFlow()

    private val _selectedEpochDay = MutableStateFlow(DateUtils.todayEpochDay())
    val selectedEpochDay: StateFlow<Long> = _selectedEpochDay.asStateFlow()

    private val _selectedYear = MutableStateFlow(DateUtils.currentYear())
    val selectedYear: StateFlow<Long> = _selectedYear.asStateFlow()

    private val _rangeStartEpochDay = MutableStateFlow(DateUtils.currentMonthStartEpochDay())
    val rangeStartEpochDay: StateFlow<Long> = _rangeStartEpochDay.asStateFlow()

    private val _rangeEndEpochDay = MutableStateFlow(DateUtils.todayEpochDay())
    val rangeEndEpochDay: StateFlow<Long> = _rangeEndEpochDay.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages = _messages.asSharedFlow()

    init {
        viewModelScope.launch {
            repository.asyncSyncErrors.collect { errMsg ->
                _messages.tryEmit(errMsg)
            }
        }
    }

    val sheetsConfig: StateFlow<SheetsSyncConfig> = sheetsRepo.configFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = SheetsSyncConfig()
        )

    val ledgerState: StateFlow<UiState<LedgerDataBundle>> = combine(
        repository.observeBanks(currentUserId),
        repository.observeTransactions(currentUserId),
        repository.observeMeals(currentUserId),
        repository.observeBajar(currentUserId),
        repository.observeTransfers(currentUserId),
    ) { banks, txs, meals, bajar, transfers ->
        val summaries = computeBankSummaries(banks, txs, bajar, transfers)
        val total = summaries.sumOf { it.currentBalance }
        LedgerDataBundle(
            banks = banks,
            transactions = txs,
            meals = meals,
            bajar = bajar,
            transfers = transfers,
            bankSummaries = summaries,
            totalBalanceAllBanks = total,
        )
    }
        .map<LedgerDataBundle, UiState<LedgerDataBundle>> { UiState.Success(it) }
        .flowOn(Dispatchers.Default)
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing ledger streams", rootError)
            emit(UiState.Error(rootError.message ?: "Failed to load ledger data"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    fun shiftMonth(delta: Int) {
        _selectedYearMonth.value = DateUtils.shiftYearMonth(_selectedYearMonth.value, delta)
    }

    fun setEpochDay(epochDay: Long) {
        _selectedEpochDay.value = epochDay
    }

    fun shiftYear(delta: Int) {
        _selectedYear.value = (_selectedYear.value + delta).coerceIn(1970L, 2200L)
    }

    fun setRangeStartEpochDay(epochDay: Long) {
        _rangeStartEpochDay.value = epochDay
        if (epochDay > _rangeEndEpochDay.value) {
            _rangeEndEpochDay.value = epochDay
        }
    }

    fun setRangeEndEpochDay(epochDay: Long) {
        _rangeEndEpochDay.value = epochDay
        if (epochDay < _rangeStartEpochDay.value) {
            _rangeStartEpochDay.value = epochDay
        }
    }

    fun setDateRange(startEpochDay: Long, endEpochDay: Long) {
        if (startEpochDay <= endEpochDay) {
            _rangeStartEpochDay.value = startEpochDay
            _rangeEndEpochDay.value = endEpochDay
        } else {
            _rangeStartEpochDay.value = endEpochDay
            _rangeEndEpochDay.value = startEpochDay
        }
    }

    // --- Banks ---

    fun addBank(
        name: String,
        accountType: BankAccountType,
        openingBalance: Double,
        accentColorKey: String,
        onDone: () -> Unit = {},
    ) = launchInstantAction("Bank added") {
        repository.addBank(name, accountType, openingBalance, accentColorKey).map { Unit }.also {
            if (it.isSuccess) onDone()
        }
    }

    fun updateBank(
        bankId: String,
        name: String,
        accountType: BankAccountType,
        openingBalance: Double,
        accentColorKey: String,
        onDone: () -> Unit = {},
    ) = launchInstantAction("Bank updated") {
        repository.updateBank(bankId, name, accountType, openingBalance, accentColorKey).also {
            if (it.isSuccess) onDone()
        }
    }

    fun deleteBank(bankId: String) = launchInstantAction("Bank deleted") {
        repository.deleteBank(bankId)
    }

    // --- Income & Expense ---

    fun addTransaction(
        type: TransactionType,
        amount: Double,
        category: String,
        bank: BankAccount?,
        note: String?,
        dateEpochDay: Long,
        onDone: () -> Unit = {},
    ) = launchInstantAction("${type.label} saved") {
        repository.addTransaction(
            type = type,
            amount = amount,
            category = category,
            bankId = bank?.id ?: LedgerConstants.NO_BANK_ID,
            bankName = bank?.name ?: LedgerConstants.NO_BANK_LABEL,
            note = note,
            dateEpochDay = dateEpochDay
        ).also {
            if (it.isSuccess) {
                triggerAutoSyncIfEnabled()
                onDone()
            }
        }
    }

    fun updateTransaction(
        transactionId: String,
        type: TransactionType,
        amount: Double,
        category: String,
        bank: BankAccount?,
        note: String?,
        dateEpochDay: Long,
        onDone: () -> Unit = {},
    ) = launchInstantAction("Entry updated") {
        repository.updateTransaction(
            transactionId = transactionId,
            type = type,
            amount = amount,
            category = category,
            bankId = bank?.id ?: LedgerConstants.NO_BANK_ID,
            bankName = bank?.name ?: LedgerConstants.NO_BANK_LABEL,
            note = note,
            dateEpochDay = dateEpochDay
        ).also {
            if (it.isSuccess) {
                triggerAutoSyncIfEnabled()
                onDone()
            }
        }
    }

    fun deleteTransaction(transactionId: String) = launchInstantAction("Entry deleted") {
        repository.deleteTransaction(transactionId).also {
            if (it.isSuccess) triggerAutoSyncIfEnabled()
        }
    }

    // --- Meals ---

    fun addMeal(
        dateEpochDay: Long,
        breakfast: Double,
        lunch: Double,
        dinner: Double,
        note: String?,
        onDone: () -> Unit = {},
    ) = launchInstantAction("Meal hishab saved") {
        repository.addMeal(dateEpochDay, breakfast, lunch, dinner, note).also {
            if (it.isSuccess) {
                triggerAutoSyncIfEnabled()
                onDone()
            }
        }
    }

    fun updateMeal(
        mealId: String,
        dateEpochDay: Long,
        breakfast: Double,
        lunch: Double,
        dinner: Double,
        note: String?,
        onDone: () -> Unit = {},
    ) = launchInstantAction("Meal updated") {
        repository.updateMeal(mealId, dateEpochDay, breakfast, lunch, dinner, note).also {
            if (it.isSuccess) {
                triggerAutoSyncIfEnabled()
                onDone()
            }
        }
    }

    fun deleteMeal(mealId: String) = launchInstantAction("Meal deleted") {
        repository.deleteMeal(mealId).also {
            if (it.isSuccess) triggerAutoSyncIfEnabled()
        }
    }

    // --- Bajar ---

    fun addBajar(
        itemTitle: String,
        amount: Double,
        bank: BankAccount?,
        quantityNote: String?,
        dateEpochDay: Long,
        onDone: () -> Unit = {},
    ) = launchInstantAction("Bajar expense saved") {
        repository.addBajar(
            itemTitle = itemTitle,
            amount = amount,
            bankId = bank?.id ?: LedgerConstants.NO_BANK_ID,
            bankName = bank?.name ?: LedgerConstants.NO_BANK_LABEL,
            quantityNote = quantityNote,
            dateEpochDay = dateEpochDay
        ).also {
            if (it.isSuccess) {
                triggerAutoSyncIfEnabled()
                onDone()
            }
        }
    }

    fun updateBajar(
        bajarId: String,
        itemTitle: String,
        amount: Double,
        bank: BankAccount?,
        quantityNote: String?,
        dateEpochDay: Long,
        onDone: () -> Unit = {},
    ) = launchInstantAction("Bajar updated") {
        repository.updateBajar(
            bajarId = bajarId,
            itemTitle = itemTitle,
            amount = amount,
            bankId = bank?.id ?: LedgerConstants.NO_BANK_ID,
            bankName = bank?.name ?: LedgerConstants.NO_BANK_LABEL,
            quantityNote = quantityNote,
            dateEpochDay = dateEpochDay
        ).also {
            if (it.isSuccess) {
                triggerAutoSyncIfEnabled()
                onDone()
            }
        }
    }

    fun deleteBajar(bajarId: String) = launchInstantAction("Bajar deleted") {
        repository.deleteBajar(bajarId).also {
            if (it.isSuccess) triggerAutoSyncIfEnabled()
        }
    }

    // --- Transfers ---

    fun addTransfer(
        fromBank: BankAccount?,
        toBank: BankAccount?,
        amount: Double,
        note: String?,
        dateEpochDay: Long,
        onDone: () -> Unit = {},
    ) = launchInstantAction("Transfer saved") {
        require(fromBank != null && toBank != null) { "Select source and destination accounts." }
        require(fromBank.id != toBank.id) { "Source and destination accounts must be different." }
        repository.addTransfer(
            fromBankId = fromBank.id,
            fromBankName = fromBank.name,
            toBankId = toBank.id,
            toBankName = toBank.name,
            amount = amount,
            note = note,
            dateEpochDay = dateEpochDay
        ).also {
            if (it.isSuccess) {
                triggerAutoSyncIfEnabled()
                onDone()
            }
        }
    }

    fun updateTransfer(
        transferId: String,
        fromBank: BankAccount?,
        toBank: BankAccount?,
        amount: Double,
        note: String?,
        dateEpochDay: Long,
        onDone: () -> Unit = {},
    ) = launchInstantAction("Transfer updated") {
        require(fromBank != null && toBank != null) { "Select source and destination accounts." }
        require(fromBank.id != toBank.id) { "Source and destination accounts must be different." }
        repository.updateTransfer(
            transferId = transferId,
            fromBankId = fromBank.id,
            fromBankName = fromBank.name,
            toBankId = toBank.id,
            toBankName = toBank.name,
            amount = amount,
            note = note,
            dateEpochDay = dateEpochDay
        ).also {
            if (it.isSuccess) {
                triggerAutoSyncIfEnabled()
                onDone()
            }
        }
    }

    fun deleteTransfer(transferId: String) = launchInstantAction("Transfer deleted") {
        repository.deleteTransfer(transferId).also {
            if (it.isSuccess) triggerAutoSyncIfEnabled()
        }
    }

    // --- Google Sheets Optional Sync & Restore ---

    fun saveSheetsConfig(url: String, autoSync: Boolean) {
        viewModelScope.launch {
            sheetsRepo.saveConfig(url, autoSync)
            _messages.tryEmit("Google Sheets settings saved")
        }
    }

    fun backupToGoogleSheets(urlOverride: String? = null) {
        val bundle = (ledgerState.value as? UiState.Success)?.data ?: return
        val url = (urlOverride ?: sheetsConfig.value.webAppUrl).trim()
        if (url.isBlank()) {
            _messages.tryEmit("Enter a Google Apps Script Web App URL first.")
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val result = sheetsRepo.backupToSheet(
                webAppUrl = url,
                banks = bundle.banks,
                transactions = bundle.transactions,
                meals = bundle.meals,
                bajar = bundle.bajar,
                transfers = bundle.transfers
            )
            _isBusy.value = false
            result.fold(
                onSuccess = { msg -> _messages.tryEmit(msg) },
                onFailure = { err -> _messages.tryEmit(err.message ?: "Google Sheets backup failed") }
            )
        }
    }

    fun restoreFromGoogleSheets(urlOverride: String? = null) {
        val url = (urlOverride ?: sheetsConfig.value.webAppUrl).trim()
        if (url.isBlank()) {
            _messages.tryEmit("Enter a Google Apps Script Web App URL first.")
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val fetchRes = sheetsRepo.restoreFromSheet(url)
            fetchRes.fold(
                onSuccess = { payload ->
                    val saveRes = repository.restoreFromBackup(
                        banks = payload.banks,
                        transactions = payload.transactions,
                        meals = payload.meals,
                        bajar = payload.bajar,
                        transfers = payload.transfers
                    )
                    _isBusy.value = false
                    saveRes.fold(
                        onSuccess = { count ->
                            _messages.tryEmit("Restored $count items from Google Sheets.")
                        },
                        onFailure = { err ->
                            _messages.tryEmit(err.message ?: "Failed to save restored items")
                        }
                    )
                },
                onFailure = { err ->
                    _isBusy.value = false
                    _messages.tryEmit(err.message ?: "Could not restore from Google Sheets")
                }
            )
        }
    }

    private fun triggerAutoSyncIfEnabled() {
        val cfg = sheetsConfig.value
        if (!cfg.autoSyncEnabled || cfg.webAppUrl.isBlank()) return
        val bundle = (ledgerState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            sheetsRepo.backupToSheet(
                webAppUrl = cfg.webAppUrl,
                banks = bundle.banks,
                transactions = bundle.transactions,
                meals = bundle.meals,
                bajar = bundle.bajar,
                transfers = bundle.transfers
            )
        }
    }

    private fun launchInstantAction(successMsg: String, block: suspend () -> Result<Unit>) {
        viewModelScope.launch {
            val res = block()
            res.fold(
                onSuccess = { _messages.tryEmit(successMsg) },
                onFailure = { err -> _messages.tryEmit(err.message ?: "Operation failed") }
            )
        }
    }

    private companion object {
        const val TAG = "LedgerVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
