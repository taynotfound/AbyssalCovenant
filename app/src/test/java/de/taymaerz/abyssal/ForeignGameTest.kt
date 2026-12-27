package de.taymaerz.abyssal

import de.taymaerz.abyssal.core.Card
import de.taymaerz.abyssal.core.CardKind
import de.taymaerz.abyssal.core.Faction
import de.taymaerz.abyssal.core.Game
import de.taymaerz.abyssal.core.SaveGame
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.ServerSocket
import java.util.Base64
import java.util.zip.GZIPOutputStream

/**
 * Der eigene Spielstand überlebt jede Koop- und PvP-Partie, egal wie sie endet: Gastgeber hört auf,
 * Server startet neu, App geht in den Hintergrund, Match verloren. Gegen den echten Raumserver.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ForeignGameTest {
    private var proc: Process? = null
    private val port = ServerSocket(0).use { it.localPort }
    private val url = "http://127.0.0.1:$port"
    private lateinit var ctl: ActivityController<MainActivity>
    private lateinit var a: MainActivity
    private var ownSeed = 0L

    /** Startet den Server; ein zweiter Aufruf ist ein Neustart, nach dem es keine Partie mehr gibt. */
    private fun startServer() {
        proc?.apply { destroy(); waitFor() }
        val node = listOf("node", "/usr/bin/node", "/usr/local/bin/node").firstOrNull { runCatching { ProcessBuilder(it, "--version").start().waitFor() == 0 }.getOrDefault(false) }
        assumeTrue("Node.js fehlt", node != null)
        proc = ProcessBuilder(node, File("../server/index.js").absolutePath).apply {
            environment()["PORT"] = "$port"
            environment()["MATCH_AI_AFTER_MS"] = "1"
            environment()["DATA_DIR"] = createTempDir("herzstein-test").path
            redirectErrorStream(true)
        }.start()
        repeat(50) {
            if (runCatching { Online.request(url, "GET", "/health", null).getBoolean("ok") }.getOrDefault(false)) return
            Thread.sleep(100)
        }
        error("Server startet nicht")
    }

    @Before
    fun setUp() {
        startServer()
        Music.enabled = false
        Sfx.enabled = false
        Coop.synchronous = true
        Pvp.synchronous = true
        ctl = Robolectric.buildActivity(MainActivity::class.java).setup()
        a = ctl.get()
        a.game = Game(5).apply { chooseFaction(Faction.BUND); cards.clear(); relics = 41 }
        a.enterGame()
        ownSeed = a.game.layoutSeed
        assertOwnSave()
    }

    @After
    fun stop() {
        Coop.leave(); Pvp.leave()
        Coop.synchronous = false; Pvp.synchronous = false
        proc?.destroy()
    }

    private fun assertOwnSave() {
        val g = SaveGame.load(assertNotNullJson()).first
        assertEquals("eigener Stand", ownSeed, g.layoutSeed)
        assertEquals(41, g.relics)
        assertNull(g.pvp)
    }

    private fun assertNotNullJson(): String = a.prefs.getString("save", null).also { assertNotNull("Spielstand noch da", it) }!!

    /** Alles, was speichert: Autosave, Hintergrund und zurück. */
    private fun saveEverywhere() {
        a.onFrame(31f)
        a.save()
        ctl.pause(); ctl.resume()
    }

    private fun post(path: String, vararg kv: Pair<String, Any>) =
        Online.request(url, "POST", path, JSONObject().apply { kv.forEach { put(it.first, it.second) } })

    private fun joinAsWatcher(): JSONObject {
        val host = post("/coop", "name" to "Tay")
        val other = Game(99).apply { chooseFaction(Faction.BUND); cards.clear(); relics = 7 }
        post("/coop/${host.getString("code")}/state", "token" to host.getString("token"), "state" to Coop.pack(other))
        var err: String? = "pending"
        a.joinCoop(url, host.getString("code"), "Mia") { err = it }
        assertNull(err)
        a.onFrame(Coop.GUEST_EVERY)
        assertEquals("der Berg des Gastgebers ist geladen", 7, a.game.relics)
        saveEverywhere()
        assertOwnSave()
        return host
    }

    private fun assertBackHome() {
        assertFalse(Coop.guest || Pvp.inMatch)
        assertEquals("eigener Bund wieder da", 41, a.game.relics)
        assertEquals(ownSeed, a.game.layoutSeed)
        assertNull(a.game.pvp)
        saveEverywhere()
        assertOwnSave()
        // Ab jetzt wird wieder gespeichert.
        a.game.renown = 1234
        a.save()
        assertEquals(1234, SaveGame.load(assertNotNullJson()).first.renown)
    }

    @Test
    fun hostEndsCoop() {
        val host = joinAsWatcher()
        post("/coop/${host.getString("code")}/close", "token" to host.getString("token"))
        a.onFrame(Coop.GUEST_EVERY)
        assertBackHome()
    }

    @Test
    fun serverRestartEndsCoop() {
        joinAsWatcher()
        startServer()
        a.onFrame(Coop.GUEST_EVERY)
        assertBackHome()
    }

    @Test
    fun leavingCoopByHand() {
        joinAsWatcher()
        a.leaveCoop()
        assertBackHome()
    }

    @Test
    fun processDeathAsWatcher() {
        joinAsWatcher()
        // Neue Activity wie nach einem Neustart der App: Sie lädt den eigenen Stand und darf ihn speichern.
        ctl.pause().stop().destroy()
        ctl = Robolectric.buildActivity(MainActivity::class.java).setup()
        a = ctl.get()
        assertEquals(41, a.game.relics)
        a.enterGame()
        assertOwnSave()
        // Die Rolle lebt im selben Prozess weiter: Kommt noch ein fremder Stand, ruht das Speichern wieder.
        a.onFrame(Coop.GUEST_EVERY)
        saveEverywhere()
        assertOwnSave()
        a.leaveCoop()
        assertBackHome()
    }

    private fun beginMatch(): JSONObject {
        val host = post("/pvp", "name" to "Tay")
        val code = host.getString("code")
        a.prepareForPvp()
        var err: String? = "pending"
        Pvp.join(url, code, "Mia") { err = it }
        assertNull(err)
        a.onFrame(Pvp.LOBBY_EVERY)
        assertEquals("Sitz aus dem Kopf-Token", 1, Pvp.seat)
        post("/pvp/$code/start", "token" to host.getString("token"))
        a.onFrame(Pvp.LOBBY_EVERY)
        assertTrue(Pvp.inMatch)
        assertNotNull("PvP-Karte geladen", a.game.pvp)
        a.game.relics = 3
        saveEverywhere()
        assertOwnSave()
        return host
    }

    @Test
    fun serverRestartEndsPvp() {
        beginMatch()
        startServer()
        a.onFrame(Pvp.SYNC_EVERY)
        assertBackHome()
    }

    /** Über die Spielersuche beginnt die Partie ohne Warteraum: Auch dann ruht der eigene Bund. */
    @Test
    fun matchmakingKeepsOwnSave() {
        a.prepareForPvp()
        var err: String? = "pending"
        Pvp.search(url, "Mia", "short", 2) { err = it }
        assertNull(err)
        saveEverywhere()
        assertOwnSave()
        repeat(10) { if (!Pvp.inMatch) { Thread.sleep(5); a.onFrame(2f) } }
        assertTrue("gegen die KI gestartet", Pvp.inMatch)
        assertNotNull(a.game.pvp)
        a.game.relics = 3
        saveEverywhere()
        assertOwnSave()
        startServer()
        a.onFrame(Pvp.SYNC_EVERY)
        assertBackHome()
    }

    @Test
    fun hostClosesPvpAndPlayerLeaves() {
        val host = beginMatch()
        post("/pvp/${host.getString("code")}/close", "token" to host.getString("token"))
        a.onFrame(Pvp.SYNC_EVERY)
        saveEverywhere()
        assertOwnSave()
        a.leavePvp()
        assertBackHome()
    }

    @Test
    fun lostPvpMatchKeepsOwnSave() {
        beginMatch()
        a.sheet?.close()
        a.game.gameOver = true
        a.game.cards.addLast(Card("Ende", "Der Herzstein ist gefallen", CardKind.MAJOR))
        a.onFrame(0.1f)
        assertFalse(a.inGame)
        assertOwnSave()
        // Vom Endbild aus ist der eigene Bund nicht ohne Rückfrage weg.
        a.onTitleButton("new")
        assertOwnSave()
        a.sheet?.close()
        a.showTitle()
        a.enterGame()
        assertBackHome()
    }

    @Test
    fun unreadableOwnSaveIsNotReplaced() {
        joinAsWatcher()
        a.prefs.edit().putString("save", "{kaputt").commit()
        a.leaveCoop()
        a.enterGame()
        a.save()
        assertEquals("{kaputt", a.prefs.getString("save", null))
    }

    @Test
    fun oversizedStateIsRejected() {
        val bytes = ByteArrayOutputStream()
        GZIPOutputStream(bytes).use { gz -> val zero = ByteArray(1024 * 1024); repeat(20) { gz.write(zero) } }
        val bomb = "gz:" + Base64.getEncoder().encodeToString(bytes.toByteArray())
        assertThrows(IllegalArgumentException::class.java) { Coop.unpack(bomb) }
    }

    @Test
    fun onlyWebAddressesAndServerTopicsAreOpened() {
        val topic = "herzstein-" + "0a".repeat(16)
        assertTrue(TurnAlerts.validTopic("https://ntfy.example.com", topic))
        assertTrue(TurnAlerts.validTopic("http://10.0.0.5:8080/", topic))
        for (base in listOf("intent://x#Intent;end", "file:///sdcard", "javascript:alert(1)", "https://", "ntfy.example.com", ""))
            assertFalse(base, TurnAlerts.validTopic(base, topic))
        assertFalse(TurnAlerts.validTopic("https://ntfy.example.com", "../$topic"))
        assertFalse(TurnAlerts.validTopic("https://ntfy.example.com", "x"))
    }
}
