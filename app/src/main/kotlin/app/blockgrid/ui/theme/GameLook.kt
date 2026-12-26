package app.blockgrid.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import app.blockgrid.core.CellColors
import app.blockgrid.core.PaletteSchedule

/** All colors of the game screen for one palette. */
@Immutable
data class GameLook(
    val backgroundTop: Color,
    val backgroundBottom: Color,
    val frame: Color,
    val cell: Color,
    /** Grid between the cells. */
    val grid: Color,
    /** Text and icons on the background. */
    val onBackground: Color,
    /** Shape behind the score. */
    val accent: Color,
    val onAccent: Color,
    /** Bright fill for large effect texts, always drawn with a dark outline. */
    val highlight: Color,
    /** Seven fills, indexed by block color. */
    val blocks: List<Color>,
    /** Fill for tray pieces that fit nowhere: grey, but clearly visible on the background. */
    val muted: Color = mutedOn(backgroundTop),
) {
    init {
        require(blocks.size == CellColors.COUNT)
    }
}

private fun mutedOn(background: Color): Color {
    val base = Oklch.of(background)
    // Darker on light grounds, lighter on dark ones, with only a hint of the background's hue.
    val lightness = if (base.l > 0.41f) base.l - 0.17f else maxOf(0.34f, base.l + 0.20f)
    return Oklch(lightness, minOf(0.02f, base.c), base.h).toColor()
}

/** The rotating color palettes. Index 0 follows the wallpaper, the rest are fixed moods. */
object GameLooks {
    enum class Mode { LIGHT, DARK, AMOLED }

    /** A background tone, a dark or pale board and either one block color or seven. */
    private class Recipe(
        val lightness: Float,
        val chroma: Float,
        val hue: Float,
        val paleBoard: Boolean,
        val blocks: List<Oklch>,
        val accentHue: Float,
    )

    private fun tones(vararg values: Triple<Double, Double, Int>) =
        values.map { (l, c, h) -> Oklch(l.toFloat(), c.toFloat(), h.toFloat()) }

    private val VIVID = tones(
        Triple(.63, .21, 25), Triple(.75, .16, 58), Triple(.87, .16, 95), Triple(.71, .19, 146),
        Triple(.80, .12, 210), Triple(.58, .19, 262), Triple(.62, .21, 312),
    )
    private val SOFT = tones(
        Triple(.65, .16, 20), Triple(.73, .13, 55), Triple(.85, .12, 92), Triple(.71, .13, 150),
        Triple(.76, .10, 228), Triple(.65, .19, 288), Triple(.75, .14, 335),
    )
    private val PASTEL = tones(
        Triple(.70, .12, 18), Triple(.78, .11, 62), Triple(.89, .10, 98), Triple(.70, .10, 145),
        Triple(.85, .08, 195), Triple(.70, .11, 262), Triple(.75, .11, 318),
    )
    private val NEON = tones(
        Triple(.66, .25, 15), Triple(.78, .18, 60), Triple(.92, .19, 108), Triple(.86, .27, 145),
        Triple(.86, .14, 200), Triple(.60, .24, 275), Triple(.72, .28, 330),
    )
    private val CANDY = tones(
        Triple(.66, .22, 8), Triple(.77, .15, 45), Triple(.89, .14, 98), Triple(.80, .15, 160),
        Triple(.72, .14, 238), Triple(.60, .20, 295), Triple(.78, .15, 345),
    )
    private val EARTH = tones(
        Triple(.56, .15, 32), Triple(.70, .13, 58), Triple(.84, .12, 88), Triple(.62, .11, 130),
        Triple(.72, .08, 195), Triple(.55, .10, 250), Triple(.62, .11, 345),
    )

    private fun mono(l: Double, c: Double, h: Int) = tones(Triple(l, c, h)).let { one -> List(CellColors.COUNT) { one[0] } }

    private fun recipe(l: Double, c: Double, h: Int, pale: Boolean, blocks: List<Oklch>, accent: Int) =
        Recipe(l.toFloat(), c.toFloat(), h.toFloat(), pale, blocks, accent.toFloat())

    private val recipes: List<Recipe> = listOf(
        // Colorful blocks
        recipe(.75, .055, 228, false, SOFT, 175),
        recipe(.79, .070, 215, false, VIVID, 60),
        recipe(.82, .060, 235, true, VIVID, 295),
        recipe(.47, .012, 235, false, PASTEL, 195),
        recipe(.22, .040, 285, false, NEON, 145),
        recipe(.50, .160, 268, false, VIVID, 95),
        recipe(.38, .130, 305, false, NEON, 200),
        recipe(.76, .080, 165, false, CANDY, 330),
        recipe(.80, .060, 75, false, EARTH, 35),
        recipe(.79, .085, 35, false, CANDY, 165),
        recipe(.74, .090, 300, true, CANDY, 180),
        // One color for everything
        recipe(.57, .145, 20, false, mono(.58, .21, 26), 185),
        recipe(.72, .080, 152, true, mono(.60, .17, 145), 95),
        recipe(.55, .150, 260, false, mono(.66, .17, 255), 90),
        recipe(.69, .115, 300, true, mono(.57, .25, 328), 180),
        recipe(.48, .010, 230, false, mono(.79, .05, 205), 60),
        recipe(.72, .130, 60, false, mono(.76, .17, 62), 260),
        recipe(.56, .085, 195, false, mono(.78, .13, 188), 50),
        recipe(.84, .100, 95, true, mono(.70, .16, 75), 25),
        recipe(.74, .110, 350, true, mono(.60, .22, 3), 200),
        recipe(.42, .120, 285, false, mono(.68, .17, 290), 160),
        recipe(.24, .030, 160, false, mono(.86, .25, 142), 320),
        recipe(.23, .040, 250, false, mono(.84, .14, 205), 340),
    )

    fun resolve(palette: Int, scheme: ColorScheme, mode: Mode): GameLook {
        require(palette in 0 until PaletteSchedule.COUNT)
        return if (palette == 0) fromScheme(scheme, mode) else fromRecipe(recipes[palette - 1], mode)
    }

    /** Material You surfaces, but fixed block colors: a wallpaper must never make them look alike. */
    private fun fromScheme(scheme: ColorScheme, mode: Mode): GameLook {
        val blocks = if (mode == Mode.LIGHT) VIVID.map { it.shifted(-0.03f) } else VIVID
        return GameLook(
            backgroundTop = if (mode == Mode.AMOLED) Color.Black else scheme.surfaceContainer,
            backgroundBottom = if (mode == Mode.AMOLED) Color.Black else scheme.surface,
            frame = scheme.surfaceContainerHighest,
            cell = when (mode) {
                Mode.LIGHT -> scheme.surfaceContainerLowest
                Mode.DARK -> scheme.surfaceContainerLowest
                Mode.AMOLED -> Oklch(.17f, .012f, Oklch.of(scheme.primary).h).toColor()
            },
            grid = when (mode) {
                Mode.LIGHT -> scheme.surfaceContainerHighest
                else -> scheme.surfaceContainerHigh
            },
            onBackground = scheme.onSurface,
            accent = scheme.primaryContainer,
            onAccent = scheme.onPrimaryContainer,
            highlight = Oklch(.86f, .13f, Oklch.of(scheme.primary).h).toColor(),
            blocks = blocks.map { it.toColor() },
        )
    }

    private fun fromRecipe(r: Recipe, mode: Mode): GameLook {
        val l = when (mode) {
            Mode.LIGHT -> r.lightness
            Mode.DARK -> 0.20f + r.lightness * 0.20f
            Mode.AMOLED -> 0f
        }
        val c = if (mode == Mode.AMOLED) 0f else r.chroma * (if (mode == Mode.LIGHT) 1f else 0.75f)
        val pale = r.paleBoard && mode == Mode.LIGHT
        val background = Oklch(l, c, r.hue)
        val frame = when {
            mode == Mode.AMOLED -> Oklch(.24f, r.chroma * .5f, r.hue)
            pale -> background.shifted(-0.09f)
            else -> background.shifted(if (mode == Mode.LIGHT) -0.10f else -0.05f, .8f)
        }
        val cell = when {
            pale -> Oklch(l + (1f - l) * .55f, r.chroma * .55f, r.hue)
            mode == Mode.LIGHT -> Oklch(minOf(.29f, l * .55f + .02f), r.chroma * .45f, r.hue)
            else -> Oklch(if (mode == Mode.AMOLED) .16f else .18f, minOf(.03f, r.chroma * .4f), r.hue)
        }
        val top = background.toColor()
        val darkText = Oklch(.22f, minOf(.05f, r.chroma), r.hue).toColor()
        // The score stays white on dark backgrounds, so the shape behind it has to be deeper there.
        val lightText = top.luminance() <= 0.30f
        val accent = Oklch(if (lightText) .55f else .82f, .15f, r.accentHue).toColor()
        return GameLook(
            backgroundTop = top,
            backgroundBottom = if (mode == Mode.AMOLED) Color.Black else background.shifted(-0.035f).toColor(),
            frame = frame.toColor(),
            cell = cell.toColor(),
            grid = cell.shifted(if (pale) -0.10f else if (mode == Mode.LIGHT) -0.055f else 0.05f).toColor(),
            onBackground = if (lightText) Color.White else darkText,
            accent = accent,
            onAccent = if (lightText) Color.White else Oklch(.22f, .05f, r.accentHue).toColor(),
            highlight = Oklch(.86f, .15f, r.accentHue).toColor(),
            blocks = r.blocks.map { it.toColor() },
        )
    }
}
