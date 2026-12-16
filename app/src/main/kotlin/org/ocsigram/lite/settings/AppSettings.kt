package org.ocsigram.lite.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.ocsigram.lite.BuildConfig

private val Context.analyticsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "ocsigram-settings",
)

class AppSettings(context: Context) {
    private val dataStore = context.applicationContext.analyticsDataStore
    private val analyticsEnabledKey = booleanPreferencesKey("analytics_enabled")

    val analyticsEnabled: Flow<Boolean> = dataStore.data.map { preferences ->
        preferences[analyticsEnabledKey] ?: BuildConfig.ANALYTICS_DEFAULT_ENABLED
    }

    suspend fun setAnalyticsEnabled(enabled: Boolean) {
        dataStore.edit { preferences ->
            preferences[analyticsEnabledKey] = enabled
        }
    }
}
