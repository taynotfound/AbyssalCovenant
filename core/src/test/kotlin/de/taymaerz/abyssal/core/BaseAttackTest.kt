package de.taymaerz.abyssal.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Die Basis ist angreifbar: Bauten und Räume haben Leben, die Basis hält drei Belagerungen. */
class BaseAttackTest {
    private val now = 1_800_000_000_000L

    private fun withBuilding(seed: Long): Game {
        val g = Game(seed)
        g.chooseFaction(Faction.BUND)
        g.basalt = 900f; g.gold = 900f
        for (y in 3..6) g.tiles[g.idx(12, y)] = Tile.FLOOR
        return g
    }

    private fun run(g: Game, seconds: Float) {
        var t = 0f
        while (t < seconds) { g.update(0.1f, now); t += 0.1f }
    }

    @Test
    fun aBuildingHasHealthAndCanBeDestroyed() {
        val g = withBuilding(90)
        assertNull(g.placeBuilding(12, 3, BuildingType.WACHTURM))
        val i = g.idx(12, 3)
        assertEquals(Balance.STRUCTURE_HP_BUILDING, g.structureHp[i], 0.01f)
        g.damageStructure(i, 40f, null)
        assertTrue(g.structureHp[i] < Balance.STRUCTURE_HP_BUILDING)
        g.damageStructure(i, 500f, null)
        assertEquals(-1, g.building[i], "das Bauwerk ist zerstört")
        assertTrue(g.baseIntegrity < Balance.BASE_INTEGRITY, "die Basis nimmt Schaden")
    }

    @Test
    fun aRuinRemembersWhatStoodThereAcrossSaves() {
        val g = withBuilding(92)
        assertNull(g.placeBuilding(12, 3, BuildingType.WACHTURM))
        val i = g.idx(12, 3)
        g.damageStructure(i, 9999f, null)
        assertEquals(BuildingType.WACHTURM.ordinal, g.lostBuilding[i], "die Ruine weiß, was dort stand")
        val (l, _) = SaveGame.load(SaveGame.save(g, now))
        assertEquals(BuildingType.WACHTURM.ordinal, l!!.lostBuilding[i], "auch nach dem Laden")
        assertTrue(l.structureLost[i])
        // Wiederaufbau räumt die Ruine weg
        l.basalt = 900f; l.gold = 900f
        assertNull(l.placeBuilding(12, 3, BuildingType.MAHNMAL))
        assertEquals(-1, l.lostBuilding[i])
    }

    @Test
    fun roomTilesShrinkWhenAttacked() {
        val g = withBuilding(91)
        g.room[g.idx(12, 4)] = RoomType.FARM.ordinal
        g.structureHp[g.idx(12, 4)] = Balance.STRUCTURE_HP_ROOM
        assertEquals(1, g.roomTiles(RoomType.FARM))
        g.damageStructure(g.idx(12, 4), 500f, null)
        assertEquals(0, g.roomTiles(RoomType.FARM), "das Raumfeld ist zerstört")
    }

    @Test
    fun heroesTargetStructuresInReach() {
        val g = withBuilding(92)
        assertNull(g.placeBuilding(12, 3, BuildingType.WACHTURM))
        // Der Held steht zwei Felder daneben: in Reichweite, aber nicht auf dem Bauwerk
        assertEquals(g.idx(12, 3), g.structureTarget(g.idx(12, 5), 1.4f))
        assertEquals(-1, g.structureTarget(g.idx(20, 20), 1.4f), "weit weg ist nichts in Reichweite")
    }

    @Test
    fun threeAssaultsEndTheBase() {
        val g = withBuilding(93)
        assertEquals(Balance.BASE_LIVES, g.baseLives)
        repeat(Balance.BASE_LIVES) { n ->
            val y = 3 + n
            assertNull(g.placeBuilding(12, y, BuildingType.WACHTURM))
            g.baseIntegrity = 1f
            g.damageStructure(g.idx(12, y), 500f, null)
        }
        assertEquals(0, g.baseLives)
        assertTrue(g.gameOver, "nach dem dritten Aufbau ist der Berg verloren")
        assertEquals(Balance.BASE_INTEGRITY, g.baseIntegrity, 0.01f)
    }

    @Test
    fun aLostBaseEndsTheWaveAndPlundersTheStores() {
        val g = withBuilding(94)
        g.startWave()
        assertTrue(g.waveActive)
        g.gold = 500f; g.food = 300f
        assertNull(g.placeBuilding(12, 3, BuildingType.WACHTURM))
        g.baseIntegrity = 1f
        g.damageStructure(g.idx(12, 3), 500f, null)
        assertTrue(!g.waveActive, "der Angriff bricht ab")
        assertTrue(g.heroes.isEmpty())
        assertTrue(g.waveDoneToday, "heute kommt keine zweite Welle")
        assertTrue(g.gold < 500f && g.food < 300f, "die Vorräte werden geplündert")
        assertEquals(Balance.BASE_LIVES - 1, g.baseLives)
    }

    @Test
    fun baseStateSurvivesSaving() {
        val g = withBuilding(95)
        assertNull(g.placeBuilding(12, 3, BuildingType.WACHTURM))
        g.baseIntegrity = 40f
        g.damageStructure(g.idx(12, 3), 500f, null)
        val (l, _) = SaveGame.load(SaveGame.save(g, now))
        assertEquals(g.baseLives, l.baseLives)
        assertEquals(g.baseIntegrity, l.baseIntegrity, 0.01f)
        // Bauten starten nach dem Laden unbeschädigt
        assertNull(l.placeBuilding(12, 3, BuildingType.WACHTURM))
        assertEquals(Balance.STRUCTURE_HP_BUILDING, l.structureHp[l.idx(12, 3)], 0.01f)
    }
}
