package app.blockgrid.core

/**
 * An 8×8 board packed into one 64-bit [Long].
 * Cell (row, col) lives at bit `row * 8 + col`; a set bit is an occupied cell.
 */
@JvmInline
value class Board(val bits: Long) {

    val filledCount: Int get() = bits.countOneBits()
    val isEmpty: Boolean get() = bits == 0L

    fun isFilled(row: Int, col: Int): Boolean = bits and cellMask(row, col) != 0L

    fun fits(shape: Shape, row: Int, col: Int): Boolean =
        row >= 0 && col >= 0 && row + shape.rows <= SIZE && col + shape.cols <= SIZE &&
            bits and shape.maskAt(row, col) == 0L

    fun fitsAnywhere(shape: Shape): Boolean {
        for (row in 0..SIZE - shape.rows) {
            for (col in 0..SIZE - shape.cols) {
                if (bits and shape.maskAt(row, col) == 0L) return true
            }
        }
        return false
    }

    /** Adds [mask] without resolving full lines. */
    fun with(mask: Long): Board = Board(bits or mask)

    /** Removes every full row and column at the same time. */
    fun resolved(): Board = Board(bits and fullLinesMask().inv())

    /** Bit r is set if row r is full. */
    fun fullRows(): Int {
        var result = 0
        for (i in 0 until SIZE) if (bits and rowMask(i) == rowMask(i)) result = result or (1 shl i)
        return result
    }

    /** Bit c is set if column c is full. */
    fun fullCols(): Int {
        var result = 0
        for (i in 0 until SIZE) if (bits and colMask(i) == colMask(i)) result = result or (1 shl i)
        return result
    }

    fun fullLinesMask(): Long = linesMask(fullRows(), fullCols())

    companion object {
        const val SIZE = 8
        const val CELLS = SIZE * SIZE
        val EMPTY = Board(0L)

        private const val ROW_0 = 0xFFL
        private const val COL_0 = 0x0101010101010101L

        fun cellMask(row: Int, col: Int): Long = 1L shl (row * SIZE + col)
        fun rowMask(row: Int): Long = ROW_0 shl (row * SIZE)
        fun colMask(col: Int): Long = COL_0 shl col

        fun linesMask(rows: Int, cols: Int): Long {
            var mask = 0L
            for (i in 0 until SIZE) {
                if (rows and (1 shl i) != 0) mask = mask or rowMask(i)
                if (cols and (1 shl i) != 0) mask = mask or colMask(i)
            }
            return mask
        }
    }
}

/** Calls [action] with the index (0..63) of every set bit, lowest first. */
inline fun Long.forEachCell(action: (index: Int) -> Unit) {
    var rest = this
    while (rest != 0L) {
        action(rest.countTrailingZeroBits())
        rest = rest and (rest - 1)
    }
}
