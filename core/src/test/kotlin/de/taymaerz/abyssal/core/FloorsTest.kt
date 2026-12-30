package de.taymaerz.abyssal.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Bis zu vier Etagen: Aufbau, Treppen, Wege in beide Richtungen, Löcher, Truhen, Spielstand. */
class FloorsTest {
    private fun game(n: Int = 4, seed: Long = 31, npcs: Int = 0) = Game(seed, soloNpcs = npcs, floors = n).also { it.chooseFaction(Faction.BUND); it.cards.clear(); it.gold = 300f; it.basalt = 300f }
    /** Ein freies Feld der Etage [f], an dem eine Treppe möglich ist. */
    private fun Game.site(f: Int): Pair<Int, Int> = (0 until W * H).map { it % W to it / W }.first { (x, y) -> gold = 300f; basalt = 300f; own(x, y) && floorOf(y) == f && stairsBlocked(x, y) == null }
    private fun Game.descend(f: Int): Int { val (x, y) = site(f); assertNull(digStairs(x, y)); if (f == 0) join(idx(x, y), idx(heartX, heartY - 3)); return idx(x, y) }
    /** Gräbt ein gerades Stück frei, damit beide Punkte zusammenhängen. */
    private fun Game.join(a: Int, b: Int) {
        var x = a % W; var y = a / W; val bx = b % W; val by = b / W
        while (x != bx || y != by) { if (x != bx) x += if (bx > x) 1 else -1 else y += if (by > y) 1 else -1; val i = idx(x, y); if (!walkable(i)) tiles[i] = Tile.FLOOR }
    }

    @Test
    fun theUpperFloorStaysExactlyAsBefore() {
        for (npcs in listOf(0, 2)) for (s in 1L..6L) {
            val a = Game(s, soloNpcs = npcs); val b = Game(s, soloNpcs = npcs, floors = 4)
            assertEquals(a.W, b.W); assertEquals(a.H, b.baseH); assertEquals(1, a.floors); assertEquals(4, b.floors)
            for (i in a.tiles.indices) { assertEquals(a.tiles[i], b.tiles[i], "$npcs $s $i"); assertEquals(a.biome[i], b.biome[i]) }
        }
        assertEquals(1, Game(3, pvpPlayers = 2, floors = 4).floors)
    }

    @Test
    fun everyDeepFloorHasTunnelsChestsAndAHole() {
        for (npcs in listOf(0, 1)) for (s in 1L..25L) {
            val g = Game(s, soloNpcs = npcs, floors = 4)
            for (f in 1..3) {
                val hole = g.holes[f]; assertTrue(hole >= 0); assertEquals(f, g.floorOf(hole / g.W)); assertEquals(Tile.TREPPE, g.tiles[hole])
                val open = g.chests.filter { g.floorOf(it.y) == f }; assertTrue(open.size >= 2, "Truhen $s $f")
                for (c in open) assertTrue(g.own(c.x, c.y) && g.walkable(c.x, c.y), "$s $f")
                assertTrue(open.any { g.bfsPath(hole, g.idx(it.x, it.y)).isNotEmpty() }, "$s $f")
                assertTrue(g.bfsPath(hole, g.idx(g.heartX, g.heartY - 2)).isEmpty())
                val rows = g.floorTop(f) until g.floorTop(f) + Game.TH
                assertTrue(rows.sumOf { y -> (0 until g.W).count { x -> g.tiles[g.idx(x, y)] == Tile.GOLD } } > 10)
                for (x in 0 until g.W) assertEquals(Tile.HARD, g.tiles[g.idx(x, g.floorTop(f))])
            }
            assertTrue(g.openHoles().isEmpty())
        }
    }

    @Test
    fun stairsLeadDownAndUpAndCannotBeRemoved() {
        val g = game(); val a = g.descend(0); val b = g.shafts[a]!!
        assertEquals(1, g.floorOf(b / g.W)); assertEquals(Tile.TREPPE, g.tiles[a]); assertTrue(g.floorOpen(1)); assertTrue(!g.floorOpen(2)); assertEquals(1, g.cards.size)
        assertNotNull(g.stairsBlocked(a % g.W + 1, a / g.W)); val c = g.descend(1); val d = g.shafts[c]!!; assertEquals(2, g.floorOf(d / g.W))
        g.join(b, c); val way = g.bfsPath(d, g.idx(g.heartX, g.heartY - 2)); assertTrue(way.isNotEmpty()); assertTrue(b in way && a in way)
        val u = g.spawnCreature(Body.ROTZAHN); u.x = d % g.W + 0.5f; u.y = d / g.W + 0.5f; u.path = way.dropLast(2)
        var n = 0; while (g.floorOf(u.y.toInt()) > 0 && n++ < 6000) { g.creatures.clear(); g.creatures += u; g.moveAlong(u.path.first(), 3f, 0.1f, u.x, u.y) { x, y -> u.x = x; u.y = y }.let { if (it) u.path = u.path.drop(1) } }
        assertEquals(0, g.floorOf(u.y.toInt()))
        val one = game(1); assertNotNull(one.stairsBlocked(13, 31)); g.gold = 0f; g.basalt = 0f
        assertTrue((0 until g.W * g.H).none { g.stairsBlocked(it % g.W, it / g.W) == null })
    }

    @Test
    fun aConnectedHoleSendsHeroesUpToTheHeart() {
        val g = game(2); val a = g.descend(0); assertTrue(g.openHoles().isEmpty()); g.join(g.shafts[a]!!, g.holes[1]); assertEquals(listOf(1), g.openHoles())
        g.creatures.clear(); g.startWave(); assertTrue(g.stairQueue.any { it.first == Floors.HOLE + 1 }); g.waveQueue.clear()
        var t = 0; var deep = false; g.heartHp = 5000f
        while (t++ < 4000 && !(deep && g.heroes.any { it.stair == Floors.HOLE + 1 && g.floorOf(it.y.toInt()) == 0 })) { g.creatures.clear(); g.update(0.1f, 1L); if (g.heroes.any { g.floorOf(it.y.toInt()) == 1 }) deep = true }
        assertTrue(deep); assertTrue(g.heroes.any { g.floorOf(it.y.toInt()) == 0 }, "Held kam nicht herauf")
    }

    @Test
    fun impsDigAndBuildingsStandBelow() {
        val g = game(2); val a = g.descend(0); val b = g.shafts[a]!!; val x = b % g.W; val y = b / g.W
        val rock = (2..6).flatMap { d -> listOf(g.idx(x, y + d), g.idx(x, y - d)) }.first { g.tiles[it].diggable && g.own(it % g.W, it / g.W) }
        val near = if (rock > b) g.idx(x, y + 1) else g.idx(x, y - 1); g.join(near, rock); g.tiles[rock] = Tile.ROCK; g.setDigMark(rock % g.W, rock / g.W, true)
        var t = 0; while (g.tiles[rock] != Tile.FLOOR && t++ < 3000) g.update(0.1f, 1L)
        assertEquals(Tile.FLOOR, g.tiles[rock])
        g.gold = 300f; g.basalt = 300f; assertNull(g.placeBuilding(x + 1, y, BuildingType.entries.first { it.requires == null && it.faction == null && !it.overlay && !it.needsWater && it.engine == null }))
        val c = g.chests.first(); val gold = g.gold; g.imps[0].x = c.x + 0.5f; g.imps[0].y = c.y + 0.5f; g.updateFloors(); assertTrue(g.gold > gold || g.gold == g.storage); assertTrue(c !in g.chests)
    }

    @Test
    fun floorsSurviveSaving() {
        for (npcs in listOf(0, 1)) {
            val g = game(3, npcs = npcs); val a = g.descend(0); g.chests.removeAt(0)
            val l = SaveGame.load(SaveGame.save(g, 1_800_000_000_000L)).first
            assertEquals(3, l.floors); assertEquals(g.shafts, l.shafts); assertTrue(g.tiles.contentEquals(l.tiles)); assertEquals(g.holes.toList(), l.holes.toList())
            assertEquals(g.chests.map { it.x to it.y }, l.chests.map { it.x to it.y }); assertEquals(l.shafts[a], g.shafts[a])
        }
        assertEquals(1, SaveGame.load(SaveGame.save(game(1), 1L)).first.floors)
    }

    /** Vier verbundene Etagen, echte Wellen, eigene Leute auf allen Ebenen: Jede Welle geht zu Ende, niemand steckt im Fels. */
    @Test
    fun allFloorsConnectedSurviveSeveralWaves() {
        val g = game(4, 7L); g.length = GameLength.KURZ
        for (f in 0..2) { val a = g.descend(f); g.join(g.shafts[a]!!, g.holes[f + 1]); if (f > 0) g.join(g.holes[f], a) }
        assertEquals(listOf(1, 2, 3), g.openHoles())
        repeat(14) { k -> g.spawnCreature(Body.ROTZAHN).let { c -> c.xp = 400f; g.chests.filter { ch -> g.floorOf(ch.y) == 1 + k % 3 }.first().let { ch -> if (k % 2 == 0) { c.x = ch.x + 0.5f; c.y = ch.y + 0.5f } } } }
        val seen = HashSet<Int>(); var t = 0
        while (g.waveIndex < 3 && t++ < 40000 && !g.gameOver) {
            g.heartHp = g.heartMax; g.food = 200f; g.cards.clear(); g.pendingEvent = null; g.update(0.1f, 1L)
            for (h in g.heroes) { seen += g.floorOf(h.y.toInt()); assertTrue(g.walkable(h.x.toInt(), h.y.toInt()) || g.tiles[g.idx(h.x.toInt(), h.y.toInt())] == Tile.HEART, "Held im Fels ${h.x} ${h.y}") }
        }
        assertEquals(3, g.waveIndex, "Welle hängt: ${g.heroes.map { Triple(it.type, g.floorOf(it.y.toInt()), it.hp) }} Tag ${g.day}"); assertEquals(setOf(0, 1, 2, 3), seen)
    }
}
