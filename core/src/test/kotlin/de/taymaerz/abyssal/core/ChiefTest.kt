package de.taymaerz.abyssal.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ChiefTest {
    private fun game(b: Chief): Game {
        for (seed in 1L..200L) { val i = (0 until 49).firstOrNull { Chief.at(it, 50, seed) == b } ?: continue
            return Game(seed).also { it.length = GameLength.MITTEL; it.chooseFaction(Faction.ORKS); it.waveIndex = i } }
        error("nie: $b")
    }
    private fun army(g: Game, n: Int, dy: Float = -2.5f) = repeat(n) { g.spawnCreature(rosterOf(Faction.ORKS)[it % 6]).also { c -> c.x = g.heartX + 0.5f + it % 5 - 2; c.y = g.heartY + dy } }

    @Test
    fun aldricOnlyLeadsTheLastWave() {
        for (seed in 1L..20L) for (l in GameLength.entries) {
            val n = l.waves; assertNull(Chief.at(n - 1, n, seed)); val c = (0 until n).mapNotNull { Chief.at(it, n, seed) }
            when (l) { GameLength.KLASSISCH -> assertEquals(0, c.size); GameLength.KURZ -> assertEquals(1, c.size); GameLength.MITTEL -> assertEquals(3, c.size)
                else -> assertEquals(Chief.entries.toSet(), c.toSet()) }
            for (k in c.chunked(5)) assertEquals(k.size, k.toSet().size, "keiner doppelt, bevor alle da waren")
        }
    }

    @Test
    fun everyChiefFightsAndFalls() {
        for (b in Chief.entries) {
            val g = game(b); army(g, 16); g.cards.clear(); g.startWave(); val pulses = g.pulseEvents; val relics = g.relics; var n = 0; var met: Hero? = null
            val titles = HashSet<String>()
            while (g.waveActive && !g.gameOver && n++ < 9000) { g.food = 200f; g.heartHp = g.heartMax; for (c in g.creatures) c.hp = c.maxHp; g.update(0.1f, n * 100L); g.heroes.firstOrNull { it.boss }?.let { met = it }; titles += g.cards.map { it.title }; g.cards.clear() }
            assertTrue(!g.waveActive, "$b wird fertig"); assertEquals(b, assertNotNull(met).chief); assertEquals(b.label, met!!.title)
            assertTrue(g.pulseEvents > pulses, "$b setzt seine Fähigkeit ein"); assertEquals(relics + 1, g.relics); assertTrue(titles.count { b.label in it } == 2, "$titles")
        }
    }

    @Test
    fun abilitiesDoWhatTheyPromise() {
        fun duel(b: Chief): Pair<Game, Hero> { val g = game(b); g.creatures.clear(); g.heroes.clear(); val h = Hero(HeroType.ALDRIC, g.heartX + 0.5f, g.heartY - 3f); h.chief = b; g.heroes += h; g.startWave(); g.waveQueue.clear(); return g to h }
        duel(Chief.GLOECKNER).let { (g, h) -> army(g, 3); g.updateChief(h, Chief.GLOECKNER, 9f); assertTrue(g.creatures.filter { it.fighting }.all { it.cooldown >= 1.6f }) }
        duel(Chief.OBERIN).let { (g, h) -> army(g, 1); g.updateChief(h, Chief.OBERIN, 9f); assertEquals(1, g.heroes.count { it.type == HeroType.PRIESTERIN }) }
        duel(Chief.HENKER).let { (g, h) -> army(g, 3); val w = g.creatures[1]; w.hp = w.maxHp * 0.3f; g.updateChief(h, Chief.HENKER, 9f); assertTrue(w.hp <= 0f || w.state == CreatureState.VERWUNDET || w !in g.creatures); assertEquals(g.creatures[0].maxHp, g.creatures[0].hp) }
        duel(Chief.KANONIKUS).let { (g, h) -> army(g, 3); g.updateChief(h, Chief.KANONIKUS, 9f); assertTrue(g.creatures.count { it.hp < it.maxHp } >= 2) }
        duel(Chief.MINNESAENGER).let { (g, h) -> army(g, 3); g.updateChief(h, Chief.MINNESAENGER, 9f); assertEquals(1, g.creatures.count { it.cooldown >= 4f }) }
        // Niemand da: keine verschwendete Vorstellung
        duel(Chief.KANONIKUS).let { (g, h) -> val p = g.pulseEvents; g.updateChief(h, Chief.KANONIKUS, 9f); assertEquals(p, g.pulseEvents) }
    }
}
