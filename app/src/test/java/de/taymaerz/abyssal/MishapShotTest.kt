package de.taymaerz.abyssal

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.MotionEvent
import de.taymaerz.abyssal.core.Game
import de.taymaerz.abyssal.core.Lang
import de.taymaerz.abyssal.core.Mishap
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class MishapShotTest {
    /** Das Fenster erklärt, „Nicht mehr zeigen“ merkt sich nur diese eine Art, der Frosch klebt an der Scheibe. */
    @Test
    fun windowCanBeMutedPerKind() {
        val a = org.robolectric.Robolectric.buildActivity(MainActivity::class.java).setup().get(); Lang.english = false
        a.game = Game(5).also { it.chooseFaction(de.taymaerz.abyssal.core.Faction.BUND) }
        Settings.setMishapInfo(true); Settings.setCalm(false) // Das große Fenster gibt es nur ohne „Ruhige Meldungen“.
        val o = a.overlay; val dir = File("build/mishap-shots").apply { mkdirs() }
        fun shot(name: String): Bitmap { val b = Bitmap.createBitmap(1233, 2673, Bitmap.Config.ARGB_8888); o.layout(0, 0, 1233, 2673); val c = Canvas(b); c.drawColor(0xFF4A4038.toInt()); o.draw(c); File(dir, "$name.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }; return b }
        for (m in Mishap.entries) { assertTrue(Sprites.has(mishapSprite(m))); o.showMishap(m); shot(m.name) }
        o.showMishap(Mishap.ZIEGE); shot("ZIEGE")
        val (x, y) = o.mishapMuteCenter()
        for (act in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) o.onTouchEvent(MotionEvent.obtain(0, 0, act, x, y, 0))
        assertEquals(setOf("ZIEGE"), Settings.mishapMuted)
        o.showMishap(Mishap.ZIEGE); shot("stumm"); assertFalse(o.mishapOpen)
        o.showMishap(Mishap.SCHWEIN); shot("schwein2"); assertTrue(o.mishapOpen)
        o.showFrog(); Thread.sleep(300); shot("frosch_scheibe")
        Settings.setMishapInfo(true); Settings.setCalm(true); assertTrue(Settings.mishapMuted.isEmpty())
    }

    @Test
    fun crittersOnTheMap() {
        val ctx = org.robolectric.RuntimeEnvironment.getApplication(); Pal.init(ctx); Px.init(ctx)
        val r = Renderer(); val b = Bitmap.createBitmap(5 * 128, 3 * 128, Bitmap.Config.ARGB_8888); val c = Canvas(b); c.drawColor(0xFF4A4038.toInt()); c.scale(64f, 64f)
        for ((k, m) in Mishap.entries.filter { it.critter }.withIndex()) for (n in 0..2) r.drawCaper(c, de.taymaerz.abyssal.core.Caper(m, k * 2 + 1f, n * 2 + 1.2f), n * 0.12f + 0.05f)
        val cr = de.taymaerz.abyssal.core.Creature(77, de.taymaerz.abyssal.core.Body.ROTZAHN).also { it.mind.frog = 2f }; r.drawCreature(c, cr, 0.4f, 5.6f, 1f, 0.3f)
        File("build/mishap-shots").mkdirs(); File("build/mishap-shots/karte.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
