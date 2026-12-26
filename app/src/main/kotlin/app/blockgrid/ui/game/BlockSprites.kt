package app.blockgrid.ui.game

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.Shader
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import app.blockgrid.data.BlockStyle
import app.blockgrid.ui.theme.GameLook
import app.blockgrid.ui.theme.Oklch

/** Blocks painted once per palette, style and size; drawing them afterwards is a plain bitmap copy. */
class BlockSprites(look: GameLook, cell: Float, private val style: BlockStyle = BlockStyle.GEM) {
    val size = cell.toInt().coerceAtLeast(8)

    /** Distance to the cell edge and corner radius, relative to the cell; the empty cells share the radius. */
    private val gap: Float = when (style) {
        BlockStyle.GEM, BlockStyle.PIXEL -> GAP
        BlockStyle.FLAT, BlockStyle.GLASS -> 0.03f
        BlockStyle.ROUND -> 0.025f
    }
    val radius: Float = when (style) {
        BlockStyle.GEM -> 0.07f
        BlockStyle.FLAT -> 0.16f
        BlockStyle.GLASS -> 0.22f
        BlockStyle.PIXEL -> 0f
        BlockStyle.ROUND -> 0.42f
    }

    val blocks: List<Bitmap> = look.blocks.toSet().associateWith(::block).let { made -> look.blocks.map(made::getValue) }
    val muted: Bitmap = block(look.muted)
    val white: Bitmap = plain(Color.White)
    val shadow: Bitmap = plain(Color.Black)

    private fun bitmap(paint: (Canvas) -> Unit): Bitmap =
        Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888).also {
            it.density = Bitmap.DENSITY_NONE
            paint(Canvas(it))
            it.prepareToDraw()
        }

    private fun outline(canvas: Canvas, paint: Paint, inset: Float = 0f) {
        val s = size.toFloat()
        val a = s * gap + inset
        val r = (s * radius - inset).coerceAtLeast(0f)
        canvas.drawRoundRect(a, a, s - a, s - a, r, r, paint)
    }

    private fun plain(color: Color) = bitmap { canvas ->
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color.toArgb() }
        if (style == BlockStyle.PIXEL) pixels { x, y, _ -> square(canvas, paint, x, y) } else outline(canvas, paint)
    }

    private fun block(color: Color): Bitmap = when (style) {
        BlockStyle.GEM -> gem(color)
        BlockStyle.FLAT -> plain(color)
        BlockStyle.GLASS -> glass(color)
        BlockStyle.PIXEL -> pixel(color)
        BlockStyle.ROUND -> candy(color)
    }

    /** A cut gem: four slanted edges lit from the top left around a flat face. */
    private fun gem(color: Color) = bitmap { canvas ->
        val s = size.toFloat()
        val a = s * GAP
        val b = s - a
        val i = a + s * BEVEL
        val j = b - s * BEVEL
        val base = Oklch.of(color)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        fun facet(tone: Oklch, vararg p: Float) {
            paint.color = tone.toColor().toArgb()
            canvas.drawPath(
                Path().apply {
                    moveTo(p[0], p[1])
                    for (k in 2 until p.size step 2) lineTo(p[k], p[k + 1])
                    close()
                },
                paint,
            )
        }

        // The base coat closes the hairline seams between the facets.
        paint.color = color.toArgb()
        canvas.drawRect(a, a, b, b, paint)
        facet(base.shifted(0.055f, 0.92f), a, a, i, i, i, j, a, b)
        facet(base.shifted(-0.085f), b, a, b, b, j, j, j, i)
        facet(base.shifted(0.125f, 0.72f), a, a, b, a, j, i, i, i)
        facet(base.shifted(-0.165f), a, b, i, j, j, j, b, b)

        paint.shader = LinearGradient(
            i, i, j, j, base.shifted(0.018f).toColor().toArgb(), base.shifted(-0.018f).toColor().toArgb(), Shader.TileMode.CLAMP,
        )
        canvas.drawRect(i, i, j, j, paint)
        trim(canvas, paint)
    }

    /** Tinted glass: the ground shines through the middle, the rim and a gloss on top catch the light. */
    private fun glass(color: Color) = bitmap { canvas ->
        val s = size.toFloat()
        val base = Oklch.of(color)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.shader = LinearGradient(
            0f, 0f, 0f, s,
            intArrayOf(
                base.shifted(0.07f, 0.9f).toColor().copy(alpha = 0.95f).toArgb(),
                color.copy(alpha = 0.92f).toArgb(),
                base.shifted(-0.03f).toColor().copy(alpha = 0.92f).toArgb(),
            ),
            floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP,
        )
        outline(canvas, paint)

        // The gloss ends in a shallow curve.
        val a = s * (gap + 0.08f)
        paint.shader = LinearGradient(
            0f, a, 0f, s * 0.5f, Color.White.copy(alpha = 0.42f).toArgb(), Color.White.copy(alpha = 0.04f).toArgb(), Shader.TileMode.CLAMP,
        )
        val r = s * (radius - 0.07f)
        canvas.drawPath(
            Path().apply {
                moveTo(a, s * 0.44f)
                lineTo(a, a + r)
                quadTo(a, a, a + r, a)
                lineTo(s - a - r, a)
                quadTo(s - a, a, s - a, a + r)
                lineTo(s - a, s * 0.36f)
                quadTo(s * 0.5f, s * 0.54f, a, s * 0.44f)
                close()
            },
            paint,
        )

        val line = maxOf(1f, s * 0.035f)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = line
        paint.shader = LinearGradient(
            0f, 0f, s, s,
            intArrayOf(Color.White.copy(alpha = 0.85f).toArgb(), Color.White.copy(alpha = 0.12f).toArgb(), Color.White.copy(alpha = 0.5f).toArgb()),
            null, Shader.TileMode.CLAMP,
        )
        outline(canvas, paint, line / 2)
    }

    /** An 8 by 8 sprite like from an old console: hard edges, a light and a dark side, a glint. */
    private fun pixel(color: Color) = bitmap { canvas ->
        val base = Oklch.of(color)
        val face = color.toArgb()
        val light = base.shifted(0.12f, 0.75f).toColor().toArgb()
        val glint = base.shifted(0.24f, 0.4f).toColor().toArgb()
        val dark = base.shifted(-0.13f).toColor().toArgb()
        val soft = base.shifted(-0.05f).toColor().toArgb()
        val paint = Paint()
        pixels { x, y, last ->
            paint.color = when {
                x == last || y == last -> dark
                x == 0 || y == 0 -> light
                (x == 2 && y == 2) || (x == 3 && y == 2) || (x == 2 && y == 3) -> glint
                x + y >= last + 2 && (x + y) % 2 == 0 -> soft
                else -> face
            }
            square(canvas, paint, x, y)
        }
    }

    /** Every pixel of the 8 by 8 sprite except its four corners. */
    private inline fun pixels(action: (x: Int, y: Int, last: Int) -> Unit) {
        val last = PIXELS - 1
        for (y in 0..last) for (x in 0..last) {
            if ((x == 0 || x == last) && (y == 0 || y == last)) continue
            action(x, y, last)
        }
    }

    /** Whole device pixels only, so neighbours neither blend nor leave seams. */
    private fun square(canvas: Canvas, paint: Paint, x: Int, y: Int) {
        val smooth = paint.isAntiAlias
        paint.isAntiAlias = false
        val margin = maxOf(1, Math.round(size * gap))
        val inner = size - 2 * margin
        fun edge(i: Int) = (margin + i * inner / PIXELS).toFloat()
        canvas.drawRect(edge(x), edge(y), edge(x + 1), edge(y + 1), paint)
        paint.isAntiAlias = smooth
    }

    /** A glazed candy: almost a ball, lit from the top left. */
    private fun candy(color: Color) = bitmap { canvas ->
        val s = size.toFloat()
        val base = Oklch.of(color)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.shader = RadialGradient(
            s * 0.36f, s * 0.30f, s * 0.78f,
            intArrayOf(base.shifted(0.10f, 0.85f).toColor().toArgb(), color.toArgb(), base.shifted(-0.15f).toColor().toArgb()),
            floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP,
        )
        outline(canvas, paint)
        // Light bounced back from below, then the highlight.
        paint.shader = RadialGradient(
            s * 0.62f, s * 0.86f, s * 0.34f, Color.White.copy(alpha = 0.20f).toArgb(), Color.Transparent.toArgb(), Shader.TileMode.CLAMP,
        )
        outline(canvas, paint, s * 0.03f)
        paint.shader = LinearGradient(
            0f, s * 0.12f, 0f, s * 0.36f, Color.White.copy(alpha = 0.75f).toArgb(), Color.White.copy(alpha = 0.10f).toArgb(), Shader.TileMode.CLAMP,
        )
        canvas.save()
        canvas.rotate(-28f, s * 0.34f, s * 0.25f)
        canvas.drawOval(s * 0.19f, s * 0.16f, s * 0.49f, s * 0.34f, paint)
        canvas.restore()
    }

    /** Cuts a square drawing down to the outline of the style. */
    private fun trim(canvas: Canvas, paint: Paint) {
        paint.shader = null
        val mask = plain(Color.Black)
        paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
        canvas.drawBitmap(mask, 0f, 0f, paint)
        mask.recycle()
    }

    companion object {
        /** Distance between an empty cell and its edge, relative to the cell. */
        const val GAP = 0.014f
        private const val BEVEL = 0.145f
        private const val PIXELS = 8
    }
}
