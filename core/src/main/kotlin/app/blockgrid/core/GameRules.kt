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
) {
    val lines: Int get() = clearedRows.countOneBits() + clearedCols.countOneBits()
    val clearedMask: Long get() = Board.linesMask(clearedRows, clearedCols)
    val points: Long get() = placedPoints + linePoints
    val isNewRecord: Boolean
        get() = before.bestAtStart > 0 && !before.beatsRecord && after.beatsRecord
    val paletteChanged: Boolean get() = before.paletteStep != after.paletteStep
}

/** Zen mode making room: [cleared] cells left the board without any points. */
data class Breather(val before: GameState, val after: GameState, val cleared: Long)

object GameRules {
    /** Smallest number of neighbouring rows or columns that zen mode clears at once. */
    const val BREATHER_LINES = 3

    /** A combo ends after this many consecutive moves without a clear. */
    const val COMBO_GRACE_MOVES = 3
    const val POINTS_PER_LINE = 100L

    fun linePoints(lines: Int, combo: Int): Long = POINTS_PER_LINE * lines * lines * combo

    /**
     * The state to return to when the move from [before] to [after] is taken back, or `null` if that
     * is not possible. Everything comes back as it was, except that the one undo is now used up.
     */
    fun undo(before: GameState, after: GameState): GameState? =
        if (after.undoUsed || before.undoUsed || before.moves + 1 != after.moves) null else before.copy(undoUsed = true)

    /**
     * Where another game would be over, a zen game takes a deep breath: a band of neighbouring rows
     * or columns empties, as narrow as possible but wide enough for every piece that is left, and
     * among those the one with the most blocks. Score and combo stay as they are.
     */
    fun breathe(state: GameState): Breather? {
        if (!state.zen || !state.isGameOver) return null
        val shapes = state.tray.mapNotNull { it?.shape }
        for (width in BREATHER_LINES..Board.SIZE) {
            val band = (1 shl width) - 1
            val best = (0..Board.SIZE - width)
                .flatMap { listOf(Board.linesMask(band shl it, 0), Board.linesMask(0, band shl it)) }
                .filter { mask -> Board(state.board.bits and mask.inv()).let { board -> shapes.all(board::fitsAnywhere) } }
                .maxByOrNull { (state.board.bits and it).countOneBits() } ?: continue
            val board = Board(state.board.bits and best.inv())
            return Breather(state, state.copy(board = board, colors = state.colors.keeping(board.bits)), state.board.bits and best)
        }
        return null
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

        val linePoints = if (lines > 0) linePoints(lines, combo) else 0L
        val score = state.score + piece.shape.cellCount + linePoints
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
        )
    }
}
