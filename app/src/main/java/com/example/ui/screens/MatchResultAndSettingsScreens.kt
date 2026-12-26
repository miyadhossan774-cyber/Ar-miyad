package com.example.ui.screens

import androidx.compose.foundation.background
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
import com.example.ui.theme.HealthGreen
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.OmegaCoral

@Composable
fun MatchResultScreen(
    state: GameUiState,
    onReturnToLobby: () -> Unit,
    onMainMenu: () -> Unit,
) {
    val result = state.matchResult
    val localTeam = state.localPlayer?.team ?: Team.ALPHA
    val headline = when {
        result == null || result.winningTeam == Team.UNASSIGNED -> "DRAW"
        result.winningTeam == localTeam -> "VICTORY"
        else -> "DEFEAT"
    }
    val headlineColor = when (headline) {
        "VICTORY" -> HealthGreen
        "DEFEAT" -> OmegaCoral
        else -> BeaconGold
    }

    Box(modifier = Modifier.fillMaxSize()) {
        HeroBackdrop()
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
                    Icon(Icons.Default.EmojiEvents, contentDescription = null, tint = headlineColor)
                    Column {
                        Text(headline, style = MaterialTheme.typography.displayMedium, color = headlineColor)
                        Text(
                            text = "${result?.mode?.displayLabel ?: "MATCH"}  •  ${formatClock(result?.durationPlayedSec ?: 0)}  •  MVP ${result?.mvpName ?: "—"}",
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
                        Text("ALPHA ${result?.alphaScore ?: state.alphaScore}", style = MaterialTheme.typography.titleLarge, color = AlphaCyan)
                        Text("OMEGA ${result?.omegaScore ?: state.omegaScore}", style = MaterialTheme.typography.titleLarge, color = OmegaCoral)
                    }
                }
            }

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
                                        text = p.name,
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

@Composable
fun SettingsDialog(
    state: GameUiState,
    onSave: (ArenaSettings) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember(state.settings.playerName) { mutableStateOf(state.settings.playerName) }
    var simAr by remember(state.settings.simulatedAr) { mutableStateOf(state.settings.simulatedAr) }
    var useGyro by remember(state.settings.useGyroTracking) { mutableStateOf(state.settings.useGyroTracking) }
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
            modifier = Modifier.width(620.dp).padding(16.dp),
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("AR & GAME SETTINGS", style = MaterialTheme.typography.headlineLarge, color = AlphaCyan)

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
                        Text(
                            text = "LOOK SENSITIVITY (%.1fx)".format(sensitivity),
                            style = MaterialTheme.typography.labelSmall,
                            color = InkSecondary,
                        )
                        Slider(
                            value = sensitivity,
                            onValueChange = { sensitivity = it },
                            valueRange = 0.4f..2.2f,
                            colors = SliderDefaults.colors(
                                thumbColor = AlphaCyan,
                                activeTrackColor = AlphaCyan,
                            ),
                        )
                        Text(
                            text = "DEVICE: ${if (state.arTelemetry.isCameraHardwareAvailable) "Camera OK" else "No Camera"}  •  ${if (state.arTelemetry.hasGyroscope) "Gyro OK" else "Touch Look"}  •  IP ${state.localIpAddress}",
                            style = MaterialTheme.typography.labelSmall,
                            color = BeaconGold,
                        )
                    }

                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        SettingToggleRow("Simulated AR Mode", simAr) { simAr = it }
                        SettingToggleRow("Gyroscope Tracking", useGyro) { useGyro = it }
                        SettingToggleRow("Tactical Haptics", haptics) { haptics = it }
                        SettingToggleRow("Arena Floor Grid", showGrid) { showGrid = it }
                    }
                }

                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
                ) {
                    TacticalButton(
                        text = "CANCEL",
                        onClick = onDismiss,
                        accent = OmegaCoral,
                        filled = false,
                        testTag = "settings_cancel_button",
                    )
                    TacticalButton(
                        text = "SAVE",
                        onClick = {
                            onSave(
                                ArenaSettings(
                                    playerName = name,
                                    simulatedAr = simAr,
                                    useGyroTracking = useGyro,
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
            colors = SwitchDefaults.colors(
                checkedThumbColor = ArenaVoid,
                checkedTrackColor = AlphaCyan,
            ),
        )
    }
}
