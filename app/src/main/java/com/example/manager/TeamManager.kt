package com.example.manager

import com.example.model.GameMode
import com.example.model.PlayerState
import com.example.model.Team

/**
 * Manages team balance, roster validation up to 12 players,
 * team score aggregation, and spawn positioning per team.
 */
class TeamManager {

    fun assignBalancedTeam(players: List<PlayerState>, mode: GameMode): Team {
        val alphaCount = players.count { it.team == Team.ALPHA }
        val omegaCount = players.count { it.team == Team.OMEGA }
        val maxPerTeam = mode.maxPerTeam

        return when {
            alphaCount >= maxPerTeam && omegaCount < maxPerTeam -> Team.OMEGA
            omegaCount >= maxPerTeam && alphaCount < maxPerTeam -> Team.ALPHA
            alphaCount <= omegaCount -> Team.ALPHA
            else -> Team.OMEGA
        }
    }

    fun canSwitchTeam(
        players: List<PlayerState>,
        playerId: String,
        targetTeam: Team,
        mode: GameMode,
    ): Boolean {
        if (targetTeam == Team.UNASSIGNED) return false
        val player = players.firstOrNull { it.id == playerId } ?: return false
        if (player.team == targetTeam) return false
        val countOnTarget = players.count { it.team == targetTeam }
        return if (mode == GameMode.CUSTOM) {
            countOnTarget < mode.maxPlayers
        } else {
            countOnTarget < mode.maxPerTeam
        }
    }

    fun computeSpawnPose(team: Team, slotIndex: Int): Triple<Float, Float, Float> {
        val spreadX = ((slotIndex % 6) - 2.5f) * 3.4f
        val zOffset = if (team == Team.ALPHA) -20.5f else 20.5f
        val yaw = if (team == Team.ALPHA) 0f else 180f
        return Triple(spreadX, zOffset, yaw)
    }

    fun computeTeamScores(players: List<PlayerState>): Pair<Int, Int> {
        val alphaKills = players.filter { it.team == Team.ALPHA }.sumOf { it.kills }
        val omegaKills = players.filter { it.team == Team.OMEGA }.sumOf { it.kills }
        return alphaKills to omegaKills
    }

    fun determineWinner(alphaScore: Int, omegaScore: Int): Team = when {
        alphaScore > omegaScore -> Team.ALPHA
        omegaScore > alphaScore -> Team.OMEGA
        else -> Team.UNASSIGNED
    }
}
