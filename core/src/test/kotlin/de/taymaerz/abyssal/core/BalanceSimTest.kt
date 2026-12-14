package de.taymaerz.abyssal.core
import kotlin.test.Test

/**
 * Balance-Messung (kein harter Test): eine typische Basis über mehrere Tage, Essenz, Entwurfskosten, Raubzüge und
 * Bataillone im Kampf. Läuft nur mit `BALANCE=1 ./gradlew :core:test --tests '*BalanceSimTest*'`, weil es dauert.
 */
class BalanceSimTest {
    private val on = System.getenv("BALANCE") != null
    private fun base(g: Game): List<String> {
        val errs = mutableListOf<String>()
        g.biome.fill(0)
        fun floor(x0: Int, x1: Int, y0: Int, y1: Int) { for (y in y0..y1) for (x in x0..x1) { val i = g.idx(x, y); if (g.tiles[i] != Tile.WASSER && g.tiles[i] != Tile.HARD) g.tiles[i] = Tile.FLOOR } }
        floor(5, 9, 26, 34); floor(17, 21, 28, 34)
        fun room(x0: Int, y0: Int, t: RoomType) { for (y in y0..y0 + 2) for (x in x0..x0 + 2) g.paintRoom(x, y, t)?.let { errs += "$t: $it" } }
        g.basalt = 300f; g.gold = 300f
        room(6, 27, RoomType.FARM); room(6, 31, RoomType.SCHATZ); room(18, 28, RoomType.TEMPEL); room(18, 32, RoomType.BRUT)
        return errs.distinct()
    }

    private fun run(label: String, extras: Boolean) {
        val g = Game(7)
        val errs = base(g)
        println("=== $label === setup: ${errs.joinToString("; ").ifEmpty { "ok" }}  storage=${g.storage}")
        var t = 0f; var day = g.day
        var last = doubleArrayOf(g.gold.toDouble(), g.basalt.toDouble(), g.food.toDouble(), g.essence.toDouble())
        val notes = mutableListOf<String>()
        while (g.day <= 12 && !g.gameOver && t < 12 * 320f) {
            g.update(0.1f, 0L); t += 0.1f
            if (extras && ((t * 10).toInt() % 10 == 0)) {
                if (g.buildingCount(BuildingType.WERFT) == 0 && g.gold >= 80 && g.basalt >= 80) g.placeBuilding(5, 30, BuildingType.WERFT)?.let { notes += "werft: $it" }
                if (g.buildingCount(BuildingType.WERFT) > 0 && g.shipCount < g.shipCap && g.gold >= 160) g.buildShip(ShipType.HANDELSSCHIFF)
                if (g.buildingCount(BuildingType.SOELDNERGILDE) == 0 && g.day >= 3 && g.gold >= 150 && g.basalt >= 90) g.placeBuilding(17, 30, BuildingType.SOELDNERGILDE)?.let { notes += "gilde: $it" }
                if (g.guild.tier == 1 && g.gold >= Guild.UPGRADE_GOLD) { g.upgradeGuild()?.let { notes += "upgrade: $it" } ?: notes.add("Tag ${g.day}: Prunkvolle Gilde") }
            }
            if (g.day != day) {
                val now = doubleArrayOf(g.gold.toDouble(), g.basalt.toDouble(), g.food.toDouble(), g.essence.toDouble())
                println("Tag $day→${g.day}: Welle ${g.waveIndex} Herz ${g.heartHp.toInt()} Gold ${g.gold.toInt()} (${"%+d".format((now[0] - last[0]).toInt())}) Basalt ${g.basalt.toInt()} Nahrung ${g.food.toInt()} (${"%+d".format((now[2] - last[2]).toInt())}) Essenz ${g.essence.toInt()} Anhänger ${g.followers} Kreaturen ${g.creatures.size} Lager ${g.storage.toInt()} Schiffe ${g.shipCount} Gilde ${g.guild.tier} Raubzüge ${g.guild.runs}")
                last = now; day = g.day
            }
        }
        println("Ende: Tag ${g.day} gameOver=${g.gameOver} Wellen ${g.waveIndex} erschlagen ${g.heroesSlain}")
        notes.distinct().take(8).forEach { println("  $it") }
    }

    @Test fun essenceWithTemple() { if (!on) return;
        val g = Game(7); g.research = 999f; g.learn(Tech.SPITZHACKE); g.learn(Tech.STOLLENBAU)
        val errs = base(g)
        val e0 = g.essence; var t = 0f
        while (g.day < 4 && !g.gameOver) { g.update(0.1f, 0L); t += 0.1f }
        println("=== Essenz mit Tempel === setup: ${errs.joinToString("; ").ifEmpty { "ok" }} Tag ${g.day}: Essenz ${g.essence.toInt()} (${((g.essence - e0) / 3f).toInt()}/Tag) Kappe ${g.essenceCap.toInt()} Forschung ${g.research.toInt()}")
    }

    @Test fun designCosts() { if (!on) return;
        val costs = mutableListOf<Int>()
        for (a in Species.entries) for (b in Species.entries) {
            if (a == b) continue
            for (n in 0..3) {
                val d = CreatureDesign("x", "x", Faction.BUND, a, b, PartSlot.entries.filter { it.ordinal % 2 == 0 }.toSet())
                val avail = d.available.take(n).map { g -> g.key }.toSet()
                costs += d.copy(gifts = avail).essenceCost
            }
        }
        costs.sort()
        println("=== Entwürfe === Essenzkosten min ${costs.first()} median ${costs[costs.size / 2]} p90 ${costs[costs.size * 9 / 10]} max ${costs.last()} (Starter ${CreatureDesign.starter("s", Faction.BUND).essenceCost})")
        println("Gegenstände: Preis min ${Item.entries.minOf { it.gold }} median ${Item.entries.map { it.gold }.sorted()[Item.entries.size / 2]} max ${Item.entries.maxOf { it.gold }}")
    }

    @Test fun raids() { if (!on) return;
        val g = Game(7); base(g)
        g.gold = 300f; g.basalt = 300f
        println("=== Raubzüge === gilde: ${g.placeBuilding(17, 30, BuildingType.SOELDNERGILDE) ?: "ok"}")
        while (g.guild.tier == 0 && g.day < 4) g.update(0.1f, 0L)
        g.gold = g.storage; println("upgrade (Tag ${g.day}, Lager ${g.storage.toInt()}): ${g.upgradeGuild() ?: "ok"} tier ${g.guild.tier}")
        val g0 = g.gold; var t = 0f; var runs = g.guild.runs; var lastRaid: Raid? = null
        val log = mutableListOf<String>()
        while (g.day < 12 && !g.gameOver && t < 12 * 330f) {
            val before = g.gold
            g.update(0.1f, 0L); t += 0.1f
            val r = g.guild.raid
            if (r != null) lastRaid = r
            if (g.guild.runs != runs) { log += "Tag ${g.day}: Raubzug heim, Kills ${lastRaid?.kills} Bauten ${lastRaid?.buildings} Wert ${lastRaid?.value?.toInt()} Überlebende ${lastRaid?.members?.count { it.hp > 0f }} Gold-Sprung ${(g.gold - before).toInt()} Kasse ${g.guild.treasury.toInt()}"; runs = g.guild.runs }
        }
        log.forEach { println(it) }
        println("Ende Tag ${g.day}: runs ${g.guild.runs} gameOver ${g.gameOver}")
    }

    private fun fight(battalions: Boolean, seed: Long = 7, n: Int = 9, wave: Int = 3, abilities: Boolean = true): IntArray {
        val g = Game(seed); base(g)
        g.creatures.clear()
        repeat(n) { val c = g.spawnCreature(Body.ROTZAHN); c.x = g.heartX + 0.5f + (it % 3) - 1; c.y = g.heartY - 1.5f - it / 3; if (!battalions) c.mercName = "x" }
        g.waveIndex = wave
        var t = 0f
        while (!g.waveActive && t < 400f) { g.update(0.1f, 0L); t += 0.1f; if (!abilities) g.battalions.forEach { it.auto = false } }
        val start = t; val heroes = g.heroes.size
        while (g.waveActive && !g.gameOver && t < 900f) { g.update(0.1f, 0L); t += 0.1f }
        return intArrayOf(g.heroesSlain, g.creatures.count { it.state == CreatureState.VERWUNDET }, (t - start).toInt(), g.heartHp.toInt())
    }

    @Test fun battalionFight() { if (!on) return;
        println("=== Bataillon im Kampf === (erschlagen, verwundet, Dauer s, Herz) je Startwert")
        for ((n, wave) in listOf(9 to 3, 9 to 6, 5 to 3, 3 to 2)) {
            val on = (1L..6L).map { fight(true, it, n, wave) }; val off = (1L..6L).map { fight(false, it, n, wave) }
            val noAb = (1L..6L).map { fight(true, it, n, wave, abilities = false) }
            fun avg(l: List<IntArray>, k: Int) = "%.1f".format(l.map { it[k] }.average())
            println("$n Einheiten, Welle ${wave + 1}: MIT  erschlagen ${avg(on, 0)} verwundet ${avg(on, 1)} Dauer ${avg(on, 2)} Herz ${avg(on, 3)}")
            println("$n Einheiten, Welle ${wave + 1}: MIT, ohne Fähigk. erschlagen ${avg(noAb, 0)} verwundet ${avg(noAb, 1)} Dauer ${avg(noAb, 2)} Herz ${avg(noAb, 3)}")
            println("$n Einheiten, Welle ${wave + 1}: OHNE erschlagen ${avg(off, 0)} verwundet ${avg(off, 1)} Dauer ${avg(off, 2)} Herz ${avg(off, 3)}")
        }
    }

    @Test fun economy() { if (!on) return; run("Grundwirtschaft", false); run("Werft und Gilde", true) }
}
