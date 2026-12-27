package com.example.data

import android.content.Context
import android.net.Uri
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
import com.example.model.HudLayoutConfig
import com.example.model.OutfitStyle
import com.example.model.ProfileRankState
import com.example.model.RankTier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

private val Context.arenaDataStore by preferencesDataStore(name = "ar_arena_prefs")

class SettingsRepository(private val context: Context) {
    private object Keys {
        val PLAYER_ID = stringPreferencesKey("player_id")
        val PLAYER_NAME = stringPreferencesKey("player_name")
        val SELECTED_BG = stringPreferencesKey("selected_bg")
        val HAPTICS = booleanPreferencesKey("haptics")
        val LOOK_SENS = floatPreferencesKey("look_sensitivity")
        val SHOW_GRID = booleanPreferencesKey("show_arena_grid")
        val OUTFIT = stringPreferencesKey("outfit_style")
        val HAIR = stringPreferencesKey("hair_style")
        val SUIT_COLOR = intPreferencesKey("suit_color_idx")
        val ACCENT_COLOR = intPreferencesKey("accent_color_idx")
        val SKIN_TONE = intPreferencesKey("skin_tone_idx")
        val AVATAR_PATH = stringPreferencesKey("profile_avatar_path")
        val HUD_LAYOUT = stringPreferencesKey("hud_layout_v2")
        val RANK_TIER = stringPreferencesKey("rank_tier")
        val RANK_STARS = intPreferencesKey("rank_stars")
        val RANK_WINS = intPreferencesKey("rank_wins")
        val RANK_LOSSES = intPreferencesKey("rank_losses")
        val RANK_LOSS_STREAK = intPreferencesKey("rank_loss_streak")
        val BEST_SOLO_LEVEL = intPreferencesKey("best_solo_level")
        val BEST_SOLO_SCORE = intPreferencesKey("best_solo_score")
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
        val rankTier = runCatching {
            RankTier.valueOf(prefs[Keys.RANK_TIER] ?: "")
        }.getOrDefault(RankTier.BRONZE)
        val avatar = prefs[Keys.AVATAR_PATH]?.takeIf { path -> path.isNotBlank() && File(path).exists() }

        ArenaSettings(
            playerName = prefs[Keys.PLAYER_NAME]?.takeIf { it.isNotBlank() } ?: "STRIKER",
            selectedBackground = bg,
            useGyroTracking = false, // Phone-tilt aiming permanently disabled per user request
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
            profileAvatarPath = avatar,
            hudLayout = HudLayoutConfig.deserialize(prefs[Keys.HUD_LAYOUT]),
            rank = ProfileRankState(
                tier = rankTier,
                stars = (prefs[Keys.RANK_STARS] ?: 0).coerceAtLeast(0),
                wins = (prefs[Keys.RANK_WINS] ?: 0).coerceAtLeast(0),
                losses = (prefs[Keys.RANK_LOSSES] ?: 0).coerceAtLeast(0),
                consecutiveLosses = (prefs[Keys.RANK_LOSS_STREAK] ?: 0).coerceIn(0, 2),
            ),
            bestSoloLevel = (prefs[Keys.BEST_SOLO_LEVEL] ?: 1).coerceIn(1, 100),
            bestSoloScore = (prefs[Keys.BEST_SOLO_SCORE] ?: 0).coerceAtLeast(0),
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

    suspend fun copyAvatarFromPickerUri(uri: Uri): String? = withContext(Dispatchers.IO) {
        runCatching {
            val dest = File(context.filesDir, "profile_avatar_${System.currentTimeMillis()}.jpg")
            // Clean up previous avatar files to keep storage tidy
            context.filesDir.listFiles { f -> f.name.startsWith("profile_avatar_") }?.forEach { it.delete() }
            context.contentResolver.openInputStream(uri)?.use { input ->
                dest.outputStream().use { output -> input.copyTo(output) }
            } ?: return@withContext null
            dest.absolutePath
        }.getOrNull()
    }

    suspend fun updateSettings(settings: ArenaSettings) {
        val sanitizedName = settings.playerName.trim().uppercase().take(14).ifBlank { "STRIKER" }
        val app = settings.appearance
        val r = settings.rank
        context.arenaDataStore.edit { prefs ->
            prefs[Keys.PLAYER_NAME] = sanitizedName
            prefs[Keys.SELECTED_BG] = settings.selectedBackground.name
            prefs[Keys.HAPTICS] = settings.hapticsEnabled
            prefs[Keys.LOOK_SENS] = settings.lookSensitivity.coerceIn(0.4f, 2.2f)
            prefs[Keys.SHOW_GRID] = settings.showArenaGrid
            prefs[Keys.OUTFIT] = app.outfit.name
            prefs[Keys.HAIR] = app.hairStyle.name
            prefs[Keys.SUIT_COLOR] = app.suitColorIndex.coerceIn(0, CharacterAppearance.SUIT_PALETTE.lastIndex)
            prefs[Keys.ACCENT_COLOR] = app.accentColorIndex.coerceIn(0, CharacterAppearance.ACCENT_PALETTE.lastIndex)
            prefs[Keys.SKIN_TONE] = app.skinToneIndex.coerceIn(0, CharacterAppearance.SKIN_PALETTE.lastIndex)
            if (settings.profileAvatarPath != null) {
                prefs[Keys.AVATAR_PATH] = settings.profileAvatarPath
            } else {
                prefs.remove(Keys.AVATAR_PATH)
            }
            prefs[Keys.HUD_LAYOUT] = settings.hudLayout.serialize()
            prefs[Keys.RANK_TIER] = r.tier.name
            prefs[Keys.RANK_STARS] = r.stars
            prefs[Keys.RANK_WINS] = r.wins
            prefs[Keys.RANK_LOSSES] = r.losses
            prefs[Keys.RANK_LOSS_STREAK] = r.consecutiveLosses
            prefs[Keys.BEST_SOLO_LEVEL] = settings.bestSoloLevel.coerceIn(1, 100)
            prefs[Keys.BEST_SOLO_SCORE] = settings.bestSoloScore.coerceAtLeast(0)
        }
    }
}
