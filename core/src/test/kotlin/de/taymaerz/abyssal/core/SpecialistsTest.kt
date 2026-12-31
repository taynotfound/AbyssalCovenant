package de.taymaerz.abyssal.core

import kotlin.test.*

class SpecialistsTest {
    private fun arena() = Game(5L).also { g -> g.creatures.clear(); for (y in 8..14) for (x in 5..15) { val i = g.idx(x, y); g.tiles[i] = Tile.FLOOR; g.room[i] = -1; g.building[i] = -1; g.trap[i] = -1 } }
    private fun Game.foe(t: HeroType, x: Float, y: Float) = Hero(t, x, y).also { heroes += it }

    @Test
    fun sapperDisarmsTrapsUnharmed() {
        val g = arena(); val i = g.idx(10, 11); g.trap[i] = TrapType.entries.first { it.effect == TrapEffect.SPIKES }.ordinal; g.trapUses[i] = 2
        val s = g.foe(HeroType.SPRENGMEISTER, 10.5f, 11.5f); g.triggerTrap(s, i)
        assertEquals(s.maxHp, s.hp); assertEquals(1, g.trapUses[i])
        val k = g.foe(HeroType.KNAPPE, 10.5f, 11.5f); g.triggerTrap(k, i)
        assertTrue(k.hp < k.maxHp)
    }

    @Test
    fun kegBlowsUpOnlyByFireOrLightningAndChains() {
        fun left(type: DamageType): Float {
            val g = arena(); val s = g.foe(HeroType.SPRENGMEISTER, 10f, 11f); g.foe(HeroType.SPRENGMEISTER, 11.2f, 11f).hp = 1f
            val far = g.foe(HeroType.PALADIN, 12.6f, 11f) // nur das zweite Fass erreicht ihn
            g.hurtHero(s, 9999f, type)
            return far.hp / far.maxHp
        }
        assertEquals(1f, left(DamageType.DUNKEL)); assertTrue(left(DamageType.FEUER) < 1f); assertTrue(left(DamageType.BLITZ) < 1f)
    }

    @Test
    fun bannerLiftsOthersAndItsFallStuns() {
        val g = arena(); val b = g.foe(HeroType.BANNER, 10f, 11f); val near = g.foe(HeroType.KNAPPE, 11f, 11f); val far = g.foe(HeroType.KNAPPE, 14.5f, 11f)
        assertTrue(g.underBanner(near)); assertFalse(g.underBanner(far)); assertFalse(g.underBanner(b))
        b.stun = 1f; assertFalse(g.underBanner(near)); b.stun = 0f
        g.hurtHero(b, 9999f, DamageType.HIEB)
        assertTrue(near.stun > 0f); assertEquals(0f, far.stun)
    }

    /** Sie ersetzen Leute, statt dazuzukommen, und die ersten Wellen bleiben zum Lernen einfach. */
    @Test
    fun specialistsReplaceAndComeLater() {
        var with = 0
        for (seed in 1L..20L) {
            val w = Waves.build(GameLength.KURZ, Difficulty.NORMAL, seed)
            assertTrue(w.take(3).flatten().all { it.ordinal < HeroType.ALDRIC.ordinal })
            with += w.count { HeroType.SPRENGMEISTER in it || HeroType.BANNER in it }
        }
        assertTrue(with in 160..380, "$with von 500 Wellen")
    }

    /** Ein Banner allein, oder nur mit Priesterinnen, darf keine Welle aufhalten. */
    @Test
    fun aLonelyBannerStillAdvances() {
        val g = Game(5L); g.creatures.clear(); g.waveActive = true
        val b = Hero(HeroType.BANNER, g.gateX + 0.5f, g.gateY + 0.5f).also { g.heroes += it }; g.heroes += Hero(HeroType.PRIESTERIN, g.gateX + 0.5f, g.gateY + 0.5f)
        val y = b.y; repeat(200) { g.update(0.1f, it * 100L) }
        assertTrue(b !in g.heroes || b.y != y || b.x != g.gateX + 0.5f)
    }

    @Test
    fun introducedOnce() {
        val g = Game(5L); g.length = GameLength.KLASSISCH; var n = 0
        for (i in 0 until g.waveCount) { g.waveIndex = i; g.cards.clear(); g.introduceSpecialists(); n += g.cards.size }
        assertEquals(2, n)
    }

    /** Wer kommt, ist immer bekannt; die Zahl erst nach dem Gerücht, und das überlebt das Speichern. */
    @Test
    fun scoutsKnowWhoTheTavernKnowsHowMany() {
        val g = Game(5L); g.waveIndex = 4; val today = g.waves[4]
        val seen = g.expected()
        assertEquals(today.toSet(), seen.map { it.type }.toSet()); assertTrue(seen.none { it.exact }); assertTrue(seen.none { e -> e.amount.any { it.isDigit() } })
        g.building[g.idx(g.heartX + 3, g.heartY)] = BuildingType.TAVERNE.ordinal; g.gold = 500f
        assertTrue(g.buyRumour(Rumour.WELLE).first)
        assertTrue(g.expected().all { it.exact }); assertEquals(today.size, g.expected().sumOf { it.count })
        assertEquals(4, SaveGame.load(SaveGame.save(g, 1L)).first.scoutedWave)
        g.waveIndex = 5; assertTrue(g.expected().none { it.exact }, "Gilt nur für eine Welle")
    }

    @Test
    fun scoutingNamesTheRightWeapons() {
        assertEquals(DamageType.FEUER, ArmorClass.SCHWER.weakTo().first()); assertEquals(DamageType.DUNKEL, ArmorClass.GEIST.weakTo().first())
        for (a in ArmorClass.entries) assertTrue(a.weakTo().isNotEmpty())
        val g = Game(5L); g.creatures.clear(); g.spawnCreature(Body.ROTZAHN)
        for (t in HeroType.entries) for ((b, n) in g.answersTo(t)) { assertEquals(Body.ROTZAHN, b); assertEquals(1, n) }
        g.waveIndex = g.waveCount - 1; assertEquals("1 ×", g.expected().first().amount, "Aldric kommt immer allein")
        g.waveIndex = g.waveCount; assertTrue(g.expected().isEmpty())
    }
}
