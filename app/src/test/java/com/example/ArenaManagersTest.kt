package com.example

import com.example.manager.ARManager
import com.example.manager.HealthManager
import com.example.manager.LobbyManager
import com.example.manager.MatchManager
import com.example.manager.NetworkProtocol
import com.example.manager.PlayerManager
import com.example.manager.TeamManager
import com.example.model.ArenaBackground
import com.example.model.ArenaBeacon
import com.example.model.CharacterAppearance
import com.example.model.DiscoveredRoom
import com.example.model.GameMode
import com.example.model.HairStyle
import com.example.model.HitZone
import com.example.model.HudControlConfig
import com.example.model.HudControlId
import com.example.model.HudLayoutConfig
import com.example.model.OutfitStyle
import com.example.model.PlayerState
import com.example.model.ProfileRankState
import com.example.model.RankTier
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
    fun healthManager_appliesExactHead200Body30Arm25Leg25Rules() {
        val hm = HealthManager()
        val player = PlayerState(id = "P1", name = "AKIRA", team = Team.ALPHA, health = 200)

        val armHit = hm.applyZoneDamage(player, HitZone.ARM)
        assertEquals(25, armHit.appliedDamage)
        assertEquals(175, armHit.updatedVictim.health)

        val legHit = hm.applyZoneDamage(armHit.updatedVictim, HitZone.LEG)
        assertEquals(25, legHit.appliedDamage)
        assertEquals(150, legHit.updatedVictim.health)

        val bodyHit = hm.applyZoneDamage(legHit.updatedVictim, HitZone.BODY)
        assertEquals(30, bodyHit.appliedDamage)
        assertEquals(120, bodyHit.updatedVictim.health)

        val headShot = hm.applyZoneDamage(bodyHit.updatedVictim, HitZone.HEAD)
        assertEquals(200, headShot.appliedDamage)
        assertEquals(0, headShot.updatedVictim.health)
        assertTrue(headShot.eliminated)
        assertFalse(headShot.updatedVictim.isAlive)

        // Headshot bypasses shield for full 200 HP KO
        val shieldedPlayer = player.copy(shieldActive = true)
        val shieldedHead = hm.applyZoneDamage(shieldedPlayer, HitZone.HEAD)
        assertTrue(shieldedHead.eliminated)
        assertEquals(200, shieldedHead.appliedDamage)

        val respawned = hm.stepRespawn(headShot.updatedVictim, deltaSec = 4.0f, spawnX = 0f, spawnZ = -9f, spawnYaw = 0f)
        assertTrue(respawned.isAlive)
        assertEquals(PlayerState.MAX_HEALTH, respawned.health)
    }

    @Test
    fun matchManager_classifiesHeadBodyArmAndLegHitZonesAccurately() {
        val mm = MatchManager(HealthManager(), TeamManager())
        val target = PlayerState(id = "T", name = "KAGE", team = Team.OMEGA, x = 0f, z = 5f, yaw = 180f)

        assertEquals(HitZone.HEAD, mm.classifyHitZone(0f, 1.85f, 5f, target))
        assertEquals(HitZone.BODY, mm.classifyHitZone(0f, 1.25f, 5f, target))
        assertEquals(HitZone.ARM, mm.classifyHitZone(0.55f, 1.25f, 5f, target))
        assertEquals(HitZone.LEG, mm.classifyHitZone(0.15f, 0.45f, 5f, target))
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
    fun networkProtocol_syncsBackgroundAndCustomAppearance() {
        val appearance = CharacterAppearance(
            outfit = OutfitStyle.VALKYRIE,
            hairStyle = HairStyle.HORNS,
            suitColorIndex = 2,
            accentColorIndex = 5,
            skinToneIndex = 0,
        )
        val player = PlayerState(id = "P9", name = "SAKURA", team = Team.ALPHA, appearance = appearance)
        val encodedPlayer = NetworkProtocol.encodePlayer(player)
        val decodedPlayer = NetworkProtocol.decodePlayer(encodedPlayer, localPlayerId = "OTHER")
        assertEquals(OutfitStyle.VALKYRIE, decodedPlayer.appearance.outfit)
        assertEquals(HairStyle.HORNS, decodedPlayer.appearance.hairStyle)
        assertEquals(2, decodedPlayer.appearance.suitColorIndex)
        assertEquals(5, decodedPlayer.appearance.accentColorIndex)

        val room = DiscoveredRoom(
            roomCode = "Z4M8Q2",
            hostName = "HOST",
            hostIp = "192.168.43.1",
            tcpPort = NetworkProtocol.TCP_GAME_PORT,
            mode = GameMode.FOUR_V_FOUR,
            background = ArenaBackground.ARCTIC_BASE,
            playerCount = 4,
            maxPlayers = 8,
        )
        val decodedRoom = NetworkProtocol.decodeDiscoveryBeacon(
            NetworkProtocol.encodeDiscoveryBeacon(room),
            "192.168.43.1",
        )
        assertNotNull(decodedRoom)
        assertEquals(ArenaBackground.ARCTIC_BASE, decodedRoom?.background)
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
            worldX = 0f, worldY = 1.55f, worldZ = 6f,
            camX = 0f, camY = 1.55f, camZ = 0f,
            camYawDeg = 0f, camPitchDeg = 0f,
            viewportWidth = 1920f, viewportHeight = 1080f,
        )
        assertTrue(front.isVisible)
        assertEquals(960f, front.screenX, 1f)
        assertEquals(540f, front.screenY, 1f)

        val behind = ARManager.projectWorldToScreen(
            worldX = 0f, worldY = 1.55f, worldZ = -5f,
            camX = 0f, camY = 1.55f, camZ = 0f,
            camYawDeg = 0f, camPitchDeg = 0f,
            viewportWidth = 1920f, viewportHeight = 1080f,
        )
        assertFalse(behind.isVisible)
    }

    @Test
    fun matchManager_headshotEliminatesInstantlyAndUpdatesKillFeed() {
        val mm = MatchManager(HealthManager(), TeamManager())
        val shooter = PlayerState(id = "A", name = "A", team = Team.ALPHA, x = 0f, z = 0f, yaw = 0f, pitch = 6.5f)
        val target = PlayerState(id = "B", name = "B", team = Team.OMEGA, x = 0f, z = 2.6f, yaw = 180f, health = 200)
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
            deltaSec = 0.08f,
            timeRemainingSec = 100,
            elapsedSec = 1f,
        )
        assertTrue(res.localHitConfirmed)
        assertTrue(res.localHitWasCrit)
        assertEquals(1, res.alphaScore)
        assertTrue(res.hitTexts.first().text.contains("HEADSHOT"))
    }

    @Test
    fun matchManager_waveEnemyCountScalesGraduallyUpToTen() {
        val mm = MatchManager(HealthManager(), TeamManager())
        assertEquals(2, mm.waveEnemyCount(1))
        assertEquals(3, mm.waveEnemyCount(2))
        assertEquals(4, mm.waveEnemyCount(3))
        assertEquals(6, mm.waveEnemyCount(5))
        assertEquals(10, mm.waveEnemyCount(9))
        assertEquals(10, mm.waveEnemyCount(15))
    }

    @Test
    fun matchManager_obstaclesCoverExpandedArenaWithSolidWalls() {
        val mm = MatchManager(HealthManager(), TeamManager())
        val obstacles = mm.buildDefaultObstacles()
        assertTrue(obstacles.size >= 16)
        assertTrue(obstacles.count { it.isSolidWall } >= 14)
        // Outer flank walls extend well into the expanded 52m x 52m arena
        assertTrue(obstacles.any { it.x <= -18f })
        assertTrue(obstacles.any { it.x >= 18f })
        assertTrue(obstacles.any { it.z <= -15f })
        assertTrue(obstacles.any { it.z >= 15f })
    }

    @Test
    fun matchManager_lineOfSightAndCoverBlockedBySolidWall() {
        val mm = MatchManager(HealthManager(), TeamManager())
        val obstacles = mm.buildDefaultObstacles()
        val alphaWall = obstacles.first { it.id == "wall_alpha_center" } // (0, -15.5)

        val playerBehindWall = PlayerState(
            id = "P1", name = "PLAYER", team = Team.ALPHA,
            x = 0f, z = alphaWall.z - 2.5f, yaw = 0f,
        )
        val enemyAcrossWall = PlayerState(
            id = "AI1", name = "ENEMY", team = Team.OMEGA,
            x = 0f, z = alphaWall.z + 5.0f, yaw = 180f, isTargetDrone = true,
        )

        assertFalse(
            mm.hasLineOfSight(
                enemyAcrossWall.x, 1.35f, enemyAcrossWall.z,
                playerBehindWall.x, 1.35f, playerBehindWall.z,
                obstacles,
            ),
        )
        assertTrue(
            mm.isPointBehindCover(playerBehindWall, listOf(playerBehindWall, enemyAcrossWall), obstacles),
        )

        // Open lane has clear line of sight
        val playerInOpen = playerBehindWall.copy(x = 5.5f)
        assertTrue(
            mm.hasLineOfSight(
                enemyAcrossWall.x, 1.35f, enemyAcrossWall.z,
                playerInOpen.x, 1.35f, playerInOpen.z,
                obstacles,
            ),
        )
        assertFalse(
            mm.isPointBehindCover(playerInOpen, listOf(playerInOpen, enemyAcrossWall), obstacles),
        )
    }

    @Test
    fun matchManager_solidWallBlocksProjectileDamage() {
        val mm = MatchManager(HealthManager(), TeamManager())
        val obstacles = mm.buildDefaultObstacles()
        val alphaWall = obstacles.first { it.id == "wall_alpha_center" }

        val shooter = PlayerState(
            id = "AI1", name = "AI", team = Team.OMEGA,
            x = 0f, z = alphaWall.z + 1.2f, yaw = 180f, pitch = 0f,
        )
        val player = PlayerState(
            id = "P1", name = "ME", team = Team.ALPHA,
            x = 0f, z = alphaWall.z - 1.2f, yaw = 0f, health = 200,
        )
        val shotIntoWall = mm.spawnProjectile(shooter, isPulse = false)

        val res = mm.stepSimulation(
            mode = GameMode.ONE_V_ONE,
            localPlayerId = "P1",
            players = listOf(player, shooter),
            obstacles = obstacles,
            beacon = ArenaBeacon(),
            projectiles = listOf(shotIntoWall),
            hitTexts = emptyList(),
            killFeed = emptyList(),
            deltaSec = 0.08f,
            timeRemainingSec = 100,
            elapsedSec = 1f,
            isSoloWaveMode = true,
            waveNumber = 1,
            waveKillsRemaining = 1,
            totalWaveKills = 0,
        )
        assertFalse(res.localTookDamage)
        assertEquals(200, res.players.first { it.id == "P1" }.health)
        assertTrue(res.projectiles.isEmpty())
    }

    @Test
    fun matchManager_soloWaveAiFiresWhenVisibleAndHoldsFireBehindWall() {
        val mm = MatchManager(HealthManager(), TeamManager())
        val obstacles = mm.buildDefaultObstacles()
        val alphaWall = obstacles.first { it.id == "wall_alpha_center" }

        val playerVisible = PlayerState(
            id = "P1", name = "ME", team = Team.ALPHA,
            x = 0f, z = 0f, yaw = 0f, health = 200,
        )
        val readyAiVisible = PlayerState(
            id = "AI1", name = "KAGE", team = Team.OMEGA,
            x = 0f, z = 10f, yaw = 180f, isTargetDrone = true, aiFireCooldownSec = 0f,
        )

        val visibleStep = mm.stepSimulation(
            mode = GameMode.ONE_V_ONE,
            localPlayerId = "P1",
            players = listOf(playerVisible, readyAiVisible),
            obstacles = obstacles,
            beacon = ArenaBeacon(),
            projectiles = emptyList(),
            hitTexts = emptyList(),
            killFeed = emptyList(),
            deltaSec = 0.05f,
            timeRemainingSec = 120,
            elapsedSec = 2f,
            isSoloWaveMode = true,
            waveNumber = 1,
            waveKillsRemaining = 1,
            totalWaveKills = 0,
        )
        assertTrue(visibleStep.projectiles.any { it.ownerId == "AI1" })

        val playerBehindWall = playerVisible.copy(x = 0f, z = alphaWall.z - 2.0f)
        val readyAiBlocked = readyAiVisible.copy(x = 0f, z = alphaWall.z + 3.0f, aiFireCooldownSec = 0f)
        val blockedStep = mm.stepSimulation(
            mode = GameMode.ONE_V_ONE,
            localPlayerId = "P1",
            players = listOf(playerBehindWall, readyAiBlocked),
            obstacles = obstacles,
            beacon = ArenaBeacon(),
            projectiles = emptyList(),
            hitTexts = emptyList(),
            killFeed = emptyList(),
            deltaSec = 0.05f,
            timeRemainingSec = 120,
            elapsedSec = 2f,
            isSoloWaveMode = true,
            waveNumber = 1,
            waveKillsRemaining = 1,
            totalWaveKills = 0,
        )
        assertTrue(blockedStep.projectiles.isEmpty())
        assertTrue(blockedStep.isBehindCover)
    }

    @Test
    fun matchManager_soloWaveEscalatesAndHealsPlayerWhenCleared() {
        val mm = MatchManager(HealthManager(), TeamManager())
        val obstacles = mm.buildDefaultObstacles()
        val injuredPlayer = PlayerState(
            id = "P1", name = "ME", team = Team.ALPHA,
            x = 0f, z = -10f, yaw = 0f, health = 120,
        )
        val deadEnemy = PlayerState(
            id = "AI-W1-0", name = "AKIRA", team = Team.OMEGA,
            x = 0f, z = 10f, yaw = 180f, health = 0, isAlive = false, isTargetDrone = true,
        )

        val res = mm.stepSimulation(
            mode = GameMode.ONE_V_ONE,
            localPlayerId = "P1",
            players = listOf(injuredPlayer, deadEnemy),
            obstacles = obstacles,
            beacon = ArenaBeacon(),
            projectiles = emptyList(),
            hitTexts = emptyList(),
            killFeed = emptyList(),
            deltaSec = 0.05f,
            timeRemainingSec = 120,
            elapsedSec = 10f,
            isSoloWaveMode = true,
            waveNumber = 1,
            waveKillsRemaining = 0,
            totalWaveKills = 2,
        )
        assertEquals(2, res.waveNumber)
        assertEquals(3, res.waveKillsRemaining)
        assertEquals(3, res.players.count { it.isTargetDrone && it.isAlive })
        assertEquals(160, res.players.first { it.id == "P1" }.health)
        assertNotNull(res.newWaveBanner)
        assertTrue(res.newWaveBanner!!.contains("LEVEL 2"))
    }

    @Test
    fun matchManager_soloKillIncrementsKillCountAndScore() {
        val mm = MatchManager(HealthManager(), TeamManager())
        val player = PlayerState(
            id = "P1", name = "ME", team = Team.ALPHA,
            x = 0f, z = 0f, yaw = 0f, pitch = 6.5f, score = 0, kills = 0,
        )
        val enemy = PlayerState(
            id = "AI-1", name = "KAGE", team = Team.OMEGA,
            x = 0f, z = 2.6f, yaw = 180f, health = 200, isTargetDrone = true,
        )
        val secondEnemy = PlayerState(
            id = "AI-2", name = "SORA", team = Team.OMEGA,
            x = 12f, z = 12f, yaw = 180f, health = 200, isTargetDrone = true,
        )
        val headshot = mm.spawnProjectile(player, isPulse = false)

        val res = mm.stepSimulation(
            mode = GameMode.ONE_V_ONE,
            localPlayerId = "P1",
            players = listOf(player, enemy, secondEnemy),
            obstacles = emptyList(),
            beacon = ArenaBeacon(),
            projectiles = listOf(headshot),
            hitTexts = emptyList(),
            killFeed = emptyList(),
            deltaSec = 0.08f,
            timeRemainingSec = 600,
            elapsedSec = 5f,
            isSoloWaveMode = true,
            waveNumber = 1,
            waveKillsRemaining = 2,
            totalWaveKills = 0,
            soloLivesRemaining = 3,
        )
        assertEquals(1, res.totalWaveKills)
        assertEquals(1, res.waveKillsRemaining)
        val updatedPlayer = res.players.first { it.id == "P1" }
        assertEquals(1, updatedPlayer.kills)
        assertEquals(150, updatedPlayer.score)
        assertEquals(3, res.soloLivesRemaining)
        assertFalse(res.isSoloGameOver)
    }

    @Test
    fun matchManager_soloThreeLivesDecrementAndTriggerGameOverOnLastLife() {
        val mm = MatchManager(HealthManager(), TeamManager())
        val lowHpPlayer = PlayerState(
            id = "P1", name = "ME", team = Team.ALPHA,
            x = 0f, z = 0f, yaw = 0f, health = 12,
        )
        val enemy = PlayerState(
            id = "AI-1", name = "AKIRA", team = Team.OMEGA,
            x = 0f, z = 2.6f, yaw = 180f, pitch = 0f, isTargetDrone = true,
        )

        // Death with 3 lives left -> drops to 2, no Game Over yet
        val shot1 = mm.spawnProjectile(enemy, isPulse = false)
        val afterFirstDeath = mm.stepSimulation(
            mode = GameMode.ONE_V_ONE,
            localPlayerId = "P1",
            players = listOf(lowHpPlayer, enemy),
            obstacles = emptyList(),
            beacon = ArenaBeacon(),
            projectiles = listOf(shot1),
            hitTexts = emptyList(),
            killFeed = emptyList(),
            deltaSec = 0.08f,
            timeRemainingSec = 600,
            elapsedSec = 8f,
            isSoloWaveMode = true,
            waveNumber = 1,
            waveKillsRemaining = 1,
            totalWaveKills = 1,
            soloLivesRemaining = 3,
        )
        assertTrue(afterFirstDeath.soloPlayerDied)
        assertEquals(2, afterFirstDeath.soloLivesRemaining)
        assertFalse(afterFirstDeath.isSoloGameOver)
        assertFalse(afterFirstDeath.matchEnded)

        // Death with 1 life left -> drops to 0, triggers GAME OVER
        val shot2 = mm.spawnProjectile(enemy, isPulse = false)
        val afterFinalDeath = mm.stepSimulation(
            mode = GameMode.ONE_V_ONE,
            localPlayerId = "P1",
            players = listOf(lowHpPlayer, enemy),
            obstacles = emptyList(),
            beacon = ArenaBeacon(),
            projectiles = listOf(shot2),
            hitTexts = emptyList(),
            killFeed = emptyList(),
            deltaSec = 0.08f,
            timeRemainingSec = 600,
            elapsedSec = 25f,
            isSoloWaveMode = true,
            waveNumber = 2,
            waveKillsRemaining = 2,
            totalWaveKills = 3,
            soloLivesRemaining = 1,
        )
        assertTrue(afterFinalDeath.soloPlayerDied)
        assertEquals(0, afterFinalDeath.soloLivesRemaining)
        assertTrue(afterFinalDeath.isSoloGameOver)
        assertTrue(afterFinalDeath.matchEnded)
        assertFalse(afterFinalDeath.players.first { it.id == "P1" }.isAlive)
    }

    @Test
    fun matchManager_buildSummarySetsGameOverFieldsForSoloMode() {
        val mm = MatchManager(HealthManager(), TeamManager())
        val player = PlayerState(
            id = "P1", name = "ME", team = Team.ALPHA,
            kills = 5, score = 620,
        )
        val summary = mm.buildSummary(
            mode = GameMode.ONE_V_ONE,
            alphaScore = 5,
            omegaScore = 0,
            players = listOf(player),
            timeRemainingSec = 600,
            isSoloMode = true,
            isGameOver = true,
            waveReached = 3,
            soloKills = 5,
            soloScore = 620,
            durationOverrideSec = 94,
        )
        assertTrue(summary.isSoloMode)
        assertTrue(summary.isGameOver)
        assertEquals(3, summary.waveReached)
        assertEquals(5, summary.soloKills)
        assertEquals(620, summary.soloScore)
        assertEquals(94, summary.durationPlayedSec)
        assertEquals(Team.OMEGA, summary.winningTeam)
    }

    @Test
    fun matchManager_threatEnemyCapAndAttackScaleUpOverTime() {
        val mm = MatchManager(HealthManager(), TeamManager())

        val earlyThreat = mm.computeThreatLevel(elapsedSec = 0f, waveNumber = 1)
        val midThreat = mm.computeThreatLevel(elapsedSec = 75f, waveNumber = 1)
        val lateThreat = mm.computeThreatLevel(elapsedSec = 200f, waveNumber = 1)

        assertTrue(earlyThreat < midThreat)
        assertTrue(midThreat < lateThreat)

        assertTrue(mm.maxActiveEnemies(0f, 1) < mm.maxActiveEnemies(80f, 1))
        assertTrue(mm.maxActiveEnemies(80f, 1) <= 12)

        assertTrue(mm.aiAttackDamage(earlyThreat) < mm.aiAttackDamage(midThreat))
        assertTrue(mm.aiAttackDamage(midThreat) < mm.aiAttackDamage(lateThreat))
        assertTrue(mm.aiFireCooldownSec(lateThreat) < mm.aiFireCooldownSec(earlyThreat))
        assertTrue(mm.aiMoveSpeed(lateThreat) > mm.aiMoveSpeed(earlyThreat))
        assertTrue(mm.aiProjectileSpeed(lateThreat) > mm.aiProjectileSpeed(earlyThreat))
        assertTrue(mm.aiAimSpreadDeg(lateThreat) < mm.aiAimSpreadDeg(earlyThreat))
    }

    @Test
    fun matchManager_spawnsReinforcementAndDealsHigherDamageOverTime() {
        val mm = MatchManager(HealthManager(), TeamManager())
        val player = PlayerState(
            id = "P1", name = "ME", team = Team.ALPHA,
            x = 0f, z = 0f, yaw = 0f, health = 200,
        )
        val enemy = PlayerState(
            id = "AI-1", name = "KAGE", team = Team.OMEGA,
            x = 0f, z = 2.6f, yaw = 180f, pitch = 0f, isTargetDrone = true,
        )

        // At 100s (Threat LV.5 -> damage = 26) and reinforceTimerSec <= 0 -> spawns reinforcement + hits harder
        val aiShot = mm.spawnProjectile(enemy, isPulse = false)
        val res = mm.stepSimulation(
            mode = GameMode.ONE_V_ONE,
            localPlayerId = "P1",
            players = listOf(player, enemy),
            obstacles = emptyList(),
            beacon = ArenaBeacon(),
            projectiles = listOf(aiShot),
            hitTexts = emptyList(),
            killFeed = emptyList(),
            deltaSec = 0.08f,
            timeRemainingSec = 600,
            elapsedSec = 100f,
            isSoloWaveMode = true,
            waveNumber = 1,
            waveKillsRemaining = 1,
            totalWaveKills = 0,
            soloLivesRemaining = 3,
            reinforceTimerSec = 0.01f,
        )
        assertTrue(res.reinforcementSpawned)
        assertEquals(2, res.players.count { it.isTargetDrone && it.isAlive })
        assertEquals(2, res.waveKillsRemaining)
        assertEquals(5, res.threatLevel)
        assertEquals(26, res.aiDamageCurrent)
        assertEquals(174, res.players.first { it.id == "P1" }.health)
    }

    @Test
    fun profileRankState_winRanksUpAndTwoConsecutiveLossesDemote() {
        val start = ProfileRankState(tier = RankTier.BRONZE, stars = 0, wins = 0, losses = 0, consecutiveLosses = 0)
        val (silver, winMsg1) = start.applyWin()
        assertEquals(RankTier.SILVER, silver.tier)
        assertEquals(1, silver.wins)
        assertEquals(0, silver.consecutiveLosses)
        assertTrue(winMsg1.contains("RANK UP"))

        val (gold, _) = silver.applyWin()
        assertEquals(RankTier.GOLD, gold.tier)

        val (afterLoss1, lossMsg1) = gold.applyLoss()
        assertEquals(RankTier.GOLD, afterLoss1.tier)
        assertEquals(1, afterLoss1.consecutiveLosses)
        assertTrue(lossMsg1.contains("1/2"))

        // Two consecutive losses demote from GOLD -> SILVER and reset streak
        val (afterLoss2, lossMsg2) = afterLoss1.applyLoss()
        assertEquals(RankTier.SILVER, afterLoss2.tier)
        assertEquals(0, afterLoss2.consecutiveLosses)
        assertTrue(lossMsg2.contains("RANK DOWN"))

        // A win resets a 1-loss streak
        val (oneLoss, _) = afterLoss2.applyLoss()
        assertEquals(1, oneLoss.consecutiveLosses)
        val (backToGold, _) = oneLoss.applyWin()
        assertEquals(RankTier.GOLD, backToGold.tier)
        assertEquals(0, backToGold.consecutiveLosses)
    }

    @Test
    fun hudLayoutConfig_serializeDeserializeRoundTripAndClampsBounds() {
        val base = HudLayoutConfig.default()
            .withControl(HudControlId.FIRE, HudControlConfig(xNorm = 0.80f, yNorm = 0.65f, scale = 1.45f))
            .withControl(HudControlId.MOVE_PAD, HudControlConfig(xNorm = -5f, yNorm = 5f, scale = 9f))

        val encoded = base.serialize()
        val decoded = HudLayoutConfig.deserialize(encoded)

        val fire = decoded.get(HudControlId.FIRE)
        assertEquals(0.80f, fire.xNorm, 0.001f)
        assertEquals(0.65f, fire.yNorm, 0.001f)
        assertEquals(1.45f, fire.scale, 0.001f)

        val move = decoded.get(HudControlId.MOVE_PAD)
        assertEquals(0.06f, move.xNorm, 0.001f)
        assertEquals(0.92f, move.yNorm, 0.001f)
        assertEquals(1.6f, move.scale, 0.001f)
    }

    @Test
    fun matchManager_bossEveryFiveLevelsAndLevel100FinalBossVictory() {
        val mm = MatchManager(HealthManager(), TeamManager())

        assertFalse(MatchManager.isBossLevel(1))
        assertFalse(MatchManager.isBossLevel(4))
        assertTrue(MatchManager.isBossLevel(5))
        assertTrue(MatchManager.isBossLevel(10))
        assertTrue(MatchManager.isBossLevel(95))
        assertTrue(MatchManager.isBossLevel(100))
        assertFalse(MatchManager.isFinalBossLevel(5))
        assertTrue(MatchManager.isFinalBossLevel(100))

        val wave5 = mm.buildWaveEnemies(5)
        val leader = wave5.firstOrNull { it.isBoss }
        assertNotNull(leader)
        assertFalse(leader!!.isFinalBoss)
        assertEquals(1.55f, leader.bossScale, 0.01f)

        val wave100 = mm.buildWaveEnemies(100)
        val finalBoss = wave100.firstOrNull { it.isFinalBoss }
        assertNotNull(finalBoss)
        assertEquals(2400, finalBoss!!.maxHealth)
        assertEquals(1.95f, finalBoss.bossScale, 0.01f)

        // Boss headshot deals scaled damage (220 on Leader, 260 on Final Boss) instead of instant KO
        val hm = HealthManager()
        val leaderHead = hm.applyZoneDamage(leader, HitZone.HEAD, overrideDamage = 220)
        assertEquals(220, leaderHead.appliedDamage)
        assertTrue(leaderHead.updatedVictim.isAlive)

        val finalHead = hm.applyZoneDamage(finalBoss, HitZone.HEAD, overrideDamage = 260)
        assertEquals(260, finalHead.appliedDamage)
        assertTrue(finalHead.updatedVictim.isAlive)

        // Clearing Level 100 finishes campaign with Champion victory
        val player = PlayerState(id = "P1", name = "HERO", team = Team.ALPHA, x = 0f, z = -10f, health = 200)
        val deadBoss = finalBoss.copy(health = 0, isAlive = false)
        val clearRes = mm.stepSimulation(
            mode = GameMode.ONE_V_ONE,
            localPlayerId = "P1",
            players = listOf(player, deadBoss),
            obstacles = emptyList(),
            beacon = ArenaBeacon(),
            projectiles = emptyList(),
            hitTexts = emptyList(),
            killFeed = emptyList(),
            deltaSec = 0.05f,
            timeRemainingSec = 600,
            elapsedSec = 300f,
            isSoloWaveMode = true,
            waveNumber = 100,
            waveKillsRemaining = 0,
            totalWaveKills = 250,
            soloLivesRemaining = 2,
        )
        assertTrue(clearRes.isFinalBossVictory)
        assertTrue(clearRes.matchEnded)
    }

    @Test
    fun playerManager_subSteppedCollisionBlocksPassingThroughSolidWall() {
        val pm = PlayerManager()
        val mm = MatchManager(HealthManager(), TeamManager())
        val obstacles = mm.buildDefaultObstacles()
        val wall = obstacles.first { it.id == "wall_alpha_center" } // centered at (0, -15.5)

        val beforeWall = PlayerState(
            id = "P1", name = "ME", team = Team.ALPHA,
            x = 0f, z = wall.z - 1.2f, yaw = 0f,
        )
        // Large forward delta that would tunnel straight through the wall without sub-stepping
        val moved = pm.stepMovement(beforeWall, joyX = 0f, joyY = 1f, deltaSec = 0.8f, obstacles = obstacles)
        assertTrue("Player must not pass through solid wall (z=${moved.z}, wallZ=${wall.z})", moved.z < wall.z)

        // Verify static LOS helper used by viewport also blocks sight across solid walls
        assertFalse(
            MatchManager.hasLineOfSightStatic(0f, 1.55f, wall.z - 3f, 0f, 1.55f, wall.z + 3f, obstacles),
        )
    }
}
