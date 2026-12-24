package app.blockgrid.core

/** Color index (0..6) for each cell, stored as three bit planes that line up with [Board]. */
data class CellColors(val plane0: Long = 0L, val plane1: Long = 0L, val plane2: Long = 0L) {

    operator fun get(cell: Int): Int =
        ((plane0 ushr cell) and 1L).toInt() or
            (((plane1 ushr cell) and 1L).toInt() shl 1) or
            (((plane2 ushr cell) and 1L).toInt() shl 2)

    fun painted(mask: Long, color: Int): CellColors {
        require(color in 0 until COUNT) { "color out of range: $color" }
        return CellColors(
            if (color and 1 != 0) plane0 or mask else plane0 and mask.inv(),
            if (color and 2 != 0) plane1 or mask else plane1 and mask.inv(),
            if (color and 4 != 0) plane2 or mask else plane2 and mask.inv(),
        )
    }

    fun keeping(mask: Long): CellColors =
        CellColors(plane0 and mask, plane1 and mask, plane2 and mask)

    companion object {
        /** Number of block colors. */
        const val COUNT = 7
    }
}
