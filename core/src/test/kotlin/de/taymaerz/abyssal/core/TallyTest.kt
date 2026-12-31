package de.taymaerz.abyssal.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class TallyTest {
    private fun game() = Game(5L).also { it.chooseFaction(Faction.ORKS) }
    private fun Game.foe() = Hero(HeroType.PALADIN, heartX + 0.5f, heartY - 4.5f).also { it.maxHp = 5000f; it.hp = 5000f; heroes += it }
    private fun Tally.of(d: Dealer) = wave[d.ordinal]

    @Test
    fun everySourceHasItsOwnAccount() {
        val g = game(); val h = g.foe(); val unit = g.creatures.first { !it.isHerald }
        g.strikeHero(h, 40f, DamageType.HIEB, unit); assertTrue(g.tally.of(Dealer.TRUPPE) > 0f)
        g.strikeHero(h, 40f, DamageType.HIEB, g.champion); assertTrue(g.tally.of(Dealer.HAUPTHELD) > 0f)
        val i = g.idx(h.x.toInt(), h.y.toInt()); g.trap[i] = TrapType.SPIESS.ordinal; g.trapUses[i] = 3
        g.triggerTrap(h, i); assertTrue(g.tally.of(Dealer.FALLEN) > 0f)
        g.hurtHero(h, 20f, DamageType.HIEB); assertTrue(g.tally.of(Dealer.REST) > 0f)
        assertEquals(5000f - h.hp, g.tally.wave.sum(), 1f)
        assertEquals(Dealer.REST, g.tally.dealer)
    }

    @Test
    fun overkillDoesNotCountAndTheReportSurvivesSaving() {
        val g = game(); val h = g.foe(); h.hp = 10f; val unit = g.creatures.first { !it.isHerald }
        g.strikeHero(h, 900f, DamageType.HIEB, unit)
        assertTrue(g.tally.of(Dealer.TRUPPE) <= 10.01f, "${g.tally.of(Dealer.TRUPPE)}")
        g.waveActive = true; g.finishWave()
        assertEquals(unit.id, g.creatures.first { it.name == g.tally.star }.id); assertEquals(0f, g.tally.wave.sum())
        val l = SaveGame.load(SaveGame.save(g, 0L)).first
        assertEquals(g.tally.last.map { Math.round(it) }, l.tally.last.map { Math.round(it) }); assertEquals(g.tally.star, l.tally.star)
        assertEquals(100, Tally.shares(l.tally.last).first().second)
    }

    @Test
    fun adviceOnlyWhenWorksStandIdle() {
        val g = game(); g.tally.last[Dealer.TRUPPE.ordinal] = 500f
        assertTrue(!g.wantsHoldAdvice(), "ohne Fallen kein Rat")
        g.tiles.indices.filter { g.tiles[it] == Tile.FLOOR && g.trap[it] < 0 }.take(3).forEach { g.trap[it] = TrapType.SPIESS.ordinal; g.trapUses[it] = 3 }
        assertTrue(g.wantsHoldAdvice())
        g.tally.last[Dealer.FALLEN.ordinal] = 200f; assertTrue(!g.wantsHoldAdvice(), "die Fallen arbeiten")
        g.tally.last[Dealer.FALLEN.ordinal] = 0f; g.holdLine = true; assertTrue(!g.wantsHoldAdvice())
    }
}
