package de.taymaerz.abyssal.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DamageTypesTest {
    private fun game() = Game(5).also { it.creatures.removeAll { c -> !c.isHerald } }
    private fun Game.foe(x: Float, y: Float, t: HeroType = HeroType.SCHILDRITTER) = Hero(t, x, y).also { it.hp = 5000f; it.maxHp = 5000f; heroes += it }

    @Test
    fun everyTypeIsUsedAndNoneDominates() {
        val used = Body.entries.map { it.stats.damageType }.toSet() + HeroType.entries.map { it.stats.damageType }
        assertEquals(DamageType.entries.toSet(), used)
        for (a in DamageType.entries) for (b in DamageType.entries) if (a != b)
            assertTrue(ArmorClass.entries.any { DamageTable.factor(a, it) < DamageTable.factor(b, it) } || a == DamageType.FEUER || b in listOf(DamageType.GIFT, DamageType.BLITZ, DamageType.SCHALL, DamageType.STICH, DamageType.FROST, DamageType.WUCHT, DamageType.HEILIG),
                "$a schlägt $b überall, obwohl $b keine Nebenwirkung hat")
        for (t in DamageType.entries) assertTrue(BalancePoints.damageFactor(t) in 0.6f..1.25f, "$t: ${BalancePoints.damageFactor(t)}")
    }

    @Test
    fun sideEffects() {
        val g = game(); val x = g.heartX + 0.5f; val y = g.heartY - 3.5f
        val c = g.spawnCreature(Body.ROTZAHN)
        val h = g.foe(x, y); val n = g.foe(x + 1f, y)
        g.strikeHero(h, 20f, DamageType.FROST, c); assertTrue(h.slow > 1f)
        val before = n.hp
        g.strikeHero(h, 20f, DamageType.BLITZ, c); assertTrue(n.hp < before, "der Blitz springt über")
        g.strikeHero(h, 20f, DamageType.GIFT, c); assertTrue(h.poison > 3f)
        repeat(60) { g.strikeHero(h, 1f, DamageType.WUCHT, c) }; assertTrue(h.stun > 0f)
        g.creatures.clear(); g.heroes.remove(n); h.stun = 9f
        val hp = h.hp
        repeat(50) { g.update(0.1f, 0L) }
        assertTrue(h.hp < hp && h.poison <= 0f, "Gift wirkt nach und hört auf")
    }
}
