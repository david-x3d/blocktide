package app.blockgrid.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AchievementsTest {
    private fun after(state: GameState, slot: Int, row: Int, col: Int, statistics: Statistics = Statistics()) =
        Achievements().raisedTo(Achievements.reachedBy(GameRules.place(state, slot, row, col)!!, statistics))

    private val cross = boardOf(
        "...#....", "...#....", "...#....", "###.####",
        "...#....", "...#....", "...#....", "...#....",
    )

    @Test fun `one clever piece unlocks several goals`() {
        val result = after(stateOf(cross, "#"), 0, 3, 3)
        assertEquals(setOf(Achievement.FIRST_LINE, Achievement.CROSS, Achievement.CLEAN_BOARD), result.unlocked)
        assertEquals(2, result.progress(Achievement.FOUR_LINES))
        assertEquals(1, result.progress(Achievement.COMBO_10))
        assertEquals(2, result.progress(Achievement.LINES_500))
    }

    @Test fun `an empty board alone is no feat, and plain moves unlock nothing`() {
        val result = after(stateOf(Board.EMPTY, "##"), 0, 0, 0)
        assertTrue(result.unlocked.isEmpty())
        assertEquals(2, result.progress(Achievement.SCORE_10K))
    }

    @Test fun `limits are inclusive and lines add up over games`() {
        val state = stateOf(cross, "#").copy(combo = 9, bestCombo = 9, score = 8_000, lines = 10)
        val result = after(state, 0, 3, 3, Statistics(lines = 488))
        assertTrue(result.isUnlocked(Achievement.COMBO_10))
        assertTrue(result.isUnlocked(Achievement.LINES_500))
        assertTrue(result.isUnlocked(Achievement.SCORE_10K))
        assertFalse(result.isUnlocked(Achievement.SCORE_50K))
    }

    @Test fun `zen only counts for its own goal`() {
        val result = after(stateOf(cross, "#").copy(zen = true, lines = 98), 0, 3, 3)
        assertEquals(setOf(Achievement.ZEN_100), result.unlocked)
        assertEquals(0, result.progress(Achievement.FIRST_LINE))
    }

    @Test fun `values never go down and stop at the target`() {
        val some = Achievements().raisedTo(mapOf(Achievement.COMBO_5 to 3L, Achievement.SCORE_10K to 5_000_000_000L))
        assertEquals(10_000, some.progress(Achievement.SCORE_10K))
        assertEquals(some, some.raisedTo(mapOf(Achievement.COMBO_5 to 1L)))
        assertEquals(4, some.raisedTo(mapOf(Achievement.COMBO_5 to 4L)).progress(Achievement.COMBO_5))
    }

    @Test fun `round trip, unknown and damaged entries`() {
        val some = Achievements().raisedTo(mapOf(Achievement.COMBO_5 to 3L, Achievement.CROSS to 1L))
        assertEquals("CROSS:1,COMBO_5:3", some.encode())
        assertEquals(some, Achievements.decode(some.encode()))
        assertEquals(Achievements(), Achievements.decode(""))
        assertEquals(some, Achievements.decode("CROSS:1,FUTURE:7,COMBO_5:3,GAMES_25,LINES_500:x,ZEN_100:-4"))
    }
}
