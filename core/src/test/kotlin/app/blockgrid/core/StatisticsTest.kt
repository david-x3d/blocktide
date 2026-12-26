package app.blockgrid.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StatisticsTest {
    private fun game(score: Long, lines: Int = 0, combo: Int = 0) = GameState(score = score, lines = lines, bestCombo = combo)

    @Test fun `games add up`() {
        val stats = Statistics() + game(100, lines = 3, combo = 2) + game(201, lines = 4, combo = 1)
        assertEquals(Statistics(games = 2, totalScore = 301, lines = 7, bestCombo = 2, scores = listOf(100, 201)), stats)
        assertEquals(150, stats.averageScore)
        assertEquals(0, Statistics().averageScore)
    }

    @Test fun `the history is bounded, the totals are not`() {
        val stats = (1L..120).fold(Statistics()) { all, score -> all + game(score) }
        assertEquals((71L..120).toList(), stats.scores)
        assertEquals(120, stats.games)
        assertEquals(60, stats.averageScore)
        assertEquals(stats, Statistics.decode(stats.encode()))
    }

    @Test fun `round trip and damaged records`() {
        assertEquals(Statistics(), Statistics.decode(Statistics().encode()))
        val good = (Statistics() + game(100, 3, 2) + game(50)).encode()
        assertEquals("1;2;150;3;2;100,50", good)
        for (bad in listOf("", "x", "2" + good.drop(1), "$good,1", "$good;1", good.replace("150", "149"), good.replace("50", "-5"), "1;2;150;3;2;")) {
            assertNull("accepted: $bad", Statistics.decode(bad))
        }
    }
}
