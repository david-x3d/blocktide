package app.blockgrid.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PaletteScheduleTest {
    @Test fun `gaps stay between 5000 and 8000 and vary`() {
        val gaps = (0 until 500).map { PaletteSchedule.gap(it % 7, it) }
        assertTrue(gaps.all { it in 5_000..8_000 })
        assertTrue(gaps.toSet().size > 100)
    }

    @Test fun `no palette repeats back to back and each round shows all`() {
        for (seed in listOf(0, 1, -5, 123_456, Int.MAX_VALUE, Int.MIN_VALUE)) {
            assertEquals(0, PaletteSchedule.paletteAt(seed, 0))
            val sequence = (0..PaletteSchedule.COUNT * 4).map { PaletteSchedule.paletteAt(seed, it) }
            for (i in 1 until sequence.size) assertNotEquals("seed $seed", sequence[i - 1], sequence[i])
            sequence.drop(1).chunked(PaletteSchedule.COUNT)
                .forEach { assertEquals(PaletteSchedule.COUNT, it.toSet().size) }
        }
    }
}
