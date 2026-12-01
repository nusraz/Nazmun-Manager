package com.example.data

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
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
)

class AppPreferencesRepository(context: Context) {
    private val appContext = context.applicationContext

    val settingsFlow: Flow<AppSettings> = appContext.appSettingsDataStore.data.map { prefs ->
        val darkPref = prefs[KEY_DARK_THEME]
        val langCode = prefs[KEY_LANGUAGE_CODE]
        AppSettings(
            isDarkTheme = darkPref,
            language = AppLanguage.fromCode(langCode)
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

    companion object {
        private val KEY_DARK_THEME = booleanPreferencesKey("is_dark_theme")
        private val KEY_LANGUAGE_CODE = stringPreferencesKey("language_code")
    }
}
