package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.ArenaSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

private val Context.arenaDataStore by preferencesDataStore(name = "ar_arena_prefs")

class SettingsRepository(private val context: Context) {
    private object Keys {
        val PLAYER_ID = stringPreferencesKey("player_id")
        val PLAYER_NAME = stringPreferencesKey("player_name")
        val SIMULATED_AR = booleanPreferencesKey("simulated_ar")
        val USE_GYRO = booleanPreferencesKey("use_gyro")
        val HAPTICS = booleanPreferencesKey("haptics")
        val LOOK_SENS = floatPreferencesKey("look_sensitivity")
        val SHOW_GRID = booleanPreferencesKey("show_arena_grid")
    }

    val settingsFlow: Flow<ArenaSettings> = context.arenaDataStore.data.map { prefs ->
        ArenaSettings(
            playerName = prefs[Keys.PLAYER_NAME]?.takeIf { it.isNotBlank() } ?: "STRIKER",
            simulatedAr = prefs[Keys.SIMULATED_AR] ?: false,
            useGyroTracking = prefs[Keys.USE_GYRO] ?: true,
            hapticsEnabled = prefs[Keys.HAPTICS] ?: true,
            lookSensitivity = prefs[Keys.LOOK_SENS] ?: 1.0f,
            showArenaGrid = prefs[Keys.SHOW_GRID] ?: true,
        )
    }

    val playerIdFlow: Flow<String> = context.arenaDataStore.data.map { prefs ->
        prefs[Keys.PLAYER_ID] ?: ""
    }

    suspend fun getOrCreatePlayerId(): String {
        var resolved = ""
        context.arenaDataStore.edit { prefs ->
            val existing = prefs[Keys.PLAYER_ID]
            if (existing.isNullOrBlank()) {
                val created = "P-" + UUID.randomUUID().toString().replace("-", "").take(8).uppercase()
                prefs[Keys.PLAYER_ID] = created
                resolved = created
            } else {
                resolved = existing
            }
        }
        return resolved
    }

    suspend fun updateSettings(settings: ArenaSettings) {
        val sanitizedName = settings.playerName.trim().uppercase().take(14).ifBlank { "STRIKER" }
        context.arenaDataStore.edit { prefs ->
            prefs[Keys.PLAYER_NAME] = sanitizedName
            prefs[Keys.SIMULATED_AR] = settings.simulatedAr
            prefs[Keys.USE_GYRO] = settings.useGyroTracking
            prefs[Keys.HAPTICS] = settings.hapticsEnabled
            prefs[Keys.LOOK_SENS] = settings.lookSensitivity.coerceIn(0.4f, 2.2f)
            prefs[Keys.SHOW_GRID] = settings.showArenaGrid
        }
    }
}
