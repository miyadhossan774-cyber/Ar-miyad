package com.example.manager

import com.example.model.ArenaObstacle
import com.example.model.PlayerActionAnim
import com.example.model.PlayerState
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Handles local player movement physics with obstacle collision sliding,
 * cooldowns, reload progress, energy shield state, and animation timers.
 */
class PlayerManager {
    companion object {
        const val ARENA_HALF_EXTENT = 26.0f
        const val MOVE_SPEED_MPS = 7.2f
        const val PLAYER_RADIUS = 0.6f
    }

    fun stepMovement(
        player: PlayerState,
        joyX: Float, // -1 (left) .. +1 (right)
        joyY: Float, // -1 (back) .. +1 (forward)
        deltaSec: Float,
        obstacles: List<ArenaObstacle>,
    ): PlayerState {
        if (!player.isAlive) return player

        val clampedX = joyX.coerceIn(-1f, 1f)
        val clampedY = joyY.coerceIn(-1f, 1f)
        val isMoving = abs(clampedX) > 0.08f || abs(clampedY) > 0.08f

        var nextX = player.x
        var nextZ = player.z

        if (isMoving) {
            val yawRad = Math.toRadians(player.yaw.toDouble())
            val forwardX = sin(yawRad).toFloat()
            val forwardZ = cos(yawRad).toFloat()
            val rightX = cos(yawRad).toFloat()
            val rightZ = -sin(yawRad).toFloat()

            val totalDx = (forwardX * clampedY + rightX * clampedX) * MOVE_SPEED_MPS * deltaSec
            val totalDz = (forwardZ * clampedY + rightZ * clampedX) * MOVE_SPEED_MPS * deltaSec

            // Sub-stepped sweep ensures nobody can EVER pass through any wall even on frame spikes
            val subSteps = 4
            val stepDx = totalDx / subSteps
            val stepDz = totalDz / subSteps
            repeat(subSteps) {
                val candX = (nextX + stepDx).coerceIn(-ARENA_HALF_EXTENT + PLAYER_RADIUS, ARENA_HALF_EXTENT - PLAYER_RADIUS)
                if (!collidesWithObstacle(candX, nextZ, obstacles)) {
                    nextX = candX
                }
                val candZ = (nextZ + stepDz).coerceIn(-ARENA_HALF_EXTENT + PLAYER_RADIUS, ARENA_HALF_EXTENT - PLAYER_RADIUS)
                if (!collidesWithObstacle(nextX, candZ, obstacles)) {
                    nextZ = candZ
                }
            }
        }

        // Extra safety check: if ever overlapping a wall, stay at last valid position
        if (collidesWithObstacle(nextX, nextZ, obstacles) && !collidesWithObstacle(player.x, player.z, obstacles)) {
            nextX = player.x
            nextZ = player.z
        }

        val nextAnim = when {
            player.animTimer > 0f -> player.animState
            isMoving -> PlayerActionAnim.MOVE
            else -> PlayerActionAnim.IDLE
        }

        return player.copy(
            x = nextX,
            z = nextZ,
            animState = nextAnim,
        )
    }

    fun stepTimers(player: PlayerState, deltaSec: Float): PlayerState {
        val nextPulseCd = (player.pulseCooldownSec - deltaSec).coerceAtLeast(0f)
        val nextShieldCd = (player.shieldCooldownSec - deltaSec).coerceAtLeast(0f)
        val nextAnimTimer = (player.animTimer - deltaSec).coerceAtLeast(0f)

        val shieldStillActive = player.shieldActive &&
            nextShieldCd > (PlayerState.SHIELD_COOLDOWN_SEC - PlayerState.SHIELD_ACTIVE_SEC)

        var nextAmmo = player.ammo
        var nextReloading = player.isReloading
        var nextReloadProg = player.reloadProgress
        if (player.isReloading) {
            nextReloadProg += deltaSec / PlayerState.RELOAD_DURATION_SEC
            if (nextReloadProg >= 1f) {
                nextAmmo = PlayerState.MAX_AMMO
                nextReloading = false
                nextReloadProg = 0f
            }
        }

        val nextAnim = if (nextAnimTimer <= 0f && player.isAlive &&
            player.animState != PlayerActionAnim.MOVE &&
            player.animState != PlayerActionAnim.IDLE
        ) {
            PlayerActionAnim.IDLE
        } else {
            player.animState
        }

        return player.copy(
            pulseCooldownSec = nextPulseCd,
            shieldCooldownSec = nextShieldCd,
            shieldActive = shieldStillActive,
            ammo = nextAmmo,
            isReloading = nextReloading,
            reloadProgress = nextReloadProg,
            animTimer = nextAnimTimer,
            animState = nextAnim,
        )
    }

    fun canFire(player: PlayerState): Boolean =
        player.isAlive && !player.isReloading && player.ammo > 0

    fun consumeAmmo(player: PlayerState): PlayerState {
        val remaining = (player.ammo - 1).coerceAtLeast(0)
        val autoReload = remaining == 0
        return player.copy(
            ammo = remaining,
            isReloading = autoReload,
            reloadProgress = if (autoReload) 0f else player.reloadProgress,
            animState = PlayerActionAnim.FIRE,
            animTimer = 0.22f,
        )
    }

    fun startReload(player: PlayerState): PlayerState {
        if (!player.isAlive || player.isReloading || player.ammo >= player.maxAmmo) return player
        return player.copy(
            isReloading = true,
            reloadProgress = 0f,
            animState = PlayerActionAnim.RELOAD,
            animTimer = PlayerState.RELOAD_DURATION_SEC,
        )
    }

    fun activatePulse(player: PlayerState): PlayerState {
        if (!player.isAlive || player.pulseCooldownSec > 0f) return player
        return player.copy(
            pulseCooldownSec = PlayerState.PULSE_COOLDOWN_SEC,
            animState = PlayerActionAnim.PULSE,
            animTimer = 0.35f,
        )
    }

    fun activateShield(player: PlayerState): PlayerState {
        if (!player.isAlive || player.shieldCooldownSec > 0f) return player
        return player.copy(
            shieldActive = true,
            shieldCooldownSec = PlayerState.SHIELD_COOLDOWN_SEC,
            animState = PlayerActionAnim.SHIELD,
            animTimer = 0.5f,
        )
    }

    fun triggerEmote(player: PlayerState): PlayerState {
        if (!player.isAlive) return player
        return player.copy(
            animState = PlayerActionAnim.EMOTE,
            animTimer = 1.4f,
        )
    }

    private fun collidesWithObstacle(x: Float, z: Float, obstacles: List<ArenaObstacle>): Boolean {
        for (obs in obstacles) {
            val halfW = obs.width * 0.5f + PLAYER_RADIUS
            val halfD = obs.depth * 0.5f + PLAYER_RADIUS
            if (abs(x - obs.x) < halfW && abs(z - obs.z) < halfD) {
                return true
            }
        }
        return false
    }
}
