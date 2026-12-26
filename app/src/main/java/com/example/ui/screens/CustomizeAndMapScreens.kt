package com.example.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Image
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.model.ArenaBackground
import com.example.model.CharacterAppearance
import com.example.model.GameUiState
import com.example.model.HairStyle
import com.example.model.OutfitStyle
import com.example.model.PlayerActionAnim
import com.example.ui.components.ArenaBackgroundBackdrop
import com.example.ui.components.StatusPill
import com.example.ui.components.TacticalButton
import com.example.ui.components.TacticalPanel
import com.example.ui.components.drawAnimeCharacter
import com.example.ui.theme.AlphaCyan
import com.example.ui.theme.ArenaPanelSolid
import com.example.ui.theme.ArenaVoid
import com.example.ui.theme.BeaconGold
import com.example.ui.theme.HealthGreen
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.OmegaCoral
import kotlin.math.PI

@Composable
fun CharacterCustomizeScreen(
    state: GameUiState,
    onSaveAppearance: (CharacterAppearance) -> Unit,
    onBack: () -> Unit,
) {
    var draft by remember(state.settings.appearance) { mutableStateOf(state.settings.appearance) }
    var previewAnim by remember { mutableStateOf(PlayerActionAnim.IDLE) }

    val infinite = rememberInfiniteTransition(label = "preview_anim")
    val phase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "phase",
    )

    Box(modifier = Modifier.fillMaxSize()) {
        ArenaBackgroundBackdrop(background = state.activeBackground)
        Box(modifier = Modifier.fillMaxSize().background(ArenaVoid.copy(alpha = 0.56f)))

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("customize_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = InkPrimary)
                    }
                    Spacer(Modifier.width(4.dp))
                    Text("CHARACTER CUSTOMIZER", style = MaterialTheme.typography.headlineLarge, color = InkPrimary)
                }
                TacticalButton(
                    text = "SAVE OUTFIT",
                    onClick = {
                        onSaveAppearance(draft)
                        onBack()
                    },
                    icon = Icons.Default.Check,
                    accent = HealthGreen,
                    testTag = "customize_save_button",
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth().weight(1f),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // LEFT: Live Animated Anime Fighter Preview
                TacticalPanel(
                    borderColor = AlphaCyan.copy(alpha = 0.7f),
                    backgroundColor = ArenaVoid.copy(alpha = 0.72f),
                    modifier = Modifier.weight(0.9f).fillMaxHeight(),
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            StatusPill("HEAD 200 • BODY 30", BeaconGold)
                            StatusPill("ARM/LEG 25", AlphaCyan)
                        }

                        Canvas(modifier = Modifier.fillMaxWidth().weight(1f)) {
                            val unit = (size.minDimension * 0.42f).coerceIn(58f, 128f)
                            drawAnimeCharacter(
                                appearance = draft,
                                animState = previewAnim,
                                cx = size.width * 0.5f,
                                cy = size.height * 0.54f,
                                unit = unit,
                                phase = phase,
                                shieldActive = previewAnim == PlayerActionAnim.SHIELD,
                                teamRingColor = AlphaCyan,
                            )
                        }

                        // Preview animation selector pills
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            val animOptions = listOf(
                                PlayerActionAnim.IDLE to "IDLE",
                                PlayerActionAnim.MOVE to "RUN",
                                PlayerActionAnim.FIRE to "FIRE",
                                PlayerActionAnim.JUMP to "JUMP",
                                PlayerActionAnim.EMOTE to "TAUNT",
                                PlayerActionAnim.SHIELD to "SHIELD",
                            )
                            items(animOptions) { (anim, label) ->
                                val selected = previewAnim == anim
                                Box(
                                    modifier = Modifier
                                        .clip(CutCornerShape(6.dp))
                                        .background(if (selected) AlphaCyan else ArenaPanelSolid)
                                        .border(1.dp, AlphaCyan.copy(alpha = 0.6f), CutCornerShape(6.dp))
                                        .clickable { previewAnim = anim }
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selected) ArenaVoid else InkPrimary,
                                    )
                                }
                            }
                        }
                    }
                }

                // RIGHT: Dress / Outfit, Hair/Gear, Suit Color, Accent Color, Skin Tone
                TacticalPanel(
                    borderColor = OmegaCoral.copy(alpha = 0.55f),
                    backgroundColor = ArenaVoid.copy(alpha = 0.86f),
                    modifier = Modifier.weight(1.25f).fillMaxHeight(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        // Outfit / Dress Selection
                        Text("OUTFIT / DRESS", style = MaterialTheme.typography.labelLarge, color = AlphaCyan)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(OutfitStyle.entries) { outfit ->
                                val selected = draft.outfit == outfit
                                Column(
                                    modifier = Modifier
                                        .clip(CutCornerShape(8.dp))
                                        .background(if (selected) AlphaCyan.copy(alpha = 0.24f) else ArenaPanelSolid)
                                        .border(
                                            width = if (selected) 2.dp else 1.dp,
                                            color = if (selected) AlphaCyan else AlphaCyan.copy(alpha = 0.35f),
                                            shape = CutCornerShape(8.dp),
                                        )
                                        .clickable { draft = draft.copy(outfit = outfit) }
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Text(outfit.displayName, style = MaterialTheme.typography.labelLarge, color = if (selected) AlphaCyan else InkPrimary)
                                    Text(outfit.tag, style = MaterialTheme.typography.labelSmall, color = InkSecondary)
                                }
                            }
                        }

                        // Anime Hair / Headgear
                        Text("HAIR & HEADGEAR", style = MaterialTheme.typography.labelLarge, color = BeaconGold)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(HairStyle.entries) { hair ->
                                val selected = draft.hairStyle == hair
                                Box(
                                    modifier = Modifier
                                        .clip(CutCornerShape(8.dp))
                                        .background(if (selected) BeaconGold.copy(alpha = 0.26f) else ArenaPanelSolid)
                                        .border(
                                            width = if (selected) 2.dp else 1.dp,
                                            color = if (selected) BeaconGold else BeaconGold.copy(alpha = 0.35f),
                                            shape = CutCornerShape(8.dp),
                                        )
                                        .clickable { draft = draft.copy(hairStyle = hair) }
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                ) {
                                    Text(hair.displayName, style = MaterialTheme.typography.labelMedium, color = if (selected) BeaconGold else InkPrimary)
                                }
                            }
                        }

                        // Dress / Suit Color Swatches
                        Text("DRESS COLOR (${CharacterAppearance.SUIT_NAMES[draft.suitColorIndex]})", style = MaterialTheme.typography.labelLarge, color = InkPrimary)
                        ColorSwatchRow(
                            colors = CharacterAppearance.SUIT_PALETTE,
                            selectedIndex = draft.suitColorIndex,
                            onSelect = { draft = draft.copy(suitColorIndex = it) },
                        )

                        // Accent / Hair / Energy Trim Color Swatches
                        Text("HAIR & GLOW COLOR (${CharacterAppearance.ACCENT_NAMES[draft.accentColorIndex]})", style = MaterialTheme.typography.labelLarge, color = InkPrimary)
                        ColorSwatchRow(
                            colors = CharacterAppearance.ACCENT_PALETTE,
                            selectedIndex = draft.accentColorIndex,
                            onSelect = { draft = draft.copy(accentColorIndex = it) },
                        )

                        // Skin Tone Swatches
                        Text("SKIN TONE", style = MaterialTheme.typography.labelLarge, color = InkPrimary)
                        ColorSwatchRow(
                            colors = CharacterAppearance.SKIN_PALETTE,
                            selectedIndex = draft.skinToneIndex,
                            onSelect = { draft = draft.copy(skinToneIndex = it) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ColorSwatchRow(
    colors: List<Long>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        items(colors.size) { index ->
            val color = Color(colors[index])
            val selected = index == selectedIndex
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(color)
                    .border(
                        width = if (selected) 3.dp else 1.5.dp,
                        color = if (selected) Color.White else Color(0x66FFFFFF),
                        shape = CircleShape,
                    )
                    .clickable { onSelect(index) },
                contentAlignment = Alignment.Center,
            ) {
                if (selected) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = "Selected",
                        tint = if (color == Color(0xFFFFFFFFL) || color == Color(0xFFEAF2FFL)) Color.Black else Color.White,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

@Composable
fun BackgroundSelectScreen(
    selectedBackground: ArenaBackground,
    isHostOrSolo: Boolean,
    onSelectBackground: (ArenaBackground) -> Unit,
    onBack: () -> Unit,
) {
    Box(modifier = Modifier.fillMaxSize()) {
        ArenaBackgroundBackdrop(background = selectedBackground)
        Box(modifier = Modifier.fillMaxSize().background(ArenaVoid.copy(alpha = 0.62f)))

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
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("bg_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = InkPrimary)
                    }
                    Spacer(Modifier.width(4.dp))
                    Text("SELECT ARENA BACKGROUND", style = MaterialTheme.typography.headlineLarge, color = InkPrimary)
                }
                StatusPill(
                    label = if (isHostOrSolo) "HOST CONTROLS MAP" else "HOST LOCKED",
                    dotColor = if (isHostOrSolo) HealthGreen else BeaconGold,
                    icon = Icons.Default.Image,
                )
            }

            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                modifier = Modifier.fillMaxWidth().weight(1f),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(ArenaBackground.entries) { bg ->
                    val selected = bg == selectedBackground
                    Box(
                        modifier = Modifier
                            .height(112.dp)
                            .clip(CutCornerShape(10.dp))
                            .border(
                                width = if (selected) 2.5.dp else 1.2.dp,
                                color = if (selected) HealthGreen else Color(bg.gridColorHex).copy(alpha = 0.6f),
                                shape = CutCornerShape(10.dp),
                            )
                            .clickable(enabled = isHostOrSolo) { onSelectBackground(bg) }
                            .testTag("bg_card_${bg.name.lowercase()}"),
                    ) {
                        ArenaBackgroundBackdrop(background = bg)
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color.Transparent, ArenaVoid.copy(alpha = 0.88f)),
                                    ),
                                ),
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.BottomStart)
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = bg.displayName,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) HealthGreen else InkPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = bg.subtitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = InkSecondary,
                                    maxLines = 1,
                                )
                            }
                            if (selected) {
                                Icon(Icons.Default.CheckCircle, contentDescription = "Active map", tint = HealthGreen, modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun InGameBackgroundPickerDialog(
    selectedBackground: ArenaBackground,
    onSelect: (ArenaBackground) -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        TacticalPanel(
            borderColor = AlphaCyan,
            backgroundColor = ArenaVoid.copy(alpha = 0.96f),
            modifier = Modifier.width(640.dp).padding(16.dp),
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("SWITCH ARENA BACKGROUND", style = MaterialTheme.typography.headlineLarge, color = AlphaCyan)
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    modifier = Modifier.height(210.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(ArenaBackground.entries) { bg ->
                        val selected = bg == selectedBackground
                        Box(
                            modifier = Modifier
                                .height(94.dp)
                                .clip(CutCornerShape(8.dp))
                                .border(
                                    width = if (selected) 2.5.dp else 1.dp,
                                    color = if (selected) HealthGreen else AlphaCyan.copy(alpha = 0.4f),
                                    shape = CutCornerShape(8.dp),
                                )
                                .clickable {
                                    onSelect(bg)
                                    onDismiss()
                                },
                        ) {
                            ArenaBackgroundBackdrop(background = bg)
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Brush.verticalGradient(listOf(Color.Transparent, ArenaVoid.copy(alpha = 0.85f)))),
                            )
                            Text(
                                text = bg.displayName,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) HealthGreen else InkPrimary,
                                modifier = Modifier.align(Alignment.BottomStart).padding(8.dp),
                            )
                        }
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TacticalButton(text = "CLOSE", onClick = onDismiss, accent = OmegaCoral, filled = false)
                }
            }
        }
    }
}
