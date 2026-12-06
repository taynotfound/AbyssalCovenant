package com.taynotfound.abyssal.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Sagenhafte Wesen: Am Altar wird eine verschmolzene Einheit geopfert, dafür erwacht ein uraltes Wesen. */
class LegendTest {

    private fun withAltar(seed: Long): Game {
        val g = Game(seed)
        g.chooseFaction(Faction.BUND)
        // Ein Altar aus neun Feldern (MIN_ROOM_TILES) steht bereit.
        for (y in 19..21) for (x in 10..12) g.room[g.idx(x, y)] = RoomType.ALTAR.ordinal
        g.essence = 400f
        g.gold = 2_000f
        return g
    }

    /** Ein Opfer ohne Altar: nur der zweite Körper ist gesetzt. */
    private fun offering(g: Game, body: Body = Body.ROTZAHN): Creature {
        val c = g.spawnCreature(body)
        c.hybrid = Body.MOOSSPAEHER
        return c
    }

    /** Eine geopferte Einheit, die wirklich verschmolzen ist. */
    private fun fusion(g: Game): Creature {
        val a = g.creatures[0]
        val b = g.spawnCreature(Body.MOOSSPAEHER)
        assertNull(g.combineUnits(a, b))
        return a
    }

    @Test
    fun theRiteNeedsAnAltarAnAscendedHeraldAndAnOffering() {
        val plain = Game(600)
        plain.chooseFaction(Faction.BUND)
        assertNotNull(plain.bindLegend(Legend.EINHORN, offering(plain)), "ohne Altar erwacht nichts")

        val g = withAltar(601)
        assertNotNull(g.bindLegend(Legend.EINHORN, offering(g)), "der Vorbote ist noch zu klein")
        assertEquals(1, g.herald.level)

        g.herald.addXp(200_000f)
        assertTrue(g.herald.level >= Legend.EINHORN.heraldLevel, "der Vorbote steigt auf")
        assertEquals(0, g.legendEvents)
        assertNotNull(g.bindLegend(Legend.EINHORN, g.spawnCreature(Body.ROTZAHN)), "nur ein verschmolzenes Opfer zählt")
        assertNull(g.bindLegend(Legend.EINHORN, offering(g)))
    }

    @Test
    fun theOfferingBecomesALegendaryBeing() {
        val g = withAltar(602)
        g.herald.addXp(200_000f)
        val offering = fusion(g)
        val before = g.creatures.size
        val x = offering.x; val y = offering.y
        assertNull(g.bindLegend(Legend.LEVIATHAN, offering))

        val leviathan = g.creatures.firstOrNull { it.body == Body.LEG_LEVIATHAN }
        assertNotNull(leviathan, "der Leviathan steht in der Halle")
        assertEquals(before, g.creatures.size, "das Opfer verschwindet, das Wesen kommt")
        assertEquals(x, leviathan.x, 0.01f)
        assertEquals(y, leviathan.y, 0.01f)
        assertEquals(leviathan.maxHp, leviathan.hp, 0.01f)
        assertEquals(400f - Legend.LEVIATHAN.essence - 25f, g.essence, 0.01f)
        assertEquals(1, g.legendEvents)
        assertNotNull(g.bindLegend(Legend.LEVIATHAN, fusion(g)), "jedes Wesen weilt nur einmal hier")
    }

    @Test
    fun thePhoenixRisesOnceFromItsAshes() {
        val g = withAltar(603)
        val phoenix = g.spawnCreature(Body.LEG_PHOENIX)
        g.damageCreature(phoenix, 999_999f, DamageType.HIEB, null)
        assertTrue(phoenix.hp > 0f, "der Phönix steht wieder auf")
        assertEquals(CreatureState.AKTIV, phoenix.state)
        assertEquals(phoenix.maxHp * 0.6f, phoenix.hp, 0.5f)

        g.damageCreature(phoenix, 999_999f, DamageType.HIEB, null)
        assertEquals(CreatureState.VERWUNDET, phoenix.state, "ein zweiter Fall bleibt endgültig")
    }

    @Test
    fun theUnicornHealsAndTheGenieGivesEssence() {
        val g = withAltar(604)
        val unicorn = g.spawnCreature(Body.LEG_EINHORN)
        val hurt = g.spawnCreature(Body.ROTZAHN)
        hurt.x = unicorn.x + 1f; hurt.y = unicorn.y
        hurt.hp = hurt.maxHp * 0.3f
        val before = hurt.hp
        g.legendaryPassives(1f)
        assertTrue(hurt.hp > before, "das Einhorn schließt die Wunden in seiner Nähe")

        val far = g.spawnCreature(Body.ROTZAHN)
        far.x = unicorn.x + 12f; far.y = unicorn.y
        far.hp = far.maxHp * 0.3f
        val farHp = far.hp
        g.legendaryPassives(1f)
        assertEquals(farHp, far.hp, 0.01f, "zu weit weg bleibt ungeheilt")

        g.spawnCreature(Body.LEG_DSCHINN)
        g.essence = 100f // unter dem Lagerdeckel, sonst kann nichts dazukommen
        val essence = g.essence
        g.legendaryPassives(1f)
        assertTrue(g.essence > essence, "der Dschinn schenkt Essenz")
    }
}
