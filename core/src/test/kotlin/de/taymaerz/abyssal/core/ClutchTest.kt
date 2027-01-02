package de.taymaerz.abyssal.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Ausbilden: bezahlen, ausbrüten, schlüpfen – und was zertreten wird, ist weg. */
class ClutchTest {
    private fun game(tiles: Int = 9): Game = Game(3).also { g ->
        g.chooseFaction(Faction.DRACHEN); g.autoTrain = false; g.gold = 900f; g.food = 900f
        var left = tiles
        for (y in g.heartY - 4 downTo 1) for (x in 9..17) if (left > 0) { g.tiles[g.idx(x, y)] = Tile.FLOOR; g.building[g.idx(x, y)] = -1; g.room[g.idx(x, y)] = RoomType.BRUT.ordinal; left-- }
        g.mapVersion++
    }

    @Test
    fun trainingPaysFirstAndHatchesLater() {
        val g = game(); val b = g.roster().first(); val had = g.creatures.size
        val food = g.food
        assertNull(g.train(b))
        assertEquals(food - BalancePoints.hatchFood(b), g.food)
        val k = g.clutches.single(); assertEquals(ClutchKind.EI, k.kind); assertEquals(had, g.creatures.size)
        assertEquals(RoomType.BRUT.ordinal, g.room[k.tile])
        repeat((BalancePoints.hatchSeconds(b) + 2).toInt()) { g.clutchSecond() }
        assertTrue(g.clutches.isEmpty()); assertEquals(had + 1, g.creatures.size); assertEquals(b, g.creatures.last().body)
    }

    @Test
    fun queueAndCapAndMissingRoom() {
        val g = game(18); val b = g.roster().first()
        assertEquals(2, g.nests())
        var asked = 0
        while (g.train(b) == null) asked++
        assertEquals(g.troopCap(), g.troopCount() + g.trainQueue.size); assertEquals(2, g.clutches.size); assertTrue(asked > 2)
        assertNotNull(Game(3).also { it.chooseFaction(Faction.DRACHEN) }.let { it.train(it.roster().first()) })
    }

    @Test
    fun heroesTrampleClutches() {
        val g = game(); g.train(g.roster().first()); val k = g.clutches.single(); val had = g.creatures.size
        g.heroes += Hero(HeroType.KNAPPE, k.tile % g.W + 0.5f, k.tile / g.W + 0.5f)
        repeat(60) { g.trampleClutches(0.1f) }
        assertTrue(g.clutches.isEmpty()); assertEquals(1, g.clutchesLost)
        repeat(80) { g.clutchSecond() }
        assertEquals(had, g.creatures.size)
    }

    @Test
    fun savedClutchesHatchAfterLoading() {
        val g = game(); val b = g.roster().first(); g.train(b); g.train(b); g.clutchSecond(); g.sentriesPerGate = 4
        val l = SaveGame.load(SaveGame.save(g, 0)).first
        assertEquals(1, l.clutches.size); assertEquals(g.clutches[0].left, l.clutches[0].left); assertEquals(listOf(b), l.trainQueue.toList())
        assertEquals(false, l.autoTrain); assertEquals(4, l.sentriesPerGate)
    }

    @Test
    fun everyFactionHasItsOwnKind() {
        assertTrue(Faction.entries.map { ClutchKind.of(it) }.toSet().size == ClutchKind.entries.size)
    }
}
