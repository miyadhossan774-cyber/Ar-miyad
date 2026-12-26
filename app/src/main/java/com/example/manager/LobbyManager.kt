package com.example.manager

import com.example.model.DiscoveredRoom

/**
 * Manages discovered LAN rooms, stale-room pruning, and room code / host IP resolution.
 */
class LobbyManager {
    private val roomMap = linkedMapOf<String, DiscoveredRoom>()

    @Synchronized
    fun upsertRoom(room: DiscoveredRoom): List<DiscoveredRoom> {
        val key = "${room.hostIp}:${room.roomCode}"
        roomMap[key] = room.copy(lastSeenMs = System.currentTimeMillis())
        return pruneAndSnapshot()
    }

    @Synchronized
    fun pruneAndSnapshot(nowMs: Long = System.currentTimeMillis(), ttlMs: Long = 5500L): List<DiscoveredRoom> {
        val iterator = roomMap.entries.iterator()
        while (iterator.hasNext()) {
            val entry = iterator.next()
            if (nowMs - entry.value.lastSeenMs > ttlMs) {
                iterator.remove()
            }
        }
        return roomMap.values.sortedByDescending { it.lastSeenMs }
    }

    @Synchronized
    fun resolveJoinTarget(input: String): DiscoveredRoom? {
        val cleaned = input.trim().uppercase()
        if (cleaned.isEmpty()) return null
        val matched = roomMap.values.firstOrNull { it.roomCode.equals(cleaned, ignoreCase = true) }
        if (matched != null) return matched
        if (NetworkProtocol.isValidIpAddress(cleaned)) {
            return DiscoveredRoom(
                roomCode = "DIRECT",
                hostName = "LAN HOST",
                hostIp = cleaned,
                tcpPort = NetworkProtocol.TCP_GAME_PORT,
                mode = com.example.model.GameMode.CUSTOM,
                playerCount = 1,
                maxPlayers = NetworkProtocol.MAX_PLAYERS_HARD_CAP,
            )
        }
        return null
    }

    @Synchronized
    fun clear() {
        roomMap.clear()
    }
}
