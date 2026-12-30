package de.taymaerz.abyssal

import android.graphics.Bitmap
import android.graphics.Canvas
import de.taymaerz.abyssal.core.Faction
import de.taymaerz.abyssal.core.Game
import de.taymaerz.abyssal.core.Lang
import de.taymaerz.abyssal.core.Tile
import de.taymaerz.abyssal.core.Wonder
import de.taymaerz.abyssal.core.WonderKind
import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WonderShotTest {
    @Test
    fun allEightOnTheMapAndInTheMenu() {
        val a = org.robolectric.Robolectric.buildActivity(MainActivity::class.java).setup().get()
        val g = Game(5).also { it.chooseFaction(Faction.BUND) }; g.cards.clear(); a.game = g
        val dir = File("build/wonder-shots").apply { mkdirs() }
        for (y in 10..22) for (x in 4..20) { val i = g.idx(x, y); g.tiles[i] = Tile.FLOOR; g.room[i] = -1; g.building[i] = -1; g.trap[i] = -1 }
        for ((n, k) in WonderKind.entries.withIndex()) { assertTrue(Sprites.has("w_" + k.name.lowercase())); g.wonders += Wonder(k, 6 + n % 4 * 3, 13 + n / 4 * 4, 9) }
        g.creatures.clear(); g.spawnCreature(de.taymaerz.abyssal.core.Body.ROTZAHN).also { it.x = 6.5f; it.y = 14.6f }
        g.heroes += de.taymaerz.abyssal.core.Hero(de.taymaerz.abyssal.core.HeroType.PALADIN, 12.5f, 14.6f); g.update(0.1f, 1L)
        val b = Bitmap.createBitmap(1233, 1000, Bitmap.Config.ARGB_8888)
        a.gameView.let { v -> v.paused = true; v.fixedTime = 1f; v.layout(0, 0, 1233, 1000); v.focus(11.5f, 15.5f); v.draw(Canvas(b)); v.focus(11.5f, 15.5f); v.draw(Canvas(b)) }
        File(dir, "karte.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
        Lang.english = false; g.wonders[7].let { w -> g.creatures[0].x = w.cx; g.creatures[0].y = w.cy + 0.5f; g.update(0.1f, 2L); a.screens.wonder(w) }
        org.robolectric.shadows.ShadowLooper.idleMainLooper(700, java.util.concurrent.TimeUnit.MILLISECONDS)
        val r = a.window.decorView; val m = Bitmap.createBitmap(r.width, r.height, Bitmap.Config.ARGB_8888); r.draw(Canvas(m))
        File(dir, "menue.png").outputStream().use { m.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
