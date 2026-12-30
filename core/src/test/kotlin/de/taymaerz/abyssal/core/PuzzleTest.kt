package de.taymaerz.abyssal.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PuzzleTest {
    private val now = 1_800_000_000_000L
    private fun game(k: PuzzleKind, seed: Int = 1): Game = Game(5).apply { chooseFaction(Faction.BUND); cards.clear(); puzzle = Puzzle(k, seed, 3, heartX + 3, heartY - 3) }

    /** Tippfolge, die das Rätsel löst – durch Suche, nicht durch Abschreiben der Lösung. */
    private fun solution(p: Puzzle): List<Int> = when (p.kind) {
        PuzzleKind.LICHTER -> (0..511).filter { m -> (0..8).fold(p.state) { s, c -> if (m shr c and 1 == 1) Puzzle.flip(s, c) else s } == Puzzle.FULL }
            .minBy { Integer.bitCount(it) }.let { m -> (0..8).filter { m shr it and 1 == 1 } }
        PuzzleKind.WAAGE -> (0..63).first { m -> p.values.indices.sumOf { if (m shr it and 1 == 1) p.values[it] else 0 } == p.goal }.let { m -> (0..5).filter { m shr it and 1 == 1 } + Puzzle.WEIGH }
        PuzzleKind.FOLGE -> p.values
        PuzzleKind.KISTEN -> { val w = (0..2).filter { w -> p.chests.count { it.holds(w) } == 1 }; assertEquals(1, w.size, "eindeutig"); w }
        else -> listOf(p.goal)
    }

    @Test
    fun everyPuzzleIsSolvable() {
        for (k in PuzzleKind.entries) for (seed in 0..300) for (level in listOf(3, 12, 60)) {
            val p = Puzzle(k, seed, level, 1, 1)
            if (k == PuzzleKind.LICHTER) assertTrue(p.state != Puzzle.FULL)
            if (k == PuzzleKind.SPHINX || k == PuzzleKind.REIHE) { assertEquals(4, p.options.toSet().size, "$k $seed"); assertTrue(p.goal in 0..3) }
            val steps = solution(p).map { p.press(it) }
            assertEquals(PuzzleStep.GELOEST, steps.last(), "$k $seed $level")
            assertTrue(steps.dropLast(1).all { it == PuzzleStep.WEITER })
        }
    }

    @Test
    fun everyPrizePays() {
        val seen = HashSet<PuzzlePrize>()
        for (seed in 0..60) {
            val g = game(PuzzleKind.KISTEN, seed); g.gold = 50f; g.essence = 10f; g.research = 5f
            val p = g.puzzle!!; seen += p.prize
            val relics = g.relics; val drops = g.drops.size
            assertEquals(PuzzleStep.GELOEST, g.pressPuzzle(p.goal))
            assertTrue(when (p.prize) {
                PuzzlePrize.GOLD -> g.gold > 50f; PuzzlePrize.ESSENZ -> g.essence > 10f; PuzzlePrize.FORSCHUNG -> g.research > 5f
                PuzzlePrize.RELIKT -> g.relics == relics + 1; PuzzlePrize.ARTEFAKT -> g.drops.size == drops + 1
            }, "${p.prize}")
            assertNull(g.puzzle); assertEquals(1, g.puzzlesSolved); assertEquals(1, g.stats[Stat.RAETSEL])
        }
        assertEquals(PuzzlePrize.entries.toSet(), seen)
    }

    @Test
    fun failingIsSilly() {
        val g = game(PuzzleKind.REIHE); g.food = 50f
        val wrong = (g.puzzle!!.goal + 1) % 4
        assertEquals(PuzzleStep.FALSCH, g.pressPuzzle(wrong)); assertNotNull(g.puzzle)
        assertEquals(PuzzleStep.VERPATZT, g.pressPuzzle(wrong)); assertNull(g.puzzle)
        assertEquals(40f, g.food); assertEquals(0, g.puzzlesSolved)
        if (g.creatures.any { it.available }) assertTrue(g.creatures.any { it.mind.drunk > 0f })
    }

    @Test
    fun growsNearTheHeartAndLeaves() {
        val g = Game(5).apply { chooseFaction(Faction.BUND) }
        for (y in g.heartY - 6..g.heartY - 1) for (x in g.heartX - 5..g.heartX + 5) if (g.own(x, y)) g.tiles[g.idx(x, y)] = Tile.FLOOR
        var seen = 0
        repeat(12) {
            g.newDay()
            assertEquals(Puzzle.appears(g.day), g.puzzle != null, "Tag ${g.day}")
            g.puzzle?.let { p -> seen++; assertTrue(g.walkable(p.x, p.y)); assertTrue(!g.trinketTraderHere) }
        }
        assertTrue(seen >= 6); assertEquals(seen, g.puzzlesSeen)
    }

    @Test
    fun survivesSaving() {
        for (k in PuzzleKind.entries) {
            val g = game(k, 7); val first = solution(g.puzzle!!).first(); val multi = k in listOf(PuzzleKind.LICHTER, PuzzleKind.WAAGE, PuzzleKind.FOLGE)
            if (multi) g.pressPuzzle(first)
            val p = g.puzzle!!; val l = SaveGame.load(SaveGame.save(g, now)).first; val q = l.puzzle!!
            assertEquals(listOf(p.kind, p.seed, p.state, p.moves, p.tries, p.values, p.goal, p.options), listOf(q.kind, q.seed, q.state, q.moves, q.tries, q.values, q.goal, q.options))
            assertEquals(p.x - g.heartX, q.x - l.heartX); assertEquals(p.y - g.heartY, q.y - l.heartY)
        }
    }
}
