package app.blockgrid.core

enum class ShapeFamily { LINE, SQUARE, RECTANGLE, L, J, T, S, Z, SMALL_CORNER, LARGE_CORNER, DIAGONAL }

/** A fixed orientation of a piece. [mask] is anchored in the top-left board corner. */
class Shape internal constructor(
    /** Stable position in [Shapes.all]; part of the save format, so never reorder the catalog. */
    val id: Int,
    val family: ShapeFamily,
    val rows: Int,
    val cols: Int,
    val mask: Long,
) {
    val cellCount: Int = mask.countOneBits()

    /** Number of cell sides on the outline. */
    internal val perimeter: Int = (0 until rows).sumOf { r ->
        (0 until cols).filter { c -> has(r, c) }.sumOf { c ->
            listOf(has(r - 1, c), has(r + 1, c), has(r, c - 1), has(r, c + 1)).count { !it }
        }
    }

    fun maskAt(row: Int, col: Int): Long = mask shl (row * Board.SIZE + col)

    fun has(row: Int, col: Int): Boolean =
        row in 0 until rows && col in 0 until cols && mask and Board.cellMask(row, col) != 0L

    override fun toString(): String = (0 until rows).joinToString("/") { r ->
        (0 until cols).joinToString("") { c -> if (has(r, c)) "#" else "." }
    }
}

data class Piece(val shape: Shape, val color: Int) {
    init {
        require(color in 0 until CellColors.COUNT) { "color out of range: $color" }
    }
}

/** Every shape in every distinct orientation. */
object Shapes {
    val all: List<Shape> = buildList {
        fun add(family: ShapeFamily, vararg pattern: String) {
            var mask = 0L
            pattern.forEachIndexed { r, line ->
                line.forEachIndexed { c, ch -> if (ch == '#') mask = mask or Board.cellMask(r, c) }
            }
            add(Shape(size, family, pattern.size, pattern[0].length, mask))
        }

        add(ShapeFamily.LINE, "#")
        for (length in 2..5) {
            add(ShapeFamily.LINE, "#".repeat(length))
            add(ShapeFamily.LINE, *Array(length) { "#" })
        }

        add(ShapeFamily.SQUARE, "##", "##")
        add(ShapeFamily.SQUARE, "###", "###", "###")

        add(ShapeFamily.RECTANGLE, "###", "###")
        add(ShapeFamily.RECTANGLE, "##", "##", "##")

        add(ShapeFamily.L, "#.", "#.", "##")
        add(ShapeFamily.L, "###", "#..")
        add(ShapeFamily.L, "##", ".#", ".#")
        add(ShapeFamily.L, "..#", "###")

        add(ShapeFamily.J, ".#", ".#", "##")
        add(ShapeFamily.J, "#..", "###")
        add(ShapeFamily.J, "##", "#.", "#.")
        add(ShapeFamily.J, "###", "..#")

        add(ShapeFamily.T, "###", ".#.")
        add(ShapeFamily.T, ".#", "##", ".#")
        add(ShapeFamily.T, ".#.", "###")
        add(ShapeFamily.T, "#.", "##", "#.")

        add(ShapeFamily.S, ".##", "##.")
        add(ShapeFamily.S, "#.", "##", ".#")

        add(ShapeFamily.Z, "##.", ".##")
        add(ShapeFamily.Z, ".#", "##", "#.")

        add(ShapeFamily.SMALL_CORNER, "##", "#.")
        add(ShapeFamily.SMALL_CORNER, "##", ".#")
        add(ShapeFamily.SMALL_CORNER, "#.", "##")
        add(ShapeFamily.SMALL_CORNER, ".#", "##")

        add(ShapeFamily.LARGE_CORNER, "###", "#..", "#..")
        add(ShapeFamily.LARGE_CORNER, "###", "..#", "..#")
        add(ShapeFamily.LARGE_CORNER, "#..", "#..", "###")
        add(ShapeFamily.LARGE_CORNER, "..#", "..#", "###")

        add(ShapeFamily.DIAGONAL, "#.", ".#")
        add(ShapeFamily.DIAGONAL, ".#", "#.")
        add(ShapeFamily.DIAGONAL, "#..", ".#.", "..#")
        add(ShapeFamily.DIAGONAL, "..#", ".#.", "#..")
    }
}
