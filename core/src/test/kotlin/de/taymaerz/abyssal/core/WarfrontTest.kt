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
        run(g, 4f)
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
        g.sentriesPerGate = 0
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
        g.sentriesPerGate = 0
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

    @Test
    fun aiVillagesFillTheFreeSeats() {
        val g = Game(8, pvpPlayers = 3, pvpSeat = 0, pvpAi = 2)
        assertEquals(listOf(1, 2), g.villages.map { it.seat })
        for (v in g.villages) {
            assertTrue(v.village)
            assertEquals(Tile.HEART, g.tiles[g.idx(v.heartX, v.heartY)])
            assertTrue(g.npcLinked(v), "village ${v.seat} reachable")
        }
        assertEquals(2 + PvpLayout.neutrumCount(3), g.foes.size, "zwei Dörfer und je Neutrum ein Kult")
        // Sie graben und wachsen wie Mitspieler.
        val dug = g.villages[0].dug
        run(g, 20f)
        assertTrue(g.villages[0].dug > dug)
    }

    @Test
    fun takingAnAiVillageWinsTheMatch() {
        val g = Game(8, pvpPlayers = 2, pvpSeat = 0, pvpAi = 1)
        val v = g.villages.single()
        g.sentriesPerGate = 0
        v.digHallNow(g)
        v.garrison = 0; v.attackTimer = 1e9f
        g.npc!!.attackTimer = 1e9f
        val team = List(6) { g.spawnCreature(Body.entries.first { it.tier == 3 && it != Body.VORBOTE }) }
        team.forEach { it.upHp = 30f; it.hp = it.maxHp }
        assertNull(g.marchOnNpc(team, v))
        var t = 0f
        while (!g.victory && t < 600f) { g.update(0.1f, 0L); t += 0.1f }
        assertTrue(g.victory, "village heart ${v.heartHp}")
        assertEquals(WinKind.CONQUEST, g.winKind)
        assertEquals(1, g.conquered)
    }

    @Test
    fun anArmyInvadesAnotherPlayersVillage() {
        val a = Game(21, 2, 0).also { it.sentriesPerGate = 0 }; val b = Game(21, 2, 1)
        a.npc!!.attackTimer = 1e9f; b.npc!!.attackTimer = 1e9f
        fun sync() {
            b.readPeer(0, "Anna", false, a.pvpInfo())
            a.readPeer(1, "Ben", false, b.pvpInfo())
        }
        sync()
        val team = List(3) { a.spawnCreature(Body.ROTZAHN) }
        assertNull(a.marchOnPeer(team, 1))
        var t = 0f
        while (a.sortie?.phase != RaidPhase.AWAY && t < 400f) { a.update(0.1f, 0L); t += 0.1f }
        assertEquals(RaidPhase.AWAY, a.sortie?.phase)
        sync()
        // Bei Ben marschieren sie als Eindringlinge herein.
        val invaders = b.heroes.filter { it.band == Warfront.INVADER_BAND }
        assertEquals(3, invaders.size)
        assertTrue(invaders.all { it.look == Body.ROTZAHN })
        // Ben schlägt sie zurück: Anna erfährt es, ihr Heer kehrt (verwundet) heim.
        b.heroes.removeAll { it.band == Warfront.INVADER_BAND }
        b.update(0.1f, 0L)
        sync()
        assertTrue(a.sortie == null || a.sortie?.phase == RaidPhase.HOME)
    }

    @Test
    fun theFirstTakenVillageDecidesTheMatch() {
        val a = Game(21, 3, 0); val c = Game(21, 3, 2)
        // B (Sitz 1) meldet: Sein Dorf hat A eingenommen.
        val fromB = org.json.JSONObject().put("fallenTo", 0).put("conquered", -1)
        a.readPeer(1, "Ben", false, fromB)
        assertTrue(a.victory)
        assertEquals(WinKind.CONQUEST, a.winKind)
        c.readPeer(0, "Anna", false, a.pvpInfo())
        assertTrue(c.gameOver)
    }
}
