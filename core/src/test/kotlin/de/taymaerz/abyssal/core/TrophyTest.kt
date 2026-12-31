package de.taymaerz.abyssal.core

import org.json.JSONObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class TrophyTest {
    private fun game(seed: Long = 5) = Game(seed).also { it.length = GameLength.EPISCH; it.chooseFaction(Faction.ORKS) }

    @Test
    fun everyLeaderAndTwistLeavesOne() {
        assertEquals(Chief.entries.toSet(), Trophy.entries.mapNotNull { it.chief }.toSet()); assertEquals(WaveTwist.entries.toSet(), Trophy.entries.mapNotNull { it.twist }.toSet())
        assertEquals(Trophy.KOPF_ALDRIC, Trophy.entries.single { it.chief == null && it.twist == null })
        val g = game(); var want = 0
        for (i in 0 until g.waveCount) { if (Waves.isBossWave(i, g.waveCount) || g.twistAt(i) != null) want++; g.collectTrophy(i) }
        assertEquals(want, g.stats.trophies.values.sum()); assertEquals(1, g.stats.trophies[Trophy.KOPF_ALDRIC])
        assertTrue(Trophy.entries.filter { it.head }.all { it in g.stats.trophies })
    }

    @Test
    fun wonOnceTheWaveIsRepelled() {
        val g = game(); g.waveIndex = 12
        repeat(16) { g.spawnCreature(rosterOf(Faction.ORKS)[it % 6]).also { c -> c.x = g.heartX + 0.5f; c.y = g.heartY - 2.5f } }
        g.startWave(); assertEquals(0, g.stats.trophies.size); var n = 0
        while (g.waveActive && !g.gameOver && n++ < 9000) { g.food = 200f; g.heartHp = g.heartMax; for (c in g.creatures) c.hp = c.maxHp; g.update(0.1f, n * 100L) }
        assertEquals(1, g.stats.trophies.values.sum()); assertEquals(Chief.at(12, 150, g.layoutSeed), g.stats.trophies.keys.single().chief)
    }

    @Test
    fun keptInSaveAndProfile() {
        val g = game(); g.collectTrophy(12); g.collectTrophy(12); val t = g.stats.trophies.keys.single()
        val back = SaveGame.load(SaveGame.save(g, 0L)).first; assertEquals(mapOf(t to 2), back.stats.trophies.toMap())
        val p = PlayerProfile("x"); back.gameOver = true; p.record(back, 0L); p.record(back, 0L)
        assertEquals(2, p.trophies[t]); assertEquals(p.trophies.toMap(), PlayerProfile.read(p.toJson()).trophies.toMap())
        assertEquals(0, PlayerProfile.read(JSONObject("{\"name\":\"alt\",\"trophies\":{\"GIBTSNICHT\":3}}")).trophies.size)
        for (m in Trophy.entries) p.trophies[m] = 1
        assertTrue(Milestone.KURATOR.let { it.value(p) >= it.goal } && Milestone.KOPFJAEGER.let { it.value(p) >= it.goal })
    }
}
