package de.taymaerz.abyssal.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Veteranen, Adern, Träume, Gemetzel, Aldric und die Ereignisse. */
class MechanicsTest {
    private val now = 1_800_000_000_000L

    private fun run(g: Game, seconds: Float) {
        var t = 0f
        while (t < seconds) { g.update(0.1f, now); t += 0.1f }
    }

    @Test
    fun mapHasVeinsAwayFromTheStart() {
        for (seed in 1L..20L) {
            val g = Game(seed)
            assertTrue(g.tiles.count { it == Tile.GOLD } >= 4, "Seed $seed: zu wenig Gold")
            assertTrue(g.tiles.any { it == Tile.CRYSTAL }, "Seed $seed: kein Kristall")
            // Keine Ader direkt am Startgang
            for (i in g.tiles.indices) if (g.tiles[i] == Tile.GOLD || g.tiles[i] == Tile.CRYSTAL) {
                assertTrue(listOf(i - 1, i + 1, i - g.W, i + g.W).none { it in g.tiles.indices && g.walkable(it) }, "Seed $seed: Ader am Gang")
            }
        }
    }

    @Test
    fun diggingAGoldVeinPaysGold() {
        val g = Game(3)
        // Eine Goldader neben den Startgang legen
        val i = g.idx(9, 33)
        g.tiles[i] = Tile.GOLD
        g.setDigMark(9, 33, true)
        val gold0 = g.gold
        run(g, 30f)
        assertEquals(Tile.FLOOR, g.tiles[i])
        assertTrue(g.gold >= gold0 + Balance.VEIN_GOLD - 1f)
        assertEquals(1, g.veinEvents)
    }

    @Test
    fun creaturesLevelUpFromFightingAndGetStronger() {
        val c = Creature(1, Body.ROTZAHN)
        val atk0 = c.attack; val hp0 = c.maxHp
        c.xp = 170f
        assertEquals(2, c.level)
        assertEquals("Elite", c.rankName)
        assertTrue(c.attack > atk0 * 1.2f)
        assertTrue(c.maxHp > hp0 * 1.2f)
        assertTrue(c.name.startsWith("Elite"))

        val g = Game(4)
        g.setHeroAuto(false) // sonst räumt der Held die erste Welle allein ab
        g.startWave()
        run(g, 120f)
        assertTrue(g.creatures.any { it.xp > 0f }, "Kämpfer sollten Erfahrung sammeln")
    }

    @Test
    fun dreamOffersTwoBoonsAndChoosingAppliesIt() {
        val g = Game(5)
        g.addDream(Balance.DREAM_MAX)
        assertEquals(2, g.dreamChoices.size)
        val ch = assertNotNull(g.currentChoice())
        assertEquals("traum", ch.key)
        val pick = g.dreamChoices[0]
        assertNull(g.choose(0))
        assertTrue(pick in g.boons)
        assertTrue(g.dreamChoices.isEmpty())
        assertEquals(0f, g.dream)
    }

    @Test
    fun boonsChangeNumbers() {
        val g = Game(6)
        val heart0 = g.heartMax
        g.boons += Boon.STEINHERZ; g.boons += Boon.ZAEHE
        g.applyBoonStats()
        assertEquals(heart0 + 150f, g.heartMax)
        assertTrue(g.creatures.all { it.maxHp > it.body.stats.hp * 1.15f })
    }

    @Test
    fun finalWaveBringsAldric() {
        val g = Game(7)
        g.waveIndex = Waves.list.size - 1
        g.startWave()
        assertEquals(HeroType.ALDRIC, g.waveQueue.last())
    }

    @Test
    fun aldricEnragesBelowHalf() {
        val g = Game(8)
        g.creatures.clear()
        g.startWave(); g.waveQueue.clear(); g.waveQueue.add(HeroType.ALDRIC)
        run(g, 2f)
        val a = g.heroes.first { it.boss }
        a.hp = a.maxHp * 0.4f
        run(g, 0.5f)
        assertTrue(a.enraged)
        assertTrue(g.cards.any { it.title.contains("Aldric schwört") })
    }

    @Test
    fun eventsFireAndResolve() {
        val g = Game(9)
        g.waveIndex = 2; g.day = 2
        g.eventsSeen += Animal.entries.map { it.key } // Tier-Ereignisse prüft DwellerTest
        run(g, 52f)
        assertEquals("ueberlaeufer", g.pendingEvent)
        val n = g.creatures.size
        assertNull(g.choose(0))
        assertEquals(n + 1, g.creatures.size)
        assertEquals(Body.UEBERLAEUFER, g.creatures.last().body)
        assertNull(g.pendingEvent)
        // Der Krämer kommt an geraden Tagen und verlangt Bezahlung 
        // … aber erst nach einer Atempause.
        run(g, 52f); assertNull(g.pendingEvent); run(g, 70f)
        assertEquals("haendler", g.pendingEvent)
        g.gold = 10f
        assertNotNull(g.choose(0))
        g.gold = 200f
        assertNull(g.choose(0))
        assertEquals(1, g.relics)
    }

    @Test
    fun releasingTheDeserterAddsAHeroToTheNextWave() {
        val g = Game(10)
        g.pendingEvent = "ueberlaeufer"
        assertNull(g.choose(2))
        val plain = Waves.list[0].size
        g.startWave()
        assertTrue(g.waveQueue.size >= plain + 1)
        assertEquals(0, g.extraHeroes)
    }

    @Test
    fun newStateSurvivesSaving() {
        val g = Game(11)
        g.creatures[0].xp = 200f
        g.boons += Boon.BLUTDURST
        g.dream = 42f
        g.eventsSeen += "spitzel"
        g.pendingEvent = "beben"
        g.sealBroken = true
        g.tiles[g.idx(5, 5)] = Tile.CRYSTAL
        val (h, _) = SaveGame.load(SaveGame.save(g, now))
        assertEquals(200f, h.creatures[0].xp)
        assertTrue(Boon.BLUTDURST in h.boons)
        assertEquals(42f, h.dream)
        assertTrue("spitzel" in h.eventsSeen)
        assertEquals("beben", h.pendingEvent)
        assertTrue(h.sealBroken)
        assertEquals(Tile.CRYSTAL, h.tiles[h.idx(5, 5)])
        assertFalse(h.bloodMoon)
    }
}
