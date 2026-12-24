package app.blockgrid.ui.game

import app.blockgrid.core.GameState
import app.blockgrid.core.Shape

/** Where everything sits on screen, in pixels. */
data class GameLayout(
    val width: Float,
    val height: Float,
    val density: Float,
    val boardLeft: Float,
    val boardTop: Float,
    val cell: Float,
    val headerLeft: Float,
    val headerTop: Float,
    val headerWidth: Float,
    val headerHeight: Float,
    val trayLeft: Float,
    val trayTop: Float,
    val trayWidth: Float,
    val trayHeight: Float,
    /** Size of tray pieces relative to board size. */
    val trayScale: Float,
    /** Lowest point a finger can comfortably reach. */
    val reachBottom: Float,
) {
    val boardSize: Float get() = cell * 8
    val boardBottom: Float get() = boardTop + boardSize
    val slotWidth: Float get() = trayWidth / GameState.TRAY_SIZE
    val trayCenterY: Float get() = trayTop + trayHeight / 2

    fun slotCenterX(slot: Int): Float = trayLeft + slotWidth * (slot + 0.5f)

    /** The slot under a touch. The whole tray strip reacts, not only the piece itself. */
    fun slotAt(x: Float, y: Float): Int? {
        val margin = 20 * density
        if (y < trayTop - margin || y > trayTop + trayHeight + margin) return null
        if (x < trayLeft - margin || x > trayLeft + trayWidth + margin) return null
        return ((x - trayLeft) / slotWidth).toInt().coerceIn(0, GameState.TRAY_SIZE - 1)
    }

    /**
     * Vertical center for a held [shape] so that it floats visibly above the finger. If the board
     * reaches so far down that its last rows would be out of reach, the piece moves a bit faster
     * than the finger near the bottom.
     */
    fun hoverCenterY(shape: Shape, fingerY: Float): Float {
        val gap = 60 * density
        val natural = fingerY - gap
        val lowest = reachBottom - gap
        val start = boardBottom - 4 * cell
        val bottom = if (lowest >= boardBottom || natural <= start || lowest <= start) {
            natural
        } else {
            start + (natural - start) * (boardBottom - start) / (lowest - start)
        }
        return bottom - shape.rows * cell / 2
    }

    companion object {
        fun compute(
            width: Float,
            height: Float,
            density: Float,
            insetLeft: Float = 0f,
            insetTop: Float = 0f,
            insetRight: Float = 0f,
            insetBottom: Float = 0f,
        ): GameLayout {
            fun dp(value: Int) = value * density
            val left = insetLeft + dp(16)
            val right = width - insetRight - dp(16)
            val top = insetTop + dp(4)
            val bottom = height - insetBottom - dp(12)
            val w = (right - left).coerceAtLeast(1f)
            val h = (bottom - top).coerceAtLeast(1f)

            if (w > h * 1.15f) {
                // Landscape: board on the left, score and pieces next to it.
                val board = minOf(h - dp(12), w * 0.56f, dp(680))
                val cell = board / 8
                val gap = dp(24)
                val group = minOf(w, board + gap + maxOf(board * 0.95f, dp(320)))
                val boardLeft = left + (w - group) / 2
                val sideLeft = boardLeft + board + gap
                val sideWidth = group - board - gap
                val boardTop = top + (h - board) / 2
                val header = minOf(dp(190), board * 0.48f)
                val scale = minOf(0.55f, sideWidth / 3 / (cell * 5.4f))
                return GameLayout(
                    width, height, density, boardLeft, boardTop, cell,
                    sideLeft, boardTop, sideWidth, header,
                    sideLeft, boardTop + header + dp(8), sideWidth, board - header - dp(8), scale, height - dp(20),
                )
            }

            val header = (h * 0.21f).coerceIn(dp(116), dp(190))
            val gap = dp(20)
            // The tray needs room for a line of five at half size.
            val board = minOf(w, dp(680), (h - header - gap) / (1f + 2.9f / 8f))
            val cell = board / 8
            val tray = cell * 2.9f
            val spare = (h - header - gap - board - tray).coerceAtLeast(0f)
            val boardLeft = (left + right - board) / 2
            val boardTop = top + header + spare * 0.22f
            return GameLayout(
                width, height, density, boardLeft, boardTop, cell,
                boardLeft, top + spare * 0.08f, board, header,
                boardLeft, boardTop + board + gap + spare * 0.25f, board, tray, 0.5f, height - dp(20),
            )
        }
    }
}
