package app.blockgrid

import app.blockgrid.core.Shapes
import app.blockgrid.ui.game.GameLayout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GameLayoutTest {
    /** Width and height in dp: small phones, tall phones, foldables, tablets, both orientations. */
    private val screens = listOf(
        320 to 480, 360 to 640, 360 to 800, 412 to 915, 412 to 1004, 600 to 960, 673 to 841, 800 to 1280,
        480 to 320, 640 to 360, 915 to 412, 841 to 673, 1280 to 800, 700 to 680,
    )

    private fun forEachLayout(check: (String, GameLayout) -> Unit) {
        for ((w, h) in screens) for (density in listOf(1.5f, 2.625f, 3.5f)) {
            val l = GameLayout.compute(w * density, h * density, density, insetTop = 24 * density, insetBottom = 24 * density)
            check("$w×$h @$density", l)
        }
    }

    @Test fun `board, header and tray stay on screen and apart`() = forEachLayout { name, l ->
        val d = l.density
        assertTrue(name, l.cell >= 22 * d)
        assertTrue(name, l.boardLeft >= 0 && l.boardLeft + l.boardSize <= l.width)
        assertTrue(name, l.headerTop >= 24 * d && l.boardBottom <= l.height - 24 * d)
        assertTrue(name, l.trayTop + l.trayHeight <= l.height - 24 * d + 1)
        assertTrue(name, l.trayLeft + l.trayWidth <= l.width)
        val besides = l.trayLeft >= l.boardLeft + l.boardSize
        assertTrue(name, besides || l.trayTop >= l.boardBottom)
        assertTrue(name, besides || l.headerTop + l.headerHeight <= l.boardTop + 1)
    }

    @Test fun `every piece fits its tray slot`() = forEachLayout { name, l ->
        for (shape in Shapes.all) {
            assertTrue("$name $shape", shape.cols * l.cell * l.trayScale <= l.slotWidth)
            assertTrue("$name $shape", shape.rows * l.cell * l.trayScale <= l.trayHeight)
        }
    }

    @Test fun `a finger can reach every row with every piece and never hides it`() = forEachLayout { name, l ->
        for (shape in Shapes.all) {
            val lowest = l.hoverCenterY(shape, l.reachBottom) + shape.rows * l.cell / 2
            assertTrue("$name $shape bottom", lowest >= l.boardBottom - l.cell * 0.4f)
            var previous = Float.NEGATIVE_INFINITY
            var y = 0f
            while (y <= l.reachBottom) {
                val center = l.hoverCenterY(shape, y)
                assertTrue("$name $shape moves with the finger", center > previous)
                previous = center
                y += 7f
            }
            val top = l.hoverCenterY(shape, 0f) - shape.rows * l.cell / 2
            assertTrue("$name $shape top", top <= l.boardTop)
        }
    }

    @Test fun `touches map to slots`() {
        val l = GameLayout.compute(1080f, 2400f, 2.625f)
        for (i in 0..2) assertEquals(i, l.slotAt(l.slotCenterX(i), l.trayCenterY))
        assertNull(l.slotAt(l.slotCenterX(1), l.boardTop))
    }
}
