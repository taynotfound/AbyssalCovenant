package de.taymaerz.abyssal.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Bataillone: ab 3 gleichen Einheiten, voll mit 9, Formation und Fähigkeiten. */
class BattalionTest {
    private val now = 1_800_000_000_000L

    private fun game(body: Body, n: Int): Game {
        val g = Game(90)
        g.creatures.removeAll { !it.isHerald }
        repeat(n) { g.spawnCreature(body) }
        g.regroupBattalions()
        return g
    }

    @Test
    fun threeOfAKindFormABattalionNineFillIt() {
        assertTrue(game(Body.ROTZAHN, 2).battalions.isEmpty(), "zwei reichen nicht")
        val g3 = game(Body.ROTZAHN, 3)
        assertEquals(1, g3.battalions.size)
        assertEquals(3, g3.battalions[0].size)
        val g10 = game(Body.ROTZAHN, 10)
        assertEquals(1, g10.battalions.size, "der Zehnte bleibt allein")
        assertTrue(g10.battalions[0].full)
        val g12 = game(Body.ROTZAHN, 12)
        assertEquals(listOf(9, 3), g12.battalions.map { it.size })
        assertEquals(listOf(1, 2), g12.battalions.map { it.number })
    }

    @Test
    fun mixedKindsDoNotMixAndTheHeraldStaysOut() {
        val g = Game(91)
        g.creatures.removeAll { !it.isHerald }
        repeat(2) { g.spawnCreature(Body.ROTZAHN) }
        repeat(2) { g.spawnCreature(Body.MOOSSPAEHER) }
        g.regroupBattalions()
        assertTrue(g.battalions.isEmpty())
        assertNull(g.champion?.let { g.battalionOf(it) })
    }

    @Test
    fun aBattalionDisbandsBelowThreeAndRefillsFromNewUnits() {
        val g = game(Body.ROTZAHN, 4)
        val b = g.battalions.single()
        g.creatures.removeAll { it.id in b.members.take(2) }
        g.regroupBattalions()
        assertTrue(g.battalions.isEmpty(), "nur noch zwei")
        g.spawnCreature(Body.ROTZAHN)
        g.regroupBattalions()
        assertEquals(3, g.battalions.single().size)
    }

    @Test
    fun abilitiesDependOnRoleAndStrength() {
        val front = game(Body.ROTZAHN, 3).battalions.single()
        assertEquals(Role.FRONT, front.role)
        assertEquals(listOf(BattalionAbility.SCHILDWALL), front.abilities)
        val full = game(Body.ROTZAHN, 9).battalions.single()
        assertTrue(BattalionAbility.STURMANGRIFF in full.abilities)
        assertTrue(BattalionAbility.UNERSCHUETTERLICH in full.abilities, "nur volle Bataillone")
        val ranged = game(Body.MOOSSPAEHER, 3).battalions.single()
        assertEquals(Role.FERN, ranged.role)
        assertTrue(BattalionAbility.SALVE in ranged.abilities)
    }

    @Test
    fun formationAndShieldWallCutDamage() {
        val g = game(Body.ROTZAHN, 9)
        val ms = g.creatures.filter { !it.isHerald }
        ms.forEachIndexed { i, c -> c.x = g.heartX + 0.5f + (i % 3) * 0.5f; c.y = g.heartY - 2.5f + (i / 3) * 0.5f }
        val c = ms[0]
        val plain = 1f
        val guard = g.battalionGuard(c)
        assertTrue(guard < plain, "Formation schützt")
        assertNull(g.useBattalionAbility(g.battalions.single(), BattalionAbility.SCHILDWALL))
        assertTrue(g.battalionGuard(c) < guard * 0.7f)
        assertNotNull(g.useBattalionAbility(g.battalions.single(), BattalionAbility.SCHILDWALL), "lädt noch")
        // Abseits der Kameraden hält die Formation nicht
        c.x = 1.5f; c.y = 1.5f
        g.battalions.single().active.clear()
        assertEquals(1f, g.battalionGuard(c), 0.001f)
    }

    @Test
    fun unbreakableKeepsUnitsStanding() {
        val g = game(Body.ROTZAHN, 9)
        val b = g.battalions.single()
        assertNull(g.useBattalionAbility(b, BattalionAbility.UNERSCHUETTERLICH))
        val c = g.creatures.first { it.id == b.members[0] }
        g.damageCreature(c, 100_000f, DamageType.HIEB, null)
        assertEquals(1f, c.hp, 0.01f)
    }

    @Test
    fun battalionsAreSaved() {
        val g = game(Body.ROTZAHN, 6)
        g.battalions.single().auto = false
        g.battalions.single().kills = 21
        val (l, _) = SaveGame.load(SaveGame.save(g, now))
        val b = l.battalions.single()
        assertEquals(6, b.size)
        assertEquals(false, b.auto)
        assertNotNull(b.honour)
    }
}
