package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.categoryDataStore: DataStore<Preferences> by preferencesDataStore(name = "hisab_category_prefs")

object CategoryDefaults {
    val DEFAULT_CATEGORIES: List<String> = listOf(
        "Salary",
        "Business",
        "Freelance",
        "Tuition",
        "Bonus",
        "Rent",
        "Transport",
        "Bills",
        "Food",
        "Shopping",
        "Medical",
        "Education",
        "Family",
        "Loan",
        "Gift",
        "Other"
    )
}

class CategoryRepository(context: Context) {
    private val appContext = context.applicationContext

    companion object {
        private val KEY_CUSTOM_ALL = stringSetPreferencesKey("custom_all_categories")
        private val KEY_CUSTOM_INCOME = stringSetPreferencesKey("custom_income_categories")
        private val KEY_CUSTOM_EXPENSE = stringSetPreferencesKey("custom_expense_categories")
    }

    val customCategoriesFlow: Flow<Set<String>> = appContext.categoryDataStore.data.map { prefs ->
        (prefs[KEY_CUSTOM_ALL] ?: emptySet()) +
            (prefs[KEY_CUSTOM_INCOME] ?: emptySet()) +
            (prefs[KEY_CUSTOM_EXPENSE] ?: emptySet())
    }

    suspend fun addCustomCategory(rawName: String): String? {
        val trimmed = rawName.trim().replace(",", " ").trim()
        if (trimmed.isBlank()) return null
        val safeName = trimmed.take(24)
        appContext.categoryDataStore.edit { prefs ->
            val current = (prefs[KEY_CUSTOM_ALL] ?: emptySet()) +
                (prefs[KEY_CUSTOM_INCOME] ?: emptySet()) +
                (prefs[KEY_CUSTOM_EXPENSE] ?: emptySet())
            prefs[KEY_CUSTOM_ALL] = current + safeName
        }
        return safeName
    }

    suspend fun mergeCustomCategories(categories: Collection<String>): Int {
        val cleaned = categories.mapNotNull { raw ->
            raw.trim().replace(",", " ").trim().take(24).takeIf { it.isNotEmpty() }
        }.distinct()
        if (cleaned.isEmpty()) return 0
        var addedCount = 0
        appContext.categoryDataStore.edit { prefs ->
            val existing = (prefs[KEY_CUSTOM_ALL] ?: emptySet()) +
                (prefs[KEY_CUSTOM_INCOME] ?: emptySet()) +
                (prefs[KEY_CUSTOM_EXPENSE] ?: emptySet())
            val toAdd = cleaned.filter { it !in existing }
            addedCount = toAdd.size
            if (toAdd.isNotEmpty()) {
                prefs[KEY_CUSTOM_ALL] = existing + toAdd
            }
        }
        return addedCount
    }

    suspend fun removeCustomCategory(category: String) {
        appContext.categoryDataStore.edit { prefs ->
            prefs[KEY_CUSTOM_ALL] = (prefs[KEY_CUSTOM_ALL] ?: emptySet()) - category
            prefs[KEY_CUSTOM_INCOME] = (prefs[KEY_CUSTOM_INCOME] ?: emptySet()) - category
            prefs[KEY_CUSTOM_EXPENSE] = (prefs[KEY_CUSTOM_EXPENSE] ?: emptySet()) - category
        }
    }
}
