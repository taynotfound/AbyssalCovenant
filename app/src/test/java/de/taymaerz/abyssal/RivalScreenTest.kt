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

/** Der Gegenkult im Zellen-Blatt: Lage, Überfall und Tribut über die echten Knöpfe. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class RivalScreenTest {

    private fun texts(v: View, out: MutableList<TextView> = mutableListOf()): List<TextView> {
        if (v is TextView) out += v
        if (v is ViewGroup) for (i in 0 until v.childCount) texts(v.getChildAt(i), out)
        return out
    }

    @Test
    fun rivalSectionRaidsAndPaysTribute() {
        Lang.english = false
        Music.enabled = false
        Sfx.enabled = false
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        Lang.english = false
        val g = Game(5).apply { chooseFaction(Faction.BUND) }
        g.rival.faction = Faction.GRAB; g.rival.strength = 30f; g.rival.hostility = 45f; g.rival.renown = 4
        g.cards.clear()
        g.gold = 600f
        a.game = g
        a.enterGame()
        a.screens.cells()
        ShadowLooper.idleMainLooper()

        val sheet = a.sheet ?: error("Zellen-Blatt nicht offen")
        fun button(label: String) = texts(a.sheet!!).firstOrNull { it.text.startsWith(label) }
            ?: error("kein Knopf „$label“ in: " + texts(a.sheet!!).joinToString(" | ") { it.text })
        assertTrue("Gegenkult-Abschnitt fehlt", texts(sheet).any { it.text.toString() == g.rival.name })

        // Eine Kreatur auswählen und den Gegenkult überfallen.
        val creature = texts(sheet).first { it.text.toString() == g.creatures.first { c -> c.available && !c.isHerald }.name }
        (generateSequence(creature as View) { it.parent as? View }.first { it.hasOnClickListeners() }).performClick()
        ShadowLooper.idleMainLooper()
        val before = g.rival.playerWins + g.rival.rivalWins

        // Bild fürs README, bevor der Überfall das Blatt schließt.
        val root = a.root
        root.measure(View.MeasureSpec.makeMeasureSpec(root.width.coerceAtLeast(1080), View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(root.height.coerceAtLeast(2000), View.MeasureSpec.EXACTLY))
        root.layout(0, 0, root.measuredWidth, root.measuredHeight)
        val scroll = generateSequence(button("Gegenkult überfallen") as View) { it.parent as? View }.firstOrNull { it is android.widget.ScrollView } as? android.widget.ScrollView
        scroll?.scrollTo(0, (scroll.getChildAt(0).height - scroll.height).coerceAtLeast(0))
        val shot = Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888)
        root.draw(Canvas(shot))
        FileOutputStream(File(File("../docs/screenshots").apply { mkdirs() }, "rival.png")).use { shot.compress(Bitmap.CompressFormat.PNG, 100, it) }

        button("Gegenkult überfallen").performClick()
        ShadowLooper.idleMainLooper()
        assertTrue("Überfall wurde nicht ausgeführt", g.rival.playerWins + g.rival.rivalWins == before + 1)
        assertTrue(g.rival.raidedDay == g.day)

        // Tribut über das neu geöffnete Blatt.
        a.screens.cells()
        ShadowLooper.idleMainLooper()
        val gold = g.gold
        texts(a.sheet!!).first { it.text.startsWith("Tribut zahlen") }.performClick()
        ShadowLooper.idleMainLooper()
        assertTrue("Tribut nicht bezahlt", g.gold < gold && g.rival.truce(g.day))
    }
}
