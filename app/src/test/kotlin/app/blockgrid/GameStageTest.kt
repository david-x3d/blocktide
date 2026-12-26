package app.blockgrid

import androidx.compose.material3.expressiveLightColorScheme
import app.blockgrid.core.Board
import app.blockgrid.core.Cell
import app.blockgrid.core.GameRules
import app.blockgrid.core.GameState
import app.blockgrid.core.Piece
import app.blockgrid.core.Shapes
import app.blockgrid.ui.game.GameLayout
import app.blockgrid.ui.game.GameStage
import app.blockgrid.ui.theme.GameLooks
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GameStageTest {
    private val layout = GameLayout.compute(1080f, 2400f, 2.625f, insetTop = 80f, insetBottom = 60f)
    private fun shape(text: String) = Shapes.all.single { it.toString() == text }
    private val rowNeedsTwo = Board(0x3FL)

    private fun stage(state: GameState, reduced: Boolean = false) = GameStage().apply {
        reducedMotion = reduced
        resize(this@GameStageTest.layout)
        changeLook(GameLooks.resolve(0, expressiveLightColorScheme(), GameLooks.Mode.LIGHT), false)
        sync(state)
        settle()
    }

    private fun GameStage.settle(limit: Float = 8f): Float {
        var time = 0f
        while (moving && time < limit) { step(1 / 120f); time += 1 / 120f }
        assertFalse("still moving after $limit s", moving)
        return time
    }

    private fun state(vararg pieces: String?, board: Board = Board.EMPTY) =
        GameState(board = board, tray = List(3) { i -> pieces.getOrNull(i)?.let { Piece(shape(it), i) } })

    /** Finger position that hovers [text], picked up at the center of [slot], exactly over a cell. */
    private fun fingerFor(text: String, row: Int, col: Int, slot: Int = 0): Pair<Float, Float> {
        val s = shape(text)
        val x = layout.slotCenterX(slot)
        val y = layout.trayCenterY
        val wantedX = layout.boardLeft + (col + s.cols / 2f) * layout.cell
        val wantedY = layout.boardTop + (row + s.rows / 2f) * layout.cell
        return x + (wantedX - layout.liftCenterX(s, slot, x)) / GameLayout.DRAG_RATIO to
            y + (wantedY - layout.liftCenterY(s, y)) / GameLayout.DRAG_RATIO
    }

    @Test fun `piece grows to board size and floats above the finger`() {
        val stage = stage(state("##/##"))
        val x = layout.slotCenterX(0)
        val y = layout.trayCenterY
        assertTrue(stage.pick(0, x, y))
        assertEquals("no jump on touch", y, stage.centerY(0), 1f)
        repeat(120) { stage.step(1 / 120f) }
        val bottom = stage.centerY(0) + layout.cell
        assertTrue(bottom < y - 25 * layout.density)
        assertEquals(x, stage.centerX(0), 1f)
    }

    @Test fun `the piece moves exactly as far as the finger and without lag`() {
        val stage = stage(state("##/##"))
        stage.pick(0, layout.slotCenterX(0), layout.trayCenterY)
        repeat(240) { stage.step(1 / 120f) }
        val before = stage.centerX(0) to stage.centerY(0)
        stage.drag(layout.slotCenterX(0) + 200, layout.trayCenterY - 400)
        assertEquals(200f, stage.centerX(0) - before.first, 0.5f)
        assertEquals(-400f, stage.centerY(0) - before.second, 0.5f)
    }

    @Test fun `preview shows target and lines before the drop`() {
        val stage = stage(state("##", board = rowNeedsTwo))
        stage.pick(0, layout.slotCenterX(0), layout.trayCenterY)
        assertNull(stage.preview)
        val (x, y) = fingerFor("##", 0, 6)
        stage.drag(x, y)
        assertEquals(Cell(0, 6), stage.preview)
        assertEquals(Board.rowMask(0), stage.previewLines)
        stage.drag(layout.slotCenterX(0), layout.trayCenterY)
        assertNull(stage.preview)
        assertEquals(0L, stage.previewLines)
    }

    @Test fun `a slightly missed drop still lands on the last preview`() {
        val stage = stage(state("#", board = Board(Board.cellMask(4, 4))))
        stage.pick(0, layout.slotCenterX(0), layout.trayCenterY)
        val (x, y) = fingerFor("#", 4, 3)
        stage.drag(x, y)
        assertEquals(Cell(4, 3), stage.preview)
        val (blockedX, blockedY) = fingerFor("#", 4, 4)
        stage.drag(blockedX, blockedY)
        assertEquals(Cell(4, 3), stage.preview)
    }

    @Test fun `a tap or going back to the start never places a piece`() {
        for ((w, h) in listOf(1080f to 2400f, 540f to 960f, 2100f to 3360f, 2400f to 1080f)) {
            val l = GameLayout.compute(w, h, 1.5f)
            for (shape in Shapes.all) {
                val stage = stage(GameState(tray = List(3) { Piece(shape, it) }))
                stage.resize(l)
                for (slot in 0..2) for (y in listOf(l.trayTop, l.trayCenterY, l.trayTop + l.trayHeight)) {
                    val x = l.slotCenterX(slot)
                    assertTrue(stage.pick(slot, x, y))
                    assertNull("$shape", stage.preview)
                    stage.drag(x + 3, y - 3)
                    assertNull("$shape", stage.preview)
                    stage.drag(l.boardLeft + l.boardSize / 2, l.boardTop + l.boardSize / 2)
                    stage.drag(x, y)
                    assertNull("$shape", stage.preview)
                    stage.cancelDrag()
                }
            }
        }
    }

    @Test fun `released piece springs back home`() {
        val stage = stage(state("###"))
        stage.pick(0, layout.slotCenterX(0), layout.trayCenterY)
        repeat(240) { stage.step(1 / 120f) }
        stage.drag(500f, 900f)
        val y = stage.centerY(0)
        assertTrue(stage.cancelDrag())
        assertEquals("starts where it was let go", y, stage.centerY(0), 0.5f)
        stage.settle()
        assertEquals(layout.slotCenterX(0), stage.centerX(0), 0.01f)
        assertEquals(layout.trayCenterY, stage.centerY(0), 0.01f)
    }

    @Test fun `pieces that fit nowhere are greyed out after every move and recover`() {
        // Only the last two cells of row 0 are free, and closing them clears that row.
        val board = Board((0xFFL shl 8).let { rows -> (1..7).fold(0x3FL) { all, r -> all or (rows shl (8 * (r - 1)) and Board.cellMask(r, r).inv()) } })
        val start = state("##", "###", "#", board = board)
        val stage = stage(start)
        assertEquals(listOf(0f, 1f, 0f), stage.slots.map { it.dim.value })
        val result = GameRules.place(start, 0, 0, 6)!!
        stage.placed(result)
        assertEquals("starts at once, before the next state arrives", 0f, stage.slots[1].dim.target)
        stage.sync(result.after)
        stage.settle()
        assertEquals(0f, stage.slots[1].dim.value)
    }

    @Test fun `next piece can be picked while blocks are still flying`() {
        val start = state("##", "###", board = rowNeedsTwo)
        val stage = stage(start)
        val (x, y) = fingerFor("##", 0, 6)
        stage.pick(0, layout.slotCenterX(0), layout.trayCenterY)
        stage.drag(x, y)
        val result = GameRules.place(start, 0, 0, 6)!!
        stage.placed(result)
        stage.sync(result.after)
        assertEquals(8, stage.flyers.count { it.active })
        assertTrue(stage.pick(1, layout.slotCenterX(1), layout.trayCenterY))
        val (x2, y2) = fingerFor("###", 0, 0, slot = 1)
        stage.drag(x2, y2)
        assertEquals("the cleared row is free at once", Cell(0, 0), stage.preview)
    }

    @Test fun `blocks leave one after another from the drop point and everything comes to rest`() {
        val start = state("##", board = rowNeedsTwo)
        val stage = stage(start)
        stage.placed(GameRules.place(start, 0, 0, 6)!!)
        val delays = stage.flyers.filter { it.active }.sortedByDescending { it.homeX }.map { it.delay }
        assertTrue("$delays", delays.drop(1).zipWithNext().all { (near, far) -> far > near })
        repeat(24) { stage.step(1 / 120f) }
        assertTrue(stage.particles.count > 0)
        val time = stage.settle()
        assertTrue("effects took $time s", time < 2f)
        assertEquals(0, stage.particles.count)
    }

    @Test fun `reduced motion has no particles, shake or confetti`() {
        val start = state("##", board = rowNeedsTwo).copy(combo = 6)
        val stage = stage(start, reduced = true)
        stage.placed(GameRules.place(start, 0, 0, 6)!!)
        stage.celebrate()
        repeat(60) {
            stage.step(1 / 120f)
            assertEquals(0, stage.particles.count)
            assertEquals(0f, stage.shakeX, 0f)
        }
    }

    @Test fun `closing animation fills bottom up, can be skipped and ends`() {
        val stage = stage(state("#"))
        stage.startFill()
        repeat(60) { stage.step(1 / 120f) }
        assertTrue(stage.fillScale(7, 0) > stage.fillScale(0, 0))
        assertFalse(stage.fillDone)
        stage.skipFill()
        repeat(4) { stage.step(1 / 120f) }
        assertTrue(stage.fillDone)
        for (r in 0..7) for (c in 0..7) assertEquals(1f, stage.fillScale(r, c), 0f)
    }

    @Test fun `rotation in the middle of a drag drops the piece back`() {
        val stage = stage(state("#"))
        stage.pick(0, layout.slotCenterX(0), layout.trayCenterY)
        stage.resize(GameLayout.compute(2400f, 1080f, 2.625f))
        assertEquals(-1, stage.heldSlot)
        stage.settle()
    }

    @Test fun `a heavy frame of the animation engine stays far below the 120 Hz budget`() {
        val stage = stage(state("#"))
        fun load() = repeat(1_200 - stage.particles.count) { stage.particles.burst(500f, 500f, 1, it % 7, 120f, confetti = true) }
        repeat(400) { load(); stage.step(1 / 120f) }
        val start = System.nanoTime()
        repeat(400) { load(); stage.step(1 / 120f); stage.particles.forEachBatch(40f) { _, _, _, _, _, _ -> } }
        val micros = (System.nanoTime() - start) / 400_000
        println("stage step with 1200 particles: $micros µs")
        assertTrue("$micros µs", micros < 2_000)
    }
}
