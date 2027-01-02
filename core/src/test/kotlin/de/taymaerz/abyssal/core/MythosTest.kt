package de.taymaerz.abyssal.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Jede Kreatur kann, was ihre Sage erzählt, und jede Kraft tut wirklich etwas. */
class MythosTest {
    private fun arena(body: Body): Pair<Game, Creature> {
        val g = Game(77)
        g.creatures.removeAll { !it.isHerald }
        val c = g.spawnCreature(body)
        c.x = g.heartX + 0.5f; c.y = g.heartY - 2.5f
        return g to c
    }
    private fun foe(g: Game, c: Creature, dx: Float = 0.6f, type: HeroType = HeroType.KNAPPE) = Hero(type, c.x + dx, c.y).also { it.hp = 1000f; it.maxHp = 1000f; g.heroes += it }

    @Test fun everyUnitHasItsOwnPowersAndLore() {
        val units = Body.entries.filter { it.roster }
        for (b in units) {
            assertTrue(b.powers.size in 1..2, "$b hat ${b.powers}")
            assertEquals(b.powers.size, b.powers.toSet().size, "$b doppelt")
            assertEquals(3, b.drills.size, "$b Übungen ${b.drills}")
        }
        assertEquals(units.size, units.map { it.info }.toSet().size, "jede Sage nur einmal")
        // Innerhalb eines Volks gleicht keine Einheit der anderen.
        for (f in Faction.entries) assertEquals(7, rosterOf(f).map { it.powers.toSet() to it.stats.role }.toSet().size, "$f")
        // Jede Kraft gehört jemandem.
        for (p in Power.entries) assertTrue(Body.entries.any { p in it.powers }, "$p hat niemand")
    }

    @Test fun powersArePaidFor() {
        for (b in Body.entries.filter { it.powers.isNotEmpty() }) assertTrue(BalancePoints.of(b) > BalancePoints.core(b.stats), "$b")
        assertTrue(BalancePoints.hatchFood(Body.NORD_FENRISWOLF) > BalancePoints.hatchFood(Body.TAUBE_STRASSE) * 2)
    }

    @Test fun hitsLeaveTheirMark() {
        fun marks(b: Body, check: (Hero) -> Boolean) {
            val (g, c) = arena(b); val h = foe(g, c)
            var seen = false
            repeat(80) { g.powerStrike(c, h, 1f); if (check(h)) seen = true }
            assertTrue(seen, "$b wirkt nicht")
        }
        marks(Body.INDIEN_NAGA) { it.venom > 0f && it.poison > 0f }
        marks(Body.DRACH_BRUT) { it.burn > 0f }
        marks(Body.PFUE_SPUCKLING) { it.healBlock > 0f }
        marks(Body.IRL_FOMORI) { it.stun > 0f }
        marks(Body.HUHN_EIWERFER) { it.blind > 0f }
        marks(Body.IRL_BANSHEE) { it.confused > 0f }
        marks(Body.SLAW_RUSALKA) { it.slow > 0f }
        marks(Body.BAY_ALP) { it.cursed > 0f }
    }

    @Test fun manyHeadsHitManyHeroes() {
        for (b in listOf(Body.SLAW_ZMEY, Body.MAER_DRACHE, Body.ZWERG_ZWEIKLINGE, Body.TAUBE_STURM)) {
            val (g, c) = arena(b); val h = foe(g, c); val other = foe(g, c, 0.9f)
            g.powerStrike(c, h, 40f)
            assertTrue(other.hp < 1000f, "$b trifft nur einen")
        }
    }

    @Test fun theHungryHealThemselves() {
        val (g, c) = arena(Body.JAPAN_SHUTEN); val h = foe(g, c)
        c.hp = 50f
        g.powerStrike(c, h, 40f)
        assertEquals(60f, c.hp, 0.01f)
    }

    @Test fun skeletonsRiseOncePerWave() {
        val (g, c) = arena(Body.UNTOT_SKELETT)
        g.damageCreature(c, 10_000f, DamageType.HEILIG, null)
        assertEquals(CreatureState.AKTIV, c.state)
        assertEquals(c.maxHp * 0.4f, c.hp, 0.01f)
        g.damageCreature(c, 10_000f, DamageType.HEILIG, null)
        assertEquals(CreatureState.VERWUNDET, c.state)
        g.powersRest()
        assertFalse(c.revived)
    }

    @Test fun someEndWithABang() {
        val (g, c) = arena(Body.GNOM_AUTOMATON); val h = foe(g, c)
        g.damageCreature(c, 100_000f, DamageType.HIEB, null)
        assertTrue(h.hp < 1000f)
    }

    @Test fun aurasReachTheNeighbours() {
        val (g, c) = arena(Body.ROTZAHN)
        val before = g.hitMight(c); val guard = g.powerGuard(c)
        g.spawnCreature(Body.NORD_RUNENSKALDE).also { it.x = c.x + 1f; it.y = c.y }
        g.spawnCreature(Body.INDIEN_RISHI).also { it.x = c.x - 1f; it.y = c.y }
        assertEquals(before * 1.12f, g.hitMight(c), 0.01f)
        assertEquals(guard * 0.88f, g.powerGuard(c), 0.01f)
        val h = foe(g, c)
        assertEquals(1f, heroDread(h, emptyList(), g::dist))
        assertEquals(0.85f, heroDread(h, listOf(c), g::dist), 0.001f)
        c.hp = 10f
        g.spawnCreature(Body.HUHN_GLUCKE).also { it.x = c.x; it.y = c.y + 1f }
        g.passivePowers(1f)
        assertEquals(11.5f, c.hp, 0.01f)
    }

    @Test fun conditionsRaiseTheBlow() {
        val (g, c) = arena(Body.AEGY_ANUBIS); val h = foe(g, c)
        assertEquals(1f, g.powerMight(c, h))
        h.hp = 100f
        assertEquals(1.6f, g.powerMight(c, h), 0.001f)
        val (g2, n) = arena(Body.LAT_NAHUAL); val x = foe(g2, n)
        assertEquals(1.8f, g2.powerMight(n, x), 0.001f)
        assertEquals(1f, g2.powerMight(n, x), "nur der erste Schlag")
    }

    @Test fun battalionDrillsFollowTheLegend() {
        assertEquals(BattalionAbility.SCHRECKENSRUF, Body.JAPAN_KITSUNE.drills[1])
        assertEquals(BattalionAbility.FLAMMENWAND, Body.DRACH_BRUT.drills[0])
        for (a in BattalionAbility.entries) {
            val body = Body.entries.firstOrNull { it.roster && a in it.drills } ?: error("$a beherrscht niemand")
            val g = Game(78); g.creatures.removeAll { !it.isHerald }
            repeat(9) { k -> g.spawnCreature(body).also { it.x = g.heartX + 0.5f + (k % 3) * 0.4f; it.y = g.heartY - 2.5f + (k / 3) * 0.4f } }
            g.regroupBattalions()
            val h = Hero(HeroType.KNAPPE, g.heartX + 1f, g.heartY - 2.5f).also { it.hp = 5000f; it.maxHp = 5000f; g.heroes += it }
            val b = g.battalions.single()
            kotlin.test.assertNull(g.useBattalionAbility(b, a), "$a")
            if (a.instant && a != BattalionAbility.SAMMELN) assertTrue(h.hp < 5000f || h.poison > 0f || h.burn > 0f || h.slow > 0f || h.cursed > 0f, "$a tut nichts")
        }
    }
}
