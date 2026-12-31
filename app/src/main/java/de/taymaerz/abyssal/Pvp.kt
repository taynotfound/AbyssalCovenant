package de.taymaerz.abyssal

import android.os.Handler
import android.os.Looper
import de.taymaerz.abyssal.core.allied
import de.taymaerz.abyssal.core.Game
import de.taymaerz.abyssal.core.PvpLayout
import de.taymaerz.abyssal.core.pvpInfo
import de.taymaerz.abyssal.core.readPeer
import de.taymaerz.abyssal.core.tr
import org.json.JSONObject
import java.util.concurrent.Executors

/**
 * Multiplayer PvP – zunächst ein Abbild des normalen Spiels: Jeder Spieler führt seinen eigenen
 * Bund in seinem Gebiet, genau wie allein. Die Karte ist aber gemeinsam: Zwischen den Gebieten liegen
 * Neutren, die niemand abbauen oder bebauen kann (siehe [PvpLayout]).
 *
 * Ablauf: Einer öffnet einen Raum (Sitz 0), bis zu drei treten per Code bei, der Gastgeber startet.
 * Dann rechnet jedes Gerät sein eigenes Spiel und lädt alle [SYNC_EVERY] Sekunden sein Gebiet hoch
 * (Felder, Räume, Bauten, dazu Tag, Welle, Herzstein, Ruhm); die Gebiete der anderen werden auf der
 * eigenen Karte angezeigt. Der eigene normale Spielstand ruht so lange.
 */
object Pvp {
    enum class Phase { NONE, SEARCH, LOBBY, MATCH }

    /** Wie eine Partie beginnt: Startwert, Zahl der Sitze (mit KI), eigener Sitz, KI-Sitze am Ende, Spiellänge. */
    data class Start(val seed: Long, val seats: Int, val seat: Int, val ai: Int, val length: String)

    data class Player(val name: String, val seat: Int, val left: Boolean, val day: Int, val wave: Int, val heart: Int, val renown: Int, val over: Boolean)

    const val SYNC_EVERY = 2.0f
    const val LOBBY_EVERY = 1.5f

    var phase = Phase.NONE
        private set
    var code = ""
        private set
    var seat = 0
        private set
    var players: List<Player> = emptyList()
        private set
    var problem: String? = null
        private set
    /** KI-Sitze im Raum (am Ende der Sitzreihe) und Spiellänge (short, normal, long, epic). */
    var ai = 0
        private set
    var length = "normal"
        private set
    /** Matchmaking: Warten in der Schlange. */
    var waited = 0
        private set
    var window = 0
        private set
    var queue = 0
        private set
    private var ticket = ""
    private var reported = false
    val host: Boolean get() = seat == 0 && phase != Phase.NONE
    val inMatch: Boolean get() = phase == Phase.MATCH
    val active: Boolean get() = phase != Phase.NONE

    private var server = ""
    private var token = ""
    private var timer = 0f
    private var busy = false
    private var since = 0L
    private var failures = 0
    private val io = Executors.newSingleThreadExecutor { Thread(it, "pvp").apply { isDaemon = true } }
    private val main = Handler(Looper.getMainLooper())
    /** Für Tests: Netzwerk synchron statt im Hintergrund. */
    internal var synchronous = false

    private fun bg(work: () -> Unit) { if (synchronous) work() else io.execute(work) }
    private fun ui(work: () -> Unit) { if (synchronous) work() else main.post(work) }

    fun nameOf(s: Int): String = players.firstOrNull { it.seat == s }?.name ?: tr("Spieler ${s + 1}", "Player ${s + 1}")

    private fun why(e: Throwable): String = when (e) {
        is Online.Failure -> when (e.code) {
            "closed" -> tr("Dieses PvP-Spiel ist beendet.", "This PvP game has ended.")
            "full" -> tr("Schon ${PvpLayout.MAX_PLAYERS} Spieler im Raum.", "Already ${PvpLayout.MAX_PLAYERS} players in the room.")
            "started" -> tr("Das Spiel läuft schon – Beitritt nicht mehr möglich.", "The game has already started – too late to join.")
            "alone" -> tr("Mindestens zwei Spieler nötig.", "At least two players needed.")
            else -> Online.describe(e.code)
        }
        else -> Online.describe("network")
    }

    // ------------------------------------------------------------------ Lobby

    fun create(server: String, name: String, length: String = "normal", done: (String?) -> Unit) = bg {
        val r = runCatching { Online.request(server, "POST", "/pvp", JSONObject().put("name", name).put("length", length)) }
        ui {
            r.onSuccess {
                reset(); phase = Phase.LOBBY; this.server = server; token = it.getString("token"); code = it.getString("code"); seat = 0
                players = listOf(Player(name, 0, false, 1, 0, 0, 0, false))
                done(null)
            }.onFailure { done(why(it)) }
        }
    }

    fun join(server: String, code: String, name: String, done: (String?) -> Unit) = bg {
        val c = code.trim().uppercase()
        val r = runCatching { Online.request(server, "POST", "/pvp/$c/join", JSONObject().put("name", name)) }
        ui {
            r.onSuccess {
                reset(); phase = Phase.LOBBY; this.server = server; token = it.getString("token"); this.code = c; seat = it.getInt("seat")
                done(null)
            }.onFailure { done(why(it)) }
        }
    }

    /** Nur der Gastgeber: Zahl der KI-Dörfer im Raum (0–3). */
    fun setAi(n: Int, done: (String?) -> Unit) {
        if (!host || phase != Phase.LOBBY) return
        val s = server; val c = code; val t = token
        bg {
            val r = runCatching { Online.request(s, "POST", "/pvp/$c/ai", JSONObject().put("token", t).put("ai", n)) }
            ui { r.onSuccess { ai = it.optInt("ai", n); done(null) }.onFailure { done(why(it)) } }
        }
    }

    /** Matchmaking: in die Schlange (nach Elo). Wer zu lange wartet, bekommt KI-Gegner. */
    fun search(server: String, name: String, length: String, size: Int, done: (String?) -> Unit) = bg {
        val r = runCatching { Online.request(server, "POST", "/match", JSONObject().put("name", name).put("length", length).put("size", size)) }
        ui {
            r.onSuccess {
                reset(); phase = Phase.SEARCH; this.server = server; ticket = it.getString("ticket"); this.length = length
                done(null)
            }.onFailure { done(why(it)) }
        }
    }

    /** Die Suche abbrechen. */
    fun cancelSearch() {
        if (phase != Phase.SEARCH) return
        val s = server; val t = ticket
        bg { runCatching { Online.request(s, "POST", "/match/$t/cancel", JSONObject()) } }
        reset()
    }

    private fun pollSearch(notice: (String) -> Unit) {
        val s = server; val t = ticket
        busy = true
        bg {
            val r = runCatching { Online.request(s, "GET", "/match/$t", null) }
            ui {
                busy = false
                if (phase != Phase.SEARCH || ticket != t) return@ui
                r.onSuccess { o ->
                    failures = 0; problem = null
                    if (o.optString("status") == "matched") {
                        code = o.getString("code"); token = o.getString("token"); seat = o.getInt("seat"); ai = o.optInt("ai")
                        phase = Phase.LOBBY; timer = LOBBY_EVERY
                        val names = o.optJSONArray("players")
                        val list = if (names == null) emptyList() else (0 until names.length()).map { names.optString(it) }
                        notice(tr("Gegner gefunden: ", "Opponents found: ") + (list.filterIndexed { i, _ -> i != seat } + List(ai) { tr("KI", "AI") }).joinToString(", "))
                    } else {
                        waited = o.optInt("waited"); window = o.optInt("window"); queue = o.optInt("queue")
                    }
                }.onFailure { failed(it, notice) }
            }
        }
    }

    /** Einmal je Partie: das Ergebnis für die Rangliste melden (Sieger zuerst). */
    fun report(g: Game) {
        if (reported || phase != Phase.MATCH) return
        val l = g.pvp ?: return
        reported = true
        val me = l.seat
        // Beim verbündeten Sieg steht der Eroberer vorn, seine Verbündeten gleich dahinter.
        val winner = if (g.matchWinner >= 0) g.matchWinner else if (g.victory) me else -1
        val renown = (0 until l.players).associateWith { s -> if (s == me) g.renown else players.firstOrNull { it.seat == s }?.renown ?: 0 }
        val rest = (0 until l.players).filter { it != winner }.sortedWith(compareByDescending<Int> { g.victory && (it == me || g.allied(it)) }.thenByDescending { renown[it] ?: 0 })
        val order = if (winner >= 0) listOf(winner) + rest else rest
        val s = server; val c = code; val t = token
        bg { runCatching { Online.request(s, "POST", "/pvp/$c/result", JSONObject().put("token", t).put("order", org.json.JSONArray(order))) } }
    }

    /** Nur der Gastgeber: startet das Spiel für alle im Raum. */
    fun start(done: (String?) -> Unit) {
        if (!host || phase != Phase.LOBBY) return
        val s = server; val c = code; val t = token
        bg {
            val r = runCatching { Online.request(s, "POST", "/pvp/$c/start", JSONObject().put("token", t)) }
            ui { r.onSuccess { done(null) }.onFailure { done(why(it)) } }
        }
    }

    fun leave() {
        if (!active) return
        val s = server; val c = code; val t = token
        bg { runCatching { Online.request(s, "POST", "/pvp/$c/close", JSONObject().put("token", t)) } }
        reset()
    }

    /** Zugang zum laufenden Spiel, damit die App nach einem Neustart zurückfindet (nur auf dem Gerät gespeichert). */
    fun session(): JSONObject? = if (phase != Phase.MATCH) null else
        JSONObject().put("server", server).put("token", token).put("code", code).put("seat", seat).put("ai", ai).put("length", length).put("reported", reported)

    /** Vergisst das Spiel, ohne es für die anderen zu verlassen. */
    fun forget() = reset()

    /** Zurück in ein laufendes Spiel. [done] bekommt null oder den Grund, warum es nicht geht; [gone] heißt endgültig vorbei. */
    fun resume(o: JSONObject, done: (error: String?, gone: Boolean) -> Unit) = bg {
        val s = o.optString("server"); val c = o.optString("code"); val t = o.optString("token")
        val r = runCatching { Online.request(s, "GET", "/pvp/$c", null, t).let { if (it.has("you")) it else Online.request(s, "GET", "/pvp/$c?token=$t", null) } }
        ui {
            r.onSuccess { v ->
                val me = v.optInt("you", -1)
                val left = v.optJSONArray("players")?.let { a -> (0 until a.length()).any { a.getJSONObject(it).let { p -> p.optInt("seat") == me && p.optBoolean("left") } } } == true
                if (me < 0 || left || v.optBoolean("closed") || !v.optBoolean("started")) { done(tr("Dieses PvP-Spiel ist beendet.", "This PvP game has ended."), true); return@ui }
                reset(); server = s; token = t; code = c; seat = me; ai = v.optInt("ai"); length = v.optString("length", "normal")
                reported = o.optBoolean("reported"); players = readPlayers(v); phase = Phase.MATCH; timer = SYNC_EVERY
                done(null, false)
            }.onFailure { done(why(it), it is Online.Failure && it.status == 404) }
        }
    }

    private fun reset() {
        phase = Phase.NONE; code = ""; token = ""; seat = 0; players = emptyList(); problem = null
        since = 0L; failures = 0; busy = false; timer = 0f
        ai = 0; length = "normal"; ticket = ""; reported = false; waited = 0; window = 0; queue = 0
    }

    // ------------------------------------------------------------------ Abgleich

    /**
     * Einmal pro Bild. In der Lobby wartet es auf den Start und ruft dann [begin] mit Startwert,
     * Spielerzahl und eigenem Sitz. Im Spiel lädt es das eigene Gebiet hoch und legt die der anderen auf [game].
     * [ended] meldet, dass ein laufendes Spiel von außen beendet ist und der eigene Stand zurück muss.
     */
    fun tick(dt: Float, game: () -> Game, begin: (Start) -> Unit, notice: (String) -> Unit, ended: () -> Unit = {}) {
        if (!active || busy) return
        timer += dt
        when (phase) {
            Phase.SEARCH -> if (timer >= 2f) { timer = 0f; pollSearch(notice) }
            Phase.LOBBY -> if (timer >= LOBBY_EVERY) { timer = 0f; poll(begin, notice) }
            Phase.MATCH -> if (timer >= SYNC_EVERY) { timer = 0f; sync(game(), notice, ended) }
            Phase.NONE -> {}
        }
    }

    private fun readPlayers(o: JSONObject): List<Player> {
        val a = o.optJSONArray("players") ?: return players
        return List(a.length()) { k ->
            val p = a.getJSONObject(k)
            val info = p.optJSONObject("info")
            Player(
                p.optString("name"), p.optInt("seat"), p.optBoolean("left"),
                info?.optInt("day") ?: 1, info?.optInt("wave") ?: 0, info?.optInt("heart") ?: 0, info?.optInt("renown") ?: 0, info?.optBoolean("over") ?: false,
            )
        }
    }

    private fun poll(begin: (Start) -> Unit, notice: (String) -> Unit) {
        val s = server; val c = code; val t = token
        busy = true
        bg {
            val r = runCatching {
                // Das Token reist im Kopf. Ältere Server kennen es nur in der Adresse und nennen sonst keinen Sitz.
                val o = Online.request(s, "GET", "/pvp/$c", null, t)
                if (o.has("you")) o else Online.request(s, "GET", "/pvp/$c?token=$t", null)
            }
            ui {
                busy = false
                if (phase != Phase.LOBBY || code != c) return@ui
                r.onSuccess { o ->
                    failures = 0; problem = null
                    val before = players.map { it.name }.toSet()
                    players = readPlayers(o)
                    players.filter { it.name !in before && it.seat != seat }.forEach { notice(tr("${it.name} ist im PvP-Raum.", "${it.name} joined the PvP room.")) }
                    // Wer vor dem Start geht, rückt die Sitze nach: der Server nennt den eigenen Sitz.
                    if (o.has("you")) seat = o.optInt("you", seat)
                    if (o.optBoolean("closed")) { notice(tr("Der Gastgeber hat den PvP-Raum geschlossen.", "The host closed the PvP room.")); reset(); return@ui }
                    ai = o.optInt("ai", ai)
                    length = o.optString("length", length)
                    if (o.optBoolean("started")) {
                        phase = Phase.MATCH; timer = SYNC_EVERY
                        val seats = o.optInt("seats", players.size + ai).coerceIn(1, PvpLayout.MAX_PLAYERS)
                        begin(Start(o.optLong("seed"), seats, seat, ai, length))
                    }
                }.onFailure { failed(it, notice) }
            }
        }
    }

    private fun sync(g: Game, notice: (String) -> Unit, ended: () -> Unit) {
        val l = g.pvp ?: return
        val body = JSONObject().put("token", token).put("since", since).put("state", PvpLayout.pack(g)).put("info", g.pvpInfo())
        val s = server; val c = code
        busy = true
        bg {
            val r = runCatching { Online.request(s, "POST", "/pvp/$c/state", body) }
            ui {
                busy = false
                if (phase != Phase.MATCH || code != c) return@ui
                r.onSuccess { o ->
                    failures = 0; problem = null
                    val before = players.filter { it.left }.map { it.seat }.toSet()
                    players = readPlayers(o)
                    players.filter { it.left && it.seat !in before }.forEach { notice(tr("${it.name} hat das PvP-Spiel verlassen.", "${it.name} left the PvP game.")) }
                    if (o.optBoolean("closed")) notice(tr("Der Gastgeber hat das PvP-Spiel beendet.", "The host ended the PvP game."))
                    // Was die Mitspieler über sich sagen und was sie uns antun (Abwerben, Raubzüge)
                    o.optJSONArray("players")?.let { a ->
                        for (k in 0 until a.length()) a.getJSONObject(k).let { p -> g.readPeer(p.optInt("seat"), p.optString("name"), p.optBoolean("left"), p.optJSONObject("info")) }
                    }
                    since = maxOf(since, o.optLong("version"))
                    val states = o.optJSONArray("states")
                    if (states != null) for (k in 0 until states.length()) {
                        val e = states.getJSONObject(k)
                        val st = e.optInt("seat")
                        if (st == seat || st !in 0 until l.players) continue
                        PvpLayout.unpack(g, st, e.optString("state"))
                    }
                }.onFailure { failed(it, notice, ended) }
            }
        }
    }

    private fun failed(e: Throwable, notice: (String) -> Unit, ended: () -> Unit = {}) {
        failures++
        problem = why(e)
        if (e is Online.Failure && e.status == 404) {
            notice(tr("Das PvP-Spiel gibt es nicht mehr.", "The PvP game no longer exists."))
            val wasMatch = inMatch
            reset()
            if (wasMatch) ended()
        } else if (failures == 3) notice(tr("PvP: Verbindung stockt – $problem", "PvP: connection stalling – $problem"))
    }
}
