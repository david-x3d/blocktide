package app.blockgrid.core

import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ZenTest {
    private val checkers = Board(-0x55AA55AA55AA55ABL)

    @Test fun `only a stuck zen game takes a breather`() {
        val stuck = stateOf(checkers, "##", "###/###/###")
        assertTrue(stuck.isGameOver)
        assertNull(GameRules.breathe(stuck))
        assertNull(GameRules.breathe(stateOf(checkers, "#", "##").copy(zen = true)))
        assertNotNull(GameRules.breathe(stuck.copy(zen = true)))
    }

    @Test fun `a breather clears a narrow band and changes nothing else`() {
        val state = stateOf(checkers, "##", null, "###/###/###").copy(
            zen = true, score = 1_000, combo = 3, bestCombo = 3, lines = 7, moves = 30, colors = CellColors(checkers.bits),
        )
        val breather = GameRules.breathe(state)!!
        val after = breather.after
        assertEquals(checkers.bits, after.board.bits or breather.cleared)
        assertEquals(0L, after.board.bits and breather.cleared)
        assertEquals("three lines are enough", 12, breather.cleared.countOneBits())
        assertTrue(after.board.fitsAnywhere(shapeOf("###/###/###")))
        assertEquals(state, after.copy(board = state.board, colors = state.colors))
        assertEquals(after.board.bits, after.colors.plane0)
    }

    @Test fun `the fullest band goes first`() {
        val board = boardOf(
            "#.#.#.#.", ".#.#.#.#", "#.#.#.#.", ".#.#.#.#",
            "#.#.#.#.", ".#######", "#######.", ".#######",
        )
        val breather = GameRules.breathe(stateOf(board, "##").copy(zen = true))!!
        assertEquals(Board.linesMask(0b11100000, 0), breather.cleared or (Board.linesMask(0b11100000, 0) and board.bits.inv()))
    }

    @Test fun `zen games go on forever, with smart and with random pieces`() {
        for (fair in listOf(true, false)) for (seed in 0 until 40) {
            val random = Random(seed)
            var state = GameState(seed = seed, zen = true)
            var breathers = 0
            while (state.moves < 600) {
                if (state.needsTray) state = state.withTray(PieceGenerator.of(fair).next(state.board, random, DealContext(state.score, state.moves)))
                GameRules.breathe(state)?.let { state = it.after; breathers++ }
                assertFalse(state.isGameOver)
                assertEquals(state, GameCodec.decode(GameCodec.encode(state)))
                state = Bots.random(state, random)!!.after
            }
            assertTrue("careless play needs help now and then", breathers > 0)
        }
    }
}
