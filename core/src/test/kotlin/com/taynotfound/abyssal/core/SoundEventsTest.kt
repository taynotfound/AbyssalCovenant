package com.taynotfound.abyssal.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Jede Aktion zählt ein Ereignis, damit die App genau einmal einen Klang dazu spielt. */
class SoundEventsTest {
    private fun game(seed: Long): Game {
        val g = Game(seed)
        g.chooseFaction(Faction.BUND)
        g.basalt = 900f; g.gold = 900f
        g.techs += Tech.FALLENBAU
        for (y in 3..7) g.tiles[g.idx(12, y)] = Tile.FLOOR
        for (y in 10..12) for (x in 10..12) {
            g.tiles[g.idx(x, y)] = Tile.FLOOR
            assertNull(g.paintRoom(x, y, RoomType.WERKSTATT))
        }
        return g
    }

    @Test
    fun buildingARoomOrATrapTicksItsOwnEvent() {
        val g = game(500)
        val builds = g.buildEvents
        assertNull(g.placeBuilding(12, 4, BuildingType.WACHTURM))
        assertEquals(builds + 1, g.buildEvents)

        val rooms = g.roomEvents
        assertNull(g.paintRoom(12, 5, RoomType.FARM))
        assertEquals(rooms + 1, g.roomEvents)

        val traps = g.trapEvents
        assertNull(g.placeTrap(12, 6, TrapType.SPIESS))
        assertEquals(traps + 1, g.trapEvents)
    }

    @Test
    fun hatchingAFusionAndHeraldRisingTick() {
        val g = game(501)
        val hatches = g.hatchEvents
        g.spawnCreature(Body.ROTZAHN)
        assertEquals(hatches + 1, g.hatchEvents)

        val herald = g.heraldEvents
        val levels = g.levelEvents
        g.gainXp(g.champion!!, 100_000f)
        assertEquals(levels + 1, g.levelEvents)
        assertEquals(herald + 1, g.heraldEvents)
        assertTrue(g.herald.level >= 1)
    }

    @Test
    fun destroyedStructuresAndRepairsTick() {
        val g = game(502)
        assertNull(g.placeBuilding(12, 4, BuildingType.WACHTURM))
        val hits = g.baseHitEvents
        g.damageStructure(g.idx(12, 4), 999f, null)
        assertEquals(hits + 1, g.baseHitEvents)
        assertTrue(g.structureLost[g.idx(12, 4)])

        // Reparatur an einem beschädigten Bauwerk
        assertNull(g.placeBuilding(12, 5, BuildingType.MAHNMAL))
        g.damageStructure(g.idx(12, 5), 60f, null)
        val repairs = g.repairEvents
        assertTrue(g.repairAt(g.idx(12, 5)))
        assertEquals(repairs + 1, g.repairEvents)
    }

    @Test
    fun aNewDayAndAWaveHaveTheirOwnSound() {
        val g = game(503)
        val days = g.dayEvents
        g.newDay()
        assertEquals(days + 1, g.dayEvents)

        val calls = g.waveCallEvents
        g.startWave()
        assertEquals(calls + 1, g.waveCallEvents)
    }
}
