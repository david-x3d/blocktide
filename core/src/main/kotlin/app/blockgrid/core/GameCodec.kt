package app.blockgrid.core

/** Compact, versioned text format for saved games. */
object GameCodec {
    private const val VERSION = "2"

    /** Up to app version 1.0.4: the same without the last two fields. */
    private const val VERSION_1 = "1"
    private const val FIELDS_1 = 16
    private const val FIELDS = 18
    private const val SEPARATOR = ';'

    fun encode(state: GameState): String = listOf(
        VERSION,
        state.board.bits, state.colors.plane0, state.colors.plane1, state.colors.plane2,
        state.tray.joinToString(",") { p -> p?.let { "${it.shape.id}:${it.color}" } ?: "-" },
        state.score, state.combo, state.idleMoves, state.moves, state.lines, state.bestCombo,
        state.bestAtStart, state.seed, state.paletteStep, state.nextPaletteAt,
        if (state.undoUsed) 1 else 0, if (state.zen) 1 else 0,
    ).joinToString(SEPARATOR.toString())

    /** Returns `null` for anything that is not a complete, consistent saved game. */
    fun decode(text: String): GameState? = try {
        parse(text.split(SEPARATOR))
    } catch (_: IllegalArgumentException) {
        null
    }

    private fun parse(f: List<String>): GameState? {
        val current = f[0] == VERSION
        if (!current && f[0] != VERSION_1) return null
        if (f.size != if (current) FIELDS else FIELDS_1) return null
        val tray = f[5].split(',').map { slot ->
            if (slot == "-") return@map null
            val (id, color) = slot.split(':').also { require(it.size == 2) }
            Piece(requireNotNull(Shapes.all.getOrNull(id.toInt())), color.toInt())
        }
        val state = GameState(
            board = Board(f[1].toLong()),
            colors = CellColors(f[2].toLong(), f[3].toLong(), f[4].toLong()),
            tray = tray,
            score = f[6].toLong(), combo = f[7].toInt(), idleMoves = f[8].toInt(),
            moves = f[9].toInt(), lines = f[10].toInt(), bestCombo = f[11].toInt(),
            bestAtStart = f[12].toLong(), seed = f[13].toInt(),
            paletteStep = f[14].toInt(), nextPaletteAt = f[15].toLong(),
            undoUsed = current && flag(f[16]), zen = current && flag(f[17]),
        )
        return state.takeIf { it.isConsistent() }
    }

    private fun flag(text: String): Boolean {
        require(text == "0" || text == "1")
        return text == "1"
    }

    private fun GameState.isConsistent(): Boolean {
        val c = colors
        return board.fullLinesMask() == 0L &&
            (c.plane0 or c.plane1 or c.plane2) and board.bits.inv() == 0L &&
            c.plane0 and c.plane1 and c.plane2 == 0L && // color 7 does not exist
            score >= 0 && bestAtStart >= 0 && combo >= 0 && moves >= 0 && lines >= 0 &&
            bestCombo >= combo && idleMoves in 0 until GameRules.COMBO_GRACE_MOVES &&
            paletteStep in 0..moves && nextPaletteAt > score
    }
}
