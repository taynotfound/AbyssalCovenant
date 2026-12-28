package de.taymaerz.abyssal.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Burganlagen und sagenhafte Verteidigung: jede Fraktion darf sie bauen, und jede Wirkung tut, was sie verspricht. */
class CastleDefenseTest {
    private val now = 1_800_000_000_000L

    private fun run(g: Game, seconds: Float) {
        var t = 0f
        while (t < seconds) { g.update(0.1f, now); t += 0.1f }
    }

    private fun game(seed: Long, f: Faction = Faction.BUND): Game {
        val g = Game(seed)
        g.chooseFaction(f)
        // Alle Forschungen außer einer: sonst wäre der Forschungssieg erreicht und das Spiel stünde still.
        g.techs += Tech.entries - Tech.SPITZHACKE
        g.basalt = 20000f; g.gold = 20000f
        for (x in 8..24) g.tiles[g.idx(x, 3)] = Tile.FLOOR
        return g
    }

    /** Ein Held, der sich nicht vom Fleck rührt (betäubt), damit die Abstände im Test stimmen. */
    private fun hero(g: Game, x: Float, y: Float = 3.5f): Hero =
        Hero(HeroType.entries.first(), x, y).also { it.maxHp = 5000f; it.hp = 5000f; g.heroes += it }

    @Test
    fun everyCastleDefenseBelongsToEveryone() {
        val castle = BuildingType.entries.filter { it.castle }
        assertTrue(castle.size >= 25, "Burganlagen und Sagenbauten fehlen")
        assertTrue(castle.all { it.faction == null && it.defense != null })
        assertTrue(BuildingType.entries.count { it.legend } >= 10, "sagenhafte Verteidigung fehlt")
        assertTrue(TrapType.entries.count { it.castle } >= 8)
        // Jede neue Wirkung kommt mindestens einmal vor.
        for (k in DefenseKind.entries) assertTrue(BuildingType.entries.any { it.defense == k }, "keine Anlage mit $k")
        for (e in TrapEffect.entries) assertTrue(TrapType.entries.any { it.effect == e }, "keine Falle mit $e")
        // Jede Fraktion darf jede Burganlage setzen (Zugbrücke braucht Wasser).
        for (f in listOf(Faction.MENSCHEN, Faction.DRACHEN, Faction.UNTOTE)) {
            val g = game(80, f)
            for ((n, b) in castle.filter { !it.needsWater }.withIndex()) {
                val x = 8 + n % 17; val y = 3
                g.building[g.idx(x, y)] = -1
                assertNull(g.placeBuilding(x, y, b), "${f.name} darf ${b.name} nicht bauen")
                g.building[g.idx(x, y)] = -1
            }
        }
    }

    @Test
    fun lockedWithoutResearch() {
        val g = Game(81)
        g.chooseFaction(Faction.BUND)
        g.basalt = 2000f; g.gold = 2000f
        g.tiles[g.idx(12, 3)] = Tile.FLOOR
        assertNotNull(g.placeBuilding(12, 3, BuildingType.DRACHENHORST), "der Drachenhorst braucht Wurzelbund")
        assertNull(g.placeBuilding(12, 3, BuildingType.HOLZPALISADE), "die Palisade braucht keine Forschung")
    }

    @Test
    fun strongerWallsShieldMore() {
        val g = game(82)
        assertNull(g.placeBuilding(10, 3, BuildingType.HOLZPALISADE))
        assertEquals(0.82f, g.defenseShield(10.5f, 3.5f), 0.001f)
        assertNull(g.placeBuilding(11, 3, BuildingType.EISWALL))
        assertEquals(0.595f, g.defenseShield(10.5f, 3.5f), 0.001f)
    }

    @Test
    fun towersSiegeEnginesAndBallistasHitFromAfar() {
        for (b in listOf(BuildingType.RUNDTURM, BuildingType.TRIBOK, BuildingType.BALLISTE, BuildingType.FEUERBALLISTE, BuildingType.DRACHENHORST, BuildingType.ZAUBERTURM)) {
            val g = game(83)
            assertNull(g.placeBuilding(10, 3, b))
            val h = hero(g, 14.5f)
            run(g, 0.2f)
            h.x = 14.5f; h.y = 3.5f
            val before = h.hp
            repeat(40) { h.stun = 5f; h.x = 14.5f; h.y = 3.5f; g.update(0.1f, now) }
            assertTrue(h.hp < before, "${b.name} sollte einen Helden in 4 Feldern treffen")
        }
    }

    @Test
    fun aMangonelCannotHitUpClose() {
        val g = game(84)
        assertNull(g.placeBuilding(10, 3, BuildingType.STEINSCHLEUDER))
        val h = hero(g, 10.6f)
        val before = h.hp
        repeat(40) { h.stun = 5f; h.x = 10.6f; h.y = 3.5f; g.update(0.1f, now) }
        assertEquals(before, h.hp, 0.001f, "die Steinschleuder trifft nichts direkt vor sich")
    }

    @Test
    fun theGateHoldsHeroes() {
        val g = game(85)
        assertNull(g.placeBuilding(10, 3, BuildingType.FALLGITTER))
        val h = hero(g, 10.8f)
        var held = false
        repeat(40) { h.x = 10.8f; h.y = 3.5f; g.update(0.1f, now); if (h.stun > 1f) held = true }
        assertTrue(held, "das Fallgitter sollte den Helden festhalten")
    }

    @Test
    fun pitchBurnsOnlyNextToABrazier() {
        val g = game(86)
        // Ohne Feuerkorb: nur Pech, kein Brand
        val plain = hero(g, 12.5f)
        g.trap[g.idx(12, 3)] = TrapType.PECHGRABEN.ordinal; g.trapUses[g.idx(12, 3)] = 4
        triggerAt(g, plain, 12, 3)
        assertTrue(plain.slow >= 4f, "Pech bremst")
        assertEquals(0f, plain.burn, 0.001f, "ohne Feuerkorb brennt nichts")
        // Mit Feuerkorb: das Pech fängt Feuer
        assertNull(g.placeBuilding(16, 3, BuildingType.FEUERKORB))
        val lit = hero(g, 13.5f)
        g.trap[g.idx(13, 3)] = TrapType.PECHGRABEN.ordinal; g.trapUses[g.idx(13, 3)] = 4
        triggerAt(g, lit, 13, 3)
        assertTrue(lit.burn > 0f, "neben dem Feuerkorb brennt das Pech")
    }

    @Test
    fun bothFiresLightBothKindsOfPitch() {
        for (fire in listOf(BuildingType.FEUERKORB, BuildingType.FEUERBECKEN)) {
            // Pechgraben (Falle)
            val g = game(90)
            assertNull(g.placeBuilding(16, 3, fire))
            val ditch = hero(g, 13.5f)
            g.trap[g.idx(13, 3)] = TrapType.PECHGRABEN.ordinal; g.trapUses[g.idx(13, 3)] = 4
            triggerAt(g, ditch, 13, 3)
            assertTrue(ditch.burn > 0f, "${fire.name} entzündet den Pechgraben")
            // Pechkessel (Wehr), nur der Kessel selbst: 14 Schaden, brennend doppelt
            val k = game(91)
            assertNull(k.placeBuilding(12, 3, BuildingType.PECHKESSEL))
            assertNull(k.placeBuilding(15, 3, fire))
            val poured = hero(k, 13.5f)
            k.updateEngines(0.3f)
            assertTrue(poured.burn > 0f, "${fire.name} entzündet den Pechkessel")
        }
    }

    @Test
    fun noTwoBuildingsShareAName() {
        val was = Lang.english
        try {
            for (en in listOf(false, true)) {
                Lang.english = en
                val twice = BuildingType.entries.groupBy { it.label }.filter { it.value.size > 1 }
                assertTrue(twice.isEmpty(), "doppelte Namen: $twice")
            }
        } finally { Lang.english = was }
    }

    /** Löst die Falle auf (x, y) über den Spielablauf aus. */
    private fun triggerAt(g: Game, h: Hero, x: Int, y: Int) {
        val uses = g.trapUses[g.idx(x, y)]
        repeat(30) {
            if (g.trapUses[g.idx(x, y)] < uses) return
            h.x = x + 0.5f; h.y = y + 0.5f; h.lastTile = -1
            g.update(0.1f, now)
        }
        assertTrue(g.trapUses[g.idx(x, y)] < uses, "die Falle sollte auslösen")
    }

    @Test
    fun lightningLeapsBetweenHeroes() {
        val g = game(87)
        assertNull(g.placeBuilding(10, 3, BuildingType.ZAUBERTURM))
        val hs = listOf(hero(g, 13.5f), hero(g, 15.5f), hero(g, 17.5f))
        repeat(20) { hs.forEachIndexed { n, h -> h.stun = 5f; h.x = 13.5f + 2 * n; h.y = 3.5f }; g.update(0.1f, now) }
        assertTrue(hs.all { it.hp < 5000f }, "der Blitz sollte alle drei Helden treffen")
    }

    @Test
    fun theBloodTowerHealsCreatures() {
        val g = game(88)
        assertNull(g.placeBuilding(12, 3, BuildingType.BLUTTURM))
        val c = g.creatures.first()
        c.hp = c.maxHp / 2f
        val h = hero(g, 14.5f)
        repeat(30) { c.x = 12.5f; c.y = 4.0f; h.stun = 5f; h.x = 14.5f; h.y = 3.5f; g.update(0.1f, now) }
        assertTrue(h.hp < 5000f, "der Blutturm saugt den Helden aus")
        assertTrue(c.hp > c.maxHp / 2f, "und heilt die Kreatur")
    }

    @Test
    fun castleTrapsHitHarder() {
        assertTrue(TrapType.FALLGRUBE.power > 1f)
        assertTrue(TrapType.ROLLSTAEMME.power > TrapType.FALLGRUBE.power)
        val g = game(89)
        val h = hero(g, 12.5f)
        g.trap[g.idx(12, 3)] = TrapType.FROSTRUNE.ordinal; g.trapUses[g.idx(12, 3)] = 4
        triggerAt(g, h, 12, 3)
        assertTrue(h.slow > 0f && h.hp < 5000f, "die Frostrune bremst und verletzt")
    }

    @Test
    fun allBuildingsTravelOnline() {
        assertTrue(BuildingType.entries.size <= PvpLayout.MAX_KINDS)
        val a = Game(9, pvpPlayers = 2, pvpSeat = 0)
        val b = Game(9, pvpPlayers = 2, pvpSeat = 1)
        val i = a.idx(a.gateX, a.oy + 5)
        for (t in listOf(BuildingType.SOELDNERGILDE, BuildingType.RUNDTURM, BuildingType.SPUKTURM)) {
            a.building[i] = t.ordinal
            assertTrue(PvpLayout.unpack(b, 0, PvpLayout.pack(a)))
            assertEquals(t.ordinal, b.rivalBuilding[i], "${t.name} kommt beim Mitspieler an")
        }
    }
}
