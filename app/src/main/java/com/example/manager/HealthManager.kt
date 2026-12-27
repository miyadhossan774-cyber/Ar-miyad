package com.example.manager

import com.example.model.HitZone
import com.example.model.PlayerActionAnim
import com.example.model.PlayerState
import kotlin.math.max
import kotlin.math.roundToInt

data class DamageResult(
    val updatedVictim: PlayerState,
    val appliedDamage: Int,
    val hitZone: HitZone,
    val eliminated: Boolean,
    val absorbedByShield: Boolean,
)

/**
 * Authoritative 200 HP health manager with exact locational hit-zone damage:
 * - HEADSHOT: Full 200 HP instant elimination
 * - BODY: 30 HP damage
 * - ARM / HAND: 25 HP damage
 * - LEG / FOOT: 25 HP damage
 */
class HealthManager {

    fun resolveHitZoneDamage(zone: HitZone): Int = zone.damage

    fun applyZoneDamage(
        victim: PlayerState,
        zone: HitZone,
        overrideDamage: Int? = null,
    ): DamageResult {
        if (!victim.isAlive) {
            return DamageResult(victim, 0, zone, eliminated = false, absorbedByShield = false)
        }
        val baseDamage = overrideDamage ?: zone.damage
        // Headshot ALWAYS deals full 200 HP damage (instant KO as requested).
        val absorbed = victim.shieldActive && zone != HitZone.HEAD
        val finalDamage = when {
            zone == HitZone.HEAD -> overrideDamage ?: PlayerState.MAX_HEALTH
            absorbed -> max(10, (baseDamage * 0.5f).roundToInt())
            else -> baseDamage
        }

        val newHealth = max(0, victim.health - finalDamage)
        val eliminated = newHealth == 0

        val updated = victim.copy(
            health = newHealth,
            isAlive = !eliminated,
            deaths = if (eliminated) victim.deaths + 1 else victim.deaths,
            respawnRemainingSec = if (eliminated) PlayerState.RESPAWN_DURATION_SEC else 0f,
            animState = if (eliminated) PlayerActionAnim.RESPAWNING else PlayerActionAnim.HIT,
            animTimer = if (eliminated) PlayerState.RESPAWN_DURATION_SEC else 0.28f,
        )
        return DamageResult(
            updatedVictim = updated,
            appliedDamage = finalDamage,
            hitZone = zone,
            eliminated = eliminated,
            absorbedByShield = absorbed,
        )
    }

    fun applyDamage(
        victim: PlayerState,
        rawDamage: Int,
        isCrit: Boolean = false,
    ): DamageResult = applyZoneDamage(
        victim = victim,
        zone = if (isCrit) HitZone.HEAD else HitZone.BODY,
        overrideDamage = if (isCrit) PlayerState.MAX_HEALTH else rawDamage,
    )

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
        return player.copy(health = (player.health + amount).coerceAtMost(PlayerState.MAX_HEALTH))
    }
}
