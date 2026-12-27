package com.example.model

enum class GameScreen {
    LAUNCH,
    MAIN_MENU,
    MODE_SELECT,
    LOBBY_BROWSER,
    ROOM_LOBBY,
    CUSTOMIZE,
    BACKGROUND_SELECT,
    PROFILE,
    HUD_CUSTOMIZE,
    WAITING_FOR_PLAYERS,
    GAMEPLAY,
    MATCH_RESULT,
}

enum class RankTier(val displayName: String, val colorHex: Long) {
    BRONZE("BRONZE", 0xFFCD7F32),
    SILVER("SILVER", 0xFFC0D0E0),
    GOLD("GOLD", 0xFFFFD54F),
    PLATINUM("PLATINUM", 0xFF5BF5D4),
    DIAMOND("DIAMOND", 0xFF00E5FF),
    MASTER("MASTER", 0xFFB388FF),
    GRANDMASTER("GRANDMASTER", 0xFFFF5252),
    LEGEND("LEGEND", 0xFFFFAB00),
}

data class ProfileRankState(
    val tier: RankTier = RankTier.BRONZE,
    val stars: Int = 0, // 0..2 stars per tier; 3rd star promotes to next tier
    val wins: Int = 0,
    val losses: Int = 0,
    val consecutiveLosses: Int = 0,
) {
    fun applyWin(): Pair<ProfileRankState, String> {
        val nextWins = wins + 1
        return if (tier == RankTier.LEGEND) {
            copy(stars = stars + 1, wins = nextWins, consecutiveLosses = 0) to "RANK UP! LEGEND ★${stars + 1}"
        } else {
            val nextIdx = (tier.ordinal + 1).coerceAtMost(RankTier.entries.lastIndex)
            val nextTier = RankTier.entries[nextIdx]
            copy(tier = nextTier, stars = nextIdx, wins = nextWins, consecutiveLosses = 0) to "RANK UP! ${nextTier.displayName}"
        }
    }

    fun applyLoss(): Pair<ProfileRankState, String> {
        val nextLosses = losses + 1
        val nextStreak = consecutiveLosses + 1
        return if (nextStreak >= 2) {
            val prevIdx = (tier.ordinal - 1).coerceAtLeast(0)
            val prevTier = RankTier.entries[prevIdx]
            val dropped = prevTier != tier
            copy(
                tier = prevTier,
                stars = if (tier == RankTier.LEGEND && stars > prevIdx) stars - 1 else prevIdx,
                losses = nextLosses,
                consecutiveLosses = 0,
            ) to if (dropped) "2 LOSSES! RANK DOWN → ${prevTier.displayName}" else "2 LOSSES! AT ${prevTier.displayName}"
        } else {
            copy(losses = nextLosses, consecutiveLosses = nextStreak) to "LOSS STREAK 1/2 (1 MORE = DERANK)"
        }
    }
}

enum class HudControlId(val displayName: String) {
    MOVE_PAD("JOYSTICK"),
    AIM_PAD("AIM"),
    FIRE("FIRE"),
    PULSE("PULSE"),
    SHIELD("SHLD"),
    RELOAD("RLD"),
    JUMP("JUMP"),
    EMOTE("TAUNT"),
    INTERACT("USE"),
}

data class HudControlConfig(
    val xNorm: Float, // 0..1 fraction of screen width (center)
    val yNorm: Float, // 0..1 fraction of screen height (center)
    val scale: Float = 1.0f, // 0.6..1.6 multiplier
)

data class HudLayoutConfig(
    val controls: Map<HudControlId, HudControlConfig> = defaultControls(),
) {
    fun get(id: HudControlId): HudControlConfig =
        controls[id] ?: defaultControls().getValue(id)

    fun withControl(id: HudControlId, cfg: HudControlConfig): HudLayoutConfig =
        copy(
            controls = controls + (
                id to HudControlConfig(
                    xNorm = cfg.xNorm.coerceIn(0.06f, 0.94f),
                    yNorm = cfg.yNorm.coerceIn(0.14f, 0.92f),
                    scale = cfg.scale.coerceIn(0.6f, 1.6f),
                )
            ),
        )

    fun serialize(): String = HudControlId.entries.joinToString(";") { id ->
        val c = get(id)
        "${id.name}:${c.xNorm}:${c.yNorm}:${c.scale}"
    }

    companion object {
        fun defaultControls(): Map<HudControlId, HudControlConfig> = mapOf(
            HudControlId.MOVE_PAD to HudControlConfig(0.13f, 0.74f, 1.0f),
            HudControlId.AIM_PAD to HudControlConfig(0.70f, 0.72f, 1.0f),
            HudControlId.FIRE to HudControlConfig(0.90f, 0.76f, 1.05f),
            HudControlId.PULSE to HudControlConfig(0.79f, 0.78f, 1.0f),
            HudControlId.SHIELD to HudControlConfig(0.71f, 0.78f, 1.0f),
            HudControlId.RELOAD to HudControlConfig(0.79f, 0.61f, 1.0f),
            HudControlId.JUMP to HudControlConfig(0.65f, 0.61f, 1.0f),
            HudControlId.EMOTE to HudControlConfig(0.72f, 0.61f, 1.0f),
            HudControlId.INTERACT to HudControlConfig(0.50f, 0.78f, 1.0f),
        )

        fun default(): HudLayoutConfig = HudLayoutConfig(defaultControls())

        fun deserialize(raw: String?): HudLayoutConfig {
            if (raw.isNullOrBlank()) return default()
            val map = defaultControls().toMutableMap()
            raw.split(";").forEach { entry ->
                val parts = entry.split(":")
                if (parts.size == 4) {
                    val id = runCatching { HudControlId.valueOf(parts[0]) }.getOrNull() ?: return@forEach
                    val x = parts[1].toFloatOrNull() ?: return@forEach
                    val y = parts[2].toFloatOrNull() ?: return@forEach
                    val s = parts[3].toFloatOrNull() ?: return@forEach
                    map[id] = HudControlConfig(
                        xNorm = x.coerceIn(0.06f, 0.94f),
                        yNorm = y.coerceIn(0.14f, 0.92f),
                        scale = s.coerceIn(0.6f, 1.6f),
                    )
                }
            }
            return HudLayoutConfig(map)
        }
    }
}

enum class ArenaBackground(
    val displayName: String,
    val subtitle: String,
    val gridColorHex: Long,
    val skyTintHex: Long,
    val floorTintHex: Long,
    val isProcedural: Boolean = false,
) {
    CYBER_CITY(
        displayName = "CYBER CITY",
        subtitle = "Neon Rooftop Skyline",
        gridColorHex = 0xFF00E5FF,
        skyTintHex = 0x33040B1A,
        floorTintHex = 0x66040A18,
    ),
    DESERT_RUINS(
        displayName = "DESERT CANYON",
        subtitle = "Sunset Sandstone Arena",
        gridColorHex = 0xFFFFB74D,
        skyTintHex = 0x22261004,
        floorTintHex = 0x55221208,
    ),
    ARCTIC_BASE(
        displayName = "ARCTIC AURORA",
        subtitle = "Glacier Research Deck",
        gridColorHex = 0xFF5BF5D4,
        skyTintHex = 0x22041522,
        floorTintHex = 0x55061B2A,
    ),
    TWILIGHT_ARENA(
        displayName = "TWILIGHT DECK",
        subtitle = "Holographic Courtyard",
        gridColorHex = 0xFF38BDF8,
        skyTintHex = 0x33050A14,
        floorTintHex = 0x66060D1E,
    ),
    INDUSTRIAL_VAULT(
        displayName = "STEEL VAULT",
        subtitle = "Night Training Bay",
        gridColorHex = 0xFF22E58B,
        skyTintHex = 0x33040914,
        floorTintHex = 0x66060C18,
    ),
    NEON_MATRIX(
        displayName = "NEON MATRIX",
        subtitle = "Synthwave Grid Realm",
        gridColorHex = 0xFFFF4DA6,
        skyTintHex = 0xFF0A0320,
        floorTintHex = 0xFF16042E,
        isProcedural = true,
    ),
}

enum class OutfitStyle(val displayName: String, val tag: String) {
    RONIN("RONIN", "Samurai Coat"),
    STRIKER("STRIKER", "Tactical Suit"),
    VALKYRIE("VALKYRIE", "Winged Jacket"),
    MECHA("MECHA", "Heavy Exo"),
    PHANTOM("PHANTOM", "Ninja Cloak"),
    VANGUARD("VANGUARD", "Street Tech"),
}

enum class HairStyle(val displayName: String) {
    SPIKY("SPIKY"),
    HELMET("HELMET"),
    HOOD("HOOD"),
    HORNS("CYBER HORNS"),
    CAP("VISOR CAP"),
    CROWN("HALO"),
}

data class CharacterAppearance(
    val outfit: OutfitStyle = OutfitStyle.RONIN,
    val hairStyle: HairStyle = HairStyle.SPIKY,
    val suitColorIndex: Int = 0,
    val accentColorIndex: Int = 0,
    val skinToneIndex: Int = 1,
) {
    companion object {
        val SUIT_PALETTE = listOf(
            0xFF1B2B44L, // Midnight Navy
            0xFF2B1B3DL, // Royal Indigo
            0xFF3D1A22L, // Crimson Armor
            0xFF14352CL, // Emerald Stealth
            0xFF2F2F38L, // Gunmetal Slate
            0xFFEAF2FFL, // Arctic White
            0xFF3E2C1AL, // Desert Bronze
            0xFF121620L, // Obsidian Black
        )
        val SUIT_NAMES = listOf(
            "Navy", "Indigo", "Crimson", "Emerald", "Slate", "White", "Bronze", "Onyx",
        )

        val ACCENT_PALETTE = listOf(
            0xFF00E5FFL, // Electric Cyan
            0xFFFF5252L, // Flame Red
            0xFFFFC400L, // Solar Gold
            0xFF22E58BL, // Neon Green
            0xFFB388FFL, // Violet Nova
            0xFFFF4DA6L, // Sakura Pink
            0xFFFF9100L, // Blaze Orange
            0xFFFFFFFFL, // Pure White
        )
        val ACCENT_NAMES = listOf(
            "Cyan", "Red", "Gold", "Green", "Violet", "Sakura", "Orange", "White",
        )

        val SKIN_PALETTE = listOf(
            0xFFFFE0CBL, // Fair
            0xFFF1C29BL, // Warm
            0xFFD99F72L, // Tan
            0xFFAC734AL, // Deep
        )
    }
}

enum class HitZone(val label: String, val damage: Int) {
    HEAD("HEADSHOT", 200),
    BODY("BODY", 30),
    ARM("ARM", 25),
    LEG("LEG", 25),
}

enum class GameMode(
    val displayLabel: String,
    val maxPlayers: Int,
    val maxPerTeam: Int,
    val targetKills: Int,
    val durationSeconds: Int,
    val description: String,
) {
    ONE_V_ONE(
        displayLabel = "1 vs 1",
        maxPlayers = 2,
        maxPerTeam = 1,
        targetKills = 8,
        durationSeconds = 120,
        description = "Precision duel • 2 players • First to 8 KO",
    ),
    TWO_V_TWO(
        displayLabel = "2 vs 2",
        maxPlayers = 4,
        maxPerTeam = 2,
        targetKills = 16,
        durationSeconds = 180,
        description = "Tactical squad • 4 players • First to 16 KO",
    ),
    FOUR_V_FOUR(
        displayLabel = "4 vs 4",
        maxPlayers = 8,
        maxPerTeam = 4,
        targetKills = 28,
        durationSeconds = 240,
        description = "Arena skirmish • 8 players • First to 28 KO",
    ),
    CUSTOM(
        displayLabel = "CUSTOM",
        maxPlayers = 12,
        maxPerTeam = 6,
        targetKills = 40,
        durationSeconds = 300,
        description = "Up to 12 players • Flexible team balance",
    ),
}

enum class Team(val label: String) {
    ALPHA("ALPHA"),
    OMEGA("OMEGA"),
    UNASSIGNED("SPEC");

    fun opposite(): Team = when (this) {
        ALPHA -> OMEGA
        OMEGA -> ALPHA
        UNASSIGNED -> ALPHA
    }
}

enum class PlayerActionAnim {
    IDLE,
    MOVE,
    FIRE,
    PULSE,
    SHIELD,
    RELOAD,
    HIT,
    EMOTE,
    JUMP,
    RESPAWNING,
}

data class PlayerState(
    val id: String,
    val name: String,
    val team: Team = Team.ALPHA,
    val x: Float = 0f,
    val y: Float = 0f,
    val z: Float = 0f,
    val yaw: Float = 0f,
    val pitch: Float = 0f,
    val health: Int = MAX_HEALTH,
    val maxHealth: Int = MAX_HEALTH,
    val shieldActive: Boolean = false,
    val shieldCooldownSec: Float = 0f,
    val pulseCooldownSec: Float = 0f,
    val ammo: Int = MAX_AMMO,
    val maxAmmo: Int = MAX_AMMO,
    val isReloading: Boolean = false,
    val reloadProgress: Float = 0f,
    val score: Int = 0,
    val kills: Int = 0,
    val deaths: Int = 0,
    val isAlive: Boolean = true,
    val respawnRemainingSec: Float = 0f,
    val isHost: Boolean = false,
    val isConnected: Boolean = true,
    val isTargetDrone: Boolean = false,
    val isLocal: Boolean = false,
    val animState: PlayerActionAnim = PlayerActionAnim.IDLE,
    val animTimer: Float = 0f,
    val pingMs: Int = 0,
    val appearance: CharacterAppearance = CharacterAppearance(),
    val aiFireCooldownSec: Float = 1.8f,
    val aiStrafeDir: Float = 1f,
    val aiStrafeTimerSec: Float = 1.4f,
    val isBoss: Boolean = false,
    val isFinalBoss: Boolean = false,
    val bossScale: Float = 1.0f,
    val bossTitle: String? = null,
) {
    companion object {
        const val MAX_HEALTH = 200
        const val MAX_AMMO = 12
        const val RELOAD_DURATION_SEC = 1.4f
        const val RESPAWN_DURATION_SEC = 3.5f
        const val PULSE_COOLDOWN_SEC = 5.5f
        const val SHIELD_COOLDOWN_SEC = 8.0f
        const val SHIELD_ACTIVE_SEC = 2.6f
        const val SOLO_MAX_LIVES = 3
    }
}

data class DiscoveredRoom(
    val roomCode: String,
    val hostName: String,
    val hostIp: String,
    val tcpPort: Int,
    val mode: GameMode,
    val background: ArenaBackground = ArenaBackground.CYBER_CITY,
    val playerCount: Int,
    val maxPlayers: Int,
    val inMatch: Boolean = false,
    val lastSeenMs: Long = System.currentTimeMillis(),
)

data class ArenaObstacle(
    val id: String,
    val x: Float,
    val z: Float,
    val width: Float,
    val height: Float,
    val depth: Float,
    val accentTeam: Team = Team.UNASSIGNED,
    val isSolidWall: Boolean = true,
)

data class ArenaBeacon(
    val x: Float = 0f,
    val z: Float = 0f,
    val radius: Float = 2.4f,
    val ownerTeam: Team = Team.UNASSIGNED,
    val captureProgress: Float = 0f,
    val capturingPlayerId: String? = null,
)

data class ProjectileState(
    val id: String,
    val ownerId: String,
    val team: Team,
    val x: Float,
    val y: Float,
    val z: Float,
    val vx: Float,
    val vy: Float,
    val vz: Float,
    val isPulse: Boolean = false,
    val lifeSec: Float = 1.4f,
)

data class FloatingHitText(
    val id: String,
    val x: Float,
    val y: Float,
    val z: Float,
    val text: String,
    val isCrit: Boolean = false,
    val isHeal: Boolean = false,
    val lifeSec: Float = 1.0f,
)

data class KillFeedEntry(
    val id: String,
    val killerName: String,
    val killerTeam: Team,
    val victimName: String,
    val victimTeam: Team,
    val method: String = "BODY",
    val createdAtMs: Long = System.currentTimeMillis(),
)

enum class TrackingQuality(val label: String) {
    LOCKED("GYRO ON"),
    TOUCH("TOUCH AIM"),
    CALIBRATING("READY"),
}

data class ViewTelemetry(
    val hasGyroscope: Boolean = false,
    val trackingQuality: TrackingQuality = TrackingQuality.TOUCH,
    val cameraYawDeg: Float = 0f,
    val cameraPitchDeg: Float = 0f,
    val cameraRollDeg: Float = 0f,
)

enum class NetworkRole {
    NONE,
    HOST,
    CLIENT,
    SOLO_ARENA,
}

enum class NetworkStatus(val label: String) {
    OFFLINE("SOLO ARENA"),
    HOSTING("LAN HOST"),
    CONNECTING("CONNECTING"),
    CONNECTED("CONNECTED"),
    RECONNECTING("RECONNECTING"),
    HOST_MIGRATED("HOST MIGRATED"),
    ERROR("DISCONNECTED"),
}

data class ArenaSettings(
    val playerName: String = "STRIKER",
    val selectedBackground: ArenaBackground = ArenaBackground.CYBER_CITY,
    val useGyroTracking: Boolean = false,
    val hapticsEnabled: Boolean = true,
    val lookSensitivity: Float = 1.0f,
    val showArenaGrid: Boolean = true,
    val appearance: CharacterAppearance = CharacterAppearance(),
    val profileAvatarPath: String? = null,
    val hudLayout: HudLayoutConfig = HudLayoutConfig.default(),
    val rank: ProfileRankState = ProfileRankState(),
    val bestSoloLevel: Int = 1,
    val bestSoloScore: Int = 0,
)

data class MatchResultSummary(
    val winningTeam: Team,
    val alphaScore: Int,
    val omegaScore: Int,
    val durationPlayedSec: Int,
    val mode: GameMode,
    val mvpName: String,
    val mvpTeam: Team,
    val standings: List<PlayerState>,
    val isSoloMode: Boolean = false,
    val isGameOver: Boolean = false,
    val isChampionVictory: Boolean = false,
    val waveReached: Int = 1,
    val soloKills: Int = 0,
    val soloScore: Int = 0,
    val rankUpdateMessage: String? = null,
)

data class GameUiState(
    val screen: GameScreen = GameScreen.LAUNCH,
    val previousScreen: GameScreen? = null,
    val settings: ArenaSettings = ArenaSettings(),
    val localPlayerId: String = "",
    val localIpAddress: String = "0.0.0.0",
    val selectedMode: GameMode = GameMode.TWO_V_TWO,
    val activeBackground: ArenaBackground = ArenaBackground.CYBER_CITY,
    val roomCode: String = "",
    val hostIp: String = "",
    val networkRole: NetworkRole = NetworkRole.NONE,
    val networkStatus: NetworkStatus = NetworkStatus.OFFLINE,
    val discoveredRooms: List<DiscoveredRoom> = emptyList(),
    val isScanningRooms: Boolean = false,
    val players: List<PlayerState> = emptyList(),
    val obstacles: List<ArenaObstacle> = emptyList(),
    val beacon: ArenaBeacon = ArenaBeacon(),
    val projectiles: List<ProjectileState> = emptyList(),
    val hitTexts: List<FloatingHitText> = emptyList(),
    val killFeed: List<KillFeedEntry> = emptyList(),
    val alphaScore: Int = 0,
    val omegaScore: Int = 0,
    val matchTimeRemainingSec: Int = 180,
    val isMatchActive: Boolean = false,
    val isPaused: Boolean = false,
    val showPlayerListOverlay: Boolean = false,
    val showSettingsDialog: Boolean = false,
    val showMapPickerInGame: Boolean = false,
    val showSoloChallengeIntro: Boolean = false,
    val viewTelemetry: ViewTelemetry = ViewTelemetry(),
    val hitmarkerAlpha: Float = 0f,
    val hitmarkerIsCrit: Boolean = false,
    val damageVignetteAlpha: Float = 0f,
    val muzzleFlashAlpha: Float = 0f,
    val isNearBeacon: Boolean = false,
    val isBehindCover: Boolean = false,
    val waveNumber: Int = 1,
    val waveKillsRemaining: Int = 2,
    val totalWaveKills: Int = 0,
    val soloLivesRemaining: Int = PlayerState.SOLO_MAX_LIVES,
    val soloMaxLives: Int = PlayerState.SOLO_MAX_LIVES,
    val isSoloGameOver: Boolean = false,
    val isBossLevel: Boolean = false,
    val isFinalBossVictory: Boolean = false,
    val threatLevel: Int = 1,
    val aiDamageCurrent: Int = 14,
    val soloElapsedSec: Int = 0,
    val waveBannerText: String? = null,
    val bannerMessage: String? = null,
    val errorMessage: String? = null,
    val matchResult: MatchResultSummary? = null,
) {
    val localPlayer: PlayerState?
        get() = players.firstOrNull { it.id == localPlayerId }

    val canChangeBackground: Boolean
        get() = networkRole == NetworkRole.HOST ||
            networkRole == NetworkRole.SOLO_ARENA ||
            networkRole == NetworkRole.NONE
}
