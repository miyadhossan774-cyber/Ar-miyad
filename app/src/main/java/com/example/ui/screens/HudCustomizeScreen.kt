package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.model.ArenaBackground
import com.example.model.HudControlId
import com.example.model.HudLayoutConfig
import com.example.ui.components.ArenaBackgroundBackdrop
import com.example.ui.components.TacticalButton
import com.example.ui.components.TacticalPanel
import com.example.ui.theme.AlphaCyan
import com.example.ui.theme.ArenaVoid
import com.example.ui.theme.BeaconGold
import com.example.ui.theme.HealthGreen
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.OmegaCoral
import com.example.ui.theme.ShieldBlue
import kotlin.math.roundToInt

/**
 * Interactive full-screen HUD Button Layout Customizer:
 * - Drag ANY button anywhere on the landscape screen
 * - Select a button and resize it smaller or larger (60% .. 160%)
 * - Reset to default or Save to persist in DataStore
 */
@Composable
fun HudCustomizeScreen(
    background: ArenaBackground,
    initialLayout: HudLayoutConfig,
    onSaveLayout: (HudLayoutConfig) -> Unit,
    onBack: () -> Unit,
) {
    var draft by remember(initialLayout) { mutableStateOf(initialLayout) }
    var selected by remember { mutableStateOf(HudControlId.FIRE) }
    val selectedCfg = draft.get(selected)
    val density = LocalDensity.current

    Box(modifier = Modifier.fillMaxSize().background(ArenaVoid)) {
        ArenaBackgroundBackdrop(background = background)
        Box(modifier = Modifier.fillMaxSize().background(ArenaVoid.copy(alpha = 0.52f)))

        // Draggable control layer
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val fullW = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
            val fullH = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)

            HudControlId.entries.forEach { id ->
                if (id == HudControlId.AIM_PAD) return@forEach
                val cfg = draft.get(id)
                val baseDp = when (id) {
                    HudControlId.MOVE_PAD -> 128f
                    HudControlId.FIRE -> 84f
                    HudControlId.PULSE, HudControlId.SHIELD -> 56f
                    HudControlId.INTERACT -> 66f
                    else -> 48f
                }
                val visualSizeDp = (baseDp * cfg.scale).dp
                val halfPx = with(density) { visualSizeDp.toPx() } * 0.5f
                val isSelected = selected == id
                val color = when (id) {
                    HudControlId.FIRE -> OmegaCoral
                    HudControlId.PULSE, HudControlId.INTERACT, HudControlId.EMOTE -> BeaconGold
                    HudControlId.SHIELD -> ShieldBlue
                    else -> AlphaCyan
                }

                Box(
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                x = (cfg.xNorm * fullW - halfPx).roundToInt(),
                                y = (cfg.yNorm * fullH - halfPx).roundToInt(),
                            )
                        }
                        .size(visualSizeDp)
                        .testTag("hud_editor_${id.name.lowercase()}")
                        .clip(CircleShape)
                        .background(color.copy(alpha = if (isSelected) 0.42f else 0.24f))
                        .border(
                            width = if (isSelected) 3.dp else 1.5.dp,
                            color = if (isSelected) InkPrimary else color,
                            shape = CircleShape,
                        )
                        .pointerInput(id) {
                            detectDragGestures(
                                onDragStart = { selected = id },
                                onDrag = { change, drag ->
                                    change.consume()
                                    val cur = draft.get(id)
                                    draft = draft.withControl(
                                        id,
                                        cur.copy(
                                            xNorm = cur.xNorm + drag.x / fullW,
                                            yNorm = cur.yNorm + drag.y / fullH,
                                        ),
                                    )
                                },
                            )
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = id.displayName,
                        style = MaterialTheme.typography.labelLarge,
                        color = InkPrimary,
                    )
                }
            }
        }

        // Top toolbar (compact so whole screen is draggable)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TacticalPanel(borderColor = AlphaCyan.copy(alpha = 0.7f), backgroundColor = ArenaVoid.copy(alpha = 0.88f)) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("hud_editor_back")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = InkPrimary)
                    }
                    Text("DRAG BUTTONS TO MOVE", style = MaterialTheme.typography.labelLarge, color = AlphaCyan)
                }
            }

            TacticalPanel(borderColor = BeaconGold.copy(alpha = 0.75f), backgroundColor = ArenaVoid.copy(alpha = 0.90f)) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "${selected.displayName} ${(selectedCfg.scale * 100).roundToInt()}%",
                        style = MaterialTheme.typography.labelMedium,
                        color = BeaconGold,
                    )
                    Slider(
                        value = selectedCfg.scale,
                        onValueChange = { s -> draft = draft.withControl(selected, selectedCfg.copy(scale = s)) },
                        valueRange = 0.6f..1.6f,
                        modifier = Modifier.width(130.dp).testTag("hud_editor_size_slider"),
                        colors = SliderDefaults.colors(thumbColor = BeaconGold, activeTrackColor = BeaconGold),
                    )
                    TacticalButton(
                        text = "RESET",
                        onClick = { draft = HudLayoutConfig.default() },
                        icon = Icons.Default.RestartAlt,
                        accent = OmegaCoral,
                        filled = false,
                        testTag = "hud_editor_reset",
                    )
                    Spacer(Modifier.width(2.dp))
                    TacticalButton(
                        text = "SAVE",
                        onClick = {
                            onSaveLayout(draft)
                            onBack()
                        },
                        icon = Icons.Default.Save,
                        accent = HealthGreen,
                        testTag = "hud_editor_save",
                    )
                }
            }
        }
    }
}
