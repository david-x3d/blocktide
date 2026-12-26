package app.blockgrid.core

/** Totals over all finished normal games, plus the scores of the latest ones. */
data class Statistics(
    val games: Int = 0,
    val totalScore: Long = 0,
    val lines: Long = 0,
    val bestCombo: Int = 0,
    /** The last [HISTORY] scores, oldest first. */
    val scores: List<Long> = emptyList(),
) {
    val averageScore: Long get() = if (games == 0) 0 else totalScore / games

    operator fun plus(game: GameState) = Statistics(
        games = games + 1,
        totalScore = totalScore + game.score,
        lines = lines + game.lines,
        bestCombo = maxOf(bestCombo, game.bestCombo),
        scores = (scores + game.score).takeLast(HISTORY),
    )

    fun encode(): String = listOf(VERSION, games, totalScore, lines, bestCombo, scores.joinToString(",")).joinToString(";")

    companion object {
        const val HISTORY = 50
        private const val VERSION = "1"

        /** Returns `null` for anything that is not a complete, consistent record. */
        fun decode(text: String): Statistics? = try {
            val f = text.split(';')
            if (f.size != 6 || f[0] != VERSION) {
                null
            } else {
                Statistics(
                    f[1].toInt(), f[2].toLong(), f[3].toLong(), f[4].toInt(),
                    if (f[5].isEmpty()) emptyList() else f[5].split(',').map { it.toLong() },
                ).takeIf { it.isConsistent() }
            }
        } catch (_: NumberFormatException) {
            null
        }

        private fun Statistics.isConsistent() =
            games >= 0 && lines >= 0 && bestCombo >= 0 && scores.all { it >= 0 } &&
                scores.size == minOf(games, HISTORY) && totalScore >= scores.sum()
    }
}
