package de.taymaerz.abyssal.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Wichtel bessern beschädigte Bauten aus – nur mit Werkstatt, Basalt und solange sie stehen. */
class RepairTest {
    private fun game(seed: Long, workshop: Boolean = true): Game {
        val g = Game(seed)
        g.biome.fill(0) // gewöhnlicher Fels: keine Biom-Einflüsse auf die Haltbarkeit
        g.chooseFaction(Faction.BUND)
        g.basalt = 900f; g.gold = 900f
        for (y in 3..7) g.tiles[g.idx(12, y)] = Tile.FLOOR
        if (workshop) {
            for (y in 10..12) for (x in 10..12) {
                g.tiles[g.idx(x, y)] = Tile.FLOOR
                assertNull(g.paintRoom(x, y, RoomType.WERKSTATT))
            }
            assertTrue(g.roomWorks(RoomType.WERKSTATT))
        }
        return g
    }

    @Test
    fun impsRepairADamagedBuildingForBasalt() {
        val g = game(200)
        val i = g.idx(12, 4)
        assertNull(g.placeBuilding(12, 4, BuildingType.WACHTURM))
        g.damageStructure(i, 40f, null)
        assertEquals(Balance.STRUCTURE_HP_BUILDING - 40f, g.structureHp[i], 0.01f)
        assertTrue(g.repairable(i))
        val basaltBefore = g.basalt
        assertTrue(g.repairAt(i))
        assertEquals(Balance.STRUCTURE_HP_BUILDING, g.structureHp[i], 0.01f)
        assertEquals(basaltBefore - Balance.REPAIR_COST, g.basalt, 0.01f)
    }

    @Test
    fun aDestroyedBuildingHasToBeRebuiltNotRepaired() {
        val g = game(201)
        val i = g.idx(12, 4)
        assertNull(g.placeBuilding(12, 4, BuildingType.WACHTURM))
        g.damageStructure(i, 999f, null)
        assertEquals(-1, g.building[i])
        assertFalse(g.repairable(i))
        assertFalse(g.repairAt(i))
    }

    @Test
    fun withoutWorkshopNothingIsRepaired() {
        val g = game(202, workshop = false)
        val i = g.idx(12, 4)
        assertNull(g.placeBuilding(12, 4, BuildingType.WACHTURM))
        g.damageStructure(i, 40f, null)
        val basaltBefore = g.basalt
        assertFalse(g.repairAt(i))
        assertEquals(basaltBefore, g.basalt, 0.01f)
        assertEquals(Balance.STRUCTURE_HP_BUILDING - 40f, g.structureHp[i], 0.01f)
    }

    @Test
    fun repairNeedsBasalt() {
        val g = game(203)
        val i = g.idx(12, 4)
        assertNull(g.placeBuilding(12, 4, BuildingType.WACHTURM))
        g.damageStructure(i, 40f, null)
        g.basalt = Balance.REPAIR_COST - 1f
        assertFalse(g.repairAt(i))
    }

    @Test
    fun anUndamagedBuildingNeedsNoRepair() {
        val g = game(204)
        val i = g.idx(12, 4)
        assertNull(g.placeBuilding(12, 4, BuildingType.WACHTURM))
        assertFalse(g.repairable(i))
        assertFalse(g.repairAt(i))
    }

    @Test
    fun brokenTrapsAreStillRepaired() {
        val g = game(205)
        val t = g.idx(12, 6)
        g.trap[t] = TrapType.SPIESS.ordinal
        g.trapUses[t] = 0
        assertTrue(g.repairable(t))
        assertTrue(g.repairAt(t))
        assertEquals(TrapType.SPIESS.uses, g.trapUses[t])
    }
}
