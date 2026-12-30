package de.taymaerz.abyssal

import android.graphics.Bitmap
import android.graphics.Canvas
import de.taymaerz.abyssal.core.Faction
import de.taymaerz.abyssal.core.Game
import de.taymaerz.abyssal.core.Tile
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ToneShotTest {
    /** Augen im Fels: Sie kommen vor, und wo jemand steht, sind sie weg. */
    @Test
    fun watchersVanishWhenSomeoneComesNear() {
        val ctx = RuntimeEnvironment.getApplication(); Pal.init(ctx); Px.init(ctx)
        val dir = File("build/tone-shots").apply { mkdirs() }; val r = Renderer()
        for (f in listOf(Faction.PFUETZLINGE, Faction.ORKS, Faction.LOVECRAFT, Faction.MAERCHEN, Faction.LIEBESWESEN)) {
            val g = Game(5L); g.chooseFaction(f); g.creatures.clear(); g.heroes.clear()
            for (y in 2..21) for (x in 2..15) g.tiles[g.idx(x, y)] = if (y % 3 == 0) Tile.FLOOR else Tile.ROCK
            val b = Bitmap.createBitmap(16 * 64, 22 * 64, Bitmap.Config.ARGB_8888); val c = Canvas(b); c.drawColor(0xFF2B1E19.toInt()); c.scale(64f, 64f)
            val n = (0..40).sumOf { k -> r.drawWatchers(c, g, k * 3f, 2, 2, 15, 21) }
            assertTrue("$f: $n", n in 5..600)
            for (y in 3..21 step 3) for (x in 2..15 step 3) g.spawnCreature(de.taymaerz.abyssal.core.rosterOf(f)[0]).also { it.x = x + 0.5f; it.y = y + 0.5f }
            assertEquals(0, (0..40).sumOf { k -> r.drawWatchers(c, g, k * 3f, 2, 2, 15, 21) })
            File(dir, "$f.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }
}
