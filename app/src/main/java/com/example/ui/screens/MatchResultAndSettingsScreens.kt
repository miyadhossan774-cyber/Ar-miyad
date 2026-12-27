package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.manager.MatchManager
import com.example.model.ArenaSettings
import com.example.model.GameUiState
import com.example.model.Team
import com.example.ui.components.TacticalButton
import com.example.ui.components.TacticalPanel
import com.example.ui.components.formatClock
import com.example.ui.components.teamAccentColor
import com.example.ui.theme.AlphaCyan
import com.example.ui.theme.ArenaPanelSolid
import com.example.ui.theme.ArenaVoid
import com.example.ui.theme.BeaconGold
import com.example.ui.theme.HealthCrit
import com.example.ui.theme.HealthGreen
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.OmegaCoral

@Composable
fun MatchResultScreen(
    state: GameUiState,
    onReturnToLobby: () -> Unit,
    onPlayAgainSolo: () -> Unit,
    onMainMenu: () -> Unit,
) {
    val result = state.matchResult
    val isChampion = result?.isChampionVictory == true || state.isFinalBossVictory
    val isSolo = result?.isSoloMode == true || state.isSoloGameOver || isChampion
    val isGameOver = !isChampion && (result?.isGameOver == true || state.isSoloGameOver)
    val localTeam = state.localPlayer?.team ?: Team.ALPHA
    val headline = when {
        isChampion -> "CHAMPION!"
        isGameOver -> "GAME OVER"
        result == null || result.winningTeam == Team.UNASSIGNED -> "DRAW"
        result.winningTeam == localTeam -> "VICTORY"
        else -> "DEFEAT"
    }
    val headlineColor = when (headline) {
        "CHAMPION!" -> BeaconGold
        "VICTORY" -> HealthGreen
        "GAME OVER" -> HealthCrit
        "DEFEAT" -> OmegaCoral
        else -> BeaconGold
    }
    val rankMsg = result?.rankUpdateMessage

    Box(modifier = Modifier.fillMaxSize()) {
        HeroBackdrop(background = state.activeBackground)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 24.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(
                        imageVector = if (isGameOver) Icons.Default.FavoriteBorder else Icons.Default.EmojiEvents,
                        contentDescription = null,
                        tint = headlineColor,
                    )
                    Column {
                        Text(
                            text = headline,
                            style = MaterialTheme.typography.displayMedium,
                            color = headlineColor,
                            modifier = Modifier.testTag("result_headline"),
                        )
                        Text(
                            text = if (isSolo) {
                                val reason = if (isChampion) "LEVEL 100 CLEARED" else "OUT OF LIVES"
                                "SINGLE PLAY  •  $reason  •  LV.${result?.waveReached ?: state.waveNumber}/${MatchManager.MAX_SOLO_LEVEL}  •  ${formatClock(result?.durationPlayedSec ?: 0)}"
                            } else {
                                "${result?.mode?.displayLabel ?: "MATCH"}  •  ${state.activeBackground.displayName}  •  ${formatClock(result?.durationPlayedSec ?: 0)}  •  MVP ${result?.mvpName ?: "—"}"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = InkSecondary,
                        )
                    }
                }
                TacticalPanel(borderColor = headlineColor.copy(alpha = 0.7f)) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(18.dp),
                    ) {
                        if (isSolo) {
                            Text("KO ${result?.soloKills ?: state.totalWaveKills}", style = MaterialTheme.typography.titleLarge, color = AlphaCyan)
                            Text("SCORE ${result?.soloScore ?: state.localPlayer?.score ?: 0}", style = MaterialTheme.typography.titleLarge, color = BeaconGold)
                        } else {
                            Text("ALPHA ${result?.alphaScore ?: state.alphaScore}", style = MaterialTheme.typography.titleLarge, color = AlphaCyan)
                            Text("OMEGA ${result?.omegaScore ?: state.omegaScore}", style = MaterialTheme.typography.titleLarge, color = OmegaCoral)
                        }
                    }
                }
            }

            if (!rankMsg.isNullOrBlank()) {
                val pillColor = when {
                    rankMsg.contains("RANK UP") -> HealthGreen
                    rankMsg.contains("RANK DOWN") -> HealthCrit
                    else -> BeaconGold
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(CutCornerShape(6.dp))
                        .background(ArenaVoid.copy(alpha = 0.85f))
                        .border(1.5.dp, pillColor, CutCornerShape(6.dp))
                        .padding(horizontal = 16.dp, vertical = 7.dp)
                        .testTag("result_rank_banner"),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = rankMsg,
                        style = MaterialTheme.typography.titleMedium,
                        color = pillColor,
                    )
                }
            }

            if (isSolo) {
                TacticalPanel(
                    borderColor = headlineColor.copy(alpha = 0.65f),
                    modifier = Modifier.fillMaxWidth().weight(1f),
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(20.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            SoloSummaryStatCard(
                                label = "TOTAL KILLS",
                                value = "${result?.soloKills ?: state.totalWaveKills}",
                                accent = AlphaCyan,
                                modifier = Modifier.weight(1f),
                            )
                            SoloSummaryStatCard(
                                label = "FINAL SCORE",
                                value = "${result?.soloScore ?: state.localPlayer?.score ?: 0}",
                                accent = BeaconGold,
                                modifier = Modifier.weight(1f),
                            )
                            SoloSummaryStatCard(
                                label = "LEVEL REACHED",
                                value = "${result?.waveReached ?: state.waveNumber}/100",
                                accent = HealthGreen,
                                modifier = Modifier.weight(1f),
                            )
                            SoloSummaryStatCard(
                                label = if (isChampion) "RANK" else "LIVES LEFT",
                                value = if (isChampion) state.settings.rank.tier.displayName else "0 / ${state.soloMaxLives}",
                                accent = if (isChampion) BeaconGold else HealthCrit,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            } else {
                TacticalPanel(
                    borderColor = AlphaCyan.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth().weight(1f),
                ) {
                    Column(modifier = Modifier.fillMaxSize().padding(14.dp)) {
                        Text("MATCH SCOREBOARD", style = MaterialTheme.typography.labelLarge, color = AlphaCyan)
                        Spacer(Modifier.height(8.dp))
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            itemsIndexed(result?.standings ?: state.players) { index, p ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(CutCornerShape(6.dp))
                                        .background(ArenaPanelSolid)
                                        .padding(horizontal = 14.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Text("#${index + 1}", style = MaterialTheme.typography.labelLarge, color = BeaconGold)
                                        Text(
                                            text = "${p.name} (${p.appearance.outfit.displayName})",
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = teamAccentColor(p.team),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                                        Text("${p.kills} K", style = MaterialTheme.typography.labelMedium, color = HealthGreen)
                                        Text("${p.deaths} D", style = MaterialTheme.typography.labelMedium, color = InkSecondary)
                                        Text("${p.score} PTS", style = MaterialTheme.typography.labelLarge, color = BeaconGold)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
            ) {
                TacticalButton(
                    text = "MAIN MENU",
                    onClick = onMainMenu,
                    icon = Icons.Default.Home,
                    accent = OmegaCoral,
                    filled = false,
                    testTag = "result_menu_button",
                )
                if (isSolo) {
                    TacticalButton(
                        text = "PLAY AGAIN",
                        onClick = onPlayAgainSolo,
                        icon = Icons.Default.Replay,
                        accent = AlphaCyan,
                        testTag = "result_play_again_button",
                    )
                } else {
                    TacticalButton(
                        text = "RETURN TO LOBBY",
                        onClick = onReturnToLobby,
                        icon = Icons.Default.Replay,
                        accent = AlphaCyan,
                        testTag = "result_lobby_button",
                    )
                }
            }
        }
    }
}

@Composable
private fun SoloSummaryStatCard(
    label: String,
    value: String,
    accent: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
) {
    TacticalPanel(
        borderColor = accent.copy(alpha = 0.65f),
        backgroundColor = ArenaPanelSolid,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(vertical = 22.dp, horizontal = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = InkSecondary)
            Text(value, style = MaterialTheme.typography.headlineLarge, color = accent, maxLines = 1)
        }
    }
}

@Composable
fun SettingsDialog(
    state: GameUiState,
    onSave: (ArenaSettings) -> Unit,
    onOpenCustomize: () -> Unit,
    onOpenBackgrounds: () -> Unit,
    onOpenProfile: () -> Unit,
    onOpenHudCustomize: () -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember(state.settings.playerName) { mutableStateOf(state.settings.playerName) }
    var haptics by remember(state.settings.hapticsEnabled) { mutableStateOf(state.settings.hapticsEnabled) }
    var showGrid by remember(state.settings.showArenaGrid) { mutableStateOf(state.settings.showArenaGrid) }
    var sensitivity by remember(state.settings.lookSensitivity) { mutableFloatStateOf(state.settings.lookSensitivity) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        TacticalPanel(
            borderColor = AlphaCyan,
            backgroundColor = ArenaVoid.copy(alpha = 0.96f),
            modifier = Modifier.width(640.dp).padding(16.dp),
        ) {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("GAME & CONTROL SETTINGS", style = MaterialTheme.typography.headlineLarge, color = AlphaCyan)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = name,
                            onValueChange = { name = it.uppercase().take(14) },
                            label = { Text("PLAYER CALLSIGN") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("settings_callsign_input"),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = AlphaCyan,
                                unfocusedBorderColor = AlphaCyan.copy(alpha = 0.45f),
                                focusedTextColor = InkPrimary,
                                unfocusedTextColor = InkPrimary,
                                focusedLabelColor = AlphaCyan,
                            ),
                        )
                        Text("AIM SENSITIVITY (%.1fx)".format(sensitivity), style = MaterialTheme.typography.labelSmall, color = InkSecondary)
                        Slider(
                            value = sensitivity,
                            onValueChange = { sensitivity = it },
                            valueRange = 0.4f..2.2f,
                            colors = SliderDefaults.colors(thumbColor = AlphaCyan, activeTrackColor = AlphaCyan),
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(CutCornerShape(6.dp))
                                .background(ArenaPanelSolid)
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                        ) {
                            Text(
                                text = "CONTROL: JOYSTICK + TOUCH SWIPE (NO PHONE TILT)",
                                style = MaterialTheme.typography.labelSmall,
                                color = BeaconGold,
                            )
                        }
                    }

                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        SettingToggleRow("Tactical Haptics", haptics) { haptics = it }
                        SettingToggleRow("Arena Floor Grid", showGrid) { showGrid = it }
                        Spacer(Modifier.height(2.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TacticalButton(
                                text = "PROFILE",
                                onClick = {
                                    onDismiss()
                                    onOpenProfile()
                                },
                                accent = AlphaCyan,
                                filled = false,
                                modifier = Modifier.weight(1f),
                                testTag = "settings_profile_button",
                            )
                            TacticalButton(
                                text = "BUTTONS",
                                onClick = {
                                    onDismiss()
                                    onOpenHudCustomize()
                                },
                                accent = BeaconGold,
                                filled = false,
                                modifier = Modifier.weight(1f),
                                testTag = "settings_buttons_button",
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TacticalButton(
                                text = "OUTFIT",
                                onClick = {
                                    onDismiss()
                                    onOpenCustomize()
                                },
                                accent = HealthGreen,
                                filled = false,
                                modifier = Modifier.weight(1f),
                            )
                            TacticalButton(
                                text = "MAPS",
                                onClick = {
                                    onDismiss()
                                    onOpenBackgrounds()
                                },
                                accent = OmegaCoral,
                                filled = false,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
                ) {
                    TacticalButton(text = "CANCEL", onClick = onDismiss, accent = OmegaCoral, filled = false)
                    TacticalButton(
                        text = "SAVE",
                        onClick = {
                            onSave(
                                state.settings.copy(
                                    playerName = name,
                                    useGyroTracking = false,
                                    hapticsEnabled = haptics,
                                    lookSensitivity = sensitivity,
                                    showArenaGrid = showGrid,
                                ),
                            )
                            onDismiss()
                        },
                        accent = AlphaCyan,
                        testTag = "settings_save_button",
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge, color = InkPrimary)
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedThumbColor = ArenaVoid, checkedTrackColor = AlphaCyan),
        )
    }
}
