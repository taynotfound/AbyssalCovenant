package de.taymaerz.abyssal.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Forschungsbaum, Beliebtheit und Wehr (Mauern, Tore, Geschütze, Graben, Pech). */
class DefensesTest {
    private val now = 1_800_000_000_000L

    private fun game(seed: Long, faction: Faction = Faction.BUND): Game {
        val g = Game(seed)
        g.chooseFaction(faction)
        g.basalt = 5000f; g.gold = 5000f
        for (y in 3..9) for (x in 10..14) g.tiles[g.idx(x, y)] = Tile.FLOOR
        return g
    }

    private fun run(g: Game, seconds: Float) { var t = 0f; while (t < seconds) { g.update(0.1f, now); t += 0.1f } }

    // ---------- Forschung ----------

    @Test
    fun theTreeIsBigAndEveryPrerequisiteComesEarlier() {
        assertTrue(Tech.entries.size >= 50, "ein großer Baum")
        for (t in Tech.entries) {
            assertTrue(t.tier in 1..6, "${t.name} hat eine Ära")
            assertTrue(t.branchIndex >= 0, "${t.name} hat einen Ast")
            t.requires?.let { assertTrue(it.tier <= t.tier, "${t.name}: Voraussetzung liegt nicht später") }
            t.requires2?.let { assertTrue(it.tier <= t.tier, "${t.name}: zweite Voraussetzung liegt nicht später") }
        }
        // Jeder Strang ist für genau sein System da.
        for (s in FactionSystem.entries) assertTrue(Tech.entries.count { it.system == s } >= 4)
    }

    @Test
    fun deepErasNeedSealsAndStrandsBelongToTheirFaction() {
        val g = game(1)
        g.research = 99999f
        // Der Strang der Glut ist nichts für den Bund (Stimmung).
        assertFalse(g.techAvailable(Tech.GLUTSCHUEREN))
        assertTrue(g.techAvailable(Tech.GEMEINSCHAFTSMAHL))
        assertNotNull(g.learn(Tech.GLUTSCHUEREN))
        // Ära 4 ist versiegelt, bis genug Wellen geschlagen sind.
        g.techs += listOf(Tech.SPITZHACKE, Tech.STOLLENBAU, Tech.TIEFENADER)
        assertFalse(g.canResearch(Tech.ERZSCHMELZE))
        assertTrue(g.techLock(Tech.ERZSCHMELZE)!!.contains("Siegel") || g.techLock(Tech.ERZSCHMELZE)!!.contains("Seal"))
        g.waveIndex = g.sealWaves(4)
        assertNull(g.learn(Tech.ERZSCHMELZE))
        // Querverbindung: Der Tiefenbohrer braucht beide Wege.
        g.waveIndex = g.sealWaves(5)
        assertFalse(g.canResearch(Tech.TIEFENBOHRER))
        g.techs += Tech.STUETZBALKEN
        assertTrue(g.canResearch(Tech.TIEFENBOHRER))
    }

    @Test
    fun researchEffectsAddUp() {
        val g = game(2)
        val before = g.digSeconds()
        g.techs += Tech.STUETZBALKEN
        assertTrue(g.digSeconds() < before, "Stützbalken: schneller graben")
        val cap0 = g.mods.followerCap; val pop0 = g.mods.popularity
        g.techs += Tech.FESTTAGE
        assertEquals(cap0 + 4, g.mods.followerCap)
        assertEquals(pop0 + 2f, g.mods.popularity, 0.01f)
    }

    @Test
    fun theTechnologyVictoryOnlyCountsYourOwnStrand() {
        val g = game(3)
        g.techs += Tech.entries.filter { g.techAvailable(it) }.dropLast(1)
        g.research = 99999f
        g.waveIndex = g.waveCount
        assertFalse(g.victory)
        val last = Tech.entries.last { g.techAvailable(it) }
        g.techs.remove(last)
        g.techs += Tech.entries.filter { g.techAvailable(it) && it != last }
        assertNull(g.learn(last))
        assertTrue(g.victory, "alle eigenen Forschungen – ohne die fremden Stränge")
    }

    // ---------- Beliebtheit ----------

    @Test
    fun cruelRulersLoseTheirFlock() {
        val g = game(4)
        g.ration = Ration.KEINE; g.tithe = Tithe.HOCH
        assertTrue(g.popularityTrend() < -10f)
        val f0 = g.followers
        run(g, 120f)
        assertTrue(g.popularity < Popularity.LEAVE_AT, "Beliebtheit fällt")
        assertTrue(g.followers < f0, "Anhänger laufen davon")
    }

    @Test
    fun generousRulersGrow() {
        val g = game(5)
        g.food = 99999f
        g.ration = Ration.REICHLICH; g.tithe = Tithe.KEINER
        assertTrue(g.popularityTrend() > 5f)
        run(g, 60f)
        assertTrue(g.popularity > 60f)
    }

    @Test
    fun lavishRationsAndCruelTithesNeedResearch() {
        val g = game(6)
        assertNotNull(g.rationLock(Ration.UEPPIG))
        assertNotNull(g.titheLock(Tithe.GRAUSAM))
        g.techs += Tech.SPEISEKAMMER
        assertNull(g.rationLock(Ration.UEPPIG))
        // Ohne Forschung fällt der Satz zurück.
        g.tithe = Tithe.GRAUSAM
        run(g, 1.1f)
        assertEquals(Tithe.HOCH, g.tithe)
    }

    @Test
    fun popularitySurvivesSaving() {
        val g = game(7)
        g.popularity = 77f
        val (l, _) = SaveGame.load(SaveGame.save(g, now))
        assertEquals(77f, l.popularity, 0.01f)
    }

    // ---------- Wehr ----------

    @Test
    fun wallsNeedResearchAndHoldLong() {
        val g = game(8)
        assertNotNull(g.placeBuilding(12, 5, BuildingType.PFAHLWERK))
        g.techs += Tech.PFAHLBAU
        assertNull(g.placeBuilding(12, 5, BuildingType.PFAHLWERK))
        val i = g.idx(12, 5)
        assertEquals(260f, g.structureMax(i), 0.01f)
        g.techs += Tech.MAUERWERK
        assertEquals(260f * 1.15f, g.structureMax(i), 0.01f)
        // Mauern blähen die Anhängerzahl nicht auf.
        val cap = g.followerCap
        g.placeWallLine(10, 7, 14, 7, BuildingType.PFAHLWERK)
        assertEquals(cap, g.followerCap)
    }

    @Test
    fun aWallLineFillsEveryFreeTile() {
        val g = game(9)
        g.techs += Tech.PFAHLBAU
        val (n, err) = g.placeWallLine(10, 4, 14, 4, BuildingType.PFAHLWERK)
        assertNull(err)
        assertEquals(5, n)
        for (x in 10..14) assertEquals(BuildingType.PFAHLWERK.ordinal, g.building[g.idx(x, 4)])
        assertEquals(listOf(0 to 0, 1 to 1, 2 to 2), wallLine(0, 0, 2, 2))
    }

    @Test
    fun heroesBatterAWallBeforeTheyPass() {
        val g = game(10)
        g.techs += Tech.PFAHLBAU
        assertNull(g.placeBuilding(12, 6, BuildingType.PFAHLWERK))
        val h = Hero(HeroType.KNAPPE, 12.5f, 5.5f)
        g.heroes += h
        run(g, 3f)
        assertTrue(g.structureHp[g.idx(12, 6)] < g.structureMax(g.idx(12, 6)), "der Held schlägt auf die Mauer ein")
    }

    @Test
    fun theBoltThrowerHitsFromAfar() {
        val g = game(11)
        g.techs += listOf(Tech.PFAHLBAU, Tech.GESCHUETZBAU)
        assertNull(g.placeBuilding(10, 9, BuildingType.SPEERSCHLEUDER))
        val h = Hero(HeroType.SCHILDRITTER, 14.5f, 4.5f)
        g.heroes += h
        val hp0 = h.hp
        repeat(4) { g.updateEngines(0.3f) }
        assertTrue(h.hp < hp0, "getroffen aus ${g.dist(10.5f, 9.5f, h.x, h.y)} Feldern")
    }

    @Test
    fun theRockHurlerHitsGroupsAndStuns() {
        val g = game(12)
        g.techs += listOf(Tech.PFAHLBAU, Tech.GESCHUETZBAU, Tech.MAUERWERK, Tech.WURFMASCHINEN)
        assertNull(g.placeBuilding(10, 9, BuildingType.STEINWERFER))
        val a = Hero(HeroType.SCHILDRITTER, 13.5f, 4.5f); val b = Hero(HeroType.SCHILDRITTER, 14f, 4.6f)
        g.heroes += listOf(a, b)
        repeat(3) { g.updateEngines(0.3f) }
        assertTrue(a.hp < a.maxHp && b.hp < b.maxHp, "beide getroffen")
        assertTrue(a.stun > 0f)
    }

    @Test
    fun heroesWadingAMoatCannotStrike() {
        val g = game(13)
        g.techs += listOf(Tech.PFAHLBAU, Tech.MAUERWERK, Tech.TORBAU, Tech.GRABENBAU)
        assertNull(g.placeBuilding(12, 5, BuildingType.WASSERGRABEN))
        val h = Hero(HeroType.KNAPPE, 12.5f, 5.5f)
        g.heroes += h
        g.updateEngines(0.3f)
        assertTrue(h.cooldown > 0f && h.slow > 0f)
        // Den Graben schlagen sie nicht ein.
        assertEquals(-1, g.structureTarget(g.idx(12, 4), 2f).takeIf { it == g.idx(12, 5) } ?: -1)
    }

    @Test
    fun aFireBasketSetsThePitchAlight() {
        fun pour(brazier: Boolean): Hero {
            val g = game(14)
            g.techs += listOf(Tech.PFAHLBAU, Tech.GESCHUETZBAU, Tech.PECHSIEDEREI)
            assertNull(g.placeBuilding(12, 5, BuildingType.PECHKESSEL))
            if (brazier) assertNull(g.placeBuilding(10, 5, BuildingType.FEUERBECKEN))
            val h = Hero(HeroType.SCHILDRITTER, 12.5f, 6.5f)
            g.heroes += h
            g.updateEngines(0.3f)
            return h
        }
        val cold = pour(false); val hot = pour(true)
        assertTrue(cold.hp < cold.maxHp && cold.burn <= 0f)
        assertTrue(hot.hp < cold.hp && hot.burn > 0f, "brennendes Pech trifft härter")
    }

    @Test
    fun defendersOnTheWallFightFromCover() {
        val g = game(15)
        g.techs += Tech.PFAHLBAU
        assertNull(g.placeBuilding(12, 5, BuildingType.PFAHLWERK))
        val c = g.creatures.first { !it.isHerald }
        c.x = 12.5f; c.y = 6.5f
        val r0 = c.range
        g.heroes += Hero(HeroType.KNAPPE, 2.5f, 2.5f)
        g.updateEngines(0.3f)
        if (c.fighting) {
            assertTrue(c.onWall)
            assertEquals(r0 + Defenses.WALL_RANGE, c.range, 0.01f)
        }
    }

    @Test
    fun enginesUpgradeAndKeepTheirLevelInSaves() {
        val g = game(16)
        g.techs += listOf(Tech.PFAHLBAU, Tech.GESCHUETZBAU)
        assertNull(g.placeBuilding(12, 5, BuildingType.SPEERSCHLEUDER))
        val i = g.idx(12, 5)
        val hp0 = g.structureMax(i)
        assertNull(g.upgradeEngine(i))
        assertNull(g.upgradeEngine(i))
        assertEquals(2, g.engineLevel[i])
        assertTrue(g.structureMax(i) > hp0)
        assertNull(g.upgradeEngine(i))
        assertNotNull(g.upgradeEngine(i), "höchstens drei Stufen")
        val (l, _) = SaveGame.load(SaveGame.save(g, now))
        assertEquals(3, l.engineLevel[i])
        assertEquals(l.structureMax(i), l.structureHp[i], 0.01f)
    }
}
