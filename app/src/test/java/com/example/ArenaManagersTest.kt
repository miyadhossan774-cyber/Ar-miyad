package com.example

import com.example.manager.ARManager
import com.example.manager.HealthManager
import com.example.manager.LobbyManager
import com.example.manager.MatchManager
import com.example.manager.NetworkProtocol
import com.example.manager.TeamManager
import com.example.model.ArenaBeacon
import com.example.model.DiscoveredRoom
import com.example.model.GameMode
import com.example.model.PlayerState
import com.example.model.Team
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ArenaManagersTest {

    @Test
    fun healthManager_applies200HpDamageShieldAndRespawn() {
        val hm = HealthManager()
        val player = PlayerState(id = "P1", name = "NOVA", team = Team.ALPHA, health = 200)

        val unshieldedHit = hm.applyDamage(player, rawDamage = 50, isCrit = false)
        assertEquals(150, unshieldedHit.updatedVictim.health)
        assertFalse(unshieldedHit.eliminated)

        val shielded = unshieldedHit.updatedVictim.copy(shieldActive = true)
        val shieldedHit = hm.applyDamage(shielded, rawDamage = 50, isCrit = false)
        assertTrue(shieldedHit.absorbedByShield)
        assertTrue(shieldedHit.appliedDamage < 50)

        val lethal = hm.applyDamage(unshieldedHit.updatedVictim, rawDamage = 200, isCrit = false)
        assertTrue(lethal.eliminated)
        assertFalse(lethal.updatedVictim.isAlive)
        assertEquals(1, lethal.updatedVictim.deaths)

        val stillWaiting = hm.stepRespawn(lethal.updatedVictim, deltaSec = 1.5f, spawnX = 0f, spawnZ = -9f, spawnYaw = 0f)
        assertFalse(stillWaiting.isAlive)

        val respawned = hm.stepRespawn(stillWaiting, deltaSec = 3.0f, spawnX = 0f, spawnZ = -9f, spawnYaw = 0f)
        assertTrue(respawned.isAlive)
        assertEquals(PlayerState.MAX_HEALTH, respawned.health)
        assertEquals(PlayerState.MAX_AMMO, respawned.ammo)
    }

    @Test
    fun teamManager_balancesUpToTwelvePlayers() {
        val tm = TeamManager()
        val players = mutableListOf<PlayerState>()
        repeat(12) { idx ->
            val team = tm.assignBalancedTeam(players, GameMode.CUSTOM)
            players.add(PlayerState(id = "P$idx", name = "USER$idx", team = team))
        }
        assertEquals(6, players.count { it.team == Team.ALPHA })
        assertEquals(6, players.count { it.team == Team.OMEGA })
        assertFalse(tm.canSwitchTeam(players, "P0", Team.ALPHA, GameMode.CUSTOM))
    }

    @Test
    fun networkProtocol_roundTripsDiscoveryAndSnapshot() {
        val code = NetworkProtocol.generateRoomCode("192.168.43.1", salt = 1234)
        assertEquals(6, code.length)
        assertTrue(NetworkProtocol.isValidIpAddress("192.168.43.1"))
        assertFalse(NetworkProtocol.isValidIpAddress("999.1.1.1"))

        val room = DiscoveredRoom(
            roomCode = code,
            hostName = "ALPHAHOST",
            hostIp = "192.168.43.1",
            tcpPort = NetworkProtocol.TCP_GAME_PORT,
            mode = GameMode.FOUR_V_FOUR,
            playerCount = 5,
            maxPlayers = 8,
        )
        val encoded = NetworkProtocol.encodeDiscoveryBeacon(room)
        val decoded = NetworkProtocol.decodeDiscoveryBeacon(encoded, "192.168.43.1")
        assertNotNull(decoded)
        assertEquals(room.roomCode, decoded?.roomCode)
        assertEquals(GameMode.FOUR_V_FOUR, decoded?.mode)
        assertEquals(5, decoded?.playerCount)
    }

    @Test
    fun lobbyManager_resolvesRoomCodeAndDirectIp() {
        val lm = LobbyManager()
        val room = DiscoveredRoom(
            roomCode = "K7M2P9",
            hostName = "VANGUARD",
            hostIp = "192.168.1.45",
            tcpPort = NetworkProtocol.TCP_GAME_PORT,
            mode = GameMode.TWO_V_TWO,
            playerCount = 2,
            maxPlayers = 4,
        )
        lm.upsertRoom(room)
        assertEquals("192.168.1.45", lm.resolveJoinTarget("k7m2p9")?.hostIp)
        assertEquals("192.168.43.1", lm.resolveJoinTarget("192.168.43.1")?.hostIp)
    }

    @Test
    fun arManager_projectionPlacesForwardVisibleAndBehindCulled() {
        val front = ARManager.projectWorldToScreen(
            worldX = 0f, worldY = 1.6f, worldZ = 6f,
            camX = 0f, camY = 1.6f, camZ = 0f,
            camYawDeg = 0f, camPitchDeg = 0f,
            viewportWidth = 1920f, viewportHeight = 1080f,
        )
        assertTrue(front.isVisible)
        assertEquals(960f, front.screenX, 1f)
        assertEquals(540f, front.screenY, 1f)

        val right = ARManager.projectWorldToScreen(
            worldX = 3f, worldY = 1.6f, worldZ = 6f,
            camX = 0f, camY = 1.6f, camZ = 0f,
            camYawDeg = 0f, camPitchDeg = 0f,
            viewportWidth = 1920f, viewportHeight = 1080f,
        )
        assertTrue(right.screenX > 960f)

        val behind = ARManager.projectWorldToScreen(
            worldX = 0f, worldY = 1.6f, worldZ = -5f,
            camX = 0f, camY = 1.6f, camZ = 0f,
            camYawDeg = 0f, camPitchDeg = 0f,
            viewportWidth = 1920f, viewportHeight = 1080f,
        )
        assertFalse(behind.isVisible)
    }

    @Test
    fun matchManager_projectileScoresEliminationAndBeaconProgress() {
        val hm = HealthManager()
        val tm = TeamManager()
        val mm = MatchManager(hm, tm)
        val shooter = PlayerState(id = "A", name = "A", team = Team.ALPHA, x = 0f, z = 0f, yaw = 0f)
        val target = PlayerState(id = "B", name = "B", team = Team.OMEGA, x = 0f, z = 2.0f, yaw = 180f, health = 30)
        val proj = mm.spawnProjectile(shooter, isPulse = false)

        val res = mm.stepSimulation(
            mode = GameMode.ONE_V_ONE,
            localPlayerId = "A",
            players = listOf(shooter, target),
            obstacles = emptyList(),
            beacon = ArenaBeacon(),
            projectiles = listOf(proj),
            hitTexts = emptyList(),
            killFeed = emptyList(),
            deltaSec = 0.04f,
            timeRemainingSec = 100,
            elapsedSec = 1f,
        )
        assertTrue(res.localHitConfirmed)
        assertEquals(1, res.alphaScore)
        assertTrue(res.killFeed.isNotEmpty())
        assertTrue(res.beacon.captureProgress > 0f)
    }
}
