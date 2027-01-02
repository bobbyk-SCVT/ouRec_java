/*
 * ARCH CONTRACT — LocalSessionServer
 * Role: Lightweight LAN-only HTTP server exchanging ActiveSessionMirror JSON between same-Wi-Fi household devices.
 * Owns: Ephemeral ServerSocket lifecycle, /session GET (serve local state) & POST (receive peer state), and latest peer Flow.
 * Does NOT own: SAF cloud folder sync (SafFolderSyncProvider), library storage, or CookingScreen UI rendering.
 * Depends on: data.schema.ActiveSessionMirror, android.net.wifi.WifiManager, java.net.ServerSocket
 * Invariant: LAN-only; never expose outside local Wi-Fi, never carry keyboard focus or raw audio, and close cleanly in stop().
 */
package com.local.recipebook.domain.devices

import android.content.Context
import android.net.wifi.WifiManager
import com.local.recipebook.data.schema.ActiveSessionMirror
import com.local.recipebook.data.schema.SessionSyncMode
import java.net.HttpURLConnection
import java.net.ServerSocket
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class LocalSessionServer(private val context: Context) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        coerceInputValues = true
    }

    private var serverSocket: ServerSocket? = null
    private var serverThread: Thread? = null

    @Volatile
    private var latestLocalMirror: ActiveSessionMirror? = null

    private val _syncMode = MutableStateFlow(SessionSyncMode.SOLO)
    val syncMode: StateFlow<SessionSyncMode> = _syncMode.asStateFlow()

    private val _peerMirrors = MutableStateFlow<Map<String, ActiveSessionMirror>>(emptyMap())
    val peerMirrors: StateFlow<Map<String, ActiveSessionMirror>> = _peerMirrors.asStateFlow()

    fun updateLocalMirror(mirror: ActiveSessionMirror) {
        latestLocalMirror = mirror
    }

    fun setSyncMode(mode: SessionSyncMode) {
        _syncMode.value = mode
    }

    fun ensureStartedAndGetUrl(): String? {
        val ip = getLocalWifiIp() ?: return null
        if (serverSocket == null || serverSocket?.isClosed == true) {
            serverSocket = ServerSocket(0)
            val socket = serverSocket!!
            serverThread = Thread {
                while (!socket.isClosed) {
                    try {
                        val client = socket.accept()
                        client.use { s ->
                            val reader = s.getInputStream().bufferedReader(Charsets.UTF_8)
                            val requestLine = reader.readLine() ?: return@use
                            var contentLength = 0
                            while (true) {
                                val line = reader.readLine() ?: break
                                if (line.isEmpty()) break
                                if (line.startsWith("Content-Length:", ignoreCase = true)) {
                                    contentLength = line.substringAfter(":").trim().toIntOrNull() ?: 0
                                }
                            }

                            val out = s.getOutputStream()
                            if (requestLine.startsWith("POST ", ignoreCase = true) && contentLength > 0) {
                                val buf = CharArray(contentLength)
                                var read = 0
                                while (read < contentLength) {
                                    val n = reader.read(buf, read, contentLength - read)
                                    if (n <= 0) break
                                    read += n
                                }
                                val body = String(buf, 0, read)
                                runCatching { json.decodeFromString<ActiveSessionMirror>(body) }.getOrNull()?.let { peer ->
                                    if (peer.deviceInstallId.isNotBlank()) {
                                        val next = _peerMirrors.value.toMutableMap()
                                        val prev = next[peer.deviceInstallId]
                                        if (prev == null || peer.updatedAtEpochMs >= prev.updatedAtEpochMs) {
                                            next[peer.deviceInstallId] = peer
                                            _peerMirrors.value = next
                                            _syncMode.value = SessionSyncMode.LIVE_PEER
                                        }
                                    }
                                }
                                val ack = """{"ok":true}""".toByteArray(Charsets.UTF_8)
                                val header = "HTTP/1.1 200 OK\r\nContent-Type: application/json\r\nContent-Length: ${ack.size}\r\nConnection: close\r\n\r\n"
                                out.write(header.toByteArray(Charsets.US_ASCII))
                                out.write(ack)
                                out.flush()
                            } else {
                                val payload = latestLocalMirror?.let { json.encodeToString(it) } ?: "{}"
                                val bytes = payload.toByteArray(Charsets.UTF_8)
                                val header = "HTTP/1.1 200 OK\r\nContent-Type: application/json\r\nContent-Length: ${bytes.size}\r\nConnection: close\r\n\r\n"
                                out.write(header.toByteArray(Charsets.US_ASCII))
                                out.write(bytes)
                                out.flush()
                            }
                        }
                    } catch (_: Exception) {
                        // Socket closed or peer disconnected
                    }
                }
            }.apply {
                isDaemon = true
                start()
            }
        }
        return "http://$ip:${serverSocket!!.localPort}/session"
    }

    suspend fun pushToPeer(peerUrl: String, mirror: ActiveSessionMirror): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = json.encodeToString(mirror).toByteArray(Charsets.UTF_8)
            val conn = (URL(peerUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 1200
                readTimeout = 1500
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Content-Length", payload.size.toString())
            }
            conn.outputStream.use { it.write(payload) }
            val code = conn.responseCode
            conn.disconnect()
            require(code in 200..299) { "Peer returned HTTP $code" }
            _syncMode.value = SessionSyncMode.LIVE_PEER
        }
    }

    suspend fun pullFromPeer(peerUrl: String): Result<ActiveSessionMirror> = withContext(Dispatchers.IO) {
        runCatching {
            val conn = (URL(peerUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 1200
                readTimeout = 1500
            }
            val code = conn.responseCode
            val raw = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            conn.disconnect()
            require(code in 200..299) { "Peer returned HTTP $code" }
            val peer = json.decodeFromString<ActiveSessionMirror>(raw)
            if (peer.deviceInstallId.isNotBlank()) {
                val next = _peerMirrors.value.toMutableMap()
                next[peer.deviceInstallId] = peer
                _peerMirrors.value = next
                _syncMode.value = SessionSyncMode.LIVE_PEER
            }
            peer
        }
    }

    fun stop() {
        runCatching { serverSocket?.close() }
        serverSocket = null
        serverThread = null
        _syncMode.value = SessionSyncMode.SOLO
    }

    @Suppress("DEPRECATION")
    private fun getLocalWifiIp(): String? {
        val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
        val ipInt = wm.connectionInfo?.ipAddress ?: return null
        if (ipInt == 0) return null
        return "${ipInt and 0xff}.${ipInt shr 8 and 0xff}.${ipInt shr 16 and 0xff}.${ipInt shr 24 and 0xff}"
    }
}
