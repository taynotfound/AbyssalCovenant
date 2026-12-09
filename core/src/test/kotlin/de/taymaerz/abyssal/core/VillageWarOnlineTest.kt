package de.taymaerz.abyssal.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Online-Grundlage und KI: Züge als Text, Nachspielen auf anderem Gerät, Computergegner. */
class VillageWarOnlineTest {

    private fun war(count: Int, seed: Long) = VillageWar(seed).also { assertNull(it.start(count)) }

    /** Lässt nur die KI spielen und gibt die Zugliste als Text zurück. */
    private fun aiGame(count: Int, seed: Long, limit: Int = 4000): Pair<VillageWar, List<Pair<Int, String>>> {
        val w = war(count, seed)
        val moves = mutableListOf<Pair<Int, String>>()
        var steps = 0
        while (!w.over && steps++ < limit) {
            val move = assertNotNull(VillageWarAi.decide(w), "die KI hat immer einen Zug")
            val seat = w.turn
            assertNull(w.check(seat, move), "KI-Zug ist gültig: ${move.encode()}")
            val outcome = w.play(seat, move)
            assertNull(outcome.error, "KI-Zug klappt: ${move.encode()}")
            moves += seat to move.encode()
        }
        return w to moves
    }

    @Test
    fun movesSurviveTheWire() {
        val bodies = Body.entries.filter { it.roster }.take(3)
        val all = listOf(VillageWar.Move.Pick(bodies), VillageWar.Move.Attack(11), VillageWar.Move.Muster, VillageWar.Move.Recruit)
        for (m in all) assertEquals(m, VillageWar.Move.decode(m.encode()))
        assertNull(VillageWar.Move.decode("pick:GIBTESNICHT,A,B"))
        assertNull(VillageWar.Move.decode("attack:x"))
        assertNull(VillageWar.Move.decode("fly"))
    }

    @Test
    fun aiFinishesWarsOfEverySize() {
        for (count in listOf(2, 3, 6, 12)) for (seed in 1L..5L) {
            val (w, moves) = aiGame(count, seed)
            assertTrue(w.over, "$count Dörfer, Seed $seed: der Krieg endet (${moves.size} Züge, Runde ${w.round})")
            assertNotNull(w.winner)
        }
    }

    @Test
    fun replayOnAnotherDeviceGivesTheSameWar() {
        val (original, moves) = aiGame(5, 42)
        val copy = war(5, 42)
        for ((seat, text) in moves) assertNull(copy.play(seat, assertNotNull(VillageWar.Move.decode(text))).error)
        assertEquals(original.winner?.player, copy.winner?.player)
        assertEquals(original.round, copy.round)
        assertEquals(original.log, copy.log)
        for (i in original.villages.indices) {
            assertEquals(original.villages[i].gold, copy.villages[i].gold)
            assertEquals(original.villages[i].walls, copy.villages[i].walls)
            assertEquals(original.villages[i].warriors.map { it.hp }, copy.villages[i].warriors.map { it.hp })
        }
    }

    @Test
    fun wrongSeatOrInvalidMoveChangesNothing() {
        val w = war(3, 9)
        val own = VillageWarAi.pick(w.current.faction)
        assertNotNull(w.play(1, VillageWar.Move.Pick(own)).error, "Sitz 1 ist nicht am Zug")
        assertEquals(0, w.turn)
        assertNotNull(w.check(0, VillageWar.Move.Muster), "erst Einheiten wählen")
        assertNull(w.play(0, VillageWar.Move.Pick(own)).error)
        assertEquals(1, w.turn)
        repeat(2) { assertNull(w.play(w.turn, VillageWar.Move.Pick(VillageWarAi.pick(w.current.faction))).error) }
        assertNotNull(w.check(0, VillageWar.Move.Attack(0)), "nicht sich selbst angreifen")
        assertNotNull(w.check(0, VillageWar.Move.Recruit), "niemand gefallen")
        val gold = w.current.gold
        w.current.gold = 0
        assertNotNull(w.play(0, VillageWar.Move.Muster).error)
        assertEquals(0, w.turn, "ungültiger Zug gibt den Zug nicht weiter")
        w.current.gold = gold
        assertNotNull(w.play(0, VillageWar.Move.Attack(2)).raid)
        assertEquals(1, w.turn)
    }

    @Test
    fun aiPicksThreeOwnUnits() {
        for (f in Faction.entries) {
            val p = VillageWarAi.pick(f)
            assertEquals(VillageWar.PICK, p.size)
            assertTrue(p.all { it.faction == f && it.roster })
        }
    }
}

/** Neue Regeln: Fraktionskräfte, Bündnisse und Verrat, Ring, KI-Stufen. */
class VillageWarRulesTest {

    private fun war(count: Int, seed: Long, rules: VillageWar.Rules = VillageWar.Rules()) =
        VillageWar(seed, rules).also { assertNull(it.start(count)) }

    private fun pickAll(w: VillageWar) {
        repeat(w.villages.size) { assertNull(w.play(w.turn, VillageWar.Move.Pick(VillageWarAi.pick(w.current.faction))).error) }
    }

    private fun runAi(w: VillageWar, limit: Int = 6000): Int {
        var steps = 0
        while (!w.over && steps++ < limit) {
            val m = assertNotNull(VillageWarAi.decide(w))
            assertNull(w.play(w.turn, m).error, "KI-Zug ${m.encode()} (${w.rules.ai})")
        }
        return steps
    }

    @Test
    fun rulesSurviveTheWire() {
        val r = VillageWar.Rules(powers = false, pacts = true, ring = true, ai = VillageWar.AiLevel.HARD)
        assertEquals(r, VillageWar.Rules.decode(r.encode()))
        assertEquals(VillageWar.Rules(), VillageWar.Rules.decode(null))
        assertEquals(VillageWar.Rules(), VillageWar.Rules.decode("unsinn"))
        assertEquals(VillageWar.Move.Pact(4), VillageWar.Move.decode("pact:4"))
    }

    @Test
    fun everyLevelAndRuleSetFinishes() {
        for (level in VillageWar.AiLevel.entries) for (ring in listOf(false, true)) for (powers in listOf(false, true)) for (seed in 1L..3L) {
            val w = war(7, seed, VillageWar.Rules(powers = powers, pacts = true, ring = ring, ai = level))
            val steps = runAi(w)
            assertTrue(w.over, "$level ring=$ring powers=$powers seed=$seed endet nicht ($steps Züge)")
        }
    }

    @Test
    fun hardBeatsEasyMoreOftenThanNot() {
        // Ein Dorf spielt schwer, drei leicht; der schwere Sitz wandert. Fair wären 25 % Siege.
        var wins = 0
        val games = 40
        for (g in 0 until games) {
            val w = war(4, 100L + g)
            val hardSeat = g % 4
            var steps = 0
            while (!w.over && steps++ < 6000) {
                val level = if (w.turn == hardSeat) VillageWar.AiLevel.HARD else VillageWar.AiLevel.EASY
                w.play(w.turn, assertNotNull(VillageWarAi.decide(w, level)))
            }
            if (w.winner === w.villages[hardSeat]) wins++
        }
        println("Schwere KI gewinnt $wins von $games")
        assertTrue(wins > games / 4 + 4, "schwere KI gewinnt nur $wins von $games")
    }

    @Test
    fun pactNeedsBothSidesAndBetrayalBreaksIt() {
        val w = war(4, 3)
        pickAll(w)
        assertNull(w.play(0, VillageWar.Move.Pact(1)).error)
        assertTrue(1 in w.villages[0].offers)
        assertTrue(!w.allied(w.villages[0], w.villages[1]), "einseitig ist noch kein Bündnis")
        assertNull(w.play(1, VillageWar.Move.Pact(0)).error)
        assertTrue(w.allied(w.villages[0], w.villages[1]) && w.allied(w.villages[1], w.villages[0]))
        assertNotNull(w.check(2, VillageWar.Move.Pact(2)), "nicht mit sich selbst")
        w.play(2, VillageWar.Move.Muster); w.play(3, VillageWar.Move.Muster)
        val raid = assertNotNull(w.play(0, VillageWar.Move.Attack(1)).raid)
        assertTrue(raid.betrayal)
        assertTrue(!w.allied(w.villages[0], w.villages[1]))
        assertEquals(1, w.villages[0].betrayals)
        assertNotNull(VillageWar(1, VillageWar.Rules(pacts = false)).also { it.start(3); pickAll(it) }.check(0, VillageWar.Move.Pact(1)))
    }

    @Test
    fun ringOnlyAllowsNeighbours() {
        val w = war(6, 5, VillageWar.Rules(ring = true))
        pickAll(w)
        val me = w.current
        assertEquals(setOf(w.villages[1], w.villages[5]), w.neighbours(me).toSet())
        assertNotNull(w.check(0, VillageWar.Move.Attack(3)), "gegenüber ist zu weit")
        assertNull(w.check(0, VillageWar.Move.Attack(1)))
        // Fällt ein Nachbar, rückt der nächste nach.
        w.villages[1].walls = 0f; w.villages[1].warriors.forEach { it.hp = 0f }
        assertTrue(w.villages[2] in w.neighbours(me))
    }

    @Test
    fun factionPowersDoSomething() {
        fun village(sys: FactionSystem, w: VillageWar) = w.villages.first { it.system == sys }
        // Ein Krieg mit allen zwölf Fraktionen deckt alle drei Systeme ab.
        val seed = (1L..50L).first { s -> war(12, s).villages.map { it.system }.toSet().size == 3 }
        val w = war(12, seed)
        pickAll(w)
        val mood = village(FactionSystem.MOOD, w)
        // Stimmung: Zehnt zu Beginn des eigenen Zuges.
        val gold = mood.gold
        while (w.current !== mood) w.play(w.turn, VillageWar.Move.Muster)
        assertTrue(mood.gold >= gold + VillageWar.MOOD_TITHE - VillageWar.MUSTER_COST, "Stimmung bekommt Zehnt")
        // Glut: stärker mit Stapeln.
        val ember = village(FactionSystem.EMBER, w)
        val base = w.strike(ember)
        ember.ember = 3
        assertTrue(w.strike(ember) > base * 1.25f)
        // Ohne Fraktionskräfte keine Glut.
        val plain = war(12, seed, VillageWar.Rules(powers = false)).also { pickAll(it) }
        val e2 = village(FactionSystem.EMBER, plain); e2.ember = 3
        assertEquals(e2.power, plain.strike(e2))
    }

    @Test
    fun aiNeverTouchesTheWarDice() {
        // Zwei gleiche Kriege: einer fragt die KI zusätzlich zehnmal um Rat – danach müssen beide gleich weiterlaufen.
        val a = war(5, 11); val b = war(5, 11)
        pickAll(a); pickAll(b)
        repeat(10) { VillageWarAi.decide(a) }
        repeat(40) {
            if (a.over) return
            val m = assertNotNull(VillageWarAi.decide(a))
            assertEquals(m, VillageWarAi.decide(b))
            a.play(a.turn, m); b.play(b.turn, m)
        }
        assertEquals(a.log, b.log)
    }
}
