package com.example.viewmodel

import android.util.Log
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AccountMigrationPayload
import com.example.data.AccountMigrationRepository
import com.example.data.CategoryRepository
import com.example.data.GoogleSheetsSyncRepository
import com.example.data.LedgerRepository
import com.example.data.SheetsSyncConfig
import com.example.ui.components.MigrationProgressState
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
import com.example.model.epochMillisFast
import com.example.util.DateUtils
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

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

internal data class OptimisticLedgerPatch(
    val addedBanks: List<BankAccount> = emptyList(),
    val updatedBanks: Map<String, BankAccount> = emptyMap(),
    val deletedBankIds: Set<String> = emptySet(),
    val addedTxs: List<FinanceTransaction> = emptyList(),
    val updatedTxs: Map<String, FinanceTransaction> = emptyMap(),
    val deletedTxIds: Set<String> = emptySet(),
    val addedMeals: List<MealLog> = emptyList(),
    val updatedMeals: Map<String, MealLog> = emptyMap(),
    val deletedMealIds: Set<String> = emptySet(),
    val addedBajar: List<BajarLog> = emptyList(),
    val updatedBajar: Map<String, BajarLog> = emptyMap(),
    val deletedBajarIds: Set<String> = emptySet(),
    val addedTransfers: List<TransferLog> = emptyList(),
    val updatedTransfers: Map<String, TransferLog> = emptyMap(),
    val deletedTransferIds: Set<String> = emptySet(),
) {
    val isEmpty: Boolean
        get() = addedBanks.isEmpty() && updatedBanks.isEmpty() && deletedBankIds.isEmpty() &&
            addedTxs.isEmpty() && updatedTxs.isEmpty() && deletedTxIds.isEmpty() &&
            addedMeals.isEmpty() && updatedMeals.isEmpty() && deletedMealIds.isEmpty() &&
            addedBajar.isEmpty() && updatedBajar.isEmpty() && deletedBajarIds.isEmpty() &&
            addedTransfers.isEmpty() && updatedTransfers.isEmpty() && deletedTransferIds.isEmpty()
}

internal fun pruneSatisfiedOptimisticAdditions(
    remote: LedgerDataBundle,
    patch: OptimisticLedgerPatch,
): OptimisticLedgerPatch {
    if (patch.isEmpty) return patch
    val nextAddedBanks = if (patch.addedBanks.isEmpty()) {
        patch.addedBanks
    } else {
        patch.addedBanks.filter { added -> remote.banks.none { it.id == added.id } }
    }
    val nextAddedTxs = if (patch.addedTxs.isEmpty()) {
        patch.addedTxs
    } else {
        patch.addedTxs.filter { added -> remote.transactions.none { it.id == added.id } }
    }
    val nextAddedMeals = if (patch.addedMeals.isEmpty()) {
        patch.addedMeals
    } else {
        patch.addedMeals.filter { added -> remote.meals.none { it.id == added.id } }
    }
    val nextAddedBajar = if (patch.addedBajar.isEmpty()) {
        patch.addedBajar
    } else {
        patch.addedBajar.filter { added -> remote.bajar.none { it.id == added.id } }
    }
    val nextAddedTransfers = if (patch.addedTransfers.isEmpty()) {
        patch.addedTransfers
    } else {
        patch.addedTransfers.filter { added -> remote.transfers.none { it.id == added.id } }
    }
    if (nextAddedBanks.size == patch.addedBanks.size &&
        nextAddedTxs.size == patch.addedTxs.size &&
        nextAddedMeals.size == patch.addedMeals.size &&
        nextAddedBajar.size == patch.addedBajar.size &&
        nextAddedTransfers.size == patch.addedTransfers.size
    ) {
        return patch
    }
    return patch.copy(
        addedBanks = nextAddedBanks,
        addedTxs = nextAddedTxs,
        addedMeals = nextAddedMeals,
        addedBajar = nextAddedBajar,
        addedTransfers = nextAddedTransfers
    )
}

internal fun applyOptimisticLedgerPatch(
    base: LedgerDataBundle,
    patch: OptimisticLedgerPatch,
): LedgerDataBundle {
    if (patch.isEmpty) return base

    val banks = if (patch.addedBanks.isEmpty() && patch.updatedBanks.isEmpty() && patch.deletedBankIds.isEmpty()) {
        base.banks
    } else if (patch.updatedBanks.isEmpty() && patch.deletedBankIds.isEmpty() &&
        patch.addedBanks.all { added -> base.banks.any { it.id == added.id } }
    ) {
        base.banks
    } else {
        val remoteIds = HashSet<String>(base.banks.size * 2)
        val merged = ArrayList<BankAccount>(base.banks.size + patch.addedBanks.size)
        for (b in base.banks) {
            remoteIds.add(b.id)
            if (b.id !in patch.deletedBankIds) {
                merged.add(patch.updatedBanks[b.id] ?: b)
            }
        }
        for (added in patch.addedBanks) {
            if (added.id !in remoteIds && added.id !in patch.deletedBankIds) {
                merged.add(patch.updatedBanks[added.id] ?: added)
            }
        }
        merged.sortBy { it.name.lowercase() }
        merged
    }

    val txs = if (patch.addedTxs.isEmpty() && patch.updatedTxs.isEmpty() && patch.deletedTxIds.isEmpty()) {
        base.transactions
    } else if (patch.updatedTxs.isEmpty() && patch.deletedTxIds.isEmpty() &&
        patch.addedTxs.all { added -> base.transactions.any { it.id == added.id } }
    ) {
        base.transactions
    } else {
        val remoteIds = HashSet<String>(base.transactions.size * 2)
        val merged = ArrayList<FinanceTransaction>(base.transactions.size + patch.addedTxs.size)
        for (tx in base.transactions) {
            remoteIds.add(tx.id)
            if (tx.id !in patch.deletedTxIds) {
                merged.add(patch.updatedTxs[tx.id] ?: tx)
            }
        }
        for (added in patch.addedTxs) {
            if (added.id !in remoteIds && added.id !in patch.deletedTxIds) {
                merged.add(patch.updatedTxs[added.id] ?: added)
            }
        }
        merged.sortWith(
            compareByDescending<FinanceTransaction> { it.dateEpochDay }
                .thenByDescending { it.createdAt.epochMillisFast }
                .thenByDescending { it.id }
        )
        merged
    }

    val meals = if (patch.addedMeals.isEmpty() && patch.updatedMeals.isEmpty() && patch.deletedMealIds.isEmpty()) {
        base.meals
    } else if (patch.updatedMeals.isEmpty() && patch.deletedMealIds.isEmpty() &&
        patch.addedMeals.all { added -> base.meals.any { it.id == added.id } }
    ) {
        base.meals
    } else {
        val remoteIds = HashSet<String>(base.meals.size * 2)
        val merged = ArrayList<MealLog>(base.meals.size + patch.addedMeals.size)
        for (m in base.meals) {
            remoteIds.add(m.id)
            if (m.id !in patch.deletedMealIds) {
                merged.add(patch.updatedMeals[m.id] ?: m)
            }
        }
        for (added in patch.addedMeals) {
            if (added.id !in remoteIds && added.id !in patch.deletedMealIds) {
                merged.add(patch.updatedMeals[added.id] ?: added)
            }
        }
        merged.sortWith(
            compareByDescending<MealLog> { it.dateEpochDay }
                .thenByDescending { it.createdAt.epochMillisFast }
                .thenByDescending { it.id }
        )
        merged
    }

    val bajar = if (patch.addedBajar.isEmpty() && patch.updatedBajar.isEmpty() && patch.deletedBajarIds.isEmpty()) {
        base.bajar
    } else if (patch.updatedBajar.isEmpty() && patch.deletedBajarIds.isEmpty() &&
        patch.addedBajar.all { added -> base.bajar.any { it.id == added.id } }
    ) {
        base.bajar
    } else {
        val remoteIds = HashSet<String>(base.bajar.size * 2)
        val merged = ArrayList<BajarLog>(base.bajar.size + patch.addedBajar.size)
        for (b in base.bajar) {
            remoteIds.add(b.id)
            if (b.id !in patch.deletedBajarIds) {
                merged.add(patch.updatedBajar[b.id] ?: b)
            }
        }
        for (added in patch.addedBajar) {
            if (added.id !in remoteIds && added.id !in patch.deletedBajarIds) {
                merged.add(patch.updatedBajar[added.id] ?: added)
            }
        }
        merged.sortWith(
            compareByDescending<BajarLog> { it.dateEpochDay }
                .thenByDescending { it.createdAt.epochMillisFast }
                .thenByDescending { it.id }
        )
        merged
    }

    val transfers = if (patch.addedTransfers.isEmpty() && patch.updatedTransfers.isEmpty() && patch.deletedTransferIds.isEmpty()) {
        base.transfers
    } else if (patch.updatedTransfers.isEmpty() && patch.deletedTransferIds.isEmpty() &&
        patch.addedTransfers.all { added -> base.transfers.any { it.id == added.id } }
    ) {
        base.transfers
    } else {
        val remoteIds = HashSet<String>(base.transfers.size * 2)
        val merged = ArrayList<TransferLog>(base.transfers.size + patch.addedTransfers.size)
        for (tr in base.transfers) {
            remoteIds.add(tr.id)
            if (tr.id !in patch.deletedTransferIds) {
                merged.add(patch.updatedTransfers[tr.id] ?: tr)
            }
        }
        for (added in patch.addedTransfers) {
            if (added.id !in remoteIds && added.id !in patch.deletedTransferIds) {
                merged.add(patch.updatedTransfers[added.id] ?: added)
            }
        }
        merged.sortWith(
            compareByDescending<TransferLog> { it.dateEpochDay }
                .thenByDescending { it.createdAt.epochMillisFast }
                .thenByDescending { it.id }
        )
        merged
    }

    val summaryAffected = banks !== base.banks || txs !== base.transactions || bajar !== base.bajar || transfers !== base.transfers
    if (!summaryAffected && meals === base.meals) {
        return base
    }
    val summaries = if (summaryAffected) {
        computeBankSummaries(banks, txs, bajar, transfers)
    } else {
        base.bankSummaries
    }
    val totalBalance = if (summaryAffected) {
        summaries.sumOf { it.currentBalance }
    } else {
        base.totalBalanceAllBanks
    }
    return LedgerDataBundle(
        banks = banks,
        transactions = txs,
        meals = meals,
        bajar = bajar,
        transfers = transfers,
        bankSummaries = summaries,
        totalBalanceAllBanks = totalBalance,
    )
}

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
        if (TransactionType.isIncomeRaw(tx.type)) {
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
    private val migrationRepo: AccountMigrationRepository? = null,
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

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private val _migrationProgress = MutableStateFlow(MigrationProgressState())
    val migrationProgress: StateFlow<MigrationProgressState> = _migrationProgress.asStateFlow()

    private val _optimisticPatch = MutableStateFlow(OptimisticLedgerPatch())
    private val _remoteBundle = MutableStateFlow<LedgerDataBundle?>(null)
    private val _ledgerState = MutableStateFlow<UiState<LedgerDataBundle>>(UiState.Loading)
    val ledgerState: StateFlow<UiState<LedgerDataBundle>> = _ledgerState.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages = _messages.asSharedFlow()

    private var autoSyncJob: Job? = null

    private val firestoreBundleFlow: Flow<LedgerDataBundle> = combine(
        repository.observeBanks(currentUserId),
        repository.observeTransactions(currentUserId),
        repository.observeMeals(currentUserId),
        repository.observeBajar(currentUserId),
        repository.observeTransfers(currentUserId),
    ) { banks, txs, meals, bajar, transfers ->
        val summaries = computeBankSummaries(banks, txs, bajar, transfers)
        LedgerDataBundle(
            banks = banks,
            transactions = txs,
            meals = meals,
            bajar = bajar,
            transfers = transfers,
            bankSummaries = summaries,
            totalBalanceAllBanks = summaries.sumOf { it.currentBalance },
        )
    }.flowOn(Dispatchers.Default)

    init {
        viewModelScope.launch {
            repository.asyncSyncErrors.collect { errMsg ->
                _messages.tryEmit(errMsg)
            }
        }
        viewModelScope.launch {
            firestoreBundleFlow
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val rootError = firestoreError ?: error
                    Log.w(TAG, "Error observing ledger streams", rootError)
                    _ledgerState.value = UiState.Error(rootError.message ?: "Failed to load ledger data")
                }
                .collect { remoteBundle ->
                    _remoteBundle.value = remoteBundle
                    val prunedPatch = pruneSatisfiedOptimisticAdditions(remoteBundle, _optimisticPatch.value)
                    if (prunedPatch != _optimisticPatch.value) {
                        _optimisticPatch.value = prunedPatch
                    }
                    val nextBundle = applyOptimisticLedgerPatch(remoteBundle, prunedPatch)
                    if (nextBundle != currentBundleOrNull()) {
                        _ledgerState.value = UiState.Success(nextBundle)
                    }
                }
        }
    }

    val sheetsConfig: StateFlow<SheetsSyncConfig> = sheetsRepo.configFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = SheetsSyncConfig()
        )

    fun refreshLedger() {
        if (_isRefreshing.value) return
        viewModelScope.launch {
            _isRefreshing.value = true
            val res = repository.syncFromServer(currentUserId)
            delay(280)
            _isRefreshing.value = false
            res.fold(
                onSuccess = {
                    updateOptimistic { OptimisticLedgerPatch() }
                    _messages.tryEmit("Synced & up to date")
                },
                onFailure = {
                    _messages.tryEmit("Showing latest saved data")
                }
            )
        }
    }

    private inline fun updateOptimistic(transform: (OptimisticLedgerPatch) -> OptimisticLedgerPatch) {
        val prevPatch = _optimisticPatch.value
        val nextPatch = transform(prevPatch)
        if (nextPatch == prevPatch) return
        _optimisticPatch.value = nextPatch
        val remote = _remoteBundle.value
        if (remote != null) {
            val nextBundle = applyOptimisticLedgerPatch(remote, nextPatch)
            if (nextBundle != currentBundleOrNull()) {
                _ledgerState.value = UiState.Success(nextBundle)
            }
        }
    }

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

    private fun currentBundleOrNull(): LedgerDataBundle? =
        (ledgerState.value as? UiState.Success)?.data

    private fun newOptimisticId(): String = UUID.randomUUID().toString()

    private fun schedulePatchCleanup(cleanupBlock: (OptimisticLedgerPatch) -> OptimisticLedgerPatch) {
        viewModelScope.launch {
            delay(OPTIMISTIC_TTL_MILLIS)
            updateOptimistic(cleanupBlock)
        }
    }

    // --- Banks ---

    fun addBank(
        name: String,
        accountType: BankAccountType,
        openingBalance: Double,
        accentColorKey: String,
        onDone: () -> Unit = {},
    ) {
        val cleanName = name.trim()
        val safeColor = if (accentColorKey in LedgerRepository.ALLOWED_COLORS) accentColorKey else "EMERALD"
        val docId = newOptimisticId()
        val now = Timestamp.now()
        val optimisticBank = BankAccount(
            id = docId,
            userId = currentUserId,
            name = cleanName,
            accountType = accountType.name,
            openingBalance = openingBalance,
            accentColorKey = safeColor,
            createdAt = now,
            updatedAt = now
        )
        updateOptimistic { it.copy(addedBanks = it.addedBanks + optimisticBank) }
        onDone()

        viewModelScope.launch {
            val res = repository.addBank(name, accountType, openingBalance, accentColorKey, presetId = docId)
            res.fold(
                onSuccess = {
                    _messages.tryEmit("Bank added")
                    schedulePatchCleanup { p -> p.copy(addedBanks = p.addedBanks.filterNot { b -> b.id == docId }) }
                },
                onFailure = { err ->
                    updateOptimistic { p -> p.copy(addedBanks = p.addedBanks.filterNot { b -> b.id == docId }) }
                    _messages.tryEmit(err.message ?: "Operation failed")
                }
            )
        }
    }

    fun updateBank(
        bankId: String,
        name: String,
        accountType: BankAccountType,
        openingBalance: Double,
        accentColorKey: String,
        onDone: () -> Unit = {},
    ) {
        val existing = currentBundleOrNull()?.banks?.firstOrNull { it.id == bankId }
        val cleanName = name.trim()
        val safeColor = if (accentColorKey in LedgerRepository.ALLOWED_COLORS) accentColorKey else "EMERALD"
        val patched = (existing ?: BankAccount(id = bankId, userId = currentUserId)).copy(
            name = cleanName,
            accountType = accountType.name,
            openingBalance = openingBalance,
            accentColorKey = safeColor,
            updatedAt = Timestamp.now()
        )
        updateOptimistic { it.copy(updatedBanks = it.updatedBanks + (bankId to patched)) }
        onDone()

        viewModelScope.launch {
            val res = repository.updateBank(bankId, name, accountType, openingBalance, accentColorKey)
            res.fold(
                onSuccess = {
                    _messages.tryEmit("Bank updated")
                    schedulePatchCleanup { p -> p.copy(updatedBanks = p.updatedBanks - bankId) }
                },
                onFailure = { err ->
                    updateOptimistic { p -> p.copy(updatedBanks = p.updatedBanks - bankId) }
                    _messages.tryEmit(err.message ?: "Operation failed")
                }
            )
        }
    }

    fun deleteBank(bankId: String) {
        updateOptimistic { it.copy(deletedBankIds = it.deletedBankIds + bankId) }
        viewModelScope.launch {
            val res = repository.deleteBank(bankId)
            res.fold(
                onSuccess = {
                    _messages.tryEmit("Bank deleted")
                    schedulePatchCleanup { p -> p.copy(deletedBankIds = p.deletedBankIds - bankId) }
                },
                onFailure = { err ->
                    updateOptimistic { p -> p.copy(deletedBankIds = p.deletedBankIds - bankId) }
                    _messages.tryEmit(err.message ?: "Operation failed")
                }
            )
        }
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
    ) {
        val cleanCat = category.trim().ifEmpty { "General" }.take(50)
        val safeBankId = bank?.id?.trim()?.ifEmpty { LedgerConstants.NO_BANK_ID }?.take(128) ?: LedgerConstants.NO_BANK_ID
        val cleanBankName = if (safeBankId == LedgerConstants.NO_BANK_ID) {
            LedgerConstants.NO_BANK_LABEL
        } else {
            bank?.name?.trim()?.ifEmpty { "Account" }?.take(60) ?: LedgerConstants.NO_BANK_LABEL
        }
        val cleanNote = note?.trim()?.take(240)?.takeIf { it.isNotEmpty() }
        val docId = newOptimisticId()
        val now = Timestamp.now()
        val optimisticTx = FinanceTransaction(
            id = docId,
            userId = currentUserId,
            type = type.name,
            amount = amount,
            category = cleanCat,
            bankId = safeBankId,
            bankName = cleanBankName,
            note = cleanNote,
            dateEpochDay = dateEpochDay,
            yearMonth = DateUtils.epochDayToYearMonth(dateEpochDay),
            year = DateUtils.epochDayToYear(dateEpochDay),
            createdAt = now,
            updatedAt = now
        )
        updateOptimistic { it.copy(addedTxs = it.addedTxs + optimisticTx) }
        onDone()

        viewModelScope.launch {
            val res = repository.addTransaction(
                type = type,
                amount = amount,
                category = category,
                bankId = safeBankId,
                bankName = cleanBankName,
                note = note,
                dateEpochDay = dateEpochDay,
                presetId = docId
            )
            res.fold(
                onSuccess = {
                    triggerAutoSyncIfEnabled()
                    _messages.tryEmit("${type.label} saved")
                    schedulePatchCleanup { p -> p.copy(addedTxs = p.addedTxs.filterNot { tx -> tx.id == docId }) }
                },
                onFailure = { err ->
                    updateOptimistic { p -> p.copy(addedTxs = p.addedTxs.filterNot { tx -> tx.id == docId }) }
                    _messages.tryEmit(err.message ?: "Operation failed")
                }
            )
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
    ) {
        val existing = currentBundleOrNull()?.transactions?.firstOrNull { it.id == transactionId }
        val cleanCat = category.trim().ifEmpty { "General" }.take(50)
        val safeBankId = bank?.id?.trim()?.ifEmpty { LedgerConstants.NO_BANK_ID }?.take(128) ?: LedgerConstants.NO_BANK_ID
        val cleanBankName = if (safeBankId == LedgerConstants.NO_BANK_ID) {
            LedgerConstants.NO_BANK_LABEL
        } else {
            bank?.name?.trim()?.ifEmpty { "Account" }?.take(60) ?: LedgerConstants.NO_BANK_LABEL
        }
        val cleanNote = (note ?: "").trim().take(240).takeIf { it.isNotEmpty() }
        val patched = (existing ?: FinanceTransaction(id = transactionId, userId = currentUserId, createdAt = Timestamp.now())).copy(
            type = type.name,
            amount = amount,
            category = cleanCat,
            bankId = safeBankId,
            bankName = cleanBankName,
            note = cleanNote,
            dateEpochDay = dateEpochDay,
            yearMonth = DateUtils.epochDayToYearMonth(dateEpochDay),
            year = DateUtils.epochDayToYear(dateEpochDay),
            updatedAt = Timestamp.now()
        )
        updateOptimistic { it.copy(updatedTxs = it.updatedTxs + (transactionId to patched)) }
        onDone()

        viewModelScope.launch {
            val res = repository.updateTransaction(
                transactionId = transactionId,
                type = type,
                amount = amount,
                category = category,
                bankId = safeBankId,
                bankName = cleanBankName,
                note = note,
                dateEpochDay = dateEpochDay
            )
            res.fold(
                onSuccess = {
                    triggerAutoSyncIfEnabled()
                    _messages.tryEmit("Entry updated")
                    schedulePatchCleanup { p -> p.copy(updatedTxs = p.updatedTxs - transactionId) }
                },
                onFailure = { err ->
                    updateOptimistic { p -> p.copy(updatedTxs = p.updatedTxs - transactionId) }
                    _messages.tryEmit(err.message ?: "Operation failed")
                }
            )
        }
    }

    fun deleteTransaction(transactionId: String) {
        updateOptimistic { it.copy(deletedTxIds = it.deletedTxIds + transactionId) }
        viewModelScope.launch {
            val res = repository.deleteTransaction(transactionId)
            res.fold(
                onSuccess = {
                    triggerAutoSyncIfEnabled()
                    _messages.tryEmit("Entry deleted")
                    schedulePatchCleanup { p -> p.copy(deletedTxIds = p.deletedTxIds - transactionId) }
                },
                onFailure = { err ->
                    updateOptimistic { p -> p.copy(deletedTxIds = p.deletedTxIds - transactionId) }
                    _messages.tryEmit(err.message ?: "Operation failed")
                }
            )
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
    ) {
        val docId = newOptimisticId()
        val total = breakfast + lunch + dinner
        val cleanNote = note?.trim()?.take(200)?.takeIf { it.isNotEmpty() }
        val now = Timestamp.now()
        val optimisticMeal = MealLog(
            id = docId,
            userId = currentUserId,
            dateEpochDay = dateEpochDay,
            yearMonth = DateUtils.epochDayToYearMonth(dateEpochDay),
            year = DateUtils.epochDayToYear(dateEpochDay),
            breakfastCount = breakfast,
            lunchCount = lunch,
            dinnerCount = dinner,
            totalMeals = total,
            note = cleanNote,
            createdAt = now,
            updatedAt = now
        )
        updateOptimistic { it.copy(addedMeals = it.addedMeals + optimisticMeal) }
        onDone()

        viewModelScope.launch {
            val res = repository.addMeal(dateEpochDay, breakfast, lunch, dinner, note, presetId = docId)
            res.fold(
                onSuccess = {
                    triggerAutoSyncIfEnabled()
                    _messages.tryEmit("Meal hishab saved")
                    schedulePatchCleanup { p -> p.copy(addedMeals = p.addedMeals.filterNot { m -> m.id == docId }) }
                },
                onFailure = { err ->
                    updateOptimistic { p -> p.copy(addedMeals = p.addedMeals.filterNot { m -> m.id == docId }) }
                    _messages.tryEmit(err.message ?: "Operation failed")
                }
            )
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
    ) {
        val existing = currentBundleOrNull()?.meals?.firstOrNull { it.id == mealId }
        val cleanNote = (note ?: "").trim().take(200).takeIf { it.isNotEmpty() }
        val patched = (existing ?: MealLog(id = mealId, userId = currentUserId, createdAt = Timestamp.now())).copy(
            dateEpochDay = dateEpochDay,
            yearMonth = DateUtils.epochDayToYearMonth(dateEpochDay),
            year = DateUtils.epochDayToYear(dateEpochDay),
            breakfastCount = breakfast,
            lunchCount = lunch,
            dinnerCount = dinner,
            totalMeals = breakfast + lunch + dinner,
            note = cleanNote,
            updatedAt = Timestamp.now()
        )
        updateOptimistic { it.copy(updatedMeals = it.updatedMeals + (mealId to patched)) }
        onDone()

        viewModelScope.launch {
            val res = repository.updateMeal(mealId, dateEpochDay, breakfast, lunch, dinner, note)
            res.fold(
                onSuccess = {
                    triggerAutoSyncIfEnabled()
                    _messages.tryEmit("Meal updated")
                    schedulePatchCleanup { p -> p.copy(updatedMeals = p.updatedMeals - mealId) }
                },
                onFailure = { err ->
                    updateOptimistic { p -> p.copy(updatedMeals = p.updatedMeals - mealId) }
                    _messages.tryEmit(err.message ?: "Operation failed")
                }
            )
        }
    }

    fun deleteMeal(mealId: String) {
        updateOptimistic { it.copy(deletedMealIds = it.deletedMealIds + mealId) }
        viewModelScope.launch {
            val res = repository.deleteMeal(mealId)
            res.fold(
                onSuccess = {
                    triggerAutoSyncIfEnabled()
                    _messages.tryEmit("Meal deleted")
                    schedulePatchCleanup { p -> p.copy(deletedMealIds = p.deletedMealIds - mealId) }
                },
                onFailure = { err ->
                    updateOptimistic { p -> p.copy(deletedMealIds = p.deletedMealIds - mealId) }
                    _messages.tryEmit(err.message ?: "Operation failed")
                }
            )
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
    ) {
        val cleanTitle = itemTitle.trim()
        val safeBankId = bank?.id?.trim()?.ifEmpty { LedgerConstants.NO_BANK_ID }?.take(128) ?: LedgerConstants.NO_BANK_ID
        val cleanBankName = if (safeBankId == LedgerConstants.NO_BANK_ID) {
            LedgerConstants.NO_BANK_LABEL
        } else {
            bank?.name?.trim()?.ifEmpty { "Account" }?.take(60) ?: LedgerConstants.NO_BANK_LABEL
        }
        val cleanQty = quantityNote?.trim()?.take(80)?.takeIf { it.isNotEmpty() }
        val docId = newOptimisticId()
        val now = Timestamp.now()
        val optimisticBajar = BajarLog(
            id = docId,
            userId = currentUserId,
            itemTitle = cleanTitle,
            amount = amount,
            bankId = safeBankId,
            bankName = cleanBankName,
            quantityNote = cleanQty,
            dateEpochDay = dateEpochDay,
            yearMonth = DateUtils.epochDayToYearMonth(dateEpochDay),
            year = DateUtils.epochDayToYear(dateEpochDay),
            createdAt = now,
            updatedAt = now
        )
        updateOptimistic { it.copy(addedBajar = it.addedBajar + optimisticBajar) }
        onDone()

        viewModelScope.launch {
            val res = repository.addBajar(
                itemTitle = itemTitle,
                amount = amount,
                bankId = safeBankId,
                bankName = cleanBankName,
                quantityNote = quantityNote,
                dateEpochDay = dateEpochDay,
                presetId = docId
            )
            res.fold(
                onSuccess = {
                    triggerAutoSyncIfEnabled()
                    _messages.tryEmit("Bajar expense saved")
                    schedulePatchCleanup { p -> p.copy(addedBajar = p.addedBajar.filterNot { b -> b.id == docId }) }
                },
                onFailure = { err ->
                    updateOptimistic { p -> p.copy(addedBajar = p.addedBajar.filterNot { b -> b.id == docId }) }
                    _messages.tryEmit(err.message ?: "Operation failed")
                }
            )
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
    ) {
        val existing = currentBundleOrNull()?.bajar?.firstOrNull { it.id == bajarId }
        val cleanTitle = itemTitle.trim()
        val safeBankId = bank?.id?.trim()?.ifEmpty { LedgerConstants.NO_BANK_ID }?.take(128) ?: LedgerConstants.NO_BANK_ID
        val cleanBankName = if (safeBankId == LedgerConstants.NO_BANK_ID) {
            LedgerConstants.NO_BANK_LABEL
        } else {
            bank?.name?.trim()?.ifEmpty { "Account" }?.take(60) ?: LedgerConstants.NO_BANK_LABEL
        }
        val cleanQty = (quantityNote ?: "").trim().take(80).takeIf { it.isNotEmpty() }
        val patched = (existing ?: BajarLog(id = bajarId, userId = currentUserId, createdAt = Timestamp.now())).copy(
            itemTitle = cleanTitle,
            amount = amount,
            bankId = safeBankId,
            bankName = cleanBankName,
            quantityNote = cleanQty,
            dateEpochDay = dateEpochDay,
            yearMonth = DateUtils.epochDayToYearMonth(dateEpochDay),
            year = DateUtils.epochDayToYear(dateEpochDay),
            updatedAt = Timestamp.now()
        )
        updateOptimistic { it.copy(updatedBajar = it.updatedBajar + (bajarId to patched)) }
        onDone()

        viewModelScope.launch {
            val res = repository.updateBajar(
                bajarId = bajarId,
                itemTitle = itemTitle,
                amount = amount,
                bankId = safeBankId,
                bankName = cleanBankName,
                quantityNote = quantityNote,
                dateEpochDay = dateEpochDay
            )
            res.fold(
                onSuccess = {
                    triggerAutoSyncIfEnabled()
                    _messages.tryEmit("Bajar updated")
                    schedulePatchCleanup { p -> p.copy(updatedBajar = p.updatedBajar - bajarId) }
                },
                onFailure = { err ->
                    updateOptimistic { p -> p.copy(updatedBajar = p.updatedBajar - bajarId) }
                    _messages.tryEmit(err.message ?: "Operation failed")
                }
            )
        }
    }

    fun deleteBajar(bajarId: String) {
        updateOptimistic { it.copy(deletedBajarIds = it.deletedBajarIds + bajarId) }
        viewModelScope.launch {
            val res = repository.deleteBajar(bajarId)
            res.fold(
                onSuccess = {
                    triggerAutoSyncIfEnabled()
                    _messages.tryEmit("Bajar deleted")
                    schedulePatchCleanup { p -> p.copy(deletedBajarIds = p.deletedBajarIds - bajarId) }
                },
                onFailure = { err ->
                    updateOptimistic { p -> p.copy(deletedBajarIds = p.deletedBajarIds - bajarId) }
                    _messages.tryEmit(err.message ?: "Operation failed")
                }
            )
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
    ) {
        if (fromBank == null || toBank == null) {
            _messages.tryEmit("Select source and destination accounts.")
            return
        }
        if (fromBank.id == toBank.id) {
            _messages.tryEmit("Source and destination accounts must be different.")
            return
        }
        val cleanNote = note?.trim()?.take(240)?.takeIf { it.isNotEmpty() }
        val docId = newOptimisticId()
        val now = Timestamp.now()
        val optimisticTransfer = TransferLog(
            id = docId,
            userId = currentUserId,
            fromBankId = fromBank.id,
            fromBankName = fromBank.name.trim().ifEmpty { "Source" }.take(60),
            toBankId = toBank.id,
            toBankName = toBank.name.trim().ifEmpty { "Destination" }.take(60),
            amount = amount,
            note = cleanNote,
            dateEpochDay = dateEpochDay,
            yearMonth = DateUtils.epochDayToYearMonth(dateEpochDay),
            year = DateUtils.epochDayToYear(dateEpochDay),
            createdAt = now,
            updatedAt = now
        )
        updateOptimistic { it.copy(addedTransfers = it.addedTransfers + optimisticTransfer) }
        onDone()

        viewModelScope.launch {
            val res = repository.addTransfer(
                fromBankId = fromBank.id,
                fromBankName = fromBank.name,
                toBankId = toBank.id,
                toBankName = toBank.name,
                amount = amount,
                note = note,
                dateEpochDay = dateEpochDay,
                presetId = docId
            )
            res.fold(
                onSuccess = {
                    triggerAutoSyncIfEnabled()
                    _messages.tryEmit("Transfer saved")
                    schedulePatchCleanup { p -> p.copy(addedTransfers = p.addedTransfers.filterNot { tr -> tr.id == docId }) }
                },
                onFailure = { err ->
                    updateOptimistic { p -> p.copy(addedTransfers = p.addedTransfers.filterNot { tr -> tr.id == docId }) }
                    _messages.tryEmit(err.message ?: "Operation failed")
                }
            )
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
    ) {
        if (fromBank == null || toBank == null) {
            _messages.tryEmit("Select source and destination accounts.")
            return
        }
        if (fromBank.id == toBank.id) {
            _messages.tryEmit("Source and destination accounts must be different.")
            return
        }
        val existing = currentBundleOrNull()?.transfers?.firstOrNull { it.id == transferId }
        val cleanNote = (note ?: "").trim().take(240).takeIf { it.isNotEmpty() }
        val patched = (existing ?: TransferLog(id = transferId, userId = currentUserId, createdAt = Timestamp.now())).copy(
            fromBankId = fromBank.id,
            fromBankName = fromBank.name.trim().ifEmpty { "Source" }.take(60),
            toBankId = toBank.id,
            toBankName = toBank.name.trim().ifEmpty { "Destination" }.take(60),
            amount = amount,
            note = cleanNote,
            dateEpochDay = dateEpochDay,
            yearMonth = DateUtils.epochDayToYearMonth(dateEpochDay),
            year = DateUtils.epochDayToYear(dateEpochDay),
            updatedAt = Timestamp.now()
        )
        updateOptimistic { it.copy(updatedTransfers = it.updatedTransfers + (transferId to patched)) }
        onDone()

        viewModelScope.launch {
            val res = repository.updateTransfer(
                transferId = transferId,
                fromBankId = fromBank.id,
                fromBankName = fromBank.name,
                toBankId = toBank.id,
                toBankName = toBank.name,
                amount = amount,
                note = note,
                dateEpochDay = dateEpochDay
            )
            res.fold(
                onSuccess = {
                    triggerAutoSyncIfEnabled()
                    _messages.tryEmit("Transfer updated")
                    schedulePatchCleanup { p -> p.copy(updatedTransfers = p.updatedTransfers - transferId) }
                },
                onFailure = { err ->
                    updateOptimistic { p -> p.copy(updatedTransfers = p.updatedTransfers - transferId) }
                    _messages.tryEmit(err.message ?: "Operation failed")
                }
            )
        }
    }

    fun deleteTransfer(transferId: String) {
        updateOptimistic { it.copy(deletedTransferIds = it.deletedTransferIds + transferId) }
        viewModelScope.launch {
            val res = repository.deleteTransfer(transferId)
            res.fold(
                onSuccess = {
                    triggerAutoSyncIfEnabled()
                    _messages.tryEmit("Transfer deleted")
                    schedulePatchCleanup { p -> p.copy(deletedTransferIds = p.deletedTransferIds - transferId) }
                },
                onFailure = { err ->
                    updateOptimistic { p -> p.copy(deletedTransferIds = p.deletedTransferIds - transferId) }
                    _messages.tryEmit(err.message ?: "Operation failed")
                }
            )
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
        autoSyncJob?.cancel()
        autoSyncJob = viewModelScope.launch {
            delay(500L)
            val bundle = (ledgerState.value as? UiState.Success)?.data ?: return@launch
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

    // --- Account Migration & Backup ---

    fun buildMigrationPayload(
        sourceEmail: String?,
        sourceName: String?,
        preferOverwrite: Boolean = false,
    ): AccountMigrationPayload? {
        val bundle = currentBundleOrNull() ?: return null
        return AccountMigrationPayload(
            sourceUid = currentUserId,
            sourceEmail = sourceEmail?.takeIf { it.isNotBlank() },
            sourceName = sourceName?.takeIf { it.isNotBlank() },
            exportedAtMillis = System.currentTimeMillis(),
            banks = bundle.banks,
            transactions = bundle.transactions,
            meals = bundle.meals,
            bajar = bundle.bajar,
            transfers = bundle.transfers,
            customCategories = customCategories.value.toList().sorted(),
            preferOverwrite = preferOverwrite
        )
    }

    suspend fun stageMigrationForAccountSwitch(
        sourceEmail: String?,
        sourceName: String?,
        preferOverwrite: Boolean = false,
    ): Result<Unit> {
        val repo = migrationRepo
            ?: return Result.failure(IllegalStateException("Migration repository unavailable."))
        val payload = buildMigrationPayload(sourceEmail, sourceName, preferOverwrite)
            ?: return Result.failure(IllegalStateException("Ledger data is still loading."))
        return repo.stagePendingMigration(payload)
    }

    fun executeMigrationPayload(
        payload: AccountMigrationPayload,
        overwriteExisting: Boolean,
        onCompleted: (Boolean) -> Unit = {},
    ) {
        if (_migrationProgress.value.isRunning) return
        viewModelScope.launch {
            _migrationProgress.value = MigrationProgressState(
                isRunning = true,
                completedOps = 0,
                totalOps = payload.totalRecordCount
            )
            var lastEmittedCompleted = -1
            val catsAdded = categoryRepo.mergeCustomCategories(payload.customCategories)
            val result = repository.migrateAccountData(
                payload = payload,
                overwriteExisting = overwriteExisting,
                onProgress = { completed, total ->
                    if (completed != lastEmittedCompleted || completed >= total) {
                        lastEmittedCompleted = completed
                        _migrationProgress.value = MigrationProgressState(
                            isRunning = true,
                            completedOps = completed,
                            totalOps = total
                        )
                    }
                }
            )
            _migrationProgress.value = MigrationProgressState()
            result.fold(
                onSuccess = { counts ->
                    migrationRepo?.clearPendingMigration()
                    if (counts.addedCount > 0 || counts.updatedCount > 0) {
                        triggerAutoSyncIfEnabled()
                    }
                    val totalApplied = counts.addedCount + counts.updatedCount
                    val summaryMsg = when {
                        totalApplied == 0 && catsAdded == 0 && counts.skippedCount > 0 ->
                            "All ${counts.skippedCount} items already exist in this account."
                        catsAdded > 0 ->
                            "Migrated ${counts.addedCount} new, ${counts.updatedCount} updated & $catsAdded categories."
                        else ->
                            "Migration complete: ${counts.addedCount} added, ${counts.updatedCount} updated."
                    }
                    _messages.tryEmit(summaryMsg)
                    onCompleted(true)
                },
                onFailure = { err ->
                    _messages.tryEmit(err.message ?: "Account migration failed")
                    onCompleted(false)
                }
            )
        }
    }

    private companion object {
        const val TAG = "LedgerVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
        const val OPTIMISTIC_TTL_MILLIS = 12000L
    }
}
