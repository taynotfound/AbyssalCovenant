package de.taymaerz.abyssal.core

import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Neutren mit je einem NPC – im Mehrspieler und im Einzelspiel –, Seen, Besitzfarben und die Wahl nach dem Sieg. */
class NeutrumTest {

    private fun beaten(seed: Long = 3L, npcs: Int = 2): Pair<Game, Npc> {
        val g = Game(seed, soloNpcs = npcs)
        g.chooseFaction(Faction.entries.first { it != g.npcs[0].faction })
        val n = g.npcs[0]
        n.heartHp = 0f
        g.defeatNpc(n)
        return g to n
    }

    private fun veteran(g: Game): Creature = g.spawnCreature(rosterOf(g.faction).first()).also { it.xp = 100f }

    private fun touches(g: Game, a: Int, home: PvpLayout.Rect): Boolean {
        val l = g.pvp!!
        for (y in 0 until g.H) for (x in 0 until g.W) if (l.zoneId(x, y) == home.id)
            for ((dx, dy) in listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)) if (g.inside(x + dx, y + dy) && l.zoneId(x + dx, y + dy) == a) return true
        return false
    }

    @Test
    fun oneNpcPerNeutrum() {
        for ((players, count) in listOf(2 to 3, 3 to 4, 4 to 6)) {
            val g = Game(11L, pvpPlayers = players, pvpSeat = 0)
            assertEquals(count, g.npcs.size, "$players Spieler")
            assertEquals(count, g.npcs.map { it.home.id }.toSet().size)
            assertEquals(count, g.npcs.map { it.name }.toSet().size, "unterscheidbare Namen")
            for (n in g.npcs) {
                assertEquals(Tile.HEART, g.tiles[g.idx(n.heartX, n.heartY)])
                assertTrue(n.cells(g).any { g.tiles[it] == Tile.TREPPE }, "Treppe im Neutrum ${n.index}")
            }
        }
    }

    @Test
    fun soloNpcsAreAttachedAndVisible() {
        for (seed in 1L..12L) for (k in 1..PvpLayout.MAX_SOLO) {
            val g = Game(seed, soloNpcs = k)
            assertEquals(k, g.npcs.size)
            assertTrue(g.solo); assertFalse(g.versus)
            for (n in g.npcs) {
                assertTrue(touches(g, 0, n.home), "Seed $seed, NPC ${n.index} grenzt nicht an")
                assertTrue(g.visible(n.heartX, n.heartY))
                assertTrue(g.npcLinked(n), "Seed $seed: kein Stollen zu NPC ${n.index}")
            }
        }
        assertTrue(Game(1L).npcs.isEmpty())
    }

    @Test
    fun everyTileShowsItsOwner() {
        val g = Game(4L, soloNpcs = 2)
        val n = g.npcs[0]
        assertEquals(0, g.ownerAt(g.heartX, g.heartY))
        assertEquals(Game.OWNER_NEUTRUM, g.ownerAt(n.heartX, n.heartY))
        assertNotNull(g.locked(n.heartX, n.heartY))
        n.heartHp = 0f; g.defeatNpc(n); assertNull(g.destroyNpc(n))
        assertEquals(0, g.ownerAt(n.heartX, n.heartY))
        assertNull(g.locked(n.heartX, n.heartY))
    }

    @Test
    fun defeatOpensTheChoice() {
        val (g, n) = beaten()
        val ch = assertNotNull(g.currentChoice())
        assertEquals(Npc.CHOICE, ch.key)
        assertEquals(3, ch.options.size)
        assertNull(g.choose(ch.options.size - 1))
        assertEquals(Npc.State.ANNEXED, n.state)
    }

    @Test
    fun puppetCostsTheHeroPaysAndBuildsTowers() {
        val (g, n) = beaten()
        assertTrue(g.puppetHeroes().isEmpty(), "der Vorbote steht nicht zur Wahl")
        assertNotNull(g.puppetNpc(n, g.champion))
        val hero = veteran(g)
        val before = g.creatures.count { !it.allied }
        assertNull(g.puppetNpc(n, hero))
        assertEquals(before - 1, g.creatures.count { !it.allied }, "ein Held weniger")
        assertFalse(hero in g.creatures)
        assertNotNull(g.champion, "der Hauptheld bleibt")
        assertEquals(hero.name, n.ruler)
        assertEquals(2, n.towers.size)
        assertTrue(n.towers.all { g.pvp!!.owns(n.home, it % g.W, it / g.W) })
        g.gold = 0f; g.basalt = 0f
        n.newDay(g)
        assertTrue(g.gold > 0f, "Steuern")
        assertEquals(3, n.towers.size)
        // Die Türme schießen auf Feinde
        val t = n.towers[0]
        val h = Hero(HeroType.entries.first(), t % g.W + 1.5f, t / g.W + 0.5f)
        g.heroes += h
        val hp = h.hp
        n.update(g, 0.1f)
        assertTrue(h.hp < hp)
    }

    @Test
    fun annihilationFlattensEverythingButTheStairs() {
        val (g, n) = beaten()
        assertNull(g.destroyNpc(n))
        for (i in n.cells(g)) assertTrue(g.tiles[i] == Tile.FLOOR || g.tiles[i] == Tile.TREPPE, "${g.tiles[i]}")
        assertTrue(n.cells(g).any { g.tiles[it] == Tile.TREPPE })
        g.gold = 5000f; g.basalt = 5000f; g.techs += Tech.entries
        val i = n.cells(g).first { g.tiles[it] == Tile.FLOOR }
        assertNull(g.paintRoom(i % g.W, i / g.W, RoomType.TEMPEL))
    }

    @Test
    fun annexedLandTakesOnlyItsOwnPeople() {
        val (g, n) = beaten()
        assertNull(g.annexNpc(0L, n))
        g.gold = 5000f; g.basalt = 5000f; g.techs += Tech.entries
        val spot = n.cells(g).first { g.tiles[it] == Tile.FLOOR && g.building[it] < 0 && g.room[it] < 0 && g.trap[it] < 0 }
        val x = spot % g.W; val y = spot / g.W
        val alien = BuildingType.entries.first { it.faction == g.faction }
        val native = BuildingType.entries.first { it.faction == n.faction }
        assertNotNull(g.placeBuilding(x, y, alien))
        assertNull(g.placeBuilding(x, y, native))
    }

    @Test
    fun everyStaircaseSendsItsWave() {
        val g = Game(9L, soloNpcs = 3)
        g.startWave()
        val stairs = g.npcs.map { it.index }.toSet()
        assertTrue(g.stairQueue.map { it.first }.toSet().containsAll(stairs) || g.heroes.map { it.stair }.toSet().containsAll(stairs))
        repeat(400) { g.update(0.1f, 0L) }
        assertTrue(g.heroes.size > 0 || g.stairQueue.isEmpty())
    }

    @Test
    fun soloSaveKeepsNeutrums() {
        val (g, n) = beaten(npcs = 3)
        assertNull(g.puppetNpc(n, veteran(g)))
        val m = g.npcs[1]; m.heartHp = 123f; m.strength = 7f
        g.npcs[2].let { it.heartHp = 0f; g.defeatNpc(it); g.destroyNpc(it) }
        val l = SaveGame.load(SaveGame.save(g, 0L)).first
        assertEquals(3, l.npcs.size)
        assertEquals(g.tiles.toList(), l.tiles.toList())
        assertEquals(Npc.State.PUPPET, l.npcs[0].state)
        assertEquals(n.towers.toList(), l.npcs[0].towers.toList())
        assertEquals(n.ruler, l.npcs[0].ruler)
        assertEquals(n.faction, l.npcs[0].faction)
        assertNotNull(l.champion)
        assertEquals(123f, l.npcs[1].heartHp)
        assertEquals(Npc.State.RUINS, l.npcs[2].state)
        assertTrue(l.own(l.npcs[2].heartX, l.npcs[2].heartY))
        assertEquals(g.heartX, l.heartX)
    }

    @Test
    fun oldMapHasNoNeutrums() {
        val g = Game(5L)
        val l = SaveGame.load(SaveGame.save(g, 0L)).first
        assertTrue(l.npcs.isEmpty())
        assertEquals(g.W to g.H, l.W to l.H)
    }

    @Test
    fun lakesCoverAnOrdinaryShareOfTheMap() {
        val shares = (1L..30L).map { s -> Game(s).let { g -> g.tiles.count { it == Tile.WASSER }.toFloat() / g.tiles.size } }
        assertTrue(shares.average() in 0.05..0.20, "im Mittel ${shares.average()}")
        assertTrue(shares.count { it > 0.03f } >= 25, "fast jede Karte hat Seen: $shares")
    }

    @Test
    fun soloGameRunsForManyDays() {
        val g = Game(21L, soloNpcs = 4)
        g.chooseFaction(Faction.entries[0])
        repeat(9000) { g.update(0.1f, it * 100L); g.heartHp = Balance.HEART_HP; if (it == 3000) g.startWave() }
        assertTrue(g.npcs.any { it.dug > 0 }, "die NPCs graben")
        assertTrue(g.npcs.any { it.raids > 0 }, "die NPCs greifen an")
        assertTrue(abs(g.npcs.size - 4) == 0)
    }
}
