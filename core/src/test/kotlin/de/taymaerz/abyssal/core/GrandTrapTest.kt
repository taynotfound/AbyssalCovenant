package de.taymaerz.abyssal.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Großfallen: je Fraktion eine, dreistufiger Aufbau, Auslösen, Entschärfen. */
class GrandTrapTest {
    private val now = 1_800_000_000_000L

    private fun game(f: Faction = Faction.BUND): Game = Game(5).apply {
        chooseFaction(f); cards.clear(); techs += Tech.NEBELKUNDE
        for (y in 4..20) for (x in 4..16) { val i = idx(x, y); tiles[i] = Tile.FLOOR; room[i] = -1; building[i] = -1; trap[i] = -1; biome[i] = 0 }
        for (y in 4..6) for (x in 4..6) room[idx(x, y)] = RoomType.WERKSTATT.ordinal
        creatures.clear(); gold = 200f; basalt = 250f; mapVersion++
    }
    private fun Game.foe(x: Float, y: Float, t: HeroType = HeroType.KNAPPE) = Hero(t, x, y).also { it.hp = 5000f; it.maxHp = 5000f; heroes += it }
    private fun Game.armed(x: Int, y: Int): Int { assertNull(placeTrap(x, y, grandTrapOf(faction))); trapUses[idx(x, y)] = 1; return idx(x, y) }
    private fun Game.run(sec: Float) { var t = 0f; while (t < sec) { updateGrandTraps(0.05f); t += 0.05f } }

    @Test
    fun everyFactionHasExactlyOne() {
        for (f in Faction.entries) assertEquals(1, GrandTraps.PLANS.keys.count { it.faction == f }, f.name)
        assertEquals(TrapType.entries.count { it.effect == TrapEffect.GRAND }, GrandTraps.PLANS.size)
        // Die gewöhnliche Fraktionsfalle bleibt, was sie war.
        for (f in Faction.entries) assertNull(factionTrapOf(f).grand)
    }

    @Test
    fun everyGrandTrapHurts() {
        for (f in Faction.entries) {
            val g = game(f); val i = g.armed(10, 12); g.grandAuto = false
            val a = g.foe(10.6f, 12.5f); val b = g.foe(11.3f, 12.5f)
            assertNull(g.springGrand(i), f.name)
            g.run(6f)
            assertTrue(a.hp < 5000f || b.hp < 5000f, f.name)
            assertTrue(g.grandRuns.isEmpty(), f.name)
            assertEquals(0, g.grandStage(i))
            assertNotNull(g.springGrand(i), "Trümmer lösen nicht aus")
            for (h in g.heroes) assertTrue(g.walkable(h.x.toInt(), h.y.toInt()))
        }
    }

    @Test
    fun impsAssembleInThreeSteps() {
        val g = game()
        assertNull(g.placeTrap(10, 12, grandTrapOf(Faction.BUND)))
        val i = g.idx(10, 12)
        assertEquals(0, g.grandStage(i))
        for (n in 1..3) { assertTrue(g.repairAt(i)); assertEquals(n, g.grandStage(i)) }
        assertTrue(!g.repairable(i)); assertEquals(1, g.trapUses[i])
        g.repairAt(i); val l = SaveGame.load(SaveGame.save(g.apply { grandAuto = false }, now)).first
        assertEquals(3, l.grandStage(i)); assertTrue(!l.grandAuto)
        // Echte Wichtel schaffen das auch.
        g.trapUses[i] = -2; g.imps.clear(); g.imps += Imp(9.5f, 12.5f)
        repeat(1200) { if (g.trapUses[i] < 1) { g.basalt = 200f; g.update(0.05f, now) } }
        assertEquals(1, g.trapUses[i])
    }

    @Test
    fun springsForACrowdButNotForAScout() {
        val g = game(Faction.ORKS); val i = g.armed(10, 12)
        g.foe(10.5f, 12.5f); g.foe(15.5f, 19.5f); g.foe(15.5f, 18.5f)
        g.run(1f); assertEquals(1, g.trapUses[i])
        g.foe(11f, 12.5f); g.foe(10f, 12.5f)
        g.run(0.4f); assertEquals(1, g.grandRuns.size)
    }

    @Test
    fun healersDisarm() {
        val g = game(Faction.ORKS); val i = g.armed(10, 12); g.grandAuto = false
        val p = g.foe(12f, 12.5f, HeroType.PRIESTERIN)
        g.run(2f); assertEquals(1, g.trapUses[i])
        p.stun = 99f; g.run(5f); assertEquals(1, g.trapUses[i], "betäubt schraubt sie nicht")
        p.stun = 0f; g.run(3f); assertEquals(0, g.trapUses[i]); assertEquals(2, g.grandStage(i))
    }

    @Test
    fun onlyFour() {
        val g = game()
        repeat(4) { g.basalt = 250f; assertNull(g.placeTrap(8 + it, 14, grandTrapOf(Faction.BUND))) }
        g.basalt = 250f; assertNotNull(g.placeTrap(12, 14, grandTrapOf(Faction.BUND)))
    }
}
