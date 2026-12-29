package de.taymaerz.abyssal

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import de.taymaerz.abyssal.core.BuildingType
import de.taymaerz.abyssal.core.Body
import de.taymaerz.abyssal.core.Faction
import de.taymaerz.abyssal.core.Game
import de.taymaerz.abyssal.core.Hero
import de.taymaerz.abyssal.core.HeroType
import de.taymaerz.abyssal.core.SiegeGear
import de.taymaerz.abyssal.core.Tech
import de.taymaerz.abyssal.core.Tile
import de.taymaerz.abyssal.core.WallPart
import de.taymaerz.abyssal.core.mountWallPart
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Mauern mit Besatzung und Anbauten, dazu Leiter, Ramme und Turm – ein Bild je Baustil. Ausgabe: `app/build/wall-shots`. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WallShotTest {
    private class ShotHost(override val game: Game) : GameView.Host {
        override fun onFrame(dt: Float) {}
        override fun toast(msg: String) {}
        override fun viewportTop(): Float = 0f
        override fun viewportBottom(): Float = 1300f
        override fun highlightTiles(): List<Int> = emptyList()
    }

    @Test
    fun oneShotPerStyle() {
        val ctx = RuntimeEnvironment.getApplication()
        Pal.init(ctx); Px.init(ctx)
        val dir = File("build/wall-shots").apply { mkdirs() }
        for (f in listOf(Faction.ORKS, Faction.MENSCHEN, Faction.UNTOTE, Faction.DRACHEN, Faction.BUND, Faction.GNOME)) {
            val g = Game(5L); g.chooseFaction(f)
            g.techs += listOf(Tech.MAUERWERK, Tech.PFAHLBAU, Tech.GESCHUETZBAU, Tech.WURFMASCHINEN, Tech.PECHSIEDEREI)
            g.basalt = 5000f; g.gold = 1500f
            for (y in 4..20) for (x in 5..15) { val i = g.idx(x, y); g.tiles[i] = Tile.FLOOR; g.room[i] = -1; g.building[i] = -1; g.trap[i] = -1 }
            for (x in 5..15) { g.gold = 1500f; g.placeBuilding(x, 11, BuildingType.QUADERMAUER) }
            WallPart.entries.forEachIndexed { k, p -> g.gold = 1500f; g.mountWallPart(g.idx(7 + k, 11), p) }
            g.creatures.clear()
            repeat(8) { k -> g.spawnCreature(if (k % 2 == 0) Body.MOOSSPAEHER else Body.ROTZAHN).also { it.x = 7f + k; it.y = 13f } }
            fun foe(gear: SiegeGear?, t: HeroType, x: Float, y: Float) = Hero(t, x, y).also { it.gear = gear; it.siegeStyle = f; it.stun = 99f; g.heroes += it }
            foe(null, HeroType.SCHILDRITTER, 8.5f, 8.5f)
            foe(SiegeGear.LEITER, HeroType.KNAPPE, 7.5f, 9f)
            foe(SiegeGear.RAMME, HeroType.SCHILDRITTER, 9.8f, 9.4f)
            foe(SiegeGear.TURM, HeroType.SCHILDRITTER, 12.5f, 9.4f)
            repeat(60) { g.update(0.1f, it * 100L); g.heroes.forEach { h -> h.hp = h.maxHp; h.stun = 99f } }
            assertTrue(g.creatures.any { it.posted })
            val v = GameView(ctx, ShotHost(g)).apply { fixedTime = 1f; paused = true }
            v.measure(View.MeasureSpec.makeMeasureSpec(1233, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(1300, View.MeasureSpec.EXACTLY))
            v.layout(0, 0, 1233, 1300)
            val b = Bitmap.createBitmap(1233, 1300, Bitmap.Config.ARGB_8888)
            v.draw(Canvas(b)) // erst das zweite Bild steht, wo es soll
            v.focus(10.5f, 10.5f)
            v.draw(Canvas(b))
            File(dir, "${f.wallStyleName}.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }
    private val Faction.wallStyleName get() = name.lowercase()
}
