package de.taymaerz.abyssal

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import de.taymaerz.abyssal.core.Card
import de.taymaerz.abyssal.core.CardKind
import de.taymaerz.abyssal.core.ClutchKind
import de.taymaerz.abyssal.core.Faction
import de.taymaerz.abyssal.core.Game
import de.taymaerz.abyssal.core.Lang
import de.taymaerz.abyssal.core.RoomType
import de.taymaerz.abyssal.core.Tile
import de.taymaerz.abyssal.core.postSentries
import de.taymaerz.abyssal.core.train
import java.io.File
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper

/** Kurze Menüs, ruhige Meldungen, Gelege und der Gegner hinter dem Neutrum. Bilder: `app/build/entdecken-shots`. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DiscoverShotTest {
    private val dir = File("build/entdecken-shots").apply { mkdirs() }

    private fun brood(g: Game, tiles: Int) {
        var left = tiles
        for (y in g.heartY - 4 downTo 1) for (x in g.ox + 9..g.ox + 17) if (left > 0) { val i = g.idx(x, y); g.tiles[i] = Tile.FLOOR; g.building[i] = -1; g.room[i] = RoomType.BRUT.ordinal; left-- }
        g.mapVersion++
    }

    private fun texts(v: View): List<TextView> = when {
        v.visibility != View.VISIBLE -> emptyList()
        v is TextView -> listOf(v)
        v is ViewGroup -> (0 until v.childCount).flatMap { texts(v.getChildAt(it)) }
        else -> emptyList()
    }

    @Test
    fun menusAreShortAndNewsIsCalm() {
        val a = org.robolectric.Robolectric.buildActivity(MainActivity::class.java).setup().get(); Lang.english = false
        val g = Game(7L, soloNpcs = 1, foeBehind = true).also { it.chooseFaction(Faction.DRACHEN) }
        a.game = g; a.startTemplate = Game(7L, soloNpcs = 1, foeBehind = true); a.titleView.visibility = View.GONE; a.gameView.paused = true
        g.cards.clear(); g.autoTrain = false; brood(g, 27); g.gold = 400f; g.food = 400f
        g.roster().filter { g.unitUnlocked(it) }.let { r -> assertNull(g.train(r[0])); g.train(r[1 % r.size]); g.train(r[0]) }
        repeat(5) { g.spawnCreature(g.roster()[0]) }; g.spawnCreature(g.roster()[1]); g.postSentries()
        fun shot(n: String) { ShadowLooper.idleMainLooper(400, TimeUnit.MILLISECONDS); val r = a.window.decorView; val m = Bitmap.createBitmap(r.width, r.height, Bitmap.Config.ARGB_8888); r.draw(Canvas(m)); File(dir, "$n.png").outputStream().use { m.compress(Bitmap.CompressFormat.PNG, 100, it) } }
        fun sheetPx() = a.sheet!!.content.height
        a.gameView.focus(g.ox + 13f, g.heartY - 4f); a.overlay.pushBanner(Card("Das Gelege ist sicher", "Langer Text", CardKind.GOOD, "✔")); shot("karte")
        a.screens.creatures(); shot("truppe"); assertTrue("Truppe zu lang: ${sheetPx()}", sheetPx() < 2 * a.window.decorView.height)
        fun tap(t: String) { var v: View? = texts(a.sheet!!).first { it.text.toString().startsWith(t) }; while (v != null && !v.hasOnClickListeners()) v = v.parent as? View; v!!.performClick(); ShadowLooper.idleMainLooper(300, TimeUnit.MILLISECONDS) }
        tap("Ausbilden"); shot("ausbilden")
        a.screens.build(0); shot("bauen-0"); a.screens.build(1); shot("bauen-1"); a.screens.build(2); shot("bauen-2"); a.screens.build(3); shot("bauen-3"); a.screens.build(4); shot("bauen-4")
        a.screens.cells(); shot("zellen"); a.screens.foes(); shot("gegner")
        assertTrue(texts(a.sheet!!).any { it.text.contains(g.neighbour!!.name) })
        a.screens.cult(); shot("kult"); a.screens.research(); shot("forschung"); a.screens.menu(); shot("menue"); a.screens.handbook(); shot("handbuch"); a.screens.settings(); shot("einstellungen")
        a.sheet?.close()
        // Ruhig: Ein Ereignis springt nicht auf, es wartet als Zeichen am Rand.
        ShadowLooper.idleMainLooper(600, TimeUnit.MILLISECONDS)
        g.pendingEvent = de.taymaerz.abyssal.core.Events.list.first { it.key == "haendler" }.key
        shot("wartet"); assertNull(a.sheet); assertEquals(1, a.pending().size)
        a.pending().first().open(); shot("besuch"); assertNotNull(a.sheet)
    }

    @Test
    fun newGameSheet() {
        val a = org.robolectric.Robolectric.buildActivity(MainActivity::class.java).setup().get(); Lang.english = false
        a.screens.newGameSetup { _, _, _, _, _, _ -> }; ShadowLooper.idleMainLooper(500, TimeUnit.MILLISECONDS)
        val r = a.window.decorView; val m = Bitmap.createBitmap(r.width, r.height, Bitmap.Config.ARGB_8888); r.draw(Canvas(m)); File(dir, "neues-spiel.png").outputStream().use { m.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test
    fun theWholeMountainAndEveryClutch() {
        val ctx = org.robolectric.RuntimeEnvironment.getApplication(); Pal.init(ctx); Px.init(ctx)
        val host = object : GameView.Host {
            override var game = Game(7L, soloNpcs = 1, foeBehind = true).also { it.chooseFaction(Faction.BUND) }
            override fun onFrame(dt: Float) {}
            override fun toast(msg: String) {}
            override fun viewportTop() = 0f
            override fun viewportBottom() = 2400f
            override fun highlightTiles(): List<Int> = emptyList()
        }
        val g = host.game
        val v = GameView(ctx, host).apply { fixedTime = 1f; paused = true }
        v.measure(View.MeasureSpec.makeMeasureSpec(1200, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(2400, View.MeasureSpec.EXACTLY)); v.layout(0, 0, 1200, 2400)
        fun shot(n: String, x: Float, y: Float) { v.focus(x, y); val b = Bitmap.createBitmap(1200, 2400, Bitmap.Config.ARGB_8888); v.draw(Canvas(b)); File(dir, "$n.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) } }
        val foe = g.neighbour!!
        shot("tor", g.gateX + 0.5f, g.gateY - 2f); shot("nachbar", foe.heartX + 0.5f, foe.heartY + 0.5f); shot("nachbartor", g.foeGateX + 0.5f, g.foeGateY + 1f)
        val n = ClutchKind.entries.size; val k = 96; val out = Bitmap.createBitmap(n * k, k, Bitmap.Config.ARGB_8888); val c = Canvas(out); c.drawColor(0xFF4A3A30.toInt())
        ClutchKind.entries.forEachIndexed { i, e -> c.drawBitmap(Sprites.fine(Sprites.get("cl_" + e.name.lowercase())), null, android.graphics.RectF(i * k + 0f, 0f, i * k + k + 0f, k + 0f), null) }
        File(dir, "gelege.png").outputStream().use { out.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
