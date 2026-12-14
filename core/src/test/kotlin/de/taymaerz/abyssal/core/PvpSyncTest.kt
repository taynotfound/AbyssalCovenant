package de.taymaerz.abyssal.core

import org.json.JSONObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** PvP-Abgleich: Straßen, Niemandsland, Abwerben und Raubzüge zwischen echten Spielern. */
class PvpSyncTest {
    private fun pair(): Pair<Game, Game> = Game(9, pvpPlayers = 2, pvpSeat = 0) to Game(9, pvpPlayers = 2, pvpSeat = 1)

    /** Ein Abgleich in beide Richtungen, wie über den Server. */
    private fun exchange(a: Game, b: Game) {
        val ia = JSONObject(a.pvpInfo().toString()); val ib = JSONObject(b.pvpInfo().toString())
        b.readPeer(0, "Tay", false, ia)
        a.readPeer(1, "Mia", false, ib)
    }

    @Test
    fun roadsAndNoMansLandTravel() {
        val (a, b) = pair()
        val ri = a.idx(a.ox + 4, a.oy + 4)
        a.tiles[ri] = Tile.FLOOR; a.road[ri] = true
        val nml = (0 until a.W * a.H).first { a.noMansLand(it) && a.tiles[it] == Tile.ROCK }
        a.tiles[nml] = Tile.FLOOR; a.nmlDug[nml] = true
        val site = a.sites.first()
        site.resolved = true
        val beast = a.beasts.first()
        beast.hp = 0f
        assertTrue(PvpLayout.unpack(b, 0, PvpLayout.pack(a)))
        assertTrue(b.road[ri], "Straßen reisen mit")
        assertEquals(Tile.FLOOR, b.tiles[nml], "Gänge im Niemandsland reisen mit")
        assertTrue(b.sites.first { it.x == site.x && it.y == site.y }.resolved, "ein gelöster Fundort ist für alle weg")
        assertFalse(b.beasts.first { it.x == beast.x && it.y == beast.y }.alive, "eine erschlagene Bestie bleibt tot")
        // Alte Fassung mit drei Teilen wird weiter gelesen.
        val old = PvpLayout.pack(a).split('|').take(3).joinToString("|")
        assertTrue(PvpLayout.unpack(b, 0, old))
    }

    @Test
    fun heroesCanBePoachedFromAMorePopularPlayer() {
        val (a, b) = pair()
        val merc = a.spawnCreature(Body.ROTZAHN).also { it.mercName = "Ardo" }
        exchange(a, b)
        val t = b.poachTargets().firstOrNull { it.name == "Ardo" }
        assertNotNull(t, "Söldnerhelden der Mitspieler sind abwerbbar")
        assertEquals("Tay", t.owner)
        b.guild.tier = 3; b.gold = 2500f; b.renown = 20
        // Beliebter als Tay? Dann klappt es.
        if (b.herald.popularity <= t.popularity) b.herald.base[Discipline.CHARISMA.ordinal] += 10
        assertNull(b.poachProblem(t))
        assertNull(b.poach(t.key))
        assertTrue(b.creatures.any { it.mercName == "Ardo" })
        exchange(a, b)
        assertFalse(merc in a.creatures, "Ardo hat Tay verlassen")
        val cards = a.cards.size
        exchange(a, b)
        assertEquals(cards, a.cards.size, "eine Tat wirkt nur einmal")
    }

    @Test
    fun theMoreUnpopularSideCannotPoach() {
        val (a, b) = pair()
        a.spawnCreature(Body.ROTZAHN).mercName = "Ardo"
        a.herald.base[Discipline.CHARISMA.ordinal] += 20
        exchange(a, b)
        b.guild.tier = 3; b.gold = 2500f; b.renown = 20
        val t = b.poachTargets().first { it.name == "Ardo" }
        assertNotNull(b.poachProblem(t))
    }

    @Test
    fun raidsHitTheTargetPlayer() {
        val (a, b) = pair()
        val spot = (0 until a.W * a.H).first { a.tiles[it] == Tile.FLOOR && a.own(it % a.W, it / a.W) && a.room[it] < 0 && it != a.idx(a.heartX, a.heartY) }
        a.building[spot] = BuildingType.WACHTURM.ordinal
        exchange(a, b)
        // Raubzüge gehen im PvP bevorzugt gegen Mitspieler
        assertEquals(0, b.raidTarget().third)
        b.sendAct(0, PvpAct.RAID, building = true)
        b.sendAct(0, PvpAct.RAID, kills = 5)
        repeat(3) { a.spawnCreature(Body.ROTZAHN) }
        exchange(a, b)
        assertEquals(-1, a.building[spot], "das Bauwerk ist niedergebrannt")
        assertTrue(a.structureLost[spot])
        assertTrue(a.creatures.count { it.state == CreatureState.VERWUNDET } >= 3)
    }
}
