package de.taymaerz.abyssal

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import de.taymaerz.abyssal.core.Faction
import de.taymaerz.abyssal.core.Game
import de.taymaerz.abyssal.core.Hero
import de.taymaerz.abyssal.core.HeroType
import de.taymaerz.abyssal.core.RoomType
import de.taymaerz.abyssal.core.SiegeGear
import de.taymaerz.abyssal.core.Tech
import de.taymaerz.abyssal.core.Tile
import de.taymaerz.abyssal.core.grandTrapOf
import de.taymaerz.abyssal.core.springGrand
import de.taymaerz.abyssal.core.TrapType
import de.taymaerz.abyssal.core.mountWallPart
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
class GrandShotTest {
    private class ShotHost(override val game: Game) : GameView.Host {
        override fun onFrame(dt: Float) {}
        override fun toast(msg: String) {}
        override fun viewportTop(): Float = 0f
        override fun viewportBottom(): Float = 1300f
        override fun highlightTiles(): List<Int> = emptyList()
    }

    /** Alle Großfallen im Menü-Rahmen, dazu jede Ablaufart mitten in der Bewegung. */
    @Test
    fun shots() {
        val ctx = RuntimeEnvironment.getApplication()
        Pal.init(ctx); Px.init(ctx)
        val dir = File("build/grand-shots").apply { mkdirs() }
        fun hall(f: Faction) = Game(5L).apply {
            chooseFaction(f); cards.clear(); techs += Tech.NEBELKUNDE
            for (y in 4..20) for (x in 2..18) { val i = idx(x, y); tiles[i] = Tile.FLOOR; room[i] = -1; building[i] = -1; trap[i] = -1; biome[i] = 0 }
            creatures.clear(); mapVersion++
        }
        fun shot(g: Game, n: String) {
            val v = GameView(ctx, ShotHost(g)).apply { fixedTime = 1f; paused = true }
            v.measure(View.MeasureSpec.makeMeasureSpec(1233, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(1300, View.MeasureSpec.EXACTLY))
            v.layout(0, 0, 1233, 1300)
            val b = Bitmap.createBitmap(1233, 1300, Bitmap.Config.ARGB_8888)
            v.draw(Canvas(b)); v.focus(10f, 11f); v.draw(Canvas(b))
            File(dir, n).outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        val all = hall(Faction.BUND)
        Faction.entries.forEachIndexed { k, f -> val i = all.idx(6 + (k % 5) * 2, 7 + (k / 5) * 2 - (if (k / 5 > 4) 0 else 0)); if (all.inside(i % all.W, i / all.W)) { all.trap[i] = grandTrapOf(f).ordinal; all.trapUses[i] = if (k == 0) -2 else if (k == 1) -1 else if (k == 2) 0 else 1 } }
        all.heroes += Hero(HeroType.KNAPPE, 8.5f, 8.6f)
        shot(all, "alle.png")
        for ((f, sec) in listOf(Faction.UNTOTE to 0.5f, Faction.ELFEN to 0.35f, Faction.SLAWEN to 0.5f, Faction.ASCHE to 1.2f, Faction.PFOTENREICH to 1.5f, Faction.BAYERN to 0.4f, Faction.IRLAND to 2.15f)) {
            val g = hall(f); val i = g.idx(10, 11); g.trap[i] = grandTrapOf(f).ordinal; g.trapUses[i] = 1
            for (n in 0..3) g.heroes += Hero(HeroType.entries[n], 11.3f + n * 0.6f, 11.2f + (n % 2) * 0.6f).also { it.hp = 900f; it.maxHp = 900f }
            org.junit.Assert.assertNull(g.springGrand(i))
            var t = 0f; while (t < sec) { g.update(0.05f, 0L); t += 0.05f }
            shot(g, "lauf_${f.name.lowercase()}.png")
        }
    }
}
