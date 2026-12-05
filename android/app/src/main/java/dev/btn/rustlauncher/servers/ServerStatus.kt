package dev.btn.rustlauncher.servers

import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Socket

data class ServerState(
    val online: Boolean,
    val players: Int?,
    val max: Int?,
    val motd: String,
    val pingMs: Int,
    val error: String? = null
)

object ServerPing {

    private const val PROTOCOL_VERSION = 767
    private const val NEXT_STATE_STATUS = 1
    private const val STATUS_REQUEST_LENGTH = 1
    private const val PACKET_ID_STATUS_REQUEST = 0x00
    private const val PACKET_ID_STATUS_RESPONSE = 0x00
    private const val HANDSHAKE_PACKET_ID = 0x00
    private const val MAX_VARINT_BYTES = 5
    private const val MAX_ERROR_LENGTH = 120
    private val LEGACY_COLOR_CODE = Regex("§.")

    fun ping(host: String, port: Int, timeoutMs: Int = 4000): ServerState {
        var socket: Socket? = null
        return try {
            val startNanos = System.nanoTime()
            socket = Socket()
            socket.soTimeout = timeoutMs
            socket.connect(InetSocketAddress(host, port), timeoutMs)

            val input = DataInputStream(socket.getInputStream())
            val output = DataOutputStream(socket.getOutputStream())

            sendHandshake(output, host, port)
            sendStatusRequest(output)

            val json = readStatusResponse(input)
            val pingMs = ((System.nanoTime() - startNanos) / 1_000_000L).toInt()

            parseStatus(json, pingMs)
        } catch (e: Exception) {
            ServerState(
                online = false,
                players = null,
                max = null,
                motd = "",
                pingMs = 0,
                error = shortMessage(e)
            )
        } finally {
            try {
                socket?.close()
            } catch (_: Exception) {
                // Closing a broken socket must not mask the result.
            }
        }
    }

    private fun sendHandshake(output: DataOutputStream, host: String, port: Int) {
        val packet = ByteArrayOutputStream()
        val packetOut = DataOutputStream(packet)
        writeVarInt(packetOut, HANDSHAKE_PACKET_ID)
        writeVarInt(packetOut, PROTOCOL_VERSION)
        writeString(packetOut, host)
        packetOut.writeShort(port)
        writeVarInt(packetOut, NEXT_STATE_STATUS)
        packetOut.flush()

        writeVarInt(output, packet.size())
        output.write(packet.toByteArray())
        output.flush()
    }

    private fun sendStatusRequest(output: DataOutputStream) {
        writeVarInt(output, STATUS_REQUEST_LENGTH)
        writeVarInt(output, PACKET_ID_STATUS_REQUEST)
        output.flush()
    }

    private fun readStatusResponse(input: DataInputStream): String {
        readVarInt(input) // packet length
        val packetId = readVarInt(input)
        if (packetId != PACKET_ID_STATUS_RESPONSE) {
            throw IOException("Unexpected packet id $packetId")
        }
        val jsonLength = readVarInt(input)
        if (jsonLength < 0) throw IOException("Negative JSON length $jsonLength")
        val jsonBytes = ByteArray(jsonLength)
        input.readFully(jsonBytes)
        return String(jsonBytes, Charsets.UTF_8)
    }

    private fun parseStatus(json: String, pingMs: Int): ServerState {
        val root = JSONObject(json)
        val players = root.optJSONObject("players")
        val motd = extractDescription(root.opt("description"))
            .replace(LEGACY_COLOR_CODE, "")
            .trim()
        return ServerState(
            online = true,
            players = players?.optIntOrNull("online"),
            max = players?.optIntOrNull("max"),
            motd = motd,
            pingMs = pingMs,
            error = null
        )
    }

    private fun JSONObject.optIntOrNull(name: String): Int? =
        if (has(name) && !isNull(name)) optInt(name) else null

    // `description` may be a plain String, a chat object, or nested `extra` parts.
    private fun extractDescription(value: Any?): String {
        if (value == null || value == JSONObject.NULL) return ""
        return when (value) {
            is String -> value
            is JSONObject -> {
                val sb = StringBuilder()
                sb.append(value.optString("text", ""))
                val extra = value.optJSONArray("extra")
                if (extra != null) {
                    for (i in 0 until extra.length()) {
                        sb.append(extractDescription(extra.opt(i)))
                    }
                }
                sb.toString()
            }
            else -> value.toString()
        }
    }

    private fun writeString(out: DataOutputStream, value: String) {
        val bytes = value.toByteArray(Charsets.UTF_8)
        writeVarInt(out, bytes.size)
        out.write(bytes)
    }

    /** Writes a non-negative 32-bit integer as a base-128 VarInt (7-bit groups, LSB first). */
    fun writeVarInt(out: DataOutputStream, value: Int) {
        var remaining = value
        while (true) {
            val next = remaining ushr 7
            if (next == 0) {
                out.writeByte(remaining)
                return
            }
            out.writeByte((remaining and 0x7F) or 0x80)
            remaining = next
        }
    }

    /** Reads a non-negative 32-bit VarInt, up to 5 bytes. */
    fun readVarInt(input: DataInputStream): Int {
        var result = 0
        var shift = 0
        var bytesRead = 0
        while (true) {
            val byte = input.readByte().toInt() and 0xFF
            result = result or ((byte and 0x7F) shl shift)
            shift += 7
            bytesRead += 1
            if (byte and 0x80 == 0) return result
            if (bytesRead >= MAX_VARINT_BYTES) throw IOException("VarInt too long")
        }
    }

    private fun shortMessage(e: Exception): String {
        val raw = e.message?.takeIf { it.isNotBlank() } ?: e.javaClass.simpleName
        return raw.substringBefore('\n').substringBefore('\r').take(MAX_ERROR_LENGTH)
    }
}
