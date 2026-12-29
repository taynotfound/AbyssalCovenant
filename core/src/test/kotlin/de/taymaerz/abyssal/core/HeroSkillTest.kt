package de.taymaerz.abyssal.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Der Hauptheld: gesteuert oder selbstständig, Fähigkeiten, Schnellleiste, und sein Tod beendet die Partie. */
class HeroSkillTest {
    private fun game(): Game = Game(3L).also { it.chooseFaction(Faction.entries[0]); if (it.champion == null) it.spawnChampion() }
    private fun Game.foe(dx: Float, dy: Float = 0f): Hero = champion!!.let { c -> Hero(HeroType.SCHILDRITTER, c.x + dx, c.y + dy).also { heroes += it } }

    @Test
    fun hisDeathEndsTheGame() {
        val g = game()
        val c = g.champion!!
        g.damageCreature(c, 99999f, DamageType.DUNKEL, null)
        if (c.hp > 0f) g.damageCreature(c, 99999f, DamageType.DUNKEL, null)
        assertTrue(g.gameOver)
    }

    @Test
    fun ironWillAndFerrymanSaveHimOnce() {
        val g = game()
        val c = g.champion!!
        g.herald.granted += HeraldAbility.FAEHRMANN
        g.damageCreature(c, 99999f, DamageType.DUNKEL, null)
        assertFalse(g.gameOver)
        assertEquals(c.maxHp, c.hp)
        g.damageCreature(c, 99999f, DamageType.DUNKEL, null)
        assertTrue(g.gameOver)
    }

    @Test
    fun controlledHeroGoesWhereToldAndAttacksWhatHeIsTold() {
        val g = game()
        val c = g.champion!!
        g.setHeroAuto(false)
        val from = g.idx(c.x.toInt(), c.y.toInt())
        val goal = g.tiles.indices.first { g.walkable(it) && g.bfsPath(from, it).size in 4..7 }
        assertNull(g.commandHero(goal % g.W + 0.5f, goal / g.W + 0.5f))
        repeat(120) { g.update(0.1f, 0L) }
        assertEquals(goal, g.idx(c.x.toInt(), c.y.toInt()))
        // Ohne Befehl läuft er einem fernen Feind nicht nach.
        val here = g.idx(c.x.toInt(), c.y.toInt())
        val spot = g.tiles.indices.first { g.walkable(it) && g.bfsPath(here, it).size in 8..12 }
        val h = Hero(HeroType.SCHILDRITTER, spot % g.W + 0.5f, spot / g.W + 0.5f)
        h.stun = 999f; g.heroes += h
        val x = c.x; val y = c.y
        repeat(10) { g.update(0.1f, 0L) }
        assertEquals(x, c.x); assertEquals(y, c.y)
        assertNull(g.commandHero(h.x, h.y))
        assertEquals(h, g.herald.orderTarget)
        val hp = h.hp
        repeat(400) { g.update(0.1f, 0L); h.stun = 999f }
        assertTrue(h.hp < hp || h !in g.heroes, "er greift das befohlene Ziel an")
    }

    @Test
    fun skillsCostPowerRechargeAndNeedTheirLevel() {
        val g = game()
        val h = g.herald
        assertNotNull(g.useHeroSkill(HeroSkill.SPALTHIEB), "kein Feind da")
        assertEquals(100f, h.power)
        val foe = g.foe(1f)
        val hp = foe.hp
        assertNull(g.useHeroSkill(HeroSkill.SPALTHIEB))
        assertTrue(foe.hp < hp)
        assertEquals(80f, h.power)
        assertNotNull(g.useHeroSkill(HeroSkill.SPALTHIEB), "lädt noch")
        assertNotNull(g.useHeroSkill(HeroSkill.HEERBANN), "Stufe fehlt")
        h.level = Herald.MAX_LEVEL
        for (s in HeroSkill.entries) {
            h.power = 500f; h.skillCd.fill(0f); g.waveActive = true
            if (g.heroes.isEmpty()) repeat(3) { g.foe(1f) }
            assertNull(g.useHeroSkill(s), s.name)
            assertEquals(s.cooldown, h.skillCd[s.ordinal])
        }
    }

    @Test
    fun onHisOwnHeUsesSkillsAndRetreats() {
        val g = game()
        val c = g.champion!!
        repeat(3) { g.foe(1f + it * 0.2f).also { h -> h.maxHp = 5000f; h.hp = 5000f; h.stun = 99f } }
        repeat(30) { g.update(0.1f, 0L) }
        assertTrue(g.herald.skillUses > 0)
        c.hp = c.maxHp * 0.05f
        g.update(0.1f, 0L)
        assertTrue(g.herald.fleeing)
    }

    @Test
    fun slotsSwapAndSurviveSaving() {
        val g = game()
        val h = g.herald
        assertNull(h.setSlot(0, HeroSkill.KRIEGSRUF))
        assertEquals(listOf(HeroSkill.KRIEGSRUF, HeroSkill.SPALTHIEB), h.slots.take(2))
        assertNotNull(h.setSlot(0, HeroSkill.HEERBANN))
        g.setHeroAuto(false)
        val l = SaveGame.load(SaveGame.save(g, 0L)).first
        assertEquals(h.slots.toList(), l.herald.slots.toList())
        assertFalse(l.herald.auto)
    }
}
