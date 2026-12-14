package de.taymaerz.abyssal.core

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Bewohner der Biome und Tiere als Ereignisse. */
class DwellerTest {
    private val now = 1_800_000_000_000L

    private fun run(g: Game, seconds: Float) {
        var t = 0f
        while (t < seconds) { g.update(0.1f, now); t += 0.1f }
    }

    @Test
    fun everySpecialBiomeHasTwentyDwellersOfEveryNature() {
        val special = Biome.entries.filter { it != Biome.FELS }
        assertEquals(8, special.size)
        for (b in special) {
            val l = Dwellers.of(b)
            assertEquals(20, l.size, b.name)
            for (n in Nature.entries) assertTrue(l.any { it.nature == n }, "${b.name} hat ${n.name}")
        }
        assertEquals(160, Dwellers.all.size)
        assertEquals(160, Dwellers.all.map { it.key }.toSet().size, "Namen sind eindeutig")
        assertTrue(Dwellers.of(Biome.FELS).isEmpty())
    }

    @Test
    fun diggingIntoABiomeSometimesBringsADweller() {
        val g = Game(110)
        val t = (0 until g.W * g.H).first { g.biomeAt(it) == Biome.MOOS }
        val r = Random(1)
        repeat(400) { g.dwellerOnDig(t, r) }
        assertTrue(g.wilds.isNotEmpty())
        assertTrue(g.wilds.size <= Dwellers.MAX_ALIVE)
        assertTrue(g.wilds.all { it.kind.biome == Biome.MOOS })
        assertTrue(g.dwellersMet.isNotEmpty())
    }

    @Test
    fun tameStudyAndForage() {
        val g = Game(111)
        val x = g.heartX + 0.5f; val y = g.heartY - 2.5f
        val forager = g.spawnWild(Dwellers.all.first { it.nature == Nature.SAMMLER && it.yield == Yield.GOLD }, x, y)
        val tame = g.spawnWild(Dwellers.all.first { it.nature == Nature.ZAHM && it.yield == Yield.GOLD }, x, y)
        val shy = g.spawnWild(Dwellers.all.first { it.nature == Nature.SCHEU && it.yield == Yield.RESEARCH }, x, y)
        g.food = 100f
        assertNull(g.tameWild(tame))
        assertNotNull(g.tameWild(forager), "Nutzwesen lassen sich nicht zähmen")
        val r0 = g.research
        assertNull(g.studyWild(shy))
        assertEquals(r0 + shy.kind.amount, g.research, 0.01f)
        assertTrue(shy !in g.wilds)
        g.gold = 0f
        g.dwellersNewDay()
        assertTrue(g.gold >= forager.kind.amount + tame.kind.amount * 2 - 0.01f)
    }

    @Test
    fun creaturesHuntHostileDwellers() {
        val g = Game(112)
        g.chooseFaction(Faction.BUND)
        val c = g.spawnCreature(Body.ROTZAHN)
        val foe = g.spawnWild(Dwellers.all.first { it.nature == Nature.FEIND && it.yield == Yield.GOLD }, c.x + 0.6f, c.y)
        val gold = g.gold
        run(g, 60f)
        assertTrue(!foe.alive, "die Kreatur erlegt den Bewohner")
        assertTrue(g.gold >= gold + foe.kind.amount - 0.01f)
    }

    @Test
    fun thirtyAnimalsArriveAsEvents() {
        assertEquals(30, Animal.entries.size)
        val g = Game(113)
        g.day = 5
        val a = Animal.entries.first { it.biome == null }
        val ev = assertNotNull(Events.byKey(a.key))
        assertTrue(ev.canFire(g))
        val ch = ev.build(g)
        assertEquals(3, ch.options.size)
        g.food = 100f; g.essence = 100f
        g.pendingEvent = a.key
        val before = g.mods
        assertNull(g.choose(0))
        assertTrue(a in g.pets)
        assertTrue(g.mods != before, "der Gefährte wirkt")
        val (l, _) = SaveGame.load(SaveGame.save(g, now))
        assertTrue(a in l.pets)
    }

    @Test
    fun dwellersAreSaved() {
        val g = Game(114)
        val w = g.spawnWild(Dwellers.all.first { it.nature == Nature.ZAHM }, g.heartX + 0.5f, g.heartY - 2.5f)
        g.food = 100f; g.tameWild(w)
        val (l, _) = SaveGame.load(SaveGame.save(g, now))
        assertEquals(1, l.wilds.size)
        assertTrue(l.wilds[0].tame)
        assertEquals(w.kind.key, l.wilds[0].kind.key)
    }
}
