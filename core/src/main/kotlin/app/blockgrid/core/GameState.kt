package app.blockgrid.core

/** Complete, immutable state of one game. */
data class GameState(
    val board: Board = Board.EMPTY,
    val colors: CellColors = CellColors(),
    /** Always [TRAY_SIZE] slots; `null` marks a piece that was already placed. */
    val tray: List<Piece?> = EMPTY_TRAY,
    val score: Long = 0,
    val combo: Int = 0,
    /** Moves since the last clear; only meaningful while [combo] > 0. */
    val idleMoves: Int = 0,
    val moves: Int = 0,
    val lines: Int = 0,
    val bestCombo: Int = 0,
    /** Highscore when this game began. */
    val bestAtStart: Long = 0,
    val seed: Int = 0,
    val paletteStep: Int = 0,
    val nextPaletteAt: Long = PaletteSchedule.gap(seed, 0).toLong(),
    /** Each game allows taking back one move. */
    val undoUsed: Boolean = false,
    /** A zen game never ends, see [GameRules.breathe]. */
    val zen: Boolean = false,
) {
    init {
        require(tray.size == TRAY_SIZE)
    }

    val needsTray: Boolean get() = tray.all { it == null }

    /** True once pieces are available and none of them fits. An empty tray is never game over. */
    val isGameOver: Boolean
        get() = !needsTray && tray.none { it != null && board.fitsAnywhere(it.shape) }

    val palette: Int get() = PaletteSchedule.paletteAt(seed, paletteStep)

    val beatsRecord: Boolean get() = score > bestAtStart

    fun withTray(pieces: List<Piece>): GameState {
        require(pieces.size == TRAY_SIZE)
        check(needsTray) { "tray still holds pieces" }
        return copy(tray = pieces)
    }

    companion object {
        const val TRAY_SIZE = 3
        val EMPTY_TRAY: List<Piece?> = List(TRAY_SIZE) { null }
    }
}
