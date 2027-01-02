package de.taymaerz.abyssal.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Grundgarnison: Erst stehen Wachen an jedem Eingang, dann darf der Rest angreifen. */
class GarrisonTest {
    private fun game(extra: Int) = Game(5, soloNpcs = 1, foeBehind = true).also { g ->
        g.chooseFaction(Faction.BUND); g.cards.clear(); g.npcs[0].digHallNow(g); g.neighbour!!.digHallNow(g)
        repeat(extra) { g.spawnCreature(g.roster().first()) }; g.postSentries()
    }

    @Test
    fun sentriesTakeTheirPostAndStay() {
        val g = game(6)
        assertEquals(Garrison.DEFAULT * g.entrances().size, g.sentries().size)
        repeat(1400) { g.update(0.1f, 0) }
        val e = g.entrances().single()
        for (c in g.sentries()) assertTrue(e.posts.any { g.dist(it % g.W + 0.5f, it / g.W + 0.5f, c.x, c.y) < 1f }, "steht auf Posten: ${c.body} ${c.state} ${c.x}/${c.y} path ${c.path.size} wave ${g.waveActive} posts ${e.posts.map { it % g.W to it / g.W }}")
        assertTrue(g.sentries().none { it.isHerald })
    }

    @Test
    fun onlyTheRestMayAttack() {
        val g = game(2); g.waveDoneToday = true
        val all = g.creatures.filter { it.available && !it.isHerald }
        assertNotNull(g.marchOnNpc(all, g.npcs[0]), "ohne Garnison kein Angriff")
        assertNull(g.marchOnNpc(all.drop(g.garrisonNeed()), g.npcs[0]))
        g.postSentries()
        assertEquals(g.garrisonNeed(), g.sentries().size, "Wer bleibt, rückt auf die Posten nach")
        assertTrue(g.sortie!!.members.none { it.sentry >= 0 })
    }

    @Test
    fun zeroTurnsItOff() {
        val g = game(4); g.sentriesPerGate = 0; g.postSentries()
        assertTrue(g.sentries().isEmpty()); assertNull(g.garrisonProblem(g.creatures.toList()))
    }
}
