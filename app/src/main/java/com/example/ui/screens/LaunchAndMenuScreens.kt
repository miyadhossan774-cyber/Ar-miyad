package com.example.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.model.GameMode
import com.example.model.GameUiState
import com.example.ui.components.StatusPill
import com.example.ui.components.TacticalButton
import com.example.ui.components.TacticalPanel
import com.example.ui.theme.AlphaCyan
import com.example.ui.theme.ArenaPanel
import com.example.ui.theme.ArenaVoid
import com.example.ui.theme.BeaconGold
import com.example.ui.theme.HealthGreen
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.OmegaCoral

@Composable
fun HeroBackdrop(modifier: Modifier = Modifier) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_arena_hero)
    } else null
    Box(modifier = modifier.fillMaxSize().background(ArenaVoid)) {
        AsyncImage(
            model = R.drawable.img_arena_hero,
            contentDescription = null,
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            ArenaVoid.copy(alpha = 0.88f),
                            ArenaVoid.copy(alpha = 0.56f),
                            ArenaVoid.copy(alpha = 0.82f),
                        ),
                    ),
                ),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            ArenaVoid.copy(alpha = 0.65f),
                            Color.Transparent,
                            ArenaVoid.copy(alpha = 0.85f),
                        ),
                    ),
                ),
        )
    }
}

@Composable
fun LaunchScreen(
    onEnter: () -> Unit,
) {
    val infinite = rememberInfiniteTransition(label = "launch_glow")
    val pulseAlpha by infinite.animateFloat(
        initialValue = 0.65f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            tween(1100, easing = FastOutSlowInEasing),
            RepeatMode.Reverse,
        ),
        label = "pulse",
    )

    Box(modifier = Modifier.fillMaxSize()) {
        HeroBackdrop()
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 36.dp, vertical = 22.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StatusPill("LANDSCAPE AR", AlphaCyan)
                StatusPill("LAN • NO INTERNET NEEDED", HealthGreen, icon = Icons.Default.Wifi)
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Image(
                    painter = painterResource(R.drawable.img_icon_symbol),
                    contentDescription = "AR Arena emblem",
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CutCornerShape(14.dp))
                        .border(1.5.dp, AlphaCyan.copy(alpha = 0.7f), CutCornerShape(14.dp)),
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "AR ARENA",
                    style = MaterialTheme.typography.displayLarge,
                    color = InkPrimary,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "LIVE CAMERA  •  WI-FI & HOTSPOT  •  UP TO 12 PLAYERS",
                    style = MaterialTheme.typography.labelMedium,
                    color = AlphaCyan,
                    maxLines = 1,
                )
            }

            TacticalButton(
                text = "PLAY",
                onClick = onEnter,
                icon = Icons.Default.PlayArrow,
                accent = AlphaCyan,
                modifier = Modifier
                    .width(220.dp)
                    .alpha(pulseAlpha),
                testTag = "launch_play_button",
            )
        }
    }
}

@Composable
fun MainMenuScreen(
    state: GameUiState,
    onCreateRoom: () -> Unit,
    onJoinRoom: () -> Unit,
    onCalibrationLab: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val avatarPreview = if (LocalInspectionMode.current) painterResource(R.drawable.img_avatar_alpha) else null
    Box(modifier = Modifier.fillMaxSize()) {
        HeroBackdrop()

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 24.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // Top Identity Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AsyncImage(
                        model = R.drawable.img_avatar_alpha,
                        contentDescription = "Player avatar",
                        placeholder = avatarPreview,
                        error = avatarPreview,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CutCornerShape(8.dp))
                            .border(1.5.dp, AlphaCyan, CutCornerShape(8.dp)),
                    )
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            text = state.settings.playerName,
                            style = MaterialTheme.typography.titleLarge,
                            color = InkPrimary,
                        )
                        Text(
                            text = "IP ${state.localIpAddress}  •  ${if (state.settings.simulatedAr) "SIM AR" else "CAM AR"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = AlphaCyan,
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    StatusPill(
                        label = if (state.arTelemetry.isArCoreInstalled) "ARCORE READY" else "SENSOR AR",
                        dotColor = if (state.arTelemetry.isArCoreInstalled) HealthGreen else BeaconGold,
                    )
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier
                            .testTag("menu_settings_button")
                            .clip(CutCornerShape(8.dp))
                            .background(ArenaPanel)
                            .border(1.dp, AlphaCyan.copy(alpha = 0.5f), CutCornerShape(8.dp)),
                    ) {
                        Icon(Icons.Default.Settings, contentDescription = "Settings", tint = InkPrimary)
                    }
                }
            }

            // Asymmetric Landscape Content Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(20.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier.weight(1.1f),
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(
                        text = "TACTICAL MULTIPLAYER",
                        style = MaterialTheme.typography.labelMedium,
                        color = OmegaCoral,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "AR ARENA",
                        style = MaterialTheme.typography.displayLarge,
                        color = InkPrimary,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Project live holographic cover, energy beacons, and opposing squads onto your room over local Wi-Fi or Mobile Hotspot.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = InkSecondary,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(0.95f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
                ) {
                    TacticalButton(
                        text = "CREATE ROOM",
                        onClick = onCreateRoom,
                        icon = Icons.Default.AddCircle,
                        accent = AlphaCyan,
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "menu_create_room_button",
                    )
                    TacticalButton(
                        text = "JOIN LAN ROOM",
                        onClick = onJoinRoom,
                        icon = Icons.Default.Radar,
                        accent = OmegaCoral,
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "menu_join_room_button",
                    )
                    TacticalButton(
                        text = "CALIBRATION LAB",
                        onClick = onCalibrationLab,
                        icon = Icons.Default.CenterFocusStrong,
                        accent = BeaconGold,
                        filled = false,
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "menu_lab_button",
                    )
                }
            }

            // Footer Quick Hints
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "1v1  •  2v2  •  4v4  •  CUSTOM (12 MAX)",
                    style = MaterialTheme.typography.labelSmall,
                    color = InkSecondary,
                )
                Text(
                    text = "HP 200  •  UDP/TCP LAN SYNC",
                    style = MaterialTheme.typography.labelSmall,
                    color = InkSecondary,
                )
            }
        }
    }
}

@Composable
fun ModeSelectScreen(
    onSelectMode: (GameMode) -> Unit,
    onBack: () -> Unit,
) {
    Box(modifier = Modifier.fillMaxSize()) {
        HeroBackdrop()
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 24.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("mode_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = InkPrimary)
                    }
                    Spacer(Modifier.width(6.dp))
                    Text("SELECT MATCH MODE", style = MaterialTheme.typography.headlineLarge, color = InkPrimary)
                }
                StatusPill("LOCAL WI-FI HOST", AlphaCyan, icon = Icons.Default.Wifi)
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GameMode.entries.forEachIndexed { idx, mode ->
                    val accent = when (idx) {
                        0 -> AlphaCyan
                        1 -> HealthGreen
                        2 -> OmegaCoral
                        else -> BeaconGold
                    }
                    TacticalPanel(
                        borderColor = accent.copy(alpha = 0.7f),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(0.86f)
                            .testTag("mode_card_${mode.name.lowercase()}")
                            .clickable { onSelectMode(mode) },
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column {
                                Icon(
                                    Icons.Default.Groups,
                                    contentDescription = null,
                                    tint = accent,
                                    modifier = Modifier.size(26.dp),
                                )
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    text = mode.displayLabel,
                                    style = MaterialTheme.typography.displayMedium,
                                    color = accent,
                                    maxLines = 1,
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "${mode.maxPlayers} PLAYERS MAX",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = InkPrimary,
                                )
                            }
                            Column {
                                Text(
                                    text = mode.description,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = InkSecondary,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    text = "FIRST TO ${mode.targetKills} KO  •  ${mode.durationSeconds / 60}M",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = accent,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
