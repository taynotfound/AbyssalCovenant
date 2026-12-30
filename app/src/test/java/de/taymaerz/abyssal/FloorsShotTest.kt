package de.taymaerz.abyssal

import android.graphics.Bitmap
import android.graphics.Canvas
import de.taymaerz.abyssal.core.Body
import de.taymaerz.abyssal.core.Faction
import de.taymaerz.abyssal.core.Game
import de.taymaerz.abyssal.core.Hero
import de.taymaerz.abyssal.core.HeroType
import de.taymaerz.abyssal.core.Lang
import de.taymaerz.abyssal.core.digStairs
import de.taymaerz.abyssal.core.floorOf
import de.taymaerz.abyssal.core.stairsBlocked
import java.io.File
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class FloorsShotTest {
    @Test
    fun mapsSwitchFloors() {
        val old = java.net.ProxySelector.getDefault(); java.net.ProxySelector.setDefault(NoNet)
        try { floors() } finally { java.net.ProxySelector.setDefault(old) }
    }

    private fun floors() {
        val a = org.robolectric.Robolectric.buildActivity(MainActivity::class.java).setup().get(); Lang.english = false
        val g = Game(5, floors = 4).also { it.chooseFaction(Faction.BUND) }; a.game = g; a.startTemplate = Game(5, floors = 4)
        fun descend(f: Int): Int {
            g.gold = 300f; g.basalt = 300f
            val i = (0 until g.W * g.H).filter { g.floorOf(it / g.W) == f && g.own(it % g.W, it / g.W) && g.stairsBlocked(it % g.W, it / g.W) == null }.minByOrNull { if (f == 0) kotlin.math.abs(it % g.W - g.heartX - 2) + kotlin.math.abs(it / g.W - g.heartY + 4) else kotlin.math.abs(it / g.W - 60) }!!
            assertEquals(null, g.digStairs(i % g.W, i / g.W)); return i
        }
        val s0 = descend(0); val s1 = descend(1); descend(2); g.cards.clear()
        val b = g.shafts[s0]!!; val bx = b % g.W + 0.5f; val by = b / g.W + 0.5f
        g.creatures.take(3).forEachIndexed { i, c -> c.x = bx - 1f + i; c.y = by + 1f }; g.spawnCreature(Body.ROTZAHN)
        g.holes[1].let { h -> g.heroes += Hero(HeroType.KNAPPE, h % g.W + 1.5f, h / g.W + 0.5f) }
        val dir = File("build/floor-shots").apply { mkdirs() }
        fun shot(n: String) { ShadowLooper.idleMainLooper(700, TimeUnit.MILLISECONDS); val r = a.window.decorView; val m = Bitmap.createBitmap(r.width, r.height, Bitmap.Config.ARGB_8888); r.draw(Canvas(m)); File(dir, "$n.png").outputStream().use { m.compress(Bitmap.CompressFormat.PNG, 100, it) } }
        a.titleView.visibility = android.view.View.GONE; a.gameView.paused = true
        shot("warm"); a.gameView.focus(g.heartX + 0.5f, g.heartY - 2f); shot("halle"); assertEquals(0, a.gameView.floor)
        a.onMapJump(bx, by); assertEquals(1, a.gameView.floor); shot("etage2")
        g.holes[1].let { a.onMapJump(it % g.W + 0.5f, it / g.W + 0.5f) }; shot("loch")
        a.onMapJump(13f, 160f); assertEquals(3, a.gameView.floor); shot("etage4"); a.onMapJump(13f, 105f); assertEquals(2, a.gameView.floor); shot("etage3"); val knob = (0 until a.root.childCount).map { a.root.getChildAt(it) }.filterIsInstance<FeedbackButton>().single(); assertEquals(false, knob.tucked)
        a.screens.build(0); shot("menue"); assertEquals(true, knob.tucked)
        check(s1 > 0)
    }
}
