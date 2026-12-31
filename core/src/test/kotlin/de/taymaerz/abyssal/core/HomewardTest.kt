package de.taymaerz.abyssal.core

import kotlin.math.hypot
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class HomewardTest {
    private fun Game.toGate(c: Creature) = hypot(c.x - gateX - 0.5f, c.y - gateY - 0.5f)
    private fun game() = Game(1).also { it.length = GameLength.MITTEL; it.chooseFaction(Faction.ORKS) }

    @Test
    fun nobodyCampsAtTheEntrance() {
        val g = game(); val c = g.spawnCreature(rosterOf(Faction.ORKS).first()); c.x = g.gateX + 0.5f; c.y = g.gateY + 0.5f
        repeat(900) { g.food = 200f; g.update(0.1f, 0L) }
        assertTrue(g.toGate(c) > GATE_CAMP, "${g.toGate(c)}")
    }

    @Test
    fun everyoneReturnsAfterTheWave() {
        val g = game(); repeat(6) { g.spawnCreature(rosterOf(Faction.ORKS)[it % 3]) }
        g.startWave(); val camps = g.creatures.associate { it.id to it.camp }; assertTrue(camps.values.all { it >= 0 })
        var t = 0; while (g.waveActive && t++ < 3000) { g.food = 200f; g.update(0.1f, 0L) }
        assertTrue(!g.waveActive); repeat(900) { g.food = 200f; g.update(0.1f, 0L) }
        assertTrue(g.creatures.filter { it.available }.all { g.toGate(it) > GATE_CAMP })
    }

    /** Trupps kommen dicht hintereinander, im Schnitt aber so schnell wie einzeln. */
    @Test
    fun squadsKeepTheAveragePace() {
        val g = game(); assertEquals(3, g.squadSize()); g.waveIndex = 45; assertEquals(6, g.squadSize())
        assertEquals(1.6f * 12, (0 until 12).map { g.nextEntry(it, 1.6f) }.sum(), 0.01f); assertEquals(0.35f, g.nextEntry(1, 1.6f)); assertTrue(g.nextEntry(0, 0.2f) > 0f)
    }

    /** Spät in der Partie sieht man die Welle noch, statt dass sie am Tor verpufft. */
    @Test
    fun lateWavesReachTheDungeon() {
        val g = game(); repeat(14) { g.spawnCreature(rosterOf(Faction.ORKS)[it % 3]) }; g.waveIndex = 15; repeat(300) { g.food = 200f; g.update(0.1f, 0L) }
        g.startWave(); val seen = HashSet<Hero>(); var life = 0f; var t = 0
        while (g.waveActive && t++ < 2500 && !g.gameOver) { g.food = 200f; g.update(0.1f, 0L); seen += g.heroes; life += g.heroes.size * 0.1f }
        assertTrue(seen.size >= 6, "${seen.size}"); assertTrue(life / seen.size > 6f, "${life / seen.size}")
    }

    /** Der selbstständige Hauptheld lässt seine Leute vor. */
    @Test
    fun theHeraldDoesNotRunAheadAlone() {
        val g = game(); val c = g.creatures.first { it.isHerald }; g.herald.auto = true; g.creatures.removeAll { it !== c }; c.x = g.heartX + 0.5f; c.y = g.heartY - 2.5f
        val foe = Hero(HeroType.PALADIN, g.gateX + 0.5f, g.gateY + 0.5f); g.heroes += foe; assertTrue(!g.staysBehind(c), "allein kämpft er sofort")
        val troop = List(8) { g.spawnCreature(rosterOf(Faction.ORKS).first()).also { o -> o.x = c.x; o.y = c.y } }; assertTrue(g.staysBehind(c))
        troop.take(4).forEach { it.x = foe.x; it.y = foe.y + 2f }; assertTrue(!g.staysBehind(c)); troop.forEach { it.x = c.x; it.y = c.y }
        foe.x = c.x; foe.y = c.y - 2f; assertTrue(!g.staysBehind(c), "steht der Feind vor ihm, kämpft er")
    }
}
