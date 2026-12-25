package app.blockgrid.core

import java.util.stream.IntStream
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Plays whole games and checks every set, move and score along the way. */
class SimulationTest {
    private class Outcome(
        val score: Long, val moves: Int, val sets: Int, val unsolvable: Int, val finished: Boolean,
        /** Sets in which at least one line was cleared, and sets with two or more lines in one move. */
        val clearing: Int, val multi: Int,
    )

    private fun playGame(seed: Int, fair: Boolean, bot: (GameState, Random) -> MoveResult?): Outcome {
        val random = Random(seed)
        val generator = PieceGenerator.of(fair)
        var state = GameState(seed = seed)
        var previous = emptyList<Shape>()
        var sets = 0
        var unsolvable = 0
        var bestInSet = 0
        var clearing = 0
        var multi = 0
        fun closeSet() {
            if (bestInSet >= 1) clearing++
            if (bestInSet >= 2) multi++
            bestInSet = 0
        }
        while (state.moves < MAX_MOVES) {
            if (state.needsTray) {
                closeSet()
                val pieces = generator.next(state.board, random, DealContext(state.score, state.moves, previous))
                previous = pieces.map { it.shape }
                state = state.withTray(pieces)
                sets++
                if (!NaiveBoard(state.board).canPlaceAll(state.tray.map { it!!.shape })) unsolvable++
            }
            assertEquals(state.isGameOver, bot(state, random) == null)
            val move = bot(state, random) ?: break
            val (reference, lines) = NaiveBoard(state.board).place(move.piece.shape, move.row, move.col)
            assertEquals(reference.toBits(), move.after.board.bits)
            assertEquals(lines, move.lines)
            val perLines = listOf(0, 10, 20, 60, 120, 200, 300)[lines]
            val bonus = if (reference.toBits() == 0L && sets >= 6) 300 else 0
            val points = move.piece.shape.cellCount + perLines * move.after.combo + bonus
            assertEquals(state.score + points, move.after.score)
            assertEquals(0L, move.after.board.fullLinesMask())
            bestInSet = maxOf(bestInSet, lines)
            state = move.after
        }
        closeSet()
        return Outcome(state.score, state.moves, sets, unsolvable, state.isGameOver, clearing, multi)
    }

    private fun play(games: Int, fair: Boolean, bot: (GameState, Random) -> MoveResult?): List<Outcome> =
        IntStream.range(0, games).parallel().mapToObj { playGame(it, fair, bot) }.toList()

    private fun report(name: String, outcomes: List<Outcome>) {
        val moves = outcomes.map { it.moves }.sorted()
        val scores = outcomes.map { it.score }.sorted()
        println(
            "$name: ${outcomes.size} games, ${outcomes.sumOf { it.sets }} sets, " +
                "${outcomes.sumOf { it.unsolvable }} unsolvable, ${outcomes.count { it.finished }} ended by game over, " +
                "moves p10/p50/p90 ${moves[moves.size / 10]}/${moves[moves.size / 2]}/${moves[moves.size * 9 / 10]}, " +
                "median score ${scores[scores.size / 2]}, sets with a clear " +
                "${100 * outcomes.sumOf { it.clearing } / outcomes.sumOf { it.sets }} %, with a multi-line clear " +
                "${100 * outcomes.sumOf { it.multi } / outcomes.sumOf { it.sets }} %",
        )
    }

    @Test fun `1000 fair games never deal an unsolvable set`() {
        val careless = play(500, fair = true, Bots::random)
        val skilled = play(500, fair = true, Bots::greedy)
        report("fair, careless", careless)
        report("fair, skilled", skilled)
        assertEquals(0, (careless + skilled).sumOf { it.unsolvable })
        assertTrue("careless play must be able to lose", careless.count { it.finished } > 450)
    }

    @Test fun `random mode does deal unsolvable sets`() {
        val outcomes = play(300, fair = false, Bots::greedy)
        report("random, skilled", outcomes)
        assertTrue(outcomes.sumOf { it.unsolvable } > 0)
        assertTrue(outcomes.all { it.finished })
    }

    private companion object {
        const val MAX_MOVES = 600
    }
}
