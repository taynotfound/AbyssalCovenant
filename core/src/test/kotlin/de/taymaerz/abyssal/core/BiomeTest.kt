package de.taymaerz.abyssal.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BiomeTest {
    @Test
    fun biomesAreSeededVariedAndSpareTheHeart() {
        val a = Game(5); val b = Game(5)
        assertTrue(a.biome.contentEquals(b.biome))
        val seen = mutableSetOf<Biome>()
        for (seed in 1L..20L) {
            val g = Game(seed)
            seen += g.biome.map { Biome.entries[it.toInt()] }
            for (y in Game.HEART_Y - 3..Game.HEART_Y + 1) for (x in Game.HEART_X - 3..Game.HEART_X + 3)
                assertEquals(Biome.FELS, g.biomeAt(g.idx(x, y)), "seed=$seed $x,$y")
            // Wasser nur im Höhlensee, der Weg vom Tor zum Herzstein bleibt frei.
            for (i in g.tiles.indices) if (g.tiles[i] == Tile.WASSER) assertEquals(Biome.SEE, g.biomeAt(i))
            assertTrue(MapTest.reaches(g, g.gateX, 0, Game.HEART_X, Game.HEART_Y))
        }
        assertEquals(Biome.entries.toSet(), seen)
    }

    @Test
    fun bordersBlendNaturally() {
        // Am Übergang zweier Biome wechseln sie sich feldweise ab, statt hart zu kippen.
        var mixed = 0
        for (seed in 1L..10L) {
            val g = Game(seed)
            for (y in 1 until Game.H - 1) for (x in 2 until Game.TW - 2) {
                val l = g.biome[g.idx(x - 1, y)]; val m = g.biome[g.idx(x, y)]; val r = g.biome[g.idx(x + 1, y)]
                if (l == r && m != l) mixed++
            }
        }
        assertTrue(mixed > 20, "zu wenig Saum: $mixed")
    }

    @Test
    fun waterIsNeitherWalkableNorDiggable() {
        val g = Game(1)
        g.tiles[g.idx(5, 5)] = Tile.WASSER
        assertTrue(!g.walkable(5, 5))
        g.setDigMark(5, 5, true)
        assertTrue(!g.digMark[g.idx(5, 5)])
    }

    @Test
    fun biomesChangeFightingBuildingAndFood() {
        assertTrue(Biome.HOELLE.damage(DamageType.FEUER) > Biome.FELS.damage(DamageType.FEUER))
        assertTrue(Biome.SEE.damage(DamageType.FEUER) < 1f)
        assertTrue(Biome.KERN.damage(DamageType.HIEB) < 1f)
        assertTrue(Biome.TUEMPEL.walk < Biome.EIS.walk)
        assertTrue(Biome.KERN.dig > Biome.SANDSTEIN.dig)
        assertEquals(1.4f * 1.5f, Biome.MOOS.roomYield(RoomType.FARM), 0.001f)
        assertEquals(1f, Biome.MOOS.roomYield(RoomType.SCHATZ), 0.001f)

        // Bauen: Sandstein ist billiger.
        val g = Game(2)
        g.chooseFaction(Faction.BUND)
        g.basalt = 100f; g.gold = 100f
        val i = g.idx(Game.HEART_X - 2, Game.HEART_Y - 3)
        g.biome[i] = Biome.SANDSTEIN.ordinal.toByte()
        val before = g.basalt
        assertNull(g.paintRoom(i % g.W, i / g.W, RoomType.FARM))
        assertEquals(RoomType.FARM.basaltPerTile * 0.8f, before - g.basalt, 0.001f)

        // Nahrung: Pilzfarm auf Moos trägt mehr als auf Fels.
        val farm = Game(2); farm.chooseFaction(Faction.BUND); farm.basalt = 500f
        for (y in 33..36) for (x in 10..11) farm.paintRoom(x, y, RoomType.FARM)
        val plain = farm.foodRate()
        for (y in 33..36) for (x in 10..11) farm.biome[farm.idx(x, y)] = Biome.MOOS.ordinal.toByte()
        assertEquals(plain * 2.1f, farm.foodRate(), 0.001f)
    }

    @Test
    fun walkingAndDiggingFollowTheBiome() {
        fun dug(b: Biome): Int {
            val g = Game(8)
            g.chooseFaction(Faction.BUND)
            g.biome.fill(b.ordinal.toByte())
            val targets = (0 until g.W * Game.H).filter { g.tiles[it] == Tile.ROCK }.filter { i ->
                listOf(i - 1, i + 1, i - g.W, i + g.W).any { it in g.tiles.indices && g.walkable(it) }
            }.sortedBy { kotlin.math.abs(it % g.W - Game.HEART_X) + kotlin.math.abs(it / g.W - Game.HEART_Y) }.take(30)
            targets.forEach { g.setDigMark(it % g.W, it / g.W, true) }
            repeat(300) { g.update(0.1f, 0L) }
            return targets.count { g.tiles[it] == Tile.FLOOR }
        }
        val soft = dug(Biome.SANDSTEIN); val hard = dug(Biome.KERN)
        assertTrue(soft > hard, "Sandstein $soft, Kern $hard")
    }

    @Test
    fun biomesSurviveSaving() {
        val g = Game(9)
        val (l, _) = SaveGame.load(SaveGame.save(g, 0L))
        assertTrue(g.biome.contentEquals(l.biome))
        assertEquals(g.tiles.toList(), l.tiles.toList())
    }
}
