package de.taymaerz.abyssal.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TwistTest {
    private fun game(t: WaveTwist): Game {
        for (seed in 1L..400L) { val i = (0 until 50).firstOrNull { WaveTwist.at(it, GameLength.MITTEL, seed) == t } ?: continue
            return Game(seed).also { it.length = GameLength.MITTEL; it.chooseFaction(Faction.ORKS); it.waveIndex = i } }
        error("nie: $t")
    }

    @Test
    fun aboutEveryFourthWaveIsSpecial() {
        for (seed in 1L..40L) for (l in GameLength.entries) {
            val t = (0 until l.waves).map { WaveTwist.at(it, l, seed) }
            if (l == GameLength.KLASSISCH) { assertTrue(t.all { it == null }); continue }
            assertTrue(t.count { it != null } in l.waves / 6..l.waves / 3, "$l $seed: ${t.count { it != null }}")
            assertTrue(t.zipWithNext().none { (a, b) -> a != null && b != null }, "nie zwei nacheinander")
            for (i in t.indices) if (i < 3 || Waves.isBossWave(i, l.waves)) assertNull(t[i])
            if (l.waves >= 100) assertTrue(t.filterNotNull().toSet().size >= 8, "viel Abwechslung")
        }
    }

    @Test
    fun compositionFollowsTheTheme() {
        val g = game(WaveTwist.SCHUETZENFEST); val plain = Waves.build(g.length, g.difficulty, g.layoutSeed)
        assertTrue(g.waves[g.waveIndex].none { it == HeroType.KNAPPE || it == HeroType.SCHILDRITTER } && HeroType.BOGEN in g.waves[g.waveIndex])
        val p = game(WaveTwist.PILGERZUG); assertEquals(Waves.build(p.length, p.difficulty, p.layoutSeed)[p.waveIndex].size * 2, p.waves[p.waveIndex].size)
        assertEquals(plain[0], g.waves[0])
        // Nach dem Laden dieselben Wellen
        val l = SaveGame.load(SaveGame.save(g, 0L)).first; assertEquals(g.waves, l.waves); assertEquals(WaveTwist.SCHUETZENFEST, l.twistAt())
    }

    @Test
    fun everyTwistPlaysThrough() {
        for (t in WaveTwist.entries) {
            val g = game(t); g.cards.clear(); g.newDay(); assertTrue(g.cards.any { t.label in it.title }, "$t angekündigt")
            repeat(14) { g.spawnCreature(rosterOf(Faction.ORKS)[it % 6]).also { c -> c.x = g.heartX + 0.5f + it % 5 - 2; c.y = g.heartY - 2.5f } }
            g.startWave(); var n = 0; val seen = HashSet<Hero>()
            while (g.waveActive && !g.gameOver && n++ < 6000) { g.food = 200f; g.heartHp = g.heartMax; for (c in g.creatures) c.hp = c.maxHp; g.update(0.1f, n * 100L); seen += g.heroes.filter { !it.npc && it.band < 0 } }
            assertTrue(!g.waveActive, "$t wird fertig"); assertTrue(seen.isNotEmpty() && seen.filter { !it.boss }.all { it.twist == t }, "$t auf allen")
        }
    }

    @Test
    fun numbersWork() {
        val g = game(WaveTwist.FACKELZUG); g.startWave(); g.update(0.1f, 0L); val h = assertNotNull(g.heroes.firstOrNull())
        assertEquals(0.5f, twistFactor(h, DamageType.FEUER)); assertEquals(1.5f, twistFactor(h, DamageType.FROST)); assertEquals(1f, twistFactor(h, DamageType.HIEB))
        val b = game(WaveTwist.BLUTSCHWUR); b.startWave(); repeat(80) { b.update(0.1f, 0L) }
        val (x, y) = b.heroes.filter { it.twist != null }; val before = y.atk; b.twistFall(x); assertEquals(before * 1.06f, y.atk, 0.001f)
    }
}
