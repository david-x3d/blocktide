package app.blockgrid.core

/** Parses 8 rows of `#` (filled) and `.` (empty). */
fun boardOf(vararg rows: String): Board {
    require(rows.size == 8 && rows.all { it.length == 8 })
    var bits = 0L
    rows.forEachIndexed { r, line ->
        line.forEachIndexed { c, ch -> if (ch == '#') bits = bits or Board.cellMask(r, c) }
    }
    return Board(bits)
}

fun shapeOf(pattern: String): Shape = Shapes.all.single { it.toString() == pattern }

fun stateOf(board: Board, vararg patterns: String?): GameState = GameState(
    board = board,
    tray = List(GameState.TRAY_SIZE) { i -> patterns.getOrNull(i)?.let { Piece(shapeOf(it), i) } },
)

/** Deliberately naive second implementation of the rules on a 2D array, used to cross-check the bitboard. */
class NaiveBoard(private val cells: Array<BooleanArray>) {
    constructor(board: Board) : this(Array(8) { r -> BooleanArray(8) { c -> board.isFilled(r, c) } })

    fun fits(shape: Shape, row: Int, col: Int): Boolean {
        for (r in 0 until shape.rows) for (c in 0 until shape.cols) {
            if (!shape.has(r, c)) continue
            if (row + r !in 0..7 || col + c !in 0..7 || cells[row + r][col + c]) return false
        }
        return true
    }

    /** Places and clears; returns the new board and the number of cleared lines. */
    fun place(shape: Shape, row: Int, col: Int): Pair<NaiveBoard, Int> {
        val next = Array(8) { cells[it].copyOf() }
        for (r in 0 until shape.rows) for (c in 0 until shape.cols) if (shape.has(r, c)) next[row + r][col + c] = true
        val rows = (0..7).filter { r -> next[r].all { it } }
        val cols = (0..7).filter { c -> next.all { it[c] } }
        for (r in rows) next[r].fill(false)
        for (c in cols) for (r in 0..7) next[r][c] = false
        return NaiveBoard(next) to rows.size + cols.size
    }

    fun fitsAnywhere(shape: Shape) = (0..7).any { r -> (0..7).any { c -> fits(shape, r, c) } }

    /** Plain backtracking over every order and position, clears included. */
    fun canPlaceAll(shapes: List<Shape>): Boolean = shapes.isEmpty() || shapes.indices.any { i ->
        val rest = shapes.filterIndexed { j, _ -> j != i }
        (0..7).any { r -> (0..7).any { c -> fits(shapes[i], r, c) && place(shapes[i], r, c).first.canPlaceAll(rest) } }
    }

    fun toBits(): Long {
        var bits = 0L
        for (r in 0..7) for (c in 0..7) if (cells[r][c]) bits = bits or Board.cellMask(r, c)
        return bits
    }
}
