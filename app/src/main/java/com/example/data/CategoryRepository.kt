package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.TransactionType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.categoryDataStore: DataStore<Preferences> by preferencesDataStore(name = "hisab_category_prefs")

object CategoryDefaults {
    val DEFAULT_INCOME_CATEGORIES: List<String> = listOf(
        "Salary",
        "Business",
        "Freelance",
        "Tuition",
        "Bonus",
        "Loan",
        "Gift",
        "Other"
    )

    val DEFAULT_EXPENSE_CATEGORIES: List<String> = listOf(
        "Rent",
        "Transport",
        "Bills",
        "Food",
        "Shopping",
        "Medical",
        "Education",
        "Family",
        "Loan",
        "Other"
    )
}

class CategoryRepository(context: Context) {
    private val appContext = context.applicationContext

    companion object {
        private val KEY_CUSTOM_INCOME = stringSetPreferencesKey("custom_income_categories")
        private val KEY_CUSTOM_EXPENSE = stringSetPreferencesKey("custom_expense_categories")
    }

    val customIncomeCategoriesFlow: Flow<Set<String>> = appContext.categoryDataStore.data.map { prefs ->
        prefs[KEY_CUSTOM_INCOME] ?: emptySet()
    }

    val customExpenseCategoriesFlow: Flow<Set<String>> = appContext.categoryDataStore.data.map { prefs ->
        prefs[KEY_CUSTOM_EXPENSE] ?: emptySet()
    }

    suspend fun addCustomCategory(type: TransactionType, rawName: String): String? {
        val trimmed = rawName.trim().replace(",", " ").trim()
        if (trimmed.isBlank()) return null
        val safeName = trimmed.take(24)
        val key = if (type == TransactionType.INCOME) KEY_CUSTOM_INCOME else KEY_CUSTOM_EXPENSE
        appContext.categoryDataStore.edit { prefs ->
            val current = prefs[key] ?: emptySet()
            prefs[key] = current + safeName
        }
        return safeName
    }

    suspend fun removeCustomCategory(type: TransactionType, category: String) {
        val key = if (type == TransactionType.INCOME) KEY_CUSTOM_INCOME else KEY_CUSTOM_EXPENSE
        appContext.categoryDataStore.edit { prefs ->
            val current = prefs[key] ?: emptySet()
            prefs[key] = current - category
        }
    }
}
