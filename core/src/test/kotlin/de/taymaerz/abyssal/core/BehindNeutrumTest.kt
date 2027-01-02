package de.taymaerz.abyssal.core

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Der Gegner hinter dem Neutrum: so groß wie du, und alles kommt durch dein altes Wellentor. */
class BehindNeutrumTest {
    private fun game(seed: Long = 5, n: Int = 1) = Game(seed, soloNpcs = n, foeBehind = true).also { it.chooseFaction(Faction.BUND); it.cards.clear() }

    @Test
    fun foeIsAsBigAsYouAndBehindTheNeutrum() {
        for (seed in 1L..10L) for (n in 1..PvpLayout.MAX_SOLO) {
            val g = game(seed, n); val l = g.pvp!!; val foe = l.foe!!
            assertEquals(PvpLayout.cells(l, l.own).size, PvpLayout.cells(l, foe).size)
            assertTrue(l.neutra.all { foe.y1 <= it.y0 && it.y1 <= l.own.y0 }, "das Neutrum liegt dazwischen")
            assertEquals(1, g.villages.size); assertEquals(n, g.npcs.size)
            val v = assertNotNull(g.neighbour)
            assertTrue(g.npcLinked(v), "Seed $seed/$n: kein Weg zum Gegner")
            assertEquals(Tile.HEART, g.tiles[g.idx(v.heartX, v.heartY)])
            assertEquals(Tile.GATE, g.tiles[g.idx(g.foeGateX, g.foeGateY)])
            for (k in g.npcs + v) {
                // Jeder Weg zu deinem Herzstein führt durch das ursprüngliche Tor.
                val path = g.bfsPath(g.idx(k.stairX, k.stairY), g.idx(g.heartX, g.heartY - 2))
                assertTrue(path.isNotEmpty(), "Seed $seed: ${k.name} nicht verbunden")
                assertEquals(g.idx(g.gateX, g.gateY), path.first { g.own(it % g.W, it / g.W) })
            }
            assertEquals(1, g.entrances().size, "ein Tor, ein Eingang")
        }
    }

    @Test
    fun foeGrowsRaidsAndCanBeConquered() {
        val g = game(); val v = g.neighbour!!
        v.digHallNow(g); g.waveIndex = 3; v.attackTimer = 0.1f
        repeat(10) { g.update(0.1f, 0) }
        assertTrue(g.heroes.any { it.band == v.band && it.look?.faction == v.faction })
        assertTrue(g.heroes.all { it.y < g.gateY }, "er kommt von draußen")
        g.defeatNpc(v)
        assertTrue(g.victory); assertEquals(WinKind.CONQUEST, g.winKind)
    }

    @Test
    fun annihilationNeedsTheNeighbourToo() {
        val g = game(); g.winRule = WinRule.VERNICHTUNG
        g.defeatNpc(g.npcs[0]); assertTrue(!g.victory)
        g.defeatNpc(g.neighbour!!); assertTrue(g.victory)
    }

    @Test
    fun saveKeepsTheNeighbour() {
        val g = game(8, 2); repeat(600) { g.update(0.2f, 0) }
        val v = g.neighbour!!; v.strength = 7f
        val b = SaveGame.load(SaveGame.save(g, 0)).first
        assertContentEquals(g.tiles, b.tiles)
        assertEquals(7f, b.neighbour!!.strength); assertEquals(v.faction, b.neighbour!!.faction); assertEquals(g.foeGateX, b.foeGateX)
        val open = b.neighbour!!.dug
        repeat(600) { b.update(0.2f, 0) }
        assertTrue(b.neighbour!!.dug > open, "er gräbt nach dem Laden weiter")
        assertNull(SaveGame.load(SaveGame.save(Game(8, soloNpcs = 2), 0)).first.neighbour)
    }

    @Test
    fun campaignMarchesThroughTheGate() {
        val g = game(); val v = g.neighbour!!; g.sentriesPerGate = 0; v.digHallNow(g); v.garrison = 0
        g.npcs[0].digHallNow(g); g.npcs[0].garrison = 0
        val team = List(6) { g.spawnCreature(rosterOf(Faction.BUND).last()).also { c -> c.xp = 400f; c.hp = c.maxHp } }
        g.waveIndex = 99; g.waveDoneToday = true
        assertNull(g.marchOnNpc(team, v))
        repeat(6000) { if (v.heartHp == v.heartMax && g.sortie != null) g.update(0.1f, 0) }
        assertTrue(v.heartHp < v.heartMax, "das Heer erreicht seinen Herzstein")
    }
}
