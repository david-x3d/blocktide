package app.blockgrid

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.expressiveLightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import app.blockgrid.core.PaletteSchedule
import app.blockgrid.ui.theme.GameLook
import app.blockgrid.ui.theme.GameLooks
import app.blockgrid.ui.theme.GameLooks.Mode
import app.blockgrid.ui.theme.Oklch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GameLookTest {
    private fun contrast(a: Color, b: Color): Float {
        val (hi, lo) = listOf(a.luminance(), b.luminance()).sortedDescending()
        return (hi + 0.05f) / (lo + 0.05f)
    }

    private fun GameLook.closestPair() =
        blocks.indices.minOf { i -> (0 until i).minOfOrNull { Oklch.distance(blocks[i], blocks[it]) } ?: 9f }

    /** Material surfaces as a wallpaper with the given hue produces them (tones 100, 92, 4). */
    private fun wallpaper(hue: Int, light: Boolean): ColorScheme {
        fun tone(l: Float, c: Float) = Oklch(l, c, hue.toFloat()).toColor()
        val base = if (light) expressiveLightColorScheme() else darkColorScheme()
        return base.copy(
            primary = tone(if (light) .5f else .85f, .12f),
            surfaceContainerLowest = if (light) Color.White else tone(.16f, .012f),
            surfaceContainerHighest = tone(if (light) .92f else .33f, .012f),
            surfaceContainer = tone(if (light) .95f else .24f, .012f),
            surface = tone(if (light) .98f else .19f, .012f),
        )
    }

    @Test fun `wallpaper palette keeps seven clearly different blocks for every hue`() {
        for (mode in Mode.entries) for (hue in 0 until 360 step 15) {
            val look = GameLooks.resolve(0, wallpaper(hue, mode == Mode.LIGHT), mode)
            assertTrue("$mode $hue pair ${look.closestPair()}", look.closestPair() >= 0.10f)
            for (block in look.blocks) {
                val distance = Oklch.distance(block, look.cell)
                assertTrue("$mode $hue cell $distance", distance >= 0.20f)
            }
        }
    }

    @Test fun `all palettes are readable in every mode`() {
        val problems = mutableListOf<String>()
        for (mode in Mode.entries) for (i in 1 until PaletteSchedule.COUNT) {
            val look = GameLooks.resolve(i, if (mode == Mode.LIGHT) expressiveLightColorScheme() else darkColorScheme(), mode)
            look.blocks.toSet().forEach {
                val d = Oklch.distance(it, look.cell)
                if (d < 0.15f) problems += "$i $mode block/cell %.3f".format(d)
            }
            if (look.blocks.toSet().size > 1 && look.closestPair() < 0.085f) problems += "$i $mode pair %.3f".format(look.closestPair())
            for (bg in listOf(look.backgroundTop, look.backgroundBottom)) {
                val c = contrast(look.onBackground, bg)
                if (c < 3.8f) problems += "$i $mode text %.2f".format(c)
            }
            if (Oklch.distance(look.cell, look.backgroundTop) < 0.05f) problems += "$i $mode board/background"
        }
        assertTrue(problems.joinToString("\n"), problems.isEmpty())
    }

    @Test fun `greyed out pieces stay visible and differ from playable ones in every palette`() {
        val problems = mutableListOf<String>()
        for (mode in Mode.entries) for (i in 0 until PaletteSchedule.COUNT) {
            val look = GameLooks.resolve(i, if (mode == Mode.LIGHT) expressiveLightColorScheme() else darkColorScheme(), mode)
            for (bg in listOf(look.backgroundTop, look.backgroundBottom)) {
                val d = Oklch.distance(look.muted, bg)
                if (d < 0.12f) problems += "$i $mode muted/background %.3f".format(d)
            }
            val d = look.blocks.minOf { Oklch.distance(look.muted, it) }
            if (d < 0.08f) problems += "$i $mode muted/block %.3f".format(d)
        }
        assertTrue(problems.joinToString("\n"), problems.isEmpty())
    }

    @Test fun `rotation offers colorful and single color palettes that all differ`() {
        val looks = (1 until PaletteSchedule.COUNT).map { GameLooks.resolve(it, expressiveLightColorScheme(), Mode.LIGHT) }
        assertEquals(looks.size, looks.map { it.backgroundTop to it.blocks }.toSet().size)
        assertEquals(11, looks.count { it.blocks.toSet().size == 7 })
        assertEquals(12, looks.count { it.blocks.toSet().size == 1 })
    }

    @Test fun `amoled backgrounds are pure black`() {
        for (i in 0 until PaletteSchedule.COUNT) {
            val look = GameLooks.resolve(i, darkColorScheme(), Mode.AMOLED)
            assertEquals(Color.Black, look.backgroundTop)
            assertEquals(Color.Black, look.backgroundBottom)
        }
    }
}
