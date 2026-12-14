package de.taymaerz.abyssal.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Der Vorbote: Stufen, Fähigkeiten, Gefolge und der Spielstand. */
class HeraldTest {
    private val now = 1_800_000_000_000L

    private fun run(g: Game, seconds: Float) {
        var t = 0f
        while (t < seconds) { g.update(0.1f, now); t += 0.1f }
    }

    @Test
    fun levelsBringPointsAndDisciplinesUnlockAbilities() {
        val h = Herald()
        assertEquals(1, h.level)
        assertEquals(0, h.freePoints)
        assertTrue(h.abilities.isEmpty(), "der klassische Vorbote beginnt ohne Fähigkeit")
        assertEquals(0, h.addXp(40f), "unter der Schwelle bleibt die Stufe")
        assertEquals(1, h.addXp(15f))
        assertEquals(2, h.level)
        assertEquals(Herald.POINTS_PER_LEVEL, h.freePoints)
        assertEquals(null, h.assign(Discipline.KRAFT))
        assertEquals(listOf(HeraldAbility.WUCHT), h.abilities, "Körperliche Stärke 4 schaltet Wucht frei")
        // Über die höchste Stufe hinaus wächst nichts mehr
        h.addXp(100_000f)
        assertEquals(Herald.MAX_LEVEL, h.level)
        assertEquals((Herald.MAX_LEVEL - 1) * Herald.POINTS_PER_LEVEL - 1, h.freePoints)
        assertEquals(1f, h.progress, 0.001f)
    }

    @Test
    fun everyLevelMakesTheHeraldStronger() {
        val g = Game(60)
        val c = assertNotNull(g.champion)
        val hp1 = c.maxHp
        val dmg1 = c.attack
        g.herald.level = 6
        g.applyChampionStats()
        assertTrue(c.maxHp > hp1 * 1.4f)
        assertTrue(c.attack > dmg1 * 1.35f)
        // Vitalität und Stärke heben Leben und Schaden weiter
        g.herald.freePoints = 2
        g.assignDiscipline(Discipline.VITALITAET)
        g.assignDiscipline(Discipline.KRAFT)
        assertTrue(g.herald.has(HeraldAbility.HORNHAUT))
        assertTrue(g.herald.has(HeraldAbility.WUCHT))
        assertTrue(c.maxHp > hp1 * 1.8f)
    }

    @Test
    fun theWarbandGrowsUntilItIsFull() {
        val g = Game(61)
        g.chooseFaction(Faction.BUND)
        assertEquals(0, g.warbandSize())
        run(g, Herald.SPAWN_SECONDS + 2f)
        assertEquals(1, g.warbandSize(), "nach der ersten Zeitspanne kommt eine Einheit")
        assertEquals(Faction.BUND, g.creatures.first { it.herald }.body.faction)
        run(g, Herald.SPAWN_SECONDS * 4f)
        assertEquals(g.herald.warbandCap, g.warbandSize(), "mehr als das Gefolge fasst kommen nicht")
    }

    @Test
    fun aFallenHeraldComesBackWithoutLosingALevel() {
        val g = Game(62)
        val c = assertNotNull(g.champion)
        g.herald.level = 4
        c.state = CreatureState.VERWUNDET
        c.timer = 1f
        run(g, 3f)
        assertEquals(CreatureState.AKTIV, c.state)
        assertEquals(4, g.herald.level)
        assertEquals(c.maxHp, c.hp, 0.01f)
    }

    @Test
    fun theChampionDoesNotBlockHatchingOrExpeditions() {
        val g = Game(63)
        assertTrue(g.champion!!.isHerald)
        // Er zählt nicht als Brutplatz-Kreatur
        assertEquals(2, g.creatures.count { !it.isHerald })
        // Er taucht nicht in der Schar der Fraktion auf
        assertTrue(g.roster().none { it == Body.VORBOTE })
    }

    @Test
    fun saveKeepsLevelAndWarband() {
        val g = Game(64)
        g.chooseFaction(Faction.ASCHE)
        g.herald.level = 5
        g.herald.xp = 330f
        run(g, Herald.SPAWN_SECONDS + 2f)
        g.applyChampionStats()
        val (l, _) = SaveGame.load(SaveGame.save(g, now))
        assertEquals(5, l.herald.level)
        assertEquals(330f, l.herald.xp, 0.01f)
        assertEquals(1, l.warbandSize())
        assertNotNull(l.champion)
        assertEquals(g.champion!!.maxHp, l.champion!!.maxHp, 0.01f)
    }
}
