package de.taymaerz.abyssal.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Neutrale Gebäude: auftauchen, Besitzer, Wirkung für beide Seiten, weiterziehen. */
class WonderTest {
    private fun game(k: WonderKind): Pair<Game, Wonder> {
        val g = Game(31); g.chooseFaction(Faction.BUND); g.creatures.clear(); g.heroes.clear(); g.cards.clear()
        for (y in 22..33) for (x in 6..20) { val i = g.idx(x, y); g.tiles[i] = Tile.FLOOR; g.building[i] = -1; g.trap[i] = -1; g.room[i] = -1 }
        val w = Wonder(k, 12, 27, g.day + 2); g.wonders += w
        return g to w
    }
    private fun Game.mine(x: Float = 12.5f, y: Float = 28f) = spawnCreature(Body.ROTZAHN).also { it.x = x; it.y = y }
    private fun Game.foe(x: Float = 12.5f, y: Float = 28f) = Hero(HeroType.PALADIN, x, y).also { heroes += it }
    private fun Game.run(s: Float) { var t = 0f; while (t < s) { updateWonders(0.1f); t += 0.1f } }

    @Test
    fun whoeverStandsThereAloneHoldsIt() {
        val (g, w) = game(WonderKind.KRIEGSTROMMEL); g.run(0.2f); assertEquals(Holder.NIEMAND, w.holder)
        val c = g.mine(); g.run(0.2f); assertEquals(Holder.DU, w.holder); assertEquals(1.15f, g.wonderMight()); assertEquals(1f, g.wonderFoeMight())
        val h = g.foe(); g.run(0.2f); assertEquals(Holder.DU, w.holder)
        c.x = 7f; g.run(0.2f); assertEquals(Holder.FEIND, w.holder); assertEquals(1.15f, g.wonderFoeMight())
        g.heroes -= h; g.run(0.2f); assertEquals(Holder.FEIND, w.holder)
    }

    @Test
    fun effectsWorkForBothSides() {
        game(WonderKind.HEILQUELLE).let { (g, w) -> val c = g.mine(); c.hp = 5f; g.run(1f); assertTrue(c.hp > 5f); g.creatures.clear(); val h = g.foe(); h.hp = 5f; g.run(1f); assertEquals(Holder.FEIND, w.holder); assertTrue(h.hp > 5f) }
        game(WonderKind.GOLDESEL).let { (g, w) -> g.gold = 50f; w.holder = Holder.DU; g.run(20.2f); assertEquals(65f, g.gold); w.holder = Holder.FEIND; g.run(20.2f); assertEquals(57f, g.gold) }
        game(WonderKind.BLITZTURM).let { (g, w) -> w.holder = Holder.DU; val h = g.foe(12.5f, 31f); val c = g.mine(12.5f, 32f); val hp = c.hp; g.run(4.2f); assertTrue(h.hp < h.maxHp); assertEquals(hp, c.hp) }
        game(WonderKind.HEXENHAUS).let { (g, w) -> w.holder = Holder.DU; val h = g.foe(12.5f, 31f); g.run(15.2f); assertTrue(h.hexed > 0f); g.heroes.clear(); w.holder = Holder.FEIND; val c = g.mine(12.5f, 32f); g.run(15.2f); assertTrue(c.mind.dizzy > 0f) }
        game(WonderKind.GALGEN).let { (g, w) -> w.holder = Holder.FEIND; val c = g.mine(12.5f, 31f); g.run(0.2f); assertTrue(c.gummed > 0f) }
        game(WonderKind.JAHRMARKT).let { (g, w) -> w.holder = Holder.DU; g.gold = 50f; g.run(10f); assertEquals(54f, g.gold, 0.1f) }
    }

    @Test
    fun peopleWalkThereOnRequest() {
        val (g, w) = game(WonderKind.GOLDESEL); repeat(4) { g.mine(7.5f + it, 32.5f) }
        assertNull(g.claimWonder(w)); assertEquals(3, g.creatures.count { it.mind.claim >= 0 })
        var n = 0; while (w.holder != Holder.DU && n++ < 400) { for (c in g.creatures) g.wonderErrand(c, 0.1f); g.updateWonders(0.1f) }
        assertEquals(Holder.DU, w.holder); g.creatures.clear(); assertNotNull(g.claimWonder(w))
    }

    @Test
    fun theWheelTurnsOnceADay() {
        val (g, w) = game(WonderKind.GLUECKSRAD); assertNull(g.spinWheel(w)); w.holder = Holder.DU
        val said = HashSet<String>(); repeat(80) { g.gold = 100f; assertNotNull(g.spinWheel(w)).also(said::add); assertNull(g.spinWheel(w)); g.day++ }
        assertTrue(said.size >= 8)
        w.holder = Holder.FEIND; g.gold = 100f; g.day = 1; g.wondersNewDay(); assertEquals(80f, g.gold)
    }

    @Test
    fun theyComeStayTwoDaysAndLeave() {
        val g = game(WonderKind.GALGEN).first; g.wonders.clear(); g.day = 2; g.wondersNewDay()
        val w = g.wonders.single(); assertEquals(1, g.cards.size); assertTrue(g.walkable(w.x, w.y)); w.holder = Holder.FEIND
        val l = SaveGame.load(SaveGame.save(g, 1_800_000_000_000L)).first
        assertEquals(w.kind, l.wonders.single().kind); assertEquals(Holder.FEIND, l.wonders.single().holder); assertEquals(w.x, l.wonders.single().x)
        g.day = 4; g.wondersNewDay(); assertTrue(w !in g.wonders)
        repeat(30) { g.day++; g.wondersNewDay(); assertTrue(g.wonders.size <= WonderKind.MAX) }
        g.wonders.clear(); val b = g.raiseWonder(WonderKind.GALGEN)!!; g.building[g.idx(b.x, b.y)] = 0; g.updateWonders(0.1f); assertTrue(g.wonders.isEmpty())
    }
}
