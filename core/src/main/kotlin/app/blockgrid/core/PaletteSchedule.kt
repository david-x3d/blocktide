package app.blockgrid.core

import kotlin.random.Random

/**
 * Decides which color palette a game shows and when the next one is due.
 * Fully determined by the game's seed, so a resumed game keeps its colors.
 */
object PaletteSchedule {
    /** Palette 0 is the opening palette; the others rotate in. */
    const val COUNT = 24
    const val MIN_GAP = 5_000
    const val MAX_GAP = 8_000

    /** Points between palette change number [step] and the one after it. */
    fun gap(seed: Int, step: Int): Int =
        Random(seed * 31 + step).nextInt(MIN_GAP, MAX_GAP + 1)

    /** Palette after [step] changes. Every palette appears once per round, never twice in a row. */
    fun paletteAt(seed: Int, step: Int): Int {
        if (step == 0) return 0
        val position = step - 1
        val round = order(seed, position / COUNT)
        return round[position % COUNT]
    }

    private fun order(seed: Int, round: Int): List<Int> {
        var previousLast = 0
        var result = emptyList<Int>()
        for (r in 0..round) {
            val shuffled = (0 until COUNT).shuffled(Random(seed + r * 7_919))
            result = if (shuffled.first() == previousLast) shuffled.drop(1) + shuffled.first() else shuffled
            previousLast = result.last()
        }
        return result
    }
}
