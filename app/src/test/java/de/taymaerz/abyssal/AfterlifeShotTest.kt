package de.taymaerz.abyssal

import android.graphics.Bitmap
import android.graphics.Canvas
import de.taymaerz.abyssal.core.Body
import de.taymaerz.abyssal.core.Faction
import de.taymaerz.abyssal.core.Game
import de.taymaerz.abyssal.core.Lang
import de.taymaerz.abyssal.core.WinRule
import de.taymaerz.abyssal.core.meetWiderpart
import java.io.File
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AfterlifeShotTest {
    @Test
    fun copiesBarAndMenus() {
        val a = org.robolectric.Robolectric.buildActivity(MainActivity::class.java).setup().get(); Lang.english = false
        val g = Game(5).also { it.winRule = WinRule.NACHLEBEN; it.length = de.taymaerz.abyssal.core.GameLength.KURZ; it.chooseFaction(Faction.BUND) }; a.game = g
        val w = g.meetWiderpart()!!; repeat(6) { g.spawnCreature(Body.ROTZAHN) }; w.heart = 64f; g.waveIndex = 5; g.startWave()
        var t = 0; while (g.echoes.isNotEmpty() && t++ < 400) g.update(0.05f, 1L)
        assertTrue(g.heroes.any { it.echo }); g.cards.clear()
        g.heroes.filter { it.echo }.forEachIndexed { i, h -> h.x = g.heartX - 1f + i; h.y = g.heartY - 3f; h.hp = h.maxHp * 0.7f }
        g.creatures[0].x = g.heartX + 0.5f; g.creatures[0].y = g.heartY - 1.8f
        val dir = File("build/afterlife-shots").apply { mkdirs() }
        fun shot(n: String) { ShadowLooper.idleMainLooper(700, TimeUnit.MILLISECONDS); val r = a.window.decorView; val m = Bitmap.createBitmap(r.width, r.height, Bitmap.Config.ARGB_8888); r.draw(Canvas(m)); File(dir, "$n.png").outputStream().use { m.compress(Bitmap.CompressFormat.PNG, 100, it) } }
        a.titleView.visibility = android.view.View.GONE; a.gameView.paused = true
        a.gameView.focus(g.heartX + 0.5f, g.heartY - 1f); shot("runde"); a.gameView.focus(g.heartX + 0.5f, g.heartY - 1f); shot("runde")
        a.prefs.edit().putString("newRule", "NACHLEBEN").apply(); a.screens.newGameSetup { _, _, _, _, _, _ -> }; ShadowLooper.idleMainLooper(700, TimeUnit.MILLISECONDS)
        fun scrolls(v: android.view.View): List<android.widget.ScrollView> = (if (v is android.widget.ScrollView) listOf(v) else emptyList()) + ((v as? android.view.ViewGroup)?.let { p -> (0 until p.childCount).flatMap { scrolls(p.getChildAt(it)) } } ?: emptyList())
        scrolls(a.window.decorView).forEach { it.scrollTo(0, 99999) }; shot("neu")
        a.screens.goals(); shot("siege")
    }
}
