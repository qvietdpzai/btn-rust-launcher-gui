package dev.btn.rustlauncher.servers

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class SavedServer(
    val id: String,
    val label: String,
    val host: String,
    val port: Int
)

class ServersStore(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun list(): List<SavedServer> {
        val raw = try {
            prefs.getString(KEY_SERVERS, null)
        } catch (_: Exception) {
            null
        } ?: return emptyList()

        return try {
            val array = JSONArray(raw)
            val out = ArrayList<SavedServer>(array.length())
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val id = obj.optString("id", "")
                val host = obj.optString("host", "")
                if (id.isEmpty() || host.isEmpty()) continue
                out.add(
                    SavedServer(
                        id = id,
                        label = obj.optString("label", ""),
                        host = host,
                        port = obj.optInt("port", DEFAULT_PORT)
                    )
                )
            }
            out
        } catch (_: Exception) {
            // Corrupted JSON -> empty list.
            emptyList()
        }
    }

    fun add(label: String, host: String, port: Int): SavedServer {
        val server = SavedServer(
            id = UUID.randomUUID().toString(),
            label = label.ifBlank { "$host:$port" },
            host = host,
            port = port
        )
        val updated = list().toMutableList()
        updated.add(server)
        save(updated)
        return server
    }

    fun remove(id: String) {
        save(list().filterNot { it.id == id })
    }

    private fun save(servers: List<SavedServer>) {
        val array = JSONArray()
        for (server in servers) {
            array.put(
                JSONObject().apply {
                    put("id", server.id)
                    put("label", server.label)
                    put("host", server.host)
                    put("port", server.port)
                }
            )
        }
        prefs.edit().putString(KEY_SERVERS, array.toString()).apply()
    }

    companion object {
        private const val PREFS_NAME = "btn_servers"
        private const val KEY_SERVERS = "servers"
        private const val DEFAULT_PORT = 25565
    }
}
