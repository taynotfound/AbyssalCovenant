package de.taymaerz.abyssal.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RivalTest {
    private val now = 1_800_000_000_000L

    private fun game(seed: Long = 7): Game = Game(seed).apply { chooseFaction(Faction.BUND); cards.clear() }

    private fun days(g: Game, n: Int) = repeat(n) { g.newDay() }

    @Test
    fun appearsOnDayThreeWithAnotherFaction() {
        val g = game()
        days(g, 1)
        assertFalse(g.rival.active)
        days(g, 2)
        assertTrue(g.rival.active)
        assertNotEquals(Faction.BUND, g.rival.faction)
        assertTrue(g.cards.any { it.title.contains("Gegenkult") || it.title.contains("rival") })
    }

    @Test
    fun growsAndActsOverTime() {
        val g = game()
        days(g, 3)
        val s0 = g.rival.strength
        days(g, 10)
        assertTrue(g.rival.strength > s0)
        assertTrue(g.rival.renown > 0)
        assertTrue(g.rival.playerWins + g.rival.rivalWins > 0 || g.cards.any { it.kind == CardKind.BAD }, "der Gegenkult sollte in 10 Tagen etwas tun")
    }

    @Test
    fun undefendedDungeonGetsRobbedAndDefendedOneRepels() {
        var robbed = 0; var repelled = 0
        for (seed in 1L..20L) {
            val g = game(seed)
            days(g, 3)
            g.rival.faction = Faction.ASCHE // Glut: überfällt immer
            g.rival.hostility = 100f
            g.creatures.forEach { it.state = CreatureState.VERWUNDET }
            g.gold = 400f
            g.newDay()
            if (g.gold < 400f) robbed++
            val h = game(seed)
            days(h, 3)
            h.rival.faction = Faction.ASCHE
            h.rival.hostility = 100f
            repeat(12) { h.spawnCreature(Body.ROTZAHN) }
            h.newDay()
            repelled += h.rival.playerWins
        }
        assertTrue(robbed >= 15, "ohne Wachen wird meist geplündert: $robbed")
        assertTrue(repelled >= 15, "mit Wachen wird meist abgewehrt: $repelled")
    }

    @Test
    fun tributeBuysCalm() {
        val g = game()
        days(g, 3)
        g.gold = 1000f
        assertNull(g.payRivalTribute())
        assertTrue(g.rival.truce(g.day))
        assertNotNull(g.payRivalTribute(), "kein zweiter Tribut während der Ruhe")
        val wins = g.rival.rivalWins + g.rival.playerWins
        days(g, 2)
        assertEquals(wins, g.rival.rivalWins + g.rival.playerWins, "während der Ruhe kein Angriff")
    }

    @Test
    fun raidingCanCrushTheRival() {
        val g = game()
        days(g, 3)
        g.testExpeditions = true
        var crushed = false
        for (i in 0 until 30) {
            val team = g.creatures.filter { it.available && !it.isHerald }.take(3).ifEmpty {
                List(3) { g.spawnCreature(Body.ROTZAHN) }
            }
            team.forEach { it.aspects += Aspect.KLAUEN }
            assertNull(g.raidRival(team, now))
            assertNotNull(g.raidRival(team, now), "nur ein Überfall pro Tag")
            g.creatures.forEach { if (it.state == CreatureState.VERWUNDET) it.state = CreatureState.AKTIV }
            if (g.rival.crushed) { crushed = true; break }
            g.newDay()
        }
        assertTrue(crushed, "wiederholte Überfälle zerschlagen den Gegenkult")
        assertTrue(g.relics >= 1)
        assertFalse(g.rival.active)
        assertNotNull(g.raidRival(g.creatures.take(1), now))
    }

    @Test
    fun survivesSaveAndLoad() {
        val g = game()
        days(g, 5)
        g.rival.hostility = 42f
        val (l, _) = SaveGame.load(SaveGame.save(g, now))
        assertEquals(g.rival.faction, l.rival.faction)
        assertEquals(g.rival.strength, l.rival.strength, 0.01f)
        assertEquals(42f, l.rival.hostility, 0.01f)
        assertEquals(g.rival.renown, l.rival.renown)
    }
}
