package com.example.data

import android.content.Context
import com.example.R
import com.example.model.BajarLog
import com.example.model.BankAccount
import com.example.model.BankAccountType
import com.example.model.FinanceTransaction
import com.example.model.LedgerConstants
import com.example.model.MealLog
import com.example.model.TransactionType
import com.example.model.TransferLog
import com.example.util.DateUtils
import com.google.android.gms.tasks.Task
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout

class LedgerRepository(
    private val dbProvider: suspend () -> FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(
        db: FirebaseFirestore,
        auth: FirebaseAuth = Firebase.auth,
    ) : this(dbProvider = { db }, auth = auth)

    constructor(context: Context) : this(
        dbProvider = {
            val appCtx = context.applicationContext
            withContext(Dispatchers.IO) {
                FirebaseFirestore.getInstance(appCtx.getString(R.string.firestore_database_id))
            }
        }
    )

    @Volatile
    private var cachedDb: FirebaseFirestore? = null
    private val dbMutex = Mutex()

    private suspend fun firestore(): FirebaseFirestore {
        cachedDb?.let { return it }
        return dbMutex.withLock {
            cachedDb ?: dbProvider().also { cachedDb = it }
        }
    }

    private val _asyncSyncErrors = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val asyncSyncErrors: SharedFlow<String> = _asyncSyncErrors.asSharedFlow()

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private suspend fun userDoc(uid: String) = firestore().collection("users").document(uid)

    fun observeBanks(userId: String): Flow<List<BankAccount>> = observeCollection(
        userId = userId,
        subcollection = "banks",
        mapper = { snapshot ->
            snapshot.toObjects(
                BankAccount::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ).sortedBy { it.name.lowercase() }
        }
    )

    fun observeTransactions(userId: String): Flow<List<FinanceTransaction>> = observeCollection(
        userId = userId,
        subcollection = "transactions",
        mapper = { snapshot ->
            snapshot.toObjects(
                FinanceTransaction::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ).sortedWith(
                compareByDescending<FinanceTransaction> { it.dateEpochDay }
                    .thenByDescending { it.createdAt?.seconds ?: 0L }
                    .thenByDescending { it.createdAt?.nanoseconds ?: 0 }
                    .thenByDescending { it.id }
            )
        }
    )

    fun observeMeals(userId: String): Flow<List<MealLog>> = observeCollection(
        userId = userId,
        subcollection = "meals",
        mapper = { snapshot ->
            snapshot.toObjects(
                MealLog::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ).sortedWith(
                compareByDescending<MealLog> { it.dateEpochDay }
                    .thenByDescending { it.createdAt?.seconds ?: 0L }
                    .thenByDescending { it.createdAt?.nanoseconds ?: 0 }
                    .thenByDescending { it.id }
            )
        }
    )

    fun observeBajar(userId: String): Flow<List<BajarLog>> = observeCollection(
        userId = userId,
        subcollection = "bajar",
        mapper = { snapshot ->
            snapshot.toObjects(
                BajarLog::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ).sortedWith(
                compareByDescending<BajarLog> { it.dateEpochDay }
                    .thenByDescending { it.createdAt?.seconds ?: 0L }
                    .thenByDescending { it.createdAt?.nanoseconds ?: 0 }
                    .thenByDescending { it.id }
            )
        }
    )

    private fun <T> observeCollection(
        userId: String,
        subcollection: String,
        mapper: (com.google.firebase.firestore.QuerySnapshot) -> List<T>,
    ): Flow<List<T>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        val path = "users/$uid/$subcollection"
        emitAll(
            userDoc(uid).collection(subcollection)
                .snapshots()
                .map(mapper)
                .flowOn(Dispatchers.Default)
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    /**
     * Firestore persists writes to the local SQLite cache and notifies active snapshot listeners
     * synchronously in <1ms. Do not block UI clicks waiting on network round-trips; any server
     * or rule rejection is logged via [handleFirestoreError] and surfaced asynchronously.
     */
    private fun fireWrite(
        task: Task<Void>,
        operationType: OperationType,
        docPath: String,
    ) {
        task.addOnFailureListener { ex ->
            handleFirestoreError(ex, operationType, docPath)
            _asyncSyncErrors.tryEmit(ex.message ?: "Cloud sync failed")
        }
    }

    suspend fun syncFromServer(userId: String): Result<Unit> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("User must be signed in."))
        if (uid != userId) {
            return Result.failure(IllegalStateException("Signed-in user mismatch."))
        }
        return try {
            withTimeout(6_500L) {
                coroutineScope {
                    val base = userDoc(uid)
                    listOf("banks", "transactions", "meals", "bajar", "transfers").map { sub ->
                        async(Dispatchers.IO) {
                            base.collection(sub).get(Source.SERVER).await()
                        }
                    }.awaitAll()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // --- Banks ---

    suspend fun addBank(
        name: String,
        accountType: BankAccountType,
        openingBalance: Double,
        accentColorKey: String,
        presetId: String? = null,
    ): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/banks"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim()
            require(cleanName.isNotEmpty() && cleanName.length <= 60) { "Bank name must be 1–60 characters." }
            require(openingBalance >= 0.0 && openingBalance <= 1_000_000_000.0) { "Opening balance must be 0 or positive." }
            val safeColor = if (accentColorKey in ALLOWED_COLORS) accentColorKey else "EMERALD"
            val banksCol = userDoc(uid).collection("banks")
            val validPreset = presetId?.let(::sanitizeDocId)
            val docRef = if (validPreset != null) banksCol.document(validPreset) else banksCol.document()
            docPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "name" to cleanName,
                "accountType" to accountType.name,
                "openingBalance" to openingBalance,
                "accentColorKey" to safeColor,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            fireWrite(docRef.set(payload), OperationType.CREATE, docPath)
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateBank(
        bankId: String,
        name: String,
        accountType: BankAccountType,
        openingBalance: Double,
        accentColorKey: String,
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/banks/$bankId"
        return try {
            val uid = requireUserId()
            require(bankId.isNotBlank()) { "Bank ID is required." }
            val cleanName = name.trim()
            require(cleanName.isNotEmpty() && cleanName.length <= 60) { "Bank name must be 1–60 characters." }
            require(openingBalance >= 0.0 && openingBalance <= 1_000_000_000.0) { "Opening balance must be 0 or positive." }
            val safeColor = if (accentColorKey in ALLOWED_COLORS) accentColorKey else "EMERALD"
            val docRef = userDoc(uid).collection("banks").document(bankId)
            docPath = docRef.path
            fireWrite(
                docRef.update(
                    mapOf(
                        "name" to cleanName,
                        "accountType" to accountType.name,
                        "openingBalance" to openingBalance,
                        "accentColorKey" to safeColor,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ),
                OperationType.UPDATE,
                docPath
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteBank(bankId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/banks/$bankId"
        return try {
            val uid = requireUserId()
            require(bankId.isNotBlank()) { "Bank ID is required." }
            val docRef = userDoc(uid).collection("banks").document(bankId)
            docPath = docRef.path
            fireWrite(docRef.delete(), OperationType.DELETE, docPath)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- Transactions (Income & Expense) ---

    suspend fun addTransaction(
        type: TransactionType,
        amount: Double,
        category: String,
        bankId: String,
        bankName: String,
        note: String?,
        dateEpochDay: Long,
        presetId: String? = null,
    ): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/transactions"
        return try {
            val uid = requireUserId()
            val cleanCat = category.trim().ifEmpty { "General" }.take(50)
            val safeBankId = bankId.trim().ifEmpty { LedgerConstants.NO_BANK_ID }.take(128)
            val cleanBankName = if (safeBankId == LedgerConstants.NO_BANK_ID) {
                LedgerConstants.NO_BANK_LABEL
            } else {
                bankName.trim().ifEmpty { "Account" }.take(60)
            }
            require(amount > 0.0 && amount <= 1_000_000_000.0) { "Amount must be greater than 0." }
            val ym = DateUtils.epochDayToYearMonth(dateEpochDay)
            val yr = DateUtils.epochDayToYear(dateEpochDay)
            val cleanNote = note?.trim()?.take(240)?.takeIf { it.isNotEmpty() }

            val txCol = userDoc(uid).collection("transactions")
            val validPreset = presetId?.let(::sanitizeDocId)
            val docRef = if (validPreset != null) txCol.document(validPreset) else txCol.document()
            docPath = docRef.path
            val payload = mutableMapOf<String, Any>(
                "userId" to uid,
                "type" to type.name,
                "amount" to amount,
                "category" to cleanCat,
                "bankId" to safeBankId,
                "bankName" to cleanBankName,
                "dateEpochDay" to dateEpochDay,
                "yearMonth" to ym,
                "year" to yr,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (cleanNote != null) payload["note"] = cleanNote
            fireWrite(docRef.set(payload), OperationType.CREATE, docPath)
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateTransaction(
        transactionId: String,
        type: TransactionType,
        amount: Double,
        category: String,
        bankId: String,
        bankName: String,
        note: String?,
        dateEpochDay: Long,
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/transactions/$transactionId"
        return try {
            val uid = requireUserId()
            require(transactionId.isNotBlank()) { "Transaction ID is required." }
            val cleanCat = category.trim().ifEmpty { "General" }.take(50)
            val safeBankId = bankId.trim().ifEmpty { LedgerConstants.NO_BANK_ID }.take(128)
            val cleanBankName = if (safeBankId == LedgerConstants.NO_BANK_ID) {
                LedgerConstants.NO_BANK_LABEL
            } else {
                bankName.trim().ifEmpty { "Account" }.take(60)
            }
            require(amount > 0.0 && amount <= 1_000_000_000.0) { "Amount must be greater than 0." }
            val ym = DateUtils.epochDayToYearMonth(dateEpochDay)
            val yr = DateUtils.epochDayToYear(dateEpochDay)
            val cleanNote = (note ?: "").trim().take(240)

            val docRef = userDoc(uid).collection("transactions").document(transactionId)
            docPath = docRef.path
            fireWrite(
                docRef.update(
                    mapOf(
                        "type" to type.name,
                        "amount" to amount,
                        "category" to cleanCat,
                        "bankId" to safeBankId,
                        "bankName" to cleanBankName,
                        "note" to cleanNote,
                        "dateEpochDay" to dateEpochDay,
                        "yearMonth" to ym,
                        "year" to yr,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ),
                OperationType.UPDATE,
                docPath
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteTransaction(transactionId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/transactions/$transactionId"
        return try {
            val uid = requireUserId()
            require(transactionId.isNotBlank()) { "Transaction ID is required." }
            val docRef = userDoc(uid).collection("transactions").document(transactionId)
            docPath = docRef.path
            fireWrite(docRef.delete(), OperationType.DELETE, docPath)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- Meals ---

    suspend fun addMeal(
        dateEpochDay: Long,
        breakfastCount: Double,
        lunchCount: Double,
        dinnerCount: Double,
        note: String?,
        presetId: String? = null,
    ): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/meals"
        return try {
            val uid = requireUserId()
            val total = breakfastCount + lunchCount + dinnerCount
            require(breakfastCount in 0.0..50.0 && lunchCount in 0.0..50.0 && dinnerCount in 0.0..50.0) {
                "Meal counts must be between 0 and 50."
            }
            require(total > 0.0 && total <= 150.0) { "Total meals must be greater than 0." }
            val ym = DateUtils.epochDayToYearMonth(dateEpochDay)
            val yr = DateUtils.epochDayToYear(dateEpochDay)
            val cleanNote = note?.trim()?.take(200)?.takeIf { it.isNotEmpty() }

            val mealCol = userDoc(uid).collection("meals")
            val validPreset = presetId?.let(::sanitizeDocId)
            val docRef = if (validPreset != null) mealCol.document(validPreset) else mealCol.document()
            docPath = docRef.path
            val payload = mutableMapOf<String, Any>(
                "userId" to uid,
                "dateEpochDay" to dateEpochDay,
                "yearMonth" to ym,
                "year" to yr,
                "breakfastCount" to breakfastCount,
                "lunchCount" to lunchCount,
                "dinnerCount" to dinnerCount,
                "totalMeals" to total,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (cleanNote != null) payload["note"] = cleanNote
            fireWrite(docRef.set(payload), OperationType.CREATE, docPath)
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateMeal(
        mealId: String,
        dateEpochDay: Long,
        breakfastCount: Double,
        lunchCount: Double,
        dinnerCount: Double,
        note: String?,
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/meals/$mealId"
        return try {
            val uid = requireUserId()
            require(mealId.isNotBlank()) { "Meal ID is required." }
            val total = breakfastCount + lunchCount + dinnerCount
            require(breakfastCount in 0.0..50.0 && lunchCount in 0.0..50.0 && dinnerCount in 0.0..50.0) {
                "Meal counts must be between 0 and 50."
            }
            require(total > 0.0 && total <= 150.0) { "Total meals must be greater than 0." }
            val ym = DateUtils.epochDayToYearMonth(dateEpochDay)
            val yr = DateUtils.epochDayToYear(dateEpochDay)
            val cleanNote = (note ?: "").trim().take(200)

            val docRef = userDoc(uid).collection("meals").document(mealId)
            docPath = docRef.path
            fireWrite(
                docRef.update(
                    mapOf(
                        "dateEpochDay" to dateEpochDay,
                        "yearMonth" to ym,
                        "year" to yr,
                        "breakfastCount" to breakfastCount,
                        "lunchCount" to lunchCount,
                        "dinnerCount" to dinnerCount,
                        "totalMeals" to total,
                        "note" to cleanNote,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ),
                OperationType.UPDATE,
                docPath
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteMeal(mealId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/meals/$mealId"
        return try {
            val uid = requireUserId()
            require(mealId.isNotBlank()) { "Meal ID is required." }
            val docRef = userDoc(uid).collection("meals").document(mealId)
            docPath = docRef.path
            fireWrite(docRef.delete(), OperationType.DELETE, docPath)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- Bajar (Grocery & Market Expenses) ---

    suspend fun addBajar(
        itemTitle: String,
        amount: Double,
        bankId: String,
        bankName: String,
        quantityNote: String?,
        dateEpochDay: Long,
        presetId: String? = null,
    ): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/bajar"
        return try {
            val uid = requireUserId()
            val cleanTitle = itemTitle.trim()
            require(cleanTitle.isNotEmpty() && cleanTitle.length <= 100) { "Bajar item title is required (1–100 chars)." }
            require(amount > 0.0 && amount <= 1_000_000_000.0) { "Amount must be greater than 0." }
            val safeBankId = bankId.trim().ifEmpty { LedgerConstants.NO_BANK_ID }.take(128)
            val cleanBankName = if (safeBankId == LedgerConstants.NO_BANK_ID) {
                LedgerConstants.NO_BANK_LABEL
            } else {
                bankName.trim().ifEmpty { "Account" }.take(60)
            }
            val cleanQty = quantityNote?.trim()?.take(80)?.takeIf { it.isNotEmpty() }
            val ym = DateUtils.epochDayToYearMonth(dateEpochDay)
            val yr = DateUtils.epochDayToYear(dateEpochDay)

            val bajarCol = userDoc(uid).collection("bajar")
            val validPreset = presetId?.let(::sanitizeDocId)
            val docRef = if (validPreset != null) bajarCol.document(validPreset) else bajarCol.document()
            docPath = docRef.path
            val payload = mutableMapOf<String, Any>(
                "userId" to uid,
                "itemTitle" to cleanTitle,
                "amount" to amount,
                "bankId" to safeBankId,
                "bankName" to cleanBankName,
                "dateEpochDay" to dateEpochDay,
                "yearMonth" to ym,
                "year" to yr,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (cleanQty != null) payload["quantityNote"] = cleanQty
            fireWrite(docRef.set(payload), OperationType.CREATE, docPath)
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateBajar(
        bajarId: String,
        itemTitle: String,
        amount: Double,
        bankId: String,
        bankName: String,
        quantityNote: String?,
        dateEpochDay: Long,
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/bajar/$bajarId"
        return try {
            val uid = requireUserId()
            require(bajarId.isNotBlank()) { "Bajar ID is required." }
            val cleanTitle = itemTitle.trim()
            require(cleanTitle.isNotEmpty() && cleanTitle.length <= 100) { "Bajar item title is required (1–100 chars)." }
            require(amount > 0.0 && amount <= 1_000_000_000.0) { "Amount must be greater than 0." }
            val safeBankId = bankId.trim().ifEmpty { LedgerConstants.NO_BANK_ID }.take(128)
            val cleanBankName = if (safeBankId == LedgerConstants.NO_BANK_ID) {
                LedgerConstants.NO_BANK_LABEL
            } else {
                bankName.trim().ifEmpty { "Account" }.take(60)
            }
            val cleanQty = (quantityNote ?: "").trim().take(80)
            val ym = DateUtils.epochDayToYearMonth(dateEpochDay)
            val yr = DateUtils.epochDayToYear(dateEpochDay)

            val docRef = userDoc(uid).collection("bajar").document(bajarId)
            docPath = docRef.path
            fireWrite(
                docRef.update(
                    mapOf(
                        "itemTitle" to cleanTitle,
                        "amount" to amount,
                        "bankId" to safeBankId,
                        "bankName" to cleanBankName,
                        "quantityNote" to cleanQty,
                        "dateEpochDay" to dateEpochDay,
                        "yearMonth" to ym,
                        "year" to yr,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ),
                OperationType.UPDATE,
                docPath
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteBajar(bajarId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/bajar/$bajarId"
        return try {
            val uid = requireUserId()
            require(bajarId.isNotBlank()) { "Bajar ID is required." }
            val docRef = userDoc(uid).collection("bajar").document(bajarId)
            docPath = docRef.path
            fireWrite(docRef.delete(), OperationType.DELETE, docPath)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    fun observeTransfers(userId: String): Flow<List<TransferLog>> = observeCollection(
        userId = userId,
        subcollection = "transfers",
        mapper = { snapshot ->
            snapshot.toObjects(
                TransferLog::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ).sortedWith(
                compareByDescending<TransferLog> { it.dateEpochDay }
                    .thenByDescending { it.createdAt?.seconds ?: 0L }
                    .thenByDescending { it.createdAt?.nanoseconds ?: 0 }
                    .thenByDescending { it.id }
            )
        }
    )

    suspend fun addTransfer(
        fromBankId: String,
        fromBankName: String,
        toBankId: String,
        toBankName: String,
        amount: Double,
        note: String?,
        dateEpochDay: Long,
        presetId: String? = null,
    ): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/transfers"
        return try {
            val uid = requireUserId()
            require(fromBankId.isNotBlank() && toBankId.isNotBlank() && fromBankId != toBankId) {
                "Select two different source and destination accounts."
            }
            require(amount > 0.0 && amount <= 1_000_000_000.0) { "Transfer amount must be greater than 0." }
            val ym = DateUtils.epochDayToYearMonth(dateEpochDay)
            val yr = DateUtils.epochDayToYear(dateEpochDay)
            val cleanNote = note?.trim()?.take(240)?.takeIf { it.isNotEmpty() }

            val trCol = userDoc(uid).collection("transfers")
            val validPreset = presetId?.let(::sanitizeDocId)
            val docRef = if (validPreset != null) trCol.document(validPreset) else trCol.document()
            docPath = docRef.path
            val payload = mutableMapOf<String, Any>(
                "userId" to uid,
                "fromBankId" to fromBankId,
                "fromBankName" to fromBankName.trim().ifEmpty { "Source" }.take(60),
                "toBankId" to toBankId,
                "toBankName" to toBankName.trim().ifEmpty { "Destination" }.take(60),
                "amount" to amount,
                "dateEpochDay" to dateEpochDay,
                "yearMonth" to ym,
                "year" to yr,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (cleanNote != null) payload["note"] = cleanNote
            fireWrite(docRef.set(payload), OperationType.CREATE, docPath)
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateTransfer(
        transferId: String,
        fromBankId: String,
        fromBankName: String,
        toBankId: String,
        toBankName: String,
        amount: Double,
        note: String?,
        dateEpochDay: Long,
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/transfers/$transferId"
        return try {
            val uid = requireUserId()
            require(transferId.isNotBlank()) { "Transfer ID is required." }
            require(fromBankId.isNotBlank() && toBankId.isNotBlank() && fromBankId != toBankId) {
                "Select two different source and destination accounts."
            }
            require(amount > 0.0 && amount <= 1_000_000_000.0) { "Transfer amount must be greater than 0." }
            val ym = DateUtils.epochDayToYearMonth(dateEpochDay)
            val yr = DateUtils.epochDayToYear(dateEpochDay)
            val cleanNote = (note ?: "").trim().take(240)

            val docRef = userDoc(uid).collection("transfers").document(transferId)
            docPath = docRef.path
            fireWrite(
                docRef.update(
                    mapOf(
                        "fromBankId" to fromBankId,
                        "fromBankName" to fromBankName.trim().ifEmpty { "Source" }.take(60),
                        "toBankId" to toBankId,
                        "toBankName" to toBankName.trim().ifEmpty { "Destination" }.take(60),
                        "amount" to amount,
                        "note" to cleanNote,
                        "dateEpochDay" to dateEpochDay,
                        "yearMonth" to ym,
                        "year" to yr,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ),
                OperationType.UPDATE,
                docPath
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteTransfer(transferId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/transfers/$transferId"
        return try {
            val uid = requireUserId()
            require(transferId.isNotBlank()) { "Transfer ID is required." }
            val docRef = userDoc(uid).collection("transfers").document(transferId)
            docPath = docRef.path
            fireWrite(docRef.delete(), OperationType.DELETE, docPath)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- Restore from Google Sheets backup ---

    suspend fun restoreFromBackup(
        banks: List<BankAccount>,
        transactions: List<FinanceTransaction>,
        meals: List<MealLog>,
        bajar: List<BajarLog>,
        transfers: List<TransferLog> = emptyList(),
    ): Result<Int> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val db = firestore()
            var restoredCount = 0
            var batch = db.batch()
            var opsInBatch = 0

            suspend fun flushIfNeeded(force: Boolean = false) {
                if (opsInBatch >= RESTORE_BATCH_LIMIT || (force && opsInBatch > 0)) {
                    batch.commit().await()
                    batch = db.batch()
                    opsInBatch = 0
                }
            }

            for (bank in banks) {
                val safeId = sanitizeDocId(bank.id)
                val ref = if (safeId != null) {
                    userDoc(uid).collection("banks").document(safeId)
                } else {
                    userDoc(uid).collection("banks").document()
                }
                docPath = ref.path
                val type = BankAccountType.fromRaw(bank.accountType).name
                val color = if (bank.accentColorKey in ALLOWED_COLORS) bank.accentColorKey else "EMERALD"
                val safeBalance = if (bank.openingBalance.isFinite()) {
                    bank.openingBalance.coerceIn(0.0, 1_000_000_000.0)
                } else 0.0
                batch.set(
                    ref,
                    mapOf(
                        "userId" to uid,
                        "name" to bank.name.trim().ifEmpty { "Account" }.take(60),
                        "accountType" to type,
                        "openingBalance" to safeBalance,
                        "accentColorKey" to color,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
                opsInBatch++
                restoredCount++
                flushIfNeeded()
            }

            for (tx in transactions) {
                if (!tx.amount.isFinite() || tx.amount <= 0.0 || tx.amount > 1_000_000_000.0) continue
                val safeId = sanitizeDocId(tx.id)
                val ref = if (safeId != null) {
                    userDoc(uid).collection("transactions").document(safeId)
                } else {
                    userDoc(uid).collection("transactions").document()
                }
                docPath = ref.path
                val safeDay = tx.dateEpochDay.coerceIn(0L, 100_000L)
                val payload = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "type" to TransactionType.fromRaw(tx.type).name,
                    "amount" to tx.amount,
                    "category" to tx.category.trim().ifEmpty { "General" }.take(50),
                    "bankId" to tx.bankId.ifBlank { "restored_bank" }.take(128),
                    "bankName" to tx.bankName.trim().ifEmpty { "Account" }.take(60),
                    "dateEpochDay" to safeDay,
                    "yearMonth" to DateUtils.epochDayToYearMonth(safeDay),
                    "year" to DateUtils.epochDayToYear(safeDay),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                tx.note?.trim()?.take(240)?.takeIf { it.isNotEmpty() }?.let { payload["note"] = it }
                batch.set(ref, payload)
                opsInBatch++
                restoredCount++
                flushIfNeeded()
            }

            for (meal in meals) {
                val bCount = if (meal.breakfastCount.isFinite()) meal.breakfastCount.coerceIn(0.0, 50.0) else 0.0
                val lCount = if (meal.lunchCount.isFinite()) meal.lunchCount.coerceIn(0.0, 50.0) else 0.0
                val dCount = if (meal.dinnerCount.isFinite()) meal.dinnerCount.coerceIn(0.0, 50.0) else 0.0
                val total = bCount + lCount + dCount
                if (total <= 0.0) continue
                val safeId = sanitizeDocId(meal.id)
                val ref = if (safeId != null) {
                    userDoc(uid).collection("meals").document(safeId)
                } else {
                    userDoc(uid).collection("meals").document()
                }
                docPath = ref.path
                val safeDay = meal.dateEpochDay.coerceIn(0L, 100_000L)
                val payload = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "dateEpochDay" to safeDay,
                    "yearMonth" to DateUtils.epochDayToYearMonth(safeDay),
                    "year" to DateUtils.epochDayToYear(safeDay),
                    "breakfastCount" to bCount,
                    "lunchCount" to lCount,
                    "dinnerCount" to dCount,
                    "totalMeals" to total.coerceIn(0.1, 150.0),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                meal.note?.trim()?.take(200)?.takeIf { it.isNotEmpty() }?.let { payload["note"] = it }
                batch.set(ref, payload)
                opsInBatch++
                restoredCount++
                flushIfNeeded()
            }

            for (b in bajar) {
                if (!b.amount.isFinite() || b.amount <= 0.0 || b.amount > 1_000_000_000.0) continue
                val safeId = sanitizeDocId(b.id)
                val ref = if (safeId != null) {
                    userDoc(uid).collection("bajar").document(safeId)
                } else {
                    userDoc(uid).collection("bajar").document()
                }
                docPath = ref.path
                val safeDay = b.dateEpochDay.coerceIn(0L, 100_000L)
                val payload = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "itemTitle" to b.itemTitle.trim().ifEmpty { "Bajar" }.take(100),
                    "amount" to b.amount,
                    "bankId" to b.bankId.ifBlank { "restored_bank" }.take(128),
                    "bankName" to b.bankName.trim().ifEmpty { "Account" }.take(60),
                    "dateEpochDay" to safeDay,
                    "yearMonth" to DateUtils.epochDayToYearMonth(safeDay),
                    "year" to DateUtils.epochDayToYear(safeDay),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                b.quantityNote?.trim()?.take(80)?.takeIf { it.isNotEmpty() }?.let { payload["quantityNote"] = it }
                batch.set(ref, payload)
                opsInBatch++
                restoredCount++
                flushIfNeeded()
            }

            for (tr in transfers) {
                if (!tr.amount.isFinite() || tr.amount <= 0.0 || tr.amount > 1_000_000_000.0) continue
                val cleanFromId = tr.fromBankId.trim().take(128)
                val cleanToId = tr.toBankId.trim().take(128)
                if (cleanFromId.isEmpty() || cleanToId.isEmpty() || cleanFromId == cleanToId) continue
                val safeId = sanitizeDocId(tr.id)
                val ref = if (safeId != null) {
                    userDoc(uid).collection("transfers").document(safeId)
                } else {
                    userDoc(uid).collection("transfers").document()
                }
                docPath = ref.path
                val safeDay = tr.dateEpochDay.coerceIn(0L, 100_000L)
                val payload = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "fromBankId" to cleanFromId,
                    "fromBankName" to tr.fromBankName.trim().ifEmpty { "Source" }.take(60),
                    "toBankId" to cleanToId,
                    "toBankName" to tr.toBankName.trim().ifEmpty { "Destination" }.take(60),
                    "amount" to tr.amount,
                    "dateEpochDay" to safeDay,
                    "yearMonth" to DateUtils.epochDayToYearMonth(safeDay),
                    "year" to DateUtils.epochDayToYear(safeDay),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                tr.note?.trim()?.take(240)?.takeIf { it.isNotEmpty() }?.let { payload["note"] = it }
                batch.set(ref, payload)
                opsInBatch++
                restoredCount++
                flushIfNeeded()
            }

            flushIfNeeded(force = true)
            Result.success(restoredCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    // --- Cross-Account Migration Batch Writer ---

    data class AccountMigrationCounts(
        val addedCount: Int,
        val updatedCount: Int,
        val skippedCount: Int,
    )

    suspend fun migrateAccountData(
        payload: AccountMigrationPayload,
        overwriteExisting: Boolean,
        onProgress: (completedOps: Int, totalOps: Int) -> Unit = { _, _ -> },
    ): Result<AccountMigrationCounts> = withContext(Dispatchers.IO) {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        try {
            val uid = requireUserId()
            val db = firestore()
            val userRef = userDoc(uid)

            suspend fun fetchExistingIds(subcollection: String): Set<String> {
                val col = userRef.collection(subcollection)
                val snap = try {
                    withTimeout(5_000L) { col.get(Source.SERVER).await() }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    col.get(Source.DEFAULT).await()
                }
                val ids = HashSet<String>(snap.documents.size * 2)
                for (doc in snap.documents) {
                    ids.add(doc.id)
                }
                return ids
            }

            val (existingBanks, existingTxs, existingMeals, existingBajar, existingTransfers) = coroutineScope {
                val bDef = async { fetchExistingIds("banks") }
                val tDef = async { fetchExistingIds("transactions") }
                val mDef = async { fetchExistingIds("meals") }
                val bjDef = async { fetchExistingIds("bajar") }
                val trDef = async { fetchExistingIds("transfers") }
                listOf(bDef.await(), tDef.await(), mDef.await(), bjDef.await(), trDef.await())
            }

            val plan = buildAccountMigrationWritePlan(
                banks = payload.banks,
                transactions = payload.transactions,
                meals = payload.meals,
                bajar = payload.bajar,
                transfers = payload.transfers,
                existingBankIds = existingBanks,
                existingTxIds = existingTxs,
                existingMealIds = existingMeals,
                existingBajarIds = existingBajar,
                existingTransferIds = existingTransfers,
                overwriteExisting = overwriteExisting,
                sourceSalt = payload.sourceUid
            )

            val totalOps = plan.totalOperations
            onProgress(0, totalOps)
            if (totalOps == 0) {
                return@withContext Result.success(
                    AccountMigrationCounts(
                        addedCount = 0,
                        updatedCount = 0,
                        skippedCount = plan.skippedCount
                    )
                )
            }

            var batch = db.batch()
            var opsInBatch = 0
            var completedOps = 0
            var addedCount = 0
            var updatedCount = 0

            suspend fun flushIfNeeded(force: Boolean = false) {
                if (opsInBatch >= MIGRATION_BATCH_LIMIT || (force && opsInBatch > 0)) {
                    batch.commit().await()
                    completedOps += opsInBatch
                    opsInBatch = 0
                    batch = db.batch()
                    onProgress(completedOps, totalOps)
                    kotlinx.coroutines.yield()
                }
            }

            for (write in plan.bankWrites) {
                val bank = write.record
                val ref = userRef.collection("banks").document(write.docId)
                docPath = ref.path
                if (write.isUpdate) {
                    batch.update(
                        ref,
                        mapOf(
                            "name" to bank.name,
                            "accountType" to bank.accountType,
                            "openingBalance" to bank.openingBalance,
                            "accentColorKey" to bank.accentColorKey,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                    updatedCount++
                } else {
                    batch.set(
                        ref,
                        mapOf(
                            "userId" to uid,
                            "name" to bank.name,
                            "accountType" to bank.accountType,
                            "openingBalance" to bank.openingBalance,
                            "accentColorKey" to bank.accentColorKey,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                    addedCount++
                }
                opsInBatch++
                flushIfNeeded()
            }

            for (write in plan.transactionWrites) {
                val tx = write.record
                val ref = userRef.collection("transactions").document(write.docId)
                docPath = ref.path
                if (write.isUpdate) {
                    batch.update(
                        ref,
                        mapOf(
                            "type" to tx.type,
                            "amount" to tx.amount,
                            "category" to tx.category,
                            "bankId" to tx.bankId,
                            "bankName" to tx.bankName,
                            "note" to (tx.note ?: ""),
                            "dateEpochDay" to tx.dateEpochDay,
                            "yearMonth" to tx.yearMonth,
                            "year" to tx.year,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                    updatedCount++
                } else {
                    val data = mutableMapOf<String, Any>(
                        "userId" to uid,
                        "type" to tx.type,
                        "amount" to tx.amount,
                        "category" to tx.category,
                        "bankId" to tx.bankId,
                        "bankName" to tx.bankName,
                        "dateEpochDay" to tx.dateEpochDay,
                        "yearMonth" to tx.yearMonth,
                        "year" to tx.year,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                    tx.note?.let { data["note"] = it }
                    batch.set(ref, data)
                    addedCount++
                }
                opsInBatch++
                flushIfNeeded()
            }

            for (write in plan.mealWrites) {
                val meal = write.record
                val ref = userRef.collection("meals").document(write.docId)
                docPath = ref.path
                if (write.isUpdate) {
                    batch.update(
                        ref,
                        mapOf(
                            "dateEpochDay" to meal.dateEpochDay,
                            "yearMonth" to meal.yearMonth,
                            "year" to meal.year,
                            "breakfastCount" to meal.breakfastCount,
                            "lunchCount" to meal.lunchCount,
                            "dinnerCount" to meal.dinnerCount,
                            "totalMeals" to meal.totalMeals,
                            "note" to (meal.note ?: ""),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                    updatedCount++
                } else {
                    val data = mutableMapOf<String, Any>(
                        "userId" to uid,
                        "dateEpochDay" to meal.dateEpochDay,
                        "yearMonth" to meal.yearMonth,
                        "year" to meal.year,
                        "breakfastCount" to meal.breakfastCount,
                        "lunchCount" to meal.lunchCount,
                        "dinnerCount" to meal.dinnerCount,
                        "totalMeals" to meal.totalMeals,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                    meal.note?.let { data["note"] = it }
                    batch.set(ref, data)
                    addedCount++
                }
                opsInBatch++
                flushIfNeeded()
            }

            for (write in plan.bajarWrites) {
                val b = write.record
                val ref = userRef.collection("bajar").document(write.docId)
                docPath = ref.path
                if (write.isUpdate) {
                    batch.update(
                        ref,
                        mapOf(
                            "itemTitle" to b.itemTitle,
                            "amount" to b.amount,
                            "bankId" to b.bankId,
                            "bankName" to b.bankName,
                            "quantityNote" to (b.quantityNote ?: ""),
                            "dateEpochDay" to b.dateEpochDay,
                            "yearMonth" to b.yearMonth,
                            "year" to b.year,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                    updatedCount++
                } else {
                    val data = mutableMapOf<String, Any>(
                        "userId" to uid,
                        "itemTitle" to b.itemTitle,
                        "amount" to b.amount,
                        "bankId" to b.bankId,
                        "bankName" to b.bankName,
                        "dateEpochDay" to b.dateEpochDay,
                        "yearMonth" to b.yearMonth,
                        "year" to b.year,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                    b.quantityNote?.let { data["quantityNote"] = it }
                    batch.set(ref, data)
                    addedCount++
                }
                opsInBatch++
                flushIfNeeded()
            }

            for (write in plan.transferWrites) {
                val tr = write.record
                val ref = userRef.collection("transfers").document(write.docId)
                docPath = ref.path
                if (write.isUpdate) {
                    batch.update(
                        ref,
                        mapOf(
                            "fromBankId" to tr.fromBankId,
                            "fromBankName" to tr.fromBankName,
                            "toBankId" to tr.toBankId,
                            "toBankName" to tr.toBankName,
                            "amount" to tr.amount,
                            "note" to (tr.note ?: ""),
                            "dateEpochDay" to tr.dateEpochDay,
                            "yearMonth" to tr.yearMonth,
                            "year" to tr.year,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                    updatedCount++
                } else {
                    val data = mutableMapOf<String, Any>(
                        "userId" to uid,
                        "fromBankId" to tr.fromBankId,
                        "fromBankName" to tr.fromBankName,
                        "toBankId" to tr.toBankId,
                        "toBankName" to tr.toBankName,
                        "amount" to tr.amount,
                        "dateEpochDay" to tr.dateEpochDay,
                        "yearMonth" to tr.yearMonth,
                        "year" to tr.year,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                    tr.note?.let { data["note"] = it }
                    batch.set(ref, data)
                    addedCount++
                }
                opsInBatch++
                flushIfNeeded()
            }

            flushIfNeeded(force = true)
            Result.success(
                AccountMigrationCounts(
                    addedCount = addedCount,
                    updatedCount = updatedCount,
                    skippedCount = plan.skippedCount
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    private fun sanitizeDocId(raw: String): String? {
        val trimmed = raw.trim()
        return if (trimmed.isNotEmpty() && trimmed.length <= 128 && trimmed.matches(Regex("^[a-zA-Z0-9_\\-]+$"))) {
            trimmed
        } else {
            null
        }
    }

    companion object {
        private const val RESTORE_BATCH_LIMIT = 450
        private const val MIGRATION_BATCH_LIMIT = 400
        val ALLOWED_COLORS = setOf("EMERALD", "INDIGO", "AMBER", "TEAL", "CRIMSON", "SLATE")
    }
}
