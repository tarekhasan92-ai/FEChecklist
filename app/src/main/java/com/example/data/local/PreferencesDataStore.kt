package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.branches
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.firozaDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "firoza_preferences",
)

data class AppPreferences(
    val lastBranchId: String,
    val lastDateKey: String?,
    val remindersEnabled: Boolean,
    val widgetRoleId: String = "accountant",
    val widgetFilter: String = "all",
    val widgetPeriodicTab: String = "weekly",
)

class PreferencesDataStore(context: Context) {
    private val dataStore = context.applicationContext.firozaDataStore

    val preferencesFlow: Flow<AppPreferences> = dataStore.data.map { prefs ->
        AppPreferences(
            lastBranchId = prefs[KEY_LAST_BRANCH] ?: branches.first().id,
            lastDateKey = prefs[KEY_LAST_DATE],
            remindersEnabled = prefs[KEY_REMINDERS_ENABLED] ?: true,
            widgetRoleId = prefs[KEY_WIDGET_ROLE] ?: "accountant",
            widgetFilter = prefs[KEY_WIDGET_FILTER] ?: "all",
            widgetPeriodicTab = prefs[KEY_WIDGET_PERIODIC_TAB] ?: "weekly",
        )
    }

    suspend fun getPreferences(): AppPreferences = preferencesFlow.first()

    suspend fun getRemindersEnabled(): Boolean =
        dataStore.data.map { it[KEY_REMINDERS_ENABLED] ?: true }.first()

    suspend fun saveLastSelection(branchId: String, dateKey: String) {
        dataStore.edit { prefs ->
            prefs[KEY_LAST_BRANCH] = branchId
            prefs[KEY_LAST_DATE] = dateKey
        }
    }

    suspend fun setLastBranchId(branchId: String) {
        dataStore.edit { prefs ->
            prefs[KEY_LAST_BRANCH] = branchId
        }
    }

    suspend fun setWidgetRoleId(roleId: String) {
        dataStore.edit { prefs ->
            prefs[KEY_WIDGET_ROLE] = roleId
        }
    }

    suspend fun setWidgetFilter(filter: String) {
        dataStore.edit { prefs ->
            prefs[KEY_WIDGET_FILTER] = filter
        }
    }

    suspend fun setWidgetPeriodicTab(tabId: String) {
        dataStore.edit { prefs ->
            prefs[KEY_WIDGET_PERIODIC_TAB] = tabId
        }
    }

    suspend fun setRemindersEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_REMINDERS_ENABLED] = enabled
        }
    }

    suspend fun isLegacyMigrated(): Boolean =
        dataStore.data.map { it[KEY_LEGACY_MIGRATED] ?: false }.first()

    suspend fun markLegacyMigrated() {
        dataStore.edit { prefs ->
            prefs[KEY_LEGACY_MIGRATED] = true
        }
    }

    companion object {
        private val KEY_LAST_BRANCH = stringPreferencesKey("last_branch_id")
        private val KEY_LAST_DATE = stringPreferencesKey("last_date_key")
        private val KEY_REMINDERS_ENABLED = booleanPreferencesKey("reminders_enabled")
        private val KEY_LEGACY_MIGRATED = booleanPreferencesKey("legacy_prefs_migrated")
        private val KEY_WIDGET_ROLE = stringPreferencesKey("widget_role_id")
        private val KEY_WIDGET_FILTER = stringPreferencesKey("widget_filter_mode")
        private val KEY_WIDGET_PERIODIC_TAB = stringPreferencesKey("widget_periodic_tab")
    }
}
