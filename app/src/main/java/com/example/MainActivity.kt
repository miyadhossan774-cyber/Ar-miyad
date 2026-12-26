package com.example

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.manager.GameManager
import com.example.model.GameScreen
import com.example.ui.screens.ArCalibrationScreen
import com.example.ui.screens.ArPermissionScreen
import com.example.ui.screens.GameplayHudScreen
import com.example.ui.screens.LaunchScreen
import com.example.ui.screens.LobbyBrowserScreen
import com.example.ui.screens.MainMenuScreen
import com.example.ui.screens.MatchResultScreen
import com.example.ui.screens.ModeSelectScreen
import com.example.ui.screens.RoomLobbyScreen
import com.example.ui.screens.SettingsDialog
import com.example.ui.screens.WaitingForPlayersScreen
import com.example.ui.theme.ArenaVoid
import com.example.ui.theme.MyApplicationTheme

class MainActivity : ComponentActivity() {
    private val gameManager: GameManager by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        hideSystemBars()

        setContent {
            MyApplicationTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = ArenaVoid) {
                    ArArenaApp(gameManager = gameManager)
                }
            }
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemBars()
    }

    private fun hideSystemBars() {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }
}

@Composable
fun ArArenaApp(gameManager: GameManager) {
    val state by gameManager.uiState.collectAsStateWithLifecycle()

    BackHandler(enabled = state.screen != GameScreen.LAUNCH && state.screen != GameScreen.MAIN_MENU) {
        gameManager.handleBack()
    }

    when (state.screen) {
        GameScreen.LAUNCH -> LaunchScreen(
            onEnter = { gameManager.enterMainMenuFromLaunch() },
        )
        GameScreen.MAIN_MENU -> MainMenuScreen(
            state = state,
            onCreateRoom = { gameManager.navigateTo(GameScreen.MODE_SELECT) },
            onJoinRoom = { gameManager.navigateTo(GameScreen.LOBBY_BROWSER) },
            onCalibrationLab = { gameManager.startCalibrationLab() },
            onOpenSettings = { gameManager.setSettingsDialogVisible(true) },
        )
        GameScreen.MODE_SELECT -> ModeSelectScreen(
            onSelectMode = { gameManager.selectModeAndCreateRoom(it) },
            onBack = { gameManager.handleBack() },
        )
        GameScreen.LOBBY_BROWSER -> LobbyBrowserScreen(
            state = state,
            onJoinRoom = { gameManager.joinDiscoveredRoom(it) },
            onJoinByCodeOrIp = { gameManager.joinByCodeOrIp(it) },
            onBack = { gameManager.handleBack() },
        )
        GameScreen.ROOM_LOBBY -> RoomLobbyScreen(
            state = state,
            onSwitchTeam = { gameManager.switchLocalTeam(it) },
            onStartOrReady = { gameManager.requestStartMatch() },
            onLeave = { gameManager.leaveRoomToMenu() },
        )
        GameScreen.AR_PERMISSION -> ArPermissionScreen(
            onPermissionResult = { gameManager.onCameraPermissionResult(it) },
            onUseSimulatedAr = { gameManager.selectSimulatedArModeAndCalibrate() },
        )
        GameScreen.AR_CALIBRATION -> ArCalibrationScreen(
            state = state,
            cameraManager = gameManager.cameraManager,
            onStreamStateChanged = { gameManager.onCameraStreamStateChanged(it) },
            onCameraError = { gameManager.onCameraError(it) },
            onLockAnchor = { gameManager.lockArAnchorAndContinue() },
            onSwitchSimulated = { gameManager.selectSimulatedArModeAndCalibrate() },
        )
        GameScreen.WAITING_FOR_PLAYERS -> WaitingForPlayersScreen(
            state = state,
            onLeave = { gameManager.leaveRoomToMenu() },
        )
        GameScreen.GAMEPLAY -> GameplayHudScreen(
            state = state,
            cameraManager = gameManager.cameraManager,
            onJoystickMove = { x, y -> gameManager.setJoystickInput(x, y) },
            onTouchLookDelta = { dx, dy -> gameManager.onTouchLookDelta(dx, dy) },
            onFire = { gameManager.fireWeapon() },
            onPulse = { gameManager.firePulseAbility() },
            onShield = { gameManager.activateShield() },
            onReload = { gameManager.triggerReload() },
            onInteractBeacon = { gameManager.triggerInteractBeacon() },
            onEmote = { gameManager.triggerEmote() },
            onTogglePause = { gameManager.setPaused(!state.isPaused) },
            onTogglePlayerList = { gameManager.setPlayerListVisible(!state.showPlayerListOverlay) },
            onOpenSettings = { gameManager.setSettingsDialogVisible(true) },
            onRecalibrate = { gameManager.beginArSetupFlow(GameScreen.GAMEPLAY) },
            onLeaveMatch = { gameManager.leaveRoomToMenu() },
            onStreamStateChanged = { gameManager.onCameraStreamStateChanged(it) },
            onCameraError = { gameManager.onCameraError(it) },
        )
        GameScreen.MATCH_RESULT -> MatchResultScreen(
            state = state,
            onReturnToLobby = { gameManager.returnToLobby() },
            onMainMenu = { gameManager.leaveRoomToMenu() },
        )
    }

    if (state.showSettingsDialog) {
        SettingsDialog(
            state = state,
            onSave = { gameManager.updateSettings(it) },
            onDismiss = { gameManager.setSettingsDialogVisible(false) },
        )
    }
}
