package de.taymaerz.abyssal.core

import org.json.JSONObject
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MatchSaveTest {
    private fun match(ai: Int = 1) = Game(42, 3, 1, ai).also { it.length = GameLength.MITTEL; it.chooseFaction(Faction.ORKS); it.cards.clear(); repeat(300) { n -> it.heartHp = it.heartMax; it.update(0.1f, n * 100L) } }
    private fun again(g: Game) = SaveGame.load(SaveGame.save(g, 0L)).first

    @Test
    fun aMatchSurvivesARestart() {
        val g = match(); g.readPeer(0, "Mia", false, JSONObject("""{"acts":[{"id":4,"to":1,"kind":"tribute","name":"GOLD","kills":20}]}"""))
        g.sendAct(0, PvpAct.TRIBUTE, "GOLD", kills = 5); g.sites[0].resolved = true; g.beasts[0].hp = 17f; g.noMans.midrealm = true
        g.villages[0].heartHp = 99f; g.npcs[0].strength = 3f; g.nmlDug[77] = true
        val gold = g.gold; val b = again(g)
        assertEquals(g.layoutSeed, b.layoutSeed); assertEquals(1, b.pvp!!.seat); assertEquals(3, b.pvp!!.players); assertContentEquals(g.tiles, b.tiles)
        assertEquals(g.npcs.map { it.home.id to it.name }, b.npcs.map { it.home.id to it.name }); assertEquals(3f, b.npcs[0].strength)
        assertEquals(listOf(99f), b.villages.map { it.heartHp }); assertEquals(g.villages.map { it.seat }, b.villages.map { it.seat })
        assertEquals(17f, b.beasts[0].hp); assertTrue(b.sites[0].resolved && b.noMans.midrealm && b.nmlDug[77]); assertContentEquals(g.rivalBuilding, b.rivalBuilding); assertContentEquals(g.npcDug, b.npcDug)
        // Dieselbe Tat trifft nach dem Neustart nicht noch einmal, neue eigene Taten tragen neue Nummern
        b.readPeer(0, "Mia", false, JSONObject("""{"acts":[{"id":4,"to":1,"kind":"tribute","name":"GOLD","kills":20}]}""")); assertEquals(gold, b.gold, 0.01f)
        val last = g.pvpOutbox.last().id; assertEquals(last, b.pvpOutbox.last().id); b.sendAct(0, PvpAct.TRIBUTE, "GOLD", kills = 5); assertTrue(b.pvpOutbox.last().id > last + 500)
        repeat(300) { b.heartHp = b.heartMax; b.update(0.1f, it * 100L) }
        assertEquals(PvpLayout.pack(again(b)), PvpLayout.pack(b))
    }

    @Test
    fun damagedMatchDataIsHarmless() {
        val o = JSONObject(SaveGame.save(match(), 0L))
        o.put("match", JSONObject("""{"ai":99,"act":-5,"winner":77,"cults":[5,{"state":"X"}],"beasts":[{"k":"NIX"},{"k":"HYDRA","x":-4,"y":1}],"sites":[{"m":["x"]}],"rooms":[1],"npcDug":"01"}"""))
        val g = SaveGame.load(o.toString()).first; assertEquals(-1, g.matchWinner); repeat(20) { g.update(0.1f, it * 100L) }
    }
}
