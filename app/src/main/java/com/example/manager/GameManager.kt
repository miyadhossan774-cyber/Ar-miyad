package com.example.manager

import android.app.Application
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.SettingsRepository
import com.example.model.ArenaBeacon
import com.example.model.ArenaSettings
import com.example.model.DiscoveredRoom
import com.example.model.FloatingHitText
import com.example.model.GameMode
import com.example.model.GameScreen
import com.example.model.GameUiState
import com.example.model.KillFeedEntry
import com.example.model.NetworkRole
import com.example.model.NetworkStatus
import com.example.model.PlayerActionAnim
import com.example.model.PlayerState
import com.example.model.ProjectileState
import com.example.model.Team
import com.example.model.TrackingQuality
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONObject
import kotlin.math.hypot

/**
 * Central MVVM GameManager tying together ARManager, CameraManager helpers,
 * NetworkManager, LobbyManager, TeamManager, HealthManager, PlayerManager,
 * MatchManager, and DataStore preferences.
 */
class GameManager(application: Application) : AndroidViewModel(application), NetworkEventListener {
    private val appContext = application.applicationContext
    private val settingsRepo = SettingsRepository(appContext)

    val arManager = ARManager(appContext)
    val cameraManager = CameraManager(appContext)
    private val teamManager = TeamManager()
    private val healthManager = HealthManager()
    private val playerManager = PlayerManager()
    private val matchManager = MatchManager(healthManager, teamManager)
    private val lobbyManager = LobbyManager()
    private val networkManager = NetworkManager(appContext, viewModelScope, this)

    private val _uiState = MutableStateFlow(
        GameUiState(
            obstacles = matchManager.buildDefaultObstacles(),
        ),
    )
    val uiState: StateFlow<GameUiState> = _uiState.asStateFlow()

    @Volatile
    private var joyInputX = 0f
    @Volatile
    private var joyInputY = 0f
    private var gameLoopJob: Job? = null
    private var pruneRoomsJob: Job? = null
    private var matchElapsedSec = 0f
    private var secondAccumulator = 0f
    private var netBroadcastAccumulator = 0f
    private var clientInputAccumulator = 0f
    private var postCalibrationTarget: GameScreen = GameScreen.WAITING_FOR_PLAYERS

    init {
        viewModelScope.launch {
            val pid = settingsRepo.getOrCreatePlayerId()
            val localIp = networkManager.resolveLocalIpv4()
            _uiState.update { state ->
                state.copy(
                    localPlayerId = pid,
                    localIpAddress = localIp,
                    arTelemetry = state.arTelemetry.copy(
                        hasCameraPermission = cameraManager.hasCameraPermission(),
                        isCameraHardwareAvailable = cameraManager.hasRearCameraHardware(),
                        isArCoreInstalled = arManager.isArCoreInstalled(),
                        hasGyroscope = arManager.hasGyroscopeSensor(),
                    ),
                )
            }
            settingsRepo.settingsFlow.collect { saved ->
                arManager.useGyro = saved.useGyroTracking
                arManager.simulatedMode = saved.simulatedAr
                _uiState.update { state ->
                    state.copy(
                        settings = saved,
                        players = state.players.map { p ->
                            if (p.id == state.localPlayerId) p.copy(name = saved.playerName) else p
                        },
                        arTelemetry = state.arTelemetry.copy(
                            isSimulatedMode = saved.simulatedAr,
                            trackingQuality = if (saved.simulatedAr) TrackingQuality.SIMULATED
                            else arManager.getTrackingQuality(),
                        ),
                    )
                }
            }
        }
        startSimulationLoop()
    }

    // ─── Navigation & Menu Flow ──────────────────────────────────────────────

    fun navigateTo(screen: GameScreen) {
        _uiState.update { it.copy(previousScreen = it.screen, screen = screen, errorMessage = null) }
        if (screen == GameScreen.LOBBY_BROWSER) {
            refreshLocalIp()
            networkManager.startDiscoveryListener()
            startRoomPruneTicker()
            _uiState.update { it.copy(isScanningRooms = true) }
        } else {
            networkManager.stopDiscoveryListener()
            pruneRoomsJob?.cancel()
            _uiState.update { it.copy(isScanningRooms = false) }
        }
    }

    fun handleBack(): Boolean {
        val current = _uiState.value
        if (current.showSettingsDialog) {
            setSettingsDialogVisible(false)
            return true
        }
        if (current.showPlayerListOverlay) {
            setPlayerListVisible(false)
            return true
        }
        if (current.isPaused && current.screen == GameScreen.GAMEPLAY) {
            setPaused(false)
            return true
        }

        return when (current.screen) {
            GameScreen.LAUNCH -> false
            GameScreen.MAIN_MENU -> false
            GameScreen.MODE_SELECT -> {
                navigateTo(GameScreen.MAIN_MENU); true
            }
            GameScreen.LOBBY_BROWSER -> {
                navigateTo(GameScreen.MAIN_MENU); true
            }
            GameScreen.ROOM_LOBBY, GameScreen.WAITING_FOR_PLAYERS -> {
                leaveRoomToMenu(); true
            }
            GameScreen.AR_PERMISSION, GameScreen.AR_CALIBRATION -> {
                if (current.networkRole == NetworkRole.CALIBRATION_LAB) {
                    leaveRoomToMenu()
                } else {
                    navigateTo(GameScreen.ROOM_LOBBY)
                }
                true
            }
            GameScreen.GAMEPLAY -> {
                setPaused(true); true
            }
            GameScreen.MATCH_RESULT -> {
                returnToLobby(); true
            }
        }
    }

    fun enterMainMenuFromLaunch() {
        refreshLocalIp()
        navigateTo(GameScreen.MAIN_MENU)
    }

    fun selectModeAndCreateRoom(mode: GameMode) {
        val localIp = networkManager.resolveLocalIpv4()
        val code = NetworkProtocol.generateRoomCode(localIp)
        val state = _uiState.value
        val (sx, sz, syaw) = teamManager.computeSpawnPose(Team.ALPHA, 0)
        val hostPlayer = PlayerState(
            id = state.localPlayerId,
            name = state.settings.playerName,
            team = Team.ALPHA,
            x = sx,
            z = sz,
            yaw = syaw,
            isHost = true,
            isLocal = true,
        )

        _uiState.update {
            it.copy(
                selectedMode = mode,
                roomCode = code,
                hostIp = localIp,
                localIpAddress = localIp,
                networkRole = NetworkRole.HOST,
                networkStatus = NetworkStatus.HOSTING,
                players = listOf(hostPlayer),
                alphaScore = 0,
                omegaScore = 0,
                matchTimeRemainingSec = mode.durationSeconds,
                isMatchActive = false,
                beacon = ArenaBeacon(),
                projectiles = emptyList(),
                hitTexts = emptyList(),
                killFeed = emptyList(),
                screen = GameScreen.ROOM_LOBBY,
                errorMessage = null,
            )
        }

        networkManager.startHostServer {
            val s = _uiState.value
            DiscoveredRoom(
                roomCode = s.roomCode,
                hostName = s.settings.playerName,
                hostIp = s.localIpAddress,
                tcpPort = NetworkProtocol.TCP_GAME_PORT,
                mode = s.selectedMode,
                playerCount = s.players.size,
                maxPlayers = s.selectedMode.maxPlayers,
                inMatch = s.isMatchActive,
            )
        }
    }

    fun startCalibrationLab() {
        val state = _uiState.value
        val (sx, sz, syaw) = teamManager.computeSpawnPose(Team.ALPHA, 0)
        val local = PlayerState(
            id = state.localPlayerId,
            name = state.settings.playerName,
            team = Team.ALPHA,
            x = sx,
            z = sz,
            yaw = syaw,
            isHost = true,
            isLocal = true,
        )
        postCalibrationTarget = GameScreen.GAMEPLAY
        _uiState.update {
            it.copy(
                selectedMode = GameMode.ONE_V_ONE,
                roomCode = "LAB",
                networkRole = NetworkRole.CALIBRATION_LAB,
                networkStatus = NetworkStatus.OFFLINE,
                players = listOf(local) + matchManager.buildCalibrationDrones(),
                alphaScore = 0,
                omegaScore = 0,
                matchTimeRemainingSec = 300,
                isMatchActive = true,
                isPaused = false,
                beacon = ArenaBeacon(),
                projectiles = emptyList(),
                hitTexts = emptyList(),
                killFeed = emptyList(),
                errorMessage = null,
            )
        }
        arManager.resetCalibration()
        beginArSetupFlow(GameScreen.GAMEPLAY)
    }

    fun joinDiscoveredRoom(room: DiscoveredRoom) {
        val state = _uiState.value
        _uiState.update {
            it.copy(
                roomCode = room.roomCode,
                hostIp = room.hostIp,
                selectedMode = room.mode,
                networkRole = NetworkRole.CLIENT,
                networkStatus = NetworkStatus.CONNECTING,
                errorMessage = null,
            )
        }
        networkManager.connectToHost(
            hostIp = room.hostIp,
            tcpPort = room.tcpPort,
            playerId = state.localPlayerId,
            playerName = state.settings.playerName,
            roomCode = room.roomCode,
            requestedMode = room.mode,
        )
    }

    fun joinByCodeOrIp(input: String) {
        val target = lobbyManager.resolveJoinTarget(input)
        if (target == null) {
            _uiState.update {
                it.copy(errorMessage = "Room code not found on LAN. Enter host IP (e.g. 192.168.43.1) or wait for discovery.")
            }
            return
        }
        joinDiscoveredRoom(target)
    }

    fun switchLocalTeam(targetTeam: Team) {
        val state = _uiState.value
        if (!teamManager.canSwitchTeam(state.players, state.localPlayerId, targetTeam, state.selectedMode)) {
            _uiState.update { it.copy(bannerMessage = "${targetTeam.label} team is full for ${state.selectedMode.displayLabel}.") }
            return
        }
        when (state.networkRole) {
            NetworkRole.HOST -> {
                _uiState.update { s ->
                    s.copy(
                        players = s.players.map {
                            if (it.id == s.localPlayerId) it.copy(team = targetTeam) else it
                        },
                    )
                }
                broadcastSnapshotNow()
            }
            NetworkRole.CLIENT -> {
                networkManager.sendToHost(
                    NetworkProtocol.encodeSimple(NetworkProtocol.TYPE_TEAM_SWITCH) {
                        put("playerId", state.localPlayerId)
                        put("team", targetTeam.name)
                    },
                )
            }
            else -> Unit
        }
    }

    fun requestStartMatch() {
        val state = _uiState.value
        if (state.networkRole == NetworkRole.HOST) {
            val spawnedPlayers = state.players.mapIndexed { idx, p ->
                val (sx, sz, syaw) = teamManager.computeSpawnPose(p.team, idx)
                p.copy(
                    x = sx,
                    z = sz,
                    yaw = syaw,
                    health = PlayerState.MAX_HEALTH,
                    ammo = PlayerState.MAX_AMMO,
                    isAlive = true,
                    score = 0,
                    kills = 0,
                    deaths = 0,
                    isReloading = false,
                    shieldActive = false,
                    respawnRemainingSec = 0f,
                    animState = PlayerActionAnim.IDLE,
                )
            }
            matchElapsedSec = 0f
            _uiState.update {
                it.copy(
                    players = spawnedPlayers,
                    alphaScore = 0,
                    omegaScore = 0,
                    matchTimeRemainingSec = it.selectedMode.durationSeconds,
                    isMatchActive = true,
                    isPaused = false,
                    beacon = ArenaBeacon(),
                    projectiles = emptyList(),
                    hitTexts = emptyList(),
                    killFeed = emptyList(),
                )
            }
            networkManager.broadcastToClients(
                NetworkProtocol.encodeSimple(NetworkProtocol.TYPE_START_MATCH) {
                    put("mode", state.selectedMode.name)
                    put("tLeft", state.selectedMode.durationSeconds)
                },
            )
            broadcastSnapshotNow()
            beginArSetupFlow(GameScreen.GAMEPLAY)
        } else {
            beginArSetupFlow(GameScreen.WAITING_FOR_PLAYERS)
        }
    }

    fun beginArSetupFlow(destinationAfterCalibration: GameScreen) {
        postCalibrationTarget = destinationAfterCalibration
        val hasCam = cameraManager.hasCameraPermission()
        val hasHw = cameraManager.hasRearCameraHardware()
        val sim = _uiState.value.settings.simulatedAr
        _uiState.update {
            it.copy(
                arTelemetry = it.arTelemetry.copy(
                    hasCameraPermission = hasCam,
                    isCameraHardwareAvailable = hasHw,
                    isSimulatedMode = sim || !hasHw,
                ),
            )
        }
        arManager.resetCalibration()
        if (sim || (hasCam && hasHw)) {
            arManager.simulatedMode = sim || !hasHw
            arManager.startTracking()
            navigateTo(GameScreen.AR_CALIBRATION)
        } else {
            navigateTo(GameScreen.AR_PERMISSION)
        }
    }

    fun onCameraPermissionResult(granted: Boolean) {
        val hw = cameraManager.hasRearCameraHardware()
        val useSim = !granted || !hw
        arManager.simulatedMode = useSim
        arManager.startTracking()
        _uiState.update {
            it.copy(
                arTelemetry = it.arTelemetry.copy(
                    hasCameraPermission = granted,
                    isCameraHardwareAvailable = hw,
                    isSimulatedMode = useSim,
                    cameraErrorMessage = if (!granted) "Simulated AR active (camera permission skipped)." else null,
                ),
            )
        }
        navigateTo(GameScreen.AR_CALIBRATION)
    }

    fun selectSimulatedArModeAndCalibrate() {
        arManager.simulatedMode = true
        arManager.startTracking()
        _uiState.update {
            it.copy(
                settings = it.settings.copy(simulatedAr = true),
                arTelemetry = it.arTelemetry.copy(
                    isSimulatedMode = true,
                    trackingQuality = TrackingQuality.SIMULATED,
                ),
            )
        }
        viewModelScope.launch {
            settingsRepo.updateSettings(_uiState.value.settings)
        }
        navigateTo(GameScreen.AR_CALIBRATION)
    }

    fun lockArAnchorAndContinue() {
        arManager.lockArenaAnchor()
        triggerHaptic(35L)
        val state = _uiState.value
        val next = if (state.isMatchActive || state.networkRole == NetworkRole.CALIBRATION_LAB) {
            GameScreen.GAMEPLAY
        } else {
            postCalibrationTarget
        }
        _uiState.update {
            it.copy(
                arTelemetry = it.arTelemetry.copy(
                    isCalibrated = true,
                    calibrationProgress = 1f,
                    trackingQuality = arManager.getTrackingQuality(),
                ),
                screen = next,
                isPaused = false,
            )
        }
    }

    fun onCameraStreamStateChanged(isStreaming: Boolean) {
        _uiState.update {
            it.copy(
                arTelemetry = it.arTelemetry.copy(
                    isCameraStreaming = isStreaming,
                    cameraErrorMessage = if (isStreaming) null else it.arTelemetry.cameraErrorMessage,
                ),
            )
        }
    }

    fun onCameraError(message: String) {
        arManager.simulatedMode = true
        _uiState.update {
            it.copy(
                arTelemetry = it.arTelemetry.copy(
                    isCameraStreaming = false,
                    isSimulatedMode = true,
                    trackingQuality = TrackingQuality.SIMULATED,
                    cameraErrorMessage = message,
                ),
            )
        }
    }

    fun returnToLobby() {
        val state = _uiState.value
        if (state.networkRole == NetworkRole.CALIBRATION_LAB) {
            leaveRoomToMenu()
            return
        }
        if (state.networkRole == NetworkRole.HOST) {
            networkManager.broadcastToClients(NetworkProtocol.encodeSimple(NetworkProtocol.TYPE_RETURN_LOBBY))
        }
        _uiState.update {
            it.copy(
                isMatchActive = false,
                isPaused = false,
                showPlayerListOverlay = false,
                screen = GameScreen.ROOM_LOBBY,
                projectiles = emptyList(),
                hitTexts = emptyList(),
            )
        }
    }

    fun leaveRoomToMenu() {
        val state = _uiState.value
        if (state.networkRole == NetworkRole.CLIENT) {
            networkManager.sendToHost(
                NetworkProtocol.encodeSimple(NetworkProtocol.TYPE_LEAVE) {
                    put("playerId", state.localPlayerId)
                },
            )
        }
        networkManager.stopAll()
        cameraManager.unbindAll()
        arManager.stopTracking()
        _uiState.update {
            it.copy(
                networkRole = NetworkRole.NONE,
                networkStatus = NetworkStatus.OFFLINE,
                isMatchActive = false,
                isPaused = false,
                showPlayerListOverlay = false,
                roomCode = "",
                players = emptyList(),
                projectiles = emptyList(),
                hitTexts = emptyList(),
                killFeed = emptyList(),
                matchResult = null,
                screen = GameScreen.MAIN_MENU,
            )
        }
    }

    // ─── Gameplay Touch Controls ─────────────────────────────────────────────

    fun setJoystickInput(x: Float, y: Float) {
        joyInputX = x.coerceIn(-1f, 1f)
        joyInputY = y.coerceIn(-1f, 1f)
    }

    fun onTouchLookDelta(deltaX: Float, deltaY: Float) {
        val sens = _uiState.value.settings.lookSensitivity * 0.22f
        arManager.applyTouchLook(deltaX * sens, -deltaY * sens)
    }

    fun fireWeapon() {
        val state = _uiState.value
        val local = state.localPlayer ?: return
        if (!playerManager.canFire(local) || state.isPaused) return
        val updatedLocal = playerManager.consumeAmmo(local)
        triggerHaptic(22L)

        _uiState.update { s ->
            val updatedList = s.players.map { if (it.id == local.id) updatedLocal else it }
            val nextProj = if (s.networkRole == NetworkRole.CLIENT) {
                s.projectiles
            } else {
                s.projectiles + matchManager.spawnProjectile(updatedLocal, isPulse = false)
            }
            s.copy(players = updatedList, projectiles = nextProj, muzzleFlashAlpha = 0.85f)
        }

        if (state.networkRole == NetworkRole.CLIENT) {
            networkManager.sendToHost(
                NetworkProtocol.encodeSimple(NetworkProtocol.TYPE_FIRE_EVENT) {
                    put("playerId", local.id)
                    put("yaw", updatedLocal.yaw.toDouble())
                    put("pitch", updatedLocal.pitch.toDouble())
                },
            )
        }
    }

    fun firePulseAbility() {
        val state = _uiState.value
        val local = state.localPlayer ?: return
        if (!local.isAlive || local.pulseCooldownSec > 0f || state.isPaused) return
        val updatedLocal = playerManager.activatePulse(local)
        triggerHaptic(45L)

        _uiState.update { s ->
            val updatedList = s.players.map { if (it.id == local.id) updatedLocal else it }
            val nextProj = if (s.networkRole == NetworkRole.CLIENT) {
                s.projectiles
            } else {
                s.projectiles + matchManager.spawnProjectile(updatedLocal, isPulse = true)
            }
            s.copy(players = updatedList, projectiles = nextProj, muzzleFlashAlpha = 1f)
        }

        if (state.networkRole == NetworkRole.CLIENT) {
            networkManager.sendToHost(
                NetworkProtocol.encodeSimple(NetworkProtocol.TYPE_PULSE_EVENT) {
                    put("playerId", local.id)
                    put("yaw", updatedLocal.yaw.toDouble())
                    put("pitch", updatedLocal.pitch.toDouble())
                },
            )
        }
    }

    fun activateShield() {
        val state = _uiState.value
        val local = state.localPlayer ?: return
        if (!local.isAlive || local.shieldCooldownSec > 0f || state.isPaused) return
        val updated = playerManager.activateShield(local)
        triggerHaptic(30L)
        _uiState.update { s ->
            s.copy(players = s.players.map { if (it.id == local.id) updated else it })
        }
        if (state.networkRole == NetworkRole.CLIENT) {
            networkManager.sendToHost(
                NetworkProtocol.encodeSimple(NetworkProtocol.TYPE_SHIELD_EVENT) {
                    put("playerId", local.id)
                },
            )
        }
    }

    fun triggerReload() {
        val state = _uiState.value
        val local = state.localPlayer ?: return
        val updated = playerManager.startReload(local)
        _uiState.update { s ->
            s.copy(players = s.players.map { if (it.id == local.id) updated else it })
        }
    }

    fun triggerInteractBeacon() {
        val state = _uiState.value
        val local = state.localPlayer ?: return
        if (!state.isNearBeacon || !local.isAlive) return
        triggerHaptic(28L)
        if (state.networkRole == NetworkRole.CLIENT) {
            networkManager.sendToHost(
                NetworkProtocol.encodeSimple(NetworkProtocol.TYPE_INTERACT_EVENT) {
                    put("playerId", local.id)
                },
            )
        } else {
            _uiState.update { s ->
                val dir = if (local.team == Team.ALPHA) 0.25f else -0.25f
                val nextProg = (s.beacon.captureProgress + dir).coerceIn(-1f, 1f)
                val nextOwner = when {
                    nextProg >= 1f -> Team.ALPHA
                    nextProg <= -1f -> Team.OMEGA
                    else -> s.beacon.ownerTeam
                }
                s.copy(
                    beacon = s.beacon.copy(
                        captureProgress = nextProg,
                        ownerTeam = nextOwner,
                        capturingPlayerId = local.id,
                    ),
                    bannerMessage = if (nextOwner == local.team && s.beacon.ownerTeam != local.team) {
                        "BEACON CAPTURED • +50 SCORE"
                    } else null,
                )
            }
        }
    }

    fun triggerEmote() {
        val state = _uiState.value
        val local = state.localPlayer ?: return
        val updated = playerManager.triggerEmote(local)
        _uiState.update { s ->
            s.copy(players = s.players.map { if (it.id == local.id) updated else it })
        }
        if (state.networkRole == NetworkRole.CLIENT) {
            networkManager.sendToHost(
                NetworkProtocol.encodeSimple(NetworkProtocol.TYPE_EMOTE_EVENT) {
                    put("playerId", local.id)
                },
            )
        }
    }

    // ─── HUD Overlays & Settings ─────────────────────────────────────────────

    fun setPaused(paused: Boolean) {
        _uiState.update { it.copy(isPaused = paused) }
    }

    fun setPlayerListVisible(visible: Boolean) {
        _uiState.update { it.copy(showPlayerListOverlay = visible) }
    }

    fun setSettingsDialogVisible(visible: Boolean) {
        _uiState.update { it.copy(showSettingsDialog = visible) }
    }

    fun clearBanner() {
        _uiState.update { it.copy(bannerMessage = null, errorMessage = null) }
    }

    fun updateSettings(updated: ArenaSettings) {
        arManager.useGyro = updated.useGyroTracking
        arManager.simulatedMode = updated.simulatedAr
        _uiState.update { s ->
            s.copy(
                settings = updated,
                players = s.players.map { p ->
                    if (p.id == s.localPlayerId) p.copy(name = updated.playerName) else p
                },
                arTelemetry = s.arTelemetry.copy(
                    isSimulatedMode = updated.simulatedAr,
                    trackingQuality = if (updated.simulatedAr) TrackingQuality.SIMULATED
                    else arManager.getTrackingQuality(),
                ),
            )
        }
        viewModelScope.launch {
            settingsRepo.updateSettings(updated)
        }
    }

    private fun refreshLocalIp() {
        val ip = networkManager.resolveLocalIpv4()
        _uiState.update { it.copy(localIpAddress = ip) }
    }

    // ─── NetworkEventListener ────────────────────────────────────────────────

    override fun onRoomDiscovered(room: DiscoveredRoom) {
        if (room.hostIp == _uiState.value.localIpAddress && room.roomCode == _uiState.value.roomCode) return
        val updated = lobbyManager.upsertRoom(room)
        _uiState.update { it.copy(discoveredRooms = updated) }
    }

    override fun onPacketReceived(senderIp: String, json: JSONObject) {
        val type = json.optString("type")
        val state = _uiState.value

        when (type) {
            NetworkProtocol.TYPE_JOIN_REQ -> if (state.networkRole == NetworkRole.HOST) {
                handleHostJoinRequest(json)
            }
            NetworkProtocol.TYPE_JOIN_ACK -> if (state.networkRole == NetworkRole.CLIENT) {
                val roomCode = json.optString("roomCode", state.roomCode)
                val mode = runCatching { GameMode.valueOf(json.optString("mode")) }
                    .getOrDefault(state.selectedMode)
                _uiState.update {
                    it.copy(
                        roomCode = roomCode,
                        selectedMode = mode,
                        networkStatus = NetworkStatus.CONNECTED,
                        screen = GameScreen.ROOM_LOBBY,
                        errorMessage = null,
                    )
                }
            }
            NetworkProtocol.TYPE_JOIN_ERR -> {
                val reason = json.optString("reason", "Unable to join room.")
                _uiState.update {
                    it.copy(
                        networkStatus = NetworkStatus.ERROR,
                        errorMessage = reason,
                    )
                }
            }
            NetworkProtocol.TYPE_TEAM_SWITCH -> if (state.networkRole == NetworkRole.HOST) {
                val pid = json.optString("playerId")
                val targetTeam = runCatching { Team.valueOf(json.optString("team")) }.getOrNull() ?: return
                if (teamManager.canSwitchTeam(state.players, pid, targetTeam, state.selectedMode)) {
                    _uiState.update { s ->
                        s.copy(players = s.players.map { if (it.id == pid) it.copy(team = targetTeam) else it })
                    }
                    broadcastSnapshotNow()
                }
            }
            NetworkProtocol.TYPE_START_MATCH -> if (state.networkRole == NetworkRole.CLIENT) {
                val mode = runCatching { GameMode.valueOf(json.optString("mode")) }
                    .getOrDefault(state.selectedMode)
                val tLeft = json.optInt("tLeft", mode.durationSeconds)
                _uiState.update {
                    it.copy(
                        selectedMode = mode,
                        matchTimeRemainingSec = tLeft,
                        isMatchActive = true,
                        isPaused = false,
                    )
                }
                beginArSetupFlow(GameScreen.GAMEPLAY)
            }
            NetworkProtocol.TYPE_PLAYER_INPUT -> if (state.networkRole == NetworkRole.HOST) {
                val pid = json.optString("playerId")
                val x = json.optDouble("x").toFloat()
                val z = json.optDouble("z").toFloat()
                val yaw = json.optDouble("yaw").toFloat()
                val pitch = json.optDouble("pitch").toFloat()
                val anim = runCatching { PlayerActionAnim.valueOf(json.optString("anim")) }
                    .getOrDefault(PlayerActionAnim.IDLE)
                _uiState.update { s ->
                    s.copy(
                        players = s.players.map { p ->
                            if (p.id == pid && p.isAlive) {
                                p.copy(
                                    x = x.coerceIn(-PlayerManager.ARENA_HALF_EXTENT, PlayerManager.ARENA_HALF_EXTENT),
                                    z = z.coerceIn(-PlayerManager.ARENA_HALF_EXTENT, PlayerManager.ARENA_HALF_EXTENT),
                                    yaw = yaw,
                                    pitch = pitch.coerceIn(-35f, 35f),
                                    animState = anim,
                                )
                            } else p
                        },
                    )
                }
            }
            NetworkProtocol.TYPE_FIRE_EVENT -> if (state.networkRole == NetworkRole.HOST) {
                val pid = json.optString("playerId")
                val shooter = state.players.firstOrNull { it.id == pid } ?: return
                val aimed = shooter.copy(
                    yaw = json.optDouble("yaw", shooter.yaw.toDouble()).toFloat(),
                    pitch = json.optDouble("pitch", shooter.pitch.toDouble()).toFloat(),
                )
                _uiState.update { s ->
                    s.copy(
                        projectiles = s.projectiles + matchManager.spawnProjectile(aimed, isPulse = false),
                        players = s.players.map {
                            if (it.id == pid) it.copy(animState = PlayerActionAnim.FIRE, animTimer = 0.2f) else it
                        },
                    )
                }
            }
            NetworkProtocol.TYPE_PULSE_EVENT -> if (state.networkRole == NetworkRole.HOST) {
                val pid = json.optString("playerId")
                val shooter = state.players.firstOrNull { it.id == pid } ?: return
                val aimed = shooter.copy(
                    yaw = json.optDouble("yaw", shooter.yaw.toDouble()).toFloat(),
                    pitch = json.optDouble("pitch", shooter.pitch.toDouble()).toFloat(),
                )
                _uiState.update { s ->
                    s.copy(
                        projectiles = s.projectiles + matchManager.spawnProjectile(aimed, isPulse = true),
                        players = s.players.map {
                            if (it.id == pid) it.copy(animState = PlayerActionAnim.PULSE, animTimer = 0.35f) else it
                        },
                    )
                }
            }
            NetworkProtocol.TYPE_SHIELD_EVENT -> if (state.networkRole == NetworkRole.HOST) {
                val pid = json.optString("playerId")
                _uiState.update { s ->
                    s.copy(
                        players = s.players.map {
                            if (it.id == pid) playerManager.activateShield(it) else it
                        },
                    )
                }
            }
            NetworkProtocol.TYPE_EMOTE_EVENT -> if (state.networkRole == NetworkRole.HOST) {
                val pid = json.optString("playerId")
                _uiState.update { s ->
                    s.copy(
                        players = s.players.map {
                            if (it.id == pid) playerManager.triggerEmote(it) else it
                        },
                    )
                }
            }
            NetworkProtocol.TYPE_INTERACT_EVENT -> if (state.networkRole == NetworkRole.HOST) {
                val pid = json.optString("playerId")
                val p = state.players.firstOrNull { it.id == pid } ?: return
                _uiState.update { s ->
                    val dir = if (p.team == Team.ALPHA) 0.25f else -0.25f
                    val nextProg = (s.beacon.captureProgress + dir).coerceIn(-1f, 1f)
                    s.copy(beacon = s.beacon.copy(captureProgress = nextProg, capturingPlayerId = pid))
                }
            }
            NetworkProtocol.TYPE_LEAVE -> if (state.networkRole == NetworkRole.HOST) {
                onClientDisconnected(json.optString("playerId"))
            }
            NetworkProtocol.TYPE_WORLD_SNAPSHOT -> if (state.networkRole == NetworkRole.CLIENT) {
                applyWorldSnapshot(json)
            }
            NetworkProtocol.TYPE_MATCH_END -> if (state.networkRole == NetworkRole.CLIENT) {
                val s = _uiState.value
                _uiState.update {
                    it.copy(
                        isMatchActive = false,
                        screen = GameScreen.MATCH_RESULT,
                        matchResult = matchManager.buildSummary(
                            s.selectedMode,
                            s.alphaScore,
                            s.omegaScore,
                            s.players,
                            s.matchTimeRemainingSec,
                        ),
                    )
                }
            }
            NetworkProtocol.TYPE_RETURN_LOBBY -> if (state.networkRole == NetworkRole.CLIENT) {
                _uiState.update {
                    it.copy(isMatchActive = false, isPaused = false, screen = GameScreen.ROOM_LOBBY)
                }
            }
        }
    }

    private fun handleHostJoinRequest(json: JSONObject) {
        val state = _uiState.value
        val pid = json.optString("playerId")
        val pname = json.optString("playerName", "PLAYER").take(14)
        if (pid.isBlank()) return

        val existing = state.players.firstOrNull { it.id == pid }
        if (existing != null) {
            _uiState.update { s ->
                s.copy(players = s.players.map { if (it.id == pid) it.copy(isConnected = true, name = pname) else it })
            }
        } else {
            if (state.players.size >= state.selectedMode.maxPlayers) {
                networkManager.sendToPlayer(
                    pid,
                    NetworkProtocol.encodeSimple(NetworkProtocol.TYPE_JOIN_ERR) {
                        put("reason", "Room full (${state.selectedMode.maxPlayers} max).")
                    },
                )
                return
            }
            val assignedTeam = teamManager.assignBalancedTeam(state.players, state.selectedMode)
            val (sx, sz, syaw) = teamManager.computeSpawnPose(assignedTeam, state.players.size)
            val newPlayer = PlayerState(
                id = pid,
                name = pname,
                team = assignedTeam,
                x = sx,
                z = sz,
                yaw = syaw,
                isHost = false,
                isLocal = false,
            )
            _uiState.update { s -> s.copy(players = s.players + newPlayer) }
        }

        networkManager.sendToPlayer(
            pid,
            NetworkProtocol.encodeSimple(NetworkProtocol.TYPE_JOIN_ACK) {
                put("roomCode", state.roomCode)
                put("mode", state.selectedMode.name)
            },
        )
        broadcastSnapshotNow()
    }

    private fun applyWorldSnapshot(json: JSONObject) {
        val localId = _uiState.value.localPlayerId
        val localExisting = _uiState.value.localPlayer
        val playersArr = json.optJSONArray("players") ?: return
        val decodedPlayers = mutableListOf<PlayerState>()
        for (i in 0 until playersArr.length()) {
            val remote = NetworkProtocol.decodePlayer(playersArr.getJSONObject(i), localId)
            // Keep local player position/aim responsive while trusting host health/score/alive state
            if (remote.id == localId && localExisting != null && _uiState.value.isMatchActive) {
                decodedPlayers.add(
                    remote.copy(
                        x = if (remote.isAlive && localExisting.isAlive) localExisting.x else remote.x,
                        z = if (remote.isAlive && localExisting.isAlive) localExisting.z else remote.z,
                        yaw = localExisting.yaw,
                        pitch = localExisting.pitch,
                        ammo = localExisting.ammo,
                        isReloading = localExisting.isReloading,
                        reloadProgress = localExisting.reloadProgress,
                    ),
                )
            } else {
                decodedPlayers.add(remote)
            }
        }

        val projList = mutableListOf<ProjectileState>()
        json.optJSONArray("proj")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                projList.add(
                    ProjectileState(
                        id = o.optString("id"),
                        ownerId = o.optString("ow"),
                        team = runCatching { Team.valueOf(o.optString("tm")) }.getOrDefault(Team.ALPHA),
                        x = o.optDouble("x").toFloat(),
                        y = o.optDouble("y").toFloat(),
                        z = o.optDouble("z").toFloat(),
                        vx = o.optDouble("vx").toFloat(),
                        vy = o.optDouble("vy").toFloat(),
                        vz = o.optDouble("vz").toFloat(),
                        isPulse = o.optBoolean("pl"),
                        lifeSec = o.optDouble("lf").toFloat(),
                    ),
                )
            }
        }

        val hitsList = mutableListOf<FloatingHitText>()
        json.optJSONArray("hits")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                hitsList.add(
                    FloatingHitText(
                        id = o.optString("id"),
                        x = o.optDouble("x").toFloat(),
                        y = o.optDouble("y").toFloat(),
                        z = o.optDouble("z").toFloat(),
                        text = o.optString("t"),
                        isCrit = o.optBoolean("c"),
                        isHeal = o.optBoolean("h"),
                        lifeSec = o.optDouble("lf").toFloat(),
                    ),
                )
            }
        }

        val feedList = mutableListOf<KillFeedEntry>()
        json.optJSONArray("feed")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                feedList.add(
                    KillFeedEntry(
                        id = o.optString("id"),
                        killerName = o.optString("kn"),
                        killerTeam = runCatching { Team.valueOf(o.optString("kt")) }.getOrDefault(Team.ALPHA),
                        victimName = o.optString("vn"),
                        victimTeam = runCatching { Team.valueOf(o.optString("vt")) }.getOrDefault(Team.OMEGA),
                        method = o.optString("m", "BLAST"),
                        createdAtMs = o.optLong("ts"),
                    ),
                )
            }
        }

        val beaconObj = json.optJSONObject("beacon")
        val updatedBeacon = _uiState.value.beacon.copy(
            ownerTeam = runCatching { Team.valueOf(beaconObj?.optString("owner") ?: "") }
                .getOrDefault(Team.UNASSIGNED),
            captureProgress = beaconObj?.optDouble("prog", 0.0)?.toFloat() ?: 0f,
            capturingPlayerId = beaconObj?.optString("cap")?.takeIf { it.isNotBlank() },
        )

        val remoteMode = runCatching { GameMode.valueOf(json.optString("mode")) }
            .getOrDefault(_uiState.value.selectedMode)
        _uiState.update {
            it.copy(
                roomCode = json.optString("roomCode", it.roomCode),
                selectedMode = remoteMode,
                isMatchActive = json.optBoolean("inMatch", it.isMatchActive),
                alphaScore = json.optInt("aScore", it.alphaScore),
                omegaScore = json.optInt("oScore", it.omegaScore),
                matchTimeRemainingSec = json.optInt("tLeft", it.matchTimeRemainingSec),
                players = decodedPlayers,
                beacon = updatedBeacon,
                projectiles = projList,
                hitTexts = hitsList,
                killFeed = feedList,
            )
        }
    }

    override fun onClientDisconnected(playerId: String) {
        _uiState.update { s ->
            val disconnected = s.players.firstOrNull { it.id == playerId }
            val nextPlayers = if (s.isMatchActive) {
                s.players.map { if (it.id == playerId) it.copy(isConnected = false) else it }
            } else {
                s.players.filterNot { it.id == playerId }
            }
            s.copy(
                players = nextPlayers,
                bannerMessage = disconnected?.let { "${it.name} disconnected." },
            )
        }
        broadcastSnapshotNow()
    }

    override fun onHostDisconnected() {
        val state = _uiState.value
        val connectedPeers = state.players.filter { it.isConnected && !it.isHost }
        val electedHost = connectedPeers.minByOrNull { it.id }

        networkManager.attemptReconnect(
            onFailed = {
                if (electedHost != null && electedHost.id == state.localPlayerId) {
                    // Host Migration: promote this device to Host seamlessly
                    val localIp = networkManager.resolveLocalIpv4()
                    _uiState.update { s ->
                        s.copy(
                            networkRole = NetworkRole.HOST,
                            networkStatus = NetworkStatus.HOST_MIGRATED,
                            hostIp = localIp,
                            localIpAddress = localIp,
                            players = s.players
                                .filter { !it.isHost }
                                .map { if (it.id == s.localPlayerId) it.copy(isHost = true) else it },
                            bannerMessage = "Host migrated to your device ($localIp).",
                        )
                    }
                    networkManager.startHostServer {
                        val s = _uiState.value
                        DiscoveredRoom(
                            roomCode = s.roomCode,
                            hostName = s.settings.playerName,
                            hostIp = s.localIpAddress,
                            tcpPort = NetworkProtocol.TCP_GAME_PORT,
                            mode = s.selectedMode,
                            playerCount = s.players.size,
                            maxPlayers = s.selectedMode.maxPlayers,
                            inMatch = s.isMatchActive,
                        )
                    }
                } else {
                    _uiState.update {
                        it.copy(
                            networkStatus = NetworkStatus.ERROR,
                            errorMessage = "Host disconnected. Reconnection timed out.",
                        )
                    }
                }
            },
        )
    }

    override fun onNetworkStatusChanged(status: NetworkStatus, message: String?) {
        _uiState.update {
            it.copy(
                networkStatus = status,
                errorMessage = if (status == NetworkStatus.ERROR) message ?: it.errorMessage else null,
            )
        }
    }

    override fun onNetworkError(error: String) {
        _uiState.update { it.copy(errorMessage = error) }
    }

    // ─── Core 60Hz Loop ──────────────────────────────────────────────────────

    private fun startSimulationLoop() {
        gameLoopJob?.cancel()
        gameLoopJob = viewModelScope.launch {
            var lastNs = System.nanoTime()
            while (isActive) {
                val nowNs = System.nanoTime()
                val dt = ((nowNs - lastNs) / 1_000_000_000f).coerceIn(0.005f, 0.05f)
                lastNs = nowNs

                val state = _uiState.value
                when (state.screen) {
                    GameScreen.AR_CALIBRATION -> {
                        arManager.stepCalibration(dt)
                        _uiState.update {
                            it.copy(
                                arTelemetry = it.arTelemetry.copy(
                                    calibrationProgress = arManager.calibrationProgress,
                                    cameraYawDeg = arManager.getRelativeYawDeg(),
                                    cameraPitchDeg = arManager.getRelativePitchDeg(),
                                    cameraRollDeg = arManager.getRollDeg(),
                                    trackingQuality = arManager.getTrackingQuality(),
                                ),
                            )
                        }
                    }
                    GameScreen.GAMEPLAY -> if (!state.isPaused) {
                        tickGameplay(state, dt)
                    }
                    else -> Unit
                }

                delay(16L)
            }
        }
    }

    private fun tickGameplay(state: GameUiState, dt: Float) {
        matchElapsedSec += dt
        val yaw = arManager.getRelativeYawDeg()
        val pitch = arManager.getRelativePitchDeg()

        var players = state.players.map { p ->
            val timed = playerManager.stepTimers(p, dt)
            if (timed.id == state.localPlayerId) {
                val oriented = timed.copy(yaw = yaw, pitch = pitch)
                playerManager.stepMovement(oriented, joyInputX, joyInputY, dt, state.obstacles)
            } else {
                timed
            }
        }

        val localNow = players.firstOrNull { it.id == state.localPlayerId }
        val nearBeacon = localNow != null &&
            hypot((localNow.x - state.beacon.x).toDouble(), (localNow.z - state.beacon.z).toDouble()) <= state.beacon.radius + 1.0f

        var nextTime = state.matchTimeRemainingSec
        if (state.networkRole != NetworkRole.CLIENT && state.isMatchActive) {
            secondAccumulator += dt
            if (secondAccumulator >= 1f) {
                secondAccumulator -= 1f
                if (state.networkRole != NetworkRole.CALIBRATION_LAB) {
                    nextTime = (nextTime - 1).coerceAtLeast(0)
                }
            }
        }

        if (state.networkRole == NetworkRole.CLIENT) {
            clientInputAccumulator += dt
            if (clientInputAccumulator >= 0.05f && localNow != null) {
                clientInputAccumulator = 0f
                networkManager.sendToHost(
                    NetworkProtocol.encodeSimple(NetworkProtocol.TYPE_PLAYER_INPUT) {
                        put("playerId", localNow.id)
                        put("x", localNow.x.toDouble())
                        put("z", localNow.z.toDouble())
                        put("yaw", localNow.yaw.toDouble())
                        put("pitch", localNow.pitch.toDouble())
                        put("anim", localNow.animState.name)
                    },
                )
            }
            _uiState.update {
                it.copy(
                    players = players,
                    isNearBeacon = nearBeacon,
                    hitmarkerAlpha = (it.hitmarkerAlpha - dt * 3f).coerceAtLeast(0f),
                    damageVignetteAlpha = (it.damageVignetteAlpha - dt * 2f).coerceAtLeast(0f),
                    muzzleFlashAlpha = (it.muzzleFlashAlpha - dt * 6f).coerceAtLeast(0f),
                    arTelemetry = it.arTelemetry.copy(
                        cameraYawDeg = yaw,
                        cameraPitchDeg = pitch,
                        cameraRollDeg = arManager.getRollDeg(),
                        trackingQuality = arManager.getTrackingQuality(),
                    ),
                )
            }
            return
        }

        val sim = matchManager.stepSimulation(
            mode = state.selectedMode,
            localPlayerId = state.localPlayerId,
            players = players,
            obstacles = state.obstacles,
            beacon = state.beacon,
            projectiles = state.projectiles,
            hitTexts = state.hitTexts,
            killFeed = state.killFeed,
            deltaSec = dt,
            timeRemainingSec = nextTime,
            elapsedSec = matchElapsedSec,
        )

        if (sim.localTookDamage) triggerHaptic(55L)

        _uiState.update {
            it.copy(
                players = sim.players,
                beacon = sim.beacon,
                projectiles = sim.projectiles,
                hitTexts = sim.hitTexts,
                killFeed = sim.killFeed,
                alphaScore = sim.alphaScore,
                omegaScore = sim.omegaScore,
                matchTimeRemainingSec = nextTime,
                isNearBeacon = nearBeacon,
                hitmarkerAlpha = if (sim.localHitConfirmed) 1f else (it.hitmarkerAlpha - dt * 3.5f).coerceAtLeast(0f),
                damageVignetteAlpha = if (sim.localTookDamage) 0.9f else (it.damageVignetteAlpha - dt * 2.2f).coerceAtLeast(0f),
                muzzleFlashAlpha = (it.muzzleFlashAlpha - dt * 7f).coerceAtLeast(0f),
                arTelemetry = it.arTelemetry.copy(
                    cameraYawDeg = yaw,
                    cameraPitchDeg = pitch,
                    cameraRollDeg = arManager.getRollDeg(),
                    trackingQuality = arManager.getTrackingQuality(),
                ),
            )
        }

        if (state.networkRole == NetworkRole.HOST) {
            netBroadcastAccumulator += dt
            if (netBroadcastAccumulator >= 0.05f) {
                netBroadcastAccumulator = 0f
                broadcastSnapshotNow()
            }
        }

        if (sim.matchEnded) {
            finishMatch()
        }
    }

    private fun finishMatch() {
        val state = _uiState.value
        val summary = matchManager.buildSummary(
            mode = state.selectedMode,
            alphaScore = state.alphaScore,
            omegaScore = state.omegaScore,
            players = state.players,
            timeRemainingSec = state.matchTimeRemainingSec,
        )
        _uiState.update {
            it.copy(
                isMatchActive = false,
                screen = GameScreen.MATCH_RESULT,
                matchResult = summary,
            )
        }
        if (state.networkRole == NetworkRole.HOST) {
            broadcastSnapshotNow()
            networkManager.broadcastToClients(NetworkProtocol.encodeSimple(NetworkProtocol.TYPE_MATCH_END))
        }
    }

    private fun broadcastSnapshotNow() {
        val s = _uiState.value
        if (s.networkRole != NetworkRole.HOST) return
        val packet = NetworkProtocol.encodeWorldSnapshot(
            roomCode = s.roomCode,
            mode = s.selectedMode,
            inMatch = s.isMatchActive,
            alphaScore = s.alphaScore,
            omegaScore = s.omegaScore,
            timeRemainingSec = s.matchTimeRemainingSec,
            players = s.players,
            beacon = s.beacon,
            projectiles = s.projectiles,
            hitTexts = s.hitTexts,
            killFeed = s.killFeed,
        )
        networkManager.broadcastToClients(packet)
    }

    private fun startRoomPruneTicker() {
        pruneRoomsJob?.cancel()
        pruneRoomsJob = viewModelScope.launch {
            while (isActive) {
                delay(2000L)
                _uiState.update { it.copy(discoveredRooms = lobbyManager.pruneAndSnapshot()) }
            }
        }
    }

    private fun triggerHaptic(durationMs: Long) {
        if (!_uiState.value.settings.hapticsEnabled) return
        runCatching {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = appContext.getSystemService(VibratorManager::class.java)
                vm?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                appContext.getSystemService(Vibrator::class.java)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator?.vibrate(VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vibrator?.vibrate(durationMs)
            }
        }
    }

    override fun onCleared() {
        gameLoopJob?.cancel()
        pruneRoomsJob?.cancel()
        networkManager.stopAll()
        networkManager.stopDiscoveryListener()
        cameraManager.unbindAll()
        arManager.stopTracking()
        super.onCleared()
    }
}
