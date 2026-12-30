package de.taymaerz.abyssal.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Nischen, Wasserfallen, Heilkräutergarten, Burggräben und Fährkähne. */
class TerrainTest {
    private val now = 1_800_000_000_000L

    private fun game(seed: Long = 77) = Game(seed).apply {
        chooseFaction(Faction.BUND); if (champion == null) spawnChampion()
        gold = 200f; basalt = 250f; food = 50f; cards.clear()
        techs += listOf(Tech.FALLENBAU, Tech.NEBELKUNDE, Tech.PFAHLBAU)
    }
    /** Ein leerer Saal rings um das Herz: so stört keine zufällige Karte. */
    private fun hall(g: Game, x0: Int, y0: Int, x1: Int, y1: Int) {
        for (y in y0..y1) for (x in x0..x1) { val i = g.idx(x, y); g.tiles[i] = Tile.FLOOR; g.room[i] = -1; g.building[i] = -1; g.trap[i] = -1; g.biome[i] = 0 }
        g.mapVersion++
    }
    private fun paint(g: Game, r: RoomType, xs: IntRange, ys: IntRange) { for (y in ys) for (x in xs) { g.tiles[g.idx(x, y)] = Tile.FLOOR; g.room[g.idx(x, y)] = r.ordinal }; g.mapVersion++ }
    private fun foe(g: Game, x: Float, y: Float, hp: Float = 5000f) = Hero(HeroType.KNAPPE, x, y).also { it.hp = hp; g.heroes += it }

    @Test
    fun impsHollowOutOneThird() {
        val g = game()
        val y = g.heartY; val x0 = g.heartX
        hall(g, x0 - 4, y - 4, x0 + 4, y - 2)
        val i = g.idx(x0 + 5, y - 3); g.tiles[i] = Tile.ROCK; g.biome[i] = 0; g.mapVersion++
        g.imps.clear(); g.imps += Imp(x0 + 3.5f, y - 2.5f)
        val before = g.basalt
        assertNull(g.markNiche(x0 + 5, y - 3, true))
        repeat(1200) { if (g.tiles[i] == Tile.ROCK) g.update(0.05f, now) }
        assertEquals(Tile.NISCHE, g.tiles[i])
        assertFalse(g.walkable(i)); assertFalse(g.digMark[i])
        assertTrue(g.basalt > before)
        // Bestückt gräbt sie niemand weg; leer schon.
        g.gold = 200f; g.basalt = 250f
        assertNotNull(g.mountWallPart(i, WallPart.HURDE))
        assertNull(g.mountWallPart(i, WallPart.FALLBEIL))
        g.setDigMark(x0 + 5, y - 3, true); assertFalse(g.digMark[i])
        val l = SaveGame.load(SaveGame.save(g, now)).first
        assertEquals(Tile.NISCHE, l.tiles[i]); assertEquals(WallPart.FALLBEIL, l.wallPart(i))
        g.demolish(x0 + 5, y - 3); assertNull(g.wallPart(i))
        g.setDigMark(x0 + 5, y - 3, true); assertTrue(g.digMark[i])
        repeat(1200) { if (g.tiles[i] == Tile.NISCHE) g.update(0.05f, now) }
        assertEquals(Tile.FLOOR, g.tiles[i])
    }

    @Test
    fun nicheTrapsHurtWithoutGarrison() {
        for (p in WallPart.entries.filter { it.niche }) {
            val g = game()
            val i = g.idx(g.heartX, g.heartY - 6); g.tiles[i] = Tile.NISCHE; g.techs += Tech.entries.filter { it == p.requires }
            assertNull(g.mountWallPart(i, p), p.name)
            g.creatures.clear()
            val h = foe(g, g.heartX + 0.5f, g.heartY - 6 + 1.5f)
            repeat(8) { h.x = g.heartX + 0.5f; h.y = g.heartY - 4.5f; g.updateEngines(0.26f) }
            assertTrue(h.hp < 5000f, p.name)
        }
    }

    @Test
    fun waterTrapsStrikeTheShoreAndRefill() {
        val g = game()
        paint(g, RoomType.WERKSTATT, g.heartX - 4..g.heartX - 2, g.heartY - 6..g.heartY - 4)
        val x = g.heartX + 3; val y = g.heartY - 3
        hall(g, x - 2, y - 1, x + 1, y + 1)
        val i = g.idx(x, y)
        assertNotNull(g.placeTrap(x, y, TrapType.KRAKENARM))
        g.tiles[i] = Tile.WASSER; g.mapVersion++
        assertNotNull(g.placeTrap(x, y, TrapType.FUNKEN))
        assertNull(g.placeTrap(x, y, TrapType.KRAKENARM))
        val h = foe(g, x - 0.5f, y + 0.5f)
        g.updateEngines(0.26f)
        assertTrue(h.hp < 5000f && h.stun > 0f); assertEquals(3, g.trapUses[i])
        g.updateEngines(0.26f); assertEquals(3, g.trapUses[i], "die Falle braucht eine Pause")
        g.terrainNewDay(); assertEquals(4, g.trapUses[i])
        assertFalse(TrapType.KRAKENARM.castle)
    }

    @Test
    fun attackersFillMoatsAndStakesHurt() {
        val g = game()
        val x = g.heartX + 3; val y = g.heartY - 3
        hall(g, x - 2, y - 1, x + 2, y + 1)
        assertNull(g.placeBuilding(x, y, BuildingType.BURGGRABEN))
        val i = g.idx(x, y)
        assertNotNull(g.mountWallPart(i, WallPart.STACHELN))
        assertNull(g.mountWallPart(i, WallPart.PFLOECKE))
        val l = SaveGame.load(SaveGame.save(g, now)).first; assertEquals(WallPart.PFLOECKE, l.wallPart(i))
        val h = foe(g, x + 0.5f, y + 0.5f)
        val full = g.structureHp[i]; assertTrue(full > 0f)
        g.updateEngines(0.26f)
        assertTrue(h.hp < 5000f); assertTrue(g.structureHp[i] < full)
        repeat(600) { h.x = x + 0.5f; h.y = y + 0.5f; g.updateEngines(0.26f) }
        assertEquals(-1, g.building[i]); assertNull(g.wallPart(i))
    }

    @Test
    fun ownUnitsFillMoatsOnOrder() {
        val g = game()
        val x = g.heartX + 3; val y = g.heartY - 3
        hall(g, g.heartX - 1, y - 1, x + 2, y + 1)
        g.placeBuilding(x, y, BuildingType.BURGGRABEN); g.placeBuilding(x, y + 1, BuildingType.BURGGRABEN)
        repeat(3) { g.spawnCreature(Body.ROTZAHN).apply { this.x = g.heartX + 0.5f; this.y = y + 0.5f } }
        assertEquals(2, g.wallRun(g.idx(x, y)).size)
        assertNull(g.orderFillRun(g.idx(x, y)))
        assertTrue(SaveGame.load(SaveGame.save(g, now)).first.fillMark[g.idx(x, y)])
        repeat(1600) { if (g.fillMark.any { it }) g.update(0.05f, now) }
        assertEquals(-1, g.building[g.idx(x, y)]); assertEquals(-1, g.building[g.idx(x, y + 1)])
    }

    @Test
    fun herbGardenHeals() {
        val g = game()
        paint(g, RoomType.HEILGARTEN, g.heartX - 4..g.heartX - 2, g.heartY - 4..g.heartY - 2)
        assertTrue(g.herbHealing() > 3f)
        val c = g.spawnCreature(Body.ROTZAHN); c.x = g.heartX - 2.5f; c.y = g.heartY - 2.5f; c.hp = 1f
        val far = g.spawnCreature(Body.ROTZAHN); far.x = g.heartX + 7.5f; far.y = g.heartY + 7.5f; far.hp = 1f
        val hurt = g.spawnCreature(Body.ROTZAHN); hurt.state = CreatureState.VERWUNDET; hurt.injuredUntilMs = now + 60_000
        repeat(3) { g.updateTerrain(1.01f) }
        assertTrue(c.hp > 5f || c.hp == c.maxHp); assertEquals(1f, far.hp)
        assertTrue(hurt.injuredUntilMs in now..now + 59_900)
    }

    @Test
    fun ferriesCarryUnitsAcross() {
        val g = game()
        val y = g.heartY - 4; val x0 = g.heartX - 5
        // Eine Insel hinter einem Wassergraben, ringsum Fels.
        for (yy in y - 2..y + 2) for (xx in x0 - 1..x0 + 9) { val i = g.idx(xx, yy); g.tiles[i] = Tile.HARD; g.room[i] = -1; g.building[i] = -1; g.trap[i] = -1; g.biome[i] = 0 }
        for (yy in y - 1..y + 1) for (xx in x0..x0 + 8) g.tiles[g.idx(xx, yy)] = if (xx in x0 + 3..x0 + 5) Tile.WASSER else Tile.FLOOR
        g.building[g.idx(x0 + 2, y - 1)] = BuildingType.WERFT.ordinal; g.mapVersion++
        val from = g.idx(x0, y); val to = g.idx(x0 + 8, y)
        val cs = List(6) { g.spawnCreature(Body.ROTZAHN).apply { x = x0 + 0.5f; this.y = y + 0.5f } }
        assertFalse(g.ferryFree(cs[0])); assertTrue(g.bfsPath(from, to, g.ferryFree(cs[0])).isEmpty())
        g.gold = 200f; g.basalt = 250f
        assertNull(g.buildShip(ShipType.FAEHRE)); assertEquals(4, g.ferrySeats)
        assertTrue(g.bfsPath(from, to, g.ferryFree(cs[0])).isNotEmpty())
        assertTrue(g.bfsPath(from, to).isEmpty(), "Angreifer haben keine Kähne")
        // Ein Feind drüben: alle wollen hinüber, aber nie sitzen mehr als vier im Kahn.
        foe(g, x0 + 8.5f, y + 0.5f, 1e6f).also { it.stun = 1e6f }
        var most = 0
        repeat(900) { g.heroes.forEach { h -> h.x = x0 + 8.5f; h.y = y + 0.5f; h.cooldown = 99f }; g.update(0.05f, now); most = maxOf(most, g.creatures.count { g.afloat(it) }) }
        assertTrue(most in 1..4, "$most")
        assertTrue(cs.count { it.x > x0 + 6 } >= 4, cs.joinToString { "${it.x}" })
    }
}
