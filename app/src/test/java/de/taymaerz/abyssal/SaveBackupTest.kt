package de.taymaerz.abyssal

import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import de.taymaerz.abyssal.core.Faction
import de.taymaerz.abyssal.core.Game
import de.taymaerz.abyssal.core.SaveGame
import java.net.ProxySelector
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

/** Ein unlesbarer Spielstand geht nie verloren: Sicherung vom Tagesbeginn, Aufbewahrung, neuer Versuch nach dem Update. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "de")
class SaveBackupTest {
    private val old = ProxySelector.getDefault()
    @Before fun offline() { ProxySelector.setDefault(NoNet) }
    @After fun online() { ProxySelector.setDefault(old) }

    private fun start(): MainActivity = Robolectric.buildActivity(MainActivity::class.java).setup().get().also { ShadowLooper.idleMainLooper() }
    private fun texts(v: View): String = if (v is TextView) v.text.toString() else if (v is ViewGroup) (0 until v.childCount).joinToString("\n") { texts(v.getChildAt(it)) } else ""
    private fun good(day: Int) = SaveGame.save(Game(77).also { it.chooseFaction(Faction.ORKS); it.day = day; it.gold = 123f }, System.currentTimeMillis())

    @Test
    fun damagedSaveFallsBackToTheDailyBackup() {
        val first = start(); first.game = Game(77).also { it.chooseFaction(Faction.ORKS); it.day = 4 }; first.enterGame()
        val backup = first.prefs.getString("saveDay", null)!!
        first.game.gold = 999f; first.save()
        assertEquals("Am selben Tag bleibt die Sicherung stehen", backup, first.prefs.getString("saveDay", null))
        first.game.day = 5; first.save(); assertTrue(first.prefs.getString("saveDay", null) != backup)
        first.prefs.edit().putString("save", "{kaputt").commit()
        val a = start()
        assertEquals(5, a.game.day); assertEquals(Faction.ORKS, a.game.faction); assertEquals("{kaputt", a.prefs.getString("saveBroken", null))
        assertTrue(texts(a.sheet!!.content), "Sicherung vom Beginn von Tag 5" in texts(a.sheet!!.content))
    }

    @Test
    fun unreadableSaveIsKeptAndTriedAgain() {
        val first = start(); first.prefs.edit().remove("saveDay").putString("save", "{kaputt").commit()
        val a = start()
        assertFalse(a.game.factionChosen); assertNull(a.prefs.getString("save", null)); assertEquals("{kaputt", a.prefs.getString("saveBroken", null))
        assertTrue("nicht lesbar" in texts(a.sheet!!.content))
        // Ohne neuen Lesefehler meldet sich das Spiel beim nächsten Start nicht noch einmal.
        assertNull(start().sheet)
        // Nach dem Update ist er wieder lesbar.
        a.prefs.edit().putString("saveBroken", good(9)).commit()
        val c = start(); assertEquals(9, c.game.day); assertNull(c.prefs.getString("saveBroken", null)); assertTrue(c.prefs.contains("save"))
        assertTrue("wieder öffnen" in texts(c.sheet!!.content))
    }
}
