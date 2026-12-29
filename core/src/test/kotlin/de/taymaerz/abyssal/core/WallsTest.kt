package de.taymaerz.abyssal.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Wehrgang: Besatzung, Anbauten, Baustile, Leitern, Ramme und Belagerungsturm. */
class WallsTest {
    /** Leere Halle mit einer Mauer quer durch (y = 10) und dem Herzstein weit unten. */
    private fun field(f: Faction = Faction.MENSCHEN): Game {
        val g = Game(5L); g.chooseFaction(f)
        g.techs += listOf(Tech.MAUERWERK, Tech.PFAHLBAU, Tech.GESCHUETZBAU, Tech.WURFMASCHINEN, Tech.PECHSIEDEREI)
        g.basalt = 5000f; g.gold = 1500f // darunter bleibt der Wirtschaftssieg aus
        for (y in 4..20) for (x in 5..15) { val i = g.idx(x, y); g.tiles[i] = Tile.FLOOR; g.room[i] = -1; g.building[i] = -1; g.trap[i] = -1 }
        // Von der Halle führt ein Gang bis zum Herzstein.
        for (y in 20..g.heartY - 2) { val i = g.idx(10, y); if (!g.walkable(i)) g.tiles[i] = Tile.FLOOR; g.building[i] = -1 }
        for (x in minOf(10, g.heartX)..maxOf(10, g.heartX)) { val i = g.idx(x, g.heartY - 2); if (!g.walkable(i)) g.tiles[i] = Tile.FLOOR }
        g.mapVersion++
        g.creatures.clear()
        for (x in 5..15) assertNull(g.placeBuilding(x, 10, BuildingType.QUADERMAUER))
        return g
    }
    private fun Game.unit(b: Body, x: Float, y: Float) = spawnCreature(b).also { it.x = x; it.y = y }
    private fun Game.foe(t: HeroType, x: Float, y: Float) = Hero(t, x, y).also { heroes += it }
    private fun Game.run(s: Float) { repeat((s * 10).toInt()) { update(0.1f, 0L) } }
    private val archer = Body.entries.first { it.stats.range >= 3f && it.stats.role == Role.FERN && it.tier == 1 }

    @Test
    fun wallsManThemselvesAndEmptyAgain() {
        val g = field()
        val a = g.unit(archer, 10.5f, 13.5f)
        val f = g.foe(HeroType.SCHILDRITTER, 10.5f, 7.5f); f.stun = 999f; f.hp = 9999f; f.maxHp = 9999f
        g.run(8f)
        assertTrue(a.posted && g.isWall(a.post))
        assertTrue(f.hp < 9999f, "von oben wird geschossen")
        g.heroes.clear()
        g.run(2f)
        assertEquals(-1, a.post)
        g.autoMan = false
        g.foe(HeroType.SCHILDRITTER, 10.5f, 7.5f).stun = 99f
        g.run(3f)
        assertEquals(-1, a.post)
    }

    @Test
    fun meleeCannotReachTheWallWalk() {
        val g = field()
        val a = g.unit(archer, 10.5f, 11.5f)
        g.foe(HeroType.SCHILDRITTER, 10.5f, 8.5f).also { it.maxHp = 9999f; it.hp = 9999f }
        g.run(6f)
        assertTrue(a.posted)
        assertEquals(a.maxHp, a.hp, 0.01f)
        assertTrue(g.structureHp.withIndex().any { (i, h) -> g.isWall(i) && h < g.structureMax(i) }, "der Ritter schlägt auf die Mauer")
    }

    @Test
    fun fittingsCostNeedCrewAndSurviveSaving() {
        val g = field()
        val i = g.idx(10, 10)
        val hp = g.structureMax(i)
        assertNull(g.mountWallPart(i, WallPart.BALLISTENTURM))
        assertTrue(g.structureMax(i) >= hp + Walls.TOWER_HP)
        assertNotNull(g.mountWallPart(i, WallPart.BALLISTENTURM))
        val f = g.foe(HeroType.SCHILDRITTER, 10.5f, 4.5f); f.stun = 999f; f.hp = 9999f; f.maxHp = 9999f
        g.run(4f)
        assertEquals(9999f, f.hp, "ohne Besatzung schweigt das Geschütz")
        g.unit(Body.ROTZAHN, 10.5f, 11.5f)
        repeat(3) { g.unit(Body.ROTZAHN, 7.5f + it, 18.5f) }
        g.run(8f)
        assertTrue(g.manned(i))
        assertTrue(f.hp < 9999f)
        val (n, _) = g.mountWallRun(i, WallPart.HURDE)
        assertEquals(10, n)
        val l = SaveGame.load(SaveGame.save(g, 0L)).first
        assertEquals(WallPart.BALLISTENTURM, l.wallPart(i))
        assertEquals(WallPart.HURDE, l.wallPart(g.idx(6, 10)))
    }

    @Test
    fun brokenWallDropsItsCrew() {
        val g = field()
        val a = g.unit(archer, 10.5f, 11.5f)
        g.foe(HeroType.SCHILDRITTER, 10.5f, 7.5f).stun = 999f
        g.run(4f)
        val w = a.post
        assertTrue(a.posted)
        g.damageStructure(w, 99999f, null)
        assertFalse(a.posted)
        assertTrue(a.hp < a.maxHp)
    }

    @Test
    fun siegeTowerBridgesTheWallAndUnloads() {
        val g = field()
        val t = siegeEngine(SiegeGear.TURM, 10.5f, 8.6f, Faction.ZWERGE, 1f)
        g.heroes += t
        g.run(4f)
        assertTrue(t.docked >= 0 && g.bridged(t.docked))
        assertTrue(g.heroes.any { it.type == HeroType.KNAPPE && it.y > 10.5f }, "die Mannschaft ist über die Mauer")
    }

    @Test
    fun ramBreaksWallsAndLadderOpensOne() {
        val g = field()
        g.heroes += siegeEngine(SiegeGear.RAMME, 8.5f, 8.8f, Faction.ORKS, 5f)
        g.run(40f)
        assertTrue(g.wallCount() < 11)
        val h = field()
        h.foe(HeroType.KNAPPE, 10.5f, 8.8f).gear = SiegeGear.LEITER
        h.run(4f)
        assertTrue(h.ladders.isNotEmpty())
        assertEquals(11, h.wallCount())
    }

    @Test
    fun everyFactionHasStyleAndOwnTower() {
        assertEquals(Faction.entries.size, Faction.entries.map { it.siegeTowerName }.toSet().size)
        assertEquals(WallStyle.entries.size, Faction.entries.map { it.wallStyle }.toSet().size)
        assertTrue(siegeTrain(5, 0).isEmpty())
        assertTrue(SiegeGear.TURM in siegeTrain(5, 8))
    }
}
