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
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Image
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.GameUiState
import com.example.model.NetworkRole
import com.example.model.PlayerState
import com.example.model.TrackingQuality
import com.example.ui.components.ActionPad
import com.example.ui.components.ArArenaOverlayCanvas
import com.example.ui.components.ArenaBackgroundBackdrop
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
    onJoystickMove: (Float, Float) -> Unit,
    onTouchLookDelta: (Float, Float) -> Unit,
    onFire: () -> Unit,
    onPulse: () -> Unit,
    onShield: () -> Unit,
    onReload: () -> Unit,
    onJump: () -> Unit,
    onInteractBeacon: () -> Unit,
    onEmote: () -> Unit,
    onTogglePause: () -> Unit,
    onTogglePlayerList: () -> Unit,
    onOpenMapPicker: () -> Unit,
    onOpenCustomize: () -> Unit,
    onOpenSettings: () -> Unit,
    onRecenterView: () -> Unit,
    onLeaveMatch: () -> Unit,
) {
    val local = state.localPlayer
    val telemetry = state.viewTelemetry

    Box(modifier = Modifier.fillMaxSize().background(ArenaVoid)) {
        // 1. Host / Solo Selected Virtual Arena Background (NO Camera)
        ArenaBackgroundBackdrop(background = state.activeBackground)

        // 2. 3D-Projected Arena Overlay with Articulated Anime Characters + Touch Look
        ArArenaOverlayCanvas(
            localPlayer = local,
            players = state.players,
            obstacles = state.obstacles,
            beacon = state.beacon,
            projectiles = state.projectiles,
            hitTexts = state.hitTexts,
            background = state.activeBackground,
            camYawDeg = telemetry.cameraYawDeg,
            camPitchDeg = telemetry.cameraPitchDeg,
            showGrid = state.settings.showArenaGrid,
            hitmarkerAlpha = state.hitmarkerAlpha,
            hitmarkerIsCrit = state.hitmarkerIsCrit,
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    StatusPill(
                        label = state.activeBackground.displayName,
                        dotColor = if (state.canChangeBackground) BeaconGold else AlphaCyan,
                        icon = Icons.Default.Image,
                        onClick = if (state.canChangeBackground) onOpenMapPicker else null,
                        modifier = Modifier.testTag("hud_map_pill"),
                    )
                    if (state.networkRole != NetworkRole.SOLO_ARENA) {
                        StatusPill(
                            label = telemetry.trackingQuality.label,
                            dotColor = if (telemetry.trackingQuality == TrackingQuality.LOCKED) HealthGreen else AlphaCyan,
                            icon = Icons.Default.CenterFocusStrong,
                        )
                    } else {
                        val threatColor = when {
                            state.threatLevel >= 5 -> HealthCrit
                            state.threatLevel >= 3 -> BeaconGold
                            else -> HealthGreen
                        }
                        StatusPill(
                            label = "LV.${state.threatLevel} • DMG ${state.aiDamageCurrent}",
                            dotColor = threatColor,
                            modifier = Modifier.testTag("hud_solo_threat"),
                        )
                    }
                    if (state.isBehindCover) {
                        StatusPill("IN COVER", AlphaCyan, icon = Icons.Default.Shield)
                    }
                }

                // Center Scoreboard + Timer (or 3 Lives + Kill Count + Score in Solo Arena)
                TacticalPanel(
                    borderColor = if (state.networkRole == NetworkRole.SOLO_ARENA && state.soloLivesRemaining <= 1) {
                        HealthCrit.copy(alpha = 0.85f)
                    } else {
                        AlphaCyan.copy(alpha = 0.5f)
                    },
                    backgroundColor = ArenaVoid.copy(alpha = 0.80f),
                ) {
                    if (state.networkRole == NetworkRole.SOLO_ARENA) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("KO", style = MaterialTheme.typography.labelSmall, color = AlphaCyan)
                                Text(
                                    text = "${state.totalWaveKills}",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = AlphaCyan,
                                    modifier = Modifier.testTag("hud_solo_kills"),
                                )
                            }
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.testTag("hud_solo_lives"),
                                ) {
                                    repeat(state.soloMaxLives) { idx ->
                                        val alive = idx < state.soloLivesRemaining
                                        Icon(
                                            imageVector = if (alive) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                            contentDescription = if (alive) "Life remaining" else "Life lost",
                                            tint = if (alive) HealthCrit else InkSecondary.copy(alpha = 0.45f),
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                                Text(
                                    text = "SCORE ${local?.score ?: 0} • ${formatClock(state.soloElapsedSec)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = BeaconGold,
                                    modifier = Modifier.testTag("hud_solo_score"),
                                )
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("W${state.waveNumber}", style = MaterialTheme.typography.labelSmall, color = OmegaCoral)
                                Text("${state.waveKillsRemaining}", style = MaterialTheme.typography.titleLarge, color = OmegaCoral)
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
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
                                    text = "HEAD 200 • BODY 30",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = BeaconGold,
                                )
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("OMEGA", style = MaterialTheme.typography.labelSmall, color = OmegaCoral)
                                Text("${state.omegaScore}", style = MaterialTheme.typography.titleLarge, color = OmegaCoral)
                            }
                        }
                    }
                }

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

            // Wave Announcement Banner & Kill Feed
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (state.waveBannerText != null) {
                    TacticalPanel(borderColor = BeaconGold, backgroundColor = ArenaVoid.copy(alpha = 0.88f)) {
                        Text(
                            text = state.waveBannerText,
                            style = MaterialTheme.typography.titleMedium,
                            color = BeaconGold,
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp),
                        )
                    }
                }
            }

            // Kill Feed
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                state.killFeed.take(2).forEach { entry ->
                    Row(
                        modifier = Modifier
                            .clip(CutCornerShape(4.dp))
                            .background(ArenaVoid.copy(alpha = 0.76f))
                            .padding(horizontal = 10.dp, vertical = 3.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(entry.killerName, style = MaterialTheme.typography.labelSmall, color = teamAccentColor(entry.killerTeam))
                        Text("[${entry.method}]", style = MaterialTheme.typography.labelSmall, color = BeaconGold)
                        Text(entry.victimName, style = MaterialTheme.typography.labelSmall, color = teamAccentColor(entry.victimTeam))
                    }
                }
            }

            // Bottom Row: Joystick + 200 HP Panel | Action Pad (Fire/Pulse/Shield/Jump/Taunt/Reload)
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
                    onJump = onJump,
                    onInteract = onInteractBeacon,
                    onEmote = onEmote,
                )
            }
        }

        // Respawn / Game Over Overlay
        if (local != null && !local.isAlive) {
            val isGameOver = state.networkRole == NetworkRole.SOLO_ARENA &&
                (state.isSoloGameOver || state.soloLivesRemaining <= 0)
            Box(
                modifier = Modifier.fillMaxSize().background(ArenaVoid.copy(alpha = 0.68f)),
                contentAlignment = Alignment.Center,
            ) {
                TacticalPanel(borderColor = HealthCrit, backgroundColor = ArenaVoid.copy(alpha = 0.94f)) {
                    Column(
                        modifier = Modifier.padding(horizontal = 32.dp, vertical = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = when {
                                isGameOver -> "GAME OVER"
                                state.networkRole == NetworkRole.SOLO_ARENA -> "LIFE LOST"
                                else -> "ELIMINATED"
                            },
                            style = MaterialTheme.typography.headlineLarge,
                            color = HealthCrit,
                        )
                        Spacer(Modifier.height(6.dp))
                        if (isGameOver) {
                            Text(
                                text = "KO ${state.totalWaveKills}  •  SCORE ${local.score}",
                                style = MaterialTheme.typography.titleLarge,
                                color = BeaconGold,
                            )
                        } else {
                            if (state.networkRole == NetworkRole.SOLO_ARENA) {
                                Text(
                                    text = "${state.soloLivesRemaining} ${if (state.soloLivesRemaining == 1) "LIFE" else "LIVES"} LEFT",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = BeaconGold,
                                )
                                Spacer(Modifier.height(2.dp))
                            }
                            Text(
                                text = "RESPAWNING IN %.1fs".format(local.respawnRemainingSec.coerceAtLeast(0f)),
                                style = MaterialTheme.typography.titleLarge,
                                color = InkPrimary,
                            )
                        }
                    }
                }
            }
        }

        // Player Roster Drawer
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
                                        Text("${p.name} • ${p.appearance.outfit.displayName}", style = MaterialTheme.typography.labelLarge, color = teamAccentColor(p.team), maxLines = 1)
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

        // Pause Overlay
        if (state.isPaused) {
            Box(
                modifier = Modifier.fillMaxSize().background(ArenaVoid.copy(alpha = 0.72f)),
                contentAlignment = Alignment.Center,
            ) {
                TacticalPanel(
                    borderColor = AlphaCyan,
                    backgroundColor = ArenaPanelSolid,
                    modifier = Modifier.width(380.dp),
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
                        if (state.canChangeBackground) {
                            TacticalButton(
                                text = "CHANGE BACKGROUND",
                                onClick = {
                                    onTogglePause()
                                    onOpenMapPicker()
                                },
                                icon = Icons.Default.Image,
                                accent = BeaconGold,
                                filled = false,
                                modifier = Modifier.fillMaxWidth(),
                                testTag = "pause_map_button",
                            )
                        }
                        TacticalButton(
                            text = "CUSTOMIZE HERO",
                            onClick = {
                                onTogglePause()
                                onOpenCustomize()
                            },
                            icon = Icons.Default.Checkroom,
                            accent = HealthGreen,
                            filled = false,
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "pause_customize_button",
                        )
                        TacticalButton(
                            text = "RECENTER AIM",
                            onClick = {
                                onRecenterView()
                                onTogglePause()
                            },
                            icon = Icons.Default.CenterFocusStrong,
                            accent = AlphaCyan,
                            filled = false,
                            modifier = Modifier.fillMaxWidth(),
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
