package com.example.manager

import com.example.model.ArenaBeacon
import com.example.model.ArenaObstacle
import com.example.model.CharacterAppearance
import com.example.model.FloatingHitText
import com.example.model.GameMode
import com.example.model.HairStyle
import com.example.model.HitZone
import com.example.model.KillFeedEntry
import com.example.model.MatchResultSummary
import com.example.model.OutfitStyle
import com.example.model.PlayerActionAnim
import com.example.model.PlayerState
import com.example.model.ProjectileState
import com.example.model.Team
import java.util.UUID
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

data class SimulationStepResult(
    val players: List<PlayerState>,
    val beacon: ArenaBeacon,
    val projectiles: List<ProjectileState>,
    val hitTexts: List<FloatingHitText>,
    val killFeed: List<KillFeedEntry>,
    val alphaScore: Int,
    val omegaScore: Int,
    val localHitConfirmed: Boolean,
    val localHitWasCrit: Boolean,
    val localTookDamage: Boolean,
    val matchEnded: Boolean,
    val waveNumber: Int = 1,
    val waveKillsRemaining: Int = 0,
    val totalWaveKills: Int = 0,
    val isBehindCover: Boolean = false,
    val newWaveBanner: String? = null,
    val soloLivesRemaining: Int = PlayerState.SOLO_MAX_LIVES,
    val isSoloGameOver: Boolean = false,
    val soloPlayerDied: Boolean = false,
    val threatLevel: Int = 1,
    val aiDamageCurrent: Int = 14,
    val reinforcementSpawned: Boolean = false,
    val nextReinforceTimerSec: Float = 18f,
    val isBossLevel: Boolean = false,
    val isFinalBossVictory: Boolean = false,
    val bossDefeatedThisStep: Boolean = false,
)

/**
 * Authoritative big-arena layout (52m x 52m with 18 solid tactical cover walls),
 * anatomical Head/Body/Arm/Leg hitboxes, line-of-sight cover checks,
 * active attacking anime AI fighters, and gradual wave escalation!
 */
class MatchManager(
    private val healthManager: HealthManager,
    private val teamManager: TeamManager,
) {
    private val aiNames = listOf(
        "AKIRA", "VALK-7", "KAGE", "RYUJI", "SORA",
        "NOVA", "ZERO", "REN", "HANA", "KAI",
    )

    companion object {
        const val MAX_SOLO_LEVEL = 100

        fun isBossLevel(level: Int): Boolean = level in 1..MAX_SOLO_LEVEL && level % 5 == 0
        fun isFinalBossLevel(level: Int): Boolean = level >= MAX_SOLO_LEVEL

        fun hitsObstacleStatic(x: Float, y: Float, z: Float, obstacles: List<ArenaObstacle>): Boolean {
            for (obs in obstacles) {
                if (y <= obs.height &&
                    abs(x - obs.x) <= obs.width * 0.5f &&
                    abs(z - obs.z) <= obs.depth * 0.5f
                ) {
                    return true
                }
            }
            return false
        }

        /**
         * Public static line-of-sight helper shared by simulation AND 3D renderer
         * so solid walls strictly hide enemies & projectiles behind them!
         */
        fun hasLineOfSightStatic(
            x1: Float, y1: Float, z1: Float,
            x2: Float, y2: Float, z2: Float,
            obstacles: List<ArenaObstacle>,
        ): Boolean {
            val dist = hypot((x2 - x1).toDouble(), (z2 - z1).toDouble()).toFloat()
            val steps = (dist / 0.40f).toInt().coerceIn(6, 72)
            for (s in 1 until steps) {
                val t = s.toFloat() / steps
                val sx = x1 + (x2 - x1) * t
                val sy = y1 + (y2 - y1) * t
                val sz = z1 + (z2 - z1) * t
                if (hitsObstacleStatic(sx, sy, sz, obstacles)) return false
            }
            return true
        }
    }

    /**
     * 18 spacious, symmetrical solid walls & bunkers across the 52m x 52m arena
     * so players can genuinely hide, peek, flank, and dodge enemy shots.
     */
    fun buildDefaultObstacles(): List<ArenaObstacle> = listOf(
        // Spawn base tall cover walls (Alpha South & Omega North)
        ArenaObstacle("wall_alpha_center", 0f, -15.5f, 6.2f, 2.9f, 1.3f, Team.ALPHA, true),
        ArenaObstacle("wall_alpha_left", -9.5f, -12.5f, 4.6f, 3.0f, 1.2f, Team.ALPHA, true),
        ArenaObstacle("wall_alpha_right", 9.5f, -12.5f, 4.6f, 3.0f, 1.2f, Team.ALPHA, true),

        ArenaObstacle("wall_omega_center", 0f, 15.5f, 6.2f, 2.9f, 1.3f, Team.OMEGA, true),
        ArenaObstacle("wall_omega_left", -9.5f, 12.5f, 4.6f, 3.0f, 1.2f, Team.OMEGA, true),
        ArenaObstacle("wall_omega_right", 9.5f, 12.5f, 4.6f, 3.0f, 1.2f, Team.OMEGA, true),

        // Mid-lane L-bunkers for intense peek-and-shoot duels
        ArenaObstacle("wall_mid_nw_h", -8.0f, 5.5f, 5.2f, 2.6f, 1.1f, Team.UNASSIGNED, true),
        ArenaObstacle("wall_mid_nw_v", -10.2f, 3.0f, 1.1f, 2.6f, 4.5f, Team.UNASSIGNED, true),

        ArenaObstacle("wall_mid_ne_h", 8.0f, 5.5f, 5.2f, 2.6f, 1.1f, Team.UNASSIGNED, true),
        ArenaObstacle("wall_mid_ne_v", 10.2f, 3.0f, 1.1f, 2.6f, 4.5f, Team.UNASSIGNED, true),

        ArenaObstacle("wall_mid_sw_h", -8.0f, -5.5f, 5.2f, 2.6f, 1.1f, Team.UNASSIGNED, true),
        ArenaObstacle("wall_mid_sw_v", -10.2f, -3.0f, 1.1f, 2.6f, 4.5f, Team.UNASSIGNED, true),

        ArenaObstacle("wall_mid_se_h", 8.0f, -5.5f, 5.2f, 2.6f, 1.1f, Team.UNASSIGNED, true),
        ArenaObstacle("wall_mid_se_v", 10.2f, -3.0f, 1.1f, 2.6f, 4.5f, Team.UNASSIGNED, true),

        // Outer flank sniper walls
        ArenaObstacle("wall_flank_west", -18.5f, 0f, 1.6f, 3.4f, 8.5f, Team.UNASSIGNED, true),
        ArenaObstacle("wall_flank_east", 18.5f, 0f, 1.6f, 3.4f, 8.5f, Team.UNASSIGNED, true),

        // Low crouch/peek cover flanking the central Energy Beacon
        ArenaObstacle("cover_beacon_w", -4.2f, 0f, 1.0f, 1.35f, 3.4f, Team.UNASSIGNED, false),
        ArenaObstacle("cover_beacon_e", 4.2f, 0f, 1.0f, 1.35f, 3.4f, Team.UNASSIGNED, false),
    )

    fun waveEnemyCount(waveNumber: Int): Int = (waveNumber + 1).coerceIn(2, 10)

    /**
     * Threat level rises gradually both with elapsed survival time (every 25s)
     * and wave progression, scaling enemy count and attack intensity together.
     */
    fun computeThreatLevel(elapsedSec: Float, waveNumber: Int): Int {
        val timeSteps = (elapsedSec.coerceAtLeast(0f) / 25f).toInt()
        val waveSteps = (waveNumber - 1).coerceAtLeast(0)
        return (1 + maxOf(timeSteps, waveSteps)).coerceIn(1, 10)
    }

    /**
     * Simultaneous enemy cap grows over time (every 20s adds +1 enemy) and with waves, up to 12.
     */
    fun maxActiveEnemies(elapsedSec: Float, waveNumber: Int): Int {
        val byTime = 2 + (elapsedSec.coerceAtLeast(0f) / 20f).toInt()
        return maxOf(waveEnemyCount(waveNumber), byTime).coerceIn(2, 12)
    }

    fun aiAttackDamage(threatLevel: Int): Int = (14 + (threatLevel - 1) * 3).coerceIn(14, 38)

    fun aiFireCooldownSec(threatLevel: Int): Float =
        (2.25f - (threatLevel - 1) * 0.20f).coerceAtLeast(0.55f)

    fun aiMoveSpeed(threatLevel: Int): Float =
        (2.8f + (threatLevel - 1) * 0.30f).coerceAtMost(5.5f)

    fun aiProjectileSpeed(threatLevel: Int): Float =
        (17f + (threatLevel - 1) * 1.35f).coerceAtMost(29f)

    fun aiAimSpreadDeg(threatLevel: Int): Float =
        (11.0f - (threatLevel - 1) * 0.95f).coerceAtLeast(2.5f)

    fun enemyReinforceIntervalSec(threatLevel: Int): Float =
        (18f - (threatLevel - 1) * 0.85f).coerceAtLeast(10f)

    fun buildWaveEnemies(
        waveNumber: Int,
        existingIds: Set<String> = emptySet(),
        elapsedSec: Float = 0f,
    ): List<PlayerState> {
        val count = maxActiveEnemies(elapsedSec, waveNumber)
        val threat = computeThreatLevel(elapsedSec, waveNumber)
        val baseFireCd = aiFireCooldownSec(threat)
        val outfits = OutfitStyle.entries
        val hairs = HairStyle.entries

        return (0 until count).map { idx ->
            val angle = (idx.toFloat() / count) * Math.PI.toFloat() * 1.4f - (Math.PI.toFloat() * 0.7f)
            val radius = 16.5f + (idx % 2) * 3.5f
            val sx = (sin(angle) * radius).coerceIn(-21f, 21f)
            val sz = (cos(angle) * radius * 0.7f + 10.5f).coerceIn(6f, 22f)
            var id = "AI-W$waveNumber-$idx"
            if (id in existingIds) id += "-${Random.nextInt(10, 99)}"

            PlayerState(
                id = id,
                name = aiNames[(idx + waveNumber) % aiNames.size],
                team = Team.OMEGA,
                x = sx,
                y = 0f,
                z = sz,
                yaw = 180f,
                health = PlayerState.MAX_HEALTH,
                isTargetDrone = true,
                appearance = CharacterAppearance(
                    outfit = outfits[(idx + waveNumber) % outfits.size],
                    hairStyle = hairs[(idx * 2 + waveNumber) % hairs.size],
                    suitColorIndex = (idx + waveNumber) % CharacterAppearance.SUIT_PALETTE.size,
                    accentColorIndex = (idx * 3 + 1) % CharacterAppearance.ACCENT_PALETTE.size,
                    skinToneIndex = idx % CharacterAppearance.SKIN_PALETTE.size,
                ),
                aiFireCooldownSec = baseFireCd + idx * 0.28f,
                aiStrafeDir = if (idx % 2 == 0) 1f else -1f,
                aiStrafeTimerSec = 1.2f + (idx % 3) * 0.5f,
            )
        }.let { minions ->
            if (!isBossLevel(waveNumber)) {
                minions
            } else {
                val finalBoss = isFinalBossLevel(waveNumber)
                val bossHp = if (finalBoss) 2400 else 420 + waveNumber * 14
                val bossTitle = if (finalBoss) "LVL 100 OVERLORD" else "LV.$waveNumber LEADER"
                val bossName = if (finalBoss) "APEX OVERLORD" else "${aiNames[waveNumber % aiNames.size]} LEADER"
                val boss = PlayerState(
                    id = if (finalBoss) "BOSS-100" else "BOSS-L$waveNumber",
                    name = bossName,
                    team = Team.OMEGA,
                    x = 0f,
                    y = 0f,
                    z = 19.5f,
                    yaw = 180f,
                    health = bossHp,
                    maxHealth = bossHp,
                    isTargetDrone = true,
                    isBoss = true,
                    isFinalBoss = finalBoss,
                    bossScale = if (finalBoss) 1.95f else 1.55f,
                    bossTitle = bossTitle,
                    appearance = CharacterAppearance(
                        outfit = if (finalBoss) OutfitStyle.MECHA else OutfitStyle.RONIN,
                        hairStyle = if (finalBoss) HairStyle.CROWN else HairStyle.HORNS,
                        suitColorIndex = if (finalBoss) 7 else 2, // Onyx / Crimson Boss Armor
                        accentColorIndex = if (finalBoss) 2 else 1, // Gold / Flame Red glow
                        skinToneIndex = 1,
                    ),
                    aiFireCooldownSec = if (finalBoss) 0.75f else (1.35f - (waveNumber / 25f) * 0.25f).coerceAtLeast(0.75f),
                    aiStrafeDir = 1f,
                    aiStrafeTimerSec = 1.6f,
                )
                val escortCap = if (finalBoss) 2 else (1 + waveNumber / 25).coerceAtMost(3)
                listOf(boss) + minions.take(escortCap)
            }
        }
    }

    private fun buildReinforcementEnemy(
        waveNumber: Int,
        threatLevel: Int,
        existingIds: Set<String>,
        localPlayer: PlayerState?,
    ): PlayerState {
        val outfits = OutfitStyle.entries
        val hairs = HairStyle.entries
        val spawnZ = if ((localPlayer?.z ?: 0f) > 0f) -20.5f else 20.5f
        val spawnX = (Random.nextFloat() * 34f - 17f).coerceIn(-20f, 20f)
        val seed = existingIds.size + waveNumber + threatLevel
        var id = "AI-R$threatLevel-${Random.nextInt(100, 999)}"
        while (id in existingIds) id = "AI-R$threatLevel-${Random.nextInt(1000, 9999)}"

        return PlayerState(
            id = id,
            name = aiNames[seed % aiNames.size],
            team = Team.OMEGA,
            x = spawnX,
            y = 0f,
            z = spawnZ,
            yaw = if (spawnZ > 0f) 180f else 0f,
            health = PlayerState.MAX_HEALTH,
            isTargetDrone = true,
            appearance = CharacterAppearance(
                outfit = outfits[seed % outfits.size],
                hairStyle = hairs[(seed * 2) % hairs.size],
                suitColorIndex = seed % CharacterAppearance.SUIT_PALETTE.size,
                accentColorIndex = (seed * 3 + 1) % CharacterAppearance.ACCENT_PALETTE.size,
                skinToneIndex = seed % CharacterAppearance.SKIN_PALETTE.size,
            ),
            aiFireCooldownSec = aiFireCooldownSec(threatLevel) + 0.35f,
            aiStrafeDir = if (seed % 2 == 0) 1f else -1f,
            aiStrafeTimerSec = 1.1f + Random.nextFloat() * 0.8f,
        )
    }

    /**
     * Checks whether a solid wall blocks direct line of sight between two 3D points.
     */
    fun hasLineOfSight(
        x1: Float, y1: Float, z1: Float,
        x2: Float, y2: Float, z2: Float,
        obstacles: List<ArenaObstacle>,
    ): Boolean = hasLineOfSightStatic(x1, y1, z1, x2, y2, z2, obstacles)

    fun isPointBehindCover(
        localPlayer: PlayerState,
        players: List<PlayerState>,
        obstacles: List<ArenaObstacle>,
    ): Boolean {
        val enemies = players.filter { it.isAlive && it.team != localPlayer.team }
        if (enemies.isEmpty()) return false
        val nearest = enemies.minByOrNull {
            hypot((it.x - localPlayer.x).toDouble(), (it.z - localPlayer.z).toDouble())
        } ?: return false
        return !hasLineOfSight(
            nearest.x, 1.35f, nearest.z,
            localPlayer.x, 1.35f, localPlayer.z,
            obstacles,
        )
    }

    /**
     * Anatomical hitbox zones scaled smoothly for giant Boss Anime Leaders!
     * - HEAD: 200 HP instant KO on normal enemies (240 dmg on Bosses)
     * - BODY: 30 HP
     * - ARM / HAND: 25 HP
     * - LEG / FOOT: 25 HP
     */
    fun classifyHitZone(px: Float, py: Float, pz: Float, target: PlayerState): HitZone? {
        val s = target.bossScale.coerceIn(1f, 2.1f)
        val dx = px - target.x
        val dz = pz - target.z
        val horizDist = hypot(dx.toDouble(), dz.toDouble()).toFloat()

        val yawRad = Math.toRadians(target.yaw.toDouble())
        val rightX = cos(yawRad).toFloat()
        val rightZ = -sin(yawRad).toFloat()
        val forwardX = sin(yawRad).toFloat()
        val forwardZ = cos(yawRad).toFloat()

        val lateralOffset = abs(dx * rightX + dz * rightZ)
        val depthOffset = abs(dx * forwardX + dz * forwardZ)

        if (py in (1.56f * s)..(2.22f * s) && horizDist <= 0.36f * s) return HitZone.HEAD
        if (py in (0.86f * s)..(1.56f * s) && lateralOffset <= 0.28f * s && depthOffset <= 0.42f * s) return HitZone.BODY
        if (py in (0.84f * s)..(1.56f * s) && lateralOffset in (0.28f * s)..(0.82f * s) && depthOffset <= 0.45f * s) return HitZone.ARM
        if (py in 0.0f..(0.86f * s) && horizDist <= 0.52f * s) return HitZone.LEG
        return null
    }

    fun spawnProjectile(shooter: PlayerState, isPulse: Boolean, customSpeed: Float? = null): ProjectileState {
        val yawRad = Math.toRadians(shooter.yaw.toDouble())
        val pitchRad = Math.toRadians(shooter.pitch.toDouble())
        val speed = customSpeed ?: if (isPulse) 22f else 31f
        val dirX = (sin(yawRad) * cos(pitchRad)).toFloat()
        val dirY = sin(pitchRad).toFloat()
        val dirZ = (cos(yawRad) * cos(pitchRad)).toFloat()

        return ProjectileState(
            id = UUID.randomUUID().toString().take(8),
            ownerId = shooter.id,
            team = shooter.team,
            x = shooter.x + dirX * 0.9f,
            y = ARManager.CAMERA_EYE_HEIGHT - 0.06f + dirY * 0.9f,
            z = shooter.z + dirZ * 0.9f,
            vx = dirX * speed,
            vy = dirY * speed,
            vz = dirZ * speed,
            isPulse = isPulse,
            lifeSec = if (isPulse) 1.5f else 1.45f,
        )
    }

    fun stepSimulation(
        mode: GameMode,
        localPlayerId: String,
        players: List<PlayerState>,
        obstacles: List<ArenaObstacle>,
        beacon: ArenaBeacon,
        projectiles: List<ProjectileState>,
        hitTexts: List<FloatingHitText>,
        killFeed: List<KillFeedEntry>,
        deltaSec: Float,
        timeRemainingSec: Int,
        elapsedSec: Float,
        isSoloWaveMode: Boolean = false,
        waveNumber: Int = 1,
        waveKillsRemaining: Int = 0,
        totalWaveKills: Int = 0,
        soloLivesRemaining: Int = PlayerState.SOLO_MAX_LIVES,
        reinforceTimerSec: Float = 18f,
    ): SimulationStepResult {
        val updatedPlayers = players.toMutableList()
        val spawnedAiProjectiles = mutableListOf<ProjectileState>()
        val survivingProjectiles = mutableListOf<ProjectileState>()
        val nextHitTexts = hitTexts.mapNotNull { ht ->
            val left = ht.lifeSec - deltaSec
            if (left <= 0f) null else ht.copy(y = ht.y + deltaSec * 0.95f, lifeSec = left)
        }.toMutableList()
        val nextKillFeed = killFeed.filter { System.currentTimeMillis() - it.createdAtMs < 6000L }
            .toMutableList()

        var localHit = false
        var localCrit = false
        var localDamaged = false
        var nextWave = waveNumber
        var nextWaveKillsLeft = waveKillsRemaining
        var nextTotalWaveKills = totalWaveKills
        var nextSoloLives = soloLivesRemaining.coerceAtLeast(0)
        var soloGameOver = isSoloWaveMode && nextSoloLives <= 0
        var soloPlayerDied = false
        var reinforcementSpawned = false
        var nextReinforceTimer = reinforceTimerSec
        var waveBanner: String? = null

        val threatLevel = if (isSoloWaveMode) computeThreatLevel(elapsedSec, waveNumber) else 1
        val currentAiDamage = aiAttackDamage(threatLevel)

        val localTarget = updatedPlayers.firstOrNull { it.id == localPlayerId }

        // ─── Active Attacking Anime AI Behavior (Peek, Flank, Chase & Fire!) ──
        for (i in updatedPlayers.indices) {
            val p = updatedPlayers[i]
            if (p.isTargetDrone && p.isAlive && localTarget != null) {
                val dx = localTarget.x - p.x
                val dz = localTarget.z - p.z
                val dist = hypot(dx.toDouble(), dz.toDouble()).toFloat().coerceAtLeast(0.01f)
                val targetYaw = Math.toDegrees(atan2(dx.toDouble(), dz.toDouble())).toFloat()

                val canSee = localTarget.isAlive && hasLineOfSight(
                    p.x, 1.45f, p.z,
                    localTarget.x, 1.45f, localTarget.z,
                    obstacles,
                )

                // Strafe direction switching so enemies move organically around walls
                var strafeTimer = p.aiStrafeTimerSec - deltaSec
                var strafeDir = p.aiStrafeDir
                if (strafeTimer <= 0f) {
                    strafeDir = -strafeDir
                    strafeTimer = if (canSee) 1.5f + Random.nextFloat() * 1.4f else 1.1f + Random.nextFloat() * 0.9f
                }

                // Movement speed scales up gradually with elapsed time & wave threat level
                val aiSpeed = aiMoveSpeed(threatLevel)
                val dirX = dx / dist
                val dirZ = dz / dist
                val perpX = -dirZ * strafeDir
                val perpZ = dirX * strafeDir

                val forwardWeight = when {
                    !canSee -> 0.55f // Flank diagonally toward player when wall blocks sight
                    dist > 14f -> 0.72f
                    dist < 7.5f -> -0.35f
                    else -> 0.1f
                }
                val strafeWeight = if (canSee) 0.65f else 0.92f
                val stepX = (dirX * forwardWeight + perpX * strafeWeight) * aiSpeed * deltaSec
                val stepZ = (dirZ * forwardWeight + perpZ * strafeWeight) * aiSpeed * deltaSec

                var nx = p.x
                var nz = p.z
                val candX = (p.x + stepX).coerceIn(-PlayerManager.ARENA_HALF_EXTENT + 1f, PlayerManager.ARENA_HALF_EXTENT - 1f)
                if (!collidesWithObstacle(candX, p.z, obstacles, 0.62f)) nx = candX
                val candZ = (p.z + stepZ).coerceIn(-PlayerManager.ARENA_HALF_EXTENT + 1f, PlayerManager.ARENA_HALF_EXTENT - 1f)
                if (!collidesWithObstacle(nx, candZ, obstacles, 0.62f)) nz = candZ

                val moved = hypot((nx - p.x).toDouble(), (nz - p.z).toDouble()) > 0.004
                var fireCd = p.aiFireCooldownSec - deltaSec
                var nextAnim = if (p.animTimer > 0f) p.animState else if (moved) PlayerActionAnim.MOVE else PlayerActionAnim.IDLE
                var nextAnimTimer = p.animTimer

                // Fire at player faster, harder, and more accurately as time & threat increase!
                val detectRange = (28f + threatLevel * 1.8f).coerceAtMost(44f)
                if (canSee && localTarget.isAlive && fireCd <= 0f && dist < detectRange) {
                    val spreadDeg = aiAimSpreadDeg(threatLevel)
                    val aimSpreadYaw = (Random.nextFloat() - 0.5f) * spreadDeg
                    val aimPitch = (Random.nextFloat() - 0.55f) * 6f
                    val firedFrom = p.copy(
                        x = nx,
                        z = nz,
                        yaw = targetYaw + aimSpreadYaw,
                        pitch = aimPitch,
                    )
                    spawnedAiProjectiles.add(
                        spawnProjectile(
                            shooter = firedFrom,
                            isPulse = false,
                            customSpeed = aiProjectileSpeed(threatLevel),
                        ),
                    )
                    nextAnim = PlayerActionAnim.FIRE
                    nextAnimTimer = 0.25f
                    fireCd = aiFireCooldownSec(threatLevel) + Random.nextFloat() * 0.45f
                }

                updatedPlayers[i] = p.copy(
                    x = nx,
                    z = nz,
                    yaw = targetYaw,
                    animState = nextAnim,
                    animTimer = nextAnimTimer,
                    aiFireCooldownSec = fireCd,
                    aiStrafeDir = strafeDir,
                    aiStrafeTimerSec = strafeTimer,
                )
            } else if (!p.isAlive) {
                val (sx, sz, syaw) = teamManager.computeSpawnPose(p.team, i)
                updatedPlayers[i] = if (p.isTargetDrone) {
                    if (isSoloWaveMode) {
                        // In Wave Mode, enemies wait for next wave instead of instant respawn
                        p
                    } else {
                        healthManager.stepRespawn(p, deltaSec, p.x, p.z, 180f)
                    }
                } else if (isSoloWaveMode && p.id == localPlayerId && nextSoloLives <= 0) {
                    // Out of lives in Single Play — stay eliminated for Game Over
                    p
                } else {
                    healthManager.stepRespawn(p, deltaSec, sx, sz, syaw)
                }
            }
        }

        // Advance existing + newly fired AI projectiles with sub-step wall & hitbox sweep
        val allProjectiles = projectiles + spawnedAiProjectiles
        for (pr in allProjectiles) {
            val steps = 3
            val subDt = deltaSec / steps
            var px = pr.x
            var py = pr.y
            var pz = pr.z
            val nLife = pr.lifeSec - deltaSec
            var consumed = false

            if (nLife <= 0f || abs(px) > PlayerManager.ARENA_HALF_EXTENT + 2.5f ||
                abs(pz) > PlayerManager.ARENA_HALF_EXTENT + 2.5f || py < 0f || py > 6f
            ) {
                continue
            }

            for (s in 0 until steps) {
                px += pr.vx * subDt
                py += pr.vy * subDt
                pz += pr.vz * subDt

                // Solid walls STOP all shots so hiding behind walls ("deyal") truly protects you!
                if (hitsObstacle(px, py, pz, obstacles)) {
                    consumed = true
                    break
                }

                for (i in updatedPlayers.indices) {
                    val target = updatedPlayers[i]
                    if (!target.isAlive || target.id == pr.ownerId || target.team == pr.team) continue

                    val zone = if (pr.isPulse) {
                        val horiz = hypot((px - target.x).toDouble(), (pz - target.z).toDouble()).toFloat()
                        if (horiz <= 1.25f && py in 0.1f..2.2f) {
                            if (py >= 1.58f) HitZone.HEAD else HitZone.BODY
                        } else null
                    } else {
                        classifyHitZone(px, py, pz, target)
                    }

                    if (zone != null) {
                        val shooterObj = updatedPlayers.firstOrNull { it.id == pr.ownerId }
                        val shooterIsAi = shooterObj?.isTargetDrone == true
                        val shooterIsBoss = shooterObj?.isBoss == true
                        val resolvedZone = if (shooterIsAi && zone == HitZone.HEAD) HitZone.BODY else zone
                        val bossDmg = when {
                            shooterIsBoss && shooterObj?.isFinalBoss == true -> (currentAiDamage * 1.45f).toInt()
                            shooterIsBoss -> (currentAiDamage * 1.25f).toInt()
                            else -> currentAiDamage
                        }
                        val overrideDmg = when {
                            shooterIsAi -> bossDmg
                            target.isBoss && resolvedZone == HitZone.HEAD -> if (target.isFinalBoss) 260 else 220
                            else -> null
                        }
                        val dmgResult = healthManager.applyZoneDamage(target, resolvedZone, overrideDmg)
                        updatedPlayers[i] = dmgResult.updatedVictim

                        if (pr.ownerId == localPlayerId) {
                            localHit = true
                            if (resolvedZone == HitZone.HEAD) localCrit = true
                        }
                        if (target.id == localPlayerId) localDamaged = true

                        val label = when {
                            resolvedZone == HitZone.HEAD -> "HEADSHOT -${dmgResult.appliedDamage}!"
                            dmgResult.absorbedByShield -> "SHIELD ${resolvedZone.label} -${dmgResult.appliedDamage}"
                            else -> "${resolvedZone.label} -${dmgResult.appliedDamage}"
                        }
                        nextHitTexts.add(
                            0,
                            FloatingHitText(
                                id = UUID.randomUUID().toString().take(6),
                                x = target.x,
                                y = (if (resolvedZone == HitZone.HEAD) 2.25f else 1.55f) * target.bossScale,
                                z = target.z,
                                text = label,
                                isCrit = resolvedZone == HitZone.HEAD,
                            ),
                        )

                        val shooterIdx = updatedPlayers.indexOfFirst { it.id == pr.ownerId }
                        if (shooterIdx >= 0) {
                            val shooter = updatedPlayers[shooterIdx]
                            val bonusScore = when {
                                dmgResult.eliminated && target.isFinalBoss -> 2000
                                dmgResult.eliminated && target.isBoss -> 500
                                dmgResult.eliminated && resolvedZone == HitZone.HEAD -> 150
                                dmgResult.eliminated -> 100
                                else -> 15
                            }
                            updatedPlayers[shooterIdx] = shooter.copy(
                                score = shooter.score + bonusScore,
                                kills = if (dmgResult.eliminated) shooter.kills + 1 else shooter.kills,
                            )
                            if (dmgResult.eliminated) {
                                if (isSoloWaveMode && target.isTargetDrone) {
                                    nextTotalWaveKills++
                                    nextWaveKillsLeft = (nextWaveKillsLeft - 1).coerceAtLeast(0)
                                } else if (isSoloWaveMode && target.id == localPlayerId) {
                                    nextSoloLives = (nextSoloLives - 1).coerceAtLeast(0)
                                    soloPlayerDied = true
                                    if (nextSoloLives <= 0) {
                                        soloGameOver = true
                                    }
                                }
                                nextKillFeed.add(
                                    0,
                                    KillFeedEntry(
                                        id = UUID.randomUUID().toString().take(6),
                                        killerName = shooter.name,
                                        killerTeam = shooter.team,
                                        victimName = target.name,
                                        victimTeam = target.team,
                                        method = if (target.isBoss) "BOSS KO" else resolvedZone.label,
                                    ),
                                )
                            }
                        }

                        consumed = true
                        break
                    }
                }
                if (consumed) break
            }

            if (!consumed) {
                survivingProjectiles.add(pr.copy(x = px, y = py, z = pz, lifeSec = nLife))
            }
        }

        // Gradual 1..100 Level Campaign + Big Anime Boss every 5 Levels + Level 100 Final Boss!
        var isFinalVictory = false
        var bossClearedThisStep = false
        if (isSoloWaveMode && !soloGameOver) {
            val aliveEnemies = updatedPlayers.count { it.isTargetDrone && it.isAlive }
            if (aliveEnemies == 0) {
                if (isBossLevel(nextWave)) bossClearedThisStep = true
                if (isFinalBossLevel(nextWave)) {
                    isFinalVictory = true
                    waveBanner = "CHAMPION! LEVEL 100 BOSS DEFEATED!"
                } else {
                    nextWave = (nextWave + 1).coerceAtMost(MAX_SOLO_LEVEL)
                    val existingIds = updatedPlayers.map { it.id }.toSet()
                    updatedPlayers.removeAll { it.isTargetDrone }
                    val newWave = buildWaveEnemies(nextWave, existingIds, elapsedSec)
                    updatedPlayers.addAll(newWave)
                    nextWaveKillsLeft = newWave.size
                    val nextThreat = computeThreatLevel(elapsedSec, nextWave)
                    nextReinforceTimer = enemyReinforceIntervalSec(nextThreat)
                    waveBanner = when {
                        isFinalBossLevel(nextWave) -> "LEVEL 100 FINAL BOSS: APEX OVERLORD!"
                        isBossLevel(nextWave) -> "BOSS LEVEL $nextWave! BIG ANIME LEADER!"
                        else -> "LEVEL $nextWave • ${newWave.size} ANIME ENEMIES!"
                    }
                    // Tactical heal between levels (+50 HP after boss, +40 HP regular)
                    val localIdx = updatedPlayers.indexOfFirst { it.id == localPlayerId }
                    if (localIdx >= 0 && updatedPlayers[localIdx].isAlive) {
                        updatedPlayers[localIdx] = healthManager.heal(
                            updatedPlayers[localIdx],
                            if (bossClearedThisStep) 80 else 40,
                        )
                    }
                }
            } else {
                // Over time, fresh attacking enemies keep arriving up to maxActiveEnemies
                nextReinforceTimer -= deltaSec
                if (nextReinforceTimer <= 0f && !isFinalBossLevel(nextWave)) {
                    val targetCap = maxActiveEnemies(elapsedSec, nextWave)
                    if (aliveEnemies < targetCap) {
                        val existingIds = updatedPlayers.map { it.id }.toSet()
                        val reinforcement = buildReinforcementEnemy(nextWave, threatLevel, existingIds, localTarget)
                        updatedPlayers.add(reinforcement)
                        nextWaveKillsLeft++
                        reinforcementSpawned = true
                        waveBanner = "REINFORCEMENT! LV.$threatLevel • DMG $currentAiDamage"
                    }
                    nextReinforceTimer = enemyReinforceIntervalSec(threatLevel)
                }
            }
        }

        // Energy Beacon control
        val inZone = updatedPlayers.filter {
            it.isAlive && hypot((it.x - beacon.x).toDouble(), (it.z - beacon.z).toDouble()) <= beacon.radius
        }
        val alphaIn = inZone.count { it.team == Team.ALPHA }
        val omegaIn = inZone.count { it.team == Team.OMEGA }
        var nextProgress = beacon.captureProgress
        var nextOwner = beacon.ownerTeam
        var capturingId: String? = null

        if (alphaIn > 0 && omegaIn == 0) {
            nextProgress = (nextProgress + deltaSec * 0.35f).coerceIn(-1f, 1f)
            capturingId = inZone.first().id
            if (nextProgress >= 1f && nextOwner != Team.ALPHA) {
                nextOwner = Team.ALPHA
                awardCaptureBonus(updatedPlayers, capturingId)
            }
        } else if (omegaIn > 0 && alphaIn == 0) {
            nextProgress = (nextProgress - deltaSec * 0.35f).coerceIn(-1f, 1f)
            capturingId = inZone.first().id
            if (nextProgress <= -1f && nextOwner != Team.OMEGA) {
                nextOwner = Team.OMEGA
                awardCaptureBonus(updatedPlayers, capturingId)
            }
        }

        val updatedBeacon = beacon.copy(
            ownerTeam = nextOwner,
            captureProgress = nextProgress,
            capturingPlayerId = capturingId,
        )

        val (alphaScore, omegaScore) = teamManager.computeTeamScores(updatedPlayers)
        val matchEnded = if (isSoloWaveMode) {
            soloGameOver || isFinalVictory
        } else {
            timeRemainingSec <= 0 || alphaScore >= mode.targetKills || omegaScore >= mode.targetKills
        }

        val behindCover = localTarget?.let { isPointBehindCover(it, updatedPlayers, obstacles) } ?: false

        return SimulationStepResult(
            players = updatedPlayers,
            beacon = updatedBeacon,
            projectiles = survivingProjectiles,
            hitTexts = nextHitTexts.take(16),
            killFeed = nextKillFeed.take(4),
            alphaScore = if (isSoloWaveMode) nextTotalWaveKills else alphaScore,
            omegaScore = omegaScore,
            localHitConfirmed = localHit,
            localHitWasCrit = localCrit,
            localTookDamage = localDamaged,
            matchEnded = matchEnded,
            waveNumber = nextWave,
            waveKillsRemaining = nextWaveKillsLeft,
            totalWaveKills = nextTotalWaveKills,
            isBehindCover = behindCover,
            newWaveBanner = waveBanner,
            soloLivesRemaining = nextSoloLives,
            isSoloGameOver = soloGameOver,
            soloPlayerDied = soloPlayerDied,
            threatLevel = if (isSoloWaveMode) computeThreatLevel(elapsedSec, nextWave) else 1,
            aiDamageCurrent = if (isSoloWaveMode) aiAttackDamage(computeThreatLevel(elapsedSec, nextWave)) else 14,
            reinforcementSpawned = reinforcementSpawned,
            nextReinforceTimerSec = nextReinforceTimer,
            isBossLevel = isSoloWaveMode && isBossLevel(nextWave),
            isFinalBossVictory = isFinalVictory,
            bossDefeatedThisStep = bossClearedThisStep,
        )
    }

    private fun awardCaptureBonus(players: MutableList<PlayerState>, playerId: String) {
        val idx = players.indexOfFirst { it.id == playerId }
        if (idx >= 0) {
            val p = players[idx]
            players[idx] = healthManager.heal(p.copy(score = p.score + 50), 50)
        }
    }

    fun buildSummary(
        mode: GameMode,
        alphaScore: Int,
        omegaScore: Int,
        players: List<PlayerState>,
        timeRemainingSec: Int,
        isSoloMode: Boolean = false,
        isGameOver: Boolean = false,
        isChampionVictory: Boolean = false,
        waveReached: Int = 1,
        soloKills: Int = 0,
        soloScore: Int = 0,
        durationOverrideSec: Int? = null,
        rankUpdateMessage: String? = null,
    ): MatchResultSummary {
        val standings = players.sortedWith(compareByDescending<PlayerState> { it.score }.thenByDescending { it.kills })
        val mvp = standings.firstOrNull()
        val winner = when {
            isChampionVictory -> Team.ALPHA
            isGameOver -> Team.OMEGA
            else -> teamManager.determineWinner(alphaScore, omegaScore)
        }
        return MatchResultSummary(
            winningTeam = winner,
            alphaScore = alphaScore,
            omegaScore = omegaScore,
            durationPlayedSec = durationOverrideSec ?: (mode.durationSeconds - timeRemainingSec).coerceAtLeast(1),
            mode = mode,
            mvpName = mvp?.name ?: "—",
            mvpTeam = mvp?.team ?: Team.ALPHA,
            standings = standings,
            isSoloMode = isSoloMode,
            isGameOver = isGameOver,
            isChampionVictory = isChampionVictory,
            waveReached = waveReached,
            soloKills = soloKills,
            soloScore = soloScore,
            rankUpdateMessage = rankUpdateMessage,
        )
    }

    private fun hitsObstacle(x: Float, y: Float, z: Float, obstacles: List<ArenaObstacle>): Boolean =
        hitsObstacleStatic(x, y, z, obstacles)

    private fun collidesWithObstacle(x: Float, z: Float, obstacles: List<ArenaObstacle>, radius: Float): Boolean {
        for (obs in obstacles) {
            if (abs(x - obs.x) < obs.width * 0.5f + radius &&
                abs(z - obs.z) < obs.depth * 0.5f + radius
            ) {
                return true
            }
        }
        return false
    }
}
