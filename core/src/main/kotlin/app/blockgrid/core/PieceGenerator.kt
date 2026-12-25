package app.blockgrid.core

import kotlin.math.ln
import kotlin.random.Random

/** What a generator may look at besides the board. */
data class DealContext(val score: Long = 0, val moves: Int = 0, val previous: List<Shape> = emptyList())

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
 * Sets are planned rather than thrown together. They follow a rhythm of building up, clearing big
 * and being challenged, see [Mood]. Each set is the best of several drafts for its purpose. Sets
 * rarely repeat what was just on offer, and later in a game challenges become more frequent and the
 * tiny pieces that fit everywhere scarce. The highscore plays no part in any of this.
 */
object FairGenerator : PieceGenerator {
    internal enum class Mood(val lineBonus: Double, val snugBonus: Double, val drafts: Int) {
        /** Snug pieces that leave several lines almost complete. */
        BUILD(0.5, 1.6, 5),
        /** Played well, this set clears several lines at once. */
        PAYOFF(4.0, 0.8, 10),
        /** Bulky pieces with few places to go. */
        CHALLENGE(0.0, 0.0, 2),
        /** A way out of a crowded board. */
        RESCUE(6.0, 1.0, 8),
    }

    override fun next(board: Board, random: Random, context: DealContext): List<Piece> {
        val mood = mood(board, random, context.moves)
        var best = draft(board, random, context, mood)
        repeat(mood.drafts - 1) {
            val other = draft(board, random, context, mood)
            if (other.value > best.value) best = other
        }
        return best.shapes.shuffled(random).colored(random)
    }

    internal fun mood(board: Board, random: Random, moves: Int): Mood {
        // Grows from 0 to 1 over the first 150 moves.
        val progress = (moves / 150.0).coerceAtMost(1.0)
        if (board.filledCount >= CROWDED && random.nextDouble() < 0.6 - 0.2 * progress) return Mood.RESCUE
        // Now and then the rhythm skips a beat, so it is felt but cannot be counted.
        val beat = moves / GameState.TRAY_SIZE + if (random.nextInt(5) == 0) 1 else 0
        return when (beat % 4) {
            1 -> Mood.PAYOFF
            3 -> Mood.CHALLENGE
            else -> if (random.nextDouble() < 0.3 * progress) Mood.CHALLENGE else Mood.BUILD
        }
    }

    private class Draft(val shapes: List<Shape>, val value: Double)

    private fun draft(board: Board, random: Random, context: DealContext, mood: Mood): Draft {
        val chosen = ArrayList<Shape>(GameState.TRAY_SIZE)
        var current = board
        var payoff = 0
        var choices = 0.0
        repeat(GameState.TRAY_SIZE) {
            // At most one shape of the last set may come back right away.
            val repeated = chosen.any { it in context.previous }
            val options = Shapes.all.mapNotNull { shape -> optionFor(current, shape, mood, chosen, context) }
            val fresh = if (repeated) options.filter { it.shape !in context.previous } else options
            val option = pick(fresh.ifEmpty { options }, random)
            chosen += option.shape
            choices += ln(option.positions.size.toDouble())
            val next = play(current, option, random)
            val lines = (current.filledCount + option.shape.cellCount - next.filledCount + 7) / 8
            payoff += lines * lines
            current = next
        }
        val mess = openEdges(current.bits)
        val cells = chosen.sumOf { it.cellCount }
        val value = when (mood) {
            Mood.BUILD -> 4.0 * almostFull(current) - mess / 2.0
            Mood.PAYOFF -> 6.0 * payoff - mess / 3.0 + if (current == Board.EMPTY) 20 else 0
            Mood.CHALLENGE -> cells - 2.0 * choices
            Mood.RESCUE -> 6.0 * payoff - current.filledCount - mess / 2.0
        }
        return Draft(chosen, value)
    }

    /** Rows and columns with one or two gaps left. */
    private fun almostFull(board: Board): Int = (0 until Board.SIZE).count {
        (board.bits and Board.rowMask(it)).countOneBits() >= 6
    } + (0 until Board.SIZE).count { (board.bits and Board.colMask(it)).countOneBits() >= 6 }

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
    private const val CROWDED = 33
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
