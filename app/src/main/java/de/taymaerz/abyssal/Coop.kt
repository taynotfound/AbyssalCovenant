package de.taymaerz.abyssal

import android.os.Handler
import android.os.Looper
import de.taymaerz.abyssal.core.setRally
import de.taymaerz.abyssal.core.digStairs
import de.taymaerz.abyssal.core.BuildingType
import de.taymaerz.abyssal.core.Game
import de.taymaerz.abyssal.core.RoomType
import de.taymaerz.abyssal.core.loadLive
import de.taymaerz.abyssal.core.saveLive
import de.taymaerz.abyssal.core.Spell
import de.taymaerz.abyssal.core.castSpell
import de.taymaerz.abyssal.core.markNiche
import de.taymaerz.abyssal.core.springGrand
import de.taymaerz.abyssal.core.TrapType
import de.taymaerz.abyssal.core.tr
import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.Executors

/**
 * Koop-Kampagne: Zwei bis vier Spieler verteidigen denselben Herzstein.
 *
 * Der Gastgeber simuliert wie immer und lädt alle [HOST_EVERY] Sekunden seinen Spielstand auf den
 * Raumserver. Mitwächter laden ihn herunter, lassen ihn bis zum nächsten Stand lokal weiterlaufen
 * und schicken ihre Kartenbefehle (graben, Räume, bauen, Fallen, Zauber, Hand) an den Gastgeber,
 * der sie ausführt. Verwaltung (Forschung, Kult, Zellen, Kreaturen) bleibt beim Gastgeber.
 */
object Coop {
    enum class Role { NONE, HOST, GUEST }

    const val HOST_EVERY = 1.5f
    const val GUEST_EVERY = 1.0f

    var role = Role.NONE
        private set
    var code = ""
        private set
    var hostName = ""
        private set
    var guests: List<String> = emptyList()
        private set
    /** Letzte Fehlermeldung der Verbindung, für die Anzeige. */
    var problem: String? = null
        private set
    val guest: Boolean get() = role == Role.GUEST
    val active: Boolean get() = role != Role.NONE

    private var server = ""
    private var token = ""
    private var timer = 0f
    private var busy = false
    private var lastCmd = 0L
    private var version = 0
    private var failures = 0
    private val io = Executors.newSingleThreadExecutor { Thread(it, "coop").apply { isDaemon = true } }
    private val main = Handler(Looper.getMainLooper())
    /** Für Tests: Netzwerk synchron statt im Hintergrund. */
    internal var synchronous = false

    private fun bg(work: () -> Unit) { if (synchronous) work() else io.execute(work) }
    private fun ui(work: () -> Unit) { if (synchronous) work() else main.post(work) }

    // ------------------------------------------------------------------ Stand packen

    /** Spielstand als gzip+Base64 („gz:…“), damit der Abgleich mobil kaum Daten kostet. */
    fun pack(g: Game): String {
        val bytes = java.io.ByteArrayOutputStream()
        java.util.zip.GZIPOutputStream(bytes).use { it.write(saveLive(g, System.currentTimeMillis()).toByteArray()) }
        return "gz:" + java.util.Base64.getEncoder().encodeToString(bytes.toByteArray())
    }

    /** So groß darf ein entpackter Stand höchstens sein. Echte Stände haben 20 KB, im größten PvP-Berg rund 500 KB. */
    const val MAX_STATE = 4 * 1024 * 1024

    fun unpack(state: String): Game {
        val json = if (state.startsWith("gz:")) {
            val out = java.io.ByteArrayOutputStream()
            java.util.zip.GZIPInputStream(java.util.Base64.getDecoder().decode(state.substring(3)).inputStream()).use { gz ->
                val buf = ByteArray(16 * 1024)
                while (true) {
                    val n = gz.read(buf)
                    if (n < 0) break
                    require(out.size() + n <= MAX_STATE) { "state too large" }
                    out.write(buf, 0, n)
                }
            }
            String(out.toByteArray(), Charsets.UTF_8)
        } else state
        return loadLive(json)
    }

    // ------------------------------------------------------------------ Befehle

    private fun f(v: Float) = String.format(Locale.ROOT, "%.2f", v)
    fun dig(x: Int, y: Int, on: Boolean) = "dig:$x,$y,${if (on) 1 else 0}"
    fun niche(x: Int, y: Int, on: Boolean) = "niche:$x,$y,${if (on) 1 else 0}"
    fun rally(x: Int, y: Int) = "rally:$x,$y"
    fun hold(on: Boolean) = "hold:${if (on) 1 else 0}"
    fun stairs(x: Int, y: Int) = "stairs:$x,$y"
    fun room(x: Int, y: Int, type: RoomType?) = "room:$x,$y,${type?.name ?: "-"}"
    fun build(x: Int, y: Int, type: BuildingType) = "build:$x,$y,${type.name}"
    fun trap(x: Int, y: Int, type: TrapType) = "trap:$x,$y,${type.name}"
    fun grand(x: Int, y: Int) = "grand:$x,$y"
    fun demolish(x: Int, y: Int) = "demo:$x,$y"
    fun cast(x: Float, y: Float, spell: Spell) = "cast:${f(x)},${f(y)},${spell.name}"
    fun prod(x: Float, y: Float) = "prod:${f(x)},${f(y)}"
    fun hand(fromX: Float, fromY: Float, toX: Float, toY: Float) = "hand:${f(fromX)},${f(fromY)},${f(toX)},${f(toY)}"

    /** Führt einen Befehl eines Mitwächters aus. Unbekanntes oder Unpassendes wird still verworfen. */
    fun apply(g: Game, cmd: String): Boolean {
        val kind = cmd.substringBefore(':')
        val a = cmd.substringAfter(':', "").split(',')
        fun i(n: Int) = a.getOrNull(n)?.toIntOrNull()
        fun fl(n: Int) = a.getOrNull(n)?.toFloatOrNull()
        return runCatching {
            when (kind) {
                "dig" -> { val x = i(0)!!; val y = i(1)!!; if (!g.inside(x, y)) return false; g.markPath(x, y, i(2) == 1); true }
                "niche" -> g.markNiche(i(0)!!, i(1)!!, i(2) == 1) == null
                "rally" -> g.setRally(i(0)!!, i(1)!!) == null
                "hold" -> { g.holdLine = i(0) == 1; true }
                "stairs" -> g.digStairs(i(0)!!, i(1)!!) == null
                "room" -> g.paintRoom(i(0)!!, i(1)!!, a[2].takeIf { it != "-" }?.let { RoomType.valueOf(it) }) == null
                "build" -> g.placeBuilding(i(0)!!, i(1)!!, BuildingType.valueOf(a[2])) == null
                "trap" -> g.placeTrap(i(0)!!, i(1)!!, TrapType.valueOf(a[2])) == null
                "grand" -> { val x = i(0)!!; val y = i(1)!!; g.inside(x, y) && g.heroes.isNotEmpty() && g.springGrand(g.idx(x, y)) == null }
                "demo" -> { g.demolish(i(0)!!, i(1)!!); true }
                "cast" -> g.castSpell(fl(0)!!, fl(1)!!, Spell.valueOf(a[2])) == null
                "prod" -> g.prod(fl(0)!!, fl(1)!!) == null
                "hand" -> g.pickUp(fl(0)!!, fl(1)!!) && g.drop(fl(2)!!, fl(3)!!)
                else -> false
            }
        }.getOrDefault(false)
    }

    // ------------------------------------------------------------------ Verbindung

    private fun why(e: Throwable): String = when (e) {
        is Online.Failure -> when (e.code) {
            "closed" -> tr("Diese Koop-Partie ist beendet.", "This co-op game has ended.")
            "full" -> tr("Schon drei Mitwächter dabei.", "Three watchers have already joined.")
            else -> Online.describe(e.code)
        }
        else -> Online.describe("network")
    }

    /** Öffnet die eigene Partie für Mitwächter. */
    fun host(server: String, name: String, done: (String?) -> Unit) = bg {
        val r = runCatching { Online.request(server, "POST", "/coop", JSONObject().put("name", name)) }
        ui {
            r.onSuccess {
                reset(); role = Role.HOST; this.server = server; token = it.getString("token"); code = it.getString("code"); hostName = name
                timer = HOST_EVERY
                done(null)
            }.onFailure { done(why(it)) }
        }
    }

    /** Tritt der Partie eines Gastgebers bei. [onState] bekommt jeden neuen Stand. */
    fun join(server: String, code: String, name: String, done: (String?) -> Unit) = bg {
        val c = code.trim().uppercase()
        val r = runCatching { Online.request(server, "POST", "/coop/$c/join", JSONObject().put("name", name)) }
        ui {
            r.onSuccess {
                reset(); role = Role.GUEST; this.server = server; token = it.getString("token"); this.code = c; hostName = it.optString("host")
                timer = GUEST_EVERY
                done(null)
            }.onFailure { done(why(it)) }
        }
    }

    fun leave() {
        if (!active) return
        val s = server; val c = code; val t = token
        bg { runCatching { Online.request(s, "POST", "/coop/$c/close", JSONObject().put("token", t)) } }
        reset()
    }

    private fun reset() {
        role = Role.NONE; code = ""; token = ""; hostName = ""; guests = emptyList(); problem = null
        lastCmd = 0L; version = 0; failures = 0; busy = false; timer = 0f
    }

    /**
     * Einmal pro Bild. [game] liefert den aktuellen Stand, [replace] tauscht ihn beim Mitwächter aus.
     * [ended] meldet einem Mitwächter, dass die Partie von außen beendet ist und der eigene Stand zurück muss.
     */
    fun tick(dt: Float, game: () -> Game, replace: (Game) -> Unit, notice: (String) -> Unit, ended: () -> Unit = {}) {
        if (!active || busy) return
        timer += dt
        when (role) {
            Role.HOST -> if (timer >= HOST_EVERY) { timer = 0f; hostSync(game, notice, ended) }
            Role.GUEST -> if (timer >= GUEST_EVERY) { timer = 0f; guestSync(replace, notice, ended) }
            Role.NONE -> {}
        }
    }

    private fun hostSync(game: () -> Game, notice: (String) -> Unit, ended: () -> Unit) {
        val state = pack(game())
        val s = server; val c = code; val body = JSONObject().put("token", token).put("state", state).put("after", lastCmd)
        busy = true
        bg {
            val r = runCatching { Online.request(s, "POST", "/coop/$c/state", body) }
            ui {
                busy = false
                if (role != Role.HOST || code != c) return@ui
                r.onSuccess { o ->
                    failures = 0; problem = null
                    val names = o.optJSONArray("guests")?.let { a -> List(a.length()) { a.getString(it) } } ?: emptyList()
                    names.filter { it !in guests }.forEach { notice(tr("$it wacht jetzt mit.", "$it is now keeping watch with you.")) }
                    guests = names
                    val cmds = o.optJSONArray("cmds")
                    if (cmds != null) for (k in 0 until cmds.length()) {
                        val e = cmds.getJSONObject(k)
                        lastCmd = maxOf(lastCmd, e.getLong("id"))
                        apply(game(), e.getString("cmd"))
                    }
                }.onFailure { failed(it, notice, ended) }
            }
        }
    }

    private fun guestSync(replace: (Game) -> Unit, notice: (String) -> Unit, ended: () -> Unit) {
        val s = server; val c = code; val since = version
        busy = true
        bg {
            val r = runCatching {
                val o = Online.request(s, "GET", "/coop/$c?since=$since", null)
                val state = o.optString("state", "").takeIf { o.has("state") && !o.isNull("state") && it.isNotEmpty() }
                Triple(o, state?.let(::unpack), o.optInt("version"))
            }
            ui {
                busy = false
                if (role != Role.GUEST || code != c) return@ui
                r.onSuccess { (o, g, v) ->
                    failures = 0; problem = null
                    guests = o.optJSONArray("guests")?.let { a -> List(a.length()) { a.getString(it) } } ?: emptyList()
                    if (o.optBoolean("closed")) {
                        notice(tr("$hostName hat die Koop-Partie beendet.", "$hostName has ended the co-op game."))
                        finish(ended); return@ui
                    }
                    if (g != null) { version = v; replace(g) }
                }.onFailure { failed(it, notice, ended) }
            }
        }
    }

    /** Von außen beendet: Rolle ablegen und, nur beim Mitwächter, den eigenen Stand zurückholen lassen. */
    private fun finish(ended: () -> Unit) {
        val wasGuest = guest
        reset()
        if (wasGuest) ended()
    }

    private fun failed(e: Throwable, notice: (String) -> Unit, ended: () -> Unit) {
        failures++
        problem = why(e)
        if (e is Online.Failure && e.status == 404) {
            notice(tr("Die Koop-Partie gibt es nicht mehr.", "The co-op game no longer exists."))
            finish(ended)
        } else if (failures == 3) notice(tr("Koop: Verbindung stockt – ${problem}", "Co-op: connection stalling – ${problem}"))
    }

    /** Sendet einen Kartenbefehl an den Gastgeber (nur als Mitwächter). */
    fun send(cmd: String) {
        if (!guest) return
        val s = server; val c = code; val t = token
        bg { runCatching { Online.request(s, "POST", "/coop/$c/cmd", JSONObject().put("token", t).put("cmd", cmd)) } }
    }
}
