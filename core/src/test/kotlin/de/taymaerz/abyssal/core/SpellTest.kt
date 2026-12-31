package de.taymaerz.abyssal.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Zauberbuch, Beute zerstörter Herzsteine und dreifache Wellen. */
class SpellTest {
    private val now = 1_800_000_000_000L
    private fun game(f: Faction = Faction.BUND) = Game(91).also { g -> g.chooseFaction(f); g.cards.clear(); g.essence = 9999f; g.techs += Tech.NEBELKUNDE; g.techs += Tech.WURZELBUND }
    private fun Game.foe(x: Float = heartX + 0.5f, y: Float = heartY - 2.5f) = Hero(HeroType.KNAPPE, x, y).also { it.maxHp = 500f; it.hp = 500f; heroes += it }

    @Test
    fun everyPeopleHasThreeSpellsAndAllAreDistinct() {
        for (f in Faction.entries) assertEquals(listOf(1, 2, 3), Spell.of(f).map { it.circle }, f.name)
        assertEquals(12, Spell.of(null).size)
        for (en in listOf(false, true)) {
            Lang.english = en
            try {
                val twice = Spell.entries.groupBy { it.label }.filter { it.value.size > 1 }
                assertTrue(twice.isEmpty(), "doppelt: ${twice.keys}")
                for (s in Spell.entries) assertTrue(s.info.isNotBlank() && '§' !in s.info && '|' !in s.info + s.saying + s.label, s.name)
            } finally { Lang.english = false }
        }
    }

    @Test
    fun everySpellDoesWhatItSays() {
        for (s in Spell.entries) {
            val g = game(s.faction ?: Faction.BUND); g.waveActive = true
            val h = g.foe(); val c = g.creatures.first { !it.isHerald }
            c.x = h.x; c.y = h.y; c.hp = 1f; val gold = g.gold; val n = g.creatures.size
            assertNull(g.castSpell(h.x, h.y, s), s.name)
            for (p in s.parts) assertTrue(when (p.act) {
                SpellAct.HURT, SpellAct.EXECUTE -> h.hp < 500f; SpellAct.DRAIN -> h.hp < 500f && c.hp > 1f
                SpellAct.BURN -> h.burn > 0f; SpellAct.POISON -> h.poison > 0f; SpellAct.SLOW -> h.slow > 0f; SpellAct.STUN -> h.stun > 0f
                SpellAct.CONFUSE -> h.confused > 0f; SpellAct.BLIND -> h.blind > 0f; SpellAct.NOHEAL -> h.healBlock > 0f; SpellAct.HEX -> h.hexed > 0f; SpellAct.TIPSY -> h.mind.drunk > 0f
                SpellAct.HEAL -> c.hp > 1f; SpellAct.FRENZY -> c.frenzy > 0f; SpellAct.WARD -> c.ward > 0f; SpellAct.REPAIR -> true
                SpellAct.GOLD -> g.gold > gold; SpellAct.SUMMON -> g.creatures.size == n + 3
            }, "${s.name}: ${p.act}")
        }
    }

    @Test
    fun repairMendsAndExecuteSparesTheHealthy() {
        val g = game(); val i = g.building.indices.first { g.tiles[it] == Tile.FLOOR && g.building[it] < 0 }
        g.building[i] = BuildingType.TAVERNE.ordinal; g.structureHp[i] = 5f
        assertNull(g.castSpell(i % g.W + 0.5f, i / g.W + 0.5f, Spell.FLICKWERK)); assertTrue(g.structureHp[i] in 6f..g.structureMax(i))
        val u = game(Faction.GRAB); val weak = u.foe().also { it.hp = 150f }; val fit = u.foe()
        assertNull(u.castSpell(fit.x, fit.y, Spell.LETZTERATEM)); assertFalse(weak in u.heroes); assertTrue(fit in u.heroes)
    }

    @Test
    fun foreignSpellsComeOnlyWithTheHeartstone() {
        val g = game(); val s = Spell.of(Faction.DRACHEN)[2]
        assertNotNull(g.castSpell(5f, 5f, s)); g.techs.clear()
        g.shatterHeart(Faction.DRACHEN)
        assertNull(g.spellBlock(s), "Beute braucht keine Forschung"); assertNotNull(g.spellBlock(Spell.of(Faction.BUND)[2]))
        assertEquals(12 + 3 + 3, g.spellbook().size)
        g.shatterHeart(Faction.DRACHEN); assertEquals(18, g.spellbook().size); assertEquals(2, g.heartsBroken); assertEquals(3, g.waveFactor, "wird nicht noch einmal verdreifacht")
    }

    @Test
    fun defeatingACultTriplesTheWaves() {
        val calm = Game(7, soloNpcs = 2).also { it.chooseFaction(Faction.BUND) }; val g = Game(7, soloNpcs = 2).also { it.chooseFaction(Faction.BUND) }
        g.defeatNpc(g.npcs.first())
        assertTrue(g.npcs.first().faction in g.spellSpoils || g.npcs.first().faction == g.faction)
        val wave = g.waves[0]
        assertEquals(wave.count { it != HeroType.ALDRIC } * 3, g.swell(wave).count { it != HeroType.ALDRIC })
        assertEquals(1, g.swell(listOf(HeroType.ALDRIC)).size)
        calm.startWave(); g.startWave()
        assertTrue(g.waveQueue.size >= calm.waves[0].size * 3)
    }

    @Test
    fun masteryAndBar() {
        val g = game(); val s = Spell.FUNKENSTURM; val first = g.foe()
        assertNull(g.castSpell(first.x, first.y, s)); val one = 500f - first.hp
        repeat(4) { g.castSpell(-9f, -9f, s) }; assertEquals(2, g.spellLevel(s)); g.heroes.clear()
        val h = g.foe(); g.castSpell(h.x, h.y, s); assertEquals(one * 1.2f, 500f - h.hp, 0.5f)
        assertEquals(Spell.SLOTS, g.spellSlots().size); g.pinSpell(Spell.WELTENBRAND)
        assertEquals(Spell.WELTENBRAND, g.spellSlots()[0]); assertEquals(Spell.SLOTS, g.spellSlots().size)
    }

    @Test
    fun summonedFightersNeedAWaveAndLeaveWithIt() {
        val g = game(); val x = g.heartX + 0.5f; val y = g.heartY - 2.5f; val n = g.creatures.size
        assertNotNull(g.castSpell(x, y, Spell.GOBLINFLUT))
        g.waveActive = true; repeat(3) { assertNull(g.castSpell(x, y, Spell.GOBLINFLUT)) }; assertNotNull(g.castSpell(x, y, Spell.GOBLINFLUT))
        assertEquals(n + Spell.CALLED_MAX, g.creatures.size)
        // Gerufene gehören zur Schlacht: Sie kommen mit ihr aus dem Spielstand und zählen weiter mit.
        val l = SaveGame.load(SaveGame.save(g, now)).first; assertEquals(n + Spell.CALLED_MAX, l.creatures.size); assertNotNull(l.castSpell(x, y, Spell.GOBLINFLUT))
        assertEquals(g.creatures.map { it.id }.toSet(), l.creatures.map { it.id }.toSet()); l.finishWave(); assertEquals(n, l.creatures.size)
        assertEquals(n, SaveGame.load(withoutFight(SaveGame.save(g, now))!!).first.creatures.size)
        g.finishWave(); assertEquals(n, g.creatures.size)
    }

    @Test
    fun theBookIsSaved() {
        val g = game(); g.shatterHeart(Faction.BAYERN); g.pinSpell(Spell.WATSCHN); g.spellCasts[Spell.WATSCHN] = 7
        val l = SaveGame.load(SaveGame.save(g, now)).first
        assertEquals(setOf(Faction.BAYERN), l.spellSpoils.toSet()); assertEquals(Spell.WATSCHN, l.spellSlots()[0]); assertEquals(2, l.spellLevel(Spell.WATSCHN)); assertEquals(3, l.waveFactor)
    }


    /** Fester Zauberschaden war in späten Wellen wirkungslos: Drei Zauber je Welle brachten keinen einzigen Sieg mehr. */
    @Test
    fun damageGrowsWithWavesButDurationsDoNot() {
        fun shown(w: Int, s: Spell) = Game(5L).also { it.waveIndex = w }.spellInfo(s)
        assertTrue("35" in shown(0, Spell.FUNKENSTURM)); assertTrue("56" in shown(10, Spell.FUNKENSTURM), shown(10, Spell.FUNKENSTURM))
        assertEquals(shown(0, Spell.SCHATTENSCHLEIER), shown(10, Spell.SCHATTENSCHLEIER)); assertEquals(shown(0, Spell.GOBLINFLUT), shown(10, Spell.GOBLINFLUT))
    }
}
