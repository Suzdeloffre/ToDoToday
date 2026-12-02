package com.example.todotoday.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore
import com.example.todotoday.viewmodel.SettingsViewModel
import kotlinx.coroutines.flow.first

/** Single settings DataStore of the app (one instance per file, or DataStore throws). */
internal val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

/** Read access to the settings edited in [SettingsViewModel], for code outside the settings screen. */
object AppSettings {
    const val DEFAULT_THRESHOLD_DAYS = 3
    const val DEFAULT_MORNING_HOUR = 8

    suspend fun thresholdDays(context: Context): Int =
        prefs(context)[SettingsViewModel.THRESHOLD_DAYS] ?: DEFAULT_THRESHOLD_DAYS

    suspend fun morningHour(context: Context): Int =
        (prefs(context)[SettingsViewModel.MORNING_HOUR] ?: DEFAULT_MORNING_HOUR).coerceIn(0, 23)

    private suspend fun prefs(context: Context): Preferences =
        context.applicationContext.settingsDataStore.data.first()
}
