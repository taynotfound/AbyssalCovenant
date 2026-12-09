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
