package com.example.manager

import com.example.model.ArenaBackground
import com.example.model.ArenaBeacon
import com.example.model.CharacterAppearance
import com.example.model.DiscoveredRoom
import com.example.model.FloatingHitText
import com.example.model.GameMode
import com.example.model.HairStyle
import com.example.model.KillFeedEntry
import com.example.model.OutfitStyle
import com.example.model.PlayerActionAnim
import com.example.model.PlayerState
import com.example.model.ProjectileState
import com.example.model.Team
import org.json.JSONArray
import org.json.JSONObject

/**
 * Lightweight, zero-reflection line-delimited JSON protocol for
 * local Wi-Fi / Mobile Hotspot UDP discovery and TCP match synchronization.
 * Syncs custom character outfits, colors, hair, animations, and host-selected background!
 */
object NetworkProtocol {
    const val UDP_DISCOVERY_PORT = 45678
    const val TCP_GAME_PORT = 45679
    const val MAX_PLAYERS_HARD_CAP = 12
    const val PROTOCOL_VERSION = 2

    const val TYPE_DISCOVER_BEACON = "DISCOVER_BEACON"
    const val TYPE_JOIN_REQ = "JOIN_REQ"
    const val TYPE_JOIN_ACK = "JOIN_ACK"
    const val TYPE_JOIN_ERR = "JOIN_ERR"
    const val TYPE_TEAM_SWITCH = "TEAM_SWITCH"
    const val TYPE_APPEARANCE_UPDATE = "APPEARANCE_UPDATE"
    const val TYPE_MAP_CHANGE = "MAP_CHANGE"
    const val TYPE_START_MATCH = "START_MATCH"
    const val TYPE_PLAYER_INPUT = "PLAYER_INPUT"
    const val TYPE_FIRE_EVENT = "FIRE_EVENT"
    const val TYPE_PULSE_EVENT = "PULSE_EVENT"
    const val TYPE_SHIELD_EVENT = "SHIELD_EVENT"
    const val TYPE_INTERACT_EVENT = "INTERACT_EVENT"
    const val TYPE_EMOTE_EVENT = "EMOTE_EVENT"
    const val TYPE_JUMP_EVENT = "JUMP_EVENT"
    const val TYPE_WORLD_SNAPSHOT = "WORLD_SNAPSHOT"
    const val TYPE_MATCH_END = "MATCH_END"
    const val TYPE_RETURN_LOBBY = "RETURN_LOBBY"
    const val TYPE_LEAVE = "LEAVE"

    private const val CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"

    fun generateRoomCode(seedIp: String, salt: Int = (System.nanoTime() and 0xFFFF).toInt()): String {
        val lastOctet = seedIp.substringAfterLast('.').toIntOrNull() ?: 42
        val combined = ((lastOctet and 0xFF) shl 8) xor (salt and 0xFFFF)
        val chars = CharArray(6)
        var value = combined xor 0x5A3C1
        for (i in 0 until 6) {
            val idx = ((value ushr (i * 4)) + i * 7 + (salt % 31)) and 0x1F
            chars[i] = CODE_ALPHABET[idx]
        }
        return String(chars)
    }

    fun isValidIpAddress(candidate: String): Boolean {
        val parts = candidate.trim().split('.')
        if (parts.size != 4) return false
        return parts.all {
            val n = it.toIntOrNull() ?: return false
            n in 0..255
        }
    }

    fun encodeAppearance(a: CharacterAppearance): JSONObject = JSONObject().apply {
        put("of", a.outfit.name)
        put("hr", a.hairStyle.name)
        put("sc", a.suitColorIndex)
        put("ac", a.accentColorIndex)
        put("sk", a.skinToneIndex)
    }

    fun decodeAppearance(obj: JSONObject?): CharacterAppearance {
        if (obj == null) return CharacterAppearance()
        return CharacterAppearance(
            outfit = runCatching { OutfitStyle.valueOf(obj.optString("of")) }.getOrDefault(OutfitStyle.RONIN),
            hairStyle = runCatching { HairStyle.valueOf(obj.optString("hr")) }.getOrDefault(HairStyle.SPIKY),
            suitColorIndex = obj.optInt("sc", 0).coerceIn(0, CharacterAppearance.SUIT_PALETTE.lastIndex),
            accentColorIndex = obj.optInt("ac", 0).coerceIn(0, CharacterAppearance.ACCENT_PALETTE.lastIndex),
            skinToneIndex = obj.optInt("sk", 1).coerceIn(0, CharacterAppearance.SKIN_PALETTE.lastIndex),
        )
    }

    fun encodeDiscoveryBeacon(room: DiscoveredRoom): String {
        return JSONObject().apply {
            put("v", PROTOCOL_VERSION)
            put("type", TYPE_DISCOVER_BEACON)
            put("roomCode", room.roomCode)
            put("hostName", room.hostName)
            put("hostIp", room.hostIp)
            put("tcpPort", room.tcpPort)
            put("mode", room.mode.name)
            put("bg", room.background.name)
            put("playerCount", room.playerCount)
            put("maxPlayers", room.maxPlayers)
            put("inMatch", room.inMatch)
        }.toString()
    }

    fun decodeDiscoveryBeacon(raw: String, senderIp: String): DiscoveredRoom? {
        return try {
            val obj = JSONObject(raw)
            if (obj.optString("type") != TYPE_DISCOVER_BEACON) return null
            val reportedIp = obj.optString("hostIp").takeIf { isValidIpAddress(it) && it != "0.0.0.0" }
                ?: senderIp
            val mode = runCatching { GameMode.valueOf(obj.optString("mode")) }
                .getOrDefault(GameMode.TWO_V_TWO)
            val bg = runCatching { ArenaBackground.valueOf(obj.optString("bg")) }
                .getOrDefault(ArenaBackground.CYBER_CITY)
            DiscoveredRoom(
                roomCode = obj.optString("roomCode").uppercase().take(8),
                hostName = obj.optString("hostName", "HOST").take(14),
                hostIp = reportedIp,
                tcpPort = obj.optInt("tcpPort", TCP_GAME_PORT),
                mode = mode,
                background = bg,
                playerCount = obj.optInt("playerCount", 1).coerceIn(0, MAX_PLAYERS_HARD_CAP),
                maxPlayers = obj.optInt("maxPlayers", mode.maxPlayers).coerceIn(2, MAX_PLAYERS_HARD_CAP),
                inMatch = obj.optBoolean("inMatch", false),
                lastSeenMs = System.currentTimeMillis(),
            )
        } catch (_: Exception) {
            null
        }
    }

    fun encodeSimple(type: String, block: JSONObject.() -> Unit = {}): String {
        return JSONObject().apply {
            put("v", PROTOCOL_VERSION)
            put("type", type)
            block()
        }.toString()
    }

    fun encodePlayer(p: PlayerState): JSONObject = JSONObject().apply {
        put("id", p.id)
        put("name", p.name)
        put("team", p.team.name)
        put("x", p.x.toDouble())
        put("y", p.y.toDouble())
        put("z", p.z.toDouble())
        put("yaw", p.yaw.toDouble())
        put("pitch", p.pitch.toDouble())
        put("hp", p.health)
        put("sh", p.shieldActive)
        put("shCd", p.shieldCooldownSec.toDouble())
        put("puCd", p.pulseCooldownSec.toDouble())
        put("ammo", p.ammo)
        put("rel", p.isReloading)
        put("score", p.score)
        put("kills", p.kills)
        put("deaths", p.deaths)
        put("alive", p.isAlive)
        put("resp", p.respawnRemainingSec.toDouble())
        put("host", p.isHost)
        put("conn", p.isConnected)
        put("anim", p.animState.name)
        put("animT", p.animTimer.toDouble())
        put("ping", p.pingMs)
        put("app", encodeAppearance(p.appearance))
    }

    fun decodePlayer(obj: JSONObject, localPlayerId: String): PlayerState {
        val id = obj.optString("id")
        return PlayerState(
            id = id,
            name = obj.optString("name", "PLAYER").take(14),
            team = runCatching { Team.valueOf(obj.optString("team")) }.getOrDefault(Team.ALPHA),
            x = obj.optDouble("x", 0.0).toFloat(),
            y = obj.optDouble("y", 0.0).toFloat(),
            z = obj.optDouble("z", 0.0).toFloat(),
            yaw = obj.optDouble("yaw", 0.0).toFloat(),
            pitch = obj.optDouble("pitch", 0.0).toFloat(),
            health = obj.optInt("hp", PlayerState.MAX_HEALTH).coerceIn(0, PlayerState.MAX_HEALTH),
            maxHealth = PlayerState.MAX_HEALTH,
            shieldActive = obj.optBoolean("sh", false),
            shieldCooldownSec = obj.optDouble("shCd", 0.0).toFloat(),
            pulseCooldownSec = obj.optDouble("puCd", 0.0).toFloat(),
            ammo = obj.optInt("ammo", PlayerState.MAX_AMMO).coerceIn(0, PlayerState.MAX_AMMO),
            maxAmmo = PlayerState.MAX_AMMO,
            isReloading = obj.optBoolean("rel", false),
            score = obj.optInt("score", 0),
            kills = obj.optInt("kills", 0),
            deaths = obj.optInt("deaths", 0),
            isAlive = obj.optBoolean("alive", true),
            respawnRemainingSec = obj.optDouble("resp", 0.0).toFloat(),
            isHost = obj.optBoolean("host", false),
            isConnected = obj.optBoolean("conn", true),
            isLocal = id == localPlayerId,
            animState = runCatching { PlayerActionAnim.valueOf(obj.optString("anim")) }
                .getOrDefault(PlayerActionAnim.IDLE),
            animTimer = obj.optDouble("animT", 0.0).toFloat(),
            pingMs = obj.optInt("ping", 0),
            appearance = decodeAppearance(obj.optJSONObject("app")),
        )
    }

    fun encodeWorldSnapshot(
        roomCode: String,
        mode: GameMode,
        background: ArenaBackground,
        inMatch: Boolean,
        alphaScore: Int,
        omegaScore: Int,
        timeRemainingSec: Int,
        players: List<PlayerState>,
        beacon: ArenaBeacon,
        projectiles: List<ProjectileState>,
        hitTexts: List<FloatingHitText>,
        killFeed: List<KillFeedEntry>,
    ): String {
        val playersArr = JSONArray().apply { players.forEach { put(encodePlayer(it)) } }
        val projArr = JSONArray().apply {
            projectiles.take(40).forEach { pr ->
                put(JSONObject().apply {
                    put("id", pr.id)
                    put("ow", pr.ownerId)
                    put("tm", pr.team.name)
                    put("x", pr.x.toDouble())
                    put("y", pr.y.toDouble())
                    put("z", pr.z.toDouble())
                    put("vx", pr.vx.toDouble())
                    put("vy", pr.vy.toDouble())
                    put("vz", pr.vz.toDouble())
                    put("pl", pr.isPulse)
                    put("lf", pr.lifeSec.toDouble())
                })
            }
        }
        val hitArr = JSONArray().apply {
            hitTexts.take(16).forEach { ht ->
                put(JSONObject().apply {
                    put("id", ht.id)
                    put("x", ht.x.toDouble())
                    put("y", ht.y.toDouble())
                    put("z", ht.z.toDouble())
                    put("t", ht.text)
                    put("c", ht.isCrit)
                    put("h", ht.isHeal)
                    put("lf", ht.lifeSec.toDouble())
                })
            }
        }
        val feedArr = JSONArray().apply {
            killFeed.take(4).forEach { kf ->
                put(JSONObject().apply {
                    put("id", kf.id)
                    put("kn", kf.killerName)
                    put("kt", kf.killerTeam.name)
                    put("vn", kf.victimName)
                    put("vt", kf.victimTeam.name)
                    put("m", kf.method)
                    put("ts", kf.createdAtMs)
                })
            }
        }
        return JSONObject().apply {
            put("v", PROTOCOL_VERSION)
            put("type", TYPE_WORLD_SNAPSHOT)
            put("roomCode", roomCode)
            put("mode", mode.name)
            put("bg", background.name)
            put("inMatch", inMatch)
            put("aScore", alphaScore)
            put("oScore", omegaScore)
            put("tLeft", timeRemainingSec)
            put("players", playersArr)
            put("beacon", JSONObject().apply {
                put("owner", beacon.ownerTeam.name)
                put("prog", beacon.captureProgress.toDouble())
                put("cap", beacon.capturingPlayerId ?: "")
            })
            put("proj", projArr)
            put("hits", hitArr)
            put("feed", feedArr)
        }.toString()
    }
}
