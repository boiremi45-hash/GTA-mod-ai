package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "sa_mod_prefs")

data class StudioPreferences(
    val gameTreeUri: String? = null,
    val gameFolderName: String? = null,
    val autoBackupBeforePatch: Boolean = true,
    val lastScanTimestamp: Long = 0L
)

class PreferencesStore(private val context: Context) {
    private object Keys {
        val GAME_TREE_URI = stringPreferencesKey("game_tree_uri")
        val GAME_FOLDER_NAME = stringPreferencesKey("game_folder_name")
        val AUTO_BACKUP = booleanPreferencesKey("auto_backup_before_patch")
        val LAST_SCAN = longPreferencesKey("last_scan_timestamp")
    }

    val preferencesFlow: Flow<StudioPreferences> = context.dataStore.data.map { prefs ->
        StudioPreferences(
            gameTreeUri = prefs[Keys.GAME_TREE_URI],
            gameFolderName = prefs[Keys.GAME_FOLDER_NAME],
            autoBackupBeforePatch = prefs[Keys.AUTO_BACKUP] ?: true,
            lastScanTimestamp = prefs[Keys.LAST_SCAN] ?: 0L
        )
    }

    suspend fun setGameDirectory(uriString: String?, folderName: String?) {
        context.dataStore.edit { prefs ->
            if (uriString != null) {
                prefs[Keys.GAME_TREE_URI] = uriString
            } else {
                prefs.remove(Keys.GAME_TREE_URI)
            }
            if (folderName != null) {
                prefs[Keys.GAME_FOLDER_NAME] = folderName
            } else {
                prefs.remove(Keys.GAME_FOLDER_NAME)
            }
            prefs[Keys.LAST_SCAN] = System.currentTimeMillis()
        }
    }

    suspend fun setAutoBackup(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.AUTO_BACKUP] = enabled
        }
    }
}
