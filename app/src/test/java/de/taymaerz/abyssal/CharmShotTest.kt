package de.taymaerz.abyssal

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import de.taymaerz.abyssal.core.Body
import de.taymaerz.abyssal.core.DamageType
import de.taymaerz.abyssal.core.Faction
import de.taymaerz.abyssal.core.Game
import de.taymaerz.abyssal.core.Hero
import de.taymaerz.abyssal.core.HeroType
import de.taymaerz.abyssal.core.Lang
import de.taymaerz.abyssal.core.flipCard
import java.io.File
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CharmShotTest {
    @Test
    fun comboAndCards() {
        val a = org.robolectric.Robolectric.buildActivity(MainActivity::class.java).setup().get(); Lang.english = false
        val g = Game(5).also { it.chooseFaction(Faction.BUND) }; a.game = g; a.startTemplate = Game(5)
        while (g.week == null) { g.dayTime = 299.9f; g.creatures.forEach { it.hp = it.maxHp }; g.update(0.3f, 1L) }
        val dir = File("build/charm-shots").apply { mkdirs() }
        fun shot(n: String) { val r = a.window.decorView; val m = Bitmap.createBitmap(r.width, r.height, Bitmap.Config.ARGB_8888); r.draw(Canvas(m)); File(dir, "$n.png").outputStream().use { m.compress(Bitmap.CompressFormat.PNG, 100, it) } }
        a.titleView.visibility = View.GONE; a.gameView.paused = true
        g.heroes.clear(); g.waveQueue.clear(); g.cards.clear(); g.startWave(); g.cards.clear()
        val h = Hero(HeroType.PALADIN, g.heartX + 0.5f, g.heartY - 5f).also { it.hp = 9999f }; g.heroes += h; val c = g.spawnCreature(Body.ROTZAHN)
        // strikeHero ist intern: Die Kombo entsteht im echten Kampf.
        c.x = h.x + 0.6f; c.y = h.y; c.xp = 500f; var t = 0; while (g.combo < 27 && t++ < 4000) { h.hp = 9999f; c.hp = c.maxHp; g.update(0.1f, 1L) }
        a.gameView.focus(h.x, h.y); ShadowLooper.idleMainLooper(300, TimeUnit.MILLISECONDS); shot("kombo")
        g.waveQueue.clear(); g.stairQueue.clear(); t = 0
        while (g.show == null && t++ < 6000) { g.waveQueue.clear(); g.heroes.clear(); g.update(0.1f, 1L) }
        floatArrayOf(620f, 240f, 10f, 20f, 90f, 25f).forEachIndexed { i, v -> g.tally.last[i] = v; g.tally.total[i] = v * (6 - i) }; g.waveIndex = 5
        g.tiles.indices.filter { g.tiles[it] == de.taymaerz.abyssal.core.Tile.FLOOR && g.building[it] < 0 }.take(3).forEach { g.trap[it] = 0; g.trapUses[it] = 3 }
        val w = g.show!!; assertNotNull(w); a.screens.show(w); ShadowLooper.idleMainLooper(900, TimeUnit.MILLISECONDS); shot("karten")
        assertEquals(null, g.flipCard(1)); a.screens.show(w); ShadowLooper.idleMainLooper(900, TimeUnit.MILLISECONDS); shot("offen")
    }

    /** Ein Tipp auf die Wellenuhr: wer kommt, und was dagegen hilft. */
    @Test
    fun waveClockShowsWhoComes() {
        val a = org.robolectric.Robolectric.buildActivity(MainActivity::class.java).setup().get(); Lang.english = false
        val g = Game(5).also { it.chooseFaction(Faction.BUND); it.waveIndex = 7 }; a.game = g; a.startTemplate = Game(5); a.titleView.visibility = View.GONE; a.gameView.paused = true
        repeat(3) { g.spawnCreature(Body.ROTZAHN) }
        val dir = File("build/charm-shots").apply { mkdirs() }
        fun shot(n: String) { ShadowLooper.idleMainLooper(900, TimeUnit.MILLISECONDS); val r = a.window.decorView; val m = Bitmap.createBitmap(r.width, r.height, Bitmap.Config.ARGB_8888); r.draw(Canvas(m)); File(dir, "$n.png").outputStream().use { m.compress(Bitmap.CompressFormat.PNG, 100, it) } }
        shot("uhr")
        assertEquals(null, a.sheet)
        val d = a.resources.displayMetrics.density; val x = a.overlay.width * 0.4f; var y = a.overlay.insetTop + 50f * d
        while (a.sheet == null && y < a.overlay.insetTop + 100f * d) { for (k in listOf(android.view.MotionEvent.ACTION_DOWN, android.view.MotionEvent.ACTION_UP)) a.overlay.onTouchEvent(android.view.MotionEvent.obtain(0L, 0L, k, x, y, 0)); y += 6f * d }
        assertNotNull(a.sheet); shot("spaeher")
    }
}
