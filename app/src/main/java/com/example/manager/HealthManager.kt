package com.example.manager

import com.example.model.PlayerActionAnim
import com.example.model.PlayerState
import kotlin.math.max
import kotlin.math.roundToInt

data class DamageResult(
    val updatedVictim: PlayerState,
    val appliedDamage: Int,
    val eliminated: Boolean,
    val absorbedByShield: Boolean,
)

/**
 * Authoritative 200 HP health, shield mitigation, elimination credit,
 * and respawn timer manager.
 */
class HealthManager {
    fun applyDamage(
        victim: PlayerState,
        rawDamage: Int,
        isCrit: Boolean = false,
    ): DamageResult {
        if (!victim.isAlive || rawDamage <= 0) {
            return DamageResult(victim, 0, eliminated = false, absorbedByShield = false)
        }
        val critScaled = if (isCrit) (rawDamage * 1.35f).roundToInt() else rawDamage
        val finalDamage = if (victim.shieldActive) {
            max(6, (critScaled * 0.45f).roundToInt())
        } else {
            critScaled
        }

        val newHealth = max(0, victim.health - finalDamage)
        val eliminated = newHealth == 0

        val updated = victim.copy(
            health = newHealth,
            isAlive = !eliminated,
            deaths = if (eliminated) victim.deaths + 1 else victim.deaths,
            respawnRemainingSec = if (eliminated) PlayerState.RESPAWN_DURATION_SEC else 0f,
            animState = if (eliminated) PlayerActionAnim.RESPAWNING else PlayerActionAnim.HIT,
            animTimer = if (eliminated) PlayerState.RESPAWN_DURATION_SEC else 0.25f,
        )
        return DamageResult(
            updatedVictim = updated,
            appliedDamage = finalDamage,
            eliminated = eliminated,
            absorbedByShield = victim.shieldActive,
        )
    }

    fun stepRespawn(
        player: PlayerState,
        deltaSec: Float,
        spawnX: Float,
        spawnZ: Float,
        spawnYaw: Float,
    ): PlayerState {
        if (player.isAlive) return player
        val remaining = player.respawnRemainingSec - deltaSec
        return if (remaining <= 0f) {
            player.copy(
                health = PlayerState.MAX_HEALTH,
                isAlive = true,
                respawnRemainingSec = 0f,
                x = spawnX,
                z = spawnZ,
                yaw = spawnYaw,
                ammo = PlayerState.MAX_AMMO,
                isReloading = false,
                reloadProgress = 0f,
                shieldActive = false,
                animState = PlayerActionAnim.IDLE,
                animTimer = 0f,
            )
        } else {
            player.copy(
                respawnRemainingSec = remaining,
                animState = PlayerActionAnim.RESPAWNING,
            )
        }
    }

    fun heal(player: PlayerState, amount: Int): PlayerState {
        if (!player.isAlive || amount <= 0) return player
        val next = (player.health + amount).coerceAtMost(PlayerState.MAX_HEALTH)
        return player.copy(health = next)
    }
}
