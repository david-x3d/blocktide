package app.blockgrid.core

import kotlin.math.abs
import kotlin.math.roundToInt

data class Cell(val row: Int, val col: Int)

/** How far, in cells and per axis, a piece may leave its last legal spot before that spot is given up. */
const val SPOT_RETENTION = 1.1f

/**
 * The spot a piece hovering at ([row], [col]) in fractional cells would drop into. The cells right
 * under its blocks count. If they are taken, the [last] legal spot of this drag stays valid as long
 * as the piece is still close to it, so a slightly missed drop lands where the preview was.
 */
fun Board.dropSpot(shape: Shape, row: Float, col: Float, last: Cell? = null): Cell? {
    if (row.isNaN() || col.isNaN()) return null
    val under = Cell(row.roundToInt(), col.roundToInt())
    if (fits(shape, under.row, under.col)) return under
    return last?.takeIf {
        abs(row - it.row) <= SPOT_RETENTION && abs(col - it.col) <= SPOT_RETENTION && fits(shape, it.row, it.col)
    }
}
