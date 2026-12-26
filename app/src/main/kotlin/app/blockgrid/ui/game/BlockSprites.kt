package app.blockgrid.ui.game

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Shader
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import app.blockgrid.ui.theme.GameLook
import app.blockgrid.ui.theme.Oklch

/** Blocks painted once per palette and size; drawing them afterwards is a plain bitmap copy. */
class BlockSprites(look: GameLook, cell: Float) {
    val size = cell.toInt().coerceAtLeast(8)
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

    private fun outline(canvas: Canvas, paint: Paint) {
        val s = size.toFloat()
        val gap = s * GAP
        canvas.drawRoundRect(gap, gap, s - gap, s - gap, s * RADIUS, s * RADIUS, paint)
    }

    private fun plain(color: Color) = bitmap { canvas ->
        outline(canvas, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color.toArgb() })
    }

    /** A cut gem: four slanted edges lit from the top left around a flat face. */
    private fun block(color: Color) = bitmap { canvas ->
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
        paint.shader = null

        // Trim to slightly rounded corners.
        val mask = plain(Color.Black)
        paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
        canvas.drawBitmap(mask, 0f, 0f, paint)
        mask.recycle()
    }

    companion object {
        /** Distance to the cell edge and corner radius, relative to the cell; shared with the empty cells. */
        const val GAP = 0.014f
        const val RADIUS = 0.07f
        private const val BEVEL = 0.145f
    }
}
