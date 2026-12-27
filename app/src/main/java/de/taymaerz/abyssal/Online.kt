package de.taymaerz.abyssal

import android.os.Handler
import android.os.Looper
import de.taymaerz.abyssal.core.tr
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * Verbindung zum Raumserver (`server/index.js`) für „Krieg der Dörfer“ übers Internet.
 *
 * Der Server rechnet nichts. Er hält Seed, Regeln, Sitze, Chat und die Zugliste eines Raums; jedes
 * Gerät spielt die Züge auf demselben Seed nach. Alle Antworten kommen auf dem Hauptthread an.
 */
object Online {
    /** Standard-Server; lässt sich im Spiel ändern und wird gemerkt. */
    const val DEFAULT_SERVER = "http://45.131.65.248:2525"
    /** Zugzeiten, die der Server kennt (Sekunden, 0 = ohne Limit). */
    val TURN_CHOICES = listOf(0, 60, 300, 3600, 86400)

    data class Seat(val seat: Int, val name: String, val ai: Boolean, val taken: Boolean)
    /** Ein Zug; [ai] und [timeout] setzt der Server, wenn ihn jemand für einen KI-Sitz oder einen Säumigen schickte. */
    data class MoveEntry(val seat: Int, val move: String, val timeout: Boolean = false, val ai: Boolean = false)
    data class ChatLine(val seat: Int, val name: String, val text: String)

    /** Sicht auf einen Raum; [moves] beginnt bei Zug Nummer [since], [chat] bei Zeile [chatSince]. */
    data class Room(
        val code: String,
        val seed: Long,
        val started: Boolean,
        val seats: List<Seat>,
        val since: Int,
        val total: Int,
        val moves: List<MoveEntry>,
        val rules: String = "",
        val title: String = "",
        val public: Boolean = false,
        val turnSeconds: Int = 0,
        val finished: Boolean = false,
        val chatSince: Int = 0,
        val chatTotal: Int = 0,
        val chat: List<ChatLine> = emptyList(),
        /** Restzeit des laufenden Zuges in Sekunden; null ohne Zeitlimit. */
        val timeLeft: Int? = null,
    )

    /** Antwort beim Erstellen oder Beitreten: eigener Sitz, Token, Benachrichtigungs-Thema. */
    data class Ticket(val token: String, val seat: Int, val room: Room, val topic: String? = null, val ntfy: String? = null)

    /** Ein Eintrag der öffentlichen Raumliste. */
    data class Listing(val code: String, val title: String, val started: Boolean, val seats: Int, val free: Int, val humans: Int, val turnSeconds: Int, val rules: String)

    data class Rank(val name: String, val rating: Int, val games: Int, val wins: Int)

    /** Optionen eines neuen Raums. */
    data class Setup(val name: String, val ai: List<Boolean>, val rules: String, val title: String, val public: Boolean, val turnSeconds: Int)

    class Failure(val status: Int, val code: String) : Exception(code)

    private val main = Handler(Looper.getMainLooper())

    fun create(server: String, setup: Setup, done: (Ticket?, String?) -> Unit) {
        val seats = JSONArray().apply { setup.ai.forEach { put(JSONObject().put("ai", it)) } }
        val body = JSONObject().put("name", setup.name).put("seats", seats).put("rules", setup.rules)
            .put("title", setup.title).put("public", setup.public).put("turnSeconds", setup.turnSeconds)
        call(server, "POST", "/rooms", body, done) { ticket(it) }
    }

    fun join(server: String, code: String, name: String, done: (Ticket?, String?) -> Unit) =
        call(server, "POST", "/rooms/${code.trim().uppercase()}/join", JSONObject().put("name", name), done) { ticket(it) }

    /** Eigener Sitz zu einem gemerkten Token. */
    fun me(server: String, code: String, token: String, done: (Ticket?, String?) -> Unit) =
        call(server, "POST", "/rooms/$code/me", JSONObject().put("token", token), done) { ticket(it) }

    fun poll(server: String, code: String, since: Int, chatSince: Int, done: (Room?, String?) -> Unit) =
        call(server, "GET", "/rooms/${code.trim().uppercase()}?since=$since&chat=$chatSince", null, done) { room(it) }

    fun start(server: String, code: String, token: String, done: (Room?, String?) -> Unit) =
        call(server, "POST", "/rooms/$code/start", JSONObject().put("token", token), done) { room(it.getJSONObject("room")) }

    fun handToAi(server: String, code: String, token: String, seat: Int, done: (Room?, String?) -> Unit) =
        call(server, "POST", "/rooms/$code/ai", JSONObject().put("token", token).put("seat", seat), done) { room(it.getJSONObject("room")) }

    /** Schickt einen Zug an Stelle [index]; [next] ist der Sitz, der danach dran ist (für die Benachrichtigung). */
    fun move(server: String, code: String, token: String, seat: Int, index: Int, move: String, next: Int, done: (Int?, String?) -> Unit) =
        call(server, "POST", "/rooms/$code/move",
            JSONObject().put("token", token).put("seat", seat).put("index", index).put("move", move).put("next", next), done) { it.getInt("total") }

    fun chat(server: String, code: String, token: String, text: String, done: (Int?, String?) -> Unit) =
        call(server, "POST", "/rooms/$code/chat", JSONObject().put("token", token).put("text", text), done) { it.getInt("chatTotal") }

    /** Meldet das Ergebnis (Sitze vom Sieger abwärts) und bekommt die Rangliste zurück. */
    fun result(server: String, code: String, token: String, order: List<Int>, done: (List<Rank>?, String?) -> Unit) =
        call(server, "POST", "/rooms/$code/result", JSONObject().put("token", token).put("order", JSONArray(order)), done) { ranks(it) }

    fun lobby(server: String, done: (List<Listing>?, String?) -> Unit) =
        call(server, "GET", "/rooms", null, done) { o ->
            val arr = o.getJSONArray("rooms")
            (0 until arr.length()).map { i ->
                val r = arr.getJSONObject(i)
                Listing(r.getString("code"), r.optString("title"), r.optBoolean("started"), r.optInt("seats"), r.optInt("free"),
                    r.optInt("humans"), r.optInt("turnSeconds"), r.optString("rules"))
            }
        }

    fun leaderboard(server: String, done: (List<Rank>?, String?) -> Unit) = call(server, "GET", "/leaderboard", null, done) { ranks(it) }

    // ------------------------------------------------------------------ JSON

    internal fun room(o: JSONObject): Room {
        val seats = o.getJSONArray("seats")
        val moves = o.getJSONArray("moves")
        val chat = o.optJSONArray("chat") ?: JSONArray()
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
                MoveEntry(m.getInt("seat"), m.getString("move"), m.optBoolean("timeout"), m.optBoolean("ai"))
            },
            rules = o.optString("rules"),
            title = o.optString("title"),
            public = o.optBoolean("public"),
            turnSeconds = o.optInt("turnSeconds"),
            finished = o.optBoolean("finished"),
            chatSince = o.optInt("chatSince"),
            chatTotal = o.optInt("chatTotal"),
            chat = (0 until chat.length()).map { i ->
                val c = chat.getJSONObject(i)
                ChatLine(c.optInt("seat"), c.optString("name"), c.optString("text"))
            },
            timeLeft = if (o.isNull("timeLeft") || !o.has("timeLeft")) null else o.getInt("timeLeft"),
        )
    }

    private fun ticket(o: JSONObject) = Ticket(
        o.getString("token"), o.getInt("seat"), room(o.getJSONObject("room")),
        o.optString("topic").ifBlank { null }, if (o.isNull("ntfy")) null else o.optString("ntfy").ifBlank { null },
    )

    private fun ranks(o: JSONObject): List<Rank> {
        val arr = o.optJSONArray("leaderboard") ?: return emptyList()
        return (0 until arr.length()).map { i ->
            val r = arr.getJSONObject(i)
            Rank(r.getString("name"), r.optInt("rating"), r.optInt("games"), r.optInt("wins"))
        }
    }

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

    /** Synchron, für Tests und den Hintergrund-Thread. [token] geht als Kopfzeile mit, damit es nicht in der Adresse steht. */
    internal fun request(server: String, method: String, path: String, body: JSONObject?, token: String? = null): JSONObject {
        val base = server.trim().trimEnd('/').let { if (it.startsWith("http")) it else "http://$it" }
        val conn = URL(base + path).openConnection() as HttpURLConnection
        try {
            conn.requestMethod = method
            conn.connectTimeout = 6000
            conn.readTimeout = 8000
            conn.setRequestProperty("Accept", "application/json")
            if (token != null) conn.setRequestProperty("X-Token", token)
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

    /** Zugzeit als kurzer Text. */
    fun turnLabel(seconds: Int): String = when {
        seconds <= 0 -> tr("ohne Limit", "no limit")
        seconds < 3600 -> tr("${seconds / 60} Min.", "${seconds / 60} min")
        seconds < 86400 -> tr("${seconds / 3600} Std.", "${seconds / 3600} h")
        else -> tr("${seconds / 86400} Tag (Fernpartie)", "${seconds / 86400} day (correspondence)")
    }

    /** Fehlercode des Servers als Satz für Menschen. */
    fun describe(code: String?): String = when (code) {
        null -> ""
        "network" -> tr("Server nicht erreichbar. Internet und Serveradresse prüfen.", "Server unreachable. Check the internet and the server address.")
        "no_room" -> tr("Diesen Raum gibt es nicht (mehr).", "This room does not exist (any more).")
        "full" -> tr("Der Raum ist voll.", "The room is full.")
        "started" -> tr("Das Spiel in diesem Raum läuft schon – du kannst zuschauen.", "The game in this room has already started – you can watch.")
        "server_full" -> tr("Der Server ist gerade voll. Später erneut versuchen.", "The server is full right now. Try again later.")
        "rate_limited", "too_many_rooms" -> tr("Zu viele Anfragen. Kurz warten und erneut versuchen.", "Too many requests. Wait a moment and try again.")
        "out_of_order" -> tr("Jemand war schneller – Stand wird geladen.", "Someone was quicker – reloading.")
        "not_your_seat" -> tr("Das ist nicht dein Dorf.", "That is not your village.")
        "not_in_room" -> tr("Du sitzt nicht in diesem Raum.", "You do not have a seat in this room.")
        "finished" -> tr("Dieser Krieg ist schon entschieden.", "This war is already decided.")
        else -> tr("Fehler vom Server: $code", "Server error: $code")
    }
}
