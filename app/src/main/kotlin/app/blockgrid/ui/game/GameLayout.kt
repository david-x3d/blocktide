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
     * Where the center of a piece goes when it is picked up: straight up from its slot to the lower
     * edge of the board, or higher if the finger at [touchY] would hide it.
     */
    fun liftCenterY(shape: Shape, touchY: Float): Float =
        minOf(boardBottom, touchY - LIFT_GAP * density - shape.rows * cell / 2)

    /** Usually the slot center; a touch beside the piece brings it closer to the finger. */
    fun liftCenterX(shape: Shape, slot: Int, touchX: Float): Float {
        val center = slotCenterX(slot)
        val halfPiece = shape.cols * cell * trayScale / 2
        val offset = touchX - center
        return center + offset - offset.coerceIn(-halfPiece, halfPiece)
    }

    companion object {
        /** How far a held piece moves per finger movement; 1 follows the finger exactly. */
        const val DRAG_RATIO = 1f

        /** Space in dp between the finger and a piece above it. */
        private const val LIFT_GAP = 28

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
                // Below the board stays room for the finger while the piece above it is in the last row.
                val room = minOf(bottom, height - dp(LIFT_GAP + 20)) - top
                val board = minOf(room - dp(12), w * 0.56f, dp(680))
                val cell = board / 8
                val gap = dp(24)
                val group = minOf(w, board + gap + maxOf(board * 0.95f, dp(320)))
                val boardLeft = left + (w - group) / 2
                val sideLeft = boardLeft + board + gap
                val sideWidth = group - board - gap
                val boardTop = top + (room - board) / 2
                val header = minOf(dp(190), board * 0.48f)
                val scale = minOf(0.55f, sideWidth / 3 / (cell * 5.4f))
                return GameLayout(
                    width, height, density, boardLeft, boardTop, cell,
                    sideLeft, boardTop, sideWidth, header,
                    sideLeft, boardTop + header + dp(8), sideWidth, board - header - dp(8), scale,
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
                boardLeft, boardTop + board + gap + spare * 0.25f, board, tray, 0.5f,
            )
        }
    }
}
