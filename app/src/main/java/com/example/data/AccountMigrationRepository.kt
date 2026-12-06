package com.example.data

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.Immutable
import com.example.model.BajarLog
import com.example.model.BankAccount
import com.example.model.BankAccountType
import com.example.model.FinanceTransaction
import com.example.model.LedgerConstants
import com.example.model.MealLog
import com.example.model.TransactionType
import com.example.model.TransferLog
import com.example.util.DateUtils
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.nio.charset.StandardCharsets
import java.util.UUID

@Immutable
data class AccountMigrationPayload(
    val sourceUid: String = "",
    val sourceEmail: String? = null,
    val sourceName: String? = null,
    val exportedAtMillis: Long = System.currentTimeMillis(),
    val banks: List<BankAccount> = emptyList(),
    val transactions: List<FinanceTransaction> = emptyList(),
    val meals: List<MealLog> = emptyList(),
    val bajar: List<BajarLog> = emptyList(),
    val transfers: List<TransferLog> = emptyList(),
    val customCategories: List<String> = emptyList(),
    val preferOverwrite: Boolean = false,
) {
    val totalRecordCount: Int
        get() = banks.size + transactions.size + meals.size + bajar.size + transfers.size

    val sourceDisplayLabel: String
        get() = sourceEmail?.takeIf { it.isNotBlank() }
            ?: sourceName?.takeIf { it.isNotBlank() }
            ?: "Previous Account"
}

@Immutable
data class MigrationResultSummary(
    val addedCount: Int,
    val updatedCount: Int,
    val skippedCount: Int,
    val categoriesAdded: Int,
) {
    val totalMigrated: Int get() = addedCount + updatedCount
}

internal sealed class PlannedRecordWrite<out T>(
    val docId: String,
    val record: T,
    val isUpdate: Boolean,
) {
    class Create<T>(docId: String, record: T) : PlannedRecordWrite<T>(docId, record, false)
    class Update<T>(docId: String, record: T) : PlannedRecordWrite<T>(docId, record, true)
}

internal data class AccountMigrationWritePlan(
    val bankWrites: List<PlannedRecordWrite<BankAccount>>,
    val transactionWrites: List<PlannedRecordWrite<FinanceTransaction>>,
    val mealWrites: List<PlannedRecordWrite<MealLog>>,
    val bajarWrites: List<PlannedRecordWrite<BajarLog>>,
    val transferWrites: List<PlannedRecordWrite<TransferLog>>,
    val skippedCount: Int,
) {
    val totalOperations: Int
        get() = bankWrites.size + transactionWrites.size + mealWrites.size + bajarWrites.size + transferWrites.size
}

internal fun sanitizeMigrationDocId(raw: String): String? {
    val trimmed = raw.trim()
    if (trimmed.isEmpty() || trimmed.length > 128) return null
    for (i in 0 until trimmed.length) {
        val ch = trimmed[i]
        val valid = (ch in 'a'..'z') || (ch in 'A'..'Z') || (ch in '0'..'9') || ch == '_' || ch == '-'
        if (!valid) return null
    }
    return trimmed
}

private fun resolveDocId(
    rawId: String,
    fallbackPrefix: String,
    index: Int,
    sourceSalt: String,
): String {
    sanitizeMigrationDocId(rawId)?.let { return it }
    val hash = (rawId + ":" + sourceSalt + ":" + index).hashCode().toUInt().toString(16)
    return "${fallbackPrefix}_${index}_$hash".take(128)
}

internal fun buildAccountMigrationWritePlan(
    banks: List<BankAccount>,
    transactions: List<FinanceTransaction>,
    meals: List<MealLog>,
    bajar: List<BajarLog>,
    transfers: List<TransferLog>,
    existingBankIds: Set<String>,
    existingTxIds: Set<String>,
    existingMealIds: Set<String>,
    existingBajarIds: Set<String>,
    existingTransferIds: Set<String>,
    overwriteExisting: Boolean,
    allowedColors: Set<String> = LedgerRepository.ALLOWED_COLORS,
    sourceSalt: String = "",
): AccountMigrationWritePlan {
    var skipped = 0
    val bankIdMap = HashMap<String, String>(banks.size * 2)
    val bankWrites = ArrayList<PlannedRecordWrite<BankAccount>>(banks.size)
    val seenBankIds = HashSet<String>(banks.size * 2)

    banks.forEachIndexed { idx, bank ->
        val safeBalance = if (bank.openingBalance.isFinite()) {
            bank.openingBalance.coerceIn(0.0, 1_000_000_000.0)
        } else 0.0
        val cleanName = bank.name.trim().ifEmpty { "Account" }.take(60)
        val docId = resolveDocId(bank.id, "mig_bank", idx, sourceSalt)
        if (bank.id.isNotBlank()) {
            bankIdMap[bank.id] = docId
        }
        if (!seenBankIds.add(docId)) return@forEachIndexed

        val normalized = bank.copy(
            id = docId,
            name = cleanName,
            accountType = BankAccountType.fromRaw(bank.accountType).name,
            openingBalance = safeBalance,
            accentColorKey = if (bank.accentColorKey in allowedColors) bank.accentColorKey else "EMERALD"
        )
        if (docId in existingBankIds) {
            if (overwriteExisting) {
                bankWrites.add(PlannedRecordWrite.Update(docId, normalized))
            } else {
                skipped++
            }
        } else {
            bankWrites.add(PlannedRecordWrite.Create(docId, normalized))
        }
    }

    fun resolveMappedBankId(rawBankId: String): String {
        val trimmed = rawBankId.trim()
        if (trimmed.isEmpty() || trimmed == LedgerConstants.NO_BANK_ID) {
            return LedgerConstants.NO_BANK_ID
        }
        return bankIdMap[trimmed]
            ?: sanitizeMigrationDocId(trimmed)
            ?: LedgerConstants.NO_BANK_ID
    }

    val txWrites = ArrayList<PlannedRecordWrite<FinanceTransaction>>(transactions.size)
    val seenTxIds = HashSet<String>(transactions.size * 2)
    transactions.forEachIndexed { idx, tx ->
        if (!tx.amount.isFinite() || tx.amount <= 0.0 || tx.amount > 1_000_000_000.0) {
            skipped++
            return@forEachIndexed
        }
        val docId = resolveDocId(tx.id, "mig_tx", idx, sourceSalt)
        if (!seenTxIds.add(docId)) return@forEachIndexed
        val mappedBankId = resolveMappedBankId(tx.bankId)
        val cleanBankName = if (mappedBankId == LedgerConstants.NO_BANK_ID) {
            LedgerConstants.NO_BANK_LABEL
        } else {
            tx.bankName.trim().ifEmpty { "Account" }.take(60)
        }
        val safeDay = tx.dateEpochDay.coerceIn(0L, 100_000L)
        val normalized = tx.copy(
            id = docId,
            type = TransactionType.fromRaw(tx.type).name,
            category = tx.category.trim().ifEmpty { "General" }.take(50),
            bankId = mappedBankId,
            bankName = cleanBankName,
            note = tx.note?.trim()?.take(240)?.takeIf { it.isNotEmpty() },
            dateEpochDay = safeDay,
            yearMonth = DateUtils.epochDayToYearMonth(safeDay),
            year = DateUtils.epochDayToYear(safeDay)
        )
        if (docId in existingTxIds) {
            if (overwriteExisting) {
                txWrites.add(PlannedRecordWrite.Update(docId, normalized))
            } else {
                skipped++
            }
        } else {
            txWrites.add(PlannedRecordWrite.Create(docId, normalized))
        }
    }

    val mealWrites = ArrayList<PlannedRecordWrite<MealLog>>(meals.size)
    val seenMealIds = HashSet<String>(meals.size * 2)
    meals.forEachIndexed { idx, meal ->
        val bCount = if (meal.breakfastCount.isFinite()) meal.breakfastCount.coerceIn(0.0, 50.0) else 0.0
        val lCount = if (meal.lunchCount.isFinite()) meal.lunchCount.coerceIn(0.0, 50.0) else 0.0
        val dCount = if (meal.dinnerCount.isFinite()) meal.dinnerCount.coerceIn(0.0, 50.0) else 0.0
        val total = (bCount + lCount + dCount).coerceAtMost(150.0)
        if (total <= 0.0) {
            skipped++
            return@forEachIndexed
        }
        val docId = resolveDocId(meal.id, "mig_meal", idx, sourceSalt)
        if (!seenMealIds.add(docId)) return@forEachIndexed
        val safeDay = meal.dateEpochDay.coerceIn(0L, 100_000L)
        val normalized = meal.copy(
            id = docId,
            dateEpochDay = safeDay,
            yearMonth = DateUtils.epochDayToYearMonth(safeDay),
            year = DateUtils.epochDayToYear(safeDay),
            breakfastCount = bCount,
            lunchCount = lCount,
            dinnerCount = dCount,
            totalMeals = total,
            note = meal.note?.trim()?.take(200)?.takeIf { it.isNotEmpty() }
        )
        if (docId in existingMealIds) {
            if (overwriteExisting) {
                mealWrites.add(PlannedRecordWrite.Update(docId, normalized))
            } else {
                skipped++
            }
        } else {
            mealWrites.add(PlannedRecordWrite.Create(docId, normalized))
        }
    }

    val bajarWrites = ArrayList<PlannedRecordWrite<BajarLog>>(bajar.size)
    val seenBajarIds = HashSet<String>(bajar.size * 2)
    bajar.forEachIndexed { idx, b ->
        if (!b.amount.isFinite() || b.amount <= 0.0 || b.amount > 1_000_000_000.0) {
            skipped++
            return@forEachIndexed
        }
        val docId = resolveDocId(b.id, "mig_bajar", idx, sourceSalt)
        if (!seenBajarIds.add(docId)) return@forEachIndexed
        val mappedBankId = resolveMappedBankId(b.bankId)
        val cleanBankName = if (mappedBankId == LedgerConstants.NO_BANK_ID) {
            LedgerConstants.NO_BANK_LABEL
        } else {
            b.bankName.trim().ifEmpty { "Account" }.take(60)
        }
        val safeDay = b.dateEpochDay.coerceIn(0L, 100_000L)
        val normalized = b.copy(
            id = docId,
            itemTitle = b.itemTitle.trim().ifEmpty { "Bajar" }.take(100),
            bankId = mappedBankId,
            bankName = cleanBankName,
            quantityNote = b.quantityNote?.trim()?.take(80)?.takeIf { it.isNotEmpty() },
            dateEpochDay = safeDay,
            yearMonth = DateUtils.epochDayToYearMonth(safeDay),
            year = DateUtils.epochDayToYear(safeDay)
        )
        if (docId in existingBajarIds) {
            if (overwriteExisting) {
                bajarWrites.add(PlannedRecordWrite.Update(docId, normalized))
            } else {
                skipped++
            }
        } else {
            bajarWrites.add(PlannedRecordWrite.Create(docId, normalized))
        }
    }

    val transferWrites = ArrayList<PlannedRecordWrite<TransferLog>>(transfers.size)
    val seenTransferIds = HashSet<String>(transfers.size * 2)
    transfers.forEachIndexed { idx, tr ->
        if (!tr.amount.isFinite() || tr.amount <= 0.0 || tr.amount > 1_000_000_000.0) {
            skipped++
            return@forEachIndexed
        }
        val fromId = resolveMappedBankId(tr.fromBankId).take(128)
        val toId = resolveMappedBankId(tr.toBankId).take(128)
        if (fromId.isEmpty() || toId.isEmpty() || fromId == toId ||
            fromId == LedgerConstants.NO_BANK_ID || toId == LedgerConstants.NO_BANK_ID
        ) {
            skipped++
            return@forEachIndexed
        }
        val docId = resolveDocId(tr.id, "mig_tr", idx, sourceSalt)
        if (!seenTransferIds.add(docId)) return@forEachIndexed
        val safeDay = tr.dateEpochDay.coerceIn(0L, 100_000L)
        val normalized = tr.copy(
            id = docId,
            fromBankId = fromId,
            fromBankName = tr.fromBankName.trim().ifEmpty { "Source" }.take(60),
            toBankId = toId,
            toBankName = tr.toBankName.trim().ifEmpty { "Destination" }.take(60),
            note = tr.note?.trim()?.take(240)?.takeIf { it.isNotEmpty() },
            dateEpochDay = safeDay,
            yearMonth = DateUtils.epochDayToYearMonth(safeDay),
            year = DateUtils.epochDayToYear(safeDay)
        )
        if (docId in existingTransferIds) {
            if (overwriteExisting) {
                transferWrites.add(PlannedRecordWrite.Update(docId, normalized))
            } else {
                skipped++
            }
        } else {
            transferWrites.add(PlannedRecordWrite.Create(docId, normalized))
        }
    }

    return AccountMigrationWritePlan(
        bankWrites = bankWrites,
        transactionWrites = txWrites,
        mealWrites = mealWrites,
        bajarWrites = bajarWrites,
        transferWrites = transferWrites,
        skippedCount = skipped
    )
}

class AccountMigrationRepository(context: Context) {
    private val appContext = context.applicationContext

    private fun stagingFile(): File = File(appContext.filesDir, STAGING_FILE_NAME)

    suspend fun stagePendingMigration(payload: AccountMigrationPayload): Result<Unit> =
        withContext(Dispatchers.IO) {
            try {
                val json = encodeToJson(payload)
                val target = stagingFile()
                val tmp = File(appContext.filesDir, "${STAGING_FILE_NAME}.${UUID.randomUUID()}.tmp")
                tmp.writeText(json, StandardCharsets.UTF_8)
                if (target.exists()) {
                    target.delete()
                }
                if (!tmp.renameTo(target)) {
                    target.writeText(json, StandardCharsets.UTF_8)
                    tmp.delete()
                }
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun readPendingMigration(): AccountMigrationPayload? =
        withContext(Dispatchers.IO) {
            val target = stagingFile()
            if (!target.exists() || !target.isFile) return@withContext null
            try {
                val raw = target.readText(StandardCharsets.UTF_8)
                if (raw.isBlank()) return@withContext null
                decodeFromJson(raw)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
        }

    suspend fun clearPendingMigration() {
        withContext(Dispatchers.IO) {
            val target = stagingFile()
            if (target.exists()) {
                runCatching { target.delete() }
            }
        }
    }

    suspend fun exportPayloadToUri(uri: Uri, payload: AccountMigrationPayload): Result<Int> =
        withContext(Dispatchers.IO) {
            try {
                val json = encodeToJson(payload)
                val outStream = appContext.contentResolver.openOutputStream(uri)
                    ?: return@withContext Result.failure(IllegalStateException("Could not open backup destination."))
                outStream.bufferedWriter(StandardCharsets.UTF_8).use { writer ->
                    writer.write(json)
                    writer.flush()
                }
                Result.success(payload.totalRecordCount)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun readPayloadFromUri(uri: Uri): Result<AccountMigrationPayload> =
        withContext(Dispatchers.IO) {
            try {
                val inStream = appContext.contentResolver.openInputStream(uri)
                    ?: return@withContext Result.failure(IllegalStateException("Could not open backup file."))
                val raw = inStream.use { stream ->
                    val bytes = stream.readBytes()
                    require(bytes.size <= MAX_BACKUP_BYTES) { "Backup file exceeds 20 MB limit." }
                    bytes.toString(StandardCharsets.UTF_8)
                }
                require(raw.isNotBlank()) { "Selected backup file is empty." }
                val payload = decodeFromJson(raw)
                require(payload.totalRecordCount > 0 || payload.customCategories.isNotEmpty()) {
                    "No valid records found in the selected backup file."
                }
                Result.success(payload)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    private fun encodeToJson(payload: AccountMigrationPayload): String {
        val root = JSONObject().apply {
            put("format", FORMAT_TAG)
            put("version", FORMAT_VERSION)
            put("sourceUid", payload.sourceUid)
            put("sourceEmail", payload.sourceEmail ?: "")
            put("sourceName", payload.sourceName ?: "")
            put("exportedAtMillis", payload.exportedAtMillis)
            put("preferOverwrite", payload.preferOverwrite)

            put("banks", JSONArray().apply {
                for (b in payload.banks) {
                    put(JSONObject().apply {
                        put("id", b.id)
                        put("name", b.name)
                        put("accountType", b.accountType)
                        put("openingBalance", b.openingBalance)
                        put("accentColorKey", b.accentColorKey)
                    })
                }
            })

            put("transactions", JSONArray().apply {
                for (t in payload.transactions) {
                    put(JSONObject().apply {
                        put("id", t.id)
                        put("type", t.type)
                        put("amount", t.amount)
                        put("category", t.category)
                        put("bankId", t.bankId)
                        put("bankName", t.bankName)
                        put("note", t.note ?: "")
                        put("dateEpochDay", t.dateEpochDay)
                        put("yearMonth", t.yearMonth)
                        put("year", t.year)
                    })
                }
            })

            put("meals", JSONArray().apply {
                for (m in payload.meals) {
                    put(JSONObject().apply {
                        put("id", m.id)
                        put("dateEpochDay", m.dateEpochDay)
                        put("yearMonth", m.yearMonth)
                        put("year", m.year)
                        put("breakfastCount", m.breakfastCount)
                        put("lunchCount", m.lunchCount)
                        put("dinnerCount", m.dinnerCount)
                        put("totalMeals", m.totalMeals)
                        put("note", m.note ?: "")
                    })
                }
            })

            put("bajar", JSONArray().apply {
                for (bj in payload.bajar) {
                    put(JSONObject().apply {
                        put("id", bj.id)
                        put("itemTitle", bj.itemTitle)
                        put("amount", bj.amount)
                        put("bankId", bj.bankId)
                        put("bankName", bj.bankName)
                        put("quantityNote", bj.quantityNote ?: "")
                        put("dateEpochDay", bj.dateEpochDay)
                        put("yearMonth", bj.yearMonth)
                        put("year", bj.year)
                    })
                }
            })

            put("transfers", JSONArray().apply {
                for (tr in payload.transfers) {
                    put(JSONObject().apply {
                        put("id", tr.id)
                        put("fromBankId", tr.fromBankId)
                        put("fromBankName", tr.fromBankName)
                        put("toBankId", tr.toBankId)
                        put("toBankName", tr.toBankName)
                        put("amount", tr.amount)
                        put("note", tr.note ?: "")
                        put("dateEpochDay", tr.dateEpochDay)
                        put("yearMonth", tr.yearMonth)
                        put("year", tr.year)
                    })
                }
            })

            put("customCategories", JSONArray().apply {
                for (cat in payload.customCategories) {
                    put(cat)
                }
            })
        }
        return root.toString()
    }

    private fun decodeFromJson(raw: String): AccountMigrationPayload {
        val json = JSONObject(raw)
        val banks = mutableListOf<BankAccount>()
        val banksArr = json.optJSONArray("banks") ?: JSONArray()
        for (i in 0 until banksArr.length()) {
            val obj = banksArr.optJSONObject(i) ?: continue
            banks += BankAccount(
                id = obj.optString("id"),
                name = obj.optString("name", "Account"),
                accountType = obj.optString("accountType", "BANK"),
                openingBalance = obj.optDouble("openingBalance", 0.0),
                accentColorKey = obj.optString("accentColorKey", "EMERALD"),
            )
        }

        val transactions = mutableListOf<FinanceTransaction>()
        val txArr = json.optJSONArray("transactions") ?: JSONArray()
        for (i in 0 until txArr.length()) {
            val obj = txArr.optJSONObject(i) ?: continue
            val day = obj.optLong("dateEpochDay", DateUtils.todayEpochDay())
            transactions += FinanceTransaction(
                id = obj.optString("id"),
                type = obj.optString("type", "EXPENSE"),
                amount = obj.optDouble("amount", 0.0),
                category = obj.optString("category", "General"),
                bankId = obj.optString("bankId", LedgerConstants.NO_BANK_ID),
                bankName = obj.optString("bankName", LedgerConstants.NO_BANK_LABEL),
                note = obj.optString("note").takeIf { it.isNotBlank() },
                dateEpochDay = day,
                yearMonth = obj.optString("yearMonth").ifBlank { DateUtils.epochDayToYearMonth(day) },
                year = obj.optLong("year", DateUtils.epochDayToYear(day)),
            )
        }

        val meals = mutableListOf<MealLog>()
        val mealArr = json.optJSONArray("meals") ?: JSONArray()
        for (i in 0 until mealArr.length()) {
            val obj = mealArr.optJSONObject(i) ?: continue
            val day = obj.optLong("dateEpochDay", DateUtils.todayEpochDay())
            val b = obj.optDouble("breakfastCount", 0.0)
            val l = obj.optDouble("lunchCount", 0.0)
            val d = obj.optDouble("dinnerCount", 0.0)
            val total = obj.optDouble("totalMeals", b + l + d)
            meals += MealLog(
                id = obj.optString("id"),
                dateEpochDay = day,
                yearMonth = obj.optString("yearMonth").ifBlank { DateUtils.epochDayToYearMonth(day) },
                year = obj.optLong("year", DateUtils.epochDayToYear(day)),
                breakfastCount = b,
                lunchCount = l,
                dinnerCount = d,
                totalMeals = total,
                note = obj.optString("note").takeIf { it.isNotBlank() },
            )
        }

        val bajar = mutableListOf<BajarLog>()
        val bajarArr = json.optJSONArray("bajar") ?: JSONArray()
        for (i in 0 until bajarArr.length()) {
            val obj = bajarArr.optJSONObject(i) ?: continue
            val day = obj.optLong("dateEpochDay", DateUtils.todayEpochDay())
            bajar += BajarLog(
                id = obj.optString("id"),
                itemTitle = obj.optString("itemTitle", "Bajar"),
                amount = obj.optDouble("amount", 0.0),
                bankId = obj.optString("bankId", LedgerConstants.NO_BANK_ID),
                bankName = obj.optString("bankName", LedgerConstants.NO_BANK_LABEL),
                quantityNote = obj.optString("quantityNote").takeIf { it.isNotBlank() },
                dateEpochDay = day,
                yearMonth = obj.optString("yearMonth").ifBlank { DateUtils.epochDayToYearMonth(day) },
                year = obj.optLong("year", DateUtils.epochDayToYear(day)),
            )
        }

        val transfers = mutableListOf<TransferLog>()
        val trArr = json.optJSONArray("transfers") ?: JSONArray()
        for (i in 0 until trArr.length()) {
            val obj = trArr.optJSONObject(i) ?: continue
            val day = obj.optLong("dateEpochDay", DateUtils.todayEpochDay())
            transfers += TransferLog(
                id = obj.optString("id"),
                fromBankId = obj.optString("fromBankId"),
                fromBankName = obj.optString("fromBankName", "Source"),
                toBankId = obj.optString("toBankId"),
                toBankName = obj.optString("toBankName", "Destination"),
                amount = obj.optDouble("amount", 0.0),
                note = obj.optString("note").takeIf { it.isNotBlank() },
                dateEpochDay = day,
                yearMonth = obj.optString("yearMonth").ifBlank { DateUtils.epochDayToYearMonth(day) },
                year = obj.optLong("year", DateUtils.epochDayToYear(day)),
            )
        }

        val categories = mutableListOf<String>()
        val catArr = json.optJSONArray("customCategories") ?: JSONArray()
        for (i in 0 until catArr.length()) {
            val name = catArr.optString(i).trim()
            if (name.isNotEmpty()) categories += name
        }

        return AccountMigrationPayload(
            sourceUid = json.optString("sourceUid"),
            sourceEmail = json.optString("sourceEmail").takeIf { it.isNotBlank() },
            sourceName = json.optString("sourceName").takeIf { it.isNotBlank() },
            exportedAtMillis = json.optLong("exportedAtMillis", System.currentTimeMillis()),
            banks = banks,
            transactions = transactions,
            meals = meals,
            bajar = bajar,
            transfers = transfers,
            customCategories = categories,
            preferOverwrite = json.optBoolean("preferOverwrite", false)
        )
    }

    private companion object {
        const val STAGING_FILE_NAME = "pending_account_migration.json"
        const val FORMAT_TAG = "hisabkhata_account_migration"
        const val FORMAT_VERSION = 1
        const val MAX_BACKUP_BYTES = 20 * 1024 * 1024
    }
}
