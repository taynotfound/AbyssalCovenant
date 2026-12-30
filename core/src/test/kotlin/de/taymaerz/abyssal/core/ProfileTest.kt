package de.taymaerz.abyssal.core

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Spielerprofil, Skilltree, Statistik, Meilensteine und Wellenbelohnung. */
class ProfileTest {
    private val now = 1_800_000_000_000L
    private fun won() = Game(7).also { it.win(WinKind.SURVIVE) }

    @Test
    fun thirtySkillsInSixBranchesAllReachable() {
        assertEquals(30, PlayerSkill.entries.size)
        for (b in SkillBranch.entries) assertEquals(5, PlayerSkill.entries.count { it.branch == b })
        assertTrue(PlayerSkill.entries.all { it.mods != Mods() || it.special != 0f })
        val p = PlayerProfile("T"); p.points = 150; p.rollOffer(Random(1))
        var n = 0
        while (p.offer.isNotEmpty()) { assertNull(p.learn(p.offer.first(), Random(n))); n++ }
        assertEquals(150, n); assertEquals(151, p.level)
    }

    @Test
    fun aVictoryGivesOnePointOnceAndThreeChoices() {
        val p = PlayerProfile("T"); val g = won()
        val fresh = p.record(g, now, Random(1))
        assertTrue(Milestone.ERSTER_SIEG in fresh)
        assertEquals(1, p.points); assertEquals(3, p.offer.toSet().size); assertEquals(1, p.wins)
        p.record(g, now); p.record(SaveGame.load(SaveGame.save(g, now)).first, now)
        assertEquals(1, p.wins, "eine Partie zählt nur einmal, auch nach dem Laden")
        assertNotNull(p.learn(PlayerSkill.entries.first { it !in p.offer }))
        val k = p.offer.first(); assertNull(p.learn(k)); assertEquals(2, p.level); assertEquals(0, p.points)
        val lost = Game(8).also { it.gameOver = true }; p.record(lost, now)
        assertEquals(1, p.losses); assertEquals(0, p.points)
        val q = PlayerProfile.read(p.toJson())
        assertEquals(p.level, q.level); assertEquals(2, q.matches.size); assertEquals(p.milestones, q.milestones)
    }

    @Test
    fun statisticsSurviveSavingWithoutCountingTwice() {
        val g = Game(9); g.buildEvents = 4; g.trapEvents = 2; g.stats.tally(g); g.stats.tally(g)
        val l = SaveGame.load(SaveGame.save(g, now)).first
        l.buildEvents = 3; l.stats.tally(l)
        assertEquals(7, l.stats[Stat.GEBAEUDE]); assertEquals(2, l.stats[Stat.FALLEN])
    }

    @Test
    fun skillsHelpAloneButNotAgainstPeople() {
        val p = PlayerProfile("T"); p.skills[PlayerSkill.SPARSTRUMPF] = 5; p.skills[PlayerSkill.HERZWACHE] = 2; p.skills[PlayerSkill.KLINGE] = 5
        val plain = Game(3); val g = Game(3).also { it.applySkills(p) }
        assertEquals(plain.gold + 75f, g.gold); assertEquals(plain.heartMax + 30f, g.heartHp)
        assertEquals(0.05f, g.mods.creatureDamage - plain.mods.creatureDamage, 0.0001f)
        assertEquals(g.heartMax, SaveGame.load(SaveGame.save(g, now)).first.heartMax)
        val v = Game(3, 2, 0); val before = v.gold; v.applySkills(p); assertEquals(before, v.gold); assertTrue(v.skills.isEmpty())
    }

    @Test
    fun everyWaveOffersThreeRewardsAndEachWorks() {
        val g = Game(4); g.waveActive = true; g.finishWave()
        val ch = g.currentChoice()!!; assertEquals("beute", ch.key); assertEquals(3, ch.options.size)
        assertTrue(g.rewardChoices.any { it.lasting } && g.rewardChoices.any { !it.lasting })
        g.finishWave(); assertNull(g.choose(0)); assertEquals("beute", g.currentChoice()!!.key, "die zweite wartet noch")
        assertNull(g.choose(0)); assertTrue(g.rewardChoices.isEmpty())
        for (w in WaveReward.entries) { val h = Game(4); h.gold = 10f; h.rewardChoices = listOf(w); val m = h.mods; assertNull(h.chooseReward(w)); assertEquals(w.lasting, h.mods != m, w.name)
            if (w.lasting) assertEquals(h.mods, SaveGame.load(SaveGame.save(h, now)).first.mods, w.name) }
    }

    /** Laden zählt nichts doppelt und vergisst die Spielzeit nicht. */
    @Test
    fun loadingKeepsStatisticsAsTheyWere() {
        var g = Game(3); g.chooseFaction(Faction.UNTOTE); repeat(3) { g.spawnCreature(g.broodBody) }; g.totalTime = 754f; g.stats.tally(g)
        val hatched = g.stats[Stat.AUSGEBRUETET]; assertTrue(hatched >= 3)
        repeat(3) { g = SaveGame.load(SaveGame.save(g, 1L)).first; g.stats.tally(g); assertEquals(hatched, g.stats[Stat.AUSGEBRUETET]); assertEquals(12, g.stats[Stat.MINUTEN]); assertEquals(754f, g.totalTime) }
        g.spawnCreature(g.broodBody); g.stats.tally(g); assertEquals(hatched + 1, g.stats[Stat.AUSGEBRUETET])
    }
}
