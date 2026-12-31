package de.taymaerz.abyssal

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import de.taymaerz.abyssal.core.*
import java.io.File
import java.net.ProxySelector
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
class GrudgeShotTest {
    private fun texts(v: View): String = if (v is TextView) v.text.toString() + "\n" else if (v is ViewGroup) (0 until v.childCount).joinToString("") { texts(v.getChildAt(it)) } else ""

    @Test
    fun grudgesAreVisible() {
        val old = ProxySelector.getDefault(); ProxySelector.setDefault(NoNet)
        try {
            val a = org.robolectric.Robolectric.buildActivity(MainActivity::class.java).setup().get(); Lang.english = false
            val g = Game(3).also { it.chooseFaction(Faction.BUND) }; a.game = g; a.startTemplate = Game(3); a.titleView.visibility = View.GONE; a.gameView.paused = true
            val names = listOf("Odo", "Gisela", "Wolfram", "Edeltraud", "Kunibert", "Hanno", "Roswitha"); val nicks = listOf("Brandblase|Blister", "Nudelsieb|Colander", "Beule|Lump", "Blauzeh|Bluetoe", "Dauerwelle|The Perm", "Lunte|Fuse", "Zugluft|Draught")
            val list = HeroType.entries.filter { it != HeroType.ALDRIC }.mapIndexed { i, t -> Grudge(t, names[i], nicks[i], DamageType.entries[i + 1], DamageType.entries[(i + 4) % DamageType.entries.size], i % 3 + 1, 4, "Grumsch") }
            list.forEachIndexed { i, r -> g.heroes += Hero(r.type, g.heartX - 3.5f + i * 2f, g.heartY - 3f + i % 2).also { it.grudge = r; it.maxHp = 100f; it.hp = 60f + i * 10; if (i == 1) { it.mind.say = "Mein Fuß! Wo ist mein Fuß?"; it.mind.sayLeft = 9f } } }
            g.grudges += list.take(2)
            fun shot(n: String) {
                ShadowLooper.idleMainLooper(400, TimeUnit.MILLISECONDS); val r = a.window.decorView; val m = Bitmap.createBitmap(r.width, r.height, Bitmap.Config.ARGB_8888); r.draw(Canvas(m))
                File("build/grudge-$n.png").outputStream().use { m.compress(Bitmap.CompressFormat.PNG, 100, it) }
            }
            a.gameView.focus(g.heartX + 0.5f, g.heartY - 2f); shot("warm"); shot("karte")
            a.screens.goals(); shot("ziele"); val s = texts(a.sheet!!.content); assertTrue(s, "Odo „Brandblase“" in s && "Schwäche: ${DamageType.entries[4].label}" in s)
        } finally { ProxySelector.setDefault(old) }
    }
}
