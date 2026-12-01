package com.example.data

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.BajarLog
import com.example.model.BankAccount
import com.example.model.FinanceTransaction
import com.example.model.MealLog
import com.example.model.TransferLog
import com.example.util.DateUtils
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

private val Context.sheetsDataStore: DataStore<Preferences> by preferencesDataStore(name = "hisab_sheets_prefs")

@Immutable
data class SheetsSyncConfig(
    val webAppUrl: String = "",
    val autoSyncEnabled: Boolean = false,
    val lastSyncedAtMillis: Long = 0L,
)

data class SheetsRestorePayload(
    val banks: List<BankAccount>,
    val transactions: List<FinanceTransaction>,
    val meals: List<MealLog>,
    val bajar: List<BajarLog>,
    val transfers: List<TransferLog>,
)

class GoogleSheetsSyncRepository(private val context: Context) {
    private val appContext = context.applicationContext

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .writeTimeout(25, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }

    val configFlow: Flow<SheetsSyncConfig> = appContext.sheetsDataStore.data.map { prefs ->
        SheetsSyncConfig(
            webAppUrl = prefs[KEY_WEB_APP_URL] ?: "",
            autoSyncEnabled = prefs[KEY_AUTO_SYNC] ?: false,
            lastSyncedAtMillis = prefs[KEY_LAST_SYNC] ?: 0L,
        )
    }

    suspend fun saveConfig(webAppUrl: String, autoSyncEnabled: Boolean) {
        appContext.sheetsDataStore.edit { prefs ->
            prefs[KEY_WEB_APP_URL] = webAppUrl.trim()
            prefs[KEY_AUTO_SYNC] = autoSyncEnabled
        }
    }

    suspend fun backupToSheet(
        webAppUrl: String,
        banks: List<BankAccount>,
        transactions: List<FinanceTransaction>,
        meals: List<MealLog>,
        bajar: List<BajarLog>,
        transfers: List<TransferLog>,
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val cleanUrl = webAppUrl.trim()
            require(cleanUrl.startsWith("https://")) {
                "Please enter a valid Google Apps Script HTTPS Web App URL."
            }

            val root = JSONObject().apply {
                put("action", "backup")
                put("exportedAt", System.currentTimeMillis())
                put("banks", JSONArray().apply {
                    banks.forEach { b ->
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
                    transactions.forEach { t ->
                        put(JSONObject().apply {
                            put("id", t.id)
                            put("date", DateUtils.epochDayToIsoDate(t.dateEpochDay))
                            put("dateEpochDay", t.dateEpochDay)
                            put("type", t.type)
                            put("category", t.category)
                            put("amount", t.amount)
                            put("bankId", t.bankId)
                            put("bankName", t.bankName)
                            put("note", t.note ?: "")
                        })
                    }
                })
                put("meals", JSONArray().apply {
                    meals.forEach { m ->
                        put(JSONObject().apply {
                            put("id", m.id)
                            put("date", DateUtils.epochDayToIsoDate(m.dateEpochDay))
                            put("dateEpochDay", m.dateEpochDay)
                            put("breakfastCount", m.breakfastCount)
                            put("lunchCount", m.lunchCount)
                            put("dinnerCount", m.dinnerCount)
                            put("totalMeals", m.totalMeals)
                            put("note", m.note ?: "")
                        })
                    }
                })
                put("bajar", JSONArray().apply {
                    bajar.forEach { bj ->
                        put(JSONObject().apply {
                            put("id", bj.id)
                            put("date", DateUtils.epochDayToIsoDate(bj.dateEpochDay))
                            put("dateEpochDay", bj.dateEpochDay)
                            put("itemTitle", bj.itemTitle)
                            put("amount", bj.amount)
                            put("bankId", bj.bankId)
                            put("bankName", bj.bankName)
                            put("quantityNote", bj.quantityNote ?: "")
                        })
                    }
                })
                put("transfers", JSONArray().apply {
                    transfers.forEach { tr ->
                        put(JSONObject().apply {
                            put("id", tr.id)
                            put("date", DateUtils.epochDayToIsoDate(tr.dateEpochDay))
                            put("dateEpochDay", tr.dateEpochDay)
                            put("fromBankId", tr.fromBankId)
                            put("fromBankName", tr.fromBankName)
                            put("toBankId", tr.toBankId)
                            put("toBankName", tr.toBankName)
                            put("amount", tr.amount)
                            put("note", tr.note ?: "")
                        })
                    }
                })
            }

            val body = root.toString().toRequestBody("application/json; charset=utf-8".toMediaType())
            val request = Request.Builder().url(cleanUrl).post(body).build()
            client.newCall(request).execute().use { response ->
                val responseText = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return@withContext Result.failure(
                        IllegalStateException("Google Sheet sync failed (HTTP ${response.code}).")
                    )
                }
                appContext.sheetsDataStore.edit { prefs ->
                    prefs[KEY_LAST_SYNC] = System.currentTimeMillis()
                }
                val totalRows = banks.size + transactions.size + meals.size + bajar.size + transfers.size
                Result.success(
                    if (responseText.contains("ok", ignoreCase = true)) {
                        "Backed up $totalRows records to Google Sheets."
                    } else {
                        "Synced $totalRows records to Google Sheets."
                    }
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun restoreFromSheet(webAppUrl: String): Result<SheetsRestorePayload> =
        withContext(Dispatchers.IO) {
            try {
                val cleanUrl = webAppUrl.trim()
                require(cleanUrl.startsWith("https://")) {
                    "Please enter a valid Google Apps Script HTTPS Web App URL."
                }
                val separator = if ('?' in cleanUrl) "&" else "?"
                val request = Request.Builder()
                    .url("${cleanUrl}${separator}action=restore")
                    .get()
                    .build()

                client.newCall(request).execute().use { response ->
                    val raw = response.body?.string().orEmpty()
                    if (!response.isSuccessful || raw.isBlank()) {
                        return@withContext Result.failure(
                            IllegalStateException("Could not read from Google Sheet (HTTP ${response.code}).")
                        )
                    }
                    val json = JSONObject(raw)

                    val banks = mutableListOf<BankAccount>()
                    val banksArr = json.optJSONArray("banks") ?: JSONArray()
                    for (i in 0 until banksArr.length()) {
                        val obj = banksArr.getJSONObject(i)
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
                        val obj = txArr.getJSONObject(i)
                        val epochDay = resolveEpochDay(obj)
                        transactions += FinanceTransaction(
                            id = obj.optString("id"),
                            type = obj.optString("type", "EXPENSE"),
                            amount = obj.optDouble("amount", 0.0),
                            category = obj.optString("category", "General"),
                            bankId = obj.optString("bankId", "restored_bank"),
                            bankName = obj.optString("bankName", "Account"),
                            note = obj.optString("note").takeIf { it.isNotBlank() },
                            dateEpochDay = epochDay,
                            yearMonth = DateUtils.epochDayToYearMonth(epochDay),
                            year = DateUtils.epochDayToYear(epochDay),
                        )
                    }

                    val meals = mutableListOf<MealLog>()
                    val mealArr = json.optJSONArray("meals") ?: JSONArray()
                    for (i in 0 until mealArr.length()) {
                        val obj = mealArr.getJSONObject(i)
                        val epochDay = resolveEpochDay(obj)
                        val b = obj.optDouble("breakfastCount", 0.0)
                        val l = obj.optDouble("lunchCount", 0.0)
                        val d = obj.optDouble("dinnerCount", 0.0)
                        meals += MealLog(
                            id = obj.optString("id"),
                            dateEpochDay = epochDay,
                            yearMonth = DateUtils.epochDayToYearMonth(epochDay),
                            year = DateUtils.epochDayToYear(epochDay),
                            breakfastCount = b,
                            lunchCount = l,
                            dinnerCount = d,
                            totalMeals = obj.optDouble("totalMeals", b + l + d),
                            note = obj.optString("note").takeIf { it.isNotBlank() },
                        )
                    }

                    val bajar = mutableListOf<BajarLog>()
                    val bajarArr = json.optJSONArray("bajar") ?: JSONArray()
                    for (i in 0 until bajarArr.length()) {
                        val obj = bajarArr.getJSONObject(i)
                        val epochDay = resolveEpochDay(obj)
                        bajar += BajarLog(
                            id = obj.optString("id"),
                            itemTitle = obj.optString("itemTitle", "Bajar"),
                            amount = obj.optDouble("amount", 0.0),
                            bankId = obj.optString("bankId", "restored_bank"),
                            bankName = obj.optString("bankName", "Account"),
                            quantityNote = obj.optString("quantityNote").takeIf { it.isNotBlank() },
                            dateEpochDay = epochDay,
                            yearMonth = DateUtils.epochDayToYearMonth(epochDay),
                            year = DateUtils.epochDayToYear(epochDay),
                        )
                    }

                    val transfers = mutableListOf<TransferLog>()
                    val transferArr = json.optJSONArray("transfers") ?: JSONArray()
                    for (i in 0 until transferArr.length()) {
                        val obj = transferArr.getJSONObject(i)
                        val epochDay = resolveEpochDay(obj)
                        transfers += TransferLog(
                            id = obj.optString("id"),
                            fromBankId = obj.optString("fromBankId", "restored_bank"),
                            fromBankName = obj.optString("fromBankName", "Source"),
                            toBankId = obj.optString("toBankId", "restored_bank"),
                            toBankName = obj.optString("toBankName", "Destination"),
                            amount = obj.optDouble("amount", 0.0),
                            note = obj.optString("note").takeIf { it.isNotBlank() },
                            dateEpochDay = epochDay,
                            yearMonth = DateUtils.epochDayToYearMonth(epochDay),
                            year = DateUtils.epochDayToYear(epochDay),
                        )
                    }

                    Result.success(SheetsRestorePayload(banks, transactions, meals, bajar, transfers))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    private fun resolveEpochDay(obj: JSONObject): Long {
        val rawEpoch = obj.optLong("dateEpochDay", -1L)
        if (rawEpoch >= 0L) return rawEpoch
        val iso = obj.optString("date", "")
        return DateUtils.isoDateToEpochDay(iso) ?: DateUtils.todayEpochDay()
    }

    companion object {
        private val KEY_WEB_APP_URL = stringPreferencesKey("sheets_web_app_url")
        private val KEY_AUTO_SYNC = booleanPreferencesKey("sheets_auto_sync")
        private val KEY_LAST_SYNC = longPreferencesKey("sheets_last_sync_millis")

        val APPS_SCRIPT_TEMPLATE = """
function doPost(e) {
  var data = JSON.parse(e.postData.contents);
  var ss = SpreadsheetApp.getActiveSpreadsheet();
  writeTab(ss, "Banks", ["id","name","accountType","openingBalance","accentColorKey"], data.banks || []);
  writeTab(ss, "Transactions", ["id","date","dateEpochDay","type","category","amount","bankId","bankName","note"], data.transactions || []);
  writeTab(ss, "Meals", ["id","date","dateEpochDay","breakfastCount","lunchCount","dinnerCount","totalMeals","note"], data.meals || []);
  writeTab(ss, "Bajar", ["id","date","dateEpochDay","itemTitle","amount","bankId","bankName","quantityNote"], data.bajar || []);
  writeTab(ss, "Transfers", ["id","date","dateEpochDay","fromBankId","fromBankName","toBankId","toBankName","amount","note"], data.transfers || []);
  return ContentService.createTextOutput(JSON.stringify({status: "ok"})).setMimeType(ContentService.MimeType.JSON);
}

function doGet(e) {
  var ss = SpreadsheetApp.getActiveSpreadsheet();
  var payload = {
    banks: readTab(ss, "Banks"),
    transactions: readTab(ss, "Transactions"),
    meals: readTab(ss, "Meals"),
    bajar: readTab(ss, "Bajar"),
    transfers: readTab(ss, "Transfers")
  };
  return ContentService.createTextOutput(JSON.stringify(payload)).setMimeType(ContentService.MimeType.JSON);
}

function writeTab(ss, name, headers, rows) {
  var sheet = ss.getSheetByName(name) || ss.insertSheet(name);
  sheet.clearContents();
  var values = [headers];
  rows.forEach(function(r) {
    values.push(headers.map(function(h) { return r[h] !== undefined ? r[h] : ""; }));
  });
  sheet.getRange(1, 1, values.length, headers.length).setValues(values);
}

function readTab(ss, name) {
  var sheet = ss.getSheetByName(name);
  if (!sheet) return [];
  var vals = sheet.getDataRange().getValues();
  if (vals.length < 2) return [];
  var headers = vals[0];
  return vals.slice(1).map(function(row) {
    var obj = {};
    headers.forEach(function(h, idx) { obj[h] = row[idx]; });
    return obj;
  });
}
        """.trimIndent()
    }
}
