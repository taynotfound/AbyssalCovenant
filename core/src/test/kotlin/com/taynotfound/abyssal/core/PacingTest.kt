package com.taynotfound.abyssal.core
import kotlin.test.Test
/** Der geführte Einstieg darf nicht zäh werden: Ein zügiger Spieler erreicht die erste Welle schnell und übersteht sie. */
class PacingTest {
    @Test fun openingIsBrisk() {
        val g = Game(7)
        var t = 0f
        fun run(cond: () -> Boolean, max: Float = 900f): Float { while (!cond() && t < max) { g.update(0.1f, 0L); t += 0.1f }; return t }
        for (x in 5..8) for (y in 19..21) g.setDigMark(x, y, true)
        println("obj0 dig6 @ ${run({ g.tilesDug >= 6 })}")
        println("12 dug @ ${run({ g.tilesDug >= 12 })}")
        for (x in 5..8) for (y in 19..21) g.paintRoom(x, y, RoomType.FARM)
        println("farm ok=${g.roomWorks(RoomType.FARM)} obj=${g.objectiveIndex} basalt=${g.basalt} @ $t")
        g.prod(g.imps[0].x, g.imps[0].y)
        println("research ${g.research} needs 20 -> @ ${run({ g.research >= 20f })}")
        g.learn(Tech.SPITZHACKE); g.proclaim(Commandment.TIEFER)
        for (x in 5..8) for (y in 15..18) g.setDigMark(x, y, true)
        println("brood dug @ ${run({ g.tilesDug >= 28 })}")
        for (x in 5..8) for (y in 15..17) g.paintRoom(x, y, RoomType.BRUT)
        g.update(1.1f, 0L); t += 1.1f
        println("wave active @ ${run({ g.waveActive })} obj=${g.objectiveIndex}")
        println("wave1 over @ ${run({ g.waveIndex >= 1 || g.gameOver }, 2000f)} heart=${g.heartHp} creatures=${g.creatures.size} gameOver=${g.gameOver}")
        kotlin.test.assertTrue(g.waveIndex >= 1 && !g.gameOver, "Welle 1 sollte ohne Zauber zu halten sein")
        kotlin.test.assertTrue(t < 150f, "Erste Welle sollte nach höchstens 150 s vorbei sein, war $t")
    }
}
