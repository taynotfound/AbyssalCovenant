package de.taymaerz.abyssal.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Fraktionen: sieben Einheiten, drei Verbesserungen, Diplomatie, „unter Dach“ und die eigene Falle. */
class FactionTest {
    private val now = 1_800_000_000_000L

    private fun run(g: Game, seconds: Float) {
        var t = 0f
        while (t < seconds) { g.update(0.1f, now); t += 0.1f }
    }

    @Test
    fun everyFactionHasSevenUnitsWithThreeUpgrades() {
        for (f in Faction.entries) {
            val roster = rosterOf(f)
            assertEquals(7, roster.size, "${f.name} sollte sieben Einheiten haben")
            assertTrue(roster.all { it.faction == f && it.roster })
            for (b in roster) {
                val track = UnitUpgrades.of(b)
                assertEquals(3, track.size, "${b.name} braucht drei Verbesserungen")
                assertEquals(listOf(1, 2, 3), track.map { it.stage })
                assertTrue(track.all { it.id in UnitUpgrades.all().map { u -> u.id } })
            }
            // Stufen sind gemischt: je eine Einheit der Stufe 1, 2 und 3 mindestens einmal
            assertEquals(setOf(1, 2, 3), roster.map { it.tier }.toSet(), "${f.name} braucht alle drei Stufen")
        }
    }

    @Test
    fun theBavarianFactionIsPlayable() {
        assertEquals(RoomType.BREZNSTUBE, foodRoomOf(Faction.BAYERN))
        assertEquals(TrapType.BIERFALLE, factionTrapOf(Faction.BAYERN))
        assertEquals(7, rosterOf(Faction.BAYERN).size)
        assertTrue(BuildingType.entries.any { it.faction == Faction.BAYERN })
        val g = Game(78)
        assertNull(g.chooseFaction(Faction.BAYERN))
        assertEquals(Faction.BAYERN, g.faction)
        assertTrue(g.creatures.filter { !it.isHerald }.all { it.body.faction == Faction.BAYERN })
    }

    @Test
    fun everyFactionTellsItsOwnStory() {
        val all = Faction.entries.map { it.story }
        assertEquals(all.size, all.toSet().size)
        assertTrue(all.all { it.length in 200..700 && "|" !in it })
    }

    @Test
    fun noFactionIsCalledSomethingWesen() {
        assertTrue(Faction.entries.none { it.label.contains("wesen", ignoreCase = true) })
        assertEquals(Faction.entries.size, Faction.entries.map { it.label }.toSet().size)
    }

    @Test
    fun scarabDynastyChargesAFeeAndPuddlingsGetAngry() {
        fun goldFor(f: Faction): Float {
            val g = Game(79); g.chooseFaction(f); g.gold = 10f
            val h = Hero(HeroType.KNAPPE, g.heartX + 0.5f, g.heartY - 3.5f).also { it.hp = 1f }
            g.heroes += h; g.hurtHero(h, 50f, DamageType.HIEB); return g.gold
        }
        assertEquals(6f, goldFor(Faction.AEGYPTEN) - goldFor(Faction.BUND), 0.01f)
        val g = Game(80); g.chooseFaction(Faction.PFUETZLINGE)
        val a = g.spawnCreature(Body.PFUE_KAULQUAPPE); val b = g.spawnCreature(Body.PFUE_AXOLOTL); b.x = a.x + 1f; b.y = a.y
        g.mournFallen(a)
        assertTrue(b.mind.rage > 0f)
    }

    @Test
    fun thePawRealmAdoptsSomeOfItsEnemies() {
        val g = Game(79)
        assertNull(g.chooseFaction(Faction.PFOTENREICH))
        assertEquals(RoomType.LECKERLIKUECHE, foodRoomOf(Faction.PFOTENREICH))
        assertEquals(TrapType.LEINENGEWIRR, factionTrapOf(Faction.PFOTENREICH))
        assertEquals(7, rosterOf(Faction.PFOTENREICH).size)
        repeat(400) {
            val h = Hero(HeroType.entries[0], g.heartX.toFloat(), g.heartY - 3f)
            g.heroes += h; g.hurtHero(h, 1e6f, DamageType.HIEB)
        }
        assertEquals(MAX_PETS, g.creatures.count { it.body == Body.PFOT_MENSCH })
    }

    @Test
    fun theLatinAmericanFactionIsPlayable() {
        assertEquals(31, Faction.entries.size)
        assertEquals(RoomType.MAISFELD, foodRoomOf(Faction.LATEINAMERIKA))
        assertEquals(TrapType.JAGUARFALLE, factionTrapOf(Faction.LATEINAMERIKA))
        assertEquals(7, rosterOf(Faction.LATEINAMERIKA).size)
        assertTrue(BuildingType.entries.any { it.faction == Faction.LATEINAMERIKA })
        val g = Game(77)
        assertNull(g.chooseFaction(Faction.LATEINAMERIKA))
        assertEquals(Faction.LATEINAMERIKA, g.faction)
        assertTrue(g.creatures.filter { !it.isHerald }.all { it.body.faction == Faction.LATEINAMERIKA })
    }

    @Test
    fun choosingAFactionReplacesTheStartingCreatures() {
        val g = Game(40)
        assertNull(g.chooseFaction(Faction.ASCHE))
        assertTrue(g.factionChosen)
        assertEquals(Faction.ASCHE, g.faction)
        assertEquals(2, g.creatures.count { !it.isHerald })
        assertTrue(g.creatures.filter { !it.isHerald }.all { it.body.faction == Faction.ASCHE })
        assertNotNull(g.champion)
        assertEquals(1, g.broodBody.tier)
        assertEquals(Faction.ASCHE, g.broodBody.faction)
        // Nur einmal wählbar
        assertNotNull(g.chooseFaction(Faction.GRAB))
        assertEquals(Faction.ASCHE, g.faction)
    }

    @Test
    fun unitsNeedResearchAndTheRightBuilding() {
        val g = Game(41)
        g.chooseFaction(Faction.BUND)
        val hound = Body.GRUBENHUND
        assertFalse(g.unitUnlocked(hound))
        g.techs += Tech.FALLENBAU
        assertFalse(g.unitUnlocked(hound), "ohne Musterhalle bleibt die Einheit gesperrt")
        g.building[g.idx(13, 32)] = BuildingType.MUSTERUNG.ordinal
        assertTrue(g.unitUnlocked(hound))
        // Einheiten anderer Fraktionen bleiben fremd
        assertFalse(g.unitUnlocked(Body.GLUTLING))
    }

    @Test
    fun upgradesApplyToExistingAndNewCreatures() {
        val g = Game(42)
        g.chooseFaction(Faction.BUND)
        g.basalt = 500f; g.gold = 500f; g.essence = 500f
        val c = g.creatures.first()
        val hp0 = c.maxHp; val dmg0 = c.attack
        val u1 = UnitUpgrades.of(Body.ROTZAHN)[0]
        assertNull(g.buyUpgrade(u1))
        assertTrue(c.maxHp > hp0 * 1.1f)
        assertEquals(hp0 * 1.15f, c.maxHp, 0.01f)
        // Stufe 2 braucht die Forschung der Einheit
        val u2 = UnitUpgrades.of(Body.ROTZAHN)[1]
        assertNotNull(g.buyUpgrade(u2))
        g.techs += Tech.FALLENBAU
        assertNull(g.buyUpgrade(u2))
        assertTrue(c.attack > dmg0 * 1.1f)
        // Einheiten der zweiten Stufe brauchen zusätzlich die Musterhalle
        assertFalse(g.unitUnlocked(Body.GRUBENHUND))
        g.building[g.idx(13, 32)] = BuildingType.MUSTERUNG.ordinal
        assertTrue(g.unitUnlocked(Body.GRUBENHUND))
        // Neue Kreatur erbt die Verbesserungen
        val fresh = g.spawnCreature(Body.ROTZAHN)
        assertEquals(c.maxHp, fresh.maxHp, 0.01f)
        assertEquals(c.attack, fresh.attack, 0.01f)
        // Dreimal kaufen geht nicht
        assertNotNull(g.buyUpgrade(u1))
    }

    @Test
    fun diplomacyNeedsAnEmbassyAndBuysForeignNumbers() {
        val g = Game(43)
        g.chooseFaction(Faction.ASCHE)
        g.gold = 500f; g.essence = 200f; g.basalt = 500f
        for (y in 33..35) for (x in 10..12) g.paintRoom(x, y, RoomType.GLUTGARTEN)
        assertTrue(g.foodRate() > 0f)
        val offer = Diplomacy.byKey("bund_korn")!!
        assertFalse(g.embassyBuilt())
        assertNotNull(g.buyPact(offer))
        g.building[g.idx(13, 32)] = BuildingType.GESANDTSCHAFT.ordinal
        assertTrue(g.embassyBuilt())
        val before = g.foodRate()
        assertNull(g.buyPact(offer))
        assertTrue(g.foodRate() > before * 1.1f, "gekaufte Pilzzucht sollte mehr Nahrung bringen")
        // Eigene Technologie ist nicht kaufbar
        val own = Diplomacy.offers.first { it.faction == Faction.ASCHE }
        assertNotNull(g.buyPact(own))
    }

    @Test
    fun roomsAndTrapsBelongToTheirFaction() {
        val g = Game(44)
        g.chooseFaction(Faction.BUND)
        g.basalt = 300f; g.gold = 300f
        assertNotNull(g.paintRoom(10, 33, RoomType.GLUTGARTEN))
        assertEquals(0, g.roomTiles(RoomType.GLUTGARTEN))
        g.techs += Tech.FALLENBAU
        g.room[g.idx(10, 33)] = RoomType.WERKSTATT.ordinal
        assertNotNull(g.placeTrap(10, 33, TrapType.BRANDFELD))
        val h = Game(45)
        h.chooseFaction(Faction.ASCHE)
        h.basalt = 300f; h.gold = 300f
        assertNull(h.paintRoom(10, 33, RoomType.GLUTGARTEN))
        assertTrue(h.roomTiles(RoomType.GLUTGARTEN) > 0)
        // Eigene Nahrung zählt für die Produktion
        assertTrue(h.foodRate() > 0f)
    }

    @Test
    fun everyFactionHasItsOwnFoodRoomAndTrap() {
        for (f in Faction.entries) {
            assertEquals(f, foodRoomOf(f).faction, "${f.name} braucht einen eigenen Nahrungsraum")
            assertEquals(f, factionTrapOf(f).faction, "${f.name} braucht eine eigene Falle")
        }
        assertEquals(Faction.entries.size, RoomType.entries.mapNotNull { it.faction }.toSet().size)
        assertEquals(Faction.entries.size, TrapType.entries.mapNotNull { it.faction }.toSet().size)
    }

    @Test
    fun creaturesUnderARoofCannotBeReached() {
        val g = Game(46)
        val c = g.creatures.first()
        // Freies Gangfeld: nicht geschützt
        g.tiles[g.idx(12, 3)] = Tile.FLOOR
        c.x = 12.5f; c.y = 3.5f
        assertFalse(g.sheltered(c))
        // Raumfeld: unter Dach
        g.room[g.idx(12, 3)] = RoomType.BRUT.ordinal
        assertTrue(g.sheltered(c))
        // Verwundete sind nie „unter Dach“
        c.state = CreatureState.VERWUNDET
        assertFalse(g.sheltered(c))
    }

    @Test
    fun silenceDampensHeroHealing() {
        val g = Game(47)
        g.chooseFaction(Faction.GRAB)
        assertEquals(1f, g.heroHealFactor, 0.001f)
        g.factionMeter = 50f
        assertTrue(g.heroHealFactor < 0.85f)
        g.pacts += "grab_stille"
        assertTrue(g.heroHealFactor < 0.7f)
    }

    @Test
    fun emberFadesAndSilenceGrows() {
        val a = Game(48)
        a.chooseFaction(Faction.ASCHE)
        a.factionMeter = 60f
        run(a, 5f)
        assertTrue(a.factionMeter < 60f, "Glut sollte verklingen")
        assertEquals(a.factionMeter, a.factionPower, 0.001f)

        val s = Game(51)
        s.chooseFaction(Faction.GRAB)
        s.startWave()
        s.factionMeter = 10f
        run(s, 6f)
        assertTrue(s.factionMeter > 10f, "Stille sollte in einer Welle wachsen")
        assertEquals(s.factionMeter, s.factionPower, 0.001f)
    }

    @Test
    fun siegeUnitsExistForEveryFaction() {
        for (f in Faction.entries) {
            val sieges = rosterOf(f).filter { it.stats.role == Role.BELAGERER }
            assertTrue(sieges.isNotEmpty(), "${f.name} braucht einen Belagerer")
            // Rammbock und Elefant arbeiten aus der Nähe, alle brechen Reihen oder Mauern.
            assertTrue(sieges.all { Power.FLAECHE in it.powers || Power.MAUERBRECHER in it.powers })
            assertTrue(sieges.all { it.tier == 3 })
        }
    }

    @Test
    fun saveKeepsFactionUpgradesAndPacts() {
        val g = Game(49)
        g.chooseFaction(Faction.GRAB)
        g.basalt = 500f; g.gold = 500f; g.essence = 500f
        g.buyUpgrade(UnitUpgrades.of(Body.GRUFTWaechter)[0])
        g.factionMeter = 33f
        g.pacts += "asche_glut"
        val (l, _) = SaveGame.load(SaveGame.save(g, now))
        assertEquals(Faction.GRAB, l.faction)
        assertTrue(l.factionChosen)
        assertEquals(33f, l.factionMeter)
        assertEquals(1, l.upgradeLevel(Body.GRUFTWaechter))
        assertTrue("asche_glut" in l.pacts)
        assertEquals(g.creatures.first().maxHp, l.creatures.first().maxHp, 0.01f)
        assertEquals(Faction.GRAB, l.broodBody.faction)
    }

    @Test
    fun newEventsFire() {
        val g = Game(50)
        g.day = 3; g.gold = 500f
        g.waveIndex = 2
        g.eventsSeen += listOf("ueberlaeufer", "spitzel", "erdbeben") + Animal.events.map { it.key }
        run(g, 55f)
        assertEquals("soeldner", g.pendingEvent)
        val n = g.creatures.size
        assertNull(g.choose(0))
        assertEquals(n + 2, g.creatures.size)
        assertTrue(g.creatures.takeLast(2).all { it.body.faction != g.faction })
    }
}
