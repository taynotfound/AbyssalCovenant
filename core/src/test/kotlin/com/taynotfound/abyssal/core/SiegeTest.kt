package com.taynotfound.abyssal.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Helden zerschlagen Bauten in wenigen Treffern – die Belagerung soll spürbar sein, nicht kosmetisch. */
class SiegeTest {
    private fun game(seed: Long): Game {
        val g = Game(seed)
        g.chooseFaction(Faction.BUND)
        g.basalt = 900f; g.gold = 900f
        for (y in 3..7) g.tiles[g.idx(12, y)] = Tile.FLOOR
        return g
    }

    @Test
    fun oneHitTakesASubstantialChunkOfAWall() {
        val g = game(400)
        val i = g.idx(12, 4)
        assertNull(g.placeBuilding(12, 4, BuildingType.WACHTURM))
        val dmg = g.siegeDamage(i, Hero(HeroType.KNAPPE, 0f, 0f))
        assertTrue(dmg >= Balance.STRUCTURE_HP_BUILDING * 0.08f, "Treffer war nur $dmg von ${Balance.STRUCTURE_HP_BUILDING}")
        g.damageStructure(i, dmg, null)
        assertTrue(g.structureHp[i] <= Balance.STRUCTURE_HP_BUILDING * 0.95f)
    }

    @Test
    fun aPaladinBreaksAWallInAFewHits() {
        val g = game(401)
        val i = g.idx(12, 4)
        assertNull(g.placeBuilding(12, 4, BuildingType.WACHTURM))
        val paladin = Hero(HeroType.PALADIN, 0f, 0f)
        var hits = 0
        while (g.building[i] >= 0 && hits < 20) {
            g.damageStructure(i, g.siegeDamage(i, paladin), paladin)
            hits++
        }
        assertEquals(-1, g.building[i])
        assertTrue(hits <= 6, "Paladin brauchte $hits Treffer für eine Mauer")
        assertEquals(Balance.BASE_INTEGRITY - Balance.BASE_DAMAGE_BUILDING, g.baseIntegrity, 0.01f)
        assertTrue(g.structureLost[i])
    }

    @Test
    fun laterWavesHitHarder() {
        val g = game(402)
        g.waveIndex = 0
        val early = g.siegeHitFraction()
        g.waveIndex = Waves.list.size - 1
        val late = g.siegeHitFraction()
        assertTrue(late > early)
        // Aber nie mehr als der Deckel
        g.waveIndex = 99
        assertEquals(Balance.SIEGE_HIT_MAX, g.siegeHitFraction(), 0.0001f)
    }

    @Test
    fun strongerHeroesBreakFaster() {
        val g = game(403)
        val i = g.idx(12, 4)
        assertNull(g.placeBuilding(12, 4, BuildingType.WACHTURM))
        val squire = g.siegeDamage(i, Hero(HeroType.KNAPPE, 0f, 0f))
        val paladin = g.siegeDamage(i, Hero(HeroType.PALADIN, 0f, 0f))
        assertTrue(paladin > squire)
    }

    @Test
    fun aDamagedWallCanBeRepairedBetweenWaves() {
        val g = game(404)
        val i = g.idx(12, 4)
        assertNull(g.placeBuilding(12, 4, BuildingType.WACHTURM))
        g.damageStructure(i, g.siegeDamage(i, Hero(HeroType.PALADIN, 0f, 0f)), null)
        assertTrue(g.structureHp[i] < Balance.STRUCTURE_HP_BUILDING)
        // Werkstatt + Basalt: der Schaden ist wieder weg
        for (y in 10..12) for (x in 10..12) { g.tiles[g.idx(x, y)] = Tile.FLOOR; assertNull(g.paintRoom(x, y, RoomType.WERKSTATT)) }
        assertTrue(g.repairAt(i))
        assertEquals(Balance.STRUCTURE_HP_BUILDING, g.structureHp[i], 0.01f)
    }

    @Test
    fun roomsBreakJustAsFastAsWalls() {
        val g = game(405)
        val i = g.idx(12, 5)
        assertNull(g.paintRoom(12, 5, RoomType.FARM))
        val paladin = Hero(HeroType.PALADIN, 0f, 0f)
        var hits = 0
        while (g.room[i] >= 0 && hits < 20) {
            g.damageStructure(i, g.siegeDamage(i, paladin), paladin)
            hits++
        }
        assertEquals(-1, g.room[i])
        assertTrue(hits <= 4, "Paladin brauchte $hits Treffer für ein Raumfeld")
        assertEquals(Balance.BASE_INTEGRITY - Balance.BASE_DAMAGE_ROOM, g.baseIntegrity, 0.01f)
    }
}
