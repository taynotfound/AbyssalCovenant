package de.taymaerz.abyssal.core

import org.json.JSONObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** PvP: Der Kult im Neutrum ist für alle derselbe – Schaden, Sieg, Ausgang und leerer Herzstein reisen mit. */
class NpcSyncTest {
    private fun pair(): Pair<Game, Game> = Game(9, pvpPlayers = 2, pvpSeat = 0) to Game(9, pvpPlayers = 2, pvpSeat = 1)

    /** Ein Abgleich in beide Richtungen, wie über den Server (dort nur die erlaubten Felder). */
    private fun exchange(a: Game, b: Game) {
        val ia = JSONObject(a.pvpInfo().toString()); val ib = JSONObject(b.pvpInfo().toString())
        b.readPeer(0, "Tay", false, ia)
        a.readPeer(1, "Mia", false, ib)
    }

    private fun hit(g: Game, dmg: Float) { val n = g.npc!!; n.heartHp -= dmg; n.dealt += dmg }

    @Test
    fun damageToTheHeartstoneCountsForEveryone() {
        val (a, b) = pair()
        assertNotNull(a.npc); assertNotNull(b.npc)
        hit(a, 100f)
        exchange(a, b)
        assertEquals(Npc.HEART_HP - 100f, b.npc!!.heartHp, "Tays Schaden wirkt auch bei Mia")
        hit(b, 50f)
        exchange(a, b); exchange(a, b)
        assertEquals(Npc.HEART_HP - 150f, a.npc!!.heartHp)
        assertEquals(Npc.HEART_HP - 150f, b.npc!!.heartHp, "nichts wird doppelt gezählt")
        // Nachheilen bleibt erhalten
        b.npc!!.newDay(b)
        exchange(a, b)
        assertEquals(Npc.HEART_HP - 110f, b.npc!!.heartHp)
    }

    @Test
    fun aVictoryAndItsOutcomeReachTheOtherPlayer() {
        val (a, b) = pair()
        a.npc!!.heartHp = 0f; a.npc!!.state = Npc.State.DEFEATED
        exchange(a, b)
        val nb = b.npc!!
        assertEquals(Npc.State.FOREIGN, nb.state)
        assertEquals(Npc.State.DEFEATED, nb.foreignKind)
        assertEquals("Tay", nb.foreignName)
        assertNotNull(b.assaultNpc(b.creatures.take(1), 0L), "ein fremder Sieg lässt sich nicht noch einmal erringen")
        assertEquals(null, a.annexNpc(0L))
        exchange(a, b)
        assertEquals(Npc.State.ANNEXED, nb.foreignKind)
        assertEquals(Npc.State.ANNEXED, a.npc!!.state, "Tay behält, was er übernommen hat")
    }

    @Test
    fun whenBothWinAtOnceTheLowerSeatKeepsIt() {
        val (a, b) = pair()
        for (g in listOf(a, b)) { g.npc!!.heartHp = 0f; g.npc!!.state = Npc.State.DEFEATED }
        exchange(a, b); exchange(a, b)
        assertEquals(Npc.State.DEFEATED, a.npc!!.state)
        assertEquals(Npc.State.FOREIGN, b.npc!!.state)
        assertTrue(b.cards.any { it.text.contains("schneller") || it.text.contains("quicker") })
    }

    @Test
    fun anEmptyHeartstoneCanBeClaimedByAnotherPlayersHerald() {
        val (a, b) = pair()
        a.npc!!.state = Npc.State.DEFEATED
        assertEquals(null, a.destroyNpc())
        assertEquals(null, a.allowNpcHeart(true))
        exchange(a, b)
        val nb = b.npc!!
        assertEquals(Npc.State.VACANT, nb.state, "Mia sieht den leeren Herzstein")
        assertEquals(Tile.HEART, b.tiles[b.idx(nb.heartX, nb.heartY)])
        // Nur wer ihn freigegeben hat, würfelt fremde Helden aus
        repeat(30) { b.day++; nb.newDay(b) }
        assertEquals(Npc.State.VACANT, nb.state)
        assertNotNull(b.champion, "Mia hat einen Vorboten")
        b.spawnCreature(Body.SCHLACKENHAND).xp = 100f
        assertEquals(null, b.occupyNpcHeart())
        assertEquals(Npc.State.PUPPET, nb.state)
        exchange(a, b)
        val na = a.npc!!
        assertEquals(Npc.State.FOREIGN, na.state)
        assertEquals(Npc.State.PUPPET, na.foreignKind, "für Tay ist es Mias Marionette – und feindlich")
        assertEquals("Mia", na.foreignName)
    }

    @Test
    fun aFreeHoldFoundedByAWaveHeroIsTheSameForAll() {
        val (a, b) = pair()
        a.npc!!.state = Npc.State.DEFEATED
        a.destroyNpc(); a.allowNpcHeart(true)
        exchange(a, b)
        val na = a.npc!!
        var days = 0
        while (na.state == Npc.State.VACANT && days++ < 200) { a.day++; na.newDay(a) }
        assertEquals(Npc.State.NEUTRAL, na.state)
        exchange(a, b)
        val nb = b.npc!!
        assertEquals(Npc.State.NEUTRAL, nb.state)
        assertEquals(na.ruler, nb.ruler)
        assertEquals(na.style, nb.style)
    }
}
