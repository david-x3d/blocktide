package app.blockgrid.core

import kotlin.math.roundToInt

data class Cell(val row: Int, val col: Int)

/**
 * Finds the legal position closest to a piece hovering at ([row], [col]) in fractional cells,
 * or `null` if nothing legal is within [reach] cells.
 */
fun Board.nearestFit(shape: Shape, row: Float, col: Float, reach: Float = 0.85f): Cell? {
    if (row.isNaN() || col.isNaN()) return null
    val baseRow = row.roundToInt()
    val baseCol = col.roundToInt()
    var best: Cell? = null
    var bestDistance = reach * reach
    for (r in baseRow - 1..baseRow + 1) {
        for (c in baseCol - 1..baseCol + 1) {
            val distance = (r - row) * (r - row) + (c - col) * (c - col)
            if (distance <= bestDistance && fits(shape, r, c)) {
                bestDistance = distance
                best = Cell(r, c)
            }
        }
    }
    return best
}
