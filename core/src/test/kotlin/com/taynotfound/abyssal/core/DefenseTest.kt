package com.taynotfound.abyssal.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Jede Fraktion hat ein eigenes Verteidigungsbauwerk, und es tut, was es soll. */
class DefenseTest {
    private val now = 1_800_000_000_000L

    private fun run(g: Game, seconds: Float) {
        var t = 0f
        while (t < seconds) { g.update(0.1f, now); t += 0.1f }
    }

    private fun defense(f: Faction): BuildingType =
        BuildingType.entries.first { it.faction == f && it.defense != null }

    @Test
    fun everyFactionHasExactlyOneDefenseBuilding() {
        for (f in Faction.entries) {
            val mine = BuildingType.entries.filter { it.faction == f && it.defense != null }
            assertEquals(1, mine.size, "${f.name} braucht genau ein Verteidigungsbauwerk")
            assertTrue(mine.none { it.defense == null })
        }
    }

    @Test
    fun onlyTheOwnFactionMayBuildIt() {
        val g = Game(70)
        g.chooseFaction(Faction.BUND)
        g.basalt = 500f; g.gold = 500f
        g.tiles[g.idx(12, 3)] = Tile.FLOOR
        assertNotNull(g.placeBuilding(12, 3, defense(Faction.MENSCHEN)), "fremdes Bauwerk ist gesperrt")
        assertEquals(0, g.buildingCount(defense(Faction.MENSCHEN)))
        assertNull(g.placeBuilding(12, 3, defense(Faction.BUND)))
        assertEquals(1, g.buildingCount(defense(Faction.BUND)))
    }

    @Test
    fun aShieldWallProtectsNearbyCreatures() {
        val g = Game(71)
        g.chooseFaction(Faction.MENSCHEN)
        g.basalt = 500f; g.gold = 500f
        g.tiles[g.idx(12, 3)] = Tile.FLOOR
        val wall = defense(Faction.MENSCHEN)
        assertEquals(DefenseKind.SHIELD, wall.defense)
        assertEquals(1f, g.defenseShield(12.5f, 3.5f), 0.001f)
        assertNull(g.placeBuilding(12, 3, wall))
        assertEquals(0.7f, g.defenseShield(13.2f, 3.4f), 0.001f)
        assertEquals(1f, g.defenseShield(20.5f, 3.5f), 0.001f)
    }

    @Test
    fun thornsAndVolleysHurtHeroes() {
        val g = Game(72)
        g.chooseFaction(Faction.ASCHE)
        g.basalt = 500f; g.gold = 500f
        g.tiles[g.idx(12, 3)] = Tile.FLOOR
        assertNull(g.placeBuilding(12, 3, defense(Faction.ASCHE)))
        val h = Hero(HeroType.entries.first(), 12.5f, 3.5f)
        g.heroes += h
        val before = h.hp
        run(g, 2f)
        assertTrue(h.hp < before, "Dornen sollten den Helden verletzen")

        val v = Game(73)
        v.chooseFaction(Faction.ELFEN)
        v.basalt = 500f; v.gold = 500f
        v.tiles[v.idx(12, 3)] = Tile.FLOOR
        assertNull(v.placeBuilding(12, 3, defense(Faction.ELFEN)))
        val h2 = Hero(HeroType.entries.first(), 14.5f, 3.5f)
        v.heroes += h2
        val hp2 = h2.hp
        run(v, 2f)
        assertTrue(h2.hp < hp2, "Geschosse sollten den Helden treffen")
    }

    @Test
    fun aHealingBuildingMendsCreatures() {
        val g = Game(74)
        g.chooseFaction(Faction.BUND)
        g.basalt = 500f; g.gold = 500f
        g.tiles[g.idx(12, 3)] = Tile.FLOOR
        assertNull(g.placeBuilding(12, 3, defense(Faction.BUND)))
        val c = g.creatures.first()
        c.x = 12.5f; c.y = 4.0f
        c.hp = c.maxHp / 2f
        run(g, 2f)
        assertTrue(c.hp > c.maxHp / 2f, "der Segen sollte die Kreatur heilen")
    }
}
