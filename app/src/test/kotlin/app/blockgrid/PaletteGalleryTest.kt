package app.blockgrid

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.expressiveLightColorScheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import app.blockgrid.core.Board
import app.blockgrid.core.CellColors
import app.blockgrid.core.GameState
import app.blockgrid.core.PaletteSchedule
import app.blockgrid.core.Piece
import app.blockgrid.core.Shapes
import app.blockgrid.data.BlockStyle
import app.blockgrid.ui.game.GameLayout
import app.blockgrid.ui.game.GameRenderer
import app.blockgrid.ui.game.GameStage
import app.blockgrid.ui.theme.GameLooks
import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Draws all palettes next to each other; with -Pscreenshots=<dir> the sheets are saved for review. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w1280dp-h1000dp-xhdpi")
class PaletteGalleryTest {
    @get:Rule val rule = createComposeRule()

    private fun state(): GameState {
        val rows = listOf("..5.....", "..5.....", "0056.111", ".441....", ".441.3..", ".44.133.", "2222.22.", "0..00.4.")
        var bits = 0L
        var colors = CellColors()
        rows.forEachIndexed { r, line ->
            line.forEachIndexed { c, ch ->
                if (ch != '.') { bits = bits or Board.cellMask(r, c); colors = colors.painted(Board.cellMask(r, c), ch - '0') }
            }
        }
        val pieces = listOf("##/#.", "##/##", "###/###/###").mapIndexed { i, p -> Piece(Shapes.all.single { it.toString() == p }, listOf(1, 3, 6)[i]) }
        return GameState(board = Board(bits), colors = colors, tray = pieces)
    }

    private fun sheet(mode: GameLooks.Mode, style: BlockStyle = BlockStyle.GEM) {
        val scheme = if (mode == GameLooks.Mode.LIGHT) expressiveLightColorScheme() else darkColorScheme()
        rule.setContent {
            Column {
                for (row in 0 until 3) Row(Modifier.weight(1f)) {
                    for (col in 0 until 8) {
                        val look = GameLooks.resolve(row * 8 + col, scheme, mode)
                        val stage = GameStage().apply { reducedMotion = true }
                        val renderer = GameRenderer(stage).also { it.style = style }
                        androidx.compose.foundation.layout.Box(
                            Modifier.weight(1f).fillMaxSize().clipToBounds().drawBehind {
                                if (stage.layout == null) {
                                    stage.resize(GameLayout.compute(size.width, size.height, 1f))
                                    stage.changeLook(look, false)
                                    stage.sync(state())
                                }
                                with(renderer) { drawBoard(); drawEffects() }
                            },
                        )
                    }
                }
            }
        }
        val bitmap = rule.onRoot().captureToImage().asAndroidBitmap()
        assertTrue(PaletteSchedule.COUNT == 24 && bitmap.width > 0)
        val dir = System.getProperty("screenshots").orEmpty()
        if (dir.isEmpty()) return
        File(dir).mkdirs()
        val suffix = if (style == BlockStyle.GEM) "" else "_${style.name.lowercase()}"
        File(dir, "palettes_${mode.name.lowercase()}$suffix.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun light() = sheet(GameLooks.Mode.LIGHT)
    @Test fun dark() = sheet(GameLooks.Mode.DARK)
    @Test fun amoled() = sheet(GameLooks.Mode.AMOLED)
    @Test fun `flat light`() = sheet(GameLooks.Mode.LIGHT, BlockStyle.FLAT)
    @Test fun `flat dark`() = sheet(GameLooks.Mode.DARK, BlockStyle.FLAT)
    @Test fun `glass light`() = sheet(GameLooks.Mode.LIGHT, BlockStyle.GLASS)
    @Test fun `glass amoled`() = sheet(GameLooks.Mode.AMOLED, BlockStyle.GLASS)
    @Test fun `pixel light`() = sheet(GameLooks.Mode.LIGHT, BlockStyle.PIXEL)
    @Test fun `pixel dark`() = sheet(GameLooks.Mode.DARK, BlockStyle.PIXEL)
    @Test fun `round light`() = sheet(GameLooks.Mode.LIGHT, BlockStyle.ROUND)
    @Test fun `round amoled`() = sheet(GameLooks.Mode.AMOLED, BlockStyle.ROUND)
}
