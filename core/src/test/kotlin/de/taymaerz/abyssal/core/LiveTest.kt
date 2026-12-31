package de.taymaerz.abyssal.core

import org.json.JSONObject
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LiveTest {
    private fun fight(wave: Int = 12, seconds: Int = 14): Game = Game(7).also { g ->
        g.length = GameLength.MITTEL; g.chooseFaction(Faction.ORKS); g.waveIndex = wave
        repeat(12) { g.spawnCreature(rosterOf(Faction.ORKS)[it % 6]).also { c -> c.x = g.heartX + 0.5f; c.y = g.heartY - 2.5f } }
        g.startWave(); repeat(seconds * 10) { g.food = 200f; g.heartHp = g.heartMax; g.update(0.1f, it * 100L) }
        assertTrue(g.waveActive && g.heroes.size > 3)
    }

    @Test
    fun watcherSeesTheBattle() {
        val g = fight(); g.heroes[0].chief = Chief.HENKER; g.heroes[1].look = Body.ROTZAHN; g.creatures[0].hp = 5f
        val m = loadLive(saveLive(g, 0L))
        assertTrue(m.mirror && m.waveActive); assertEquals(g.heroes.size, m.heroes.size); assertEquals(g.waveQueue.toList(), m.waveQueue.toList()); assertEquals(g.stairQueue.size, m.stairQueue.size)
        for ((a, b) in g.heroes.zip(m.heroes)) { assertEquals(a.type, b.type); assertEquals(a.hp, b.hp, 0.02f); assertEquals(a.maxHp, b.maxHp, 0.02f); assertTrue(abs(a.x - b.x) + abs(a.y - b.y) < 0.03f); assertEquals(a.chief, b.chief); assertEquals(a.look, b.look); assertEquals(a.twist, b.twist) }
        assertEquals(5f, m.creatures.first { it.id == g.creatures[0].id }.hp, 0.02f)
        // Der eigene Spielstand bleibt, wie er war
        val own = SaveGame.load(SaveGame.save(g, 0L)).first; assertFalse(own.waveActive || own.mirror); assertTrue(own.heroes.isEmpty())
    }

    @Test
    fun watcherDecidesNothing() {
        val m = loadLive(saveLive(fight(49), 0L)); val w = m.waveIndex; val gold = m.stats.trophies.size
        m.heroes.clear(); m.waveQueue.clear(); m.stairQueue.clear(); repeat(50) { m.update(0.1f, it * 100L) }
        assertFalse(m.victory || m.gameOver); assertEquals(w, m.waveIndex); assertTrue(m.waveActive); assertEquals(gold, m.stats.trophies.size)
        m.heartHp = 0f; m.update(0.1f, 9000L); m.win(WinKind.SURVIVE); assertFalse(m.victory || m.gameOver)
        // Keine erfundenen Wellen zwischen zwei Ständen
        val p = loadLive(saveLive(Game(7).also { it.chooseFaction(Faction.ORKS); it.dayTime += it.secondsToWave - 1f }, 0L)); repeat(100) { p.update(0.1f, it * 100L) }
        assertFalse(p.waveActive); assertTrue(p.heroes.isEmpty())
    }

    @Test
    fun nothingJumpsBetweenStates() {
        val g = fight(); val a = loadLive(saveLive(g, 0L)); repeat(12) { a.update(0.1f, it * 100L); g.update(0.1f, it * 100L) }
        val imp = a.imps.first(); val at = a.heroes.associate { it.uid to (it.x to it.y) }
        val b = loadLive(saveLive(g, 0L)); val c = b.carryOver(a)
        assertTrue(c.heroes.size >= g.heroes.size - 2 && c.creatures.size == g.creatures.count { x -> a.creatures.any { it.id == x.id } }, "${c.heroes.size}/${g.heroes.size}")
        assertTrue(b.imps.first() === imp); assertTrue(b.heroes.count { at[it.uid] == (it.x to it.y) } * 2 > b.heroes.size, "die meisten bleiben, wo sie waren")
        assertEquals(0, b.carryOver(Game(8)).heroes.size)
    }

    @Test
    fun brokenLiveDataIsHarmless() {
        val o = JSONObject(SaveGame.save(Game(7).also { it.chooseFaction(Faction.ORKS) }, 0L))
        o.put("live", JSONObject("""{"wave":true,"stairs":999999,"queue":["X",3],"heroes":[{"t":"NIX"},5,{"t":"KNAPPE","x":-5,"y":3},{"t":"KNAPPE","x":1e30,"y":3},{"t":"KNAPPE","x":5,"y":5,"hp":-4,"max":-9,"chief":"??","grudge":"wer"}],"units":{"0":-9},"allies":[{"b":"??"},{"b":"MAER_RIESE","x":9999,"y":1}]}"""))
        val m = loadLive(o.toString()); assertEquals(1, m.heroes.size); assertNull(m.heroes[0].chief); assertTrue(m.stairQueue.size <= 400); assertNotNull(m.creatures.single { it.allied })
        repeat(30) { m.update(0.1f, it * 100L) }
    }
}
