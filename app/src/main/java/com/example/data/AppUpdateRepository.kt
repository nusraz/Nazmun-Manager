package com.example.data

import android.content.Context
import android.util.Log
import com.example.R
import com.example.model.AppReleaseConfig
import com.example.util.AppConfig
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

class AppUpdateRepository(
    private val dbProvider: suspend () -> FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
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

    private suspend fun releaseDocRef() =
        firestore().collection("app_config").document("release_info")

    fun observeReleaseConfig(): Flow<AppReleaseConfig?> = flow {
        val ref = releaseDocRef()
        emitAll(
            ref.snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) {
                        null
                    } else {
                        snapshot.toObject(
                            AppReleaseConfig::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    }
                }
                .catch { e ->
                    if (e is CancellationException) throw e
                    Log.w(TAG, "Failed observing release_info: ${e.message}")
                    emit(null)
                }
        )
    }.flowOn(Dispatchers.IO)

    /**
     * Automatically seeds or monotonically bumps /app_config/release_info whenever
     * a newer app build runs, so all older installed versions immediately receive
     * the update notification and mandatory update lock.
     */
    suspend fun syncCurrentBuildIfNewer(uid: String) {
        if (uid.isBlank() || auth.currentUser?.uid != uid) return
        withContext(Dispatchers.IO) {
            try {
                val db = firestore()
                val docRef = db.collection("app_config").document("release_info")
                db.runTransaction { tx ->
                    val snap = tx.get(docRef)
                    if (!snap.exists()) {
                        tx.set(
                            docRef,
                            mapOf(
                                "minVersionName" to AppConfig.CURRENT_VERSION_NAME,
                                "minVersionNumeric" to AppConfig.CURRENT_VERSION_NUMERIC,
                                "minVersionCode" to AppConfig.CURRENT_VERSION_CODE,
                                "latestVersionName" to AppConfig.VERSION_LABEL,
                                "updateUrl" to AppConfig.DEFAULT_UPDATE_URL,
                                "releaseNotes" to "",
                                "updatedBy" to uid,
                                "createdAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    } else {
                        val remoteNumeric = snap.getLong("minVersionNumeric") ?: 0L
                        val remoteCode = snap.getLong("minVersionCode") ?: 0L
                        val existingUrl = snap.getString("updateUrl").orEmpty().trim()
                        if (AppConfig.isCurrentBuildNewerThan(remoteNumeric, remoteCode)) {
                            tx.update(
                                docRef,
                                mapOf(
                                    "minVersionName" to AppConfig.CURRENT_VERSION_NAME,
                                    "minVersionNumeric" to AppConfig.CURRENT_VERSION_NUMERIC,
                                    "minVersionCode" to AppConfig.CURRENT_VERSION_CODE,
                                    "latestVersionName" to AppConfig.VERSION_LABEL,
                                    "updateUrl" to existingUrl.ifBlank { AppConfig.DEFAULT_UPDATE_URL },
                                    "updatedBy" to uid,
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            )
                        }
                    }
                    null
                }.await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "syncCurrentBuildIfNewer skipped/failed: ${e.message}")
            }
        }
    }

    suspend fun fetchLatestReleaseConfigOnce(): AppReleaseConfig? {
        return withContext(Dispatchers.IO) {
            try {
                val snap = releaseDocRef().get().await()
                if (!snap.exists()) {
                    null
                } else {
                    snap.toObject(
                        AppReleaseConfig::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "fetchLatestReleaseConfigOnce failed: ${e.message}")
                null
            }
        }
    }

    companion object {
        private const val TAG = "AppUpdateRepository"
    }
}
