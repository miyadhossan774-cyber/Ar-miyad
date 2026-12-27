package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.manager.MatchManager
import com.example.model.GameUiState
import com.example.model.HudControlId
import com.example.model.NetworkRole
import com.example.model.PlayerState
import com.example.ui.components.ArArenaOverlayCanvas
import com.example.ui.components.ArenaBackgroundBackdrop
import com.example.ui.components.FloatingAbilityButton
import com.example.ui.components.FloatingFireButton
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
import kotlin.math.roundToInt

@Composable
fun GameplayHudScreen(
    state: GameUiState,
    onJoystickMove: (Float, Float) -> Unit,
    onAimInputChanged: (Float, Float) -> Unit,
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
    onOpenHudCustomize: () -> Unit,
    onOpenSettings: () -> Unit,
    onRecenterView: () -> Unit,
    onLeaveMatch: () -> Unit,
) {
    val local = state.localPlayer
    val telemetry = state.viewTelemetry
    val hudLayout = state.settings.hudLayout
    val density = LocalDensity.current
    val controlSizes = remember { mutableStateMapOf<HudControlId, IntSize>() }
    val activeBoss = state.players.firstOrNull { it.isBoss && it.isAlive }

    Box(modifier = Modifier.fillMaxSize().background(ArenaVoid)) {
        // 1. Host / Solo Selected Virtual Arena Background (NO Camera)
        ArenaBackgroundBackdrop(background = state.activeBackground)

        // 2. 3D-Projected Arena Overlay with Solid Walls + Touch Swipe Look (NO Gyro)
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

        // 3. Customizable Floating Controls Layer (drag/resize via HUD Customize screen)
        val pulseReady = (local?.pulseCooldownSec ?: 0f) <= 0f
        val pulseProg = 1f - ((local?.pulseCooldownSec ?: 0f) / PlayerState.PULSE_COOLDOWN_SEC).coerceIn(0f, 1f)
        val shieldReady = (local?.shieldCooldownSec ?: 0f) <= 0f
        val shieldProg = 1f - ((local?.shieldCooldownSec ?: 0f) / PlayerState.SHIELD_COOLDOWN_SEC).coerceIn(0f, 1f)
        val isReloading = local?.isReloading == true
        val reloadProg = local?.reloadProgress ?: 0f
        val isAlive = local?.isAlive == true

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val fullW = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
            val fullH = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)

            HudControlId.entries.forEach { id ->
                if (id == HudControlId.AIM_PAD) return@forEach
                if (id == HudControlId.INTERACT && !state.isNearBeacon) return@forEach
                val cfg = hudLayout.get(id)
                val fallbackDp = when (id) {
                    HudControlId.MOVE_PAD -> 128f
                    HudControlId.FIRE -> 84f
                    HudControlId.PULSE, HudControlId.SHIELD -> 56f
                    HudControlId.INTERACT -> 62f
                    else -> 48f
                }
                val fallbackPx = with(density) { (fallbackDp * cfg.scale).dp.toPx() }
                val measured = controlSizes[id]
                val halfW = (measured?.width?.toFloat() ?: fallbackPx) * 0.5f
                val halfH = (measured?.height?.toFloat() ?: fallbackPx) * 0.5f

                Box(
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                x = (cfg.xNorm * fullW - halfW).roundToInt(),
                                y = (cfg.yNorm * fullH - halfH).roundToInt(),
                            )
                        }
                        .onSizeChanged { controlSizes[id] = it },
                ) {
                    when (id) {
                        HudControlId.MOVE_PAD -> VirtualJoystick(
                            onMoveChanged = onJoystickMove,
                            size = (128f * cfg.scale).coerceAtLeast(88f).dp,
                        )
                        HudControlId.AIM_PAD -> Unit
                        HudControlId.FIRE -> FloatingFireButton(
                            isAlive = isAlive,
                            isReloading = isReloading,
                            scale = cfg.scale,
                            onFire = onFire,
                        )
                        HudControlId.PULSE -> FloatingAbilityButton(
                            icon = Icons.Default.Bolt,
                            label = "PULSE",
                            accent = BeaconGold,
                            progress = pulseProg,
                            enabled = isAlive && pulseReady,
                            cooldownText = if (!pulseReady) "%.1f".format(local?.pulseCooldownSec ?: 0f) else null,
                            onClick = onPulse,
                            baseSize = 56.dp,
                            scale = cfg.scale,
                            testTag = "pulse_button",
                        )
                        HudControlId.SHIELD -> FloatingAbilityButton(
                            icon = Icons.Default.Shield,
                            label = "SHLD",
                            accent = ShieldBlue,
                            progress = shieldProg,
                            enabled = isAlive && shieldReady,
                            cooldownText = if (!shieldReady) "%.1f".format(local?.shieldCooldownSec ?: 0f) else null,
                            onClick = onShield,
                            baseSize = 56.dp,
                            scale = cfg.scale,
                            testTag = "shield_button",
                            isActive = local?.shieldActive == true,
                        )
                        HudControlId.RELOAD -> FloatingAbilityButton(
                            icon = Icons.Default.Refresh,
                            label = if (isReloading) "…" else "RLD",
                            accent = AlphaCyan,
                            progress = if (isReloading) reloadProg else 1f,
                            enabled = isAlive && !isReloading && (local != null && local.ammo < local.maxAmmo),
                            cooldownText = null,
                            onClick = onReload,
                            baseSize = 48.dp,
                            scale = cfg.scale,
                            testTag = "reload_button",
                        )
                        HudControlId.JUMP -> FloatingAbilityButton(
                            icon = Icons.Default.ArrowUpward,
                            label = "JUMP",
                            accent = AlphaCyan,
                            progress = 1f,
                            enabled = isAlive,
                            cooldownText = null,
                            onClick = onJump,
                            baseSize = 48.dp,
                            scale = cfg.scale,
                            testTag = "jump_button",
                        )
                        HudControlId.EMOTE -> FloatingAbilityButton(
                            icon = Icons.Default.EmojiEmotions,
                            label = "TAUNT",
                            accent = BeaconGold,
                            progress = 1f,
                            enabled = isAlive,
                            cooldownText = null,
                            onClick = onEmote,
                            baseSize = 48.dp,
                            scale = cfg.scale,
                            testTag = "emote_button",
                        )
                        HudControlId.INTERACT -> FloatingAbilityButton(
                            icon = Icons.Default.CenterFocusStrong,
                            label = "USE",
                            accent = BeaconGold,
                            progress = 1f,
                            enabled = isAlive,
                            cooldownText = null,
                            onClick = onInteractBeacon,
                            baseSize = 62.dp,
                            scale = cfg.scale,
                            testTag = "interact_beacon_button",
                            isActive = true,
                        )
                    }
                }
            }
        }

        // 4. Top Tactical HUD Chrome (slim so custom buttons have open space)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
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
                            label = "TOUCH AIM",
                            dotColor = AlphaCyan,
                            icon = Icons.Default.CenterFocusStrong,
                        )
                    } else {
                        val threatColor = when {
                            state.threatLevel >= 5 -> HealthCrit
                            state.threatLevel >= 3 -> BeaconGold
                            else -> HealthGreen
                        }
                        StatusPill(
                            label = "ATK ${state.aiDamageCurrent}",
                            dotColor = threatColor,
                            modifier = Modifier.testTag("hud_solo_threat"),
                        )
                    }
                    if (state.isBehindCover) {
                        StatusPill("COVER", AlphaCyan, icon = Icons.Default.Shield)
                    }
                }

                // Center Scoreboard + Timer (or 3 Lives + Kill Count + Score + Level 1-100)
                TacticalPanel(
                    borderColor = if (state.networkRole == NetworkRole.SOLO_ARENA && state.soloLivesRemaining <= 1) {
                        HealthCrit.copy(alpha = 0.85f)
                    } else {
                        AlphaCyan.copy(alpha = 0.5f)
                    },
                    backgroundColor = ArenaVoid.copy(alpha = 0.82f),
                ) {
                    if (state.networkRole == NetworkRole.SOLO_ARENA) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("KO", style = MaterialTheme.typography.labelSmall, color = AlphaCyan)
                                Text(
                                    text = "${state.totalWaveKills}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = AlphaCyan,
                                    modifier = Modifier.testTag("hud_solo_kills"),
                                )
                            }
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(1.dp),
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.testTag("hud_solo_lives"),
                                ) {
                                    repeat(state.soloMaxLives) { idx ->
                                        val alive = idx < state.soloLivesRemaining
                                        Icon(
                                            imageVector = if (alive) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                            contentDescription = if (alive) "Life remaining" else "Life lost",
                                            tint = if (alive) HealthCrit else InkSecondary.copy(alpha = 0.45f),
                                            modifier = Modifier.size(16.dp),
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
                                Text(
                                    text = "LV.${state.waveNumber}/${MatchManager.MAX_SOLO_LEVEL}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (state.isBossLevel) BeaconGold else OmegaCoral,
                                )
                                Text(
                                    text = "${state.waveKillsRemaining} LEFT",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (state.isBossLevel) BeaconGold else OmegaCoral,
                                )
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("ALPHA", style = MaterialTheme.typography.labelSmall, color = AlphaCyan)
                                Text("${state.alphaScore}", style = MaterialTheme.typography.titleMedium, color = AlphaCyan)
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = formatClock(state.matchTimeRemainingSec),
                                    style = MaterialTheme.typography.titleLarge,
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
                                Text("${state.omegaScore}", style = MaterialTheme.typography.titleMedium, color = OmegaCoral)
                            }
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    IconButton(
                        onClick = onOpenHudCustomize,
                        modifier = Modifier
                            .testTag("hud_layout_button")
                            .clip(CutCornerShape(6.dp))
                            .background(ArenaPanel)
                            .border(1.dp, BeaconGold.copy(alpha = 0.55f), CutCornerShape(6.dp)),
                    ) {
                        Icon(Icons.Default.Tune, contentDescription = "Customize buttons", tint = BeaconGold)
                    }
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

            // Boss Health Bar (every 5 levels + Level 100 Final Boss)
            if (activeBoss != null) {
                val bossColor = if (activeBoss.isFinalBoss) BeaconGold else HealthCrit
                val ratio = (activeBoss.health.toFloat() / activeBoss.maxHealth.coerceAtLeast(1)).coerceIn(0f, 1f)
                TacticalPanel(
                    borderColor = bossColor,
                    backgroundColor = ArenaVoid.copy(alpha = 0.88f),
                    modifier = Modifier.width(340.dp).testTag("hud_boss_bar"),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "★ ${activeBoss.bossTitle ?: "ANIME LEADER"}",
                                style = MaterialTheme.typography.labelLarge,
                                color = bossColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${activeBoss.health}/${activeBoss.maxHealth}",
                                style = MaterialTheme.typography.labelSmall,
                                color = InkPrimary,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(CutCornerShape(3.dp))
                                .background(ArenaPanelSolid),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(ratio)
                                    .fillMaxHeight()
                                    .background(bossColor),
                            )
                        }
                    }
                }
            }

            // Compact Player 200 HP + Ammo Bar (kept slim at top-center so it won't collide with dragged buttons)
            TacticalPanel(
                borderColor = if (local?.shieldActive == true) ShieldBlue else AlphaCyan.copy(alpha = 0.55f),
                backgroundColor = ArenaVoid.copy(alpha = 0.78f),
                modifier = Modifier.width(236.dp),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    SegmentedHealthBar(
                        health = local?.health ?: PlayerState.MAX_HEALTH,
                        maxHealth = PlayerState.MAX_HEALTH,
                        shieldActive = local?.shieldActive == true,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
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

            // Wave / Boss / Threat Announcement Banner
            if (state.waveBannerText != null) {
                TacticalPanel(borderColor = BeaconGold, backgroundColor = ArenaVoid.copy(alpha = 0.90f)) {
                    Text(
                        text = state.waveBannerText,
                        style = MaterialTheme.typography.titleMedium,
                        color = BeaconGold,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 5.dp),
                    )
                }
            }
        }

        // Kill Feed (slim right side under top buttons)
        Column(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(top = 64.dp, end = 14.dp),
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

        // Respawn / Game Over / Champion Overlay
        if ((local != null && !local.isAlive) || state.isFinalBossVictory) {
            val isChampion = state.isFinalBossVictory
            val isGameOver = !isChampion && state.networkRole == NetworkRole.SOLO_ARENA &&
                (state.isSoloGameOver || state.soloLivesRemaining <= 0)
            val accent = if (isChampion) BeaconGold else HealthCrit
            Box(
                modifier = Modifier.fillMaxSize().background(ArenaVoid.copy(alpha = 0.68f)),
                contentAlignment = Alignment.Center,
            ) {
                TacticalPanel(borderColor = accent, backgroundColor = ArenaVoid.copy(alpha = 0.94f)) {
                    Column(
                        modifier = Modifier.padding(horizontal = 32.dp, vertical = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = when {
                                isChampion -> "CHAMPION!"
                                isGameOver -> "GAME OVER"
                                state.networkRole == NetworkRole.SOLO_ARENA -> "LIFE LOST"
                                else -> "ELIMINATED"
                            },
                            style = MaterialTheme.typography.headlineLarge,
                            color = accent,
                        )
                        Spacer(Modifier.height(6.dp))
                        when {
                            isChampion -> Text(
                                text = "LEVEL 100 DEFEATED  •  SCORE ${local?.score ?: 0}",
                                style = MaterialTheme.typography.titleLarge,
                                color = HealthGreen,
                            )
                            isGameOver -> Text(
                                text = "LV.${state.waveNumber}/100  •  KO ${state.totalWaveKills}  •  SCORE ${local?.score ?: 0}",
                                style = MaterialTheme.typography.titleLarge,
                                color = BeaconGold,
                            )
                            else -> {
                                if (state.networkRole == NetworkRole.SOLO_ARENA) {
                                    Text(
                                        text = "${state.soloLivesRemaining} ${if (state.soloLivesRemaining == 1) "LIFE" else "LIVES"} LEFT",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = BeaconGold,
                                    )
                                    Spacer(Modifier.height(2.dp))
                                }
                                Text(
                                    text = "RESPAWNING IN %.1fs".format((local?.respawnRemainingSec ?: 0f).coerceAtLeast(0f)),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = InkPrimary,
                                )
                            }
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
                                        Text(
                                            text = if (p.isBoss) "★ ${p.bossTitle ?: p.name}" else "${p.name} • ${p.appearance.outfit.displayName}",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (p.isBoss) BeaconGold else teamAccentColor(p.team),
                                            maxLines = 1,
                                        )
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
                        verticalArrangement = Arrangement.spacedBy(8.dp),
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
                            text = "BUTTON LAYOUT",
                            onClick = {
                                onTogglePause()
                                onOpenHudCustomize()
                            },
                            icon = Icons.Default.Tune,
                            accent = BeaconGold,
                            filled = false,
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "pause_hud_customize_button",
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
