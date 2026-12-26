package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.manager.CameraManager
import com.example.model.GameUiState
import com.example.model.NetworkRole
import com.example.model.PlayerState
import com.example.model.TrackingQuality
import com.example.ui.components.ActionPad
import com.example.ui.components.ArArenaOverlayCanvas
import com.example.ui.components.ArCameraBackdrop
import com.example.ui.components.SegmentedHealthBar
import com.example.ui.components.StatusPill
import com.example.ui.components.TacticalButton
import com.example.ui.components.TacticalPanel
import com.example.ui.components.VirtualJoystick
import com.example.ui.components.formatClock
import com.example.ui.components.teamAccentColor
import com.example.ui.theme.AlphaCyan
import com.example.ui.theme.ArenaPanel
import com.example.ui.theme.ArenaPanelSolid
import com.example.ui.theme.ArenaVoid
import com.example.ui.theme.BeaconGold
import com.example.ui.theme.HealthCrit
import com.example.ui.theme.HealthGreen
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.OmegaCoral
import com.example.ui.theme.ShieldBlue

@Composable
fun GameplayHudScreen(
    state: GameUiState,
    cameraManager: CameraManager,
    onJoystickMove: (Float, Float) -> Unit,
    onTouchLookDelta: (Float, Float) -> Unit,
    onFire: () -> Unit,
    onPulse: () -> Unit,
    onShield: () -> Unit,
    onReload: () -> Unit,
    onInteractBeacon: () -> Unit,
    onEmote: () -> Unit,
    onTogglePause: () -> Unit,
    onTogglePlayerList: () -> Unit,
    onOpenSettings: () -> Unit,
    onRecalibrate: () -> Unit,
    onLeaveMatch: () -> Unit,
    onStreamStateChanged: (Boolean) -> Unit,
    onCameraError: (String) -> Unit,
) {
    val local = state.localPlayer
    val telemetry = state.arTelemetry

    Box(modifier = Modifier.fillMaxSize().background(ArenaVoid)) {
        // 1. Live Rear Camera Feed or Simulated AR Studio Environment
        ArCameraBackdrop(
            cameraManager = cameraManager,
            useSimulatedMode = telemetry.isSimulatedMode,
            hasCameraPermission = telemetry.hasCameraPermission,
            onStreamStateChanged = onStreamStateChanged,
            onCameraError = onCameraError,
        )

        // 2. Real-time 3D-Projected AR Arena Overlay + Touch-Look Drag Zone
        ArArenaOverlayCanvas(
            localPlayer = local,
            players = state.players,
            obstacles = state.obstacles,
            beacon = state.beacon,
            projectiles = state.projectiles,
            hitTexts = state.hitTexts,
            camYawDeg = telemetry.cameraYawDeg,
            camPitchDeg = telemetry.cameraPitchDeg,
            showGrid = state.settings.showArenaGrid,
            hitmarkerAlpha = state.hitmarkerAlpha,
            damageVignetteAlpha = state.damageVignetteAlpha,
            muzzleFlashAlpha = state.muzzleFlashAlpha,
            onTouchLookDelta = onTouchLookDelta,
        )

        // 3. Landscape Tactical HUD Chrome
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // Top Bar: Tracking Status | Team Score + Timer | Controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                // Left Status Pills
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val qColor = when (telemetry.trackingQuality) {
                        TrackingQuality.TRACKED -> HealthGreen
                        TrackingQuality.SIMULATED -> BeaconGold
                        TrackingQuality.LIMITED -> OmegaCoral
                        TrackingQuality.CALIBRATING -> AlphaCyan
                    }
                    StatusPill(
                        label = telemetry.trackingQuality.label,
                        dotColor = qColor,
                        icon = Icons.Default.CenterFocusStrong,
                    )
                    if (state.networkRole == NetworkRole.CALIBRATION_LAB) {
                        StatusPill("LAB DRONES", BeaconGold)
                    } else {
                        StatusPill("${state.players.size}/${state.selectedMode.maxPlayers}", AlphaCyan)
                    }
                }

                // Center Scoreboard + Timer
                TacticalPanel(
                    borderColor = AlphaCyan.copy(alpha = 0.5f),
                    backgroundColor = ArenaVoid.copy(alpha = 0.78f),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("ALPHA", style = MaterialTheme.typography.labelSmall, color = AlphaCyan)
                            Text("${state.alphaScore}", style = MaterialTheme.typography.titleLarge, color = AlphaCyan)
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = formatClock(state.matchTimeRemainingSec),
                                style = MaterialTheme.typography.headlineSmall,
                                color = if (state.matchTimeRemainingSec <= 20) HealthCrit else InkPrimary,
                            )
                            Text(
                                text = "GOAL ${state.selectedMode.targetKills}",
                                style = MaterialTheme.typography.labelSmall,
                                color = InkSecondary,
                            )
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("OMEGA", style = MaterialTheme.typography.labelSmall, color = OmegaCoral)
                            Text("${state.omegaScore}", style = MaterialTheme.typography.titleLarge, color = OmegaCoral)
                        }
                    }
                }

                // Right Utility Icons
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    IconButton(
                        onClick = onTogglePlayerList,
                        modifier = Modifier
                            .testTag("hud_players_button")
                            .clip(CutCornerShape(6.dp))
                            .background(ArenaPanel)
                            .border(1.dp, AlphaCyan.copy(alpha = 0.45f), CutCornerShape(6.dp)),
                    ) {
                        Icon(Icons.Default.Groups, contentDescription = "Players list", tint = InkPrimary)
                    }
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier
                            .testTag("hud_settings_button")
                            .clip(CutCornerShape(6.dp))
                            .background(ArenaPanel)
                            .border(1.dp, AlphaCyan.copy(alpha = 0.45f), CutCornerShape(6.dp)),
                    ) {
                        Icon(Icons.Default.Settings, contentDescription = "Settings", tint = InkPrimary)
                    }
                    IconButton(
                        onClick = onTogglePause,
                        modifier = Modifier
                            .testTag("hud_pause_button")
                            .clip(CutCornerShape(6.dp))
                            .background(ArenaPanel)
                            .border(1.dp, OmegaCoral.copy(alpha = 0.55f), CutCornerShape(6.dp)),
                    ) {
                        Icon(Icons.Default.Pause, contentDescription = "Pause", tint = InkPrimary)
                    }
                }
            }

            // Kill Feed / Respawn Notice (Center-Top)
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                state.killFeed.take(2).forEach { entry ->
                    Row(
                        modifier = Modifier
                            .clip(CutCornerShape(4.dp))
                            .background(ArenaVoid.copy(alpha = 0.72f))
                            .padding(horizontal = 10.dp, vertical = 3.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(entry.killerName, style = MaterialTheme.typography.labelSmall, color = teamAccentColor(entry.killerTeam))
                        Text("[${entry.method}]", style = MaterialTheme.typography.labelSmall, color = BeaconGold)
                        Text(entry.victimName, style = MaterialTheme.typography.labelSmall, color = teamAccentColor(entry.victimTeam))
                    }
                }
            }

            // Bottom Row: Joystick + Player 200 HP Status | Action Controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
            ) {
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    VirtualJoystick(onMoveChanged = onJoystickMove)

                    // Local Player 200 HP & Ammo Panel
                    TacticalPanel(
                        borderColor = if (local?.shieldActive == true) ShieldBlue else AlphaCyan.copy(alpha = 0.6f),
                        backgroundColor = ArenaVoid.copy(alpha = 0.80f),
                        modifier = Modifier.width(196.dp),
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = local?.name ?: state.settings.playerName,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = InkPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (local?.shieldActive == true) {
                                    Icon(Icons.Default.Shield, contentDescription = "Shield active", tint = ShieldBlue, modifier = Modifier.size(15.dp))
                                }
                            }
                            SegmentedHealthBar(
                                health = local?.health ?: PlayerState.MAX_HEALTH,
                                maxHealth = PlayerState.MAX_HEALTH,
                                shieldActive = local?.shieldActive == true,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = "${local?.health ?: 200}/${PlayerState.MAX_HEALTH} HP",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = HealthGreen,
                                )
                                Text(
                                    text = "AMMO ${local?.ammo ?: 12}/${local?.maxAmmo ?: 12}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if ((local?.ammo ?: 12) <= 3) HealthCrit else AlphaCyan,
                                )
                            }
                        }
                    }
                }

                ActionPad(
                    player = local,
                    isNearBeacon = state.isNearBeacon,
                    onFire = onFire,
                    onPulse = onPulse,
                    onShield = onShield,
                    onReload = onReload,
                    onInteract = onInteractBeacon,
                    onEmote = onEmote,
                )
            }
        }

        // 4. Respawn Countdown Overlay
        if (local != null && !local.isAlive) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ArenaVoid.copy(alpha = 0.62f)),
                contentAlignment = Alignment.Center,
            ) {
                TacticalPanel(borderColor = HealthCrit, backgroundColor = ArenaVoid.copy(alpha = 0.92f)) {
                    Column(
                        modifier = Modifier.padding(horizontal = 32.dp, vertical = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text("ELIMINATED", style = MaterialTheme.typography.headlineLarge, color = HealthCrit)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "RESPAWNING IN %.1fs".format(local.respawnRemainingSec.coerceAtLeast(0f)),
                            style = MaterialTheme.typography.titleLarge,
                            color = InkPrimary,
                        )
                    }
                }
            }
        }

        // 5. Slide-Over Multiplayer Player List Overlay
        if (state.showPlayerListOverlay) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ArenaVoid.copy(alpha = 0.45f))
                    .clickable(onClick = onTogglePlayerList),
                contentAlignment = Alignment.CenterEnd,
            ) {
                TacticalPanel(
                    borderColor = AlphaCyan,
                    backgroundColor = ArenaVoid.copy(alpha = 0.94f),
                    modifier = Modifier
                        .width(320.dp)
                        .fillMaxHeight()
                        .windowInsetsPadding(WindowInsets.safeDrawing)
                        .padding(12.dp)
                        .clickable(enabled = false) {},
                ) {
                    Column(modifier = Modifier.fillMaxSize().padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("MATCH ROSTER (${state.players.size})", style = MaterialTheme.typography.titleMedium, color = AlphaCyan)
                            IconButton(onClick = onTogglePlayerList) {
                                Icon(Icons.Default.Close, contentDescription = "Close roster", tint = InkPrimary)
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(state.players, key = { it.id }) { p ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(CutCornerShape(6.dp))
                                        .background(ArenaPanelSolid)
                                        .padding(horizontal = 10.dp, vertical = 7.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(p.name, style = MaterialTheme.typography.labelLarge, color = teamAccentColor(p.team), maxLines = 1)
                                        Text("${p.health} HP  •  ${p.kills} K / ${p.deaths} D", style = MaterialTheme.typography.labelSmall, color = InkSecondary)
                                    }
                                    Text("${p.score} PTS", style = MaterialTheme.typography.labelMedium, color = BeaconGold)
                                }
                            }
                        }
                    }
                }
            }
        }

        // 6. Pause Menu Overlay
        if (state.isPaused) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ArenaVoid.copy(alpha = 0.72f)),
                contentAlignment = Alignment.Center,
            ) {
                TacticalPanel(
                    borderColor = AlphaCyan,
                    backgroundColor = ArenaPanelSolid,
                    modifier = Modifier.width(360.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text("PAUSED", style = MaterialTheme.typography.headlineLarge, color = InkPrimary)
                        TacticalButton(
                            text = "RESUME",
                            onClick = onTogglePause,
                            icon = Icons.Default.PlayArrow,
                            accent = AlphaCyan,
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "pause_resume_button",
                        )
                        TacticalButton(
                            text = "RECALIBRATE AR",
                            onClick = onRecalibrate,
                            icon = Icons.Default.CenterFocusStrong,
                            accent = BeaconGold,
                            filled = false,
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "pause_recalibrate_button",
                        )
                        TacticalButton(
                            text = "LEAVE MATCH",
                            onClick = onLeaveMatch,
                            accent = OmegaCoral,
                            filled = false,
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "pause_leave_button",
                        )
                    }
                }
            }
        }
    }
}
