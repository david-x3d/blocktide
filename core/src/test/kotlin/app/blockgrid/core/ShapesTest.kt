package app.blockgrid.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ShapesTest {
    private fun Shape.rotated(): String = (0 until cols).joinToString("/") { r ->
        (0 until rows).joinToString("") { c -> if (has(rows - 1 - c, r)) "#" else "." }
    }

    @Test fun `catalog has the expected number of orientations per family`() {
        val counts = Shapes.all.groupingBy { it.family }.eachCount()
        assertEquals(
            mapOf(
                ShapeFamily.LINE to 9, ShapeFamily.SQUARE to 2, ShapeFamily.RECTANGLE to 2,
                ShapeFamily.L to 4, ShapeFamily.J to 4, ShapeFamily.T to 4,
                ShapeFamily.S to 2, ShapeFamily.Z to 2,
                ShapeFamily.SMALL_CORNER to 4, ShapeFamily.LARGE_CORNER to 4,
                ShapeFamily.DIAGONAL to 4,
            ),
            counts,
        )
    }

    @Test fun `every shape is unique and ids match positions`() {
        assertEquals(Shapes.all.size, Shapes.all.map { it.toString() }.toSet().size)
        Shapes.all.forEachIndexed { i, shape -> assertEquals(i, shape.id) }
    }

    @Test fun `every rotation of every shape stays in its family`() {
        val byPattern = Shapes.all.associateBy { it.toString() }
        for (shape in Shapes.all) assertEquals(shape.family, byPattern[shape.rotated()]?.family)
    }

    @Test fun `L and J are mirror images`() {
        fun Shape.mirrored() = toString().split("/").joinToString("/") { it.reversed() }
        val l = Shapes.all.filter { it.family == ShapeFamily.L }.map { it.mirrored() }.toSet()
        val j = Shapes.all.filter { it.family == ShapeFamily.J }.map { it.toString() }.toSet()
        assertEquals(j, l)
    }

    @Test fun `masks touch the top and left edge`() {
        for (s in Shapes.all) {
            assertTrue((0 until s.cols).any { s.has(0, it) })
            assertTrue((0 until s.rows).any { s.has(it, 0) })
        }
    }
}
