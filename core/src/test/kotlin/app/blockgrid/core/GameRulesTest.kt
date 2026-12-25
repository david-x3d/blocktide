package app.blockgrid.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GameRulesTest {
    private val rowNeedsOne = boardOf(
        "#######.", "........", "........", "........",
        "........", "........", "........", "........",
    )

    private fun GameState.play(slot: Int, row: Int, col: Int) = GameRules.place(this, slot, row, col)!!

    @Test fun `placing fills cells, empties the slot and scores one point per cell`() {
        val result = stateOf(Board.EMPTY, "##/##", "#", "#").play(0, 3, 4)
        assertEquals(4L, result.after.score)
        assertEquals(4, result.after.board.filledCount)
        assertNull(result.after.tray[0])
        assertNotNull(result.after.tray[1])
        assertEquals(0, result.lines)
        assertEquals(0, result.after.combo)
        assertEquals(1, result.after.moves)
    }

    @Test fun `illegal moves are rejected and change nothing`() {
        val state = stateOf(rowNeedsOne, "##", null, "#")
        assertNull(GameRules.place(state, 0, 0, 0))
        assertNull(GameRules.place(state, 0, 0, 7))
        assertNull(GameRules.place(state, 1, 4, 4))
        assertNull(GameRules.place(state, 3, 4, 4))
        assertNull(GameRules.place(state, -1, 4, 4))
    }

    @Test fun `row and column clear at the same time`() {
        val board = boardOf(
            "...#....", "...#....", "...#....", "###.####",
            "...#....", "...#....", "...#....", "#..#....",
        )
        val result = stateOf(board, "#").play(0, 3, 3)
        assertEquals(1 shl 3, result.clearedRows)
        assertEquals(1 shl 3, result.clearedCols)
        assertEquals(15, result.clearedMask.countOneBits())
        assertEquals(Board.cellMask(7, 0), result.after.board.bits)
        assertEquals(1L + 20, result.after.score)
        assertEquals(1, result.after.combo)
    }

    @Test fun `three rows and three columns clear with one piece`() {
        val board = boardOf(
            "###.....", "###.....", "###.....", "###.....",
            "###.....", "...#####", "...#####", "...#####",
        )
        val result = stateOf(board, "###/###/###").play(0, 5, 0)
        assertEquals(6, result.lines)
        assertTrue(result.after.board.isEmpty)
        assertEquals(9L + 300, result.after.score)
    }

    @Test fun `cleared cells lose their color, others keep it`() {
        val board = rowNeedsOne.with(Board.cellMask(5, 5))
        val state = stateOf(board, null, null, "#").copy(colors = CellColors().painted(Board.cellMask(5, 5), 6))
        val result = state.play(2, 0, 7)
        assertEquals(6, result.after.colors[5 * 8 + 5])
        assertEquals(2, result.colorsBeforeClear[7])
        assertEquals(0, result.after.colors[7])
    }

    @Test fun `combo multiplies line points and survives two idle moves`() {
        var state = stateOf(rowNeedsOne, "#").play(0, 0, 7).after
        assertEquals(1, state.combo)
        assertEquals(11L, state.score)

        repeat(2) { i ->
            state = stateLike(state, state.board, "#").play(0, 7, i).after
            assertEquals(1, state.combo)
        }
        val before = state.score
        state = stateLike(state, rowNeedsOne, "#").play(0, 0, 7).after
        assertEquals(2, state.combo)
        assertEquals(0, state.idleMoves)
        assertEquals(before + 1 + 20, state.score)
        assertEquals(2, state.bestCombo)
    }

    @Test fun `line points grow with the number of lines and the combo`() {
        assertEquals(listOf(0L, 10L, 20L, 60L, 120L, 200L, 300L), (0..6).map { GameRules.linePoints(it, 1) })
        assertEquals(listOf(0L, 100L, 200L, 600L, 1_200L, 2_000L, 3_000L), (0..6).map { GameRules.linePoints(it, 10) })
    }

    @Test fun `an empty board pays a bonus from the sixth set on`() {
        val early = stateOf(rowNeedsOne, "#").copy(moves = 14).play(0, 0, 7)
        assertEquals(11L, early.points)
        val late = stateOf(rowNeedsOne, "#").copy(moves = 15).play(0, 0, 7)
        assertEquals(311L, late.points)
        assertEquals(311L, late.after.score)
        val notEmpty = stateOf(rowNeedsOne.with(Board.cellMask(5, 5)), "#").copy(moves = 15).play(0, 0, 7)
        assertEquals(11L, notEmpty.points)
    }

    @Test fun `combo ends with the third idle move`() {
        var state = stateOf(rowNeedsOne, "#").play(0, 0, 7).after
        repeat(3) { i -> state = stateLike(state, state.board, "#").play(0, 7, i).after }
        assertEquals(0, state.combo)
        state = stateLike(state, rowNeedsOne, "#").play(0, 0, 7).after
        assertEquals(1, state.combo)
        assertEquals(1, state.bestCombo)
    }

    @Test fun `game is over only when no remaining piece fits`() {
        val checker = Board(0x55AA55AA55AA55AAuL.toLong())
        assertTrue(stateOf(checker, "##", "##/##", "###").isGameOver)
        assertFalse(stateOf(checker, "##", "#", "###").isGameOver)
        assertTrue(stateOf(checker, null, "##", null).isGameOver)
        assertFalse("an empty tray waits for new pieces", stateOf(checker).isGameOver)
    }

    @Test fun `a clear can rescue the game`() {
        // Only the single fits; the row it completes makes room for the line.
        val board = boardOf(
            "#######.", "#.#.#.#.", ".#.#.#.#", "#.#.#.#.",
            ".#.#.#.#", "#.#.#.#.", ".#.#.#.#", "#.#.#.#.",
        )
        val state = stateOf(board, "#", "#####")
        assertFalse(board.fitsAnywhere(shapeOf("#####")))
        assertFalse(state.play(0, 0, 7).after.isGameOver)
        assertTrue(state.play(0, 1, 1).after.isGameOver)
    }

    @Test fun `record is reported once and never in the very first game`() {
        val first = stateOf(Board.EMPTY, "###").play(0, 0, 0)
        assertFalse(first.isNewRecord)
        val chase = stateOf(Board.EMPTY, "###", "###").copy(bestAtStart = 4)
        val a = chase.play(0, 0, 0)
        assertFalse(a.isNewRecord)
        val b = a.after.play(1, 1, 0)
        assertTrue(b.isNewRecord)
        assertFalse(stateLike(b.after, Board.EMPTY, "#").play(0, 0, 0).isNewRecord)
    }

    @Test fun `palette advances when the threshold is reached`() {
        val state = stateOf(Board.EMPTY, "#", "#").copy(score = 5_999, nextPaletteAt = 6_000, seed = 9)
        val result = state.play(0, 0, 0)
        assertTrue(result.paletteChanged)
        assertTrue(result.after.palette != state.palette)
        assertTrue(result.after.nextPaletteAt - 6_000 in PaletteSchedule.MIN_GAP..PaletteSchedule.MAX_GAP)
        assertFalse(result.after.play(1, 1, 1).paletteChanged)
    }

    private fun stateLike(state: GameState, board: Board, pattern: String) =
        state.copy(board = board, tray = listOf(Piece(shapeOf(pattern), 0), null, null))

    @Test fun `a diagonal piece leaves its corners free and can clear three rows at once`() {
        val board = boardOf(
            ".#######", "#.######", "##.#####", "........",
            "........", "........", "........", "........",
        )
        val result = GameRules.place(stateOf(board, "#../.#./..#"), 0, 0, 0)!!
        assertEquals(3, result.lines)
        assertEquals(3 + 60L, result.points)
        assertEquals(Board.EMPTY, result.after.board)
    }
}
