package com.example.manager

import com.example.model.ArenaBeacon
import com.example.model.ArenaObstacle
import com.example.model.FloatingHitText
import com.example.model.GameMode
import com.example.model.KillFeedEntry
import com.example.model.MatchResultSummary
import com.example.model.PlayerState
import com.example.model.ProjectileState
import com.example.model.Team
import java.util.UUID
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

data class SimulationStepResult(
    val players: List<PlayerState>,
    val beacon: ArenaBeacon,
    val projectiles: List<ProjectileState>,
    val hitTexts: List<FloatingHitText>,
    val killFeed: List<KillFeedEntry>,
    val alphaScore: Int,
    val omegaScore: Int,
    val localHitConfirmed: Boolean,
    val localTookDamage: Boolean,
    val matchEnded: Boolean,
)

/**
 * Authoritative arena layout, projectile physics, beacon capture,
 * target drone movement (used exclusively in Calibration Lab), and match completion rules.
 */
class MatchManager(
    private val healthManager: HealthManager,
    private val teamManager: TeamManager,
) {
    fun buildDefaultObstacles(): List<ArenaObstacle> = listOf(
        ArenaObstacle("obs_n_left", -4.4f, 4.8f, 2.1f, 2.1f, 0.9f, Team.OMEGA),
        ArenaObstacle("obs_n_right", 4.4f, 4.8f, 2.1f, 2.1f, 0.9f, Team.OMEGA),
        ArenaObstacle("obs_s_left", -4.4f, -4.8f, 2.1f, 2.1f, 0.9f, Team.ALPHA),
        ArenaObstacle("obs_s_right", 4.4f, -4.8f, 2.1f, 2.1f, 0.9f, Team.ALPHA),
        ArenaObstacle("obs_w_mid", -7.2f, 0f, 1.0f, 2.5f, 3.0f, Team.UNASSIGNED),
        ArenaObstacle("obs_e_mid", 7.2f, 0f, 1.0f, 2.5f, 3.0f, Team.UNASSIGNED),
    )

    fun buildCalibrationDrones(): List<PlayerState> = listOf(
        PlayerState(
            id = "DRONE-1",
            name = "DRONE A1",
            team = Team.OMEGA,
            x = -3.4f,
            y = 0f,
            z = 6.2f,
            yaw = 180f,
            isTargetDrone = true,
        ),
        PlayerState(
            id = "DRONE-2",
            name = "DRONE B2",
            team = Team.OMEGA,
            x = 0f,
            y = 0f,
            z = 8.4f,
            yaw = 180f,
            isTargetDrone = true,
        ),
        PlayerState(
            id = "DRONE-3",
            name = "DRONE C3",
            team = Team.OMEGA,
            x = 3.8f,
            y = 0f,
            z = 5.6f,
            yaw = 180f,
            isTargetDrone = true,
        ),
    )

    fun spawnProjectile(shooter: PlayerState, isPulse: Boolean): ProjectileState {
        val yawRad = Math.toRadians(shooter.yaw.toDouble())
        val pitchRad = Math.toRadians(shooter.pitch.toDouble())
        val speed = if (isPulse) 20f else 28f
        val dirX = (sin(yawRad) * cos(pitchRad)).toFloat()
        val dirY = sin(pitchRad).toFloat()
        val dirZ = (cos(yawRad) * cos(pitchRad)).toFloat()

        return ProjectileState(
            id = UUID.randomUUID().toString().take(8),
            ownerId = shooter.id,
            team = shooter.team,
            x = shooter.x + dirX * 0.9f,
            y = ARManager.CAMERA_EYE_HEIGHT - 0.12f + dirY * 0.9f,
            z = shooter.z + dirZ * 0.9f,
            vx = dirX * speed,
            vy = dirY * speed,
            vz = dirZ * speed,
            isPulse = isPulse,
            lifeSec = if (isPulse) 1.2f else 1.15f,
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
    ): SimulationStepResult {
        val updatedPlayers = players.toMutableList()
        val survivingProjectiles = mutableListOf<ProjectileState>()
        val nextHitTexts = hitTexts.mapNotNull { ht ->
            val left = ht.lifeSec - deltaSec
            if (left <= 0f) null else ht.copy(y = ht.y + deltaSec * 0.9f, lifeSec = left)
        }.toMutableList()
        val nextKillFeed = killFeed.filter { System.currentTimeMillis() - it.createdAtMs < 6000L }
            .toMutableList()

        var localHit = false
        var localDamaged = false

        // Animate calibration target drones gently along lateral sine tracks
        for (i in updatedPlayers.indices) {
            val p = updatedPlayers[i]
            if (p.isTargetDrone && p.isAlive) {
                val baseOffset = when (p.id) {
                    "DRONE-1" -> -3.4f
                    "DRONE-3" -> 3.6f
                    else -> 0f
                }
                val speed = when (p.id) {
                    "DRONE-1" -> 1.1f
                    "DRONE-3" -> 1.4f
                    else -> 0.8f
                }
                val range = if (p.id == "DRONE-2") 2.6f else 1.6f
                updatedPlayers[i] = p.copy(
                    x = baseOffset + sin((elapsedSec * speed).toDouble()).toFloat() * range,
                )
            }
            if (!p.isAlive) {
                val (sx, sz, syaw) = teamManager.computeSpawnPose(p.team, i)
                val respawned = if (p.isTargetDrone) {
                    healthManager.stepRespawn(p, deltaSec, p.x, p.z, 180f)
                } else {
                    healthManager.stepRespawn(p, deltaSec, sx, sz, syaw)
                }
                updatedPlayers[i] = respawned
            }
        }

        // Advance projectiles and check obstacle / player hits
        for (pr in projectiles) {
            val nx = pr.x + pr.vx * deltaSec
            val ny = pr.y + pr.vy * deltaSec
            val nz = pr.z + pr.vz * deltaSec
            val nLife = pr.lifeSec - deltaSec

            if (nLife <= 0f || abs(nx) > PlayerManager.ARENA_HALF_EXTENT + 2f ||
                abs(nz) > PlayerManager.ARENA_HALF_EXTENT + 2f || ny < 0f || ny > 6f
            ) {
                continue
            }

            if (hitsObstacle(nx, ny, nz, obstacles)) {
                continue
            }

            val hitRadius = if (pr.isPulse) 1.35f else 0.72f
            var consumed = false

            for (i in updatedPlayers.indices) {
                val target = updatedPlayers[i]
                if (!target.isAlive || target.id == pr.ownerId || target.team == pr.team) continue
                val horizDist = hypot((nx - target.x).toDouble(), (nz - target.z).toDouble()).toFloat()
                if (horizDist <= hitRadius && ny in 0.1f..2.25f) {
                    val isHeadshot = ny >= 1.5f && !pr.isPulse
                    val baseDamage = if (pr.isPulse) 64 else 38
                    val dmgResult = healthManager.applyDamage(target, baseDamage, isHeadshot)
                    updatedPlayers[i] = dmgResult.updatedVictim

                    if (pr.ownerId == localPlayerId) localHit = true
                    if (target.id == localPlayerId) localDamaged = true

                    val label = buildString {
                        if (dmgResult.absorbedByShield) append("SHIELD ")
                        append("-${dmgResult.appliedDamage}")
                        if (isHeadshot) append("!")
                    }
                    nextHitTexts.add(
                        0,
                        FloatingHitText(
                            id = UUID.randomUUID().toString().take(6),
                            x = target.x,
                            y = 2.1f,
                            z = target.z,
                            text = label,
                            isCrit = isHeadshot || pr.isPulse,
                        ),
                    )

                    val shooterIdx = updatedPlayers.indexOfFirst { it.id == pr.ownerId }
                    if (shooterIdx >= 0) {
                        val shooter = updatedPlayers[shooterIdx]
                        val bonusScore = if (dmgResult.eliminated) 100 else 15
                        updatedPlayers[shooterIdx] = shooter.copy(
                            score = shooter.score + bonusScore,
                            kills = if (dmgResult.eliminated) shooter.kills + 1 else shooter.kills,
                        )
                        if (dmgResult.eliminated) {
                            nextKillFeed.add(
                                0,
                                KillFeedEntry(
                                    id = UUID.randomUUID().toString().take(6),
                                    killerName = shooter.name,
                                    killerTeam = shooter.team,
                                    victimName = target.name,
                                    victimTeam = target.team,
                                    method = if (pr.isPulse) "PULSE" else if (isHeadshot) "CRIT" else "BLAST",
                                ),
                            )
                        }
                    }

                    consumed = true
                    break
                }
            }

            if (!consumed) {
                survivingProjectiles.add(pr.copy(x = nx, y = ny, z = nz, lifeSec = nLife))
            }
        }

        // Update Energy Beacon proximity control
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
        val hasDronesOnly = updatedPlayers.all { it.isLocal || it.isTargetDrone }
        val matchEnded = !hasDronesOnly && (
            timeRemainingSec <= 0 || alphaScore >= mode.targetKills || omegaScore >= mode.targetKills
            )

        return SimulationStepResult(
            players = updatedPlayers,
            beacon = updatedBeacon,
            projectiles = survivingProjectiles,
            hitTexts = nextHitTexts.take(14),
            killFeed = nextKillFeed.take(4),
            alphaScore = alphaScore,
            omegaScore = omegaScore,
            localHitConfirmed = localHit,
            localTookDamage = localDamaged,
            matchEnded = matchEnded,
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
    ): MatchResultSummary {
        val standings = players.sortedWith(compareByDescending<PlayerState> { it.score }.thenByDescending { it.kills })
        val mvp = standings.firstOrNull()
        return MatchResultSummary(
            winningTeam = teamManager.determineWinner(alphaScore, omegaScore),
            alphaScore = alphaScore,
            omegaScore = omegaScore,
            durationPlayedSec = (mode.durationSeconds - timeRemainingSec).coerceAtLeast(1),
            mode = mode,
            mvpName = mvp?.name ?: "—",
            mvpTeam = mvp?.team ?: Team.ALPHA,
            standings = standings,
        )
    }

    private fun hitsObstacle(x: Float, y: Float, z: Float, obstacles: List<ArenaObstacle>): Boolean {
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
}
