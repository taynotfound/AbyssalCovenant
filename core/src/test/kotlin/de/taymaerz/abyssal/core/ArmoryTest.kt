package de.taymaerz.abyssal.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Waffenschmiede, Ankleidekammer und Munition. */
class ArmoryTest {
    private val now = 1_800_000_000_000L
    private fun game(b: Body = Body.MENSCH_RITTER, n: Int = 2) = Game(91).also { g ->
        g.creatures.clear(); repeat(n) { g.spawnCreature(b) }
        g.gold = 900f; g.basalt = 900f
    }
    private fun Game.house(t: BuildingType): Int {
        // Ein Gangfeld, das vom Startplatz der Einheiten aus erreichbar ist
        val from = tileOf(creatures[0].x, creatures[0].y)
        val i = tiles.indices.filter { walkable(it) && tiles[it] == Tile.FLOOR && room[it] < 0 && building[it] < 0 && it != from && bfsPath(from, it).size in 3..8 }.first()
        building[i] = t.ordinal
        return i
    }

    @Test
    fun thereAre25PiecesAndEveryoneCanWearSome() {
        assertEquals(25, Gear.entries.size)
        assertEquals(25, Gear.entries.map { it.label }.distinct().size)
        for (b in Body.entries) { assertTrue(Gear.entries.any { it.weapon && it.fits(b) }); assertTrue(Gear.entries.any { !it.weapon && it.fits(b) }) }
        for (p in Gear.entries) assertTrue(p.info.isNotEmpty() && p.seconds > 0f)
        assertNotNull(game().dress(Body.MENSCH_RITTER, Gear.LANGBOGEN, false), "Ritter schießen nicht")
        assertNotNull(game().dress(Body.MENSCH_RITTER, Gear.LANGSCHWERT, true), "ein Schwert ist kein Hemd")
    }

    @Test
    fun unitsFetchForgedGearThemselvesAndRejoice() {
        val g = game(); g.house(BuildingType.WAFFENSCHMIEDE)
        val before = g.creatures.map { it.attack }
        assertNull(g.dress(Body.MENSCH_RITTER, Gear.ZWEIHAENDER, false)); assertNull(g.dress(Body.MENSCH_RITTER, Gear.KETTENHEMD, true))
        assertEquals(2, g.missingGear(Gear.ZWEIHAENDER))
        g.waveDelay = 9999f; g.waveDoneToday = true
        var joy = false; var t = 0
        while (t++ < 3000 && g.creatures.any { it.arms == null || it.mail == null }) {
            g.updateArmory(0.1f)
            for (c in g.creatures) { g.gearErrand(c, 0.1f); if (c.mind.emote == Emote.FREUDE && c.mind.say != null) joy = true }
        }
        assertTrue(g.creatures.all { it.arms == Gear.ZWEIHAENDER && it.mail == Gear.KETTENHEMD }, "nicht ausgerüstet nach ${t / 10} s")
        assertTrue(joy, "niemand freut sich")
        assertEquals(0, g.armory.stock.sum()); assertEquals(4, g.equipEvents)
        g.creatures.forEachIndexed { k, c -> assertEquals(before[k] * 1.32f, c.attack, 0.01f) }
        assertEquals(900f - 2 * (Gear.ZWEIHAENDER.gold + Gear.KETTENHEMD.gold), g.gold, 0.01f)
        // Ablegen bringt die Stücke ins Lager zurück.
        g.dress(Body.MENSCH_RITTER, null, false)
        assertEquals(2, g.armory.count(Gear.ZWEIHAENDER)); assertTrue(g.creatures.all { it.arms == null })
    }

    @Test
    fun theWholeGameLoopEquipsUnits() {
        val g = game(); g.house(BuildingType.WAFFENSCHMIEDE); g.food = 500f
        g.dress(Body.MENSCH_RITTER, Gear.SCHARTENSCHWERT, false)
        for (k in 0 until 900) { g.update(0.1f, now + k * 100L); g.waveDelay = 60f; if (g.creatures.any { it.arms != null }) break }
        assertTrue(g.creatures.any { it.arms == Gear.SCHARTENSCHWERT })
    }

    @Test
    fun theSmithKeepsAReserveAndRefundsCancelledOrders() {
        val g = game(); g.house(BuildingType.WAFFENSCHMIEDE)
        g.dress(Body.MENSCH_RITTER, Gear.LANGSCHWERT, false); g.gold = Armory.RESERVE + Gear.LANGSCHWERT.gold - 1f
        repeat(20) { g.updateArmory(0.5f) }
        assertTrue(g.armory.queue.isEmpty())
        val had = g.gold; assertNull(g.forge(Gear.LANGSCHWERT)); assertTrue(g.cancelForge()); assertEquals(had, g.gold)
        assertFalse(g.cancelForge())
        assertNotNull(game().forge(Gear.LANGSCHWERT), "ohne Schmiede kein Schwert")
    }

    @Test
    fun workshopsFillTheStoreAndShotsUseIt() {
        val g = game(Body.MOOSSPAEHER); g.house(BuildingType.PFEILMACHEREI)
        g.armory.arrow = Ammo.GIFTPFEIL
        repeat(2000) { g.updateArmory(0.5f); g.basalt = 900f; g.gold = 900f }
        assertEquals(Armory.STORE, g.armory.ammo[Ammo.GIFTPFEIL.ordinal])
        val a = g.loadAmmo(g.creatures[0]); assertEquals(Ammo.GIFTPFEIL, a)
        assertEquals(Armory.STORE - 1, g.armory.ammo[Ammo.GIFTPFEIL.ordinal])
        val h = Hero(HeroType.PALADIN, 5f, 5f); a.afterHit(h); assertTrue(h.poison > 0f)
        assertNull(g.loadAmmo(true), "Pfeile passen in keine Schleuder")
        assertNull(g.loadAmmo(Creature(9, Body.ROTZAHN)), "Nahkämpfer schießen nicht")
        val w = Creature(10, Body.ORK_PLAENKLER).apply { spears = 0 }
        assertTrue(g.resupply(w)); assertEquals(Spears.of(w.body), w.spears)
    }

    @Test
    fun armouryIsSaved() {
        val g = game(); g.house(BuildingType.WAFFENSCHMIEDE)
        g.armory.stock[Gear.MORGENSTERN.ordinal] = 3; g.armory.ammo[Ammo.BRANDKUGEL.ordinal] = 17; g.armory.shot = Ammo.BRANDKUGEL; g.armory.auto = false
        g.dress(Body.MENSCH_RITTER, Gear.TOPFHELM, true); g.forge(Gear.RUNENSTAB); g.armory.progress = 4f
        g.creatures[0].arms = Gear.BRATPFANNE
        val l = SaveGame.load(SaveGame.save(g, now)).first
        assertEquals(3, l.armory.count(Gear.MORGENSTERN)); assertEquals(17, l.armory.ammo[Ammo.BRANDKUGEL.ordinal]); assertEquals(Ammo.BRANDKUGEL, l.armory.shot)
        assertFalse(l.armory.auto); assertEquals(Gear.TOPFHELM, l.armory.loadout(Body.MENSCH_RITTER).mail); assertEquals(listOf(Gear.RUNENSTAB), l.armory.queue.toList())
        assertEquals(4f, l.armory.progress); assertEquals(Gear.BRATPFANNE, l.creatures[0].arms)
    }
}
