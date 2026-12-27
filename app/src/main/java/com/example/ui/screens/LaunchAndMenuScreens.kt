package com.example.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Tune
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.R
import com.example.model.ArenaBackground
import com.example.model.GameMode
import com.example.model.GameUiState
import com.example.model.PlayerActionAnim
import com.example.model.RankTier
import com.example.ui.components.ArenaBackgroundBackdrop
import com.example.ui.components.StatusPill
import com.example.ui.components.TacticalButton
import com.example.ui.components.TacticalPanel
import com.example.ui.components.drawAnimeCharacter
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
import java.io.File
import kotlin.math.PI

@Composable
fun HeroBackdrop(
    background: ArenaBackground = ArenaBackground.CYBER_CITY,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.fillMaxSize().background(ArenaVoid)) {
        ArenaBackgroundBackdrop(background = background)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            ArenaVoid.copy(alpha = 0.84f),
                            ArenaVoid.copy(alpha = 0.45f),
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
                            ArenaVoid.copy(alpha = 0.6f),
                            Color.Transparent,
                            ArenaVoid.copy(alpha = 0.82f),
                        ),
                    ),
                ),
        )
    }
}

@Composable
fun LaunchScreen(
    background: ArenaBackground,
    onEnter: () -> Unit,
) {
    val infinite = rememberInfiniteTransition(label = "launch_glow")
    val pulseAlpha by infinite.animateFloat(
        initialValue = 0.68f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            tween(1100, easing = FastOutSlowInEasing),
            RepeatMode.Reverse,
        ),
        label = "pulse",
    )

    Box(modifier = Modifier.fillMaxSize()) {
        HeroBackdrop(background = background)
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
                StatusPill("ANIME ARENA • LEVEL 100", AlphaCyan)
                StatusPill("LAN • WI-FI & HOTSPOT", HealthGreen, icon = Icons.Default.Wifi)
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
                    text = "6 MAPS  •  CUSTOM ANIME HEROES  •  RANK & BOSSES",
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
    onSoloArena: () -> Unit,
    onOpenCustomize: () -> Unit,
    onOpenBackgrounds: () -> Unit,
    onOpenProfile: () -> Unit,
    onOpenHudCustomize: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val infinite = rememberInfiniteTransition(label = "menu_hero")
    val animPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "phase",
    )
    val rank = state.settings.rank
    val rankColor = Color(rank.tier.colorHex)
    val avatarPath = state.settings.profileAvatarPath

    Box(modifier = Modifier.fillMaxSize()) {
        HeroBackdrop(background = state.activeBackground)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 24.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // Top Bar: Profile Avatar + Rank Badge | Maps / Outfit / Buttons / Settings
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier
                        .clip(CutCornerShape(10.dp))
                        .background(ArenaPanel.copy(alpha = 0.72f))
                        .border(1.dp, rankColor.copy(alpha = 0.65f), CutCornerShape(10.dp))
                        .testTag("menu_profile_chip")
                        .clickable(onClick = onOpenProfile)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(ArenaPanelSolid)
                            .border(2.dp, rankColor, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (avatarPath != null && File(avatarPath).exists()) {
                            AsyncImage(
                                model = File(avatarPath),
                                contentDescription = "Player profile photo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else {
                            Icon(Icons.Default.Person, contentDescription = "Open profile", tint = AlphaCyan, modifier = Modifier.size(22.dp))
                        }
                    }
                    Column {
                        Text(
                            text = state.settings.playerName,
                            style = MaterialTheme.typography.titleMedium,
                            color = InkPrimary,
                            maxLines = 1,
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = if (rank.tier == RankTier.LEGEND) "LEGEND ★${rank.stars}" else rank.tier.displayName,
                                style = MaterialTheme.typography.labelSmall,
                                color = rankColor,
                            )
                            Text(
                                text = "• BEST LV.${state.settings.bestSoloLevel}",
                                style = MaterialTheme.typography.labelSmall,
                                color = AlphaCyan,
                            )
                        }
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    StatusPill(
                        label = "BUTTONS",
                        dotColor = BeaconGold,
                        icon = Icons.Default.Tune,
                        onClick = onOpenHudCustomize,
                        modifier = Modifier.testTag("menu_hud_customize_pill"),
                    )
                    StatusPill(
                        label = "MAPS",
                        dotColor = AlphaCyan,
                        icon = Icons.Default.Image,
                        onClick = onOpenBackgrounds,
                        modifier = Modifier.testTag("menu_backgrounds_pill"),
                    )
                    StatusPill(
                        label = "OUTFIT",
                        dotColor = HealthGreen,
                        icon = Icons.Default.Checkroom,
                        onClick = onOpenCustomize,
                        modifier = Modifier.testTag("menu_customize_pill"),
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

            // Center Row: Live Animated Custom Anime Fighter + Action Buttons
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(18.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Live Custom Character Showcase
                Column(
                    modifier = Modifier
                        .weight(0.95f)
                        .fillMaxHeight()
                        .clickable(onClick = onOpenCustomize),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Canvas(modifier = Modifier.fillMaxWidth().weight(1f)) {
                        val unit = (size.minDimension * 0.42f).coerceIn(54f, 122f)
                        drawAnimeCharacter(
                            appearance = state.settings.appearance,
                            animState = PlayerActionAnim.IDLE,
                            cx = size.width * 0.5f,
                            cy = size.height * 0.54f,
                            unit = unit,
                            phase = animPhase,
                            teamRingColor = AlphaCyan,
                        )
                    }
                    Text(
                        text = "${state.settings.appearance.outfit.displayName} • ${state.settings.appearance.hairStyle.displayName}  (TAP TO CUSTOMIZE)",
                        style = MaterialTheme.typography.labelSmall,
                        color = BeaconGold,
                        maxLines = 1,
                    )
                }

                // Main Actions
                Column(
                    modifier = Modifier
                        .weight(1.05f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically),
                ) {
                    TacticalButton(
                        text = "CREATE ROOM (LAN)",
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
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        TacticalButton(
                            text = "SOLO 1-100",
                            onClick = onSoloArena,
                            icon = Icons.Default.SportsEsports,
                            accent = HealthGreen,
                            filled = false,
                            modifier = Modifier.weight(1f),
                            testTag = "menu_solo_button",
                        )
                        TacticalButton(
                            text = "PROFILE",
                            onClick = onOpenProfile,
                            icon = Icons.Default.EmojiEvents,
                            accent = BeaconGold,
                            filled = false,
                            modifier = Modifier.weight(1f),
                            testTag = "menu_profile_button",
                        )
                    }
                }
            }

            // Footer Damage & Mode Strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "HEAD: 200 KO  •  BODY: 30  •  ARM/LEG: 25  •  WIN = RANK UP",
                    style = MaterialTheme.typography.labelSmall,
                    color = BeaconGold,
                )
                Text(
                    text = "IP ${state.localIpAddress}  •  MAP: ${state.activeBackground.displayName}",
                    style = MaterialTheme.typography.labelSmall,
                    color = InkSecondary,
                )
            }
        }
    }
}

@Composable
fun SoloChallengeIntroDialog(
    bestLevel: Int,
    onStartLevel1: () -> Unit,
    onContinueBest: () -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        TacticalPanel(
            borderColor = BeaconGold,
            backgroundColor = ArenaVoid.copy(alpha = 0.96f),
            modifier = Modifier.width(540.dp).padding(16.dp).testTag("solo_challenge_dialog"),
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(
                    imageVector = Icons.Default.EmojiEvents,
                    contentDescription = "Level 100 Challenge",
                    tint = BeaconGold,
                    modifier = Modifier.size(44.dp),
                )
                Text(
                    text = "LEVEL 100 CHALLENGE!",
                    style = MaterialTheme.typography.displaySmall,
                    color = BeaconGold,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = "পারবে কি LEVEL 100-এ পৌঁছাতে? প্রতি ৫ লেভেলে আসছে বড় ANIME LEADER, আর LEVEL 100-এ অপেক্ষা করছে সর্বশক্তিমান FINAL BOSS!",
                    style = MaterialTheme.typography.bodyLarge,
                    color = InkPrimary,
                    textAlign = TextAlign.Center,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(CutCornerShape(6.dp))
                        .background(ArenaPanelSolid)
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    Text("3 LIVES", style = MaterialTheme.typography.labelLarge, color = HealthCrit)
                    Text("BOSS EVERY 5 LVL", style = MaterialTheme.typography.labelLarge, color = BeaconGold)
                    Text("LV.100 OVERLORD", style = MaterialTheme.typography.labelLarge, color = OmegaCoral)
                }
                Spacer(Modifier.height(2.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                ) {
                    TacticalButton(
                        text = "CANCEL",
                        onClick = onDismiss,
                        accent = OmegaCoral,
                        filled = false,
                        testTag = "challenge_cancel_button",
                    )
                    if (bestLevel > 1) {
                        TacticalButton(
                            text = "CONTINUE LV.$bestLevel",
                            onClick = onContinueBest,
                            icon = Icons.Default.PlayArrow,
                            accent = AlphaCyan,
                            filled = false,
                            testTag = "challenge_continue_button",
                        )
                    }
                    TacticalButton(
                        text = "START LV.1",
                        onClick = onStartLevel1,
                        icon = Icons.Default.PlayArrow,
                        accent = HealthGreen,
                        testTag = "challenge_start_button",
                    )
                }
            }
        }
    }
}

@Composable
fun ModeSelectScreen(
    background: ArenaBackground,
    onSelectMode: (GameMode) -> Unit,
    onBack: () -> Unit,
) {
    Box(modifier = Modifier.fillMaxSize()) {
        HeroBackdrop(background = background)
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
