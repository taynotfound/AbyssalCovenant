package de.taymaerz.abyssal.core

import org.json.JSONObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Etappe 4: Werft, Wasserbrutplatz, Brücke, Straße, Markt, Taverne, Söldnergilde. */
class WorksTest {
    private val now = 1_800_000_000_000L

    /** Ein freies Gangfeld (x, y) mit tiefem Wasser rechts daneben (x + 1, y). */
    private fun shore(g: Game): Pair<Int, Int> {
        for (y in g.heartY - 6..g.heartY + 6) for (x in g.heartX - 8..g.heartX + 6) {
            if (!g.inside(x, y) || !g.inside(x + 1, y) || !g.own(x, y) || !g.own(x + 1, y)) continue
            val i = g.idx(x, y); val j = g.idx(x + 1, y)
            if (g.room[i] >= 0 || g.room[j] >= 0 || g.building[i] >= 0 || g.building[j] >= 0) continue
            if (x == g.heartX || x + 1 == g.heartX) continue
            g.tiles[i] = Tile.FLOOR
            g.tiles[j] = Tile.WASSER
            return x to y
        }
        error("kein Ufer gefunden")
    }

    private fun freeFloor(g: Game, avoid: Set<Int> = emptySet()): Pair<Int, Int> {
        for (y in g.heartY - 6..g.heartY + 6) for (x in g.heartX - 8..g.heartX + 8) {
            if (!g.inside(x, y) || !g.own(x, y)) continue
            val i = g.idx(x, y)
            if (i in avoid || g.room[i] >= 0 || g.building[i] >= 0 || (x == g.heartX && y == g.heartY)) continue
            if (g.tiles[i] == Tile.FLOOR) return x to y
        }
        error("kein Gang")
    }

    @Test
    fun shipyardNeedsWaterAndBuildsShips() {
        val g = Game(401)
        g.gold = 1500f; g.basalt = 1500f
        val (x, y) = shore(g)
        val dry = freeFloor(g, setOf(g.idx(x, y)))
        // Ohne Wasser daneben (falls dort keins ist) wird abgelehnt.
        if (listOf(-1 to 0, 1 to 0, 0 to -1, 0 to 1).none { (dx, dy) -> g.inside(dry.first + dx, dry.second + dy) && g.tiles[g.idx(dry.first + dx, dry.second + dy)] == Tile.WASSER })
            assertNotNull(g.placeBuilding(dry.first, dry.second, BuildingType.WERFT))
        assertNotNull(g.buildShip(ShipType.FISCHERBOOT), "ohne Werft kein Schiff")
        assertNull(g.placeBuilding(x, y, BuildingType.WERFT))
        assertEquals(Works.SHIPS_PER_YARD, g.shipCap)
        repeat(Works.SHIPS_PER_YARD) { assertNull(g.buildShip(ShipType.FISCHERBOOT)) }
        assertNotNull(g.buildShip(ShipType.FISCHERBOOT), "Hafen voll")
        assertEquals(Works.SHIPS_PER_YARD, g.shipCount)
    }

    @Test
    fun bridgeMakesWaterWalkableAndRoadsSpeedUp() {
        val g = Game(402)
        g.gold = 500f; g.basalt = 500f
        val (x, y) = shore(g)
        assertNotNull(g.placeBuilding(x, y, BuildingType.BRUECKE), "Brücke nur auf Wasser")
        assertFalse(g.walkable(x + 1, y))
        assertNull(g.placeBuilding(x + 1, y, BuildingType.BRUECKE))
        assertEquals(Tile.BRUECKE, g.tiles[g.idx(x + 1, y)])
        assertTrue(g.walkable(x + 1, y))
        assertNull(g.placeBuilding(x + 1, y, BuildingType.STRASSE), "Straße auf der Brücke")
        assertTrue(g.road[g.idx(x + 1, y)])
        assertTrue(g.road[g.idx(x, y)], "Straßen sind drei Felder breit: das Ufer daneben gehört dazu")
        assertNotNull(g.placeBuilding(x + 1, y, BuildingType.STRASSE), "keine zweite Straße")
        assertTrue(g.onRoad(x + 0.5f, y + 0.5f))
        // Straße und Brücke überleben das Speichern.
        val back = SaveGame.load(SaveGame.save(g, now)).first
        assertTrue(back.road[back.idx(x, y)])
        assertEquals(Tile.BRUECKE, back.tiles[back.idx(x + 1, y)])
    }

    @Test
    fun pathsAreThreeTilesWide() {
        val g = Game(409)
        val x = g.heartX - 4; val y = g.heartY - 3
        for (yy in y - 1..y + 1) for (xx in x - 1..x + 1) g.tiles[g.idx(xx, yy)] = Tile.ROCK
        g.markPath(x, y, true)
        var n = 0
        for (yy in y - 1..y + 1) for (xx in x - 1..x + 1) if (g.digMark[g.idx(xx, yy)]) n++
        assertEquals(9, n, "eine Markierung, ein 3×3-Block")
        g.markPath(x, y, false)
        assertFalse(g.digMark[g.idx(x + 1, y + 1)])
    }

    @Test
    fun marketBuysAndSellsWithASpread() {
        val g = Game(403)
        g.gold = 250f; g.basalt = 200f
        assertNotNull(g.trade(Ware.BASALT, 10, buy = false), "ohne Markt kein Handel")
        val (x, y) = freeFloor(g)
        assertNull(g.placeBuilding(x, y, BuildingType.MARKT))
        for (w in Ware.entries) assertTrue(g.buyPrice(w, 100) > g.sellPrice(w, 100), w.name)
        val gold0 = g.gold; val basalt0 = g.basalt
        assertNull(g.trade(Ware.BASALT, 50, buy = false))
        assertEquals(basalt0 - 50f, g.basalt, 0.01f)
        assertTrue(g.gold > gold0)
        val gold1 = g.gold
        assertNull(g.trade(Ware.NAHRUNG, 20, buy = true))
        assertTrue(g.gold < gold1)
        assertNotNull(g.trade(Ware.RELIKT, 5, buy = false), "keine Relikte zum Verkaufen")
    }

    @Test
    fun tavernSellsTheNextWave() {
        val g = Game(404)
        g.gold = 500f; g.basalt = 500f
        assertFalse(g.buyRumour(Rumour.WELLE).first)
        val (x, y) = freeFloor(g)
        assertNull(g.placeBuilding(x, y, BuildingType.TAVERNE))
        val gold0 = g.gold
        val (ok, text) = g.buyRumour(Rumour.WELLE)
        assertTrue(ok, text)
        assertEquals(gold0 - g.rumourPrice(Rumour.WELLE), g.gold, 0.01f)
        assertFalse(g.buyRumour(Rumour.FEINDESLAND).first, "ohne PvP kein Feindesland")
        assertTrue(g.visible(0, 0), "ohne PvP kein Nebel")
    }

    @Test
    fun guildGrowsFromOffersToRaidsToGrand() {
        val g = Game(405)
        g.gold = 5000f; g.basalt = 2000f
        val (x, y) = freeFloor(g)
        assertNull(g.placeBuilding(x, y, BuildingType.SOELDNERGILDE))
        val (x2, y2) = freeFloor(g)
        assertNotNull(g.placeBuilding(x2, y2, BuildingType.SOELDNERGILDE), "nur eine Gilde")
        g.newDay()
        assertEquals(1, g.guild.tier)
        assertEquals(3, g.guildOffers().size)
        val b = g.guildOffers().first()
        assertTrue(g.hirePrice(b) >= b.goldValue * 3, "Söldner sind teuer")
        val n0 = g.creatures.size
        assertNull(g.hireMercenary(b))
        assertEquals(n0 + 1, g.creatures.size)

        g.gold = 1900f // unter dem Goldziel, sonst endet der Lauf mit dem Wirtschaftssieg
        assertNull(g.upgradeGuild())
        assertEquals(2, g.guild.tier)
        assertEquals(13, g.guild.offers.size)
        g.newDay()
        assertNotNull(g.guild.raid, "die prunkvolle Gilde zieht auf Raubzug")

        // Fünfzehn erfolgreiche Raubzüge machen sie groß.
        g.guild.runs = Guild.RUNS_TO_GRAND - 1
        var guard = 0
        while (g.guild.tier < 3 && guard++ < 20) {
            if (g.guild.raid == null) { g.guild.nextRaidDay = 0; g.newDay() }
            runRaid(g)
        }
        assertEquals(3, g.guild.tier)
        assertTrue(g.guild.treasury > 0f, "die Gilde behält ihren Anteil")
        assertEquals(3, g.guild.elite.size)
        assertTrue(g.guild.elite.all { it.tier == 3 })
        val e = g.guild.elite.first()
        assertEquals((e.goldValue * 10 * g.guildPriceFactor).toInt(), g.trainPrice(e))
    }

    @Test
    fun poachingNeedsMorePopularityThanTheTarget() {
        val g = Game(406)
        g.guild.tier = 3
        g.gold = 5000f
        g.renown = 20
        assertTrue(g.reputation >= Guild.HIGH_REPUTATION)
        val t = PoachTarget("rival", "Heerführer", "Feind", g.herald.popularity + 5, 1)
        assertNotNull(g.poachProblem(t), "beliebterer Feind lässt sich nicht abwerben")
        val weak = PoachTarget("rival", "Heerführer", "Feind", g.herald.popularity - 1, 1)
        assertNull(g.poachProblem(weak))
        val big = PoachTarget("rival", "Heerführer", "Feind", 0, 3)
        g.guild.tier = 2
        assertNotNull(g.poachProblem(big), "Gilde zu klein")
        g.guild.tier = 3
        g.renown = 0; g.pacts.clear()
        if (g.reputation < Guild.HIGH_REPUTATION) assertNotNull(g.poachProblem(weak), "Ruf zu niedrig")
    }

    @Test
    fun reputationMakesMercenariesCheaper() {
        val g = Game(407)
        val b = Body.entries.first { it.tier == 2 }
        val before = g.hirePrice(b)
        g.renown = 30
        assertTrue(g.hirePrice(b) < before)
    }

    @Test
    fun worksSurviveSaving() {
        val g = Game(408)
        g.ships[ShipType.GALEERE] = 2
        g.guild.tier = 2; g.guild.runs = 7; g.guild.treasury = 123f
        g.guild.raid = Raid("X").also { r -> r.members += Creature(-1, Body.entries.first { it.tier == 1 }).also { it.x = 3.5f; it.y = 4.5f }; r.phase = RaidPhase.HOME; r.kills = 2 }
        val back = SaveGame.load(SaveGame.save(g, now)).first
        assertEquals(2, back.ships[ShipType.GALEERE])
        assertEquals(2, back.guild.tier)
        assertEquals(7, back.guild.runs)
        assertEquals(123f, back.guild.treasury, 0.5f)
        val r = assertNotNull(back.guild.raid)
        assertEquals(RaidPhase.HOME, r.phase)
        assertEquals(2, r.kills)
        assertEquals(1, r.members.size)
        assertEquals(3.5f, r.members[0].x, 0.01f)
        assertTrue(SaveGame.save(g, now).contains("works"))
    }

    /** Lässt den laufenden Raubzug bis zur Heimkehr laufen; gibt die durchlaufenen Abschnitte zurück. */
    private fun runRaid(g: Game): List<RaidPhase> {
        val seen = mutableListOf<RaidPhase>()
        var t = 0f
        while (g.guild.raid != null && t < 900f) {
            g.guild.raid?.phase?.let { if (seen.lastOrNull() != it) seen += it }
            g.heroes.clear()
            g.update(0.25f, now); t += 0.25f
        }
        return seen
    }

    @Test
    fun raidersMarchOutFightAbroadAndComeHome() {
        val g = Game(410)
        g.gold = 5000f; g.basalt = 2000f
        val (x, y) = freeFloor(g)
        assertNull(g.placeBuilding(x, y, BuildingType.SOELDNERGILDE))
        g.newDay()
        // Schon die einfache Gilde zieht los, mit einem kleinen Trupp.
        assertTrue(assertNotNull(g.guild.raid).members.size in 2..3, "kleiner Trupp der einfachen Gilde")
        g.guild.raid = null
        g.gold = 1900f // unter dem Goldziel, sonst endet der Lauf mit dem Wirtschaftssieg
        assertNull(g.upgradeGuild())
        g.newDay()
        val r = assertNotNull(g.guild.raid)
        assertTrue(r.members.size >= 4, "echte Truppen")
        assertTrue(r.members.none { it in g.creatures }, "Söldner gehören der Gilde, nicht dir")
        val sx = r.members[0].x; val sy = r.members[0].y
        g.update(0.25f, now); g.update(0.25f, now); g.update(0.25f, now); g.update(0.25f, now)
        assertTrue(r.members[0].x != sx || r.members[0].y != sy || r.phase != RaidPhase.OUT, "sie marschieren")
        val before = g.gold + g.guild.treasury
        val phases = runRaid(g)
        assertNull(g.guild.raid, "der Raubzug ist vorbei")
        if (r.members.any { it.hp > 0f }) {
            assertEquals(listOf(RaidPhase.OUT, RaidPhase.AWAY, RaidPhase.HOME), phases)
            if (r.done) assertTrue(g.gold + g.guild.treasury > before, "Beute verteilt")
        }
    }

    @Test
    fun raidersFightHeroesOnTheWay() {
        val g = Game(411)
        g.guild.tier = 2
        g.gold = 0f
        g.creatures.clear()
        val r = Raid("Test")
        val c = Creature(-1, Body.entries.first { it.tier == 3 && it.stats.role == Role.FRONT })
        c.x = g.heartX + 0.5f; c.y = g.heartY - 1.5f; c.hp = c.maxHp; c.xp = 600f
        r.members += c
        g.guild.raid = r
        val h = Hero(HeroType.KNAPPE, c.x + 0.6f, c.y)
        h.hp = 1f
        g.heroes += h
        repeat(20) { g.update(0.1f, now) }
        assertTrue(h !in g.heroes, "der Held fällt")
        assertEquals(1, r.kills)
        assertTrue(r.value > 0f, "sein Marktwert zählt zur Beute")
    }

    @Test
    fun lootIsAShareOfTheMarketValueSplitBetweenPlayerAndGuild() {
        assertEquals(BuildingType.MARKT.gold + BuildingType.MARKT.basalt * Ware.BASALT.value, marketValue(BuildingType.MARKT), 0.01f)
        val g = Game(412)
        g.guild.tier = 2
        val r = Raid("Test")
        r.members += Creature(-1, Body.ROTZAHN).also { it.x = 1f; it.y = 1f }
        r.kills = Raids.KILLS; r.value = 400f; r.phase = RaidPhase.HOME
        g.guild.raid = r
        val gold0 = g.gold; val chest0 = g.guild.treasury
        // Ohne Weg zur Gilde gilt der Trupp als angekommen.
        repeat(4) { g.update(0.25f, now) }
        assertNull(g.guild.raid)
        assertEquals(400f * Guild.LOOT_SHARE * Guild.PLAYER_SHARE, g.gold - gold0, 1f)
        assertEquals(400f * Guild.LOOT_SHARE * (1f - Guild.PLAYER_SHARE), g.guild.treasury - chest0, 0.5f)
    }
}
