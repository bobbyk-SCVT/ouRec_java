/*
 * ARCH CONTRACT — LocalChimeServer
 * Role: Lightweight LAN-only HTTP server serving a synthesized double-chime WAV to Cast devices.
 * Owns: Ephemeral ServerSocket lifecycle and in-memory PCM WAV generation.
 * Does NOT own: Cast session control, external network calls, or disk assets.
 * Depends on: android.net.wifi.WifiManager, java.net.ServerSocket
 * Invariant: LAN-only, local in-memory assets only; stop() must cleanly close the socket.
 */
package com.local.recipebook.domain.devices

import android.content.Context
import android.net.wifi.WifiManager
import java.io.ByteArrayOutputStream
import java.net.ServerSocket
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

class LocalChimeServer(private val context: Context) {
    private var serverSocket: ServerSocket? = null
    private var serverThread: Thread? = null
    private val wavBytes: ByteArray by lazy { generateDoubleChimeWav() }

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
                            val input = s.getInputStream().bufferedReader()
                            // Read request headers up to blank line
                            while (true) {
                                val line = input.readLine() ?: break
                                if (line.isEmpty()) break
                            }
                            val out = s.getOutputStream()
                            val header = buildString {
                                append("HTTP/1.1 200 OK\r\n")
                                append("Content-Type: audio/wav\r\n")
                                append("Content-Length: ${wavBytes.size}\r\n")
                                append("Connection: close\r\n\r\n")
                            }
                            out.write(header.toByteArray(Charsets.US_ASCII))
                            out.write(wavBytes)
                            out.flush()
                        }
                    } catch (_: Exception) {
                        // Socket closed or client disconnected
                    }
                }
            }.apply {
                isDaemon = true
                start()
            }
        }
        return "http://$ip:${serverSocket!!.localPort}/chime.wav"
    }

    fun stop() {
        runCatching { serverSocket?.close() }
        serverSocket = null
        serverThread = null
    }

    @Suppress("DEPRECATION")
    private fun getLocalWifiIp(): String? {
        val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
        val ipInt = wm.connectionInfo?.ipAddress ?: return null
        if (ipInt == 0) return null
        return "${ipInt and 0xff}.${ipInt shr 8 and 0xff}.${ipInt shr 16 and 0xff}.${ipInt shr 24 and 0xff}"
    }

    private fun generateDoubleChimeWav(): ByteArray {
        val sampleRate = 22050
        val durationSec = 1.0
        val totalSamples = (sampleRate * durationSec).toInt()
        val pcm = ByteArray(totalSamples * 2)

        for (i in 0 until totalSamples) {
            val t = i.toDouble() / sampleRate
            val tone = when {
                t < 0.25 -> sin(2.0 * PI * 880.0 * t) * exp(-8.0 * t)
                t in 0.30..0.75 -> {
                    val dt = t - 0.30
                    sin(2.0 * PI * 1174.66 * dt) * exp(-6.0 * dt)
                }
                else -> 0.0
            }
            val sample = (tone * 24000).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                .toShort()
            pcm[i * 2] = (sample.toInt() and 0xff).toByte()
            pcm[i * 2 + 1] = ((sample.toInt() shr 8) and 0xff).toByte()
        }

        val out = ByteArrayOutputStream()
        val dataSize = pcm.size
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(36 + dataSize)
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16)
            putShort(1) // PCM
            putShort(1) // Mono
            putInt(sampleRate)
            putInt(sampleRate * 2)
            putShort(2)
            putShort(16)
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(dataSize)
        }.array()

        out.write(header)
        out.write(pcm)
        return out.toByteArray()
    }
}
