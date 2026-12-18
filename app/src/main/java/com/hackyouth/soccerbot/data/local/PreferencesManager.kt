package com.hackyouth.soccerbot.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.hackyouth.soccerbot.model.AppLanguage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.soccerBotDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "soccerbot_settings"
)

class PreferencesManager(private val context: Context) {
    private val keyLanguage = stringPreferencesKey("selected_language")
    private val keyMockMode = booleanPreferencesKey("mock_mode_enabled")
    private val keyLastAddress = stringPreferencesKey("last_robot_address")

    val languageFlow: Flow<AppLanguage> = context.soccerBotDataStore.data.map { prefs ->
        AppLanguage.fromCode(prefs[keyLanguage])
    }

    val mockModeFlow: Flow<Boolean> = context.soccerBotDataStore.data.map { prefs ->
        prefs[keyMockMode] ?: false
    }

    val lastAddressFlow: Flow<String?> = context.soccerBotDataStore.data.map { prefs ->
        prefs[keyLastAddress]
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.soccerBotDataStore.edit { prefs ->
            prefs[keyLanguage] = language.code
        }
    }

    suspend fun setMockMode(enabled: Boolean) {
        context.soccerBotDataStore.edit { prefs ->
            prefs[keyMockMode] = enabled
        }
    }

    suspend fun setLastAddress(address: String?) {
        context.soccerBotDataStore.edit { prefs ->
            if (address == null) {
                prefs.remove(keyLastAddress)
            } else {
                prefs[keyLastAddress] = address
            }
        }
    }
}
