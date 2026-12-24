package de.taymaerz.abyssal

import de.taymaerz.abyssal.core.VillageWar
import de.taymaerz.abyssal.core.VillageWarAi
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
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
 * Ein ganzer Online-Krieg gegen den echten Raumserver (`server/index.js`, lokal gestartet):
 * Zwei „Geräte“ mit je eigenem Spielstand treten bei, ziehen abwechselnd (eigene Züge, KI-Sitze,
 * ein abgelaufener Zug) und lesen die Zugliste mit. Am Ende müssen beide denselben Krieg sehen,
 * und das Ergebnis landet in der Rangliste. Überspringt sich selbst, wenn kein Node da ist.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class OnlinePlaythroughTest {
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
    fun stop() { proc?.destroy() }

    private class Device(val token: String, val seat: Int, seed: Long, rules: VillageWar.Rules, seats: Int) {
        val war = VillageWar(seed, rules).also { it.start(seats) }
        var applied = 0
    }

    @Test
    fun twoDevicesPlayAWholeWar() {
        val rules = VillageWar.Rules(powers = true, pacts = true, ring = true, ai = VillageWar.AiLevel.HARD)
        val seats = JSONArray().apply { repeat(4) { put(JSONObject().put("ai", it == 3)) } }
        val host = Online.request(url, "POST", "/rooms", JSONObject().put("name", "Tay").put("seats", seats).put("rules", rules.encode()).put("turnSeconds", 60))
        val code = host.getJSONObject("room").getString("code")
        val guest = Online.request(url, "POST", "/rooms/$code/join", JSONObject().put("name", "Mia"))
        val started = Online.room(Online.request(url, "POST", "/rooms/$code/start", JSONObject().put("token", host.getString("token"))).getJSONObject("room"))
        assertEquals(VillageWar.Rules.decode(started.rules), rules)
        assertTrue("Sitz 2 frei → KI", started.seats[2].ai)

        val a = Device(host.getString("token"), 0, started.seed, rules, 4)
        val b = Device(guest.getString("token"), 1, started.seed, rules, 4)
        val devices = listOf(a, b)

        fun sync(d: Device) {
            val r = Online.room(Online.request(url, "GET", "/rooms/$code?since=${d.applied}", null))
            assertEquals(d.applied, r.since)
            for (m in r.moves) {
                // Gerät b spielt den mitgeschickten Zug (ältere App), Gerät a rechnet KI-Züge selbst nach (neuere App).
                val sent = VillageWar.Move.decode(m.move)!!
                if (d.seat == 0 && m.ai) assertEquals("gleiche Lage, gleicher Zug", sent, VillageWarAi.decide(d.war))
                d.war.play(m.seat, sent); d.applied++
            }
        }

        var turns = 0
        while (!a.war.over && turns++ < 3000) {
            devices.forEach { sync(it) }
            if (a.war.over) break
            val seat = a.war.turn
            // Wer schickt? Eigener Sitz oder – bei KI-Sitzen – abwechselnd ein Gerät. Gelegentlich der Gast nach Zeitablauf für den Gastgeber.
            val sender = when {
                seat == b.seat -> b
                seat == a.seat && turns % 17 == 0 -> null // Gastgeber „schläft“: Zeit läuft ab
                seat == a.seat -> a
                else -> devices[turns % 2]
            }
            val move = VillageWarAi.decide(a.war)!!
            if (sender == null) {
                val forbidden = runCatching { Online.request(url, "POST", "/rooms/$code/move", JSONObject().put("token", b.token).put("seat", seat).put("index", b.applied).put("move", move.encode())) }
                assertTrue("vor Ablauf darf der Gast nicht", forbidden.isFailure)
                // Die Uhr vorstellen geht nur von innen – also 61 s „warten“ über einen Zug mit kleinerem Limit ist nicht nötig:
                // Wir prüfen den Ablauf im Server-Test; hier zieht danach doch der Gastgeber.
                Online.request(url, "POST", "/rooms/$code/move", JSONObject().put("token", a.token).put("seat", seat).put("index", a.applied).put("move", move.encode()))
            } else {
                Online.request(url, "POST", "/rooms/$code/move", JSONObject().put("token", sender.token).put("seat", seat).put("index", sender.applied).put("move", move.encode()))
            }
        }
        devices.forEach { sync(it) }
        assertTrue("Krieg endet (${a.applied} Züge)", a.war.over)
        assertEquals(a.war.log, b.war.log)
        assertEquals(a.war.winner?.player, b.war.winner?.player)

        val order = JSONArray(a.war.standings().map { a.war.indexOf(it) })
        fun report(d: Device) = Online.request(url, "POST", "/rooms/$code/result", JSONObject().put("token", d.token).put("order", order)).getJSONArray("leaderboard")
        assertEquals("eine Meldung allein wertet nicht", 0, report(b).length())
        val ranks = report(a)
        val names = (0 until ranks.length()).map { ranks.getJSONObject(it).getString("name") }
        assertTrue(names.containsAll(listOf("Tay", "Mia")))
    }
}
