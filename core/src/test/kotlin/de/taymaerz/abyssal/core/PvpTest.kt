package de.taymaerz.abyssal.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PvpTest {
    @Test
    fun normalMapIs26By38() {
        val g = Game(1)
        assertEquals(26, g.W); assertEquals(38, g.H)
        assertNull(g.pvp)
        assertEquals(Tile.GATE, g.tiles[g.idx(g.gateX, 0)])
        assertEquals(Tile.HEART, g.tiles[g.idx(Game.HEART_X, Game.HEART_Y)])
    }

    @Test
    fun neutrumCountGrowsByHalf() {
        assertEquals(1, PvpLayout.neutrumCount(1))
        assertEquals(3, PvpLayout.neutrumCount(2))
        assertEquals(4, PvpLayout.neutrumCount(3))
        assertEquals(6, PvpLayout.neutrumCount(4))
        for (n in 1..4) {
            val l = PvpLayout(n, 0, 11L * n)
            assertEquals(PvpLayout.neutrumCount(n), l.neutra.size)
            assertEquals(l.width, l.height)
        }
    }

    @Test
    fun zonesAreFreeFormWithTheSameTileCount() {
        for (n in 2..4) {
            val l = PvpLayout(n, 0, 40L + n)
            for (t in l.territories) assertEquals(Game.TW * Game.TH, PvpLayout.cells(l, t).size)
            for (z in l.neutra) assertEquals(PvpLayout.NEUTRUM * PvpLayout.NEUTRUM, PvpLayout.cells(l, z).size)
            // Jede Zone ist ein zusammenhängendes Stück.
            for (r in l.territories + l.neutra) {
                val cs = PvpLayout.cells(l, r).toSet()
                val seen = HashSet<Int>(); val q = ArrayDeque(listOf(cs.first())); seen += cs.first()
                while (q.isNotEmpty()) { val i = q.removeFirst(); for (j in intArrayOf(i + 1, i - 1, i + l.size, i - l.size)) if (j in cs && seen.add(j)) q += j }
                assertEquals(cs.size, seen.size, "Zone ${r.id} zerfällt")
            }
            // Frei geformt: Nicht jede Zone ist genau ihr Rechteck.
            assertTrue((l.territories + l.neutra).any { r -> PvpLayout.cells(l, r).any { i -> !r.contains(i % l.size, i / l.size) } })
        }
    }

    @Test
    fun noMansLandSeparatesZonesAndRingsTheMap() {
        for (n in 2..4) {
            val l = PvpLayout(n, 0, 7L * n)
            // Ein angebautes Neutrum grenzt mit Absicht direkt an seinen Spieler.
            val joined = l.territories.flatMap { t -> l.attached(t.id).flatMap { listOf(t.id to it.id, it.id to t.id) } }.toSet()
            assertTrue(joined.isNotEmpty())
            for (y in 0 until l.size) for (x in 0 until l.size) {
                val id = l.zoneId(x, y)
                if (id < 0) continue
                // Mindestens fünf Felder Niemandsland zu jeder anderen Zone …
                for (d in 1..PvpLayout.BAND) for ((a, b) in listOf(x + d to y, x to y + d)) {
                    val o = l.zoneId(a, b)
                    assertTrue(o < 0 || o == id || (id to o) in joined, "Zonen $id und $o zu nah bei $x,$y")
                }
                // … und zum Rand der Karte.
                assertTrue(x > PvpLayout.BAND && y > PvpLayout.BAND && x < l.size - 1 - PvpLayout.BAND && y < l.size - 1 - PvpLayout.BAND, "$x,$y am Rand")
            }
        }
    }

    @Test
    fun everySeatSeesTheSameMap() {
        val a = Game(21, pvpPlayers = 3, pvpSeat = 0); val b = Game(21, pvpPlayers = 3, pvpSeat = 2)
        assertEquals(a.W, b.W)
        assertEquals(a.tiles.toList(), b.tiles.toList())
        assertTrue(a.biome.contentEquals(b.biome))
        assertEquals(a.npc!!.home, b.npc!!.home)
        assertTrue(a.heartX != b.heartX || a.heartY != b.heartY)
    }

    @Test
    fun neutrumAndRivalLandCannotBeTouched() {
        val g = Game(5, pvpPlayers = 2, pvpSeat = 1)
        val l = g.pvp!!
        assertEquals(l.width, g.W)
        val n = l.neutra.first()
        val nx = n.x0 + 14; val ny = n.y0 + 3
        assertEquals(Tile.NEUTRUM, g.tiles[g.idx(nx, ny)])
        assertEquals(PvpLayout.Zone.NEUTRUM, l.zone(nx, ny))
        g.basalt = 999f; g.gold = 999f
        assertNotNull(g.paintRoom(nx, ny, RoomType.FARM))
        assertNotNull(g.placeBuilding(nx, ny, BuildingType.entries.first()))
        g.setDigMark(nx, ny, true); assertTrue(!g.digMark[g.idx(nx, ny)])
        // Gebiet des Mitspielers: eigener Grundriss (mit eigenem Tor), aber gesperrt.
        val t = l.territories[0]
        val rx = (t.x0 until t.x1).first { g.tiles[g.idx(it, t.y0)] == Tile.GATE }
        assertEquals(PvpLayout.Zone.RIVAL, l.zone(rx, t.y0 + 3))
        assertNotNull(g.placeBuilding(rx, t.y0 + 3, BuildingType.entries.first()))
        g.setDigMark(t.x0 + 5, t.y0 + 5, true); assertTrue(!g.digMark[g.idx(t.x0 + 5, t.y0 + 5)])
        // Das eigene Gebiet geht wie im normalen Spiel.
        val rock = g.tiles.indices.first { g.tiles[it] == Tile.ROCK && g.own(it % g.W, it / g.W) }
        g.setDigMark(rock % g.W, rock / g.W, true); assertTrue(g.digMark[rock])
        repeat(600) { g.update(0.1f, 0L) }
    }

    @Test
    fun territoriesTravelBetweenPlayers() {
        val a = Game(9, pvpPlayers = 2, pvpSeat = 0)
        val b = Game(9, pvpPlayers = 2, pvpSeat = 1)
        a.tiles[a.idx(a.ox + 4, a.oy + 4)] = Tile.FLOOR
        a.room[a.idx(a.gateX, a.oy + 3)] = RoomType.FARM.ordinal
        a.building[a.idx(a.gateX, a.oy + 5)] = BuildingType.entries.last().ordinal
        assertTrue(PvpLayout.unpack(b, 0, PvpLayout.pack(a)))
        assertEquals(Tile.FLOOR, b.tiles[b.idx(a.ox + 4, a.oy + 4)])
        assertEquals(RoomType.FARM.ordinal, b.rivalRoom[b.idx(a.gateX, a.oy + 3)])
        assertEquals(BuildingType.entries.last().ordinal, b.rivalBuilding[b.idx(a.gateX, a.oy + 5)])
        // Fremde Räume zählen nicht für das eigene Spiel.
        assertEquals(0, b.roomTiles(RoomType.FARM))
        assertTrue(BuildingType.entries.size <= PvpLayout.MAX_KINDS && RoomType.entries.size <= PvpLayout.MAX_KINDS)
    }

    @Test
    fun oldSavesMoveOntoTheBiggerMap() {
        // Ein Stand im alten Format (24 × 24, ohne „w“/„h“): Herzstein bei (12,21), Farm daneben.
        val g = Game(3)
        val o = org.json.JSONObject(SaveGame.save(g, 0L))
        o.remove("w"); o.remove("h")
        val ow = 24; val n = ow * ow
        val tiles = CharArray(n) { '1' }
        for (y in 0 until ow) for (x in 0 until ow) if (x == 0 || y == 0 || x == ow - 1 || y == ow - 1) tiles[y * ow + x] = '0'
        tiles[12] = '3'
        for (y in 1..19) tiles[y * ow + 12] = '2'
        for (y in 20..22) for (x in 11..13) tiles[y * ow + x] = '4'
        tiles[20 * ow + 9] = '2'
        o.put("tiles", String(tiles))
        val room = IntArray(n) { -1 }; room[20 * ow + 9] = RoomType.FARM.ordinal
        o.put("room", org.json.JSONArray(room.toList()))
        for (k in listOf("building", "trap")) o.put(k, org.json.JSONArray(IntArray(n) { -1 }.toList()))
        o.put("trapUses", org.json.JSONArray(IntArray(n).toList()))
        o.put("digMark", "0".repeat(n)); o.put("structureLost", "0".repeat(n))
        o.put("lwDanger", org.json.JSONArray(IntArray(n).toList()))
        val (l, _) = SaveGame.load(o.toString())
        assertEquals(Tile.HEART, l.tiles[l.idx(Game.HEART_X, Game.HEART_Y)])
        assertEquals(RoomType.FARM.ordinal, l.room[l.idx(10, 34)])
        assertEquals(Tile.GATE, l.tiles[l.idx(l.gateX, 0)])
        // Vom Tor führt ein Gang hinunter zum alten Teil.
        assertTrue(MapTest.reaches(l, l.gateX, 0, Game.HEART_X, Game.HEART_Y - 2))
    }
}

class NpcTest {
    @Test
    fun npcSitsInTheSameNeutrumForEveryone() {
        val seed = 77L
        val views = (0 until 3).map { Game(seed, pvpPlayers = 3, pvpSeat = it) }
        // Global: Sitz, hinter dem sein Neutrum liegt, und welches davon – für alle gleich.
        assertEquals(1, views.map { it.npc!!.home }.toSet().size)
        val g = views[0]; val n = g.npc!!
        assertEquals(Tile.TREPPE, g.tiles[g.idx(n.stairX, n.stairY)])
        assertEquals(Tile.HEART, g.tiles[g.idx(n.heartX, n.heartY)])
        assertEquals(Tile.TREPPE, g.tiles[g.idx(g.stairX, g.stairY)])
        assertNull(Game(seed).npc)
    }

    @Test
    fun npcDigsOnlyItsOwnLandAtOnePointThree() {
        val g = Game(12, pvpPlayers = 2, pvpSeat = 0)
        val n = g.npc!!
        val before = g.tiles.copyOf()
        repeat(100) { g.update(0.1f, 0L) } // 10 s
        // 10 s / (2,5 s / 1,3) ≈ 5,2 Felder
        assertEquals(5, n.dug)
        var t = 0f
        while (!n.hallDone && t < 600f) { g.update(0.1f, 0L); t += 0.1f }
        assertTrue(n.hallDone)
        // Nur in seinem Neutrum hat sich etwas geändert.
        // (Die Stollen zu den Gebieten liegen schon seit Spielbeginn offen.)
        for (i in g.tiles.indices) if (g.npcDug[i] && g.tiles[i] != before[i]) assertNotNull(g.npcAt(i % g.W, i / g.W))
        for (i in g.tiles.indices) if (g.npcAt(i % g.W, i / g.W) == null && g.tiles[i] != before[i]) {
            assertTrue(g.own(i % g.W, i / g.W), "außerhalb seines Gebiets verändert: ${i % g.W},${i / g.W}")
        }
        // Seine Trupps brechen in seiner Halle auf und laufen durch den Stollen.
        n.attackTimer = 0f
        g.update(0.1f, 0L)
        val squad = g.heroes.filter { it.npc }
        assertTrue(squad.isNotEmpty())
        squad.forEach { assertTrue(kotlin.math.abs(it.x - (n.stairX + 0.5f)) < 1.5f) }
    }

    private fun beaten(seed: Long): Game {
        val g = Game(seed, pvpPlayers = 2)
        g.chooseFaction(Faction.BUND)
        val n = g.npc!!
        n.heartHp = 1f; n.garrison = 0
        var tries = 0
        while (n.state == Npc.State.HOSTILE && tries++ < 40) {
            g.day = 10 + tries
            g.creatures.forEach { it.state = CreatureState.AKTIV; it.injuredUntilMs = 0 }
            g.assaultNpc(g.creatures.filter { it.available && !it.isHerald }.take(3), 0L)
        }
        assertEquals(Npc.State.DEFEATED, n.state)
        return g
    }

    @Test
    fun annexingGivesLandTroopsResearchAndFaction() {
        val g = beaten(21)
        val n = g.npc!!
        n.strength = 6f; n.garrison = 4
        val creatures = g.creatures.size
        assertNull(g.annexNpc(0L))
        assertEquals(Npc.State.ANNEXED, n.state)
        assertEquals(creatures + 4, g.creatures.size)
        assertTrue(n.techs().all { g.has(it) })
        assertTrue(n.faction in g.ownedFactions())
        val x = n.home.x0 + 14; val y = n.home.y0 + 4
        assertTrue(g.own(x, y))
        g.setDigMark(x, y, true)
        repeat(50) { g.update(0.1f, 0L) }
        assertEquals(Tile.FLOOR, g.tiles[g.idx(x, y)], "das alte Kultvolk gräbt für dich")
    }

    @Test
    fun puppetNeedsAHeroAndHelpsInWaves() {
        val g = beaten(22)
        g.creatures.removeAll { !it.isHerald }
        assertNotNull(g.puppetNpc(), "der Vorbote steht nicht zur Wahl")
        g.spawnCreature(Body.SCHLACKENHAND).xp = 100f
        assertNull(g.puppetNpc())
        assertEquals(Npc.State.PUPPET, g.npc!!.state)
        assertNotNull(g.npc!!.style)
        val before = g.creatures.size
        g.startWave()
        assertTrue(g.creatures.count { it.allied } > 0)
        g.finishWave()
        assertEquals(before, g.creatures.size)
    }

    @Test
    fun annihilationSalvagesAndAsksAboutANewHeart() {
        val g = beaten(23)
        val n = g.npc!!
        n.garrison = 10
        val gold = g.gold
        assertNull(g.destroyNpc())
        assertEquals(Npc.State.RUINS, n.state)
        assertTrue(g.gold > gold)
        assertTrue((n.home.y0 until n.home.y1).all { y -> (n.home.x0 until n.home.x1).all { x -> g.rivalRoom[g.idx(x, y)] < 0 } })
        assertNull(g.allowNpcHeart(false))
        assertEquals(Npc.State.YOURS, n.state)
        assertTrue(g.own(n.heartX, n.heartY))
    }

    private fun vacant(seed: Long): Game {
        val g = beaten(seed)
        assertNull(g.destroyNpc())
        assertNull(g.allowNpcHeart(true))
        assertEquals(Npc.State.VACANT, g.npc!!.state)
        return g
    }

    @Test
    fun yourHeroMakesAPuppetWithLoyaltyMinusThirtyPlusPopularity() {
        val g = vacant(31)
        g.devotion = 60f
        g.spawnCreature(Body.SCHLACKENHAND).xp = 100f
        assertNull(g.occupyNpcHeart())
        val n = g.npc!!
        assertEquals(Npc.State.PUPPET, n.state)
        assertEquals(Npc.Founder.PLAYER, n.founder)
        assertEquals(30, n.loyalty)
        assertEquals(Tile.HEART, g.tiles[g.idx(n.heartX, n.heartY)])
        assertNotNull(g.occupyNpcHeart(), "nur einmal")
    }

    @Test
    fun foreignHeroesClaimAnEmptyHeartAsNeutralHold() {
        val g = vacant(32)
        g.devotion = 50f
        val n = g.npc!!
        // Ein überlebender Krieger des Kults geht vor: −20 % + Beliebtheit.
        g.heroes += Hero(HeroType.SCHILDRITTER, 5.5f, 5.5f).also { it.npc = true }
        var days = 0
        while (n.state == Npc.State.VACANT && days < 60) { g.devotion = 50f; g.newDay(); days++ }
        assertEquals(Npc.State.NEUTRAL, n.state)
        assertEquals(Npc.Founder.NPC, n.founder)
        assertEquals(Npc.Style.BOLLWERK, n.style)
        assertEquals(30, n.loyalty)
        assertTrue(g.heroes.none { it.npc })
        // Ohne Kultkrieger kommt einer der Lichtwacht: −50 % + Beliebtheit.
        assertEquals(10, Npc.startLoyalty(Npc.Founder.WAVE, 60f))
        assertEquals(40, Npc.startLoyalty(Npc.Founder.NPC, 60f))
    }

    @Test
    fun loyaltyFollowsDevotionAndDecidesAllegiance() {
        val g = vacant(33)
        g.devotion = 40f
        g.spawnCreature(Body.SCHLACKENHAND).xp = 100f
        assertNull(g.occupyNpcHeart())
        val n = g.npc!!
        assertEquals(10, n.loyalty)
        // Wenig Hingabe: Die Treue sinkt, bis der Marionettenstaat sich lossagt.
        g.devotion = 10f
        var days = 0
        while (n.state == Npc.State.PUPPET && days < 30) { g.newDay(); g.devotion = 10f; days++ }
        assertEquals(Npc.State.NEUTRAL, n.state)
        assertTrue(n.loyalty < 0)
        // Viel Hingabe und Geschenke holen ihn zurück.
        days = 0
        while (n.state == Npc.State.NEUTRAL && days < 60) { g.gold = 200f; assertNull(g.giftNpc()); assertNotNull(g.giftNpc(), "einmal pro Tag"); g.newDay(); g.devotion = 90f; days++ }
        assertEquals(Npc.State.PUPPET, n.state)
        assertTrue(n.loyalty >= Npc.JOIN_LOYALTY)
    }

    @Test
    fun pvpWavesClimbOutOfTheStairs() {
        val g = Game(14, pvpPlayers = 2)
        g.startWave()
        g.update(0.1f, 0L)
        val h = g.heroes.first { !it.npc }
        assertTrue(kotlin.math.abs(h.x - (g.stairX + 0.5f)) < 1f && kotlin.math.abs(h.y - (g.stairY + 0.5f)) < 1f, "${h.x},${h.y}")
    }

    @Test
    fun stairsAreIndestructible() {
        val g = Game(5L, pvpPlayers = 2, pvpSeat = 0)
        val stairs = g.tiles.indices.filter { g.tiles[it] == Tile.TREPPE }
        assertTrue(stairs.isNotEmpty())
        for (n in g.npcs) { n.heartHp = 0f; g.defeatNpc(n); g.destroyNpc(n) }
        for (i in stairs) assertEquals(Tile.TREPPE, g.tiles[i])
    }
}
