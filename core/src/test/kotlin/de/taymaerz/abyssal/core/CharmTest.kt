package de.taymaerz.abyssal.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Wochen, Glück, Moral, Kombo und die Karten nach der Welle. */
class CharmTest {
    private fun game(seed: Long = 4) = Game(seed).also { it.chooseFaction(Faction.BUND); it.cards.clear() }

    @Test
    fun everyThirdDayStartsANewWeek() {
        val g = game(); assertNull(g.week); val seen = ArrayList<Week>()
        repeat(12) { g.newDay(); assertTrue(g.weekLeft in 1..3); if ((g.day - 1) % 3 == 0) { assertEquals(3, g.weekLeft); seen += g.week!! } }
        assertEquals(4, seen.size); for ((a, b) in seen.zipWithNext()) assertTrue(a != b)
        for (en in listOf(false, true)) { Lang.english = en; for (w in Week.entries) { assertTrue('|' !in w.label + w.text); assertTrue(w.effects().isNotEmpty()) } }; Lang.english = false
        val v = Game(3, pvpPlayers = 2); v.chooseFaction(Faction.BUND); repeat(7) { v.newDay() }; assertNull(v.weekNow); assertEquals(0f, v.luckOf(v.creatures.first()))
    }

    @Test
    fun luckAndMoraleFollowWeekAndCheer() {
        val g = game(); val c = g.spawnCreature(Body.ROTZAHN); c.mind.cheer = 50f
        fun mean() = (1..4000).map { g.rollLuck(c) }.average()
        assertEquals(1.04, mean(), 0.03); g.week = Week.FURUNKEL; assertEquals(1.14, mean(), 0.04); g.week = Week.KATER; assertEquals(0.975, mean(), 0.03); g.week = null
        assertEquals(0, (1..500).sumOf { g.rollMorale(c) }); c.mind.cheer = 90f; assertTrue((1..500).sumOf { g.rollMorale(c) } > 15); c.mind.cheer = 10f; assertTrue((1..500).sumOf { g.rollMorale(c) } < -15)
        assertTrue(g.creatures.filter { it.isHerald }.all { g.moraleOf(it) == 0f })
    }

    @Test
    fun combosGrowAndBreak() {
        val g = game(); val c = g.spawnCreature(Body.ROTZAHN); val h = Hero(HeroType.PALADIN, 13f, 30f).also { it.hp = 9999f }; g.heroes += h
        repeat(26) { g.strikeHero(h, 3f, DamageType.HIEB, c) }; assertEquals(26, g.combo); assertTrue(Charm.shout(g.combo).isNotEmpty()); g.hurtHero(h, 1f, DamageType.GIFT); assertEquals(26, g.combo)
        g.updateCombo(3.1f); assertEquals(0, g.combo); assertEquals(26, g.bestCombo)
    }

    @Test
    fun aWaveIsJudgedAndOneCardIsPaidOut() {
        for (s in 1L..40L) {
            val g = game(s); g.beginShow(); if (s % 2 == 0L) { g.waveCombo = 500; g.waveKinds += DamageType.entries } else { g.stats.lossEvents += 9; g.heartHp = 10f }
            g.judgeWave(); val w = g.show!!; assertEquals(4, w.cards.size)
            assertEquals(if (s % 2 == 0L) ShowRank.SSS else ShowRank.F, w.rank); assertEquals(if (s % 2 == 0L) 0 else 2, w.cards.count { it.kind == PrizeKind.NIETE })
            val l = SaveGame.load(SaveGame.save(g, 1L)).first; assertEquals(w.cards.map { it.label }, l.show!!.cards.map { it.label }); assertEquals(w.score, l.show!!.score)
            val i = w.cards.indices.random(kotlin.random.Random(s)); val p = w.cards[i]; g.gold = 0f; g.essence = 0f; val n = g.creatures.size; val r = g.relics
            assertNotNull(g.flipCard(7)); assertNull(g.flipCard(i)); assertNotNull(g.flipCard(i))
            when (p.kind) { PrizeKind.GOLD -> assertEquals(p.amount.toFloat(), g.gold); PrizeKind.EINHEIT -> assertEquals(n + 1, g.creatures.size); PrizeKind.RELIKT -> assertEquals(r + 1, g.relics); else -> {} }
            assertNull(SaveGame.load(SaveGame.save(g, 1L)).first.show)
        }
    }

    @Test
    fun everyLineHasTwoLanguages() {
        for (s in Moods.LAST_WORDS + Moods.OBITS + Charm.DUDS + Charm.LUCKY + Charm.CLUMSY + Charm.EAGER + Charm.SULK) assertEquals(1, s.count { it == '|' }, s)
        assertEquals(Faction.entries.toSet(), Moods.FOLK.keys)
        val all = Moods.TALKS + Moods.CURSES + Moods.RETORTS; assertEquals(all.size, all.toSet().size)
    }

    @Test
    fun ranksAreSpreadInRealGames() {
        val seen = ArrayList<String>()
        for (s in 1L..4L) {
            val g = game(s); repeat(5) { g.spawnCreature(Body.ROTZAHN).xp = 200f }; var t = 0
            while (g.waveIndex < 3 && t++ < 30000 && !g.gameOver) { g.food = 200f; g.cards.clear(); g.pendingEvent = null; if (!g.waveActive && t % 400 == 0) g.startWave(); val w = g.waveIndex; g.update(0.1f, 1L); if (g.waveIndex > w) g.show!!.let { seen += "${it.rank}(${it.score}: ${it.combo}/${it.kinds}/${it.losses}/${it.heartLost})" } }
        }
        println("RANKS $seen"); assertTrue(seen.isNotEmpty())
    }
}
