package com.example.ui.screens

import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.DiscoveredRoom
import com.example.model.GameUiState
import com.example.model.NetworkRole
import com.example.model.PlayerActionAnim
import com.example.model.PlayerState
import com.example.model.Team
import com.example.ui.components.StatusPill
import com.example.ui.components.TacticalButton
import com.example.ui.components.TacticalPanel
import com.example.ui.components.drawAnimeCharacter
import com.example.ui.components.teamAccentColor
import com.example.ui.theme.AlphaCyan
import com.example.ui.theme.ArenaPanelSolid
import com.example.ui.theme.BeaconGold
import com.example.ui.theme.HealthCrit
import com.example.ui.theme.HealthGreen
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.OmegaCoral

@Composable
fun LobbyBrowserScreen(
    state: GameUiState,
    onJoinRoom: (DiscoveredRoom) -> Unit,
    onJoinByCodeOrIp: (String) -> Unit,
    onBack: () -> Unit,
) {
    var joinInput by remember { mutableStateOf("") }

    Box(modifier = Modifier.fillMaxSize()) {
        HeroBackdrop(background = state.activeBackground)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 24.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("browser_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = InkPrimary)
                    }
                    Spacer(Modifier.width(6.dp))
                    Text("JOIN LAN ROOM", style = MaterialTheme.typography.headlineLarge, color = InkPrimary)
                }
                StatusPill(
                    label = "YOUR IP ${state.localIpAddress}",
                    dotColor = HealthGreen,
                    icon = Icons.Default.Wifi,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth().weight(1f),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                TacticalPanel(
                    borderColor = AlphaCyan.copy(alpha = 0.6f),
                    modifier = Modifier.weight(0.85f).fillMaxHeight(),
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(16.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("ROOM CODE OR HOST IP", style = MaterialTheme.typography.titleMedium, color = AlphaCyan)
                            OutlinedTextField(
                                value = joinInput,
                                onValueChange = { joinInput = it.uppercase().take(18) },
                                placeholder = { Text("e.g. A7K3M2 or 192.168.43.1", style = MaterialTheme.typography.bodyMedium) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("join_code_input"),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = AlphaCyan,
                                    unfocusedBorderColor = AlphaCyan.copy(alpha = 0.45f),
                                    focusedTextColor = InkPrimary,
                                    unfocusedTextColor = InkPrimary,
                                    focusedContainerColor = ArenaPanelSolid,
                                    unfocusedContainerColor = ArenaPanelSolid,
                                ),
                            )
                            Text(
                                text = "Connect both phones to the same Wi-Fi network or Mobile Hotspot — zero internet required.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = InkSecondary,
                            )
                            if (state.errorMessage != null) {
                                Text(state.errorMessage, style = MaterialTheme.typography.labelSmall, color = HealthCrit)
                            }
                        }

                        TacticalButton(
                            text = "CONNECT",
                            onClick = { onJoinByCodeOrIp(joinInput) },
                            icon = Icons.Default.PlayArrow,
                            accent = AlphaCyan,
                            enabled = joinInput.isNotBlank(),
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "join_connect_button",
                        )
                    }
                }

                TacticalPanel(
                    borderColor = OmegaCoral.copy(alpha = 0.55f),
                    modifier = Modifier.weight(1.25f).fillMaxHeight(),
                ) {
                    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Default.Radar, contentDescription = null, tint = OmegaCoral, modifier = Modifier.size(18.dp))
                                Text("DISCOVERED ROOMS", style = MaterialTheme.typography.titleMedium, color = InkPrimary)
                            }
                            if (state.isScanningRooms) {
                                CircularProgressIndicator(color = AlphaCyan, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                            }
                        }

                        Spacer(Modifier.height(10.dp))

                        if (state.discoveredRooms.isEmpty()) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("SCANNING LOCAL WI-FI / HOTSPOT…", style = MaterialTheme.typography.labelMedium, color = InkSecondary)
                                    Spacer(Modifier.height(4.dp))
                                    Text("Ask the host to tap Create Room, or enter their IP on the left.", style = MaterialTheme.typography.bodyMedium, color = InkSecondary.copy(alpha = 0.75f))
                                }
                            }
                        } else {
                            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(state.discoveredRooms, key = { "${it.hostIp}:${it.roomCode}" }) { room ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(CutCornerShape(6.dp))
                                            .background(ArenaPanelSolid)
                                            .border(1.dp, AlphaCyan.copy(alpha = 0.45f), CutCornerShape(6.dp))
                                            .clickable { onJoinRoom(room) }
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "${room.hostName}  •  ${room.roomCode}",
                                                style = MaterialTheme.typography.titleMedium,
                                                color = InkPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                text = "${room.background.displayName}  •  ${room.mode.displayLabel}  •  ${room.hostIp}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = AlphaCyan,
                                            )
                                        }
                                        StatusPill(
                                            label = "${room.playerCount}/${room.maxPlayers}",
                                            dotColor = if (room.inMatch) BeaconGold else HealthGreen,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun RoomLobbyScreen(
    state: GameUiState,
    onSwitchTeam: (Team) -> Unit,
    onOpenCustomize: () -> Unit,
    onOpenBackgroundSelect: () -> Unit,
    onStartOrReady: () -> Unit,
    onLeave: () -> Unit,
) {
    val alphaPlayers = state.players.filter { it.team == Team.ALPHA }
    val omegaPlayers = state.players.filter { it.team == Team.OMEGA }
    val isHost = state.networkRole == NetworkRole.HOST

    Box(modifier = Modifier.fillMaxSize()) {
        HeroBackdrop(background = state.activeBackground)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 24.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onLeave, modifier = Modifier.testTag("lobby_leave_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Leave room", tint = InkPrimary)
                    }
                    Spacer(Modifier.width(4.dp))
                    Column {
                        Text(
                            text = "ROOM ${state.roomCode.ifBlank { "LAN" }}  •  ${state.selectedMode.displayLabel}",
                            style = MaterialTheme.typography.headlineLarge,
                            color = InkPrimary,
                        )
                        Text(
                            text = "HOST IP ${state.hostIp.ifBlank { state.localIpAddress }}  •  MAP: ${state.activeBackground.displayName}  •  ${state.players.size}/${state.selectedMode.maxPlayers}",
                            style = MaterialTheme.typography.labelSmall,
                            color = AlphaCyan,
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatusPill(
                        label = "OUTFIT",
                        dotColor = HealthGreen,
                        icon = Icons.Default.Checkroom,
                        onClick = onOpenCustomize,
                        modifier = Modifier.testTag("lobby_customize_button"),
                    )
                    if (isHost) {
                        StatusPill(
                            label = "CHANGE MAP",
                            dotColor = BeaconGold,
                            icon = Icons.Default.Image,
                            onClick = onOpenBackgroundSelect,
                            modifier = Modifier.testTag("lobby_map_button"),
                        )
                    } else {
                        StatusPill(state.activeBackground.displayName, BeaconGold)
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().weight(1f),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                TeamRosterPanel(
                    team = Team.ALPHA,
                    players = alphaPlayers,
                    onJoinTeam = { onSwitchTeam(Team.ALPHA) },
                    isLocalOnTeam = state.localPlayer?.team == Team.ALPHA,
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                )
                TeamRosterPanel(
                    team = Team.OMEGA,
                    players = omegaPlayers,
                    onJoinTeam = { onSwitchTeam(Team.OMEGA) },
                    isLocalOnTeam = state.localPlayer?.team == Team.OMEGA,
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = state.bannerMessage ?: "Share Room Code ${state.roomCode} or IP ${state.hostIp} • Outfits & map sync live!",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (state.bannerMessage != null) BeaconGold else InkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(12.dp))
                TacticalButton(
                    text = if (isHost) "START MATCH" else "READY TO FIGHT",
                    onClick = onStartOrReady,
                    icon = Icons.Default.PlayArrow,
                    accent = if (isHost) AlphaCyan else HealthGreen,
                    testTag = "lobby_deploy_button",
                )
            }
        }
    }
}

@Composable
private fun TeamRosterPanel(
    team: Team,
    players: List<PlayerState>,
    onJoinTeam: () -> Unit,
    isLocalOnTeam: Boolean,
    modifier: Modifier = Modifier,
) {
    val accent = teamAccentColor(team)

    TacticalPanel(
        borderColor = accent.copy(alpha = if (isLocalOnTeam) 0.9f else 0.45f),
        modifier = modifier,
    ) {
        Column(modifier = Modifier.fillMaxSize().padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "TEAM ${team.label} (${players.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = accent,
                )
                if (!isLocalOnTeam) {
                    StatusPill(
                        label = "JOIN",
                        dotColor = accent,
                        icon = Icons.Default.SwapHoriz,
                        onClick = onJoinTeam,
                        modifier = Modifier.testTag("switch_team_${team.name.lowercase()}"),
                    )
                } else {
                    StatusPill("YOUR TEAM", accent)
                }
            }
            Spacer(Modifier.height(8.dp))
            if (players.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("Open Slot", style = MaterialTheme.typography.bodyMedium, color = InkSecondary.copy(alpha = 0.7f))
                }
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(players, key = { it.id }) { p ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(CutCornerShape(6.dp))
                                .background(ArenaPanelSolid)
                                .border(1.dp, accent.copy(alpha = 0.35f), CutCornerShape(6.dp))
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                // Live mini preview of each player's custom anime outfit!
                                Canvas(modifier = Modifier.size(34.dp)) {
                                    drawAnimeCharacter(
                                        appearance = p.appearance,
                                        animState = PlayerActionAnim.IDLE,
                                        cx = size.width * 0.5f,
                                        cy = size.height * 0.58f,
                                        unit = 15f,
                                        phase = 0f,
                                    )
                                }
                                Column {
                                    Text(
                                        text = p.name + if (p.isLocal) " (YOU)" else "",
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = InkPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "${p.appearance.outfit.displayName} • ${p.appearance.hairStyle.displayName}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = accent,
                                    )
                                }
                            }
                            Text(
                                text = if (p.isHost) "HOST" else "200 HP",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (p.isHost) BeaconGold else accent,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun WaitingForPlayersScreen(
    state: GameUiState,
    onLeave: () -> Unit,
) {
    Box(modifier = Modifier.fillMaxSize()) {
        HeroBackdrop(background = state.activeBackground)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(28.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            CircularProgressIndicator(color = AlphaCyan, strokeWidth = 3.dp, modifier = Modifier.size(48.dp))
            Spacer(Modifier.height(16.dp))
            Text("READY IN ${state.activeBackground.displayName}", style = MaterialTheme.typography.headlineLarge, color = AlphaCyan)
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Waiting for host to start match (${state.players.size}/${state.selectedMode.maxPlayers} players)…",
                style = MaterialTheme.typography.bodyLarge,
                color = InkSecondary,
            )
            Spacer(Modifier.height(20.dp))
            TacticalButton(
                text = "LEAVE ROOM",
                onClick = onLeave,
                accent = OmegaCoral,
                filled = false,
                testTag = "waiting_leave_button",
            )
        }
    }
}
