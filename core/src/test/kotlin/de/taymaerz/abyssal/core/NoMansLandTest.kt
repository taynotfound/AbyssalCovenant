package de.taymaerz.abyssal.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class NoMansLandTest {
    private fun zoneTiles(g: Game, zone: PvpLayout.Zone) = g.tiles.indices.filter { g.pvp!!.zone(it % g.W, it / g.W) == zone }

    @Test
    fun borderStoneSplitsButEveryoneStaysConnected() {
        for (n in 2..4) {
            val g = Game(100L + n, pvpPlayers = n)
            assertTrue(g.tiles.count { it == Tile.GRENZE } > 50, "zu wenig Grenzgestein")
            // Grenzgestein nur im Niemandsland, mit Abstand zu den Zonen.
            for (i in g.tiles.indices) if (g.tiles[i] == Tile.GRENZE) assertTrue(g.noMansLand(i))
            assertTrue(!Tile.GRENZE.diggable && !g.walkable(g.tiles.indexOfFirst { it == Tile.GRENZE }))
            // Jeder Herzstein erreicht jeden anderen, wenn man Fels gräbt.
            val w = g.W
            fun passable(i: Int) = g.tiles[i] !in setOf(Tile.HARD, Tile.GRENZE, Tile.WASSER, Tile.NEUTRUM)
            val hearts = g.pvp!!.territories.map { g.idx(it.x0 + Game.HEART_X, it.y0 + Game.HEART_Y - 2) }
            val seen = BooleanArray(g.tiles.size); val q = ArrayDeque(listOf(hearts[0])); seen[hearts[0]] = true
            while (q.isNotEmpty()) { val i = q.removeFirst(); for (j in intArrayOf(i + 1, i - 1, i + w, i - w)) if (!seen[j] && passable(j)) { seen[j] = true; q += j } }
            assertTrue(hearts.all { seen[it] }, "Spieler $n: nicht alle verbunden")
        }
    }

    @Test
    fun noMansLandIsRichAndSlowToDig() {
        val g = Game(7, pvpPlayers = 2)
        fun density(zone: PvpLayout.Zone): Float {
            val t = zoneTiles(g, zone)
            return t.count { g.tiles[it] == Tile.GOLD || g.tiles[it] == Tile.CRYSTAL }.toFloat() / t.size
        }
        assertTrue(density(PvpLayout.Zone.NIEMANDSLAND) > 2.5f * density(PvpLayout.Zone.OWN), "${density(PvpLayout.Zone.NIEMANDSLAND)} vs ${density(PvpLayout.Zone.OWN)}")
        // Graben: erlaubt, aber zehnmal so langsam; bauen verboten.
        val i = zoneTiles(g, PvpLayout.Zone.NIEMANDSLAND).first { g.tiles[it] == Tile.ROCK }
        g.setDigMark(i % g.W, i / g.W, true)
        assertTrue(g.digMark[i])
        g.tiles[i] = Tile.FLOOR
        assertNotNull(g.paintRoom(i % g.W, i / g.W, RoomType.SCHATZ))
        assertEquals(10f, NoMansLand.DIG)
    }

    @Test
    fun beastsAndSitesWaitInNoMansLand() {
        val g = Game(31, pvpPlayers = 3)
        assertEquals(3 * 2 + 2, g.beasts.size)
        assertEquals(3 * 3 + 3, g.sites.size)
        for (b in g.beasts) { assertTrue(g.noMansLand(b.x, b.y)); assertEquals(Tile.FLOOR, g.tiles[g.idx(b.x, b.y)]) }
        for (s in g.sites) { assertTrue(g.noMansLand(s.x, s.y)); assertTrue(!s.found) }
        // Alle zehn Arten von Fundorten kommen vor.
        assertEquals(SiteKind.entries.toSet(), g.sites.map { it.kind }.toSet())
    }

    @Test
    fun diggingNextToASiteDiscoversIt() {
        val g = Game(32, pvpPlayers = 2)
        val s = g.sites.first()
        g.tiles[g.idx(s.x + 1, s.y)] = Tile.FLOOR
        g.update(0.1f, 0L)
        assertTrue(s.found)
        assertEquals(Tile.FLOOR, g.tiles[g.idx(s.x, s.y)])
        assertTrue(g.cards.any { it.title.contains(s.kind.label) })
    }

    @Test
    fun sitesHaveMassiveConsequences() {
        fun at(kind: SiteKind): Pair<Game, Site> {
            val g = Game(33, pvpPlayers = 4)
            g.chooseFaction(Faction.BUND)
            val s = g.sites.first { it.kind == kind }
            s.found = true
            return g to s
        }
        // Höllenportal offen: Essenz und Furcht, aber Dämonen.
        at(SiteKind.HOELLENPORTAL).let { (g, s) ->
            assertNull(g.resolveSite(s, 0)); assertTrue(g.noMans.portalOpen)
            val heroes = g.heroes.size
            g.newDay(); g.newDay()
            assertTrue(g.heroes.size >= heroes + 2, "Dämonen steigen herauf")
            assertNotNull(g.resolveSite(s, 1), "nur einmal")
        }
        // Zwischenebene: dauerhaft mehr Forschung.
        at(SiteKind.ZWISCHENEBENE).let { (g, s) ->
            val before = g.researchRate()
            assertNull(g.resolveSite(s, 0))
            assertEquals(before * 1.25f, g.researchRate(), 0.0001f)
        }
        // Yggdrasil abgelehnt: drei Riesen greifen an.
        at(SiteKind.YGGDRASIL).let { (g, s) ->
            assertNull(g.resolveSite(s, 1))
            assertEquals(3, g.heroes.count { it.type == HeroType.PALADIN && it.maxHp > HeroType.PALADIN.stats.hp * 2 })
        }
        // Eis: Auftauen bringt einen Verbündeten oder ein Ungeheuer.
        at(SiteKind.MAMMUT).let { (g, s) ->
            val c = g.creatures.size; val b = g.beasts.size
            assertNull(g.resolveSite(s, 0))
            assertTrue(g.creatures.size == c + 1 || g.beasts.size == b + 1)
        }
        // Bodenloses Loch: eine Zelle steigt hinab und kommt zurück.
        at(SiteKind.LOCH).let { (g, s) ->
            val team = g.creatures.filter { it.available && !it.isHerald }.take(2)
            assertNull(g.resolveSite(s, 0, team))
            assertTrue(team.all { it.state == CreatureState.EXPEDITION })
            repeat(1850) { g.update(0.1f, 0L) }
            assertTrue(s.resolved)
            assertTrue(g.creatures.filter { it in team }.all { it.state == CreatureState.AKTIV })
        }
    }

    @Test
    fun beastsBiteAndCanBeSlain() {
        val g = Game(34, pvpPlayers = 2)
        g.chooseFaction(Faction.BUND)
        val b = g.beasts.first()
        val c = g.creatures.first { !it.isHerald }
        c.x = b.x + 1.5f; c.y = b.y + 0.5f
        val hp = c.hp
        g.update(0.1f, 0L)
        assertTrue(c.hp < hp, "das Wesen verteidigt seinen Hort")
        // Ein starker Trupp bezwingt es (früher oder später).
        val team = g.creatures.filter { !it.isHerald }.take(2)
        team.forEach { it.xp = 1_000_000f }
        var day = 0
        while (b.alive && day < 40) {
            g.day = 100 + day++
            team.forEach { it.state = CreatureState.AKTIV; it.injuredUntilMs = 0 }
            g.assaultBeast(b, team, 0L)
        }
        assertTrue(!b.alive)
        assertNotNull(g.assaultBeast(b, team, 0L))
    }
}
