package de.taymaerz.abyssal.core
import kotlin.test.Test
/** Der geführte Einstieg darf nicht zäh werden: Ein zügiger Spieler erreicht die erste Welle schnell und übersteht sie. */
class PacingTest {
    @Test fun openingIsBrisk() {
        val g = Game(7)
        // Das Tempo des Einstiegs wird auf gewöhnlichem Fels gemessen; Biome verschieben es bewusst.
        g.biome.fill(0)
        for (i in g.tiles.indices) if (g.tiles[i] == Tile.WASSER) g.tiles[i] = Tile.ROCK
        var t = 0f
        fun run(cond: () -> Boolean, max: Float = 900f): Float { while (!cond() && t < max) { g.update(0.1f, 0L); t += 0.1f }; return t }
        for (x in 6..9) for (y in 33..35) g.setDigMark(x, y, true)
        println("obj0 dig6 @ ${run({ g.tilesDug >= 6 })}")
        println("12 dug @ ${run({ g.tilesDug >= 12 })}")
        for (x in 6..9) for (y in 33..35) g.paintRoom(x, y, RoomType.FARM)
        println("farm ok=${g.roomWorks(RoomType.FARM)} obj=${g.objectiveIndex} basalt=${g.basalt} @ $t")
        g.prod(g.imps[0].x, g.imps[0].y)
        println("research ${g.research} needs 20 -> @ ${run({ g.research >= 20f })}")
        g.learn(Tech.SPITZHACKE); g.proclaim(Commandment.TIEFER)
        for (x in 6..9) for (y in 29..32) g.setDigMark(x, y, true)
        println("brood dug @ ${run({ g.tilesDug >= 28 })}")
        for (x in 6..9) for (y in 29..31) g.paintRoom(x, y, RoomType.BRUT)
        g.update(1.1f, 0L); t += 1.1f
        println("wave active @ ${run({ g.waveActive })} obj=${g.objectiveIndex}")
        println("wave1 over @ ${run({ g.waveIndex >= 1 || g.gameOver }, 2000f)} heart=${g.heartHp} creatures=${g.creatures.size} gameOver=${g.gameOver}")
        kotlin.test.assertTrue(g.waveIndex >= 1 && !g.gameOver, "Welle 1 sollte ohne Zauber zu halten sein")
        kotlin.test.assertTrue(t < 150f, "Erste Welle sollte nach höchstens 150 s vorbei sein, war $t")
    }
}
