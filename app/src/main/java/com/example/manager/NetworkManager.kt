package com.example.manager

import android.content.Context
import android.net.wifi.WifiManager
import com.example.model.DiscoveredRoom
import com.example.model.GameMode
import com.example.model.NetworkStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.ConcurrentHashMap

interface NetworkEventListener {
    fun onRoomDiscovered(room: DiscoveredRoom)
    fun onPacketReceived(senderIp: String, json: JSONObject)
    fun onClientDisconnected(playerId: String)
    fun onHostDisconnected()
    fun onNetworkStatusChanged(status: NetworkStatus, message: String? = null)
    fun onNetworkError(error: String)
}

/**
 * Real offline-first Local Wi-Fi / Mobile Hotspot / LAN multiplayer engine.
 * - UDP Broadcast discovery (port 45678)
 * - TCP Authoritative Host Server (port 45679, up to 12 clients)
 * - Automatic client reconnection & Host Migration handoff notifications
 */
class NetworkManager(
    private val context: Context,
    private val scope: CoroutineScope,
    private val listener: NetworkEventListener,
) {
    private val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
    private var multicastLock: WifiManager.MulticastLock? = null

    private var serverSocket: ServerSocket? = null
    private var hostAcceptJob: Job? = null
    private var beaconBroadcastJob: Job? = null
    private var discoveryListenJob: Job? = null
    private var clientSocket: Socket? = null
    private var clientWriter: BufferedWriter? = null
    private var clientReadJob: Job? = null
    private var reconnectJob: Job? = null

    private val clientHandlers = ConcurrentHashMap<String, ClientConnection>()
    private val pendingSockets = ConcurrentHashMap<String, BufferedWriter>()

    @Volatile
    private var currentBeaconProvider: (() -> DiscoveredRoom)? = null
    @Volatile
    private var lastHostIp: String? = null
    @Volatile
    private var lastJoinPayload: String? = null
    @Volatile
    private var intentionalDisconnect = false

    private data class ClientConnection(
        val tempKey: String,
        val socket: Socket,
        val writer: BufferedWriter,
        var playerId: String? = null,
    )

    fun resolveLocalIpv4(): String {
        return try {
            val interfaces = NetworkInterface.getNetworkInterfaces() ?: return "127.0.0.1"
            val candidates = mutableListOf<String>()
            for (nif in interfaces) {
                if (!nif.isUp || nif.isLoopback) continue
                for (addr in nif.inetAddresses) {
                    if (addr is Inet4Address && !addr.isLoopbackAddress) {
                        val ip = addr.hostAddress ?: continue
                        if (nif.name.contains("wlan", true) || nif.name.contains("ap", true) ||
                            ip.startsWith("192.168.") || ip.startsWith("10.")
                        ) {
                            candidates.add(0, ip)
                        } else {
                            candidates.add(ip)
                        }
                    }
                }
            }
            candidates.firstOrNull() ?: "127.0.0.1"
        } catch (_: Exception) {
            "127.0.0.1"
        }
    }

    fun startDiscoveryListener() {
        if (discoveryListenJob?.isActive == true) return
        acquireMulticastLock()
        discoveryListenJob = scope.launch(Dispatchers.IO) {
            var socket: DatagramSocket? = null
            try {
                socket = DatagramSocket(null).apply {
                    reuseAddress = true
                    bind(InetSocketAddress(NetworkProtocol.UDP_DISCOVERY_PORT))
                    soTimeout = 1500
                }
                val buffer = ByteArray(2048)
                while (isActive) {
                    val packet = DatagramPacket(buffer, buffer.size)
                    try {
                        socket.receive(packet)
                        val text = String(packet.data, 0, packet.length, Charsets.UTF_8)
                        val senderIp = packet.address?.hostAddress ?: continue
                        val room = NetworkProtocol.decodeDiscoveryBeacon(text, senderIp)
                        if (room != null) {
                            listener.onRoomDiscovered(room)
                        }
                    } catch (_: java.net.SocketTimeoutException) {
                        // Keep listening cleanly
                    }
                }
            } catch (ex: Exception) {
                listener.onNetworkError("LAN discovery unavailable: ${ex.localizedMessage ?: "socket error"}")
            } finally {
                try {
                    socket?.close()
                } catch (_: Exception) {
                }
            }
        }
    }

    fun stopDiscoveryListener() {
        discoveryListenJob?.cancel()
        discoveryListenJob = null
    }

    fun startHostServer(beaconProvider: () -> DiscoveredRoom) {
        stopAll()
        intentionalDisconnect = false
        currentBeaconProvider = beaconProvider
        acquireMulticastLock()

        hostAcceptJob = scope.launch(Dispatchers.IO) {
            try {
                val server = ServerSocket().apply {
                    reuseAddress = true
                    bind(InetSocketAddress(NetworkProtocol.TCP_GAME_PORT))
                }
                serverSocket = server
                listener.onNetworkStatusChanged(NetworkStatus.HOSTING)

                while (isActive) {
                    val client = server.accept()
                    client.tcpNoDelay = true
                    val tempKey = "${client.inetAddress.hostAddress}:${client.port}"
                    if (clientHandlers.size >= NetworkProtocol.MAX_PLAYERS_HARD_CAP) {
                        runCatching {
                            val out = BufferedWriter(OutputStreamWriter(client.getOutputStream(), Charsets.UTF_8))
                            out.write(
                                NetworkProtocol.encodeSimple(NetworkProtocol.TYPE_JOIN_ERR) {
                                    put("reason", "Room full (max 12 players).")
                                },
                            )
                            out.newLine()
                            out.flush()
                            client.close()
                        }
                        continue
                    }

                    val writer = BufferedWriter(OutputStreamWriter(client.getOutputStream(), Charsets.UTF_8))
                    val conn = ClientConnection(tempKey, client, writer)
                    clientHandlers[tempKey] = conn
                    pendingSockets[tempKey] = writer
                    launchClientReader(conn)
                }
            } catch (ex: Exception) {
                if (!intentionalDisconnect) {
                    listener.onNetworkStatusChanged(NetworkStatus.ERROR, ex.localizedMessage)
                }
            }
        }

        beaconBroadcastJob = scope.launch(Dispatchers.IO) {
            var udp: DatagramSocket? = null
            try {
                udp = DatagramSocket().apply { broadcast = true }
                val broadcastAddresses = buildBroadcastTargets()
                while (isActive) {
                    val beacon = currentBeaconProvider?.invoke()
                    if (beacon != null) {
                        val payload = NetworkProtocol.encodeDiscoveryBeacon(beacon).toByteArray(Charsets.UTF_8)
                        for (addr in broadcastAddresses) {
                            runCatching {
                                udp.send(
                                    DatagramPacket(
                                        payload,
                                        payload.size,
                                        addr,
                                        NetworkProtocol.UDP_DISCOVERY_PORT,
                                    ),
                                )
                            }
                        }
                    }
                    delay(1200)
                }
            } catch (_: Exception) {
                // Non-fatal if hotspot restricts broadcast; direct IP join still works
            } finally {
                runCatching { udp?.close() }
            }
        }
    }

    private fun buildBroadcastTargets(): List<InetAddress> {
        val list = mutableSetOf<InetAddress>()
        runCatching { list.add(InetAddress.getByName("255.255.255.255")) }
        val localIp = resolveLocalIpv4()
        if (NetworkProtocol.isValidIpAddress(localIp) && localIp != "127.0.0.1") {
            val prefix = localIp.substringBeforeLast('.')
            runCatching { list.add(InetAddress.getByName("$prefix.255")) }
        }
        return list.toList()
    }

    private fun launchClientReader(conn: ClientConnection) {
        scope.launch(Dispatchers.IO) {
            val remoteIp = conn.socket.inetAddress?.hostAddress ?: "0.0.0.0"
            try {
                val reader = BufferedReader(InputStreamReader(conn.socket.getInputStream(), Charsets.UTF_8))
                while (isActive) {
                    val line = reader.readLine() ?: break
                    if (line.length > 16_384) continue // guard oversized frames
                    val json = runCatching { JSONObject(line) }.getOrNull() ?: continue
                    val type = json.optString("type")
                    if (type == NetworkProtocol.TYPE_JOIN_REQ) {
                        val pid = json.optString("playerId")
                        if (pid.isNotBlank()) {
                            conn.playerId = pid
                            pendingSockets.remove(conn.tempKey)
                        }
                    }
                    listener.onPacketReceived(remoteIp, json)
                }
            } catch (_: Exception) {
                // Handled in finally
            } finally {
                clientHandlers.remove(conn.tempKey)
                pendingSockets.remove(conn.tempKey)
                runCatching { conn.socket.close() }
                conn.playerId?.let { listener.onClientDisconnected(it) }
            }
        }
    }

    fun sendToPlayer(playerId: String, line: String) {
        scope.launch(Dispatchers.IO) {
            val conn = clientHandlers.values.firstOrNull { it.playerId == playerId } ?: return@launch
            writeSafe(conn.writer, line)
        }
    }

    fun broadcastToClients(line: String) {
        scope.launch(Dispatchers.IO) {
            for (conn in clientHandlers.values) {
                writeSafe(conn.writer, line)
            }
        }
    }

    fun connectToHost(
        hostIp: String,
        tcpPort: Int = NetworkProtocol.TCP_GAME_PORT,
        playerId: String,
        playerName: String,
        roomCode: String,
        requestedMode: GameMode,
    ) {
        stopAll()
        intentionalDisconnect = false
        lastHostIp = hostIp
        val joinLine = NetworkProtocol.encodeSimple(NetworkProtocol.TYPE_JOIN_REQ) {
            put("playerId", playerId)
            put("playerName", playerName)
            put("roomCode", roomCode)
            put("mode", requestedMode.name)
        }
        lastJoinPayload = joinLine
        listener.onNetworkStatusChanged(NetworkStatus.CONNECTING)

        clientReadJob = scope.launch(Dispatchers.IO) {
            try {
                val socket = Socket()
                socket.connect(InetSocketAddress(hostIp, tcpPort), 4000)
                socket.tcpNoDelay = true
                clientSocket = socket
                val writer = BufferedWriter(OutputStreamWriter(socket.getOutputStream(), Charsets.UTF_8))
                clientWriter = writer
                writeSafe(writer, joinLine)
                listener.onNetworkStatusChanged(NetworkStatus.CONNECTED)

                val reader = BufferedReader(InputStreamReader(socket.getInputStream(), Charsets.UTF_8))
                while (isActive) {
                    val line = reader.readLine() ?: break
                    if (line.length > 65_536) continue
                    val json = runCatching { JSONObject(line) }.getOrNull() ?: continue
                    listener.onPacketReceived(hostIp, json)
                }
                if (!intentionalDisconnect) {
                    listener.onHostDisconnected()
                }
            } catch (ex: Exception) {
                if (!intentionalDisconnect) {
                    listener.onNetworkStatusChanged(NetworkStatus.ERROR, ex.localizedMessage)
                    listener.onNetworkError("Could not reach host at $hostIp:$tcpPort")
                }
            } finally {
                runCatching { clientSocket?.close() }
                clientSocket = null
                clientWriter = null
            }
        }
    }

    fun sendToHost(line: String) {
        scope.launch(Dispatchers.IO) {
            val writer = clientWriter ?: return@launch
            writeSafe(writer, line)
        }
    }

    fun attemptReconnect(onFailed: () -> Unit) {
        val ip = lastHostIp ?: return onFailed()
        val joinLine = lastJoinPayload ?: return onFailed()
        if (reconnectJob?.isActive == true) return
        listener.onNetworkStatusChanged(NetworkStatus.RECONNECTING)
        reconnectJob = scope.launch(Dispatchers.IO) {
            repeat(3) { attempt ->
                delay(1200L * (attempt + 1))
                if (intentionalDisconnect) return@launch
                try {
                    val socket = Socket()
                    socket.connect(InetSocketAddress(ip, NetworkProtocol.TCP_GAME_PORT), 2500)
                    socket.tcpNoDelay = true
                    clientSocket = socket
                    val writer = BufferedWriter(OutputStreamWriter(socket.getOutputStream(), Charsets.UTF_8))
                    clientWriter = writer
                    writeSafe(writer, joinLine)
                    listener.onNetworkStatusChanged(NetworkStatus.CONNECTED)

                    val reader = BufferedReader(InputStreamReader(socket.getInputStream(), Charsets.UTF_8))
                    while (isActive) {
                        val line = reader.readLine() ?: break
                        val json = runCatching { JSONObject(line) }.getOrNull() ?: continue
                        listener.onPacketReceived(ip, json)
                    }
                    if (!intentionalDisconnect) listener.onHostDisconnected()
                    return@launch
                } catch (_: Exception) {
                    // retry next attempt
                }
            }
            if (!intentionalDisconnect) onFailed()
        }
    }

    private fun writeSafe(writer: BufferedWriter, line: String) {
        synchronized(writer) {
            try {
                writer.write(line)
                writer.newLine()
                writer.flush()
            } catch (_: Exception) {
                // Dead socket will be cleaned by reader coroutine
            }
        }
    }

    fun stopAll() {
        intentionalDisconnect = true
        reconnectJob?.cancel()
        reconnectJob = null
        beaconBroadcastJob?.cancel()
        beaconBroadcastJob = null
        hostAcceptJob?.cancel()
        hostAcceptJob = null
        clientReadJob?.cancel()
        clientReadJob = null
        currentBeaconProvider = null

        runCatching { serverSocket?.close() }
        serverSocket = null
        runCatching { clientSocket?.close() }
        clientSocket = null
        clientWriter = null

        clientHandlers.values.forEach { runCatching { it.socket.close() } }
        clientHandlers.clear()
        pendingSockets.clear()
        releaseMulticastLock()
    }

    private fun acquireMulticastLock() {
        try {
            if (multicastLock == null) {
                multicastLock = wifiManager?.createMulticastLock("ar_arena_lan_lock")?.apply {
                    setReferenceCounted(false)
                }
            }
            if (multicastLock?.isHeld == false) {
                multicastLock?.acquire()
            }
        } catch (_: Exception) {
            // Safe fallback if system restricts multicast lock
        }
    }

    private fun releaseMulticastLock() {
        try {
            if (multicastLock?.isHeld == true) {
                multicastLock?.release()
            }
        } catch (_: Exception) {
        }
    }
}
