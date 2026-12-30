package de.taymaerz.abyssal

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import de.taymaerz.abyssal.core.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PuzzleShotTest {
    private fun find(v: View, t: String): View? {
        if (v is TextView && v.text.toString().contains(t)) return v
        if (v is ViewGroup) for (i in 0 until v.childCount) find(v.getChildAt(i), t)?.let { return it }
        return null
    }

    /** Der Stein auf der Karte, jedes Rätselblatt, und eines bis zum Preis durchgeklickt. */
    @Test
    fun shots() {
        val a = org.robolectric.Robolectric.buildActivity(MainActivity::class.java).setup().get()
        Lang.english = false
        val g = Game(5L).apply { chooseFaction(Faction.BUND); cards.clear(); mapVersion++ }
        a.game = g; a.enterGame()
        ShadowLooper.idleMainLooper()
        a.gameView.paused = true
        val root = a.window.decorView
        val dir = File("build/puzzle-shots").apply { mkdirs() }
        fun shot(n: String) { ShadowLooper.idleMainLooper(); val b = Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888); root.draw(Canvas(b)); File(dir, n).outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) } }
        fun tap(t: String) { var v: View? = find(root, t); assert(v != null) { t }; while (v != null && !v.performClick()) v = v.parent as? View; ShadowLooper.idleMainLooper() }
        g.puzzle = Puzzle(PuzzleKind.WAAGE, 3, 4, g.heartX + 2, g.heartY - 2)
        a.gameView.focus(g.heartX + 0.5f, g.heartY - 1f); shot("0karte.png")
        for (k in PuzzleKind.entries) { g.puzzle = Puzzle(k, 3, 4, g.heartX + 2, g.heartY - 2); a.screens.puzzle(); shot("${k.ordinal + 1}${k.name.lowercase()}.png") }
        g.puzzle = Puzzle(PuzzleKind.KISTEN, 5, 4, g.heartX + 2, g.heartY - 2); a.screens.puzzle(); ShadowLooper.idleMainLooper()
        tap("Kiste ${g.puzzle!!.goal + 1}")
        assertNull(g.puzzle); assertEquals(1, g.puzzlesSolved); shot("7geloest.png")
    }
}
