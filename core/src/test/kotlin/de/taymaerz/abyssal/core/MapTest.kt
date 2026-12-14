package de.taymaerz.abyssal.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class MapTest {
    companion object {
        /** Ob man vom Feld (sx, sy) zu Fuß nach (tx, ty) kommt. */
        fun reaches(g: Game, sx: Int, sy: Int, tx: Int, ty: Int): Boolean {
            val seen = BooleanArray(g.W * Game.H)
            val queue = ArrayDeque(listOf(sx to sy)); seen[g.idx(sx, sy)] = true
            while (queue.isNotEmpty()) {
                val (x, y) = queue.removeFirst()
                if (x == tx && y == ty) return true
                for ((nx, ny) in listOf(x + 1 to y, x - 1 to y, x to y + 1, x to y - 1)) {
                    if (nx !in 0 until g.W || ny !in 0 until Game.H || seen[g.idx(nx, ny)]) continue
                    val t = g.tiles[g.idx(nx, ny)]
                    if (t == Tile.FLOOR || t == Tile.GATE || t == Tile.HEART) { seen[g.idx(nx, ny)] = true; queue += nx to ny }
                }
            }
            return false
        }

        private fun layout(g: Game) = (0 until Game.TW * Game.H).joinToString("") { g.tiles[it].ordinal.toString() }
    }

    @Test
    fun sameSeedSameMap() {
        val a = Game(42); val b = Game(42)
        assertEquals(a.gateX, b.gateX)
        assertEquals(layout(a), layout(b))
    }

    @Test
    fun gateAndPathChangeBetweenGames() {
        val gates = (1L..40L).map { Game(it).gateX }.toSet()
        assertTrue(gates.size >= 6, "Tor wandert kaum: $gates")
        assertNotEquals(layout(Game(1)), layout(Game(2)))
    }

    @Test
    fun gateAlwaysReachesTheHeart() {
        for (seed in 1L..200L) {
            val g = Game(seed)
            assertEquals(Tile.GATE, g.tiles[g.idx(g.gateX, 0)], "seed=$seed")
            assertTrue(g.gateX in 2 until Game.TW - 2, "seed=$seed")
            assertTrue(reaches(g, g.gateX, 0, Game.HEART_X, Game.HEART_Y), "seed=$seed")
        }
    }

    @Test
    fun gateSurvivesSaveAndLoad() {
        val g = Game(7)
        val (l, _) = SaveGame.load(SaveGame.save(g, 0L))
        assertEquals(g.gateX, l.gateX)
        assertEquals(g.layoutSeed, l.layoutSeed)
    }
}
