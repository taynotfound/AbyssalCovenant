package de.taymaerz.abyssal.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class WarfrontTest {
    private fun run(g: Game, seconds: Float) { repeat((seconds * 10).toInt()) { g.update(0.1f, 0L) } }

    @Test
    fun tunnelsLinkTheCultToEveryTerritory() {
        for (players in 2..4) for (seed in listOf(3L, 11L, 42L)) {
            val g = Game(seed, players, 0)
            val n = g.npc!!
            for (t in g.pvp!!.territories) {
                val heart = g.idx(t.x0 + Game.HEART_X, t.y0 + Game.HEART_Y - 2)
                assertTrue(g.bfsPath(g.idx(n.stairX, n.stairY), heart).isNotEmpty(), "seed $seed, $players players, territory ${t.id}")
            }
            assertTrue(g.npcLinked())
        }
    }

    @Test
    fun everySeatDigsTheSameTunnels() {
        val a = Game(7, 3, 0); val b = Game(7, 3, 2)
        val dugA = a.npcDug.indices.filter { a.npcDug[it] }
        val dugB = b.npcDug.indices.filter { b.npcDug[it] }
        assertTrue(dugA.size > 20)
        assertEquals(dugA, dugB)
    }

    @Test
    fun mapsDifferFromSeedToSeed() {
        val a = Game(1); val b = Game(2)
        assertNotEquals(a.tiles.toList(), b.tiles.toList())
        // Trotz Seitengängen und Höhlen: vom Tor führt immer ein Weg zum Herzstein.
        for (seed in 1L..30L) {
            val g = Game(seed)
            assertTrue(g.bfsPath(g.idx(g.gateX, g.gateY), g.idx(g.heartX, g.heartY - 2)).isNotEmpty(), "seed $seed")
        }
    }

    @Test
    fun cultSquadsWalkThroughTheTunnel() {
        val g = Game(5, 2, 0)
        val n = g.npc!!
        n.digHallNow(g)
        n.attackTimer = 0.05f
        run(g, 0.3f)
        val squad = g.heroes.filter { it.npc }
        assertTrue(squad.isNotEmpty())
        // Sie stehen in seiner Halle, nicht an deiner Treppe.
        assertTrue(squad.all { g.dist(it.x, it.y, n.stairX + 0.5f, n.stairY + 0.5f) < 2f })
        val before = squad.map { g.dist(it.x, it.y, g.heartX + 0.5f, g.heartY + 0.5f) }.average()
        run(g, 15f)
        val after = g.heroes.filter { it.npc }.map { g.dist(it.x, it.y, g.heartX + 0.5f, g.heartY + 0.5f) }.average()
        assertTrue(after < before, "squad should approach: $before -> $after")
    }

    @Test
    fun guardsStandInTheHall() {
        val g = Game(5, 2, 0)
        val n = g.npc!!
        n.digHallNow(g)
        run(g, 30f)
        assertTrue(n.guards.isNotEmpty())
        assertTrue(n.guards.size <= n.garrison)
    }

    @Test
    fun aCampaignMarchesAndStrikesTheHeart() {
        val g = Game(5, 2, 0)
        val n = g.npc!!
        n.digHallNow(g)
        n.garrison = 0
        n.attackTimer = 1e9f
        val team = List(6) { g.spawnCreature(Body.entries.first { it.tier == 3 && it != Body.VORBOTE }) }
        team.forEach { it.upHp = 20f; it.hp = it.maxHp }
        assertNull(g.marchOnNpc(team))
        assertNotNull(g.sortie)
        assertTrue(team.all { it.state == CreatureState.EXPEDITION })
        assertNotNull(g.marchOnNpc(team), "only one campaign at a time")
        val hp = n.heartHp
        run(g, 240f)
        assertTrue(n.heartHp < hp || n.state == Npc.State.DEFEATED, "heart ${n.heartHp} of $hp")
    }

    @Test
    fun recalledCampaignComesHome() {
        val g = Game(5, 2, 0)
        val n = g.npc!!
        n.digHallNow(g)
        val team = List(2) { g.spawnCreature(Body.ROTZAHN) }
        assertNull(g.marchOnNpc(team))
        run(g, 3f)
        assertNull(g.recallSortie())
        run(g, 120f)
        assertNull(g.sortie)
        assertTrue(team.all { it.state != CreatureState.EXPEDITION })
    }

    @Test
    fun plainGuildRaidsTheCultThroughTheTunnel() {
        val g = Game(5, 2, 0)
        g.npc!!.digHallNow(g)
        g.guild.tier = 1
        g.launchRaid()
        val r = g.guild.raid!!
        assertTrue(r.siege)
        assertTrue(r.goal >= 0)
        assertTrue(r.members.size in 2..3)
    }

    @Test
    fun wavesFollowLengthAndDifficulty() {
        val g = Game(9)
        assertEquals(Waves.list, g.waves)
        for (len in GameLength.entries) for (d in Difficulty.entries) {
            val w = Waves.build(len, d, 9)
            assertEquals(len.waves, w.size)
            assertTrue(w.last().contains(HeroType.ALDRIC))
            assertTrue(!w.first().contains(HeroType.ALDRIC) || len.waves == 1)
        }
        val easy = Waves.build(GameLength.MITTEL, Difficulty.LEICHT, 9).sumOf { it.size }
        val hard = Waves.build(GameLength.MITTEL, Difficulty.ALPTRAUM, 9).sumOf { it.size }
        assertTrue(hard > easy)
        g.length = GameLength.EPISCH
        assertEquals(150, g.waveCount)
        assertTrue(g.waveHpMult(140) > g.waveHpMult(5))
    }

    @Test
    fun lengthSurvivesSaving() {
        val g = Game(4).apply { length = GameLength.LANG; difficulty = Difficulty.SCHWER }
        val (back, _) = SaveGame.load(SaveGame.save(g, 0L))
        assertEquals(GameLength.LANG, back.length)
        assertEquals(Difficulty.SCHWER, back.difficulty)
        assertEquals(g.waves, back.waves)
    }
}
