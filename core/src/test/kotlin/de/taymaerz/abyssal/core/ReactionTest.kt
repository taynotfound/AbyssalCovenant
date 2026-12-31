package de.taymaerz.abyssal.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ReactionTest {
    private fun game() = Game(3).also { it.chooseFaction(Faction.ORKS); it.creatures.clear() }
    private fun Game.foe(dx: Float = 0f, type: HeroType = HeroType.KNAPPE) = Hero(type, heartX + 0.5f + dx, heartY - 2.5f).also { it.maxHp = 500f; it.hp = 500f; heroes += it }
    private fun Game.shouts() = effects.count { e -> e.kind == EffectKind.TEXT && Reaction.entries.any { it.shout == e.text } }

    @Test
    fun poisonGoesUpAndTakesTheNeighboursAlong() {
        val g = game(); val a = g.foe(); val b = g.foe(1f); val c = g.foe(2f); val far = g.foe(-3f); a.poison = 4f; b.poison = 4f
        g.hurtHero(a, 10f, DamageType.FEUER)
        assertEquals(0f, a.poison); assertEquals(0f, b.poison); assertTrue(a.hp < 485f && b.hp < 500f); assertTrue(c.hp < 500f, "die Kette läuft weiter"); assertEquals(500f, far.hp); assertEquals(2, g.shouts())
        // Gleich noch einmal geht nicht
        a.poison = 4f; val hp = b.hp; g.hurtHero(a, 10f, DamageType.FEUER); assertEquals(hp, b.hp)
    }

    @Test
    fun iceBreaksUnderBluntBlows() {
        val g = game(); val plain = g.foe(); val icy = g.foe(5f); g.hurtHero(icy, 1f, DamageType.FROST); assertTrue(icy.chill > 0f); val hp = icy.hp
        g.hurtHero(plain, 20f, DamageType.WUCHT); g.hurtHero(icy, 20f, DamageType.WUCHT); assertTrue(hp - icy.hp > (500f - plain.hp) * 1.2f); assertEquals(0f, icy.chill)
    }

    @Test
    fun steamCurrentAndBrandy() {
        val g = game(); val a = g.foe(); val b = g.foe(1f); val boss = g.foe(-1f, HeroType.ALDRIC)
        a.burn = 3f; g.hurtHero(a, 5f, DamageType.FROST); assertTrue(a.blind > 0f && b.blind > 0f && a.burn == 0f); assertEquals(0f, boss.blind)
        a.react = 0f; a.wet = 5f; b.wet = 5f; boss.wet = 5f; g.hurtHero(a, 5f, DamageType.BLITZ); assertTrue(a.stun > 0f && b.stun > 0f); assertEquals(0f, boss.stun); assertEquals(0f, b.wet)
        val d = g.foe(4f); d.mind.drunk = 10f; g.hurtHero(d, 5f, DamageType.FEUER); assertTrue(d.burn > 3f)
        assertNull(reactionOf(g.foe(6f), DamageType.FEUER)); assertFalse(g.stats.reactionEvents < 3); g.stats.tally(g); assertEquals(3, g.stats[Stat.REAKTIONEN])
    }

    /** Fällt mitten in der Kette jemand, bleibt alles heil, auch beim letzten Helden der Welle. */
    @Test
    fun aDeadlyChainIsSafe() {
        val g = game(); repeat(12) { g.foe(it * 0.3f - 1.8f).also { h -> h.poison = 4f; h.hp = 3f } }; val n = g.heroesSlain
        g.hurtHero(g.heroes[5], 4f, DamageType.FEUER); assertTrue(g.heroes.size < 3, "${g.heroes.size}"); assertTrue(g.heroesSlain - n >= 9); repeat(30) { g.update(0.1f, it * 100L) }
    }

    @Test
    fun ailmentsAreSaved() {
        val g = game(); g.foe().also { it.chill = 2f; it.wet = 3f; it.burn = 1f; it.poison = 2.5f; it.react = 1.5f }
        val h = SaveGame.load(SaveGame.save(g, 0L)).first.heroes.single(); assertEquals(listOf(2f, 3f, 1f, 2.5f, 1.5f), listOf(h.chill, h.wet, h.burn, h.poison, h.react))
        assertEquals(3f, loadLive(saveLive(g, 0L)).heroes.single().wet)
    }
}
