package app.blockgrid

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.expressiveLightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import app.blockgrid.core.PaletteSchedule
import app.blockgrid.data.BlockStyle
import app.blockgrid.ui.game.BlockSprites
import app.blockgrid.ui.theme.GameLooks
import app.blockgrid.ui.theme.GameLooks.Mode
import app.blockgrid.ui.theme.Oklch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class BlockSpritesTest {
    private fun look(palette: Int, mode: Mode) =
        GameLooks.resolve(palette, if (mode == Mode.LIGHT) expressiveLightColorScheme() else darkColorScheme(), mode)

    @Test fun `every style stands out from the empty cells in all palettes and modes`() {
        val problems = mutableListOf<String>()
        for (style in BlockStyle.entries) for (mode in Mode.entries) for (palette in 0 until PaletteSchedule.COUNT) {
            val look = look(palette, mode)
            val sprites = BlockSprites(look, 40f, style)
            sprites.blocks.toSet().forEach { bitmap ->
                // The average over the face, on the ground it is drawn on.
                val face = (12..28 step 4).flatMap { x -> (12..28 step 4).map { y -> Color(bitmap.getPixel(x, y)).compositeOver(look.cell) } }
                val mean = Color(
                    face.map { it.red }.average().toFloat(), face.map { it.green }.average().toFloat(), face.map { it.blue }.average().toFloat(),
                )
                val d = Oklch.distance(mean, look.cell)
                if (d < 0.12f) problems += "$style $mode $palette %.3f".format(d)
            }
        }
        assertTrue(problems.joinToString("\n"), problems.isEmpty())
    }

    @Test fun `styles differ and work at any size`() {
        for (cell in listOf(3f, 8f, 17.5f, 131f)) for (style in BlockStyle.entries) {
            val sprites = BlockSprites(look(3, Mode.DARK), cell, style)
            assertEquals(sprites.size, sprites.blocks[0].width)
            assertTrue(sprites.blocks[0].getPixel(sprites.size / 2, sprites.size / 2) ushr 24 > 100)
        }
        fun pixels(style: BlockStyle) = BlockSprites(look(3, Mode.DARK), 40f, style).blocks[0].let { b ->
            List(1600) { b.getPixel(it % 40, it / 40) }
        }
        assertEquals(BlockStyle.entries.size, BlockStyle.entries.map(::pixels).toSet().size)
    }
}
