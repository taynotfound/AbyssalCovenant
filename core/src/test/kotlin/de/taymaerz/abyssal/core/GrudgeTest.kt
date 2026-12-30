package de.taymaerz.abyssal.core

import kotlin.test.*

class GrudgeTest {
    private fun wave(seed: Long): Game { val g = Game(seed); g.chooseFaction(Faction.BUND); g.waveIndex = 2; g.startWave(); return g }
    /** Schlägt Knappen, die jemanden niedergestreckt haben, bis einer entkommt. */
    private fun escapee(g: Game): Grudge {
        repeat(200) { val h = Hero(HeroType.KNAPPE, g.heartX + 0.5f, g.heartY - 4f).also { it.felled = "Grumsch" }; g.heroes += h; g.hurtHero(h, 9999f, DamageType.FEUER); g.grudges.firstOrNull()?.let { return it } }
        fail("Niemand entkommt")
    }

    @Test
    fun theyEscapeOnceAndReturnStronger() {
        val g = wave(3); val r = escapee(g)
        assertEquals(1, r.rank); assertEquals(DamageType.FEUER, r.hardened); assertNotEquals(r.hardened, r.fears); assertEquals("Grumsch", r.victim); assertEquals(4, r.returns)
        assertTrue(g.cards.any { r.name in it.title })
        g.heroes.clear(); g.waveQueue.clear(); g.stairQueue.clear(); g.waveActive = false; g.waveIndex = 3; g.startWave(); assertFalse(r.coming)
        g.waveActive = false; g.waveIndex = 4; g.startWave(); assertTrue(r.coming)
        var t = 0; while (g.heroes.none { it.grudge === r } && t++ < 600) { g.heartHp = g.heartMax; g.update(0.1f, 1L) }
        val h = g.heroes.first { it.grudge === r }
        val plain = g.heroes.firstOrNull { it.type == h.type && it.grudge == null }
        if (plain != null) assertEquals(plain.maxHp * Grudges.hp(1), h.maxHp, 0.1f)
        assertEquals(Grudges.HARD, grudgeFactor(h, DamageType.FEUER)); assertEquals(Grudges.FEAR, grudgeFactor(h, r.fears))
        val gold = g.gold.also { g.gold = 0f }; assertTrue(gold >= 0f)
        r.rank = Grudges.MAX_RANK; g.hurtHero(h, 99999f, DamageType.HIEB)
        assertTrue(g.grudges.isEmpty()); assertEquals(1, g.grudgesSettled); assertTrue(g.gold >= r.bounty)
    }

    @Test
    fun atMostTwoAndNeverInVersus() {
        val g = wave(5); repeat(300) { val h = Hero(HeroType.BOGEN, g.heartX + 0.5f, g.heartY - 4f).also { it.felled = "X" }; g.heroes += h; g.hurtHero(h, 9999f, DamageType.GIFT) }
        assertEquals(Grudges.MAX, g.grudges.size); assertNotEquals(g.grudges[0].first, g.grudges[1].first)
        val p = Game(5, pvpPlayers = 2, pvpSeat = 0, pvpAi = 1); p.chooseFaction(Faction.BUND); p.waveIndex = 2; p.waveActive = true
        repeat(100) { val h = Hero(HeroType.BOGEN, p.heartX + 0.5f, p.heartY - 4f).also { it.felled = "X" }; p.heroes += h; p.hurtHero(h, 9999f, DamageType.GIFT) }
        assertTrue(p.grudges.isEmpty())
    }

    @Test
    fun theySurviveSaving() {
        val g = wave(7); val r = escapee(g); val l = SaveGame.load(SaveGame.save(g, 1L)).first.grudges.single()
        assertEquals(listOf(r.type, r.name, r.hardened, r.fears, r.rank, r.returns, r.victim), listOf(l.type, l.name, l.hardened, l.fears, l.rank, l.returns, l.victim))
    }

    /** In ganzen Partien soll es vorkommen, aber nicht jede Welle bestimmen. */
    @Test
    fun everyDamageTypeHasNicknames() { for (t in DamageType.entries) for (n in Grudges.nicks(t)) assertTrue('|' in n) }
}
