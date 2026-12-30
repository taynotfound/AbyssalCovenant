package de.taymaerz.abyssal

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import de.taymaerz.abyssal.core.Body
import de.taymaerz.abyssal.core.BuildingType
import de.taymaerz.abyssal.core.Faction
import de.taymaerz.abyssal.core.Game
import de.taymaerz.abyssal.core.Hero
import de.taymaerz.abyssal.core.HeroType
import de.taymaerz.abyssal.core.RoomType
import de.taymaerz.abyssal.core.ShipType
import de.taymaerz.abyssal.core.SiegeGear
import de.taymaerz.abyssal.core.Tech
import de.taymaerz.abyssal.core.Tile
import de.taymaerz.abyssal.core.TrapType
import de.taymaerz.abyssal.core.WallPart
import de.taymaerz.abyssal.core.buildShip
import de.taymaerz.abyssal.core.markNiche
import de.taymaerz.abyssal.core.mountWallPart
import de.taymaerz.abyssal.core.orderFill
import de.taymaerz.abyssal.core.wallPart
import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TerrainShotTest {
    private class ShotHost(override val game: Game) : GameView.Host {
        override fun onFrame(dt: Float) {}
        override fun toast(msg: String) {}
        override fun viewportTop(): Float = 0f
        override fun viewportBottom(): Float = 1300f
        override fun highlightTiles(): List<Int> = emptyList()
    }

    /** Nischen, Wasserfallen, Garten, Gräben und Kähne auf einem Bild. */
    private fun scene(): Game {
        val g = Game(5L); g.chooseFaction(Faction.BUND); g.cards.clear()
        g.techs += listOf(Tech.FALLENBAU, Tech.NEBELKUNDE, Tech.PFAHLBAU, Tech.PECHSIEDEREI, Tech.GRABENBAU)
        fun rich() { g.gold = 250f; g.basalt = 250f }
        for (y in 4..20) for (x in 4..16) { val i = g.idx(x, y); g.tiles[i] = Tile.FLOOR; g.room[i] = -1; g.building[i] = -1; g.trap[i] = -1; g.biome[i] = 0 }
        for (y in 1..3) for (x in 5..7) g.room[g.idx(x, y)] = RoomType.WERKSTATT.ordinal
        for (y in 1..3) for (x in 5..7) g.tiles[g.idx(x, y)] = Tile.FLOOR
        for (x in 4..16) for (y in 6..7) g.tiles[g.idx(x, y)] = Tile.ROCK
        listOf(WallPart.STACHELN, WallPart.PECHNASE, WallPart.FALLBEIL, WallPart.PFEILSCHLITZ).forEachIndexed { k, p -> rich(); val i = g.idx(6 + k * 2, 7); g.tiles[i] = Tile.NISCHE; g.mountWallPart(i, p) }
        g.tiles[g.idx(14, 7)] = Tile.NISCHE; g.markNiche(5, 7, true)
        for (x in 5..12) { rich(); g.placeBuilding(x, 10, if (x < 9) BuildingType.WASSERGRABEN else BuildingType.BURGGRABEN) }
        for (x in 5..6) { rich(); g.mountWallPart(g.idx(x, 10), WallPart.PFLOECKE) }
        rich(); g.mountWallPart(g.idx(9, 10), WallPart.PFLOECKE); g.mountWallPart(g.idx(11, 10), WallPart.KROKODIL)
        g.structureHp[g.idx(8, 10)] *= 0.35f; g.orderFill(g.idx(8, 10))
        for (y in 12..15) for (x in 9..14) g.tiles[g.idx(x, y)] = Tile.WASSER
        for (y in 12..14) for (x in 5..7) g.room[g.idx(x, y)] = RoomType.HEILGARTEN.ordinal
        g.mapVersion++
        listOf(TrapType.KRAKENARM, TrapType.ZITTERAAL, TrapType.STRUDEL).forEachIndexed { k, t -> rich(); org.junit.Assert.assertNull(g.placeTrap(10 + k * 2 - (if (k == 2) 1 else 0), 12, t)) }
        rich(); org.junit.Assert.assertNull(g.placeBuilding(8, 15, BuildingType.WERFT)); g.buildShip(ShipType.FAEHRE)
        g.creatures.clear()
        g.spawnCreature(Body.ROTZAHN).also { it.x = 10.5f; it.y = 14.5f }
        g.spawnCreature(Body.MOOSSPAEHER).also { it.x = 12.2f; it.y = 14.2f }
        g.heroes += Hero(HeroType.KNAPPE, 10.5f, 8.6f)
        return g
    }

    private fun save(b: Bitmap, n: String) = File("build/terrain-shots").apply { mkdirs() }.let { d -> File(d, n).outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) } }

    @Test
    fun mapView() {
        val ctx = RuntimeEnvironment.getApplication()
        Pal.init(ctx); Px.init(ctx)
        val g = scene()
        val v = GameView(ctx, ShotHost(g)).apply { fixedTime = 1f; paused = true }
        v.measure(View.MeasureSpec.makeMeasureSpec(1233, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(1300, View.MeasureSpec.EXACTLY))
        v.layout(0, 0, 1233, 1300)
        val b = Bitmap.createBitmap(1233, 1300, Bitmap.Config.ARGB_8888)
        v.draw(Canvas(b)); v.focus(10f, 11f); v.draw(Canvas(b))
        save(b, "karte.png")
    }

    private fun find(v: View, t: String): View? {
        if (v is TextView && v.text.toString().contains(t)) return v
        if (v is ViewGroup) for (i in 0 until v.childCount) find(v.getChildAt(i), t)?.let { return it }
        return null
    }

    @Test
    fun menus() {
        val a = org.robolectric.Robolectric.buildActivity(MainActivity::class.java).setup().get()
        de.taymaerz.abyssal.core.Lang.english = false
        val g = scene().apply { heroes.clear(); if (champion == null) spawnChampion(); gold = 250f; basalt = 250f }
        a.game = g; a.enterGame()
        org.robolectric.shadows.ShadowLooper.idleMainLooper()
        a.gameView.paused = true
        val root = a.window.decorView
        fun shot(n: String) { org.robolectric.shadows.ShadowLooper.idleMainLooper(); val b = Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888); root.draw(Canvas(b)); save(b, n) }
        a.screens.engine(g.idx(14, 7)); shot("nische.png")
        var v: View? = find(root, "Fallbeil")
        while (v != null && !v.performClick()) v = v.parent as? View
        org.junit.Assert.assertEquals(WallPart.FALLBEIL, g.wallPart(g.idx(14, 7)))
        a.screens.engine(g.idx(9, 10)); shot("graben.png")
        a.screens.works(BuildingType.WERFT); shot("werft.png")
        a.screens.build(0); shot("bau.png")
    }
}
