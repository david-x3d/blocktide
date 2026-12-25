package app.blockgrid.core

/** Everything the UI needs to know about one successful move. */
data class MoveResult(
    val before: GameState,
    val after: GameState,
    val slot: Int,
    val piece: Piece,
    val row: Int,
    val col: Int,
    val placedMask: Long,
    /** Bitmasks of the cleared rows and columns. */
    val clearedRows: Int,
    val clearedCols: Int,
    /** Colors after placing, before clearing. */
    val colorsBeforeClear: CellColors,
    val placedPoints: Int,
    val linePoints: Long,
    /** Extra points for leaving the board completely empty. */
    val emptyBoardPoints: Int,
) {
    val lines: Int get() = clearedRows.countOneBits() + clearedCols.countOneBits()
    val clearedMask: Long get() = Board.linesMask(clearedRows, clearedCols)
    val points: Long get() = placedPoints + linePoints + emptyBoardPoints
    val isNewRecord: Boolean
        get() = before.bestAtStart > 0 && !before.beatsRecord && after.beatsRecord
    val paletteChanged: Boolean get() = before.paletteStep != after.paletteStep
}

object GameRules {
    /** A combo ends after this many consecutive moves without a clear. */
    const val COMBO_GRACE_MOVES = 3
    const val EMPTY_BOARD_POINTS = 300

    /** The empty board bonus starts with this set, because the first ones make it too easy. */
    const val EMPTY_BOARD_FROM_SET = 6

    /** One line is worth 10, two or more at once 10 x lines x (lines - 1); the combo multiplies that. */
    fun linePoints(lines: Int, combo: Int): Long = when {
        lines <= 0 -> 0L
        lines == 1 -> 10L * combo
        else -> 10L * lines * (lines - 1) * combo
    }

    /** Places the piece in [slot] at ([row], [col]), or returns `null` if that is not allowed. */
    fun place(state: GameState, slot: Int, row: Int, col: Int): MoveResult? {
        val piece = state.tray.getOrNull(slot) ?: return null
        if (!state.board.fits(piece.shape, row, col)) return null

        val placedMask = piece.shape.maskAt(row, col)
        val filled = state.board.with(placedMask)
        val rows = filled.fullRows()
        val cols = filled.fullCols()
        val lines = rows.countOneBits() + cols.countOneBits()
        val board = filled.resolved()
        val colors = state.colors.painted(placedMask, piece.color)

        val combo: Int
        val idleMoves: Int
        if (lines > 0) {
            combo = state.combo + 1
            idleMoves = 0
        } else if (state.combo > 0 && state.idleMoves + 1 < COMBO_GRACE_MOVES) {
            combo = state.combo
            idleMoves = state.idleMoves + 1
        } else {
            combo = 0
            idleMoves = 0
        }

        val linePoints = linePoints(lines, combo)
        val set = state.moves / GameState.TRAY_SIZE + 1
        val emptyBoardPoints = if (board.isEmpty && set >= EMPTY_BOARD_FROM_SET) EMPTY_BOARD_POINTS else 0
        val score = state.score + piece.shape.cellCount + linePoints + emptyBoardPoints
        val paletteDue = score >= state.nextPaletteAt
        val paletteStep = if (paletteDue) state.paletteStep + 1 else state.paletteStep

        val after = state.copy(
            board = board,
            colors = colors.keeping(board.bits),
            tray = state.tray.mapIndexed { i, p -> if (i == slot) null else p },
            score = score,
            combo = combo,
            idleMoves = idleMoves,
            moves = state.moves + 1,
            lines = state.lines + lines,
            bestCombo = maxOf(state.bestCombo, combo),
            paletteStep = paletteStep,
            nextPaletteAt = if (paletteDue) {
                score + PaletteSchedule.gap(state.seed, paletteStep)
            } else {
                state.nextPaletteAt
            },
        )
        return MoveResult(
            before = state, after = after, slot = slot, piece = piece, row = row, col = col,
            placedMask = placedMask, clearedRows = rows, clearedCols = cols,
            colorsBeforeClear = colors, placedPoints = piece.shape.cellCount, linePoints = linePoints,
            emptyBoardPoints = emptyBoardPoints,
        )
    }
}
