package com.example.ui.components

import android.graphics.Paint
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import com.example.model.CharacterAppearance
import com.example.model.HairStyle
import com.example.model.OutfitStyle
import com.example.model.PlayerActionAnim
import com.example.model.PlayerState
import com.example.model.Team
import com.example.ui.theme.AlphaCyan
import com.example.ui.theme.BeaconGold
import com.example.ui.theme.HealthCrit
import com.example.ui.theme.HealthGreen
import com.example.ui.theme.HealthWarn
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.OmegaCoral
import com.example.ui.theme.ShieldBlue
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

fun suitColor(app: CharacterAppearance): Color =
    Color(CharacterAppearance.SUIT_PALETTE.getOrElse(app.suitColorIndex) { 0xFF1B2B44L })

fun accentColor(app: CharacterAppearance): Color =
    Color(CharacterAppearance.ACCENT_PALETTE.getOrElse(app.accentColorIndex) { 0xFF00E5FFL })

fun skinColor(app: CharacterAppearance): Color =
    Color(CharacterAppearance.SKIN_PALETTE.getOrElse(app.skinToneIndex) { 0xFFF1C29BL })

/**
 * Shared articulated anime-styled character renderer used in BOTH:
 * 1) Live 3D multiplayer arena battlefield (with overhead name + 200 HP bar)
 * 2) Character Customizer interactive preview (with live animation buttons!)
 *
 * Clearly draws distinct Head, Anime Hair/Gear, Eyes/Visor, Neck, Torso/Outfit Dress,
 * Left & Right Upper/Lower Arms + Hands, Left & Right Legs + Boots/Feet, flowing Scarf/Cape,
 * and expressive animations (IDLE, MOVE/RUN, FIRE, PULSE, SHIELD, JUMP, HIT, EMOTE).
 */
fun DrawScope.drawAnimeCharacter(
    appearance: CharacterAppearance,
    animState: PlayerActionAnim,
    cx: Float,
    cy: Float,
    unit: Float,
    phase: Float,
    shieldActive: Boolean = false,
    teamRingColor: Color? = null,
    overheadName: String? = null,
    health: Int = 200,
    maxHealth: Int = 200,
    labelPaint: Paint? = null,
    facingRight: Boolean = true,
    isBoss: Boolean = false,
    isFinalBoss: Boolean = false,
) {
    val suit = if (animState == PlayerActionAnim.HIT) Color.White else suitColor(appearance)
    val trim = if (isFinalBoss) BeaconGold else if (isBoss) HealthCrit else accentColor(appearance)
    val skin = if (animState == PlayerActionAnim.HIT) Color.White else skinColor(appearance)
    val outline = Color(0xFF070C18)
    val outlineW = (unit * 0.032f).coerceAtLeast(1.4f)
    val dir = if (facingRight) 1f else -1f

    // Boss Anime Leader pulsing power aura!
    if (isBoss) {
        val auraColor = if (isFinalBoss) BeaconGold else HealthCrit
        val pulse = 1.0f + sin(phase * 3f) * 0.12f
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(auraColor.copy(alpha = 0.42f), auraColor.copy(alpha = 0.08f), Color.Transparent),
                center = Offset(cx, cy),
                radius = unit * 1.48f * pulse,
            ),
            radius = unit * 1.48f * pulse,
            center = Offset(cx, cy),
        )
    }

    // Smooth expressive anime animation parameters
    val isRunning = animState == PlayerActionAnim.MOVE
    val isFiring = animState == PlayerActionAnim.FIRE
    val isPulse = animState == PlayerActionAnim.PULSE
    val isEmote = animState == PlayerActionAnim.EMOTE
    val isJump = animState == PlayerActionAnim.JUMP
    val isReload = animState == PlayerActionAnim.RELOAD

    val bob = when {
        isJump -> -abs(sin(phase * 1.9f)) * unit * 0.42f
        isEmote -> -abs(sin(phase * 3.0f)) * unit * 0.22f
        isRunning -> -abs(sin(phase * 3.2f)) * unit * 0.09f
        else -> sin(phase * 1.2f) * unit * 0.035f
    }
    val sway = when {
        isRunning -> sin(phase * 3.2f) * unit * 0.05f
        isFiring -> -dir * unit * 0.06f
        else -> 0f
    }
    val y = cy + bob
    val x = cx + sway

    // Ground contact shadow + team ring so friends/opponents read instantly
    val shadowScale = (1f - (if (isJump) abs(sin(phase * 1.9f)) * 0.35f else 0f)).coerceIn(0.5f, 1f)
    drawOval(
        color = Color(0x70000000),
        topLeft = Offset(cx - unit * 0.48f * shadowScale, cy + unit * 0.90f),
        size = Size(unit * 0.96f * shadowScale, unit * 0.19f * shadowScale),
    )
    if (teamRingColor != null) {
        drawOval(
            color = teamRingColor.copy(alpha = 0.65f),
            topLeft = Offset(cx - unit * 0.56f, cy + unit * 0.87f),
            size = Size(unit * 1.12f, unit * 0.25f),
            style = Stroke(width = (unit * 0.04f).coerceAtLeast(2f)),
        )
    }

    // Back Dress Layer: Flowing Cape / Coat Tails / Valkyrie Wings / Mecha Thrusters
    when (appearance.outfit) {
        OutfitStyle.RONIN, OutfitStyle.PHANTOM -> {
            val flutter = sin(phase * 2.5f) * unit * 0.14f
            val tail = Path().apply {
                moveTo(x - unit * 0.24f, y - unit * 0.18f)
                lineTo(x + unit * 0.24f, y - unit * 0.18f)
                lineTo(x + unit * 0.44f + flutter, y + unit * 0.56f)
                lineTo(x - unit * 0.38f + flutter, y + unit * 0.58f)
                close()
            }
            drawPath(tail, if (appearance.outfit == OutfitStyle.RONIN) trim.copy(alpha = 0.42f) else suit.copy(alpha = 0.85f))
            drawPath(tail, outline, style = Stroke(outlineW, join = StrokeJoin.Round))
        }
        OutfitStyle.VALKYRIE -> {
            val wingFlare = sin(phase * 2.2f) * unit * 0.08f
            val leftWing = Path().apply {
                moveTo(x - unit * 0.22f, y - unit * 0.18f)
                lineTo(x - unit * 0.84f, y - unit * 0.42f + wingFlare)
                lineTo(x - unit * 0.58f, y + unit * 0.14f + wingFlare)
                close()
            }
            val rightWing = Path().apply {
                moveTo(x + unit * 0.22f, y - unit * 0.18f)
                lineTo(x + unit * 0.84f, y - unit * 0.42f + wingFlare)
                lineTo(x + unit * 0.58f, y + unit * 0.14f + wingFlare)
                close()
            }
            drawPath(leftWing, trim.copy(alpha = 0.65f))
            drawPath(leftWing, outline, style = Stroke(outlineW))
            drawPath(rightWing, trim.copy(alpha = 0.65f))
            drawPath(rightWing, outline, style = Stroke(outlineW))
        }
        OutfitStyle.MECHA -> {
            // Twin armored back thrusters
            drawRoundRect(
                color = suit.copy(alpha = 0.9f),
                topLeft = Offset(x - unit * 0.46f, y - unit * 0.30f),
                size = Size(unit * 0.20f, unit * 0.42f),
                cornerRadius = CornerRadius(unit * 0.05f),
            )
            drawRoundRect(
                color = suit.copy(alpha = 0.9f),
                topLeft = Offset(x + unit * 0.26f, y - unit * 0.30f),
                size = Size(unit * 0.20f, unit * 0.42f),
                cornerRadius = CornerRadius(unit * 0.05f),
            )
            drawCircle(trim, radius = unit * 0.06f, center = Offset(x - unit * 0.36f, y + unit * 0.10f))
            drawCircle(trim, radius = unit * 0.06f, center = Offset(x + unit * 0.36f, y + unit * 0.10f))
        }
        else -> Unit
    }

    // ─── LEGS & FEET (Articulated thigh -> knee -> shin -> boot) ─────────────
    val legSwing = when {
        isRunning -> sin(phase * 3.2f) * unit * 0.22f
        isJump -> unit * 0.16f
        isEmote -> sin(phase * 4.5f) * unit * 0.12f
        else -> 0f
    }
    val lHip = Offset(x - unit * 0.15f, y + unit * 0.28f)
    val rHip = Offset(x + unit * 0.15f, y + unit * 0.28f)
    val lKnee = Offset(x - unit * 0.18f + legSwing * 0.55f, y + unit * 0.58f - abs(legSwing) * 0.18f)
    val rKnee = Offset(x + unit * 0.18f - legSwing * 0.55f, y + unit * 0.58f - abs(legSwing) * 0.18f)
    val lFoot = Offset(x - unit * 0.20f + legSwing, y + unit * 0.92f - (if (isJump) unit * 0.12f else 0f))
    val rFoot = Offset(x + unit * 0.20f - legSwing, y + unit * 0.92f - (if (isJump) unit * 0.06f else 0f))

    val legStroke = (unit * 0.16f).coerceAtLeast(3.5f)
    // Outlines first for crisp anime cel-shaded look
    drawLine(outline, lHip, lKnee, legStroke + outlineW * 2, StrokeCap.Round)
    drawLine(outline, lKnee, lFoot, legStroke + outlineW * 2, StrokeCap.Round)
    drawLine(outline, rHip, rKnee, legStroke + outlineW * 2, StrokeCap.Round)
    drawLine(outline, rKnee, rFoot, legStroke + outlineW * 2, StrokeCap.Round)
    // Inner leg fill
    drawLine(suit, lHip, lKnee, legStroke, StrokeCap.Round)
    drawLine(suit, lKnee, lFoot, legStroke, StrokeCap.Round)
    drawLine(suit, rHip, rKnee, legStroke, StrokeCap.Round)
    drawLine(suit, rKnee, rFoot, legStroke, StrokeCap.Round)
    // Glowing knee pads
    drawCircle(trim, radius = unit * 0.055f, center = lKnee)
    drawCircle(trim, radius = unit * 0.055f, center = rKnee)
    // Distinct Boots / Feet
    drawRoundRect(
        color = trim,
        topLeft = Offset(lFoot.x - unit * 0.11f, lFoot.y - unit * 0.06f),
        size = Size(unit * 0.24f, unit * 0.13f),
        cornerRadius = CornerRadius(unit * 0.06f),
    )
    drawRoundRect(
        color = trim,
        topLeft = Offset(rFoot.x - unit * 0.11f, rFoot.y - unit * 0.06f),
        size = Size(unit * 0.24f, unit * 0.13f),
        cornerRadius = CornerRadius(unit * 0.06f),
    )

    // ─── TORSO / OUTFIT DRESS ────────────────────────────────────────────────
    val torsoW = if (appearance.outfit == OutfitStyle.MECHA) unit * 0.68f else unit * 0.56f
    val torsoH = unit * 0.64f
    val torsoTopLeft = Offset(x - torsoW * 0.5f, y - unit * 0.30f)

    drawRoundRect(
        color = suit,
        topLeft = torsoTopLeft,
        size = Size(torsoW, torsoH),
        cornerRadius = CornerRadius(unit * 0.14f),
    )
    drawRoundRect(
        color = outline,
        topLeft = torsoTopLeft,
        size = Size(torsoW, torsoH),
        cornerRadius = CornerRadius(unit * 0.14f),
        style = Stroke(width = outlineW),
    )
    // Outfit-specific chest styling
    when (appearance.outfit) {
        OutfitStyle.RONIN -> {
            // Diagonal samurai sash + glowing knot
            drawLine(trim, Offset(x - torsoW * 0.45f, y - unit * 0.22f), Offset(x + torsoW * 0.42f, y + unit * 0.24f), unit * 0.08f)
            drawRect(trim, Offset(x - torsoW * 0.5f, y + unit * 0.18f), Size(torsoW, unit * 0.09f))
        }
        OutfitStyle.STRIKER -> {
            // Tactical chest plates + central energy diamond
            drawRect(trim.copy(alpha = 0.28f), Offset(x - torsoW * 0.38f, y - unit * 0.18f), Size(torsoW * 0.76f, unit * 0.24f))
            drawCircle(trim, radius = unit * 0.09f, center = Offset(x, y - unit * 0.06f))
        }
        OutfitStyle.VALKYRIE -> {
            // V-chevron armor trim
            val chev = Path().apply {
                moveTo(x - torsoW * 0.44f, y - unit * 0.16f)
                lineTo(x, y + unit * 0.14f)
                lineTo(x + torsoW * 0.44f, y - unit * 0.16f)
            }
            drawPath(chev, trim, style = Stroke(width = unit * 0.07f, cap = StrokeCap.Round))
        }
        OutfitStyle.MECHA -> {
            drawRoundRect(
                color = trim.copy(alpha = 0.85f),
                topLeft = Offset(x - unit * 0.18f, y - unit * 0.14f),
                size = Size(unit * 0.36f, unit * 0.20f),
                cornerRadius = CornerRadius(unit * 0.04f),
            )
            // Broad shoulder pauldrons
            drawCircle(trim, radius = unit * 0.16f, center = Offset(x - torsoW * 0.50f, y - unit * 0.22f))
            drawCircle(trim, radius = unit * 0.16f, center = Offset(x + torsoW * 0.50f, y - unit * 0.22f))
        }
        OutfitStyle.PHANTOM -> {
            // Stealth criss-cross straps
            drawLine(trim, Offset(x - torsoW * 0.42f, y - unit * 0.26f), Offset(x + torsoW * 0.42f, y + unit * 0.26f), unit * 0.045f)
            drawLine(trim, Offset(x + torsoW * 0.42f, y - unit * 0.26f), Offset(x - torsoW * 0.42f, y + unit * 0.26f), unit * 0.045f)
        }
        OutfitStyle.VANGUARD -> {
            // Street-tech hoodie zipper + bright trim stripes
            drawLine(trim, Offset(x, y - unit * 0.28f), Offset(x, y + unit * 0.32f), unit * 0.06f)
            drawRect(trim.copy(alpha = 0.7f), Offset(x - torsoW * 0.5f, y + unit * 0.22f), Size(torsoW, unit * 0.07f))
        }
    }

    // Neck
    drawRect(
        color = skin,
        topLeft = Offset(x - unit * 0.09f, y - unit * 0.40f),
        size = Size(unit * 0.18f, unit * 0.14f),
    )

    // Flowing Anime Scarf around neck
    val scarfWave = sin(phase * 3.0f) * unit * 0.12f
    val scarfPath = Path().apply {
        moveTo(x - unit * 0.22f, y - unit * 0.30f)
        lineTo(x + unit * 0.22f, y - unit * 0.30f)
        lineTo(x - dir * unit * 0.56f, y - unit * 0.10f + scarfWave)
        lineTo(x - dir * unit * 0.46f, y + unit * 0.05f + scarfWave)
        lineTo(x - unit * 0.16f, y - unit * 0.22f)
        close()
    }
    drawPath(scarfPath, trim.copy(alpha = 0.9f))
    drawPath(scarfPath, outline, style = Stroke(outlineW * 0.8f))

    // ─── LEFT & RIGHT ARMS + HANDS (Clearly separated & animated) ───────────
    val armStroke = (unit * 0.13f).coerceAtLeast(3f)
    val lShoulder = Offset(x - torsoW * 0.50f, y - unit * 0.19f)
    val rShoulder = Offset(x + torsoW * 0.50f, y - unit * 0.19f)

    val lArmSwing = if (isRunning) -sin(phase * 3.2f) * unit * 0.16f else 0f
    val rArmSwing = if (isRunning) sin(phase * 3.2f) * unit * 0.16f else 0f

    val lElbow = when {
        isEmote -> Offset(x - unit * 0.56f, y - unit * 0.32f)
        isPulse -> Offset(x - unit * 0.58f, y - unit * 0.14f)
        shieldActive -> Offset(x - unit * 0.54f, y - unit * 0.12f)
        else -> Offset(x - unit * 0.49f + lArmSwing * 0.4f, y + unit * 0.04f)
    }
    val lHand = when {
        isEmote -> Offset(x - unit * 0.66f, y - unit * 0.64f + sin(phase * 6f) * unit * 0.08f)
        isPulse -> Offset(x - unit * 0.78f, y - unit * 0.18f)
        shieldActive -> Offset(x - unit * 0.68f, y - unit * 0.28f)
        isReload -> Offset(x - unit * 0.16f, y + unit * 0.05f)
        else -> Offset(x - unit * 0.55f + lArmSwing, y + unit * 0.24f)
    }

    val rElbow = when {
        isFiring || isPulse -> Offset(x + unit * 0.54f, y - unit * 0.16f)
        isEmote -> Offset(x + unit * 0.56f, y - unit * 0.32f)
        else -> Offset(x + unit * 0.49f + rArmSwing * 0.4f, y + unit * 0.02f)
    }
    val rHand = when {
        isFiring -> Offset(x + unit * 0.74f, y - unit * 0.20f)
        isPulse -> Offset(x + unit * 0.80f, y - unit * 0.22f)
        isEmote -> Offset(x + unit * 0.66f, y - unit * 0.64f - sin(phase * 6f) * unit * 0.08f)
        else -> Offset(x + unit * 0.64f + rArmSwing, y + unit * 0.16f)
    }

    // Left Arm + Hand
    drawLine(outline, lShoulder, lElbow, armStroke + outlineW * 2, StrokeCap.Round)
    drawLine(outline, lElbow, lHand, armStroke + outlineW * 2, StrokeCap.Round)
    drawLine(suit, lShoulder, lElbow, armStroke, StrokeCap.Round)
    drawLine(suit, lElbow, lHand, armStroke, StrokeCap.Round)
    drawCircle(skin, radius = unit * 0.085f, center = lHand)
    drawCircle(outline, radius = unit * 0.085f, center = lHand, style = Stroke(outlineW * 0.7f))

    // Right Arm + Hand
    drawLine(outline, rShoulder, rElbow, armStroke + outlineW * 2, StrokeCap.Round)
    drawLine(outline, rElbow, rHand, armStroke + outlineW * 2, StrokeCap.Round)
    drawLine(suit, rShoulder, rElbow, armStroke, StrokeCap.Round)
    drawLine(suit, rElbow, rHand, armStroke, StrokeCap.Round)
    drawCircle(skin, radius = unit * 0.085f, center = rHand)
    drawCircle(outline, radius = unit * 0.085f, center = rHand, style = Stroke(outlineW * 0.7f))

    // Futuristic Plasma Blaster held in Right Hand
    val gunTip = Offset(rHand.x + unit * 0.30f, rHand.y - unit * 0.04f)
    drawLine(Color(0xFF1A2538), rHand, gunTip, (unit * 0.11f).coerceAtLeast(3f), StrokeCap.Round)
    drawLine(trim, Offset(rHand.x + unit * 0.06f, rHand.y - unit * 0.04f), gunTip, (unit * 0.045f).coerceAtLeast(1.5f), StrokeCap.Round)
    if (isFiring || isPulse) {
        drawCircle(
            brush = Brush.radialGradient(listOf(Color.White, BeaconGold, Color.Transparent)),
            radius = unit * if (isPulse) 0.28f else 0.18f,
            center = gunTip,
        )
    }

    // ─── HEAD, ANIME EYES & HAIR / HEADGEAR ──────────────────────────────────
    val headCenter = Offset(x, y - unit * 0.62f)
    val headR = unit * 0.26f

    // Face / Helmet base
    val faceFill = if (appearance.hairStyle == HairStyle.HELMET) suit else skin
    drawCircle(faceFill, radius = headR, center = headCenter)
    drawCircle(outline, radius = headR, center = headCenter, style = Stroke(outlineW))

    // Expressive Anime Eyes or Tactical Visor
    if (appearance.hairStyle == HairStyle.HELMET) {
        drawRoundRect(
            color = trim,
            topLeft = Offset(headCenter.x - headR * 0.72f, headCenter.y - headR * 0.22f),
            size = Size(headR * 1.44f, headR * 0.36f),
            cornerRadius = CornerRadius(unit * 0.06f),
        )
    } else {
        val eyeY = headCenter.y + headR * 0.05f
        val eyeW = headR * 0.30f
        val eyeH = headR * 0.24f
        // Left & Right anime eyes with white highlight
        drawOval(Color(0xFF0A1020), Offset(headCenter.x - headR * 0.50f, eyeY - eyeH * 0.5f), Size(eyeW, eyeH))
        drawOval(Color(0xFF0A1020), Offset(headCenter.x + headR * 0.20f, eyeY - eyeH * 0.5f), Size(eyeW, eyeH))
        drawCircle(trim, radius = headR * 0.10f, center = Offset(headCenter.x - headR * 0.35f, eyeY))
        drawCircle(trim, radius = headR * 0.10f, center = Offset(headCenter.x + headR * 0.35f, eyeY))
        drawCircle(Color.White, radius = headR * 0.045f, center = Offset(headCenter.x - headR * 0.39f, eyeY - headR * 0.04f))
        drawCircle(Color.White, radius = headR * 0.045f, center = Offset(headCenter.x + headR * 0.31f, eyeY - headR * 0.04f))
        // Phantom mask mouth guard
        if (appearance.outfit == OutfitStyle.PHANTOM) {
            drawRoundRect(
                color = suit,
                topLeft = Offset(headCenter.x - headR * 0.58f, headCenter.y + headR * 0.28f),
                size = Size(headR * 1.16f, headR * 0.42f),
                cornerRadius = CornerRadius(unit * 0.08f),
            )
        }
    }

    // Hair / Headgear Silhouettes
    when (appearance.hairStyle) {
        HairStyle.SPIKY -> {
            val hair = Path().apply {
                moveTo(headCenter.x - headR * 1.05f, headCenter.y - headR * 0.15f)
                lineTo(headCenter.x - headR * 1.25f, headCenter.y - headR * 0.85f)
                lineTo(headCenter.x - headR * 0.55f, headCenter.y - headR * 0.65f)
                lineTo(headCenter.x - headR * 0.25f, headCenter.y - headR * 1.38f)
                lineTo(headCenter.x + headR * 0.18f, headCenter.y - headR * 0.82f)
                lineTo(headCenter.x + headR * 0.65f, headCenter.y - headR * 1.28f)
                lineTo(headCenter.x + headR * 0.72f, headCenter.y - headR * 0.62f)
                lineTo(headCenter.x + headR * 1.22f, headCenter.y - headR * 0.72f)
                lineTo(headCenter.x + headR * 1.02f, headCenter.y - headR * 0.10f)
                close()
            }
            drawPath(hair, trim)
            drawPath(hair, outline, style = Stroke(outlineW, join = StrokeJoin.Round))
        }
        HairStyle.HOOD -> {
            val hood = Path().apply {
                moveTo(headCenter.x - headR * 1.15f, headCenter.y + headR * 0.50f)
                lineTo(headCenter.x - headR * 1.05f, headCenter.y - headR * 0.85f)
                lineTo(headCenter.x, headCenter.y - headR * 1.25f)
                lineTo(headCenter.x + headR * 1.05f, headCenter.y - headR * 0.85f)
                lineTo(headCenter.x + headR * 1.15f, headCenter.y + headR * 0.50f)
                lineTo(headCenter.x + headR * 0.82f, headCenter.y - headR * 0.25f)
                lineTo(headCenter.x - headR * 0.82f, headCenter.y - headR * 0.25f)
                close()
            }
            drawPath(hood, suit)
            drawPath(hood, trim, style = Stroke(outlineW * 1.1f, join = StrokeJoin.Round))
        }
        HairStyle.HORNS -> {
            drawArc(trim, startAngle = 180f, sweepAngle = 180f, useCenter = true, topLeft = Offset(headCenter.x - headR, headCenter.y - headR), size = Size(headR * 2, headR * 1.2f))
            val lHorn = Path().apply {
                moveTo(headCenter.x - headR * 0.65f, headCenter.y - headR * 0.55f)
                lineTo(headCenter.x - headR * 1.25f, headCenter.y - headR * 1.48f)
                lineTo(headCenter.x - headR * 0.22f, headCenter.y - headR * 0.85f)
                close()
            }
            val rHorn = Path().apply {
                moveTo(headCenter.x + headR * 0.65f, headCenter.y - headR * 0.55f)
                lineTo(headCenter.x + headR * 1.25f, headCenter.y - headR * 1.48f)
                lineTo(headCenter.x + headR * 0.22f, headCenter.y - headR * 0.85f)
                close()
            }
            drawPath(lHorn, BeaconGold)
            drawPath(rHorn, BeaconGold)
            drawPath(lHorn, outline, style = Stroke(outlineW))
            drawPath(rHorn, outline, style = Stroke(outlineW))
        }
        HairStyle.CAP -> {
            drawArc(suit, startAngle = 180f, sweepAngle = 180f, useCenter = true, topLeft = Offset(headCenter.x - headR * 1.05f, headCenter.y - headR * 1.05f), size = Size(headR * 2.1f, headR * 1.35f))
            drawRect(trim, Offset(headCenter.x - headR * 1.08f, headCenter.y - headR * 0.42f), Size(headR * 2.35f, headR * 0.20f))
        }
        HairStyle.CROWN -> {
            drawOval(
                color = BeaconGold,
                topLeft = Offset(headCenter.x - headR * 0.92f, headCenter.y - headR * 1.55f + sin(phase * 2.2f) * 3f),
                size = Size(headR * 1.84f, headR * 0.46f),
                style = Stroke(width = (unit * 0.055f).coerceAtLeast(2.5f)),
            )
            drawArc(suit, startAngle = 180f, sweepAngle = 180f, useCenter = true, topLeft = Offset(headCenter.x - headR, headCenter.y - headR), size = Size(headR * 2, headR * 1.15f))
        }
        HairStyle.HELMET -> {
            // Fin crest atop tactical helmet
            val fin = Path().apply {
                moveTo(headCenter.x - headR * 0.14f, headCenter.y - headR * 0.85f)
                lineTo(headCenter.x, headCenter.y - headR * 1.42f)
                lineTo(headCenter.x + headR * 0.14f, headCenter.y - headR * 0.85f)
                close()
            }
            drawPath(fin, trim)
        }
    }

    // Active Energy Shield Bubble
    if (shieldActive) {
        drawCircle(ShieldBlue.copy(alpha = 0.22f), radius = unit * 1.02f, center = Offset(x, y))
        drawCircle(ShieldBlue.copy(alpha = 0.82f), radius = unit * 1.02f, center = Offset(x, y), style = Stroke(3f))
    }

    // Optional Overhead Nameplate + 200 HP Bar (Arena Gameplay)
    if (overheadName != null && labelPaint != null) {
        val accent = teamRingColor ?: trim
        val barW = (unit * 1.25f).coerceIn(52f, 128f)
        val barH = (unit * 0.10f).coerceIn(6f, 11f)
        val barTop = y - unit * 1.22f
        val hpFrac = (health.toFloat() / maxHealth.toFloat()).coerceIn(0f, 1f)
        val hpColor = when {
            hpFrac > 0.55f -> HealthGreen
            hpFrac > 0.25f -> HealthWarn
            else -> HealthCrit
        }
        drawRect(Color(0xBB050A14), Offset(x - barW * 0.5f, barTop), Size(barW, barH))
        drawRect(hpColor, Offset(x - barW * 0.5f, barTop), Size(barW * hpFrac, barH))
        drawRect(accent.copy(alpha = 0.85f), Offset(x - barW * 0.5f, barTop), Size(barW, barH), style = Stroke(1.3f))

        labelPaint.textSize = (unit * 0.24f).coerceIn(18f, 30f)
        labelPaint.color = InkPrimary.toArgb()
        drawContext.canvas.nativeCanvas.drawText("$overheadName ($health)", x, barTop - 8f, labelPaint)
    }
}

fun PlayerState.teamRingColor(): Color = when (team) {
    Team.ALPHA -> AlphaCyan
    Team.OMEGA -> OmegaCoral
    Team.UNASSIGNED -> BeaconGold
}
