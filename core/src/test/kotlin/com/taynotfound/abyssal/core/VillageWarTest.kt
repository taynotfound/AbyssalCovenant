package com.taynotfound.abyssal.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Krieg der Dörfer: 2 bis 12 Spieler, drei Einheiten je Dorf, Angriffe auf andere Dörfer. */
class VillageWarTest {

    private fun newWar(seed: Long = 7): VillageWar = VillageWar(seed).also { assertNull(it.start(12)) }

    private fun ownUnits(f: Faction): List<Body> = Body.entries.filter { it.roster && it.faction == f }

    /** Alle zwölf Dörfer wählen hintereinander ihre drei Einheiten. */
    private fun everyoneChooses(w: VillageWar) {
        repeat(VillageWar.MAX_PLAYERS) {
            assertTrue(w.waitingForUnits, "das nächste Dorf ist mit Wählen dran")
            assertNull(w.chooseUnits(ownUnits(w.current.faction).take(3)))
        }
    }

    @Test
    fun twelveVillagesWithTwelveDifferentFactions() {
        val w = newWar()
        assertEquals(12, w.villages.size)
        assertEquals(12, w.villages.map { it.faction }.toSet().size, "jede Fraktion nur einmal")
        assertEquals(VillageWar.START_GOLD, w.villages[0].gold)
        assertEquals(0, w.turn)
        assertEquals(1, w.round)
        assertTrue(!w.over)
        assertNotNull(VillageWar(1).start(13), "mehr als zwölf geht nicht")
        assertNotNull(VillageWar(1).start(1), "unter zwei geht nicht")
    }

    @Test
    fun exactlyThreeOwnUnits() {
        val w = newWar()
        val v = w.current
        val own = ownUnits(v.faction)
        assertNotNull(w.chooseUnits(own.take(2)), "zu wenige")
        assertNotNull(w.chooseUnits(listOf(own[0], own[0], own[1])), "nicht doppelt")
        assertNotNull(w.chooseUnits(own.take(3) + own[3]))
        val foreign = Body.entries.first { it.roster && it.faction != v.faction }
        assertNotNull(w.chooseUnits(listOf(own[0], own[1], foreign)), "nur die eigene Schar")

        assertNull(w.chooseUnits(own.take(3)))
        assertEquals(3, v.warriors.size)
        assertEquals(VillageWar.PICK, v.warriors.count { it.alive })
        assertTrue(!w.waitingForUnits || w.current !== v, "nach dem Wählen ist der Nächste dran")
    }

    @Test
    fun anAttackCostsBloodAndPassesTheTurn() {
        val w = newWar()
        everyoneChooses(w)
        val attacker = w.current
        val target = w.villages.first { it !== attacker }
        val walls = target.walls
        val raid = w.attack(target)
        assertNotNull(raid)
        assertEquals(attacker.name, raid.attacker)
        assertEquals(target.name, raid.defender)
        assertTrue(target.walls < walls || raid.defenderLosses > 0 || raid.attackerLosses > 0, "der Angriff wirkt")
        assertTrue(w.current !== attacker, "danach ist das nächste Dorf dran")
        assertEquals(1, attacker.raids)
    }

    @Test
    fun aFreshVillageSurvivesOneRaid() {
        val w = newWar(23)
        everyoneChooses(w)
        val attacker = w.current
        val target = w.villages.first { it !== attacker }
        val hpBefore = target.warriors.map { it.hp }
        val raid = w.attack(target)!!

        assertTrue(!target.fallen, "eine Razzia löscht kein volles Dorf aus")
        assertEquals(3, target.aliveWarriors.size, "alle drei Krieger stehen noch")
        assertEquals(0, raid.defenderLosses, "niemand fällt, der gesund in die Razzia ging")
        assertTrue(target.walls < VillageWar.MAX_WALLS, "die Palisade ist angeknackst")
        assertTrue(target.aliveWarriors.map { it.hp }.sum() < hpBefore.sum(), "der Angriff hat gewirkt")
        assertTrue(raid.attackerLosses <= VillageWar.RAID_MAX_KILLS, "auch der Angreifer blutet höchstens begrenzt")
        assertTrue(raid.attackerLosses + raid.defenderLosses <= 2 * VillageWar.RAID_MAX_KILLS)
    }

    @Test
    fun conquestTakesSeveralRaids() {
        val w = newWar(29)
        everyoneChooses(w)
        val target = w.villages[1]
        var raids = 0
        while (!target.fallen && raids < 30) {
            val actor = w.current
            if (actor === target || actor.aliveWarriors.isEmpty()) {
                w.muster() // das Ziel selbst (oder ein wehrloses Dorf) ist dran: es flickt nur
            } else {
                w.attack(target)
                raids++
            }
        }
        assertTrue(target.fallen, "irgendwann fällt das Dorf doch")
        assertTrue(raids >= 3, "ein volles Dorf braucht mehrere Razzien (Palisade + Krieger), war: $raids")
    }

    @Test
    fun aBrokenVillageIsConqueredAndLooted() {
        val w = newWar(11)
        everyoneChooses(w)
        val attacker = w.current
        val target = w.villages.first { it !== attacker }
        target.walls = 1f
        target.warriors.forEach { it.hp = 0f }
        val gold = target.gold
        val goldBefore = attacker.gold
        val raid = w.attack(target)!!
        assertTrue(raid.conquered, "ein wehrloses Dorf fällt")
        assertTrue(target.fallen)
        assertTrue(raid.loot in 0..gold)
        assertEquals(goldBefore + raid.loot, attacker.gold)


        // Gefallene Dörfer werden im Zug übersprungen.
        val before = w.current
        assertTrue(!before.fallen)
    }

    @Test
    fun musterAndRecruitCostGoldAndTheTurn() {
        val w = newWar(13)
        everyoneChooses(w)
        val v = w.current
        v.warriors[0].hp = 5f
        v.walls = 20f
        v.gold = VillageWar.START_GOLD
        val walls = v.walls
        val hp = v.warriors[0].hp
        assertNull(w.muster())
        assertEquals(walls + VillageWar.WALL_REPAIR, v.walls, 0.01f)
        assertTrue(v.warriors[0].hp > hp)
        assertEquals(VillageWar.START_GOLD - VillageWar.MUSTER_COST, v.gold)
        assertTrue(w.current !== v)

        // Zurückholen: erst muss jemand gefallen sein, dann kostet es Gold.
        val back = w.current
        back.warriors[0].hp = 0f
        back.gold = VillageWar.RECRUIT_COST
        assertEquals(0f, back.warriors[0].hp, 0.01f)
        assertNull(w.recruit())
        assertEquals(back.warriors[0].maxHp * VillageWar.RECRUIT_HP, back.warriors[0].hp, 0.01f)
        assertEquals(0, back.gold)
    }

    @Test
    fun theLastVillageStandingWins() {
        val w = newWar(17)
        everyoneChooses(w)
        val survivor = w.villages[2]
        w.villages.filter { it !== survivor }.forEach { v ->
            v.walls = 0f
            v.warriors.forEach { it.hp = 0f }
        }
        assertTrue(w.over)
        assertEquals(survivor, w.winner)
        assertNull(w.attack(w.villages[0]), "nach dem Ende wird nicht mehr gekämpft")
        assertNotNull(w.muster(), "nach dem Ende wird nicht mehr gemustert")
        assertEquals(survivor, w.standings().first())
    }

    @Test
    fun roundsAdvanceAfterEveryFullCircle() {
        val w = newWar(19)
        everyoneChooses(w)
        val start = w.round
        repeat(11) { w.attack(w.villages.first { it !== w.current && !it.fallen }) ?: w.muster() }
        assertEquals(start, w.round, "elf Züge sind noch keine volle Runde")
        repeat(12) {
            val target = w.villages.firstOrNull { it !== w.current && !it.fallen }
            if (target != null) w.attack(target)
        }
        assertTrue(w.round > start || w.over, "nach einem Umlauf beginnt die nächste Runde")
    }
}
