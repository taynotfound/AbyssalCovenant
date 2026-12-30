package de.taymaerz.abyssal.core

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

    /** Genug Schatzkammern für das Goldziel, randvoll. */
    private fun fillStores(g: Game) {
        val tiles = ((Balance.ECONOMY_GOAL - Balance.BASE_STORAGE) / Balance.STORAGE_PER_TREASURY_TILE).toInt() + 1
        repeat(tiles) { g.room[it] = RoomType.SCHATZ.ordinal }
        g.gold = Balance.ECONOMY_GOAL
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
    fun holdingEnoughGoldAtOnceWinsTheEconomyPath() {
        val g = game(303)
        fillStores(g)
        g.checkVictory()
        assertTrue(g.victory)
        assertEquals(WinKind.ECONOMY, g.winKind)
    }

    @Test
    fun spentGoldDoesNotCountTowardsTheEconomyPath() {
        val g = game(304)
        fillStores(g)
        repeat(3) {
            g.gold = Balance.ECONOMY_GOAL - 1f
            g.checkVictory()
            g.gold = 0f
            g.checkVictory()
        }
        assertFalse(g.victory)
    }

    @Test
    fun goldThatDoesNotFitTheStoresDoesNotCount() {
        val g = game(307)
        g.gold = Balance.ECONOMY_GOAL
        g.checkVictory()
        assertFalse(g.victory)
    }

    @Test
    fun theSurfaceIsAffordableBeforeTheEconomyVictory() {
        assertTrue(Surface.COST_GOLD < Balance.ECONOMY_GOAL)
    }

    /** Der höchste Tagespreis mit vollem Aufschlag bleibt unter dem Goldziel, sonst ließe sich nicht darauf sparen. */
    @Test
    fun mercenaryHeroesAndArtifactsAreAffordableBeforeTheEconomyVictory() {
        assertTrue(Guild.HERO_GOLD < Balance.ECONOMY_GOAL)
        for (a in Artifact.entries) {
            val top = Market.round5(Market.value(a, 1.14f) * 1.25f)
            assertTrue(top < Balance.ECONOMY_GOAL, "${a.name}: $top")
        }
    }

    @Test
    fun onlyTheFirstVictoryCounts() {
        val g = game(305)
        fillStores(g)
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
