package app.blockgrid.core

/** Goals to unlock once, by reaching [target]. The names are part of the save format. */
enum class Achievement(val target: Int) {
    /** Lines cleared in one game. */
    FIRST_LINE(1),
    /** A row and a column with one piece. */
    CROSS(1),
    /** Lines cleared with one piece. */
    FOUR_LINES(4),
    COMBO_5(5),
    COMBO_10(10),
    /** Clears that left the board empty. */
    CLEAN_BOARD(1),
    /** Points in one game. */
    SCORE_10K(10_000),
    SCORE_50K(50_000),
    /** Palette changes in one game. */
    COLORS(5),
    /** Lines in all normal games together. */
    LINES_500(500),
    /** Finished games. */
    GAMES_25(25),
    /** Lines in one zen game; the only goal zen games count for. */
    ZEN_100(100),
}

/** The best value reached so far for each achievement. Values never go down, so an unlock is final. */
data class Achievements(private val best: Map<Achievement, Int> = emptyMap()) {
    val unlocked: Set<Achievement> get() = Achievement.entries.filterTo(LinkedHashSet(), ::isUnlocked)

    fun progress(achievement: Achievement): Int = best[achievement] ?: 0
    fun isUnlocked(achievement: Achievement): Boolean = progress(achievement) >= achievement.target

    fun raisedTo(reached: Map<Achievement, Long>): Achievements {
        val next = Achievement.entries.associateWith { a ->
            maxOf(progress(a).toLong(), reached[a] ?: 0L).coerceAtMost(a.target.toLong()).toInt()
        }.filterValues { it > 0 }
        return if (next == best) this else Achievements(next)
    }

    fun encode(): String = best.entries.joinToString(",") { (a, value) -> "${a.name}:$value" }

    companion object {
        /** What [state] shows by itself, with the [statistics] of all games before it. */
        fun reachedBy(state: GameState, statistics: Statistics): Map<Achievement, Long> = if (state.zen) {
            mapOf(Achievement.ZEN_100 to state.lines.toLong())
        } else {
            mapOf(
                Achievement.FIRST_LINE to state.lines.toLong(),
                Achievement.COMBO_5 to state.bestCombo.toLong(),
                Achievement.COMBO_10 to state.bestCombo.toLong(),
                Achievement.SCORE_10K to state.score,
                Achievement.SCORE_50K to state.score,
                Achievement.COLORS to state.paletteStep.toLong(),
                Achievement.LINES_500 to statistics.lines + state.lines,
            )
        }

        /** Like the above, plus what only the [move] itself reveals. */
        fun reachedBy(move: MoveResult, statistics: Statistics): Map<Achievement, Long> {
            val state = reachedBy(move.after, statistics)
            if (move.after.zen) return state
            fun once(happened: Boolean) = if (happened) 1L else 0L
            return state + mapOf(
                Achievement.CROSS to once(move.clearedRows != 0 && move.clearedCols != 0),
                Achievement.FOUR_LINES to move.lines.toLong(),
                Achievement.CLEAN_BOARD to once(move.lines > 0 && move.after.board.isEmpty),
            )
        }

        /** Skips whatever it does not know or understand, so one bad entry never costs the others. */
        fun decode(text: String): Achievements = Achievements().raisedTo(
            text.split(',').mapNotNull { entry ->
                val achievement = Achievement.entries.find { it.name == entry.substringBefore(':') }
                val value = entry.substringAfter(':', "").toLongOrNull()
                if (achievement == null || value == null) null else achievement to value
            }.toMap(),
        )
    }
}
