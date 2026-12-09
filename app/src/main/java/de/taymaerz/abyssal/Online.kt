package de.taymaerz.abyssal

import android.os.Handler
import android.os.Looper
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * Verbindung zum Raumserver (`server/index.js`) für „Krieg der Dörfer“ übers Internet.
 *
 * Der Server rechnet nichts. Er hält Seed, Sitze und die Zugliste eines Raums; jedes Gerät spielt die
 * Züge auf demselben Seed nach. Alle Antworten kommen auf dem Hauptthread an.
 */
object Online {
    /** Standard-Server; lässt sich im Spiel ändern und wird gemerkt. */
    const val DEFAULT_SERVER = "http://45.131.65.248:2525"

    data class Seat(val seat: Int, val name: String, val ai: Boolean, val taken: Boolean)
    data class MoveEntry(val seat: Int, val move: String)

    /** Sicht auf einen Raum; [moves] beginnt bei Zug Nummer [since]. */
    data class Room(
        val code: String,
        val seed: Long,
        val started: Boolean,
        val seats: List<Seat>,
        val since: Int,
        val total: Int,
        val moves: List<MoveEntry>,
    )

    /** Antwort beim Erstellen oder Beitreten: eigener Sitz plus Token. */
    data class Ticket(val token: String, val seat: Int, val room: Room)

    class Failure(val status: Int, val code: String) : Exception(code)

    private val main = Handler(Looper.getMainLooper())

    fun create(server: String, name: String, ai: List<Boolean>, done: (Ticket?, String?) -> Unit) {
        val seats = JSONArray().apply { ai.forEach { put(JSONObject().put("ai", it)) } }
        call(server, "POST", "/rooms", JSONObject().put("name", name).put("seats", seats), done) { ticket(it) }
    }

    fun join(server: String, code: String, name: String, done: (Ticket?, String?) -> Unit) =
        call(server, "POST", "/rooms/${code.trim().uppercase()}/join", JSONObject().put("name", name), done) { ticket(it) }

    fun poll(server: String, code: String, since: Int, done: (Room?, String?) -> Unit) =
        call(server, "GET", "/rooms/$code?since=$since", null, done) { room(it) }

    fun start(server: String, code: String, token: String, done: (Room?, String?) -> Unit) =
        call(server, "POST", "/rooms/$code/start", JSONObject().put("token", token), done) { room(it.getJSONObject("room")) }

    fun handToAi(server: String, code: String, token: String, seat: Int, done: (Room?, String?) -> Unit) =
        call(server, "POST", "/rooms/$code/ai", JSONObject().put("token", token).put("seat", seat), done) { room(it.getJSONObject("room")) }

    /** Schickt einen Zug an Stelle [index]; die Antwort ist die neue Zuganzahl. */
    fun move(server: String, code: String, token: String, seat: Int, index: Int, move: String, done: (Int?, String?) -> Unit) =
        call(server, "POST", "/rooms/$code/move",
            JSONObject().put("token", token).put("seat", seat).put("index", index).put("move", move), done) { it.getInt("total") }

    // ------------------------------------------------------------------ JSON

    internal fun room(o: JSONObject): Room {
        val seats = o.getJSONArray("seats")
        val moves = o.getJSONArray("moves")
        return Room(
            code = o.getString("code"),
            seed = o.getLong("seed"),
            started = o.getBoolean("started"),
            seats = (0 until seats.length()).map { i ->
                val s = seats.getJSONObject(i)
                Seat(s.getInt("seat"), s.optString("name"), s.optBoolean("ai"), s.optBoolean("taken"))
            },
            since = o.optInt("since"),
            total = o.optInt("total"),
            moves = (0 until moves.length()).map { i ->
                val m = moves.getJSONObject(i)
                MoveEntry(m.getInt("seat"), m.getString("move"))
            },
        )
    }

    private fun ticket(o: JSONObject) = Ticket(o.getString("token"), o.getInt("seat"), room(o.getJSONObject("room")))

    // ------------------------------------------------------------------ HTTP

    private fun <T> call(server: String, method: String, path: String, body: JSONObject?, done: (T?, String?) -> Unit, parse: (JSONObject) -> T) {
        Thread {
            var result: T? = null
            var error: String? = null
            try {
                result = parse(request(server, method, path, body))
            } catch (e: Failure) {
                error = e.code
            } catch (e: Exception) {
                error = "network"
            }
            main.post { done(result, error) }
        }.apply { isDaemon = true }.start()
    }

    private fun request(server: String, method: String, path: String, body: JSONObject?): JSONObject {
        val base = server.trim().trimEnd('/').let { if (it.startsWith("http")) it else "http://$it" }
        val conn = URL(base + path).openConnection() as HttpURLConnection
        try {
            conn.requestMethod = method
            conn.connectTimeout = 6000
            conn.readTimeout = 8000
            conn.setRequestProperty("Accept", "application/json")
            if (body != null) {
                conn.doOutput = true
                conn.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                conn.outputStream.use { it.write(body.toString().toByteArray()) }
            }
            val status = conn.responseCode
            val stream = if (status in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() } ?: "{}"
            val json = runCatching { JSONObject(text) }.getOrElse { JSONObject() }
            if (status !in 200..299) throw Failure(status, json.optString("error", "http_$status"))
            return json
        } finally {
            conn.disconnect()
        }
    }

    /** Fehlercode des Servers als Satz für Menschen. */
    fun describe(code: String?): String = when (code) {
        null -> ""
        "network" -> de.taymaerz.abyssal.core.tr("Server nicht erreichbar. Internet und Serveradresse prüfen.", "Server unreachable. Check the internet and the server address.")
        "no_room" -> de.taymaerz.abyssal.core.tr("Diesen Raum gibt es nicht (mehr).", "This room does not exist (any more).")
        "full" -> de.taymaerz.abyssal.core.tr("Der Raum ist voll.", "The room is full.")
        "started" -> de.taymaerz.abyssal.core.tr("Das Spiel in diesem Raum läuft schon.", "The game in this room has already started.")
        "server_full" -> de.taymaerz.abyssal.core.tr("Der Server ist gerade voll. Später erneut versuchen.", "The server is full right now. Try again later.")
        "out_of_order" -> de.taymaerz.abyssal.core.tr("Jemand war schneller – Stand wird geladen.", "Someone was quicker – reloading.")
        "not_your_seat" -> de.taymaerz.abyssal.core.tr("Das ist nicht dein Dorf.", "That is not your village.")
        else -> de.taymaerz.abyssal.core.tr("Fehler vom Server: $code", "Server error: $code")
    }
}
