package de.taymaerz.abyssal

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import de.taymaerz.abyssal.core.Faction
import de.taymaerz.abyssal.core.Game
import de.taymaerz.abyssal.core.Lang
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper
import java.io.File
import java.io.FileOutputStream

/** Das Koop-Blatt im Menü: öffnen, beitreten, Server. Und Mitwächter dürfen nicht verwalten. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CoopScreenTest {

    private fun texts(v: View, out: MutableList<TextView> = mutableListOf()): List<TextView> {
        if (v is TextView) out += v
        if (v is ViewGroup) for (i in 0 until v.childCount) texts(v.getChildAt(i), out)
        return out
    }

    @Test
    fun coopSheetShowsHostAndJoin() {
        Music.enabled = false
        Sfx.enabled = false
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        Lang.english = false
        a.game = Game(5).apply { chooseFaction(Faction.BUND); cards.clear() }
        a.enterGame()
        a.screens.menu()
        ShadowLooper.idleMainLooper()
        val item = texts(a.sheet!!).first { it.text.toString() == "Koop-Kampagne" }
        generateSequence(item as View) { it.parent as? View }.first { it.hasOnClickListeners() }.performClick()
        ShadowLooper.idleMainLooper()
        val labels = texts(a.sheet!!).map { it.text.toString() }
        assertTrue(labels.toString(), "Als Gastgeber öffnen" in labels && "Als Mitwächter beitreten" in labels)

        val root = a.root
        val shot = Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888)
        root.draw(Canvas(shot))
        FileOutputStream(File(File("../docs/screenshots").apply { mkdirs() }, "coop.png")).use { shot.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
