package de.taymaerz.abyssal

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import de.taymaerz.abyssal.core.Faction
import de.taymaerz.abyssal.core.Game
import de.taymaerz.abyssal.core.Hero
import de.taymaerz.abyssal.core.HeroSkill
import de.taymaerz.abyssal.core.HeroType
import de.taymaerz.abyssal.core.Lang
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper
import java.io.File

/** Die Heldenleiste in der echten Oberfläche: Bild, Umschalter, Fähigkeit per Tipp. Ausgabe: `app/build/hero-shots`. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class HeroBarTest {
    private fun tap(v: View, x: Float, y: Float) {
        val t = SystemClock.uptimeMillis()
        v.dispatchTouchEvent(MotionEvent.obtain(t, t, MotionEvent.ACTION_DOWN, x, y, 0))
        v.dispatchTouchEvent(MotionEvent.obtain(t, t + 30, MotionEvent.ACTION_UP, x, y, 0))
        ShadowLooper.idleMainLooper()
    }

    @Test
    fun barWorksInTheRealScreen() {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        Lang.english = false
        val g = Game(5).apply { chooseFaction(Faction.entries[0]); if (champion == null) spawnChampion(); cards.clear() }
        a.game = g
        a.enterGame()
        ShadowLooper.idleMainLooper()
        a.gameView.paused = true
        g.herald.level = 3
        val c = g.champion!!
        repeat(3) { g.heroes += Hero(HeroType.SCHILDRITTER, c.x + 1f, c.y + it * 0.4f) }
        g.herald.skillCd[HeroSkill.STURMSPRUNG.ordinal] = 9f
        c.hp = c.maxHp * 0.6f
        a.gameView.focus(c.x, c.y)
        val o = a.overlay
        val dir = File("build/hero-shots").apply { mkdirs() }
        fun shot(name: String, v: View = a.window.decorView) {
            val b = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
            v.draw(Canvas(b))
            File(dir, "$name.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        shot("bar")
        assertTrue(g.herald.auto)
        tap(o, o.heroModeCenter.first, o.heroModeCenter.second)
        assertFalse("Umschalter übergibt dir den Helden", g.herald.auto)
        val (x, y) = o.heroSkillCenter(0)
        tap(o, x, y)
        assertEquals(HeroSkill.SPALTHIEB.cooldown, g.herald.skillCd[HeroSkill.SPALTHIEB.ordinal], 0.5f)
        shot("controlled")
        a.screens.herald()
        ShadowLooper.idleMainLooper()
        shot("sheet")
    }
}
