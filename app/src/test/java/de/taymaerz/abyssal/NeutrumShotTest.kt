package de.taymaerz.abyssal

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import de.taymaerz.abyssal.core.Faction
import de.taymaerz.abyssal.core.Game
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Bild der Neutren im Einzelspiel: Besitzfarben, Wegweiser am Rand, Name über dem Herzstein. Ausgabe: `app/build/neutrum-shots`. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class NeutrumShotTest {
    private class ShotHost(override val game: Game) : GameView.Host {
        override fun onFrame(dt: Float) {}
        override fun toast(msg: String) {}
        override fun viewportTop(): Float = 300f
        override fun viewportBottom(): Float = 2300f
        override fun highlightTiles(): List<Int> = emptyList()
    }

    @Test
    fun neutrumsAreEasyToFind() {
        val ctx = RuntimeEnvironment.getApplication()
        Pal.init(ctx); Px.init(ctx)
        val g = Game(7L, soloNpcs = 3)
        g.chooseFaction(Faction.entries[0])
        repeat(1200) { g.update(0.1f, it * 100L) }
        val v = GameView(ctx, ShotHost(g)).apply { fixedTime = 1f; paused = true }
        v.measure(View.MeasureSpec.makeMeasureSpec(1233, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(2673, View.MeasureSpec.EXACTLY))
        v.layout(0, 0, 1233, 2673)
        val dir = File("build/neutrum-shots").apply { mkdirs() }
        fun shot(name: String): File {
            val b = Bitmap.createBitmap(1233, 2673, Bitmap.Config.ARGB_8888)
            v.draw(Canvas(b))
            return File(dir, "$name.png").also { f -> f.outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) } }
        }
        assertTrue(shot("home").length() > 0)
        val n = g.npcs[0]
        v.focus(n.heartX + 0.5f, n.heartY + 0.5f)
        assertTrue(shot("neutrum").length() > 0)
    }
}
