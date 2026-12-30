package de.taymaerz.abyssal.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Zufriedenheit, Rausch, heimliche Paare, Fässer und Überläufer. */
class MoodTest {
    private val now = 1_800_000_000_000L
    private fun game(n: Int) = Game(91).also { g -> g.creatures.clear(); repeat(n) { g.spawnCreature(Body.MENSCH_RITTER) } }

    @Test
    fun drunksMoveAndStrikeAtThirtyPercent() {
        val c = game(1).creatures.single(); val v = c.speed
        c.mind.drunk = 10f
        assertEquals(v * 0.3f, c.speed, 0.001f)
    }

    @Test
    fun morePouringMeansHappierAndMoreDrunk() {
        fun run(p: Pour): Pair<Int, Float> {
            val g = game(40); g.pour = p; g.followers = 5; g.building[g.idx(g.heartX, g.heartY - 3)] = BuildingType.SCHENKE.ordinal
            assertEquals(1f, g.pourShare()); var drunk = 0
            repeat(120) { g.updateMoods(1f); drunk += g.creatures.count { it.mind.drunk > 0f } }
            return drunk to g.cheerGoal(g.creatures[0])
        }
        val runs = Pour.entries.map(::run)
        assertEquals(0, runs[0].first); assertTrue(runs[3].first > runs[2].first * 2 && runs[2].first > runs[0].first)
        assertTrue(runs.zipWithNext().all { (a, b) -> b.second > a.second })
    }

    @Test
    fun aFallenLoverSetsOffBloodRage() {
        val g = game(3); val (a, b, x) = g.creatures; a.mind.beloved = b.id; b.mind.beloved = a.id
        val l = SaveGame.load(SaveGame.save(g, now)).first
        assertEquals(l.creatures[1].id, l.creatures[0].mind.beloved)
        g.waveActive = true; g.damageCreature(a, 9999f, DamageType.HIEB, null)
        assertTrue(b.mind.rage > 0f); assertEquals(0f, x.mind.rage); assertEquals(1.6f, g.moodMight(b)); assertNotNull(b.mind.say)
    }

    @Test
    fun theUnhappyFleeOrDefect() {
        val g = game(12); g.popularity = 0f; g.food = 0f
        repeat(400) { g.food = 0f; g.popularity = 0f; g.updateMoods(1f) }
        assertTrue(g.creatures.size in 1..11)
        var fled = 0; var turned = 0
        repeat(40) { s -> val h = Game(s + 1L); h.creatures.clear(); val c = h.spawnCreature(Body.ORK_KRIEGER); h.desert(c); if (h.heroes.isEmpty()) fled++ else { turned++; assertEquals(Body.ORK_KRIEGER, h.heroes.single().look) }; assertTrue(h.creatures.isEmpty()) }
        assertTrue(fled > 5 && turned > 5)
        val ok = game(8); repeat(400) { ok.food = 50f; ok.popularity = 50f; ok.updateMoods(1f) }; assertEquals(8, ok.creatures.size)
    }

    @Test
    fun aKegMakesAttackersDrunk() {
        val g = game(1); g.gold = 100f; g.food = 100f
        assertNotNull(g.sendKeg(), "ohne Schenke kein Fass")
        g.building[g.idx(g.heartX, g.heartY - 3)] = BuildingType.TAVERNE.ordinal
        assertNull(g.sendKeg()); assertEquals(60f, g.gold)
        repeat(10) { g.heroes += Hero(HeroType.KNAPPE, g.heartX + 0.5f, g.heartY - 4f) }
        g.updateMoods(0.1f)
        assertEquals(0, g.kegSips); assertTrue(g.heroes.count { it.mind.drunk > 0f } in 1..6)
    }

    @Test
    fun peopleTalkAndEveryLineHasTwoLanguages() {
        val g = game(6); for (c in g.creatures) { c.x = g.heartX + 0.5f; c.y = g.heartY - 2f }
        var q = 0; repeat(400) { g.updateMoods(0.25f); g.updateReply(0.25f); q += g.creatures.count { it.mind.say != null } }
        assertTrue(q > 20)
        for (s in (Moods.TALKS + Moods.FOLK.values.flatten())) { val p = s.split("#"); assertEquals(2, p.size, s); assertTrue(p.all { it.count { ch -> ch == '|' } == 1 }, s) }
        for (s in Moods.CURSES + Moods.RETORTS + Moods.DRUNK_TALK + Moods.JOY + Moods.GRIEF + Moods.FEAR + Moods.SWEET + Moods.RAGE + Moods.SOUR) assertEquals(1, s.count { it == '|' }, s)
    }
}
