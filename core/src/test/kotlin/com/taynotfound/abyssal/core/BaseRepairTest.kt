package com.taynotfound.abyssal.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Die Basis-Integrität muss sich wieder aufbauen lassen – sonst ist jedes Spiel verloren. */
class BaseRepairTest {
    private val now = 1_800_000_000_000L

    private fun game(seed: Long): Game {
        val g = Game(seed)
        g.chooseFaction(Faction.BUND)
        g.basalt = 900f; g.gold = 900f
        for (y in 3..7) g.tiles[g.idx(12, y)] = Tile.FLOOR
        return g
    }

    @Test
    fun rebuildingOnDestroyedGroundRestoresIntegrity() {
        val g = game(100)
        val i = g.idx(12, 3)
        assertNull(g.placeBuilding(12, 3, BuildingType.WACHTURM))
        g.damageStructure(i, 500f, null)
        assertEquals(Balance.BASE_INTEGRITY - Balance.BASE_DAMAGE_BUILDING, g.baseIntegrity, 0.01f)
        assertTrue(g.structureLost[i])
        // Auf demselben Feld neu bauen bessert die Basis aus
        assertNull(g.placeBuilding(12, 3, BuildingType.MAHNMAL))
        assertEquals(Balance.BASE_INTEGRITY, g.baseIntegrity, 0.01f)
        assertTrue(!g.structureLost[i])
    }

    @Test
    fun rebuildingElsewhereDoesNotRepair() {
        val g = game(101)
        assertNull(g.placeBuilding(12, 3, BuildingType.WACHTURM))
        g.damageStructure(g.idx(12, 3), 500f, null)
        val damaged = g.baseIntegrity
        // Ein neues Bauwerk auf unversehrtem Grund repariert nichts
        assertNull(g.placeBuilding(12, 4, BuildingType.MAHNMAL))
        assertEquals(damaged, g.baseIntegrity, 0.01f)
    }

    @Test
    fun aDestroyedRoomTileIsRepairedByPaintingItAgain() {
        val g = game(102)
        val i = g.idx(12, 4)
        assertNull(g.paintRoom(12, 4, RoomType.FARM))
        g.room[i] = RoomType.FARM.ordinal
        g.structureHp[i] = Balance.STRUCTURE_HP_ROOM
        g.damageStructure(i, 500f, null)
        assertEquals(Balance.BASE_INTEGRITY - Balance.BASE_DAMAGE_ROOM, g.baseIntegrity, 0.01f)
        assertNull(g.paintRoom(12, 4, RoomType.FARM))
        assertEquals(Balance.BASE_INTEGRITY, g.baseIntegrity, 0.01f)
    }

    @Test
    fun everyDaySlowlyRebuildsTheBase() {
        val g = game(103)
        g.baseIntegrity = 50f
        g.newDay()
        assertEquals(50f + Balance.BASE_REPAIR_PER_DAY, g.baseIntegrity, 0.01f)
        // Mehrere Tage heilen weiter, aber nie über den vollen Wert
        repeat(10) { g.newDay() }
        assertEquals(Balance.BASE_INTEGRITY, g.baseIntegrity, 0.01f)
    }

    @Test
    fun integrityNeverExceedsTheMaximum() {
        val g = game(104)
        val i = g.idx(12, 3)
        assertNull(g.placeBuilding(12, 3, BuildingType.WACHTURM))
        g.damageStructure(i, 500f, null)
        g.baseIntegrity = Balance.BASE_INTEGRITY - 1f
        assertNull(g.placeBuilding(12, 3, BuildingType.MAHNMAL))
        assertEquals(Balance.BASE_INTEGRITY, g.baseIntegrity, 0.01f)
    }
}
