package de.taymaerz.abyssal

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.RectF
import android.view.View
import de.taymaerz.abyssal.core.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Bilder der Abschluss-Sequenzen, Leichen und Artefakte. Ausgabe: `app/build/finisher-shots`. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class FinisherShotTest {
    private class ShotHost(override val game: Game) : GameView.Host {
        override fun onFrame(dt: Float) {}
        override fun toast(msg: String) {}
        override fun viewportTop(): Float = 0f
        override fun viewportBottom(): Float = 1100f
        override fun highlightTiles(): List<Int> = emptyList()
    }
    private val dir = File("build/finisher-shots").apply { mkdirs() }
    private fun save(b: Bitmap, n: String) = File(dir, n).outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
    private fun hash(b: Bitmap): Int { val a = IntArray(b.width * b.height); b.getPixels(a, 0, b.width, 0, 0, b.width, b.height); return a.contentHashCode() }

    @Test
    fun everyDeathPlaysItsOwnSequence() {
        val ctx = RuntimeEnvironment.getApplication(); Pal.init(ctx); Px.init(ctx); Lang.english = false
        val times = listOf(0.3f, 0.9f, 1.25f, 1.75f, 2.2f, 2.9f)
        val stage = FinisherStage(); val seen = HashSet<Int>()
        val list = Fatality.entries
        for (part in 0..1) {
            val rows = list.drop(part * 9).take(9)
            val b = Bitmap.createBitmap(times.size * 300, rows.size * 194, Bitmap.Config.ARGB_8888); val c = Canvas(b)
            for ((y, k) in rows.withIndex()) {
                val f = Finish(k, 1, "Paladin", "Goblin", listOf(HeroType.PALADIN, HeroType.KNAPPE, HeroType.ALDRIC)[y % 3], null, null, if (k.ordinal < 10) Body.ROTZAHN else null, Gore.BLUT)
                for ((x, t) in times.withIndex()) stage.draw(c, f, t, RectF(x * 300f + 4, y * 194f + 4, x * 300f + 292, y * 194f + 184), false, true, 1f)
                val one = Bitmap.createBitmap(288, 180, Bitmap.Config.ARGB_8888); stage.draw(Canvas(one), f, 2f, RectF(0f, 0f, 288f, 180f), false, true, 1f)
                assertTrue("$k sieht aus wie eine andere", seen.add(hash(one)))
            }
            save(b, "sequenzen$part.png")
        }
        // Auch der Hauptheld stirbt auf jede Art, durch jeden Heldentyp
        for (k in list) for (h in HeroType.entries) stage.draw(Canvas(Bitmap.createBitmap(288, 180, Bitmap.Config.ARGB_8888)),
            Finish(k, 2, "Held", h.label, null, Body.VORBOTE, h, null, Gore.BLUT), 1.9f, RectF(0f, 0f, 288f, 180f), true, false, 1f)
    }

    @Test
    fun theGamePausesUntilTheSequenceIsOver() {
        val ctx = RuntimeEnvironment.getApplication(); Pal.init(ctx); Px.init(ctx); Lang.english = false
        val g = Game(5L); g.chooseFaction(Faction.BUND)
        for (y in 6..16) for (x in 4..16) { val i = g.idx(x, y); g.tiles[i] = Tile.FLOOR; g.room[i] = -1; g.building[i] = -1; g.trap[i] = -1 }
        g.creatures.removeAll { !it.isHerald }
        val v = GameView(ctx, ShotHost(g)).apply { fixedTime = 1f }
        v.measure(View.MeasureSpec.makeMeasureSpec(1233, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(1100, View.MeasureSpec.EXACTLY)); v.layout(0, 0, 1233, 1100)
        val b = Bitmap.createBitmap(1233, 1100, Bitmap.Config.ARGB_8888)
        v.draw(Canvas(b)); v.focus(10.5f, 11f)
        // Leichen jeder Todesart und jedes Artefakt am Boden
        g.day = 2; g.trinketOffers += Trinket.entries.take(4)
        Fatality.entries.forEachIndexed { k, f ->
            val x = 5.5f + (k % 6) * 1.9f; val y = 7.5f + (k / 6) * 1.6f
            g.corpses += Corpse(x, y, HeroType.entries[k % 6], if (k % 5 == 4) Body.HUHN_HAHN else null, Gore.entries[k % 6], f, k % 2 == 0, g.totalTime - (if (k == 17) 60f else 3f))
            g.stains += Stain(x, y + 0.3f, Gore.entries[k % 6], 3, g.totalTime, k * 777)
        }
        Trinket.entries.forEachIndexed { k, t -> g.drops += TrinketDrop(t, 5f + (k % 9) * 1.25f, 12.3f + (k / 9) * 1.1f).also { it.age = -99f } }
        val c = g.spawnCreature(Body.ROTZAHN); c.x = 8f; c.y = 15.3f; c.trinket = Trinket.GUMMIHUHN; c.path = emptyList()
        v.paused = true; v.draw(Canvas(b)); save(b, "feld.png"); v.paused = false
        g.finishes += Finish(Fatality.KEGELN, 2, "Bruder Aldric", "", HeroType.ALDRIC, null, null, null, Gore.BLUT)
        v.draw(Canvas(b)); assertTrue(v.finishing)
        val before = g.totalTime
        repeat(5) { Thread.sleep(30); v.draw(Canvas(b)) }
        assertEquals("Das Spiel steht, solange die Sequenz läuft", before, g.totalTime, 0f)
        repeat(60) { if (v.finishing) { Thread.sleep(80); v.draw(Canvas(b)); if (it == 25) save(b, "vollbild.png") } }
        assertTrue(!v.finishing); repeat(5) { Thread.sleep(80); v.draw(Canvas(b)) }
        assertTrue("Danach geht es weiter", g.totalTime > before)
    }

    @Test
    fun theTraderMenu() {
        val a = org.robolectric.Robolectric.buildActivity(MainActivity::class.java).setup().get(); Lang.english = false
        val g = Game(5).apply { chooseFaction(Faction.BUND); if (champion == null) spawnChampion(); cards.clear(); gold = 900f; day = 2 }
        g.trinketOffers += listOf(Trinket.GUMMIHUHN, Trinket.SCHWIEGERMUTTER, Trinket.TASCHENVULKAN, Trinket.WECKER)
        val c = g.spawnCreature(Body.ROTZAHN); assertEquals(null, g.buyTrinket(Trinket.WECKER, c))
        a.game = g; a.enterGame(); a.screens.openTrinkets()
        org.robolectric.shadows.ShadowLooper.idleMainLooper(700, java.util.concurrent.TimeUnit.MILLISECONDS)
        val r = a.window.decorView; val b = Bitmap.createBitmap(r.width, r.height, Bitmap.Config.ARGB_8888); r.draw(Canvas(b)); save(b, "haendler.png")
    }
}
