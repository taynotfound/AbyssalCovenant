package de.taymaerz.abyssal.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Heldenbogen: Disziplinen, Fähigkeiten, Eigenschaften, Training und die Heldenschmiede. */
class HeroTest {
    private val now = 1_800_000_000_000L

    private fun run(g: Game, seconds: Float) {
        var t = 0f
        while (t < seconds) { g.update(0.1f, now); t += 0.1f }
    }

    @Test
    fun everyPresetFollowsTheForgeRules() {
        assertEquals(8, HeroDesign.PRESETS.size)
        for (d in HeroDesign.PRESETS) {
            assertNull(d.problem(), "${d.name}: ${d.problem()}")
            assertEquals(HeroDesign.BUDGET, d.spent, "${d.name} gibt genau das Budget aus")
            assertNotNull(d.gift)
            assertTrue(d.lore.isNotBlank())
        }
        assertNull(HeroDesign.classic().problem())
        assertEquals(HeroDesign.BUDGET, HeroDesign.classic().spent)
        // Jede Herkunft verteilt 9 Punkte, jeder Wesenszug gibt +2 und nimmt −1
        for (o in Origin.entries) assertEquals(9, o.start.sumOf { it.second }, o.name)
        for (t in HeroTrait.entries.filter { it.born }) assertEquals(1, t.shifts.sumOf { it.second }, t.name)
        assertEquals(Discipline.entries.size, HeroTrait.entries.count { it.born }, "ein Wesenszug je Disziplin")
    }

    @Test
    fun theForgeRejectsCheats() {
        val ok = HeroDesign("x", "Test", "", Origin.KRIEGSHERR, Body.NORD_BERSERKER, mapOf(Discipline.KRAFT to 3))
        assertNull(ok.problem())
        assertNotNull(ok.copy(extra = mapOf(Discipline.KRAFT to 4)).problem(), "höchstens 3 Zusatzpunkte je Disziplin")
        assertNotNull(ok.copy(extra = mapOf(Discipline.KRAFT to 3, Discipline.MENTAL to 3, Discipline.KUNST to 3)).problem(), "über dem Budget")
        assertNotNull(ok.copy(traits = setOf(HeroTrait.VETERAN)).problem(), "erworbene Eigenschaften sind nicht wählbar")
        assertNotNull(ok.copy(gift = HeraldAbility.FAEHRMANN).problem(), "Taten lassen sich nicht schenken")
        assertNotNull(ok.copy(name = " ").problem())
        assertNotNull(ok.copy(look = Body.ROTZAHN).problem())
    }

    @Test
    fun designsSurviveJson() {
        val all = HeroDesign.PRESETS
        val back = HeroDesign.listFromJson(HeroDesign.listToJson(all))
        assertEquals(all.map { it.copy(preset = false) }, back)
        assertTrue(HeroDesign.listFromJson("kaputt").isEmpty())
    }

    @Test
    fun aPresetHeroTakesOverTheHerald() {
        val g = Game(70)
        val nyx = HeroDesign.PRESETS.first { it.id == "preset-nyx" }
        g.adoptHero(nyx)
        assertEquals("Nyx", g.herald.name)
        assertEquals(Body.JAPAN_KITSUNE, g.herald.look)
        assertTrue(g.herald.has(HeraldAbility.WIRBEL), "die Gabe")
        // Flink +2 Geschick, Adlerauge +2 Wahrnehmung und −1 Bildung
        assertEquals(3 + 1 + 2, g.herald.eff(Discipline.GESCHICK))
        assertEquals(3 + 2, g.herald.eff(Discipline.WAHRNEHMUNG))
        assertTrue(g.herald.cooldownMult < 0.85f)
        assertEquals(g.champion!!.maxHp, g.champion!!.hp, 0.01f)
    }

    @Test
    fun disciplinesFeedTheWholeCave() {
        val a = Game(71)
        val b = Game(71)
        b.adoptHero(HeroDesign.PRESETS.first { it.id == "preset-ysolde" })
        assertTrue(b.researchRate() > a.researchRate() * 1.2f, "Gelehrte forschen schneller")
        val k = Game(71)
        k.adoptHero(HeroDesign.PRESETS.first { it.id == "preset-kesk" })
        assertTrue(k.haggled(100f) < 80f, "Kesk feilscht")
        assertTrue(k.herald.popularity > a.herald.popularity)
        val gr = Game(71)
        gr.adoptHero(HeroDesign.PRESETS.first { it.id == "preset-grumbart" })
        assertTrue(gr.herald.buildMult < 0.8f)
    }

    @Test
    fun trainingCostsGoldAndTimeAndRaisesADiscipline() {
        val g = Game(72)
        g.gold = 500f
        val before = g.herald.base(Discipline.INTELLIGENZ)
        val cost = g.herald.trainCost(Discipline.INTELLIGENZ)
        assertNull(g.trainDiscipline(Discipline.INTELLIGENZ))
        assertEquals(500f - cost, g.gold, 0.01f)
        assertNotNull(g.trainDiscipline(Discipline.KRAFT), "nur ein Training zur Zeit")
        run(g, g.herald.trainSeconds + 1f)
        assertEquals(before + 1, g.herald.base(Discipline.INTELLIGENZ))
        assertNull(g.herald.training)
    }

    @Test
    fun traitsGrowOutOfTheGame() {
        val g = Game(73)
        val h = g.herald
        assertTrue(h.traits.isEmpty())
        h.falls = 5
        g.checkHeroGrowth()
        assertTrue(HeroTrait.NARBEN in h.traits)
        assertEquals(3 + 2, h.eff(Discipline.VITALITAET))
        h.kills = 40
        g.checkHeroGrowth()
        assertTrue(h.has(HeraldAbility.HELDENTOETER), "eine Tat aus dem Spielverlauf")
        // Fünf hingebungsvolle Morgen machen ihn beliebt
        repeat(5) { g.devotion = 90f; g.heroNewDay() }
        assertTrue(HeroTrait.GELIEBT in h.traits)
    }

    @Test
    fun theHeroSheetIsSaved() {
        val g = Game(74)
        g.adoptHero(HeroDesign.PRESETS.first { it.id == "preset-morgrah" })
        g.herald.freePoints = 3
        g.herald.falls = 6
        g.checkHeroGrowth()
        g.gold = 300f
        g.trainDiscipline(Discipline.MENTAL)
        val (l, _) = SaveGame.load(SaveGame.save(g, now))
        val h = l.herald
        assertEquals("Morgrah", h.name)
        assertEquals(Body.DAEMON_QUALPRIESTER, h.look)
        assertEquals(3, h.freePoints)
        assertEquals(Discipline.MENTAL, h.training)
        assertTrue(HeroTrait.NARBEN in h.traits)
        assertTrue(h.has(HeraldAbility.SCHRECKEN))
        assertEquals(g.herald.base.toList(), h.base.toList())
        assertEquals(g.champion!!.maxHp, l.champion!!.maxHp, 0.01f)
    }
}
