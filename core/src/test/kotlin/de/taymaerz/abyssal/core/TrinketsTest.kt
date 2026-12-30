package de.taymaerz.abyssal.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TrinketsTest {
    private fun game() = Game(5).also { it.creatures.removeAll { c -> !c.isHerald }; it.waveIndex = 1 }
    private fun Game.foe(dx: Float = 0f, t: HeroType = HeroType.SCHILDRITTER) = Hero(t, heartX + 0.5f + dx, heartY - 3.5f).also { heroes += it }
    private fun Game.unit(t: Trinket? = null, b: Body = Body.ROTZAHN) = spawnCreature(b).also { it.x = heartX + 0.5f; it.y = heartY - 3.5f; it.trinket = t }

    @Test
    fun droppedOnDeathAndTakenByTheNextUnitEvenAFoe() {
        val g = game(); val c = g.unit(Trinket.RIESENSOCKE); val h = g.foe()
        g.damageCreature(c, 9999f, DamageType.HIEB, h)
        assertNull(c.trinket); assertEquals(Trinket.RIESENSOCKE, g.drops.single().trinket)
        h.stun = 99f
        repeat(12) { g.updateTrinkets(0.1f) }
        assertEquals(Trinket.RIESENSOCKE, h.trinket); assertTrue(g.drops.isEmpty())
        val c2 = g.unit()
        g.strikeHero(h, 9999f, DamageType.HIEB, c2)
        repeat(12) { g.updateTrinkets(0.1f) }
        assertEquals(Trinket.RIESENSOCKE, c2.trinket)
    }

    @Test
    fun everyAbilityDoesSomethingForBothSides() {
        for (t in Trinket.entries) for (foeSide in listOf(false, true)) {
            val g = game(); g.creatures.clear()
            val c = g.unit(if (foeSide) null else t); val h = g.foe(0.6f); val h2 = g.foe(1.2f); val c2 = g.unit()
            if (foeSide) h.trinket = t
            listOf(h, h2).forEach { it.maxHp = 9000f; it.hp = 9000f }
            val me: Bearer = if (foeSide) h else c; val foe: Bearer = if (foeSide) c else h
            fun hitFoe(a: Float) { if (foeSide) { if (c.fighting) g.damageCreature(c, a, DamageType.HIEB, h) } else g.strikeHero(h, a, DamageType.HIEB, c) }
            fun hitMe(a: Float) { if (foeSide) g.strikeHero(h, a, DamageType.HIEB, c) else g.damageCreature(c, a, DamageType.HIEB, h) }
            g.gold = 100f
            val ok = when (t) {
                Trinket.GUMMIHUHN -> { repeat(3) { hitFoe(0.5f) }; if (foeSide) c.cooldown > 0.5f else h.confused > 0f }
                Trinket.KAUGUMMI -> { hitFoe(0.5f); if (foeSide) c.gummed > 0f else h.slow > 1f && h.healBlock > 0f }
                Trinket.GOLDESEL -> { repeat(4) { hitFoe(0.5f) }; g.gold == if (foeSide) 97f else 103f }
                Trinket.SCHNAPSFASS -> (1..80).map { g.trinketStrike(me, foe) }.toSet() == setOf(0f, 1.4f)
                Trinket.WAHNWUERFEL -> (1..200).map { g.trinketStrike(me, foe) }.toSet().size == 7
                Trinket.TASCHENLOCH -> (1..80).map { g.trinketStrike(foe, me) }.toSet() == setOf(0f, 1f)
                Trinket.TARNKAPPE -> g.trinketStrike(foe, me) == 0.7f
                Trinket.HASENHERZ -> { me.hp = 1f; trinketPace(me) == 2f && g.trinketStrike(me, foe) == 1.25f }
                Trinket.SEKUNDENKLEBER -> { c.cooldown = 0f; repeat(40) { hitMe(0.1f) }; if (foeSide) c.cooldown > 1f else h.stun > 0.5f }
                Trinket.ZEITKEKS -> { hitMe(99999f); me.hp > 1f && me.trinket == null }
                Trinket.TASCHENVULKAN -> { val before = foe.hp; hitMe(99999f); foe.hp < before }
                Trinket.KNALLFROSCH -> { val o = if (foeSide) c2 else h2; val b = o.hp; hitFoe(99999f); o.hp < b }
                Trinket.QUIETSCHEENTE -> { me.hp = 5f; hitFoe(99999f); me.hp > 15f }
                Trinket.EINHORNPUPS -> { me.hp = 5f; g.updateTrinkets(0.1f); me.hp > 5f }
                Trinket.WECKER -> { c.cooldown = 0f; g.updateTrinkets(0.1f); if (foeSide) c.cooldown > 1f else h.stun > 0.9f }
                Trinket.FERNFAUST, Trinket.SCHWIEGERMUTTER -> { g.updateTrinkets(0.1f); if (foeSide) c.hp < c.maxHp || c2.hp < c2.maxHp else h.hp < 9000f || h2.hp < 9000f }
                Trinket.RIESENSOCKE -> { g.updateTrinkets(0.1f); if (foeSide) c.gummed > 0.5f else h.slow > 0.5f }
            }
            assertTrue(ok, "$t wirkt nicht (Gegner: $foeSide)")
        }
    }

    @Test
    fun theTraderComesSellsBuysAndIsSaved() {
        val g = game(); val c = g.unit()
        while (!TrinketTrader.visits(g.day)) g.newDay()
        assertEquals(TrinketTrader.OFFERS, g.trinketOffers.size)
        val (x, y) = g.trinketTraderSpot(); assertTrue(g.inside(x.toInt(), y.toInt()))
        g.gold = 5f; val t = g.trinketOffers[0]
        assertNotNull(g.buyTrinket(t, c))
        g.gold = 500f
        assertNull(g.buyTrinket(t, c)); assertEquals(500f - t.price, g.gold); assertNotNull(g.buyTrinket(g.trinketOffers[0], c))
        g.drops += TrinketDrop(Trinket.WECKER, 5.5f, 5.5f)
        val l = SaveGame.load(SaveGame.save(g, 0L)).first
        assertEquals(t, l.creatures.first { it.id == c.id }.trinket); assertEquals(g.trinketOffers, l.trinketOffers); assertEquals(Trinket.WECKER, l.drops.single().trinket)
        assertNull(g.passTrinket(c, g.champion!!)); assertEquals(t, g.champion!!.trinket)
        val gold = g.gold
        assertNull(g.sellTrinket(g.champion!!)); assertEquals(gold + t.price * 0.5f, g.gold)
        g.newDay(); assertTrue(!g.trinketTraderHere)
    }

    @Test
    fun everyDeathHasItsOwnFinisher() {
        for (d in DamageType.entries) {
            val g = game(); val h = g.foe()
            g.strikeHero(h, 9999f, d, null)
            assertEquals(Fatality.of(d), g.finishes.single().cause); assertEquals(Fatality.of(d), g.corpses.single().cause)
            val champ = g.champion!!
            g.finishes.clear(); g.damageCreature(champ, 99999f, d, null)
            if (g.gameOver) { assertEquals(2, g.finishes.single().rank); assertEquals(Fatality.of(d), g.finishes.single().cause) }
        }
        assertEquals(DamageType.entries.size, DamageType.entries.map { Fatality.of(it) }.toSet().size)
        for (t in TrapEffect.entries) if (t != TrapEffect.MIST) assertNotNull(Fatality.of(t))
        // Jede Todesart ist erreichbar.
        val reachable = DamageType.entries.map { Fatality.of(it) } + TrapEffect.entries.mapNotNull { Fatality.of(it) } + Fatality.ANGENAGELT + Fatality.KEGELN + Fatality.ABSTURZ
        assertEquals(Fatality.entries.toSet(), reachable.toSet())
    }

    @Test
    fun corpsesAndStainsFade() {
        val g = game(); val h = g.foe(); g.strikeHero(h, 9999f, DamageType.HIEB, null)
        assertTrue(g.stains.any { it.size == 3 })
        g.totalTime += CORPSE_SECONDS + 1f; g.updateGore()
        assertTrue(g.corpses.isEmpty() && g.stains.isEmpty())
    }
}
