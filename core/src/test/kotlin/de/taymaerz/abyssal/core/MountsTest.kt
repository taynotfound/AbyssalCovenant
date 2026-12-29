package de.taymaerz.abyssal.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MountsTest {
    private fun game(tiles: Int = 0): Game {
        val g = Game(5)
        var left = tiles
        for (i in g.room.indices) if (left > 0 && g.tiles[i] == Tile.FLOOR && g.room[i] < 0 && g.building[i] < 0) { g.room[i] = RoomType.REITTIERHORT.ordinal; left-- }
        assertEquals(0, left)
        g.creatures.removeAll { !it.isHerald }
        return g
    }
    private fun Game.squad(b: Body, n: Int = 3) = List(n) { spawnCreature(b) }.also { regroupBattalions() }
    private fun Game.stable(n: Int) = repeat(n) { mounts += Mount(Mounts.of(faction)[it % 5]) }

    @Test
    fun everyFactionHasFiveOfItsOwn() {
        for (f in Faction.entries) {
            assertEquals(5, Mounts.of(f).size, f.name)
            assertTrue(Mounts.of(f).all { it.faction == f })
            assertTrue(rosterOf(f).count { Mounts.rideable(it) } >= 2, "$f hat kaum Reiter")
            assertTrue(Mounts.of(f).map { it.look to it.skin }.distinct().size == 5, "$f: zwei gleiche Reittiere")
        }
        assertEquals(Faction.entries.size * 5, Faction.entries.flatMap { Mounts.of(it) }.map { it.label }.distinct().size)
    }

    @Test
    fun theBroodHatchesRandomKindsUpToItsSize() {
        val g = game(15)
        g.squad(Body.ROTZAHN, 6)
        repeat(400) { g.food = 200f; g.gold = 100f; g.mountSecond() }
        assertEquals(5, g.mountCap())
        assertEquals(5, g.mounts.size)
        assertTrue(g.mounts.map { it.kind.key }.distinct().size >= 2)
        assertTrue(g.mounts.all { it.kind.faction == g.faction })
        val small = game(6)
        repeat(100) { small.food = 200f; small.gold = 100f; small.mountSecond() }
        assertEquals(0, small.mounts.size)
    }

    @Test
    fun heroesThenAttackThenDefence() {
        val g = game()
        val def = g.squad(Body.MOOSSPAEHER); val att = g.squad(Body.ROTZAHN)
        assertEquals(Duty.VERTEIDIGUNG, g.battalionOf(def[0])!!.duty)
        assertEquals(Duty.ANGRIFF, g.battalionOf(att[0])!!.duty)
        val merc = g.spawnCreature(Body.UEBERLAEUFER).also { it.mercName = "Kunz" }
        g.stable(1); g.assignMounts()
        assertNotNull(g.champion!!.mount)
        g.stable(1); g.assignMounts()
        assertNotNull(merc.mount)
        g.stable(3); g.assignMounts()
        assertTrue(att.all { it.mount != null } && def.all { it.mount == null })
        g.stable(1); g.assignMounts()
        assertEquals(1, def.count { it.mount != null })
    }

    @Test
    fun switchingTheDutyMovesTheMounts() {
        val g = game()
        val a = g.squad(Body.MOOSSPAEHER); val b = g.squad(Body.ROTZAHN)
        g.stable(4); g.assignMounts()
        assertTrue(b.all { it.mount != null })
        g.battalionOf(a[0])!!.duty = Duty.ANGRIFF
        g.battalionOf(b[0])!!.duty = Duty.VERTEIDIGUNG
        g.assignMounts()
        assertTrue(a.all { it.mount != null } && b.all { it.mount == null })
    }

    @Test
    fun ridersAreStrongerAndLoseTheMountWhenTheyFall() {
        val g = game()
        val c = g.champion!!
        val speed = c.speed; val hp = c.maxHp
        val k = Mounts.of(Faction.BUND).first { it.trait == MountTrait.ZAEH }
        g.mounts += Mount(k); g.assignMounts()
        assertEquals(hp * 1.3f, c.maxHp, 0.1f)
        assertEquals(c.maxHp, c.hp, 0.1f)
        assertTrue(c.speed > speed)
        c.state = CreatureState.VERWUNDET
        g.assignMounts()
        assertNull(c.mount)
        assertEquals(-1, g.mounts.single().rider)
        assertEquals(hp, c.maxHp, 0.1f)
    }

    @Test
    fun mountsAndDutiesSurviveSaving() {
        val g = game()
        val a = g.squad(Body.ROTZAHN)
        g.battalionOf(a[0])!!.duty = Duty.VERTEIDIGUNG
        g.stable(3); g.assignMounts()
        val h = SaveGame.load(SaveGame.save(g, 0L)).first
        assertEquals(g.mounts.map { it.kind.key to it.rider }, h.mounts.map { it.kind.key to it.rider })
        assertNotNull(h.champion!!.mount)
        assertEquals(Duty.VERTEIDIGUNG, h.battalions.single().duty)
    }

    @Test
    fun defendersWaitAttackersMarch() {
        for (duty in Duty.entries) {
            val g = game()
            val i = g.tiles.indices.filter { g.walkable(it) && g.bfsPath(g.idx(g.heartX, g.heartY - 2), it).isNotEmpty() }
                .maxByOrNull { g.dist(it % g.W + 0.5f, it / g.W + 0.5f, g.heartX + 0.5f, g.heartY + 0.5f) }!!
            val hx = i % g.W + 0.5f; val hy = i / g.W + 0.5f
            val far = g.dist(hx, hy, g.heartX + 0.5f, g.heartY + 0.5f)
            assertTrue(far > Duty.HOLD, "zu nah: $far")
            val a = g.squad(Body.ROTZAHN)
            g.battalionOf(a[0])!!.duty = duty
            g.heroes += Hero(HeroType.SCHILDRITTER, hx, hy).also { it.stun = 99f; it.hp = 9999f }
            val before = a.map { g.dist(it.x, it.y, hx, hy) }.average()
            repeat(30) { g.update(0.1f, it * 100L) }
            val moved = before - a.map { g.dist(it.x, it.y, hx, hy) }.average()
            if (duty == Duty.ANGRIFF) assertTrue(moved > 1.5, "Angreifer bleiben stehen: $moved") else assertTrue(moved < 1.5, "Verteidiger laufen weg: $moved")
        }
    }
}
