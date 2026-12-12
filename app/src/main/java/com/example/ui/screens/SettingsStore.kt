package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "settings")

class SettingsStore(private val context: Context) {
    private val key = stringPreferencesKey("openrouter_key")

    val openRouterKey: Flow<String> = context.dataStore.data.map { it[key] ?: "" }

    suspend fun saveOpenRouterKey(apiKey: String) {
        context.dataStore.edit { it[key] = apiKey }
    }
}
