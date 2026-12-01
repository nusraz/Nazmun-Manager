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
import com.example.util.AppLanguage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.appSettingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "hisab_app_settings")

@Immutable
data class AppSettings(
    val isDarkTheme: Boolean? = null,
    val language: AppLanguage = AppLanguage.ENGLISH_BD,
    val requiredVersionNumeric: Long = 0L,
    val requiredVersionCode: Long = 0L,
    val requiredVersionName: String = "",
    val requiredUpdateUrl: String = "",
    val requiredReleaseNotes: String = "",
    val lastNotifiedVersionKey: String = "",
    val hasAskedNotificationPermission: Boolean = false,
)

class AppPreferencesRepository(context: Context) {
    private val appContext = context.applicationContext

    val settingsFlow: Flow<AppSettings> = appContext.appSettingsDataStore.data.map { prefs ->
        AppSettings(
            isDarkTheme = prefs[KEY_DARK_THEME],
            language = AppLanguage.fromCode(prefs[KEY_LANGUAGE_CODE]),
            requiredVersionNumeric = prefs[KEY_REQUIRED_VERSION_NUMERIC] ?: 0L,
            requiredVersionCode = prefs[KEY_REQUIRED_VERSION_CODE] ?: 0L,
            requiredVersionName = prefs[KEY_REQUIRED_VERSION_NAME].orEmpty(),
            requiredUpdateUrl = prefs[KEY_REQUIRED_UPDATE_URL].orEmpty(),
            requiredReleaseNotes = prefs[KEY_REQUIRED_RELEASE_NOTES].orEmpty(),
            lastNotifiedVersionKey = prefs[KEY_LAST_NOTIFIED_VERSION_KEY].orEmpty(),
            hasAskedNotificationPermission = prefs[KEY_ASKED_NOTIFICATION_PERMISSION] ?: false,
        )
    }

    suspend fun setDarkTheme(isDark: Boolean) {
        appContext.appSettingsDataStore.edit { prefs ->
            prefs[KEY_DARK_THEME] = isDark
        }
    }

    suspend fun setLanguage(language: AppLanguage) {
        appContext.appSettingsDataStore.edit { prefs ->
            prefs[KEY_LANGUAGE_CODE] = language.code
        }
    }

    suspend fun saveRequiredUpdate(
        versionName: String,
        versionNumeric: Long,
        versionCode: Long,
        updateUrl: String,
        releaseNotes: String,
    ) {
        appContext.appSettingsDataStore.edit { prefs ->
            prefs[KEY_REQUIRED_VERSION_NAME] = versionName
            prefs[KEY_REQUIRED_VERSION_NUMERIC] = versionNumeric
            prefs[KEY_REQUIRED_VERSION_CODE] = versionCode
            prefs[KEY_REQUIRED_UPDATE_URL] = updateUrl
            prefs[KEY_REQUIRED_RELEASE_NOTES] = releaseNotes
        }
    }

    suspend fun clearRequiredUpdate() {
        appContext.appSettingsDataStore.edit { prefs ->
            prefs.remove(KEY_REQUIRED_VERSION_NAME)
            prefs.remove(KEY_REQUIRED_VERSION_NUMERIC)
            prefs.remove(KEY_REQUIRED_VERSION_CODE)
            prefs.remove(KEY_REQUIRED_UPDATE_URL)
            prefs.remove(KEY_REQUIRED_RELEASE_NOTES)
        }
    }

    suspend fun markVersionNotified(versionKey: String) {
        appContext.appSettingsDataStore.edit { prefs ->
            prefs[KEY_LAST_NOTIFIED_VERSION_KEY] = versionKey
        }
    }

    suspend fun markNotificationPermissionAsked() {
        appContext.appSettingsDataStore.edit { prefs ->
            prefs[KEY_ASKED_NOTIFICATION_PERMISSION] = true
        }
    }

    companion object {
        private val KEY_DARK_THEME = booleanPreferencesKey("is_dark_theme")
        private val KEY_LANGUAGE_CODE = stringPreferencesKey("language_code")
        private val KEY_REQUIRED_VERSION_NUMERIC = longPreferencesKey("required_version_numeric")
        private val KEY_REQUIRED_VERSION_CODE = longPreferencesKey("required_version_code")
        private val KEY_REQUIRED_VERSION_NAME = stringPreferencesKey("required_version_name")
        private val KEY_REQUIRED_UPDATE_URL = stringPreferencesKey("required_update_url")
        private val KEY_REQUIRED_RELEASE_NOTES = stringPreferencesKey("required_release_notes")
        private val KEY_LAST_NOTIFIED_VERSION_KEY = stringPreferencesKey("last_notified_version_key")
        private val KEY_ASKED_NOTIFICATION_PERMISSION = booleanPreferencesKey("asked_notification_permission")
    }
}
