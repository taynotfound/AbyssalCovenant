package de.taymaerz.abyssal.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Haltungen, Tribute, verbündeter Sieg und die Siegbedingung „Alle Gegner vernichten“. */
class AllianceTest {
    private val now = 1_800_000_000_000L
    private fun solo(npcs: Int = 3, rule: WinRule = WinRule.KLASSISCH) = Game(21, soloNpcs = npcs).also { g ->
        g.chooseFaction(Faction.BUND); g.cards.clear(); g.winRule = rule; g.gold = 900f; g.basalt = 900f; g.food = 900f; g.devotion = 50f
        for (n in g.npcs) { n.digHallNow(g); g.regardOf(n) }
    }
    private fun Game.ally(n: Npc) { n.regard = 80; assertNull(setStance(n, Npc.State.TRUCE)); assertNull(setStance(n, Npc.State.ALLY)) }

    @Test
    fun tributeBuysATruceAndThenAnAlliance() {
        val g = solo(); val n = g.npcs[0]
        n.regard = 10
        assertNotNull(g.setStance(n, Npc.State.TRUCE)); assertNotNull(g.setStance(n, Npc.State.ALLY))
        assertNull(g.payTribute(n, Tribute.GOLD)); assertEquals(24, n.regard); assertEquals(800f, g.gold)
        assertNotNull(g.payTribute(n, Tribute.GOLD), "nur einmal am Tag")
        assertNull(g.setStance(n, Npc.State.TRUCE)); assertFalse(n.hostile)
        assertNotNull(g.setStance(n, Npc.State.ALLY), "noch zu wenig Ansehen")
        n.regard = 60; assertNull(g.setStance(n, Npc.State.ALLY))
        g.building[g.idx(g.heartX, g.heartY - 3)] = BuildingType.MARKT.ordinal
        assertEquals(18, g.tributeRegard(Tribute.GOLD), "mit Markt geht weniger verloren")
    }

    @Test
    fun aTruceStopsSquadsAndAnAllyHelps() {
        val g = solo(1); val n = g.npcs[0]; g.waveIndex = 1
        g.heroes += Hero(HeroType.KNAPPE, 5f, 5f).also { it.npc = true; it.band = n.band }
        n.regard = 70; assertNull(g.setStance(n, Npc.State.TRUCE)); assertTrue(g.heroes.none { it.npc })
        val raids = n.raids; repeat(400) { n.update(g, 1f) }; assertEquals(raids, n.raids, "keine Trupps in der Waffenruhe")
        val dug = n.dug; assertTrue(dug > 0)
        assertNull(g.setStance(n, Npc.State.ALLY)); assertTrue(g.stairNpcs().isEmpty(), "Verbündete halten ihre Treppe")
        val before = g.creatures.size; g.startWave(); assertTrue(g.creatures.size > before); assertTrue(g.stairQueue.isEmpty())
    }

    @Test
    fun nemesesCannotBothBeAlliesAndAreGratefulForAFall() {
        val g = solo(3); val a = g.npcs[0]; val foe = g.grudgeOf(a)!!
        g.ally(foe); a.regard = 90
        assertNull(g.setStance(a, Npc.State.TRUCE)); assertNotNull(g.setStance(a, Npc.State.ALLY))
        val h = solo(3); h.npcs.forEach { it.regard = 0 }
        h.defeatNpc(h.npcs[1])
        assertEquals(40, h.npcs[0].regard); assertEquals(-10, h.npcs[2].regard)
    }

    @Test
    fun betrayalCostsRegardAndHoldsUntilTomorrow() {
        val g = solo(3); val n = g.npcs[0]; g.ally(n); val other = g.npcs[1].also { it.regard = 30 }
        assertNull(g.setStance(n, Npc.State.HOSTILE)); assertTrue(n.hostile); assertEquals(20, n.regard); assertEquals(10, other.regard)
        val team = g.creatures.filter { it.available }.take(1)
        assertNotNull(g.assaultNpc(team, now, n)); g.day++; assertNull(g.assaultNpc(team, now, n))
    }

    @Test
    fun alliesStrikeButLeaveTheLastBlowAndLeaveWhenDisappointed() {
        val g = solo(2); val n = g.npcs[0]; val foe = g.npcs[1]; g.ally(n)
        repeat(60) { g.allianceDay(n) }
        assertEquals(Npc.HEART_HP * Alliance.ALLY_FLOOR, foe.heartHp, 0.01f); assertTrue(foe.hostile)
        n.regard = 10; g.allianceDay(n); assertEquals(Npc.State.TRUCE, n.state)
        n.regard = -40; g.allianceDay(n); assertTrue(n.hostile)
    }

    @Test
    fun aBeatenCultSuesForPeaceOnce() {
        val g = solo(1); val n = g.npcs[0]; n.regard = -80
        g.strikeNpcHeart(n, 220f, null); assertTrue(n.pleaded); assertTrue(n.regard!! >= Alliance.TRUCE_AT)
        assertNull(g.setStance(n, Npc.State.TRUCE)); assertEquals(0f, g.strikeNpcHeart(n, 50f, null))
    }

    @Test
    fun annihilationNeedsEveryHeartstone() {
        val g = solo(2, WinRule.VERNICHTUNG)
        g.win(WinKind.SURVIVE); g.gold = Balance.ECONOMY_GOAL; g.techs += Tech.entries; g.checkVictory(); assertFalse(g.victory)
        g.defeatNpc(g.npcs[0]); assertFalse(g.victory)
        assertNull(g.destroyNpc(g.npcs[0])); g.defeatNpc(g.npcs[1])
        assertTrue(g.victory); assertEquals(WinKind.ANNIHILATION, g.winKind)
        val c = solo(1); c.defeatNpc(c.npcs[0]); assertFalse(c.victory, "klassisch zählt das nicht")
    }

    @Test
    fun alliedVictorySparesAlliesButNeedsOneFall() {
        val g = solo(2, WinRule.VERNICHTUNG); g.ally(g.npcs[0]); assertFalse(g.victory)
        g.defeatNpc(g.npcs[1]); assertTrue(g.victory)
        val h = solo(2, WinRule.VERNICHTUNG).also { it.alliedVictory = false }; h.ally(h.npcs[0]); h.defeatNpc(h.npcs[1])
        assertFalse(h.victory); assertEquals(listOf(h.npcs[0]), h.foesLeft())
        val all = solo(1, WinRule.VERNICHTUNG); all.ally(all.npcs[0]); assertFalse(all.victory, "nur Freunde ist kein Sieg")
    }

    @Test
    fun theLastWaveDoesNotEndAnAnnihilationGame() {
        val g = solo(1, WinRule.VERNICHTUNG); g.waveIndex = g.waveCount - 1; g.finishWave()
        assertFalse(g.victory); repeat(400) { g.update(0.5f, now) }; assertFalse(g.victory)
    }

    @Test
    fun everythingIsSaved() {
        val g = solo(3, WinRule.VERNICHTUNG); g.alliedVictory = false; g.ally(g.npcs[2]); g.npcs[0].pactDay = 4
        val l = SaveGame.load(SaveGame.save(g, now)).first
        assertEquals(WinRule.VERNICHTUNG, l.winRule); assertFalse(l.alliedVictory)
        assertEquals(Npc.State.ALLY, l.npcs[2].state); assertEquals(80, l.npcs[2].regard); assertEquals(4, l.npcs[0].pactDay)
    }

    // ---------- Mitspieler ----------

    private fun versus(seat: Int, players: Int = 3) = Game(5, pvpPlayers = players, pvpSeat = seat).also { it.chooseFaction(Faction.BUND); it.cards.clear(); it.gold = 500f }
    private fun sync(vararg gs: Game) { repeat(2) { for (a in gs) for (b in gs) if (a !== b) b.readPeer(a.pvp!!.seat, "S${a.pvp!!.seat}", false, a.pvpInfo()) } }

    @Test
    fun playersAreAlliedOnlyWhenBothAgree() {
        val a = versus(0); val b = versus(1); val c = versus(2); sync(a, b, c)
        assertNull(a.setAlly(1, true)); sync(a, b, c); assertFalse(a.allied(1)); assertTrue(0 in b.alliedBy)
        assertNull(b.setAlly(0, true)); sync(a, b, c); assertTrue(a.allied(1) && b.allied(0))
        assertNotNull(a.marchOnPeer(a.creatures.take(1), 1)); assertNotNull(a.setAlly(2, true), "ein Gegner bleibt")
        repeat(20) { assertEquals(2, a.raidTarget().third) }
        a.setAlly(1, false); sync(a, b, c); assertFalse(b.allied(0)); assertNotNull(b.allyShield(0), "bis morgen gilt es noch"); b.day++; assertNull(b.allyShield(0))
    }

    @Test
    fun alliesWinTogetherAndSendTribute() {
        val a = versus(0); val b = versus(1); val c = versus(2); sync(a, b, c)
        a.setAlly(1, true); b.setAlly(0, true); sync(a, b, c)
        b.gold = 100f; val had = b.gold; assertNull(a.sendTribute(1, Tribute.GOLD)); sync(a, b, c); assertEquals(had + 70f, b.gold); assertEquals(400f, a.gold)
    }

    @Test
    fun theAlliedVictoryArrivesInAnyOrder() {
        for (victimFirst in listOf(true, false)) {
            val all = List(4) { versus(it, 4) }; val (a, b, c, d) = all; sync(*all.toTypedArray())
            a.setAlly(1, true); b.setAlly(0, true); sync(*all.toTypedArray())
            // a nimmt das Dorf von c ein; c merkt es auf dem eigenen Gerät.
            c.fallenTo = 0; c.matchWinner = 0; c.gameOver = true
            a.conquered = 2; a.matchWinner = 0; a.win(WinKind.CONQUEST)
            sync(*(if (victimFirst) listOf(c, a, b, d) else listOf(a, b, c, d)).toTypedArray())
            assertTrue(a.victory && b.victory, "beide Verbündete gewinnen"); assertEquals(0, b.matchWinner)
            assertTrue(c.gameOver && !c.victory); assertTrue(d.gameOver && !d.victory)
        }
    }
}
