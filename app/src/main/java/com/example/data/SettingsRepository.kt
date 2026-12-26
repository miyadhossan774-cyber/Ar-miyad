package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.ArenaBackground
import com.example.model.ArenaSettings
import com.example.model.CharacterAppearance
import com.example.model.HairStyle
import com.example.model.OutfitStyle
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

private val Context.arenaDataStore by preferencesDataStore(name = "ar_arena_prefs")

class SettingsRepository(private val context: Context) {
    private object Keys {
        val PLAYER_ID = stringPreferencesKey("player_id")
        val PLAYER_NAME = stringPreferencesKey("player_name")
        val SELECTED_BG = stringPreferencesKey("selected_bg")
        val USE_GYRO = booleanPreferencesKey("use_gyro")
        val HAPTICS = booleanPreferencesKey("haptics")
        val LOOK_SENS = floatPreferencesKey("look_sensitivity")
        val SHOW_GRID = booleanPreferencesKey("show_arena_grid")
        val OUTFIT = stringPreferencesKey("outfit_style")
        val HAIR = stringPreferencesKey("hair_style")
        val SUIT_COLOR = intPreferencesKey("suit_color_idx")
        val ACCENT_COLOR = intPreferencesKey("accent_color_idx")
        val SKIN_TONE = intPreferencesKey("skin_tone_idx")
    }

    val settingsFlow: Flow<ArenaSettings> = context.arenaDataStore.data.map { prefs ->
        val bg = runCatching {
            ArenaBackground.valueOf(prefs[Keys.SELECTED_BG] ?: "")
        }.getOrDefault(ArenaBackground.CYBER_CITY)
        val outfit = runCatching {
            OutfitStyle.valueOf(prefs[Keys.OUTFIT] ?: "")
        }.getOrDefault(OutfitStyle.RONIN)
        val hair = runCatching {
            HairStyle.valueOf(prefs[Keys.HAIR] ?: "")
        }.getOrDefault(HairStyle.SPIKY)

        ArenaSettings(
            playerName = prefs[Keys.PLAYER_NAME]?.takeIf { it.isNotBlank() } ?: "STRIKER",
            selectedBackground = bg,
            useGyroTracking = prefs[Keys.USE_GYRO] ?: true,
            hapticsEnabled = prefs[Keys.HAPTICS] ?: true,
            lookSensitivity = prefs[Keys.LOOK_SENS] ?: 1.0f,
            showArenaGrid = prefs[Keys.SHOW_GRID] ?: true,
            appearance = CharacterAppearance(
                outfit = outfit,
                hairStyle = hair,
                suitColorIndex = (prefs[Keys.SUIT_COLOR] ?: 0).coerceIn(0, CharacterAppearance.SUIT_PALETTE.lastIndex),
                accentColorIndex = (prefs[Keys.ACCENT_COLOR] ?: 0).coerceIn(0, CharacterAppearance.ACCENT_PALETTE.lastIndex),
                skinToneIndex = (prefs[Keys.SKIN_TONE] ?: 1).coerceIn(0, CharacterAppearance.SKIN_PALETTE.lastIndex),
            ),
        )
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
        val app = settings.appearance
        context.arenaDataStore.edit { prefs ->
            prefs[Keys.PLAYER_NAME] = sanitizedName
            prefs[Keys.SELECTED_BG] = settings.selectedBackground.name
            prefs[Keys.USE_GYRO] = settings.useGyroTracking
            prefs[Keys.HAPTICS] = settings.hapticsEnabled
            prefs[Keys.LOOK_SENS] = settings.lookSensitivity.coerceIn(0.4f, 2.2f)
            prefs[Keys.SHOW_GRID] = settings.showArenaGrid
            prefs[Keys.OUTFIT] = app.outfit.name
            prefs[Keys.HAIR] = app.hairStyle.name
            prefs[Keys.SUIT_COLOR] = app.suitColorIndex.coerceIn(0, CharacterAppearance.SUIT_PALETTE.lastIndex)
            prefs[Keys.ACCENT_COLOR] = app.accentColorIndex.coerceIn(0, CharacterAppearance.ACCENT_PALETTE.lastIndex)
            prefs[Keys.SKIN_TONE] = app.skinToneIndex.coerceIn(0, CharacterAppearance.SKIN_PALETTE.lastIndex)
        }
    }
}
