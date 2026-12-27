package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Icon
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.model.PlayerState
import com.example.ui.theme.AlphaCyan
import com.example.ui.theme.ArenaPanel
import com.example.ui.theme.BeaconGold
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.OmegaCoral
import com.example.ui.theme.ShieldBlue
import kotlin.math.hypot

@Composable
fun VirtualJoystick(
    onMoveChanged: (Float, Float) -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 128.dp,
    accent: Color = AlphaCyan,
) {
    var knobOffset by remember { mutableStateOf(Offset.Zero) }

    Box(
        modifier = modifier
            .size(size)
            .testTag("virtual_joystick")
            .pointerInput(Unit) {
                val radius = this.size.width * 0.42f
                detectDragGestures(
                    onDragStart = { start ->
                        val center = Offset(this.size.width / 2f, this.size.height / 2f)
                        val delta = start - center
                        val dist = hypot(delta.x, delta.y)
                        val clamped = if (dist > radius) delta * (radius / dist) else delta
                        knobOffset = clamped
                        onMoveChanged(clamped.x / radius, -clamped.y / radius)
                    },
                    onDragEnd = {
                        knobOffset = Offset.Zero
                        onMoveChanged(0f, 0f)
                    },
                    onDragCancel = {
                        knobOffset = Offset.Zero
                        onMoveChanged(0f, 0f)
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        val raw = knobOffset + dragAmount
                        val dist = hypot(raw.x, raw.y)
                        val clamped = if (dist > radius) raw * (radius / dist) else raw
                        knobOffset = clamped
                        onMoveChanged(clamped.x / radius, -clamped.y / radius)
                    },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val c = Offset(this.size.width / 2f, this.size.height / 2f)
            val r = this.size.minDimension * 0.46f

            drawCircle(
                color = Color(0x66060D1C),
                radius = r,
                center = c,
            )
            drawCircle(
                color = accent.copy(alpha = 0.55f),
                radius = r,
                center = c,
                style = Stroke(width = 2.dp.toPx()),
            )
            drawCircle(
                color = accent.copy(alpha = 0.2f),
                radius = r * 0.55f,
                center = c,
                style = Stroke(width = 1.dp.toPx()),
            )

            // Directional cross ticks
            val tick = 7.dp.toPx()
            drawLine(accent.copy(alpha = 0.6f), Offset(c.x, c.y - r + 4f), Offset(c.x, c.y - r + tick + 4f), 2f)
            drawLine(accent.copy(alpha = 0.6f), Offset(c.x, c.y + r - 4f), Offset(c.x, c.y + r - tick - 4f), 2f)
            drawLine(accent.copy(alpha = 0.6f), Offset(c.x - r + 4f, c.y), Offset(c.x - r + tick + 4f, c.y), 2f)
            drawLine(accent.copy(alpha = 0.6f), Offset(c.x + r - 4f, c.y), Offset(c.x + r - tick - 4f, c.y), 2f)

            // Thumb puck
            val knobPos = c + knobOffset
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(accent.copy(alpha = 0.9f), accent.copy(alpha = 0.45f)),
                    center = knobPos,
                    radius = r * 0.36f,
                ),
                radius = r * 0.34f,
                center = knobPos,
            )
            drawCircle(
                color = InkPrimary.copy(alpha = 0.85f),
                radius = r * 0.34f,
                center = knobPos,
                style = Stroke(width = 2.dp.toPx()),
            )
        }
    }
}

@Composable
fun ActionPad(
    player: PlayerState?,
    isNearBeacon: Boolean,
    onFire: () -> Unit,
    onPulse: () -> Unit,
    onShield: () -> Unit,
    onReload: () -> Unit,
    onJump: () -> Unit,
    onInteract: () -> Unit,
    onEmote: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val pulseReady = (player?.pulseCooldownSec ?: 0f) <= 0f
    val pulseProg = 1f - ((player?.pulseCooldownSec ?: 0f) / PlayerState.PULSE_COOLDOWN_SEC).coerceIn(0f, 1f)
    val shieldReady = (player?.shieldCooldownSec ?: 0f) <= 0f
    val shieldProg = 1f - ((player?.shieldCooldownSec ?: 0f) / PlayerState.SHIELD_COOLDOWN_SEC).coerceIn(0f, 1f)
    val isReloading = player?.isReloading == true
    val reloadProg = player?.reloadProgress ?: 0f

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (isNearBeacon) {
            Box(
                modifier = Modifier
                    .testTag("interact_beacon_button")
                    .clip(CutCornerShape(8.dp))
                    .background(BeaconGold.copy(alpha = 0.9f))
                    .clickable(onClick = onInteract)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        Icons.Default.CenterFocusStrong,
                        contentDescription = "Capture beacon",
                        tint = Color(0xFF0A101D),
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = "CAPTURE",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color(0xFF0A101D),
                    )
                }
            }
        }

        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AbilityCircleButton(
                        icon = Icons.Default.Bolt,
                        label = "JUMP",
                        accent = AlphaCyan,
                        progress = 1f,
                        enabled = player?.isAlive == true,
                        cooldownText = null,
                        onClick = onJump,
                        size = 48.dp,
                        testTag = "jump_button",
                    )
                    AbilityCircleButton(
                        icon = Icons.Default.EmojiEmotions,
                        label = "TAUNT",
                        accent = BeaconGold,
                        progress = 1f,
                        enabled = player?.isAlive == true,
                        cooldownText = null,
                        onClick = onEmote,
                        size = 48.dp,
                        testTag = "emote_button",
                    )
                    AbilityCircleButton(
                        icon = Icons.Default.Refresh,
                        label = if (isReloading) "…" else "RLD",
                        accent = AlphaCyan,
                        progress = if (isReloading) reloadProg else 1f,
                        enabled = player?.isAlive == true && !isReloading && (player.ammo < player.maxAmmo),
                        cooldownText = null,
                        onClick = onReload,
                        size = 48.dp,
                        testTag = "reload_button",
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    AbilityCircleButton(
                        icon = Icons.Default.Shield,
                        label = "SHLD",
                        accent = ShieldBlue,
                        progress = shieldProg,
                        enabled = player?.isAlive == true && shieldReady,
                        cooldownText = if (!shieldReady) "%.1f".format(player?.shieldCooldownSec ?: 0f) else null,
                        isActive = player?.shieldActive == true,
                        onClick = onShield,
                        size = 56.dp,
                        testTag = "shield_button",
                    )
                    AbilityCircleButton(
                        icon = Icons.Default.Bolt,
                        label = "PULSE",
                        accent = BeaconGold,
                        progress = pulseProg,
                        enabled = player?.isAlive == true && pulseReady,
                        cooldownText = if (!pulseReady) "%.1f".format(player?.pulseCooldownSec ?: 0f) else null,
                        onClick = onPulse,
                        size = 56.dp,
                        testTag = "pulse_button",
                    )
                }
            }

            Spacer(Modifier.width(2.dp))

            // Primary Fire Trigger
            Box(
                modifier = Modifier
                    .size(84.dp)
                    .testTag("fire_button")
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            listOf(OmegaCoral, OmegaCoral.copy(alpha = 0.65f)),
                        ),
                    )
                    .border(2.5.dp, InkPrimary.copy(alpha = 0.85f), CircleShape)
                    .clickable(enabled = player?.isAlive == true && !isReloading, onClick = onFire),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        Icons.Default.MyLocation,
                        contentDescription = "Fire weapon",
                        tint = InkPrimary,
                        modifier = Modifier.size(30.dp),
                    )
                    Text(
                        text = if (isReloading) "LOAD" else "FIRE",
                        style = MaterialTheme.typography.labelSmall,
                        color = InkPrimary,
                    )
                }
            }
        }
    }
}

@Composable
private fun AbilityCircleButton(
    icon: ImageVector,
    label: String,
    accent: Color,
    progress: Float,
    enabled: Boolean,
    cooldownText: String?,
    onClick: () -> Unit,
    size: Dp,
    testTag: String,
    isActive: Boolean = false,
) {
    Box(
        modifier = Modifier
            .size(size)
            .testTag(testTag)
            .clip(CircleShape)
            .background(if (isActive) accent.copy(alpha = 0.38f) else ArenaPanel)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                color = accent.copy(alpha = 0.25f),
                style = Stroke(width = 3.dp.toPx()),
            )
            drawArc(
                color = if (enabled) accent else accent.copy(alpha = 0.55f),
                startAngle = -90f,
                sweepAngle = 360f * progress.coerceIn(0f, 1f),
                useCenter = false,
                style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round),
            )
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(4.dp),
        ) {
            if (cooldownText != null) {
                Text(
                    text = cooldownText,
                    style = MaterialTheme.typography.labelMedium,
                    color = InkSecondary,
                )
            } else {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = if (enabled || isActive) accent else InkSecondary.copy(alpha = 0.5f),
                    modifier = Modifier.size(if (size >= 56.dp) 22.dp else 18.dp),
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (enabled || isActive) InkPrimary else InkSecondary.copy(alpha = 0.5f),
                )
            }
        }
    }
}

/**
 * Dedicated Forward / Backward / Left / Right hold-button pad so players can move
 * accurately without needing a thumbstick!
 */
@Composable
fun MovementDpad(
    onMoveChanged: (Float, Float) -> Unit,
    modifier: Modifier = Modifier,
    scale: Float = 1.0f,
    accent: Color = AlphaCyan,
) {
    val btnSize = (48f * scale).coerceAtLeast(38f).dp
    val gap = (5f * scale).coerceAtLeast(3f).dp
    var forwardHeld by remember { mutableStateOf(false) }
    var backHeld by remember { mutableStateOf(false) }
    var leftHeld by remember { mutableStateOf(false) }
    var rightHeld by remember { mutableStateOf(false) }

    fun push() {
        val x = (if (rightHeld) 1f else 0f) - (if (leftHeld) 1f else 0f)
        val y = (if (forwardHeld) 1f else 0f) - (if (backHeld) 1f else 0f)
        onMoveChanged(x, y)
    }

    Column(
        modifier = modifier.testTag("move_dpad"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(gap),
    ) {
        HoldArrowButton(
            label = "▲",
            contentDescription = "Move forward",
            size = btnSize,
            accent = accent,
            held = forwardHeld,
            testTag = "move_forward_button",
            onHeldChange = { forwardHeld = it; push() },
        )
        Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
            HoldArrowButton(
                label = "◀",
                contentDescription = "Move left",
                size = btnSize,
                accent = accent,
                held = leftHeld,
                testTag = "move_left_button",
                onHeldChange = { leftHeld = it; push() },
            )
            HoldArrowButton(
                label = "▼",
                contentDescription = "Move backward",
                size = btnSize,
                accent = accent,
                held = backHeld,
                testTag = "move_back_button",
                onHeldChange = { backHeld = it; push() },
            )
            HoldArrowButton(
                label = "▶",
                contentDescription = "Move right",
                size = btnSize,
                accent = accent,
                held = rightHeld,
                testTag = "move_right_button",
                onHeldChange = { rightHeld = it; push() },
            )
        }
    }
}

/**
 * Dedicated Aim Control button pad (Left / Right / Up / Down) so aim NEVER relies
 * on moving the phone! Works smoothly alongside finger-swipe aiming on the open screen.
 */
@Composable
fun AimControlPad(
    onAimInputChanged: (Float, Float) -> Unit,
    modifier: Modifier = Modifier,
    scale: Float = 1.0f,
    accent: Color = BeaconGold,
) {
    val btnSize = (46f * scale).coerceAtLeast(36f).dp
    val gap = (5f * scale).coerceAtLeast(3f).dp
    var upHeld by remember { mutableStateOf(false) }
    var downHeld by remember { mutableStateOf(false) }
    var leftHeld by remember { mutableStateOf(false) }
    var rightHeld by remember { mutableStateOf(false) }

    fun push() {
        val yaw = (if (rightHeld) 1f else 0f) - (if (leftHeld) 1f else 0f)
        val pitch = (if (upHeld) 1f else 0f) - (if (downHeld) 1f else 0f)
        onAimInputChanged(yaw, pitch)
    }

    Column(
        modifier = modifier.testTag("aim_control_pad"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(gap),
    ) {
        HoldArrowButton(
            label = "▲",
            contentDescription = "Aim up",
            size = btnSize,
            accent = accent,
            held = upHeld,
            testTag = "aim_up_button",
            onHeldChange = { upHeld = it; push() },
        )
        Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
            HoldArrowButton(
                label = "◀",
                contentDescription = "Aim left",
                size = btnSize,
                accent = accent,
                held = leftHeld,
                testTag = "aim_left_button",
                onHeldChange = { leftHeld = it; push() },
            )
            HoldArrowButton(
                label = "▼",
                contentDescription = "Aim down",
                size = btnSize,
                accent = accent,
                held = downHeld,
                testTag = "aim_down_button",
                onHeldChange = { downHeld = it; push() },
            )
            HoldArrowButton(
                label = "▶",
                contentDescription = "Aim right",
                size = btnSize,
                accent = accent,
                held = rightHeld,
                testTag = "aim_right_button",
                onHeldChange = { rightHeld = it; push() },
            )
        }
    }
}

@Composable
private fun HoldArrowButton(
    label: String,
    contentDescription: String,
    size: Dp,
    accent: Color,
    held: Boolean,
    testTag: String,
    onHeldChange: (Boolean) -> Unit,
) {
    Box(
        modifier = Modifier
            .size(size)
            .testTag(testTag)
            .clip(CutCornerShape(8.dp))
            .background(if (held) accent.copy(alpha = 0.50f) else Color(0x99060E1E))
            .border(1.5.dp, if (held) InkPrimary else accent.copy(alpha = 0.72f), CutCornerShape(8.dp))
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        val anyPressed = event.changes.any { it.pressed }
                        onHeldChange(anyPressed)
                        event.changes.forEach { it.consume() }
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium,
            color = if (held) InkPrimary else accent,
        )
    }
}

@Composable
fun FloatingFireButton(
    isAlive: Boolean,
    isReloading: Boolean,
    scale: Float,
    onFire: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val diameter = (82f * scale).coerceAtLeast(52f).dp
    Box(
        modifier = modifier
            .size(diameter)
            .testTag("fire_button")
            .clip(CircleShape)
            .background(Brush.radialGradient(listOf(OmegaCoral, OmegaCoral.copy(alpha = 0.65f))))
            .border(2.5.dp, InkPrimary.copy(alpha = 0.85f), CircleShape)
            .clickable(enabled = isAlive && !isReloading, onClick = onFire),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                Icons.Default.MyLocation,
                contentDescription = "Fire weapon",
                tint = InkPrimary,
                modifier = Modifier.size((28f * scale).coerceAtLeast(18f).dp),
            )
            Text(
                text = if (isReloading) "LOAD" else "FIRE",
                style = MaterialTheme.typography.labelSmall,
                color = InkPrimary,
            )
        }
    }
}

@Composable
fun FloatingAbilityButton(
    icon: ImageVector,
    label: String,
    accent: Color,
    progress: Float,
    enabled: Boolean,
    cooldownText: String?,
    onClick: () -> Unit,
    baseSize: Dp,
    scale: Float,
    testTag: String,
    isActive: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val size = (baseSize.value * scale).coerceAtLeast(42f).dp
    Box(modifier = modifier) {
        AbilityCircleButton(
            icon = icon,
            label = label,
            accent = accent,
            progress = progress,
            enabled = enabled,
            cooldownText = cooldownText,
            onClick = onClick,
            size = size,
            testTag = testTag,
            isActive = isActive,
        )
    }
}
