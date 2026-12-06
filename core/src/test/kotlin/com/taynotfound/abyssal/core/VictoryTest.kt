package com.taynotfound.abyssal.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Die Kampagne hat mehr als fünf Wellen, und es gibt drei Wege zu gewinnen. */
class VictoryTest {
    private fun game(seed: Long): Game {
        val g = Game(seed)
        g.chooseFaction(Faction.BUND)
        g.basalt = 900f; g.gold = 900f
        return g
    }

    @Test
    fun theCampaignHasEightWavesAndAldricIsLast() {
        assertTrue(Waves.list.size > 5)
        assertEquals(Waves.list.size, Waves.lessons.size)
        assertEquals(Waves.list.size, Lore.afterWave.size)
        assertFalse(Waves.list[0].contains(HeroType.ALDRIC))
        assertTrue(Waves.list.last().contains(HeroType.ALDRIC))
    }

    @Test
    fun repellingTheLastWaveWinsTheRun() {
        val g = game(300)
        g.waveIndex = Waves.list.size - 1
        assertFalse(g.victory)
        g.finishWave()
        assertTrue(g.victory)
        assertEquals(WinKind.SURVIVE, g.winKind)
        assertEquals(Waves.list.size, g.waveIndex)
    }

    @Test
    fun researchingEveryTechnologyWins() {
        val g = game(301)
        g.techs += Tech.entries
        g.checkVictory()
        assertTrue(g.victory)
        assertEquals(WinKind.TECHNOLOGY, g.winKind)
    }

    @Test
    fun aHalfResearchedCovenantHasNotWonYet() {
        val g = game(302)
        g.techs += Tech.SPITZHACKE
        g.checkVictory()
        assertFalse(g.victory)
        assertNull(g.winKind)
    }

    @Test
    fun takingInEnoughGoldWinsTheEconomyPath() {
        val g = game(303)
        g.goldEarned = Balance.ECONOMY_GOAL
        g.checkVictory()
        assertTrue(g.victory)
        assertEquals(WinKind.ECONOMY, g.winKind)
    }

    @Test
    fun goldIncomeIsCountedWhileTheGameRuns() {
        val g = game(304)
        g.update(0.2f, 1_800_000_000_000L)
        val before = g.goldEarned
        g.gold += 100f
        g.update(0.2f, 1_800_000_001_000L)
        assertEquals(before + 100f, g.goldEarned, 0.5f)
    }

    @Test
    fun onlyTheFirstVictoryCounts() {
        val g = game(305)
        g.goldEarned = Balance.ECONOMY_GOAL
        g.checkVictory()
        assertEquals(WinKind.ECONOMY, g.winKind)
        val majors = g.cards.count { it.kind == CardKind.MAJOR }
        g.techs += Tech.entries
        g.checkVictory()
        assertEquals(WinKind.ECONOMY, g.winKind)
        assertEquals(majors, g.cards.count { it.kind == CardKind.MAJOR })
    }

    @Test
    fun theSaveGameKeepsTheVictoryPath() {
        val g = game(306)
        g.techs += Tech.entries
        g.checkVictory()
        val text = SaveGame.save(g, 1_800_000_000_000L)
        val (loaded, _) = SaveGame.load(text)
        assertTrue(loaded.victory)
        assertEquals(WinKind.TECHNOLOGY, loaded.winKind)
    }
}
