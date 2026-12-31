package de.taymaerz.abyssal

import de.taymaerz.abyssal.core.Faction
import de.taymaerz.abyssal.core.Game
import de.taymaerz.abyssal.core.RoomType
import de.taymaerz.abyssal.core.Tile
import de.taymaerz.abyssal.core.SaveGame
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.net.ServerSocket

/**
 * Koop-Kampagne gegen den echten Raumserver: Der Gastgeber lädt seinen Stand hoch, ein Mitwächter
 * gräbt und malt Räume, der Gastgeber führt es aus, und der Mitwächter sieht das Ergebnis.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class CoopTest {
    private var proc: Process? = null
    private lateinit var url: String

    @Before
    fun startServer() {
        val node = listOf("node", "/usr/bin/node", "/usr/local/bin/node").firstOrNull { runCatching { ProcessBuilder(it, "--version").start().waitFor() == 0 }.getOrDefault(false) }
        assumeTrue("Node.js fehlt", node != null)
        val script = File("../server/index.js").absoluteFile
        assumeTrue("Server fehlt", script.exists())
        val port = ServerSocket(0).use { it.localPort }
        val data = createTempDir("herzstein-test")
        proc = ProcessBuilder(node, script.path).apply {
            environment()["PORT"] = "$port"
            environment()["DATA_DIR"] = data.path
            redirectErrorStream(true)
        }.start()
        url = "http://127.0.0.1:$port"
        repeat(50) {
            if (runCatching { Online.request(url, "GET", "/health", null).getBoolean("ok") }.getOrDefault(false)) return
            Thread.sleep(100)
        }
        error("Server startet nicht")
    }

    @After
    fun stop() { Coop.leave(); proc?.destroy() }

    private fun hostGame() = Game(3).apply { chooseFaction(Faction.BUND); cards.clear() }

    @Test
    fun commandsRoundTrip() {
        val g = hostGame()
        // Die Höhle ist je Karte anders ausgefranst: ein Feld suchen, das wirklich noch Fels ist.
        val rock = g.tiles.indices.first { i ->
            val x = i % g.idx(0, 1); val y = i / g.idx(0, 1)
            g.tiles[i] == Tile.ROCK && !g.digMark[i] && g.own(x, y) && g.locked(x, y) == null
        }
        val rx = rock % g.idx(0, 1); val ry = rock / g.idx(0, 1)
        val cmds = listOf(Coop.dig(rx, ry, true), Coop.room(10, 18, RoomType.SCHATZ), Coop.prod(1f, 1f), Coop.hand(0f, 0f, 1f, 1f), "unsinn:1,2", "dig:x")
        assertTrue(Coop.apply(g, cmds[0]))
        assertTrue(g.digMark[g.idx(rx, ry)])
        assertTrue(Coop.apply(g, Coop.dig(rx, ry, false)))
        assertFalse(g.digMark[g.idx(rx, ry)])
        assertFalse("Unbekanntes wird verworfen", Coop.apply(g, cmds[4]))
        assertFalse("Kaputtes wird verworfen", Coop.apply(g, cmds[5]))
        assertFalse(Coop.apply(g, Coop.dig(99, 99, true)))
        for (c in cmds.take(4)) assertTrue("Format passt zum Server: $c", Regex("^[a-z]{2,12}(:[-0-9A-Za-z_.,]{0,60})?$").matches(c))
    }

    @Test
    fun hostAppliesWatcherCommandsAndWatcherSeesThem() {
        Coop.synchronous = true
        val g = hostGame()
        var err: String? = "pending"
        Coop.host(url, "Tay") { err = it }
        assertEquals(null, err)
        assertEquals(Coop.Role.HOST, Coop.role)
        val code = Coop.code

        // Ein Mitwächter auf einem anderen Gerät (hier: rohe Anfragen)
        val w = Online.request(url, "POST", "/coop/$code/join", JSONObject().put("name", "Mia"))
        assertEquals("Tay", w.getString("host"))
        val notes = mutableListOf<String>()
        Coop.tick(Coop.HOST_EVERY, { g }, {}, { notes += it })
        assertEquals(listOf("Mia"), Coop.guests)
        assertTrue(notes.any { "Mia" in it })

        val view = Online.request(url, "GET", "/coop/$code?since=0", null)
        val packed = view.getString("state")
        assertTrue("gepackt und klein: ${packed.length}", packed.startsWith("gz:") && packed.length < 20_000)
        val copy = Coop.unpack(packed)
        assertEquals(g.gold, copy.gold, 0.01f)
        // Seen und Gänge liegen je Karte anders: zwei Felder suchen, die wirklich Fels sind.
        val (r1, r2) = g.tiles.indices.filter { i -> g.tiles[i] == Tile.ROCK && !g.digMark[i] && g.locked(i % g.W, i / g.W) == null }.take(2)
        assertFalse(copy.digMark[r1])

        for (c in listOf(Coop.dig(r1 % g.W, r1 / g.W, true), Coop.dig(r2 % g.W, r2 / g.W, true)))
            Online.request(url, "POST", "/coop/$code/cmd", JSONObject().put("token", w.getString("token")).put("cmd", c))
        Coop.tick(Coop.HOST_EVERY, { g }, {}, {})
        assertTrue("Gastgeber hat gegraben", g.digMark[r1] && g.digMark[r2])
        Coop.tick(Coop.HOST_EVERY, { g }, {}, {})
        assertTrue("Befehle werden nicht doppelt ausgeführt", g.digMark[r1])

        val after = Coop.unpack(Online.request(url, "GET", "/coop/$code?since=1", null).getString("state"))
        assertTrue("Mitwächter sieht den Grabauftrag", after.digMark[r1])
        Coop.leave()
        assertTrue(Online.request(url, "GET", "/coop/$code", null).getBoolean("closed"))
    }

    /** Früher fehlten beim Mitwächter alle Helden: Der Spielstand kennt keine laufende Welle. */
    @Test
    fun watcherSeesHeroesDuringAWave() {
        Coop.synchronous = true
        val g = hostGame(); g.startWave(); repeat(80) { g.update(0.1f, it * 100L) }
        assertTrue(g.waveActive && g.heroes.isNotEmpty())
        Coop.host(url, "Tay") {}
        Coop.tick(Coop.HOST_EVERY, { g }, {}, {})
        val state = Online.request(url, "GET", "/coop/${Coop.code}?since=0", null).getString("state")
        assertTrue("klein genug: ${state.length}", state.length < 30_000)
        val m = Coop.unpack(state)
        assertTrue(m.mirror && m.waveActive); assertEquals(g.heroes.size, m.heroes.size)
        assertEquals(g.heroes[0].x, m.heroes[0].x, 0.02f)
    }

    @Test
    fun watcherReceivesStateAndSendsCommands() {
        Coop.synchronous = true
        val hostGame = hostGame().apply { gold = 777f }
        val h = Online.request(url, "POST", "/coop", JSONObject().put("name", "Tay"))
        val code = h.getString("code")
        Online.request(url, "POST", "/coop/$code/state", JSONObject().put("token", h.getString("token")).put("state", SaveGame.save(hostGame, 0L)))

        var err: String? = "pending"
        Coop.join(url, code.lowercase(), "Mia") { err = it }
        assertEquals(null, err)
        assertTrue(Coop.guest)
        var mine: Game? = null
        Coop.tick(Coop.GUEST_EVERY, { error("nicht gebraucht") }, { mine = it }, {})
        assertNotNull("Stand angekommen", mine)
        assertEquals(777f, mine!!.gold, 0.01f)
        mine = null
        Coop.tick(Coop.GUEST_EVERY, { error("nicht gebraucht") }, { mine = it }, {})
        assertEquals("Gleicher Stand wird nicht erneut geladen", null, mine)

        Coop.send(Coop.dig(5, 17, true))
        val cmds = Online.request(url, "POST", "/coop/$code/state", JSONObject().put("token", h.getString("token"))).getJSONArray("cmds")
        assertEquals("dig:5,17,1", cmds.getJSONObject(0).getString("cmd"))
        assertEquals("Mia", cmds.getJSONObject(0).getString("by"))

        // Gastgeber beendet: der Mitwächter merkt es beim nächsten Abruf
        Online.request(url, "POST", "/coop/$code/close", JSONObject().put("token", h.getString("token")))
        val notes = mutableListOf<String>()
        Coop.tick(Coop.GUEST_EVERY, { error("nicht gebraucht") }, {}, { notes += it })
        assertEquals(Coop.Role.NONE, Coop.role)
        assertTrue(notes.any { "beendet" in it || "ended" in it })
    }

    /** Android beendet die App mitten im PvP: Nach dem Neustart geht es im selben Spiel weiter. */
    @Test
    fun pvpSurvivesAnAppRestart() {
        Pvp.synchronous = true
        fun <T> field(a: MainActivity, n: String): T { @Suppress("UNCHECKED_CAST") return MainActivity::class.java.getDeclaredField(n).also { it.isAccessible = true }.get(a) as T }
        try {
            var a = org.robolectric.Robolectric.buildActivity(MainActivity::class.java).setup().get()
            Pvp.create(url, "Tay") {}; val code = Pvp.code
            val mia = Online.request(url, "POST", "/pvp/$code/join", JSONObject().put("name", "Mia")); assertEquals(1, mia.getInt("seat"))
            Pvp.start {}
            val begin = MainActivity::class.java.getDeclaredMethod("beginPvp", Pvp.Start::class.java).also { it.isAccessible = true }
            Pvp.tick(9f, { a.game }, { begin.invoke(a, it) }, {}); assertTrue(Pvp.inMatch && a.game.versus)
            if (!a.game.factionChosen) a.game.chooseFaction(Faction.BUND)
            a.game.gold = 432f; val seed = a.game.layoutSeed
            MainActivity::class.java.getDeclaredMethod("onPause").also { it.isAccessible = true }.invoke(a)
            // Neustart: Die Verbindung im Speicher ist weg, nur die Datei bleibt
            Pvp.forget(); a = org.robolectric.Robolectric.buildActivity(MainActivity::class.java).setup().get()
            assertFalse(a.game.versus); assertNotNull(a.keptMatch()); assertNotNull("Angebot offen", a.sheet)
            var err: String? = "offen"; a.resumeMatch { err = it }
            assertEquals(null, err); assertTrue(Pvp.inMatch && a.game.versus && field<Boolean>(a, "foreignGame"))
            assertEquals(432f, a.game.gold, 0.01f); assertEquals(seed, a.game.layoutSeed); assertEquals(0, Pvp.seat)
            Pvp.tick(9f, { a.game }, {}, {}); assertEquals(null, Pvp.problem); assertEquals(2, Pvp.players.size)
            // Verlassen räumt auf, danach gibt es nichts mehr aufzunehmen
            a.leavePvp(); assertEquals(null, a.keptMatch()); assertFalse(a.game.versus)
        } finally { Pvp.leave(); Pvp.synchronous = false }
    }
}
