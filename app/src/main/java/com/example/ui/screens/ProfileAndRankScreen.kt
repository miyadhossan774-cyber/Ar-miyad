package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Tune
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.model.GameUiState
import com.example.model.RankTier
import com.example.ui.components.StatusPill
import com.example.ui.components.TacticalButton
import com.example.ui.components.TacticalPanel
import com.example.ui.theme.AlphaCyan
import com.example.ui.theme.ArenaPanelSolid
import com.example.ui.theme.BeaconGold
import com.example.ui.theme.HealthCrit
import com.example.ui.theme.HealthGreen
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.OmegaCoral
import java.io.File

/**
 * Profile & Rank screen featuring:
 * - Zero-permission Android Photo Picker to set a gallery profile picture
 * - Editable player callsign
 * - Rank tier ladder (every win = Rank Up; 2 consecutive losses = Rank Down)
 * - Level 1-100 Solo Challenge best progress & quick links to Outfit / Button Layout
 */
@Composable
fun ProfileAndRankScreen(
    state: GameUiState,
    onPickAvatarUri: (Uri) -> Unit,
    onSaveCallsign: (String) -> Unit,
    onOpenHudCustomize: () -> Unit,
    onOpenOutfitCustomize: () -> Unit,
    onBack: () -> Unit,
) {
    val rank = state.settings.rank
    val rankColor = Color(rank.tier.colorHex)
    var callsign by remember(state.settings.playerName) { mutableStateOf(state.settings.playerName) }

    // Zero-permission Android Photo Picker (Play Policy compliant!)
    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri: Uri? ->
        if (uri != null) onPickAvatarUri(uri)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        HeroBackdrop(background = state.activeBackground)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 24.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("profile_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = InkPrimary)
                    }
                    Spacer(Modifier.width(6.dp))
                    Text("PROFILE & RANK", style = MaterialTheme.typography.headlineLarge, color = InkPrimary)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatusPill(
                        label = "BUTTONS",
                        dotColor = BeaconGold,
                        icon = Icons.Default.Tune,
                        onClick = onOpenHudCustomize,
                        modifier = Modifier.testTag("profile_hud_customize_pill"),
                    )
                    StatusPill(
                        label = "OUTFIT",
                        dotColor = HealthGreen,
                        icon = Icons.Default.Checkroom,
                        onClick = onOpenOutfitCustomize,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().weight(1f),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // Left Card: Gallery Profile Photo + Callsign
                TacticalPanel(
                    borderColor = AlphaCyan.copy(alpha = 0.65f),
                    modifier = Modifier.weight(0.9f).fillMaxHeight(),
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                modifier = Modifier
                                    .size(104.dp)
                                    .clip(CircleShape)
                                    .background(ArenaPanelSolid)
                                    .border(2.5.dp, rankColor, CircleShape)
                                    .testTag("profile_avatar_picker")
                                    .clickable {
                                        photoPicker.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                        )
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                val avatarPath = state.settings.profileAvatarPath
                                if (avatarPath != null && File(avatarPath).exists()) {
                                    AsyncImage(
                                        model = File(avatarPath),
                                        contentDescription = "Profile photo",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                } else {
                                    Icon(
                                        Icons.Default.Person,
                                        contentDescription = "Default profile icon",
                                        tint = AlphaCyan,
                                        modifier = Modifier.size(54.dp),
                                    )
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            TacticalButton(
                                text = "PICK FROM GALLERY",
                                onClick = {
                                    photoPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                    )
                                },
                                icon = Icons.Default.PhotoLibrary,
                                accent = AlphaCyan,
                                filled = false,
                                testTag = "profile_pick_gallery_button",
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            OutlinedTextField(
                                value = callsign,
                                onValueChange = { callsign = it.uppercase().take(14) },
                                label = { Text("PLAYER NAME") },
                                singleLine = true,
                                modifier = Modifier.weight(1f).testTag("profile_name_input"),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = AlphaCyan,
                                    unfocusedBorderColor = AlphaCyan.copy(alpha = 0.45f),
                                    focusedTextColor = InkPrimary,
                                    unfocusedTextColor = InkPrimary,
                                    focusedLabelColor = AlphaCyan,
                                ),
                            )
                            TacticalButton(
                                text = "SAVE",
                                onClick = { onSaveCallsign(callsign) },
                                accent = HealthGreen,
                                testTag = "profile_save_name_button",
                            )
                        }
                    }
                }

                // Right Card: Rank Tier + Win/Loss Rules + Solo Level 100 Progress
                TacticalPanel(
                    borderColor = rankColor.copy(alpha = 0.75f),
                    modifier = Modifier.weight(1.1f).fillMaxHeight(),
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(18.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                    ) {
                        // Rank Headline
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    Icons.Default.EmojiEvents,
                                    contentDescription = "Rank emblem",
                                    tint = rankColor,
                                    modifier = Modifier.size(36.dp),
                                )
                                Column {
                                    Text("CURRENT RANK", style = MaterialTheme.typography.labelSmall, color = InkSecondary)
                                    Text(
                                        text = if (rank.tier == RankTier.LEGEND) "LEGEND ★${rank.stars}" else rank.tier.displayName,
                                        style = MaterialTheme.typography.displaySmall,
                                        color = rankColor,
                                        modifier = Modifier.testTag("profile_rank_tier"),
                                    )
                                }
                            }
                            Text(
                                text = if (rank.consecutiveLosses == 1) "STREAK: 1/2 LOSS!" else "W ${rank.wins} / L ${rank.losses}",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (rank.consecutiveLosses == 1) HealthCrit else HealthGreen,
                            )
                        }

                        // Rank Ladder Strip
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            RankTier.entries.forEach { tier ->
                                val active = tier.ordinal <= rank.tier.ordinal
                                val c = Color(tier.colorHex)
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(10.dp)
                                        .clip(CutCornerShape(3.dp))
                                        .background(if (active) c else ArenaPanelSolid)
                                        .border(0.8.dp, c.copy(alpha = 0.6f), CutCornerShape(3.dp)),
                                )
                            }
                        }

                        // Rules & Stats Grid
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            StatTile("WINS", "${rank.wins}", HealthGreen, Modifier.weight(1f))
                            StatTile("LOSSES", "${rank.losses}", OmegaCoral, Modifier.weight(1f))
                            StatTile("BEST LVL", "${state.settings.bestSoloLevel}/100", BeaconGold, Modifier.weight(1f))
                            StatTile("BEST PTS", "${state.settings.bestSoloScore}", AlphaCyan, Modifier.weight(1f))
                        }

                        // Rule reminder
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(CutCornerShape(6.dp))
                                .background(ArenaPanelSolid)
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                        ) {
                            Text(
                                text = "WIN MATCH = RANK UP  •  2 LOSSES IN A ROW = RANK DOWN  •  100 LVL BOSS CHALLENGE",
                                style = MaterialTheme.typography.labelSmall,
                                color = BeaconGold,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(CutCornerShape(6.dp))
            .background(ArenaPanelSolid)
            .border(1.dp, accent.copy(alpha = 0.45f), CutCornerShape(6.dp))
            .padding(vertical = 10.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = InkSecondary)
        Spacer(Modifier.height(2.dp))
        Text(value, style = MaterialTheme.typography.titleMedium, color = accent)
    }
}
