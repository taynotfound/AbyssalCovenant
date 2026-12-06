package com.taynotfound.abyssal.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Bekehrer überreden Helden, Spione stehlen Technologie. */
class ConversionTest {

    private fun game(seed: Long): Game {
        val g = Game(seed)
        g.chooseFaction(Faction.BUND)
        g.basalt = 900f; g.gold = 900f; g.essence = 200f; g.research = 400f
        g.techs += Tech.GESANGSKUNST
        for (y in 2..6) for (x in 10..14) g.tiles[g.idx(x, y)] = Tile.FLOOR
        return g
    }

    private fun withPulpit(seed: Long): Game {
        val g = game(seed)
        assertNull(g.placeBuilding(11, 4, BuildingType.KANZEL))
        return g
    }

    @Test
    fun aConverterNeedsAPulpitAndCostsEssenceAndGold() {
        val plain = game(700)
        assertNotNull(plain.recruitConverter(), "ohne Kanzel wird niemand angeworben")

        val g = withPulpit(701)
        val essence = g.essence
        val gold = g.gold
        assertNull(g.recruitConverter())
        assertEquals(1, g.converters())
        assertEquals(essence - Balance.CONVERTER_ESSENCE, g.essence, 0.01f)
        assertEquals(gold - Balance.CONVERTER_GOLD, g.gold, 0.01f)

        g.essence = 999f; g.gold = 999f
        repeat(Balance.MAX_CONVERTERS - 1) { assertNull(g.recruitConverter()) }
        assertEquals(Balance.MAX_CONVERTERS, g.converters())
        assertNotNull(g.recruitConverter(), "mehr passen nicht an die Kanzel")
    }

    @Test
    fun aWeakenedHeroDefects() {
        val g = withPulpit(702)
        val converter = g.spawnCreature(Body.BEKEHRER).apply { x = 12.5f; y = 3.5f }
        val hero = Hero(HeroType.KNAPPE, 13.5f, 3.5f)
        hero.hp = hero.maxHp * 0.2f
        g.heroes += hero
        val dream = g.dream
        val before = g.creatures.size

        g.updateConverters(0.1f)

        assertTrue(!g.heroes.contains(hero), "der Held verlässt die Lichtwacht")
        assertEquals(before + 1, g.creatures.size, "er kämpft jetzt für die Höhle")
        val defected = g.creatures.last()
        assertTrue(defected.defected)
        assertEquals(defected.maxHp * 0.5f, defected.hp, 0.01f)
        assertEquals(1, g.convertEvents)
        assertTrue(g.dream > dream)
        assertEquals(Balance.CONVERT_COOLDOWN, converter.convertTimer)
    }

    @Test
    fun aHealthyHeroStaysAndTheConverterWaits() {
        val g = withPulpit(703)
        val converter = g.spawnCreature(Body.BEKEHRER).apply { x = 12.5f; y = 3.5f }
        g.heroes += Hero(HeroType.SCHILDRITTER, 13.5f, 3.5f)
        g.updateConverters(0.1f)
        assertEquals(1, g.heroes.size, "ein gesunder Held lässt sich nicht bekehren")
        assertEquals(0, g.convertEvents)
        assertEquals(0f, converter.convertTimer, 0.01f)

        // Und außer Reichweite passiert ebenfalls nichts.
        val far = Hero(HeroType.KNAPPE, 30f, 3.5f)
        far.hp = 2f
        g.heroes += far
        g.updateConverters(0.1f)
        assertTrue(g.heroes.contains(far))
    }

    @Test
    fun aSpyStealsTechnologyOrGetsCaught() {
        val g = game(704)
        assertNotNull(g.sendSpy(Faction.ASCHE), "ohne Gesandtschaft kein Spion")

        assertNull(g.placeBuilding(12, 4, BuildingType.GESANDTSCHAFT))
        assertNull(g.spyReady())
        val gold = g.gold
        val essence = g.essence
        val knownBefore = g.techs.size
        assertNull(g.sendSpy(Faction.ASCHE))
        assertEquals(gold - Balance.SPY_GOLD, g.gold, 0.01f)
        assertEquals(essence - Balance.SPY_ESSENCE, g.essence, 0.01f)
        assertEquals(Balance.SPY_COOLDOWN, g.spyCooldown, 0.01f)
        assertEquals(1, g.spiesSent)
        // Entweder ein Diebstahl oder eine gefasste Spionin – beides ist ein Ereignis.
        assertTrue(g.spyEvents + g.spyCaughtEvents == 1)
        assertTrue(g.techs.size == knownBefore || g.techs.size == knownBefore + 1)

        // Der Diebstahl selbst ist deterministisch prüfbar.
        val known = g.techs.size
        val events = g.spyEvents
        val stolen = g.spySteals(Faction.GRAB)
        assertNotNull(stolen)
        assertEquals(known + 1, g.techs.size)
        assertTrue(stolen in g.techs)
        assertEquals(events + 1, g.spyEvents)

        val caught = g.spyCaughtEvents
        val fear = g.fear
        g.spyCaught()
        assertEquals(caught + 1, g.spyCaughtEvents)
        assertEquals(fear + 4f, g.fear, 0.01f)
    }

    @Test
    fun theSpyWaitsAfterAMission() {
        val g = game(705)
        assertNull(g.placeBuilding(12, 4, BuildingType.GESANDTSCHAFT))
        assertNull(g.sendSpy())
        assertNotNull(g.spyReady(), "erst nach der Pause wieder")
        assertEquals(1, g.spiesSent)
    }
}
