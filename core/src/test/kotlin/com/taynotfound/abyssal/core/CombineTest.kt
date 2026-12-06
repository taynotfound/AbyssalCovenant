package com.taynotfound.abyssal.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Zwei Einheiten werden zu einer: Zombie + Goblin ergibt einen „Zombie Goblin". */
class CombineTest {
    private val now = 1_800_000_000_000L

    private fun withAltar(seed: Long): Game {
        val g = Game(seed)
        g.chooseFaction(Faction.BUND)
        // Ein Altar aus neun Feldern steht am Startgang (MIN_ROOM_TILES)
        for (y in 19..21) for (x in 10..12) g.room[g.idx(x, y)] = RoomType.ALTAR.ordinal
        g.essence = 200f
        return g
    }

    @Test
    fun twoUnitsBecomeOneHybrid() {
        val g = withAltar(80)
        val a = g.creatures[0]
        val b = g.spawnCreature(Body.MOOSSPAEHER)
        val before = g.creatures.size
        val hp = (a.maxHp + b.maxHp) * 0.6f
        val dmg = maxOf(a.attack, b.attack) * 1.25f
        assertNull(g.combineUnits(a, b))
        assertEquals(before - 1, g.creatures.size, "die zweite Einheit verschwindet")
        assertTrue(!g.creatures.contains(b))
        assertEquals(b.body, a.hybrid)
        assertEquals("${a.body.label} ${b.body.label}", a.displayLabel)
        assertEquals("Rotzahn Moosspäher", a.name)
        assertEquals(hp, a.maxHp, 0.05f)
        assertEquals(dmg, a.attack, 0.05f)
        assertEquals(a.maxHp, a.hp, 0.01f)
        assertEquals(175f, g.essence, 0.01f, "die Verschmelzung kostet 25 Essenz")
    }

    @Test
    fun itNeedsAnAltarReadyUnitsAndEssence() {
        val g = Game(81)
        g.chooseFaction(Faction.BUND)
        g.essence = 200f
        val a = g.creatures[0]
        val b = g.spawnCreature(Body.MOOSSPAEHER)
        assertNotNull(g.combineUnits(a, b), "ohne Altar geht es nicht")
        withAltar(82).let { h ->
            h.essence = 0f
            assertNotNull(h.combineUnits(h.creatures[0], h.spawnCreature(Body.MOOSSPAEHER)), "ohne Essenz geht es nicht")
            h.essence = 200f
            val w = h.creatures[0]
            assertNotNull(h.combineUnits(w, h.champion!!), "der Vorbote verschmilzt nicht")
        }
    }

    @Test
    fun aHybridCannotBeCombinedAgain() {
        val g = withAltar(83)
        val a = g.creatures[0]
        val b = g.spawnCreature(Body.MOOSSPAEHER)
        assertNull(g.combineUnits(a, b))
        val third = g.spawnCreature(Body.SCHLACKENHAND)
        assertNotNull(g.combineUnits(a, third), "eine Verschmelzung verschmilzt nicht erneut")
    }

    @Test
    fun theHybridSurvivesSaving() {
        val g = withAltar(84)
        val a = g.creatures[0]
        val b = g.spawnCreature(Body.MOOSSPAEHER)
        assertNull(g.combineUnits(a, b))
        val hp = a.maxHp
        val (l, _) = SaveGame.load(SaveGame.save(g, now))
        val hybrid = l.creatures.firstOrNull { it.hybrid != null }
        assertNotNull(hybrid)
        assertEquals("${a.body.label} ${b.body.label}", hybrid.displayLabel)
        assertEquals(hp, hybrid.maxHp, 0.05f)
        assertEquals(a.attack, hybrid.attack, 0.05f)
    }
}
