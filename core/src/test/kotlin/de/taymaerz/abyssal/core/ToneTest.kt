package de.taymaerz.abyssal.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Tonlagen der Völker: Regeln in docs/stil.md. */
class ToneTest {
    private fun game(f: Faction, body: Body, foes: Int, gap: Float = 0.5f): Game = Game(77).also { g ->
        g.chooseFaction(f); g.creatures.clear(); g.heroes.clear()
        repeat(foes) { g.heroes += Hero(HeroType.KNAPPE, 10f + it * gap, 10f) }
        val c = g.spawnCreature(body); c.x = 10f; c.y = 10f; c.state = CreatureState.AKTIV
    }

    @Test
    fun everyToneHasPeoplesAndLinesInBothLanguages() {
        assertEquals(Tone.entries.toSet(), Faction.entries.map { it.tone }.toSet())
        for (t in Tone.entries) { assertTrue(t.lines.size >= 6); for (l in t.lines) assertEquals(2, l.split("|").size, l) }
    }

    @Test
    fun cuteFolkStopEachAttackerOnlyOnce() {
        val g = game(Faction.PFUETZLINGE, rosterOf(Faction.PFUETZLINGE)[0], 1); val h = g.heroes[0]
        g.updateTone(); assertEquals(1.5f, h.stun); assertNotNull(h.mind.say)
        h.stun = 0f; g.updateTone(); assertEquals(0f, h.stun)
    }

    @Test
    fun theFamiliarOnlyScaresWhoeverIsAlone() {
        val body = rosterOf(Faction.MAERCHEN)[0]
        val pair = game(Faction.MAERCHEN, body, 2); pair.updateTone(); assertTrue(pair.heroes.all { it.slow == 0f })
        val lone = game(Faction.MAERCHEN, body, 2, gap = 12f); lone.updateTone()
        assertEquals(3f, lone.heroes[0].slow); assertEquals(0f, lone.heroes[1].slow)
    }

    @Test
    fun crueltyShowsInTheWitnesses() {
        val g = game(Faction.ORKS, rosterOf(Faction.ORKS)[0], 2); val (a, b) = g.heroes
        g.updateTone(); assertEquals(0f, a.slow)
        g.hurtHero(a, 9999f, DamageType.HIEB)
        assertTrue(a !in g.heroes); assertEquals(2f, b.slow); assertEquals(Emote.ANGST, b.mind.emote)
    }

    @Test
    fun bossesAndOtherPlayersTroopsAreNotImpressed() {
        val g = game(Faction.LOVECRAFT, rosterOf(Faction.LOVECRAFT)[0], 0)
        val boss = Hero(HeroType.ALDRIC, 10f, 10f); val other = Hero(HeroType.KNAPPE, 10f, 10f).also { it.look = Body.ROTZAHN }
        g.heroes += listOf(boss, other); g.updateTone()
        assertEquals(0f, boss.confused); assertEquals(0f, other.confused); assertNull(other.mind.say)
        g.heroes += Hero(HeroType.KNAPPE, 10f, 10f); g.updateTone(); assertEquals(1.5f, g.heroes[2].confused)
    }
}
