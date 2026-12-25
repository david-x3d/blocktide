package app.blockgrid.core

import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BoardTest {
    @Test fun `pieces never wrap around an edge`() {
        val line = shapeOf("#####")
        assertTrue(Board.EMPTY.fits(line, 7, 3))
        assertFalse(Board.EMPTY.fits(line, 7, 4))
        assertFalse(Board.EMPTY.fits(line, 8, 0))
        assertFalse(Board.EMPTY.fits(line, 0, -1))
        assertFalse(Board.EMPTY.fits(shapeOf("#/#/#/#/#"), 4, 0))
    }

    @Test fun `corner cells work including the sign bit`() {
        val board = Board.EMPTY.with(Board.cellMask(7, 7))
        assertTrue(board.isFilled(7, 7))
        assertEquals(1, board.filledCount)
        assertFalse(board.fits(shapeOf("#"), 7, 7))
        var visited = -1
        board.bits.forEachCell { visited = it }
        assertEquals(63, visited)
    }

    @Test fun `a completely full board clears to empty`() {
        val full = Board(-1L)
        assertEquals(0xFF, full.fullRows())
        assertEquals(0xFF, full.fullCols())
        assertTrue(full.resolved().isEmpty)
    }

    @Test fun `bitboard agrees with the naive reference`() {
        val random = Random(42)
        repeat(3_000) {
            val board = Board(random.nextLong() and (if (it % 2 == 0) random.nextLong() else -1L)).resolved()
            val naive = NaiveBoard(board)
            val shape = Shapes.all.random(random)
            assertEquals(naive.fitsAnywhere(shape), board.fitsAnywhere(shape))
            for (r in -1..8) for (c in -1..8) {
                assertEquals(naive.fits(shape, r, c), board.fits(shape, r, c))
                if (board.fits(shape, r, c)) {
                    assertEquals(naive.place(shape, r, c).first.toBits(), board.with(shape.maskAt(r, c)).resolved().bits)
                }
            }
        }
    }

    @Test fun `colors survive painting and clearing`() {
        for (color in 0 until CellColors.COUNT) {
            val colors = CellColors().painted(-1L, 6).painted(Board.cellMask(3, 4), color)
            assertEquals(color, colors[3 * 8 + 4])
            assertEquals(6, colors[0])
            assertEquals(0, colors.keeping(0L)[3 * 8 + 4])
        }
    }

    @Test fun `the cells under the piece decide where it lands`() {
        val single = shapeOf("#")
        assertEquals(Cell(2, 3), Board.EMPTY.dropSpot(single, 2.4f, 2.6f))
        assertNull("half outside", Board.EMPTY.dropSpot(single, -0.6f, 0f))
        assertNull(Board.EMPTY.dropSpot(single, Float.NaN, 0f))
        val blocked = Board(Board.cellMask(2, 3))
        assertNull("no jump to a free neighbour", blocked.dropSpot(single, 2.1f, 2.6f))
    }

    @Test fun `the last legal spot sticks while the piece stays close`() {
        val single = shapeOf("#")
        val blocked = Board(Board.cellMask(2, 3))
        val last = Cell(2, 2)
        assertEquals(last, blocked.dropSpot(single, 2f, 3f, last))
        assertNull("too far", blocked.dropSpot(single, 2f, 3.2f, last))
        assertEquals("off the edge", Cell(0, 0), Board.EMPTY.dropSpot(single, -0.9f, 0f, Cell(0, 0)))
        assertEquals("a legal cell always wins", Cell(2, 4), blocked.dropSpot(single, 2f, 4f, Cell(2, 5)))
        assertNull("taken meanwhile", blocked.dropSpot(single, 2f, 3f, Cell(2, 3)))
    }
}
