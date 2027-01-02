package de.taymaerz.abyssal.core

import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.test.Test
import java.io.File

class BalancePointsTest {
    @Test fun rotzahnIsTheReference() {
        assertEquals(20f, BalancePoints.core(Body.ROTZAHN.stats), 0.01f)
        assertEquals(10f, BalancePoints.hatchFood(Body.ROTZAHN), 0.01f)
        assertEquals(15f, BalancePoints.hatchSeconds(Body.ROTZAHN), 0.01f)
    }

    @Test fun strongerStatsCostMore() {
        val s = Body.ROTZAHN.stats
        val base = BalancePoints.core(s)
        assertTrue(BalancePoints.core(s.copy(hp = 100f)) > base)
        assertTrue(BalancePoints.core(s.copy(attack = 12f)) > base)
        assertTrue(BalancePoints.core(s.copy(cooldown = 0.8f)) > base)
        assertTrue(BalancePoints.core(s.copy(speed = 1.5f)) > base)
        assertTrue(BalancePoints.core(s.copy(range = 3f)) > base)
        assertTrue(BalancePoints.core(s.copy(armor = ArmorClass.SCHWER)) > base)
    }

    @Test fun costsFollowThePoints() {
        val units = Body.entries.sortedBy { BalancePoints.of(it) }
        for (k in 1 until units.size) {
            val a = units[k - 1]; val b = units[k]
            assertTrue(BalancePoints.hatchFood(b) >= BalancePoints.hatchFood(a), "$b food")
            assertTrue(BalancePoints.hatchGold(b) >= BalancePoints.hatchGold(a), "$b gold")
            assertTrue(BalancePoints.hatchSeconds(b) >= BalancePoints.hatchSeconds(a), "$b time")
        }
    }

    @Test fun supportersAreWorthTheirHealing() {
        assertTrue(BalancePoints.of(Body.SCHLACKENHAND) > BalancePoints.core(Body.SCHLACKENHAND.stats) + 10f)
        assertEquals(BalancePoints.perHealedHp, HP_POINTS, 0.002f)
    }

    /** BALANCE=1 schreibt die Tabelle aller Einheiten nach build/balance-points.md. */
    @Test fun table() {
        if (System.getenv("BALANCE") == null) return
        val sb = StringBuilder("| Einheit | Fraktion | Stufe | Rolle | Kern | Fähigkeiten | BP | Nahrung | Gold | Brutzeit |\n|---|---|---|---|---|---|---|---|---|---|\n")
        for (b in Body.entries) {
            val ab = b.powers.joinToString(", ") { "${it.name} ${"%.1f".format(it.points(b.stats))}" }
            sb.append("| ${b.name} | ${b.faction} | ${b.tier} | ${b.stats.role} | ${"%.1f".format(BalancePoints.core(b.stats))} | $ab | ${"%.1f".format(BalancePoints.of(b))} | ${BalancePoints.hatchFood(b).toInt()} | ${BalancePoints.hatchGold(b).toInt()} | ${BalancePoints.hatchSeconds(b).toInt()} s |\n")
        }
        sb.append("\nFähigkeiten (auf Rotzahn):\n")
        for (a in Power.entries) sb.append("${a.name} ${"%.1f".format(a.points(Body.ROTZAHN.stats))}\n")
        for (a in Aspect.entries) sb.append("${a.name} ${"%.1f".format(BalancePoints.aspectPoints(a))}\n")
        for (t in Trait.entries) sb.append("${t.name} ${"%.1f".format(BalancePoints.traitPoints(t))}\n")
        for (a in BattalionAbility.entries) sb.append("${a.name} ${"%.1f".format(BalancePoints.battalionPoints(a))}\n")
        sb.append("\nSchaden: " + DamageType.entries.joinToString { "$it ${"%.3f".format(BalancePoints.damageFactor(it))}" })
        sb.append("\nRüstung: " + ArmorClass.entries.joinToString { "$it ${"%.3f".format(BalancePoints.armorFactor(it))}" })
        File("build/balance-points.md").writeText(sb.toString())
    }
}
