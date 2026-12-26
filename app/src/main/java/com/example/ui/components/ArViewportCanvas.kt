package com.example.ui.components

import android.graphics.Paint
import android.graphics.Typeface
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.compose.AsyncImage
import com.example.R
import com.example.manager.ARManager
import com.example.manager.CameraManager
import com.example.model.ArenaBeacon
import com.example.model.ArenaObstacle
import com.example.model.FloatingHitText
import com.example.model.PlayerActionAnim
import com.example.model.PlayerState
import com.example.model.ProjectileState
import com.example.model.Team
import com.example.ui.theme.AlphaCyan
import com.example.ui.theme.ArenaVoid
import com.example.ui.theme.BeaconGold
import com.example.ui.theme.HealthCrit
import com.example.ui.theme.HealthGreen
import com.example.ui.theme.HealthWarn
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.OmegaCoral
import com.example.ui.theme.ShieldBlue
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun ArCameraBackdrop(
    cameraManager: CameraManager,
    useSimulatedMode: Boolean,
    hasCameraPermission: Boolean,
    onStreamStateChanged: (Boolean) -> Unit,
    onCameraError: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val showLiveCamera = !useSimulatedMode && hasCameraPermission && cameraManager.hasRearCameraHardware()

    Box(modifier = modifier.fillMaxSize().background(ArenaVoid)) {
        if (showLiveCamera) {
            val lifecycleOwner = LocalLifecycleOwner.current
            DisposableEffect(lifecycleOwner) {
                onDispose { cameraManager.unbindAll() }
            }
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    PreviewView(ctx).also { view ->
                        cameraManager.bindRearCamera(
                            lifecycleOwner = lifecycleOwner,
                            previewView = view,
                            onStreamStateChanged = onStreamStateChanged,
                            onError = onCameraError,
                        )
                    }
                },
            )
        } else {
            val previewPainter = if (LocalInspectionMode.current) {
                painterResource(R.drawable.img_sim_ar_env)
            } else null

            AsyncImage(
                model = R.drawable.img_sim_ar_env,
                contentDescription = "Simulated AR arena environment",
                placeholder = previewPainter,
                error = previewPainter,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            // Subtle ambient gradient tint for simulated holographic depth
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color(0x55050A14),
                                Color(0x22001D33),
                                Color(0x88050A14),
                            ),
                        ),
                    ),
            )
        }
    }
}

@Composable
fun ArArenaOverlayCanvas(
    localPlayer: PlayerState?,
    players: List<PlayerState>,
    obstacles: List<ArenaObstacle>,
    beacon: ArenaBeacon,
    projectiles: List<ProjectileState>,
    hitTexts: List<FloatingHitText>,
    camYawDeg: Float,
    camPitchDeg: Float,
    showGrid: Boolean,
    hitmarkerAlpha: Float,
    damageVignetteAlpha: Float,
    muzzleFlashAlpha: Float,
    onTouchLookDelta: (Float, Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val infinite = rememberInfiniteTransition(label = "ar_pulse")
    val animPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "phase",
    )

    val labelPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
    }

    val camX = localPlayer?.x ?: 0f
    val camZ = localPlayer?.z ?: -8f
    val camY = ARManager.CAMERA_EYE_HEIGHT

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    onTouchLookDelta(dragAmount.x, dragAmount.y)
                }
            },
    ) {
        val w = size.width
        val h = size.height

        if (showGrid) {
            drawArenaFloorGrid(camX, camY, camZ, camYawDeg, camPitchDeg, w, h)
        }

        drawArenaBeacon(beacon, camX, camY, camZ, camYawDeg, camPitchDeg, w, h, animPhase)

        // Sort obstacles + remote players back-to-front by camera depth
        val renderQueue = mutableListOf<Pair<Float, () -> Unit>>()

        obstacles.forEach { obs ->
            val p = ARManager.projectWorldToScreen(obs.x, obs.height * 0.5f, obs.z, camX, camY, camZ, camYawDeg, camPitchDeg, w, h)
            if (p.isVisible) {
                renderQueue.add(p.depth to {
                    drawObstaclePillar(obs, camX, camY, camZ, camYawDeg, camPitchDeg, w, h)
                })
            }
        }

        players.filter { !it.isLocal && it.id != localPlayer?.id && it.isAlive }.forEach { enemy ->
            val p = ARManager.projectWorldToScreen(enemy.x, 1.0f, enemy.z, camX, camY, camZ, camYawDeg, camPitchDeg, w, h)
            if (p.isVisible) {
                renderQueue.add(p.depth to {
                    drawVirtualCharacter(enemy, p.screenX, p.screenY, p.scale, animPhase, labelPaint)
                })
            }
        }

        renderQueue.sortByDescending { it.first }
        renderQueue.forEach { it.second() }

        // Plasma Projectiles & Pulses
        projectiles.forEach { pr ->
            val proj = ARManager.projectWorldToScreen(pr.x, pr.y, pr.z, camX, camY, camZ, camYawDeg, camPitchDeg, w, h)
            if (proj.isVisible) {
                val color = if (pr.isPulse) BeaconGold else teamAccentColor(pr.team)
                val r = (proj.scale * if (pr.isPulse) 0.34f else 0.14f).coerceIn(4f, 44f)
                drawCircle(color.copy(alpha = 0.28f), radius = r * 2.1f, center = Offset(proj.screenX, proj.screenY))
                drawCircle(color, radius = r, center = Offset(proj.screenX, proj.screenY))
                drawCircle(Color.White, radius = r * 0.45f, center = Offset(proj.screenX, proj.screenY))
            }
        }

        // Floating damage numbers
        hitTexts.forEach { ht ->
            val pt = ARManager.projectWorldToScreen(ht.x, ht.y, ht.z, camX, camY, camZ, camYawDeg, camPitchDeg, w, h)
            if (pt.isVisible) {
                val alpha = (ht.lifeSec / 0.9f).coerceIn(0f, 1f)
                labelPaint.textSize = (pt.scale * 0.32f).coerceIn(22f, 52f)
                labelPaint.color = (if (ht.isCrit) BeaconGold else if (ht.isHeal) HealthGreen else InkPrimary)
                    .copy(alpha = alpha).toArgb()
                drawContext.canvas.nativeCanvas.drawText(ht.text, pt.screenX, pt.screenY, labelPaint)
            }
        }

        // Local Energy Shield Tint Rim
        if (localPlayer?.shieldActive == true) {
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(Color.Transparent, ShieldBlue.copy(alpha = 0.28f)),
                    center = Offset(w * 0.5f, h * 0.5f),
                    radius = w * 0.6f,
                ),
            )
        }

        // Damage vignette
        if (damageVignetteAlpha > 0.01f) {
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(Color.Transparent, HealthCrit.copy(alpha = damageVignetteAlpha * 0.52f)),
                    center = Offset(w * 0.5f, h * 0.5f),
                    radius = w * 0.62f,
                ),
            )
        }

        // Muzzle flash burst at bottom-center
        if (muzzleFlashAlpha > 0.01f) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color.White.copy(alpha = muzzleFlashAlpha * 0.5f), AlphaCyan.copy(alpha = muzzleFlashAlpha * 0.22f), Color.Transparent),
                    center = Offset(w * 0.5f, h * 0.72f),
                    radius = h * 0.25f,
                ),
                center = Offset(w * 0.5f, h * 0.72f),
                radius = h * 0.25f,
            )
        }

        // Tactical Crosshair & Hitmarker
        drawTargetingReticle(w * 0.5f, h * 0.5f, hitmarkerAlpha)

        // Subtle Compass Strip (top center beneath scoreboard)
        drawMiniCompass(w * 0.5f, h * 0.145f, camYawDeg, players, localPlayer)
    }
}

private fun DrawScope.drawArenaFloorGrid(
    camX: Float,
    camY: Float,
    camZ: Float,
    camYawDeg: Float,
    camPitchDeg: Float,
    w: Float,
    h: Float,
) {
    val gridColor = AlphaCyan.copy(alpha = 0.20f)
    val extent = 12
    val step = 3
    for (i in -extent..extent step step) {
        val a = ARManager.projectWorldToScreen(i.toFloat(), 0f, -extent.toFloat(), camX, camY, camZ, camYawDeg, camPitchDeg, w, h)
        val b = ARManager.projectWorldToScreen(i.toFloat(), 0f, extent.toFloat(), camX, camY, camZ, camYawDeg, camPitchDeg, w, h)
        if (a.isVisible && b.isVisible) {
            drawLine(gridColor, Offset(a.screenX, a.screenY), Offset(b.screenX, b.screenY), strokeWidth = 1.5f)
        }
        val c = ARManager.projectWorldToScreen(-extent.toFloat(), 0f, i.toFloat(), camX, camY, camZ, camYawDeg, camPitchDeg, w, h)
        val d = ARManager.projectWorldToScreen(extent.toFloat(), 0f, i.toFloat(), camX, camY, camZ, camYawDeg, camPitchDeg, w, h)
        if (c.isVisible && d.isVisible) {
            drawLine(gridColor, Offset(c.screenX, c.screenY), Offset(d.screenX, d.screenY), strokeWidth = 1.5f)
        }
    }
}

private fun DrawScope.drawArenaBeacon(
    beacon: ArenaBeacon,
    camX: Float,
    camY: Float,
    camZ: Float,
    camYawDeg: Float,
    camPitchDeg: Float,
    w: Float,
    h: Float,
    phase: Float,
) {
    val color = when (beacon.ownerTeam) {
        Team.ALPHA -> AlphaCyan
        Team.OMEGA -> OmegaCoral
        Team.UNASSIGNED -> BeaconGold
    }
    val segments = 16
    var prev: Offset? = null
    for (s in 0..segments) {
        val angle = (s.toFloat() / segments) * (2 * PI).toFloat()
        val rx = beacon.x + cos(angle) * beacon.radius
        val rz = beacon.z + sin(angle) * beacon.radius
        val pt = ARManager.projectWorldToScreen(rx, 0.05f, rz, camX, camY, camZ, camYawDeg, camPitchDeg, w, h)
        if (pt.isVisible) {
            val cur = Offset(pt.screenX, pt.screenY)
            prev?.let { drawLine(color.copy(alpha = 0.65f), it, cur, strokeWidth = 3f) }
            prev = cur
        } else {
            prev = null
        }
    }
    val base = ARManager.projectWorldToScreen(beacon.x, 0.2f, beacon.z, camX, camY, camZ, camYawDeg, camPitchDeg, w, h)
    val top = ARManager.projectWorldToScreen(beacon.x, 4.2f, beacon.z, camX, camY, camZ, camYawDeg, camPitchDeg, w, h)
    if (base.isVisible && top.isVisible) {
        drawLine(
            brush = Brush.verticalGradient(listOf(color.copy(alpha = 0f), color.copy(alpha = 0.45f))),
            start = Offset(top.screenX, top.screenY),
            end = Offset(base.screenX, base.screenY),
            strokeWidth = (base.scale * 0.28f).coerceIn(6f, 28f),
        )
        val crystalY = 1.6f + sin(phase) * 0.22f
        val crystal = ARManager.projectWorldToScreen(beacon.x, crystalY, beacon.z, camX, camY, camZ, camYawDeg, camPitchDeg, w, h)
        if (crystal.isVisible) {
            val r = (crystal.scale * 0.35f).coerceIn(8f, 34f)
            val path = Path().apply {
                moveTo(crystal.screenX, crystal.screenY - r * 1.3f)
                lineTo(crystal.screenX + r * 0.8f, crystal.screenY)
                lineTo(crystal.screenX, crystal.screenY + r * 1.3f)
                lineTo(crystal.screenX - r * 0.8f, crystal.screenY)
                close()
            }
            drawPath(path, color.copy(alpha = 0.65f))
            drawPath(path, InkPrimary.copy(alpha = 0.85f), style = Stroke(2f))
        }
    }
}

private fun DrawScope.drawObstaclePillar(
    obs: ArenaObstacle,
    camX: Float,
    camY: Float,
    camZ: Float,
    camYawDeg: Float,
    camPitchDeg: Float,
    w: Float,
    h: Float,
) {
    val hw = obs.width * 0.5f
    val hd = obs.depth * 0.5f
    val cornersBottom = listOf(
        ARManager.projectWorldToScreen(obs.x - hw, 0f, obs.z - hd, camX, camY, camZ, camYawDeg, camPitchDeg, w, h),
        ARManager.projectWorldToScreen(obs.x + hw, 0f, obs.z - hd, camX, camY, camZ, camYawDeg, camPitchDeg, w, h),
        ARManager.projectWorldToScreen(obs.x + hw, 0f, obs.z + hd, camX, camY, camZ, camYawDeg, camPitchDeg, w, h),
        ARManager.projectWorldToScreen(obs.x - hw, 0f, obs.z + hd, camX, camY, camZ, camYawDeg, camPitchDeg, w, h),
    )
    val cornersTop = listOf(
        ARManager.projectWorldToScreen(obs.x - hw, obs.height, obs.z - hd, camX, camY, camZ, camYawDeg, camPitchDeg, w, h),
        ARManager.projectWorldToScreen(obs.x + hw, obs.height, obs.z - hd, camX, camY, camZ, camYawDeg, camPitchDeg, w, h),
        ARManager.projectWorldToScreen(obs.x + hw, obs.height, obs.z + hd, camX, camY, camZ, camYawDeg, camPitchDeg, w, h),
        ARManager.projectWorldToScreen(obs.x - hw, obs.height, obs.z + hd, camX, camY, camZ, camYawDeg, camPitchDeg, w, h),
    )
    if (cornersBottom.any { !it.isVisible } || cornersTop.any { !it.isVisible }) return

    val accent = when (obs.accentTeam) {
        Team.ALPHA -> AlphaCyan
        Team.OMEGA -> OmegaCoral
        Team.UNASSIGNED -> Color(0xFF5CA4FF)
    }

    // Translucent holographic front/side faces
    for (i in 0..3) {
        val next = (i + 1) % 4
        val face = Path().apply {
            moveTo(cornersBottom[i].screenX, cornersBottom[i].screenY)
            lineTo(cornersBottom[next].screenX, cornersBottom[next].screenY)
            lineTo(cornersTop[next].screenX, cornersTop[next].screenY)
            lineTo(cornersTop[i].screenX, cornersTop[i].screenY)
            close()
        }
        drawPath(face, accent.copy(alpha = 0.14f))
        drawPath(face, accent.copy(alpha = 0.65f), style = Stroke(width = 2f))
    }
}

private fun DrawScope.drawVirtualCharacter(
    player: PlayerState,
    cx: Float,
    cy: Float,
    scale: Float,
    phase: Float,
    labelPaint: Paint,
) {
    val accent = if (player.isTargetDrone) OmegaCoral else teamAccentColor(player.team)
    val unit = (scale * 0.85f).coerceIn(14f, 180f)
    val bob = when (player.animState) {
        PlayerActionAnim.MOVE -> sin(phase * 3f) * unit * 0.06f
        PlayerActionAnim.EMOTE -> -kotlin.math.abs(sin(phase * 4f)) * unit * 0.25f
        else -> sin(phase) * unit * 0.03f
    }
    val y = cy + bob

    // Ground hologram ring
    drawOval(
        color = accent.copy(alpha = 0.3f),
        topLeft = Offset(cx - unit * 0.45f, y + unit * 0.92f),
        size = Size(unit * 0.9f, unit * 0.2f),
    )

    if (player.shieldActive) {
        drawCircle(
            color = ShieldBlue.copy(alpha = 0.22f),
            radius = unit * 0.95f,
            center = Offset(cx, y),
        )
        drawCircle(
            color = ShieldBlue.copy(alpha = 0.78f),
            radius = unit * 0.95f,
            center = Offset(cx, y),
            style = Stroke(width = 3f),
        )
    }

    val flash = player.animState == PlayerActionAnim.HIT
    val armorDark = if (flash) Color.White else Color(0xFF101A2E)

    // Legs
    val legStride = if (player.animState == PlayerActionAnim.MOVE) sin(phase * 3f) * unit * 0.14f else 0f
    drawLine(armorDark, Offset(cx - unit * 0.16f, y + unit * 0.26f), Offset(cx - unit * 0.22f + legStride, y + unit * 0.95f), strokeWidth = unit * 0.16f, cap = StrokeCap.Round)
    drawLine(armorDark, Offset(cx + unit * 0.16f, y + unit * 0.26f), Offset(cx + unit * 0.22f - legStride, y + unit * 0.95f), strokeWidth = unit * 0.16f, cap = StrokeCap.Round)

    // Torso
    drawRoundRect(
        color = armorDark,
        topLeft = Offset(cx - unit * 0.32f, y - unit * 0.34f),
        size = Size(unit * 0.64f, unit * 0.68f),
        cornerRadius = CornerRadius(unit * 0.12f, unit * 0.12f),
    )
    drawRoundRect(
        color = accent,
        topLeft = Offset(cx - unit * 0.32f, y - unit * 0.34f),
        size = Size(unit * 0.64f, unit * 0.68f),
        cornerRadius = CornerRadius(unit * 0.12f, unit * 0.12f),
        style = Stroke(width = (unit * 0.045f).coerceAtLeast(1.8f)),
    )
    // Chest energy core
    drawCircle(accent, radius = unit * 0.10f, center = Offset(cx, y - unit * 0.05f))

    // Head / Tactical Helmet
    drawCircle(armorDark, radius = unit * 0.24f, center = Offset(cx, y - unit * 0.60f))
    drawCircle(accent, radius = unit * 0.24f, center = Offset(cx, y - unit * 0.60f), style = Stroke(width = (unit * 0.04f).coerceAtLeast(1.5f)))
    // Glowing Visor
    drawRoundRect(
        color = accent,
        topLeft = Offset(cx - unit * 0.17f, y - unit * 0.66f),
        size = Size(unit * 0.34f, unit * 0.10f),
        cornerRadius = CornerRadius(4f, 4f),
    )

    // Weapon / Muzzle Flash
    val armRaise = if (player.animState == PlayerActionAnim.EMOTE) -unit * 0.38f else 0f
    drawLine(accent.copy(alpha = 0.85f), Offset(cx + unit * 0.34f, y - unit * 0.08f + armRaise), Offset(cx + unit * 0.64f, y - unit * 0.16f + armRaise), strokeWidth = (unit * 0.09f).coerceAtLeast(3f), cap = StrokeCap.Round)
    if (player.animState == PlayerActionAnim.FIRE || player.animState == PlayerActionAnim.PULSE) {
        drawCircle(BeaconGold, radius = unit * 0.16f, center = Offset(cx + unit * 0.70f, y - unit * 0.18f))
    }

    // Overhead Name + 200 HP Bar
    val barW = (unit * 1.15f).coerceIn(48f, 120f)
    val barH = (unit * 0.10f).coerceIn(6f, 11f)
    val barTop = y - unit * 1.05f
    val hpFrac = (player.health.toFloat() / player.maxHealth.toFloat()).coerceIn(0f, 1f)
    val hpColor = when {
        hpFrac > 0.55f -> HealthGreen
        hpFrac > 0.25f -> HealthWarn
        else -> HealthCrit
    }
    drawRect(Color(0xAA050A14), topLeft = Offset(cx - barW * 0.5f, barTop), size = Size(barW, barH))
    drawRect(hpColor, topLeft = Offset(cx - barW * 0.5f, barTop), size = Size(barW * hpFrac, barH))
    drawRect(accent.copy(alpha = 0.8f), topLeft = Offset(cx - barW * 0.5f, barTop), size = Size(barW, barH), style = Stroke(1.2f))

    labelPaint.textSize = (unit * 0.24f).coerceIn(18f, 30f)
    labelPaint.color = InkPrimary.toArgb()
    drawContext.canvas.nativeCanvas.drawText("${player.name} (${player.health})", cx, barTop - 8f, labelPaint)
}

private fun DrawScope.drawTargetingReticle(cx: Float, cy: Float, hitmarkerAlpha: Float) {
    val gap = 12.dp.toPx()
    val len = 10.dp.toPx()
    val color = AlphaCyan.copy(alpha = 0.88f)
    drawLine(color, Offset(cx - gap - len, cy), Offset(cx - gap, cy), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
    drawLine(color, Offset(cx + gap, cy), Offset(cx + gap + len, cy), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
    drawLine(color, Offset(cx, cy - gap - len), Offset(cx, cy - gap), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
    drawLine(color, Offset(cx, cy + gap), Offset(cx, cy + gap + len), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
    drawCircle(InkPrimary, radius = 2.2.dp.toPx(), center = Offset(cx, cy))

    if (hitmarkerAlpha > 0.05f) {
        val hm = OmegaCoral.copy(alpha = hitmarkerAlpha)
        val inner = 6.dp.toPx()
        val outer = 16.dp.toPx()
        drawLine(hm, Offset(cx - outer, cy - outer), Offset(cx - inner, cy - inner), 3.dp.toPx(), cap = StrokeCap.Round)
        drawLine(hm, Offset(cx + outer, cy - outer), Offset(cx + inner, cy - inner), 3.dp.toPx(), cap = StrokeCap.Round)
        drawLine(hm, Offset(cx - outer, cy + outer), Offset(cx - inner, cy + inner), 3.dp.toPx(), cap = StrokeCap.Round)
        drawLine(hm, Offset(cx + outer, cy + outer), Offset(cx + inner, cy + inner), 3.dp.toPx(), cap = StrokeCap.Round)
    }
}

private fun DrawScope.drawMiniCompass(
    cx: Float,
    cy: Float,
    camYawDeg: Float,
    players: List<PlayerState>,
    localPlayer: PlayerState?,
) {
    val halfW = 90.dp.toPx()
    drawLine(AlphaCyan.copy(alpha = 0.35f), Offset(cx - halfW, cy), Offset(cx + halfW, cy), strokeWidth = 1.5f)
    drawLine(InkPrimary, Offset(cx, cy - 6.dp.toPx()), Offset(cx, cy + 6.dp.toPx()), strokeWidth = 2f)
    if (localPlayer == null) return
    players.filter { it.id != localPlayer.id && it.isAlive }.forEach { other ->
        val angleTo = Math.toDegrees(kotlin.math.atan2((other.x - localPlayer.x).toDouble(), (other.z - localPlayer.z).toDouble())).toFloat()
        val rel = ARManager.normalizeAngleDeg(angleTo - camYawDeg)
        val xOff = (rel / 90f).coerceIn(-1f, 1f) * halfW
        drawCircle(teamAccentColor(other.team), radius = 3.5.dp.toPx(), center = Offset(cx + xOff, cy))
    }
}
