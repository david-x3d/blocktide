package app.blockgrid.core

import kotlin.random.Random

/** Produces the next set of [GameState.TRAY_SIZE] pieces. */
fun interface PieceGenerator {
    fun next(board: Board, random: Random): List<Piece>

    companion object {
        fun of(fair: Boolean): PieceGenerator = if (fair) FairGenerator else RandomGenerator
    }
}

/** Pure chance: every shape is equally likely, no look at the board. */
object RandomGenerator : PieceGenerator {
    override fun next(board: Board, random: Random): List<Piece> =
        List(GameState.TRAY_SIZE) { Shapes.all[random.nextInt(Shapes.all.size)] }.colored(random)
}

/**
 * Builds a set by playing it: each shape is drawn from those that fit the current board, placed,
 * and full lines are resolved before the next one is drawn. That sequence is the proof that the set
 * can be placed in at least one order. It always succeeds, because a resolved board has at least one
 * empty cell in each row and the single block is always a candidate.
 */
object FairGenerator : PieceGenerator {
    override fun next(board: Board, random: Random): List<Piece> {
        // How generous this set is. Drawn per set, so helpful and tough sets alternate.
        val generosity = random.nextDouble()
        val chosen = ArrayList<Shape>(GameState.TRAY_SIZE)
        var current = board
        repeat(GameState.TRAY_SIZE) {
            val options = Shapes.all.mapNotNull { shape -> optionFor(current, shape, generosity, chosen) }
            val option = pick(options, random)
            chosen += option.shape
            current = play(current, option, random)
        }
        chosen.shuffle(random)
        return chosen.colored(random)
    }

    private class Option(val shape: Shape, val positions: IntArray, val lineSpots: IntArray, val weight: Double)

    private fun optionFor(board: Board, shape: Shape, generosity: Double, chosen: List<Shape>): Option? {
        val positions = IntArray(Board.CELLS)
        val lineSpots = IntArray(Board.CELLS)
        var count = 0
        var lineCount = 0
        var maxLines = 0
        for (row in 0..Board.SIZE - shape.rows) {
            for (col in 0..Board.SIZE - shape.cols) {
                val mask = shape.maskAt(row, col)
                if (board.bits and mask != 0L) continue
                val position = row * Board.SIZE + col
                positions[count++] = position
                val filled = board.with(mask)
                val lines = filled.fullRows().countOneBits() + filled.fullCols().countOneBits()
                if (lines > maxLines) {
                    maxLines = lines
                    lineCount = 0
                }
                if (lines > 0 && lines == maxLines) lineSpots[lineCount++] = position
            }
        }
        if (count == 0) return null

        var weight = baseWeight(shape)
        if (maxLines > 0) weight *= 1.0 + LINE_BONUS * generosity * maxLines
        if (shape in chosen) weight *= REPEAT_FACTOR
        return Option(shape, positions.copyOf(count), lineSpots.copyOf(lineCount), weight)
    }

    private fun pick(options: List<Option>, random: Random): Option {
        var ticket = random.nextDouble() * options.sumOf { it.weight }
        for (option in options) {
            ticket -= option.weight
            if (ticket < 0) return option
        }
        return options.last()
    }

    /** Plays [option] roughly like a sensible player: clear lines if possible, else stay compact. */
    private fun play(board: Board, option: Option, random: Random): Board {
        val pool = if (option.lineSpots.isNotEmpty()) option.lineSpots else option.positions
        var best = board
        var bestOpenEdges = Int.MAX_VALUE
        repeat(minOf(pool.size, PLACEMENT_SAMPLES)) {
            val position = pool[random.nextInt(pool.size)]
            val mask = option.shape.maskAt(position / Board.SIZE, position % Board.SIZE)
            val next = board.with(mask).resolved()
            val edges = openEdges(next.bits)
            if (edges < bestOpenEdges) {
                bestOpenEdges = edges
                best = next
            }
        }
        return best
    }

    /** Borders between filled and empty cells; lower means tidier. */
    internal fun openEdges(bits: Long): Int {
        val horizontal = (bits xor (bits ushr 1)) and NOT_LAST_COL
        val vertical = (bits xor (bits ushr Board.SIZE)) and NOT_LAST_ROW
        return horizontal.countOneBits() + vertical.countOneBits()
    }

    /** Evens out families with many orientations and keeps tiny filler pieces rare. */
    private fun baseWeight(shape: Shape): Double {
        val size = when (shape.cellCount) {
            1 -> 0.35
            2 -> 0.6
            else -> 1.0
        }
        return size * when (shape.family) {
            ShapeFamily.LINE -> 1.0
            ShapeFamily.SQUARE -> 1.8
            ShapeFamily.RECTANGLE -> 1.3
            ShapeFamily.L, ShapeFamily.J, ShapeFamily.T -> 0.6
            ShapeFamily.S, ShapeFamily.Z -> 0.7
            ShapeFamily.SMALL_CORNER, ShapeFamily.LARGE_CORNER -> 0.6
        }
    }

    private const val LINE_BONUS = 3.0
    private const val REPEAT_FACTOR = 0.35
    private const val PLACEMENT_SAMPLES = 8
    private const val NOT_LAST_COL = 0x7F7F7F7F7F7F7F7FL
    private const val NOT_LAST_ROW = 0x00FFFFFFFFFFFFFFL
}

/** Gives the pieces of a set different colors. */
private fun List<Shape>.colored(random: Random): List<Piece> {
    val palette = (0 until CellColors.COUNT).shuffled(random)
    return mapIndexed { i, shape -> Piece(shape, palette[i]) }
}
