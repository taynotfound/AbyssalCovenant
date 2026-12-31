package de.taymaerz.abyssal.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Nachleben: beide Heere werden kopiert, die Kopien werden stärker, wer länger steht, gewinnt. */
class AfterlifeTest {
    private fun game(len: GameLength = GameLength.KURZ, diff: Difficulty = Difficulty.NORMAL, seed: Long = 31) =
        Game(seed).also { it.length = len; it.difficulty = diff; it.winRule = WinRule.NACHLEBEN; it.chooseFaction(Faction.BUND); it.cards.clear() }
    private fun Game.beat() { heroes.clear(); echoes.clear(); repeat(6) { update(0.05f, 1L) } }

    @Test
    fun copiesOfTheOtherComeThroughTheGate() {
        val g = game(); val w = g.meetWiderpart()!!; assertTrue(w.faction != Faction.BUND); val n = w.army.size
        g.startWave(); assertTrue(g.waveActive); assertEquals(n, g.echoes.size); assertTrue(g.waveQueue.isEmpty())
        var t = 0; while (g.echoes.isNotEmpty() && t++ < 400) g.update(0.05f, 1L)
        val h = g.heroes.first { it.echo }; assertNotNull(h.look); assertTrue(h.look in w.army)
        assertEquals(h.look!!.stats.hp * 0.35f, h.maxHp, 0.5f)
        g.beat(); assertFalse(g.waveActive); assertEquals(1, g.waveIndex); assertTrue(g.echoStrength() > 0.35f)
    }

    @Test
    fun yourArmyHurtsTheOtherAndFallenGoAlong() {
        val g = game(); val w = g.meetWiderpart()!!; g.creatures.clear(); assertEquals(0f, g.echoHurt(w))
        repeat(3) { g.spawnCreature(Body.ROTZAHN) }; val few = g.echoHurt(w)
        repeat(9) { g.spawnCreature(Body.ROTZAHN) }; val many = g.echoHurt(w); assertTrue(many > few, "$few $many"); assertTrue(many <= Afterlife.MAX_HURT)
        g.creatures.clear(); g.fallenCreature(g.spawnCreature(Body.ROTZAHN), DamageType.entries[0], null); g.creatures.clear(); assertEquals(1, g.shades.size)
        repeat(9) { g.shades += Body.ROTZAHN }; assertTrue(g.echoHurt(w) > 0f)
        g.startWave(); g.beat(); assertTrue(g.shades.isEmpty()); assertTrue(w.heart < 100f)
    }

    @Test
    fun theirHeartFallingWinsEvenMidRound() {
        val g = game(); val w = g.meetWiderpart()!!; repeat(12) { g.spawnCreature(Body.ROTZAHN) }
        w.heart = 2f; g.startWave(); g.heartHp = 1000f; var t = 0; while (!g.victory && t++ < 600) g.update(0.05f, 1L)
        assertTrue(g.victory); assertEquals(WinKind.AFTERLIFE, g.winKind); assertTrue(g.waveActive)
        val o = game(); o.win(WinKind.SURVIVE); o.win(WinKind.TECHNOLOGY); assertFalse(o.victory)
        o.gold = 9999f; o.checkVictory(); assertFalse(o.victory)
    }

    @Test
    fun afterTheLastRoundTheHealthierHeartWins() {
        for (won in listOf(true, false)) {
            val g = game(GameLength.KLASSISCH); g.creatures.clear(); g.waveIndex = g.waveCount - 1; val w = g.meetWiderpart()!!; w.heart = 50f
            g.startWave(); g.heartHp = if (won) g.heartMax else 10f; g.beat(); assertEquals(won, g.victory); assertEquals(!won, g.gameOver)
        }
    }

    @Test
    fun savedMidRoundItGoesOn() {
        val g = game(); val w = g.meetWiderpart()!!; repeat(12) { g.spawnCreature(Body.ROTZAHN) }; w.heart = 80f; g.shades += Body.ROTZAHN
        g.startWave(); repeat(100) { g.update(0.05f, 1L) }; assertTrue(w.heart < 80f)
        val l = SaveGame.load(SaveGame.save(g, 1_800_000_000_000L)).first
        assertTrue(l.inAfterlife && l.waveActive); assertEquals(w.heart, l.widerpart!!.heart, 0.01f); assertEquals(w.pending, l.widerpart!!.pending, 0.01f); assertEquals(w.losses, l.widerpart!!.losses)
        assertEquals(g.echoes.map { it.body }, l.echoes.map { it.body }); assertEquals(g.heroes.map { it.look to it.echo }, l.heroes.map { it.look to it.echo })
        val i = l.waveIndex; var n = 0; while (l.waveActive && n++ < 4000) { l.heartHp = l.heartMax; l.food = 200f; l.heroes.forEach { it.hp -= 2f }; l.update(0.1f, n * 100L) }; assertEquals(i + 1, l.waveIndex)
        // Notausgang: die Runde beginnt mit dem Stand davor
        val o = SaveGame.load(withoutFight(SaveGame.save(g, 1_800_000_000_000L))!!).first; assertEquals(80f, o.widerpart!!.heart); assertEquals(w.army, o.widerpart!!.army); assertTrue(Body.ROTZAHN in o.shades); assertFalse(o.waveActive)
        assertNull(Game(3).also { it.chooseFaction(Faction.BUND) }.meetWiderpart())
    }

    /** Ein Heer, das im Takt mitwächst, gewinnt in absehbarer Zeit; ein stehen gebliebenes nicht. */
    @Test
    fun aGrowingArmyWinsInReasonableTime() {
        fun rounds(diff: Difficulty, grow: Float): Int {
            val g = game(GameLength.KURZ, diff); g.creatures.clear(); g.meetWiderpart(); var have = 3f
            while (g.waveIndex < g.waveCount && !g.victory) {
                while (g.creatures.size < have.toInt().coerceAtMost(24)) g.spawnCreature(Body.ROTZAHN).also { it.xp = g.waveIndex * 12f }
                g.heartHp = g.heartMax; g.startWave(); g.updateAfterlife(60f); if (g.victory) break
                g.heroes.clear(); g.echoes.clear(); g.finishWave(); have += grow
            }
            return if (g.victory) g.waveIndex + 1 else 99
        }
        val r = Difficulty.entries.associateWith { rounds(it, 2f) }
        assertTrue(r[Difficulty.NORMAL]!! in 6..22, "$r"); assertTrue(r[Difficulty.LEICHT]!! <= r[Difficulty.NORMAL]!!)
        assertTrue(rounds(Difficulty.NORMAL, 0f) >= 24); assertTrue(rounds(Difficulty.SCHWER, 3f) < 20); assertTrue(rounds(Difficulty.ALPTRAUM, 4f) < 20)
    }

    /** Fallen alle Kopien, bevor drüben fertig gekämpft ist, zählt das Ende trotzdem sofort. */
    @Test
    fun winningEarlyInTheRoundStillEndsIt() {
        val g = game(); val w = g.meetWiderpart()!!; repeat(12) { g.spawnCreature(Body.ROTZAHN) }
        w.heart = 2f; g.startWave(); g.echoes.clear(); g.heroes.clear(); g.finishWave()
        assertEquals(0f, w.heart); assertTrue(g.victory); assertEquals(WinKind.AFTERLIFE, g.winKind)
    }
}
