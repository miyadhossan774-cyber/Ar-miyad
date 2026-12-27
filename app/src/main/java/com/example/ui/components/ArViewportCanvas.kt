package com.example.ui.components

import android.graphics.Paint
import android.graphics.Typeface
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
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
import coil.compose.AsyncImage
import com.example.R
import com.example.manager.ARManager
import com.example.manager.MatchManager
import com.example.model.ArenaBackground
import com.example.model.ArenaBeacon
import com.example.model.ArenaObstacle
import com.example.model.FloatingHitText
import com.example.model.PlayerState
import com.example.model.ProjectileState
import com.example.model.Team
import com.example.ui.theme.AlphaCyan
import com.example.ui.theme.ArenaVoid
import com.example.ui.theme.BeaconGold
import com.example.ui.theme.HealthCrit
import com.example.ui.theme.HealthGreen
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.OmegaCoral
import com.example.ui.theme.ShieldBlue
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

fun backgroundDrawableRes(bg: ArenaBackground): Int = when (bg) {
    ArenaBackground.CYBER_CITY -> R.drawable.img_bg_cyber_city
    ArenaBackground.DESERT_RUINS -> R.drawable.img_bg_desert_ruins
    ArenaBackground.ARCTIC_BASE -> R.drawable.img_bg_arctic_base
    ArenaBackground.TWILIGHT_ARENA -> R.drawable.img_arena_hero
    ArenaBackground.INDUSTRIAL_VAULT -> R.drawable.img_sim_ar_env
    ArenaBackground.NEON_MATRIX -> R.drawable.img_bg_cyber_city
}

/**
 * Renders the host-selected (or solo-selected) arena background with zero camera usage.
 * Includes 5 distinct high-resolution anime/tactical illustrations plus the procedural Neon Matrix!
 */
@Composable
fun ArenaBackgroundBackdrop(
    background: ArenaBackground,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.fillMaxSize().background(ArenaVoid)) {
        if (background.isProcedural) {
            // Synthwave Neon Matrix horizon rendered procedurally at 60fps
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                drawRect(
                    brush = Brush.verticalGradient(
                        listOf(Color(0xFF0A0322), Color(0xFF230A47), Color(0xFF53135E), Color(0xFF120325)),
                    ),
                )
                // Glowing retro sun
                val sunCenter = Offset(w * 0.5f, h * 0.44f)
                drawCircle(
                    brush = Brush.verticalGradient(listOf(Color(0xFFFFD54F), Color(0xFFFF4DA6))),
                    radius = h * 0.22f,
                    center = sunCenter,
                )
                // Horizon floor + magenta grid
                val horizonY = h * 0.52f
                drawRect(Color(0xFF13042B), Offset(0f, horizonY), androidx.compose.ui.geometry.Size(w, h - horizonY))
                for (i in -10..10) {
                    val topX = w * 0.5f + i * w * 0.045f
                    val botX = w * 0.5f + i * w * 0.16f
                    drawLine(Color(0x99FF4DA6), Offset(topX, horizonY), Offset(botX, h), 2f)
                }
                for (r in 1..10) {
                    val t = (r / 10f) * (r / 10f)
                    val ry = horizonY + t * (h - horizonY)
                    drawLine(Color(0x8800E5FF), Offset(0f, ry), Offset(w, ry), 2f)
                }
            }
        } else {
            val resId = backgroundDrawableRes(background)
            val previewPainter = if (LocalInspectionMode.current) painterResource(resId) else null
            AsyncImage(
                model = resId,
                contentDescription = background.displayName,
                placeholder = previewPainter,
                error = previewPainter,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color(background.skyTintHex),
                                Color.Transparent,
                                Color(background.floorTintHex),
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
    background: ArenaBackground,
    camYawDeg: Float,
    camPitchDeg: Float,
    showGrid: Boolean,
    hitmarkerAlpha: Float,
    hitmarkerIsCrit: Boolean,
    damageVignetteAlpha: Float,
    muzzleFlashAlpha: Float,
    onTouchLookDelta: (Float, Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val infinite = rememberInfiniteTransition(label = "arena_anim")
    val animPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = LinearEasing),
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
    val gridAccent = Color(background.gridColorHex)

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
            drawArenaFloorGrid(camX, camY, camZ, camYawDeg, camPitchDeg, w, h, gridAccent)
        }

        drawArenaBeacon(beacon, camX, camY, camZ, camYawDeg, camPitchDeg, w, h, animPhase)

        // Sort obstacles + remote anime players back-to-front by camera depth
        val renderQueue = mutableListOf<Pair<Float, () -> Unit>>()

        obstacles.forEach { obs ->
            val p = ARManager.projectWorldToScreen(obs.x, obs.height * 0.5f, obs.z, camX, camY, camZ, camYawDeg, camPitchDeg, w, h)
            if (p.isVisible) {
                renderQueue.add(p.depth to {
                    drawObstaclePillar(obs, camX, camY, camZ, camYawDeg, camPitchDeg, w, h, gridAccent)
                })
            }
        }

        players.filter { !it.isLocal && it.id != localPlayer?.id && it.isAlive }.forEach { other ->
            val eyeY = if (other.isBoss) 2.2f * other.bossScale else 1.55f
            val visibleOverWall = MatchManager.hasLineOfSightStatic(camX, camY, camZ, other.x, eyeY, other.z, obstacles) ||
                MatchManager.hasLineOfSightStatic(camX, camY, camZ, other.x, 1.35f, other.z, obstacles)
            if (!visibleOverWall) return@forEach

            val centerY = 1.0f * other.bossScale
            val p = ARManager.projectWorldToScreen(other.x, centerY, other.z, camX, camY, camZ, camYawDeg, camPitchDeg, w, h)
            if (p.isVisible) {
                val baseUnit = (p.scale * 0.90f * other.bossScale).coerceIn(18f, if (other.isBoss) 320f else 195f)
                renderQueue.add(p.depth to {
                    drawAnimeCharacter(
                        appearance = other.appearance,
                        animState = other.animState,
                        cx = p.screenX,
                        cy = p.screenY,
                        unit = baseUnit,
                        phase = animPhase,
                        shieldActive = other.shieldActive,
                        teamRingColor = if (other.isFinalBoss) BeaconGold else if (other.isBoss) HealthCrit else other.teamRingColor(),
                        overheadName = if (other.isBoss) "★ ${other.bossTitle ?: other.name}" else other.name,
                        health = other.health,
                        maxHealth = other.maxHealth,
                        labelPaint = labelPaint,
                        isBoss = other.isBoss,
                        isFinalBoss = other.isFinalBoss,
                    )
                })
            }
        }

        renderQueue.sortByDescending { it.first }
        renderQueue.forEach { it.second() }

        // Plasma Projectiles & Pulses (strictly occluded by solid walls!)
        projectiles.forEach { pr ->
            if (!MatchManager.hasLineOfSightStatic(camX, camY, camZ, pr.x, pr.y, pr.z, obstacles)) return@forEach
            val proj = ARManager.projectWorldToScreen(pr.x, pr.y, pr.z, camX, camY, camZ, camYawDeg, camPitchDeg, w, h)
            if (proj.isVisible) {
                val color = if (pr.isPulse) BeaconGold else teamAccentColor(pr.team)
                val r = (proj.scale * if (pr.isPulse) 0.32f else 0.13f).coerceIn(4f, 40f)
                drawCircle(color.copy(alpha = 0.28f), radius = r * 2.1f, center = Offset(proj.screenX, proj.screenY))
                drawCircle(color, radius = r, center = Offset(proj.screenX, proj.screenY))
                drawCircle(Color.White, radius = r * 0.45f, center = Offset(proj.screenX, proj.screenY))
            }
        }

        // Floating Hit Zone Damage Callouts (hidden behind solid walls)
        hitTexts.forEach { ht ->
            if (!MatchManager.hasLineOfSightStatic(camX, camY, camZ, ht.x, ht.y, ht.z, obstacles)) return@forEach
            val pt = ARManager.projectWorldToScreen(ht.x, ht.y, ht.z, camX, camY, camZ, camYawDeg, camPitchDeg, w, h)
            if (pt.isVisible) {
                val alpha = (ht.lifeSec / 1.0f).coerceIn(0f, 1f)
                labelPaint.textSize = (pt.scale * if (ht.isCrit) 0.42f else 0.30f).coerceIn(24f, 58f)
                labelPaint.color = (if (ht.isCrit) BeaconGold else if (ht.isHeal) HealthGreen else InkPrimary)
                    .copy(alpha = alpha).toArgb()
                drawContext.canvas.nativeCanvas.drawText(ht.text, pt.screenX, pt.screenY, labelPaint)
            }
        }

        // Local Energy Shield Rim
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

        // Muzzle flash burst
        if (muzzleFlashAlpha > 0.01f) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color.White.copy(alpha = muzzleFlashAlpha * 0.5f), AlphaCyan.copy(alpha = muzzleFlashAlpha * 0.2f), Color.Transparent),
                    center = Offset(w * 0.5f, h * 0.72f),
                    radius = h * 0.24f,
                ),
                center = Offset(w * 0.5f, h * 0.72f),
                radius = h * 0.24f,
            )
        }

        drawTargetingReticle(w * 0.5f, h * 0.5f, hitmarkerAlpha, hitmarkerIsCrit)
        drawMiniCompass(w * 0.5f, h * 0.145f, camYawDeg, players, localPlayer)
        drawArenaMinimap(w, h, camYawDeg, localPlayer, players, obstacles, beacon, gridAccent)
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
    accent: Color,
) {
    val gridColor = accent.copy(alpha = 0.20f)
    val extent = 26
    val step = 4
    for (i in -extent..extent step step) {
        val isBoundary = i == -extent || i == extent
        val color = if (isBoundary) OmegaCoral.copy(alpha = 0.55f) else gridColor
        val stroke = if (isBoundary) 3f else 1.5f
        val a = ARManager.projectWorldToScreen(i.toFloat(), 0f, -extent.toFloat(), camX, camY, camZ, camYawDeg, camPitchDeg, w, h)
        val b = ARManager.projectWorldToScreen(i.toFloat(), 0f, extent.toFloat(), camX, camY, camZ, camYawDeg, camPitchDeg, w, h)
        if (a.isVisible && b.isVisible) {
            drawLine(color, Offset(a.screenX, a.screenY), Offset(b.screenX, b.screenY), strokeWidth = stroke)
        }
        val c = ARManager.projectWorldToScreen(-extent.toFloat(), 0f, i.toFloat(), camX, camY, camZ, camYawDeg, camPitchDeg, w, h)
        val d = ARManager.projectWorldToScreen(extent.toFloat(), 0f, i.toFloat(), camX, camY, camZ, camYawDeg, camPitchDeg, w, h)
        if (c.isVisible && d.isVisible) {
            drawLine(color, Offset(c.screenX, c.screenY), Offset(d.screenX, d.screenY), strokeWidth = stroke)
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
    val top = ARManager.projectWorldToScreen(beacon.x, 4.0f, beacon.z, camX, camY, camZ, camYawDeg, camPitchDeg, w, h)
    if (base.isVisible && top.isVisible) {
        drawLine(
            brush = Brush.verticalGradient(listOf(color.copy(alpha = 0f), color.copy(alpha = 0.45f))),
            start = Offset(top.screenX, top.screenY),
            end = Offset(base.screenX, base.screenY),
            strokeWidth = (base.scale * 0.26f).coerceIn(6f, 26f),
        )
        val crystalY = 1.6f + sin(phase) * 0.22f
        val crystal = ARManager.projectWorldToScreen(beacon.x, crystalY, beacon.z, camX, camY, camZ, camYawDeg, camPitchDeg, w, h)
        if (crystal.isVisible) {
            val r = (crystal.scale * 0.34f).coerceIn(8f, 34f)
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
    defaultAccent: Color,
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
        Team.UNASSIGNED -> defaultAccent
    }
    val wallBodyDark = if (obs.isSolidWall) Color(0xFF142136) else Color(0xF01E304B)
    val wallBodyShade = if (obs.isSolidWall) Color(0xFF0C1526) else Color(0xF0142238)

    for (i in 0..3) {
        val next = (i + 1) % 4
        val face = Path().apply {
            moveTo(cornersBottom[i].screenX, cornersBottom[i].screenY)
            lineTo(cornersBottom[next].screenX, cornersBottom[next].screenY)
            lineTo(cornersTop[next].screenX, cornersTop[next].screenY)
            lineTo(cornersTop[i].screenX, cornersTop[i].screenY)
            close()
        }
        drawPath(face, if (i % 2 == 0) wallBodyDark else wallBodyShade)
        drawPath(face, accent.copy(alpha = 0.85f), style = Stroke(width = if (obs.isSolidWall) 2.4f else 2f))

        // Mid-wall tactical reinforcement stripe for architectural depth
        val midY0 = (cornersBottom[i].screenY + cornersTop[i].screenY) * 0.5f
        val midY1 = (cornersBottom[next].screenY + cornersTop[next].screenY) * 0.5f
        drawLine(
            accent.copy(alpha = 0.35f),
            Offset(cornersBottom[i].screenX, midY0),
            Offset(cornersBottom[next].screenX, midY1),
            strokeWidth = 1.8f,
        )
    }

    // Solid top ledge cap so low peek barriers clearly read as cover
    val topCap = Path().apply {
        moveTo(cornersTop[0].screenX, cornersTop[0].screenY)
        lineTo(cornersTop[1].screenX, cornersTop[1].screenY)
        lineTo(cornersTop[2].screenX, cornersTop[2].screenY)
        lineTo(cornersTop[3].screenX, cornersTop[3].screenY)
        close()
    }
    drawPath(topCap, accent.copy(alpha = 0.25f))
    drawPath(topCap, accent.copy(alpha = 0.9f), style = Stroke(width = 2f))
}

private fun DrawScope.drawArenaMinimap(
    viewportW: Float,
    viewportH: Float,
    camYawDeg: Float,
    localPlayer: PlayerState?,
    players: List<PlayerState>,
    obstacles: List<ArenaObstacle>,
    beacon: ArenaBeacon,
    accent: Color,
) {
    val mapSize = 96.dp.toPx()
    val left = 16.dp.toPx()
    val top = 56.dp.toPx()
    val halfWorld = 26f
    val scale = mapSize / (halfWorld * 2f)

    fun toMapX(wx: Float): Float = left + mapSize * 0.5f + wx * scale
    fun toMapY(wz: Float): Float = top + mapSize * 0.5f - wz * scale

    // Radar backdrop & border
    drawRect(Color(0xB8050A14), Offset(left, top), androidx.compose.ui.geometry.Size(mapSize, mapSize))
    drawRect(accent.copy(alpha = 0.7f), Offset(left, top), androidx.compose.ui.geometry.Size(mapSize, mapSize), style = Stroke(2f))

    // Draw every solid wall block so player can see cover & flank routes!
    obstacles.forEach { obs ->
        val rx = toMapX(obs.x - obs.width * 0.5f)
        val ry = toMapY(obs.z + obs.depth * 0.5f)
        val rw = (obs.width * scale).coerceAtLeast(2.5f)
        val rh = (obs.depth * scale).coerceAtLeast(2.5f)
        drawRect(
            color = if (obs.isSolidWall) Color(0xCC5B7FA8) else BeaconGold.copy(alpha = 0.75f),
            topLeft = Offset(rx, ry),
            size = androidx.compose.ui.geometry.Size(rw, rh),
        )
    }

    // Center Energy Beacon
    drawCircle(BeaconGold.copy(alpha = 0.85f), radius = 3.5.dp.toPx(), center = Offset(toMapX(beacon.x), toMapY(beacon.z)))

    // Enemies & Allies
    players.filter { it.isAlive && it.id != localPlayer?.id }.forEach { other ->
        drawCircle(
            color = other.teamRingColor(),
            radius = 3.2.dp.toPx(),
            center = Offset(toMapX(other.x), toMapY(other.z)),
        )
    }

    // Local player arrow / look line
    if (localPlayer != null) {
        val lx = toMapX(localPlayer.x)
        val ly = toMapY(localPlayer.z)
        val yawRad = Math.toRadians(camYawDeg.toDouble())
        val lookX = lx + sin(yawRad).toFloat() * 11.dp.toPx()
        val lookY = ly - cos(yawRad).toFloat() * 11.dp.toPx()
        drawLine(AlphaCyan.copy(alpha = 0.85f), Offset(lx, ly), Offset(lookX, lookY), strokeWidth = 2f)
        drawCircle(HealthGreen, radius = 3.8.dp.toPx(), center = Offset(lx, ly))
    }
}

private fun DrawScope.drawTargetingReticle(
    cx: Float,
    cy: Float,
    hitmarkerAlpha: Float,
    hitmarkerIsCrit: Boolean,
) {
    val gap = 11.dp.toPx()
    val len = 10.dp.toPx()
    val color = AlphaCyan.copy(alpha = 0.9f)
    drawLine(color, Offset(cx - gap - len, cy), Offset(cx - gap, cy), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
    drawLine(color, Offset(cx + gap, cy), Offset(cx + gap + len, cy), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
    drawLine(color, Offset(cx, cy - gap - len), Offset(cx, cy - gap), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
    drawLine(color, Offset(cx, cy + gap), Offset(cx, cy + gap + len), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
    drawCircle(InkPrimary, radius = 2.2.dp.toPx(), center = Offset(cx, cy))

    if (hitmarkerAlpha > 0.05f) {
        val hm = (if (hitmarkerIsCrit) BeaconGold else OmegaCoral).copy(alpha = hitmarkerAlpha)
        val inner = 6.dp.toPx()
        val outer = (if (hitmarkerIsCrit) 22.dp else 16.dp).toPx()
        drawLine(hm, Offset(cx - outer, cy - outer), Offset(cx - inner, cy - inner), 3.2.dp.toPx(), cap = StrokeCap.Round)
        drawLine(hm, Offset(cx + outer, cy - outer), Offset(cx + inner, cy - inner), 3.2.dp.toPx(), cap = StrokeCap.Round)
        drawLine(hm, Offset(cx - outer, cy + outer), Offset(cx - inner, cy + inner), 3.2.dp.toPx(), cap = StrokeCap.Round)
        drawLine(hm, Offset(cx + outer, cy + outer), Offset(cx + inner, cy + inner), 3.2.dp.toPx(), cap = StrokeCap.Round)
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
