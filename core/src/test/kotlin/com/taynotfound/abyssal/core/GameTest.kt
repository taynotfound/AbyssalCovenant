package com.taynotfound.abyssal.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GameTest {
    private val now = 1_800_000_000_000L

    private fun run(g: Game, seconds: Float, nowMs: Long = now) {
        var t = 0f
        while (t < seconds) { g.update(0.1f, nowMs); t += 0.1f }
    }

    @Test
    fun impsDigMarkedRockAndDeliverBasalt() {
        val g = Game(1)
        // Fels neben dem Herzbereich markieren
        val targets = listOf(8 to 20, 8 to 21, 7 to 20)
        targets.forEach { (x, y) -> assertEquals(Tile.ROCK, g.tiles[g.idx(x, y)]); g.setDigMark(x, y, true) }
        val basalt0 = g.basalt
        run(g, 30f)
        targets.forEach { (x, y) -> assertEquals(Tile.FLOOR, g.tiles[g.idx(x, y)], "($x,$y) sollte gegraben sein") }
        assertTrue(g.basalt > basalt0)
    }

    @Test
    fun farmProducesFoodOnlyOnFloor() {
        val g = Game(2)
        assertNotNull(g.paintRoom(5, 5, RoomType.FARM)) // Fels
        g.basalt = 300f
        var painted = 0
        for (y in 19..22) for (x in 9..10) if (g.paintRoom(x, y, RoomType.FARM) == null) painted++
        for (x in 14..15) for (y in 19..20) if (g.paintRoom(x, y, RoomType.FARM) == null) painted++
        assertEquals(12, painted)
        assertTrue(g.roomWorks(RoomType.FARM))
        assertTrue(g.foodRate() > 0f)
    }

    @Test
    fun hallRoomsNeedStollenbau() {
        val g = Game(3)
        g.gold = 300f; g.basalt = 300f
        assertNotNull(g.paintRoom(9, 19, RoomType.TEMPEL))
        g.research = 100f
        assertNull(g.learn(Tech.SPITZHACKE))
        assertNull(g.learn(Tech.STOLLENBAU))
        assertNull(g.paintRoom(9, 19, RoomType.TEMPEL))
    }

    @Test
    fun techPrerequisitesAreEnforced() {
        val g = Game(4)
        g.research = 1000f
        assertNotNull(g.learn(Tech.DRITTE_BINDUNG))
        assertNull(g.learn(Tech.ERSTE_BINDUNG))
        assertNull(g.learn(Tech.ZWEITE_BINDUNG))
        assertNull(g.learn(Tech.DRITTE_BINDUNG))
        assertEquals(3, g.maxAspects)
    }

    @Test
    fun fusionAddsAspectsAfterWaiting() {
        val g = Game(5)
        g.techs += listOf(Tech.SPITZHACKE, Tech.STOLLENBAU, Tech.ERSTE_BINDUNG)
        g.gold = 300f; g.basalt = 300f; g.essence = 100f
        for (y in 19..22) for (x in 9..10) g.paintRoom(x, y, RoomType.ALTAR)
        for (x in 14..15) for (y in 19..20) g.paintRoom(x, y, RoomType.ALTAR)
        val c = g.creatures.first()
        assertNull(g.startFusion(c, listOf(Aspect.HORNSCHAEDEL, Aspect.KLAUEN)))
        assertEquals(CreatureState.FUSION, c.state)
        assertNotNull(g.startFusion(g.creatures[1], listOf(Aspect.KLAUEN, Aspect.KLAUEN)))
        run(g, 120f)
        assertEquals(CreatureState.AKTIV, c.state)
        assertEquals(listOf(Aspect.HORNSCHAEDEL, Aspect.KLAUEN), c.aspects)
        assertEquals(ArmorClass.SCHWER, c.armor)
    }

    @Test
    fun damageTableMatchesConcept() {
        assertEquals(1.25f, DamageTable.factor(DamageType.HIEB, ArmorClass.LEICHT))
        assertEquals(1.25f, DamageTable.factor(DamageType.FEUER, ArmorClass.SCHWER))
        assertEquals(1.5f, DamageTable.factor(DamageType.DUNKEL, ArmorClass.GEIST))
    }

    @Test
    fun firstWaveIsDefendedByStartingGoblins() {
        val g = Game(6)
        g.startWave()
        run(g, 120f)
        assertFalse(g.gameOver)
        assertEquals(1, g.waveIndex)
        assertFalse(g.waveActive)
    }

    @Test
    fun undefendedHeartFalls() {
        val g = Game(7)
        g.creatures.clear()
        g.startWave(); g.waveQueue.add(HeroType.PALADIN)
        run(g, 600f)
        assertTrue(g.gameOver)
    }

    @Test
    fun expeditionResolvesDeterministicallyAfterDuration() {
        fun attempt(): Pair<Float, Float> {
            val g = Game(8)
            val team = g.creatures.take(2)
            assertNull(g.startExpedition(ExpeditionTarget.HELLBACH, Stance.AUSGEWOGEN, team, now))
            assertTrue(team.all { it.state == CreatureState.EXPEDITION })
            run(g, 2f, now + 3600_000L)
            assertEquals(1, g.expeditions.size)
            run(g, 2f, now + 2 * 3600_000L + 1000)
            assertEquals(0, g.expeditions.size)
            return g.gold to g.food
        }
        assertEquals(attempt(), attempt())
    }

    @Test
    fun offlineIsCappedAndIgnoresNegativeJumps() {
        val g = Game(9)
        val gold0 = g.gold
        assertNull(g.applyOffline(now, now - 5000_000L))
        assertEquals(gold0, g.gold)
        val card = g.applyOffline(now, now + 100L * 3600_000L)
        assertNotNull(card)
        assertTrue(g.gold <= g.storage)
        val g2 = Game(9)
        g2.applyOffline(now, now + 8L * 3600_000L)
        assertEquals(g2.gold, g.gold)
    }

    @Test
    fun saveAndLoadRoundTrip() {
        val g = Game(10)
        g.setDigMark(8, 20, true)
        g.techs += Tech.FALLENBAU
        g.creatures.first().aspects += Aspect.KLAUEN
        g.gold = 123f
        val json = SaveGame.save(g, now)
        val (l, savedAt) = SaveGame.load(json)
        assertEquals(now, savedAt)
        assertEquals(123f, l.gold)
        assertTrue(l.digMark[l.idx(8, 20)])
        assertTrue(Tech.FALLENBAU in l.techs)
        assertEquals(listOf(Aspect.KLAUEN), l.creatures.first().aspects)
        assertEquals(g.tiles.toList(), l.tiles.toList())
    }

    @Test
    fun badMoodCausesUnrest() {
        val g = Game(11)
        g.devotion = 5f; g.fear = 5f
        val followers0 = g.followers
        run(g, 45f)
        assertTrue(g.followers < followers0)
    }

    @Test
    fun fullDayCycleAdvancesDayAndPostsOmen() {
        val g = Game(12)
        run(g, Balance.DAY_SECONDS + 120f)
        assertTrue(g.day >= 2)
        assertTrue(g.cards.any { it.title.contains("Omen") })
    }
}
