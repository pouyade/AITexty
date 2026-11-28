package com.dpouya.messages.data.preferences

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.dpouya.messages.core.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore("messages_settings")

class ThemePreferences(private val context: Context) {
    private val key = stringPreferencesKey("theme_mode")
    private val languageKey = stringPreferencesKey("app_language")
    private val languageChosenKey = androidx.datastore.preferences.core.booleanPreferencesKey("language_chosen")

    val languageChosen: Flow<Boolean> = context.dataStore.data.map { it[languageChosenKey] ?: false }
    val appLanguage: Flow<String> = context.dataStore.data.map { it[languageKey] ?: "en" }

    suspend fun setLanguage(language: String) {
        context.dataStore.edit {
            it[languageKey] = language
            it[languageChosenKey] = true
        }
    }

    val themeMode: Flow<ThemeMode> = context.dataStore.data.map { prefs ->
        when (prefs[key]) {
            "LIGHT" -> ThemeMode.LIGHT
            "DARK" -> ThemeMode.DARK
            else -> ThemeMode.SYSTEM
        }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[key] = mode.name }
    }
}
