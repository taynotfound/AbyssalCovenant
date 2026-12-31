package de.taymaerz.abyssal.core

import java.util.concurrent.Callable
import java.util.concurrent.Executors
import kotlin.test.Test
import kotlin.test.assertTrue

/** Misst, wie weit jedes Volk mit gleich vielen Einheiten kommt: `BALANCE=1 ./gradlew :core:test --rerun --tests '*FactionBalanceTest' -i`. */
class FactionBalanceTest {
    class Run(val waves: Int, val won: Boolean, val heart: Float, val lost: Int, val escaped: Int, val settled: Int, val heraldFell: Boolean, val time: Float)

    private val first = (System.getenv("BALANCE_UNITS") ?: "2").toInt()

    private fun play(f: Faction, seed: Long): Run {
        val g = Game(seed); g.difficulty = Difficulty.valueOf(System.getenv("BALANCE_LEVEL") ?: "SCHWER"); g.length = GameLength.valueOf(System.getenv("BALANCE_LENGTH") ?: "MITTEL"); g.chooseFaction(f); g.creatures.removeAll { !it.isHerald }
        g.holdLine = System.getenv("BALANCE_HOLD") != null
        val line = rosterOf(f).filter { it.stats.role != Role.BELAGERER }
        var next = seed.toInt(); var fought = 0f; val seen = HashSet<Grudge>(); var lost = 0; var ranks = 0
        while (!g.gameOver && !g.victory && g.waveIndex < g.waveCount) {
            repeat(if (g.waveIndex == 0) first else g.waveIndex % 2) { g.spawnCreature(line[next++ % line.size]).also { c -> c.x = g.heartX + 0.5f + (next % 5) - 2; c.y = g.heartY - 2.5f } }
            for (c in g.creatures) { c.hp = c.maxHp; c.state = CreatureState.AKTIV; c.timer = 0f }
            // Zeit zwischen den Wellen: Alle gehen heim, sonst stünden sie noch am Tor.
            repeat(400) { g.food = 200f; g.gold = g.gold.coerceAtMost(200f); g.update(0.1f, 0L) }
            g.food = 200f; if (!g.waveActive) g.startWave()
            var t = 0f
            while (g.waveActive && !g.gameOver && t < 400f) { g.food = 200f; g.gold = g.gold.coerceAtMost(200f); g.update(0.1f, 0L); t += 0.1f }
            seen += g.grudges; lost += g.creatures.count { it.state == CreatureState.VERWUNDET }; fought += t
            if (g.waveActive) break
            ranks = maxOf(ranks, g.grudges.maxOfOrNull { it.rank } ?: 0)
        }
        if (g.waveIndex < g.waveCount) println("VERLOREN ${f.name} Startwert $seed Welle ${g.waveIndex + 1}: Ende=${g.gameOver} Herz ${g.heartHp.toInt()} Held ${g.champion?.hp?.toInt()} Einheiten ${g.creatures.size} (kampffähig ${g.creatures.count { it.state != CreatureState.VERWUNDET }}) Gegner ${g.heroes.joinToString { "${it.type}${if (it.grudge != null) "!" else ""} ${it.hp.toInt()} @${it.x.toInt()},${it.y.toInt()}" }}")
        return Run(g.waveIndex, g.waveIndex >= g.waveCount, g.heartHp / g.heartMax, lost, seen.size, g.grudgesSettled, g.champion?.let { it.hp <= 0f } ?: true, fought)
    }

    @Test
    fun strengthPerFaction() {
        if (System.getenv("BALANCE") == null) return
        val seeds = (System.getenv("BALANCE_SEEDS") ?: "10").toInt(); val pool = Executors.newFixedThreadPool(Runtime.getRuntime().availableProcessors().coerceIn(1, 4))
        val all = Faction.entries.associateWith { f -> (1L..seeds).map { s -> pool.submit(Callable { play(f, s) }) } }.mapValues { (_, l) -> l.map { it.get() } }
        pool.shutdown()
        for ((f, l) in all.entries.sortedBy { e -> e.value.map { it.waves }.average() }) println("VOLK %-14s Wellen %.1f  Siege %3d%%  Held gefallen %3d%%  Herz %.2f  Verwundete %.1f  Zeit %.0f  entkommen %.1f beglichen %.1f".format(f.name, l.map { it.waves }.average(),
            l.count { it.won } * 100 / l.size, l.count { it.heraldFell } * 100 / l.size, l.map { it.heart }.average(), l.map { it.lost }.average(), l.map { it.time }.average(), l.map { it.escaped }.average(), l.map { it.settled }.average()))
    }

    /** Kein Volk darf im Schnitt seiner Kämpfer weit hinter der gemeinsamen Schablone liegen (so war der Bund früher). */
    @Test
    fun noFactionFallsFarBehind() {
        fun power(s: UnitStats) = kotlin.math.sqrt(s.hp * s.attack / s.cooldown)
        val share = Faction.entries.associateWith { f -> rosterOf(f).filter { it.stats.role == Role.FRONT || it.stats.role == Role.FERN }.map { power(it.stats) / power(factionStats(it.stats.role, it.tier, it.stats.damageType)) }.average() }
        println("STÄRKE " + share.entries.sortedBy { it.value }.joinToString { "${it.key} ${"%.2f".format(it.value)}" })
        for ((f, v) in share) assertTrue(v > 0.88, "$f hat nur ${"%.2f".format(v)} der üblichen Kampfkraft")
    }
}
