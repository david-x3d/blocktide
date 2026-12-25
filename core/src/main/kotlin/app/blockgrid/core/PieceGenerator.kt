package app.blockgrid.core

import kotlin.random.Random

/** What a generator may look at besides the board. */
data class DealContext(val score: Long = 0, val previous: List<Shape> = emptyList())

/** Produces the next set of [GameState.TRAY_SIZE] pieces. */
interface PieceGenerator {
    fun next(board: Board, random: Random, context: DealContext = DealContext()): List<Piece>

    companion object {
        fun of(fair: Boolean): PieceGenerator = if (fair) FairGenerator else RandomGenerator
    }
}

/** Pure chance: every shape is equally likely, no look at the board. */
object RandomGenerator : PieceGenerator {
    override fun next(board: Board, random: Random, context: DealContext): List<Piece> =
        List(GameState.TRAY_SIZE) { Shapes.all[random.nextInt(Shapes.all.size)] }.colored(random)
}

/**
 * Builds a set by playing it: each shape is drawn from those that fit the current board, placed,
 * and full lines are resolved before the next one is drawn. That sequence is the proof that the set
 * can be placed in at least one order. It always succeeds, because a resolved board has at least one
 * empty cell in each row and the single block is always a candidate.
 *
 * Not every set is equally kind, see [Mood]. Sets rarely repeat what was just on offer, and later in
 * a game the tiny pieces that fit everywhere become scarce.
 */
object FairGenerator : PieceGenerator {
    /** How much a set is on the player's side. */
    internal enum class Mood(val lineBonus: Double, val snugBonus: Double, val drafts: Int) {
        /** Any solvable set. */
        FREE(0.6, 0.0, 1),
        /** Pieces that close gaps and complete lines come up more often. */
        FITTING(3.0, 1.2, 1),
        /** The best of several drafts: multi-line clears and nearly empty boards become possible. */
        GIFT(6.0, 1.0, 10),
    }

    override fun next(board: Board, random: Random, context: DealContext): List<Piece> {
        val mood = mood(board, random)
        var best = draft(board, random, context, mood)
        repeat(mood.drafts - 1) {
            val other = draft(board, random, context, mood)
            if (other.value > best.value) best = other
        }
        return best.shapes.shuffled(random).colored(random)
    }

    /** Help is always possible and gets more likely the tighter the board is. */
    internal fun mood(board: Board, random: Random): Mood {
        val crowded = ((board.filledCount - 20) / 24.0).coerceIn(0.0, 1.0)
        val gift = 0.14 + 0.2 * crowded
        val ticket = random.nextDouble()
        return when {
            ticket < gift -> Mood.GIFT
            ticket < gift + 0.36 -> Mood.FITTING
            else -> Mood.FREE
        }
    }

    private class Draft(val shapes: List<Shape>, val value: Int)

    private fun draft(board: Board, random: Random, context: DealContext, mood: Mood): Draft {
        val chosen = ArrayList<Shape>(GameState.TRAY_SIZE)
        var current = board
        var value = 0
        repeat(GameState.TRAY_SIZE) {
            // At most one shape of the last set may come back right away.
            val repeated = chosen.any { it in context.previous }
            val options = Shapes.all.mapNotNull { shape -> optionFor(current, shape, mood, chosen, context) }
            val fresh = if (repeated) options.filter { it.shape !in context.previous } else options
            val option = pick(fresh.ifEmpty { options }, random)
            chosen += option.shape
            val next = play(current, option, random)
            val lines = (current.filledCount + option.shape.cellCount - next.filledCount + 7) / 8
            value += lines * lines * 6
            current = next
        }
        value -= current.filledCount + openEdges(current.bits) / 2
        if (current == Board.EMPTY) value += 60
        return Draft(chosen, value)
    }

    private class Option(val shape: Shape, val positions: IntArray, val lineSpots: IntArray, val weight: Double)

    private fun optionFor(board: Board, shape: Shape, mood: Mood, chosen: List<Shape>, context: DealContext): Option? {
        val positions = IntArray(Board.CELLS)
        val lineSpots = IntArray(Board.CELLS)
        var count = 0
        var lineCount = 0
        var maxLines = 0
        var snugness = 0.0
        val edges = openEdges(board.bits)
        for (row in 0..Board.SIZE - shape.rows) {
            for (col in 0..Board.SIZE - shape.cols) {
                val mask = shape.maskAt(row, col)
                if (board.bits and mask != 0L) continue
                val position = row * Board.SIZE + col
                positions[count++] = position
                val filled = board.with(mask)
                val lines = filled.fullRows().countOneBits() + filled.fullCols().countOneBits()
                if (mood.snugBonus > 0) {
                    // 1 when every side of the piece touches blocks or walls, 0 in the open.
                    val fit = 0.5 - (openEdges(filled.bits) - edges) / (2.0 * shape.perimeter)
                    if (fit > snugness) snugness = fit
                }
                if (lines > maxLines) {
                    maxLines = lines
                    lineCount = 0
                }
                if (lines > 0 && lines == maxLines) lineSpots[lineCount++] = position
            }
        }
        if (count == 0) return null

        var weight = baseWeight(shape)
        if (maxLines > 0) weight *= 1.0 + mood.lineBonus * maxLines
        weight *= 1.0 + mood.snugBonus * snugness * snugness * shape.cellCount
        if (shape in chosen) weight *= REPEAT_FACTOR
        if (shape in context.previous) weight *= REPEAT_FACTOR
        if (shape.cellCount <= 2 && context.score >= TINY_LIMIT_SCORE) weight *= TINY_FACTOR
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
            ShapeFamily.DIAGONAL -> 0.6
        }
    }

    /** From this score on, pieces of one or two cells are rare. */
    const val TINY_LIMIT_SCORE = 2_000L
    private const val TINY_FACTOR = 0.25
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
