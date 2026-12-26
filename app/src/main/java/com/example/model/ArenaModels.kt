package com.example.model

enum class GameScreen {
    LAUNCH,
    MAIN_MENU,
    MODE_SELECT,
    LOBBY_BROWSER,
    ROOM_LOBBY,
    AR_PERMISSION,
    AR_CALIBRATION,
    WAITING_FOR_PLAYERS,
    GAMEPLAY,
    MATCH_RESULT,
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
) {
    companion object {
        const val MAX_HEALTH = 200
        const val MAX_AMMO = 12
        const val RELOAD_DURATION_SEC = 1.4f
        const val RESPAWN_DURATION_SEC = 4.0f
        const val PULSE_COOLDOWN_SEC = 5.5f
        const val SHIELD_COOLDOWN_SEC = 8.0f
        const val SHIELD_ACTIVE_SEC = 2.6f
    }
}

data class DiscoveredRoom(
    val roomCode: String,
    val hostName: String,
    val hostIp: String,
    val tcpPort: Int,
    val mode: GameMode,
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
)

data class ArenaBeacon(
    val x: Float = 0f,
    val z: Float = 0f,
    val radius: Float = 2.4f,
    val ownerTeam: Team = Team.UNASSIGNED,
    val captureProgress: Float = 0f, // -1 (Omega) .. 0 (Neutral) .. +1 (Alpha)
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
    val lifeSec: Float = 0.9f,
)

data class KillFeedEntry(
    val id: String,
    val killerName: String,
    val killerTeam: Team,
    val victimName: String,
    val victimTeam: Team,
    val method: String = "BLAST",
    val createdAtMs: Long = System.currentTimeMillis(),
)

enum class TrackingQuality(val label: String) {
    CALIBRATING("CALIBRATING"),
    TRACKED("LOCKED"),
    LIMITED("LIMITED"),
    SIMULATED("SIM AR"),
}

data class ArTelemetry(
    val hasCameraPermission: Boolean = false,
    val isCameraHardwareAvailable: Boolean = true,
    val isCameraStreaming: Boolean = false,
    val isArCoreInstalled: Boolean = false,
    val hasGyroscope: Boolean = false,
    val isSimulatedMode: Boolean = false,
    val isCalibrated: Boolean = false,
    val calibrationProgress: Float = 0f,
    val trackingQuality: TrackingQuality = TrackingQuality.CALIBRATING,
    val cameraYawDeg: Float = 0f,
    val cameraPitchDeg: Float = 0f,
    val cameraRollDeg: Float = 0f,
    val anchorOffsetYawDeg: Float = 0f,
    val anchorOffsetPitchDeg: Float = 0f,
    val cameraErrorMessage: String? = null,
)

enum class NetworkRole {
    NONE,
    HOST,
    CLIENT,
    CALIBRATION_LAB,
}

enum class NetworkStatus(val label: String) {
    OFFLINE("OFFLINE"),
    HOSTING("LAN HOST"),
    CONNECTING("CONNECTING"),
    CONNECTED("CONNECTED"),
    RECONNECTING("RECONNECTING"),
    HOST_MIGRATED("HOST MIGRATED"),
    ERROR("DISCONNECTED"),
}

data class ArenaSettings(
    val playerName: String = "STRIKER",
    val simulatedAr: Boolean = false,
    val useGyroTracking: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val lookSensitivity: Float = 1.0f,
    val showArenaGrid: Boolean = true,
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
)

data class GameUiState(
    val screen: GameScreen = GameScreen.LAUNCH,
    val previousScreen: GameScreen? = null,
    val settings: ArenaSettings = ArenaSettings(),
    val localPlayerId: String = "",
    val localIpAddress: String = "0.0.0.0",
    val selectedMode: GameMode = GameMode.TWO_V_TWO,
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
    val arTelemetry: ArTelemetry = ArTelemetry(),
    val hitmarkerAlpha: Float = 0f,
    val damageVignetteAlpha: Float = 0f,
    val muzzleFlashAlpha: Float = 0f,
    val isNearBeacon: Boolean = false,
    val bannerMessage: String? = null,
    val errorMessage: String? = null,
    val matchResult: MatchResultSummary? = null,
) {
    val localPlayer: PlayerState?
        get() = players.firstOrNull { it.id == localPlayerId }

    val activeEnemyCount: Int
        get() {
            val localTeam = localPlayer?.team ?: return 0
            return players.count { it.team != localTeam && it.isAlive }
        }
}
