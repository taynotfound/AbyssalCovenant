package de.taymaerz.abyssal.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Zwischenfälle: Ziege, Frosch, Elster, Käse, Schwein, Pfeffer, Plumpsklo, Streik. */
class MishapTest {
    private fun game(units: Int = 4): Game = Game(31).also { g ->
        g.chooseFaction(Faction.BUND); g.creatures.clear(); g.heroes.clear()
        for (y in 24..33) for (x in 8..18) { val i = g.idx(x, y); g.tiles[i] = Tile.FLOOR; g.building[i] = -1; g.trap[i] = -1 }
        for (x in 12..14) g.tiles[g.idx(x, 34)] = Tile.FLOOR
        repeat(units) { k -> g.spawnCreature(Body.ROTZAHN).also { it.x = 9.5f + k * 2; it.y = 28.5f } }
    }
    private fun play(g: Game, max: Int = 450, seen: (Caper) -> Unit = {}) { var n = 0; while (g.caper != null && n++ < max) { g.updateMishaps(0.1f); g.caper?.let(seen) } }

    @Test
    fun goatFloorsPeopleAndThrowsRiders() {
        val g = game(); val c = g.creatures[0]; val m = Mount(Mounts.of(Faction.BUND)[0]); g.mounts += m; g.assignMounts()
        val rider = g.creatures.first { it.mount != null }
        assertTrue(g.startMishap(Mishap.ZIEGE)); assertNotNull(g.caper); play(g)
        assertNull(g.caper); assertTrue(g.creatures.all { it.mind.dizzy > 0f }); assertNull(rider.mount); assertEquals(CreatureState.AKTIV, c.state)
        for (u in g.creatures) assertTrue(g.walkable(u.x.toInt(), u.y.toInt()))
    }

    @Test
    fun frogBlindsThreeAndThenComesForYou() {
        val g = game(5); assertTrue(g.startMishap(Mishap.FROSCH)); play(g)
        assertEquals(3, g.creatures.count { it.mind.frog > 0f }); assertEquals(1, g.frogOnScreen)
    }

    @Test
    fun magpieStealsAndGivesBackWhenTapped() {
        val g = game(); g.gold = 100f; g.startMishap(Mishap.ELSTER); var n = 0
        while (g.caper!!.loot <= 0f && n++ < 300) g.updateMishaps(0.1f)
        assertEquals(90f, g.gold, 0.01f); val m = g.caper!!
        assertNotNull(g.tapMishap(m.x, m.y)); assertEquals(115f, g.gold, 0.01f); assertNull(g.caper)
        g.gold = 5f; assertFalse(g.startMishap(Mishap.ELSTER))
    }

    @Test
    fun cheeseHurtsAttackersAndEndsAsFood() {
        val g = game(1); g.food = 50f; g.startMishap(Mishap.KAESE); val i = g.caper!!.path[2]
        val h = Hero(HeroType.PALADIN, i % g.W + 0.5f, i / g.W + 0.5f); g.heroes += h; val hp = h.hp
        play(g); assertTrue(h.hp < hp); assertEquals(75f, g.food, 0.01f)
    }

    @Test
    fun pigIsFoodForWhoeverIsFasterAndPepperSobersUp() {
        val g = game(); g.food = 50f; g.startMishap(Mishap.SCHWEIN); g.tapMishap(g.caper!!.x, g.caper!!.y); assertEquals(70f, g.food, 0.01f)
        g.startMishap(Mishap.SCHWEIN); play(g); assertEquals(55f, g.food, 0.01f)
        for (c in g.creatures) c.mind.drunk = 30f
        val h = Hero(HeroType.KNAPPE, 9f, 26f); g.heroes += h; g.startMishap(Mishap.NIESEN)
        assertTrue(g.creatures.all { it.mind.drunk == 0f }); assertEquals(1.5f, h.stun)
        g.startMishap(Mishap.DONNERBALKEN); assertEquals(6f, h.slow)
    }

    @Test
    fun strikeStopsImpsUntilPaid() {
        val g = game(); g.gold = 50f; if (g.imps.isEmpty()) g.imps += Imp(10f, 30f)
        assertTrue(g.startMishap(Mishap.STREIK)); assertTrue(g.strike > 0f)
        assertNotNull(g.tapMishap(g.imps[0].x, g.imps[0].y)); assertEquals(0f, g.strike); assertEquals(40f, g.gold, 0.01f)
        assertNull(g.tapMishap(g.imps[0].x, g.imps[0].y))
    }

    @Test
    fun theyComeByThemselvesButNeverInMatches() {
        val g = game(); g.mishapTimer = 0.05f; g.updateMishaps(0.1f)
        assertEquals(1, g.mishapsSeen); assertEquals(1, g.mishapNews.size); assertTrue(g.mishapTimer >= Mishap.PAUSE)
        val l = SaveGame.load(SaveGame.save(g, 1_800_000_000_000L)).first
        assertEquals(1, l.mishapsSeen); assertEquals(g.mishapTimer.toInt().toFloat(), l.mishapTimer); assertNull(l.caper)
        val p = Game(31, pvpPlayers = 2); p.chooseFaction(Faction.BUND); p.mishapTimer = 0.05f; repeat(5) { p.updateMishaps(0.1f) }
        assertEquals(0, p.mishapsSeen)
    }

    @Test
    fun everyMishapExplainsItselfInBothLanguages() {
        for (m in Mishap.entries) { Lang.english = false; val de = m.info; Lang.english = true; val en = m.info; Lang.english = false; assertTrue(de != en && de.length in 80..260 && en.length in 80..260, m.name) }
    }
}
