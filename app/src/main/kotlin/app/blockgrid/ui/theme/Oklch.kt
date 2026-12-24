package app.blockgrid.ui.theme

import androidx.compose.ui.graphics.Color
import kotlin.math.PI
import kotlin.math.cbrt
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** Perceptual color: equal numeric steps look equally big. Lightness 0..1, chroma ~0..0.3, hue in degrees. */
data class Oklch(val l: Float, val c: Float, val h: Float) {

    /** Converts to sRGB; colors the screen cannot show lose chroma, never lightness or hue. */
    fun toColor(): Color {
        val lightness = l.coerceIn(0f, 1f)
        var low = 0f
        var high = c
        var rgb = linearRgb(lightness, c, h)
        if (!rgb.inGamut()) {
            repeat(12) {
                val mid = (low + high) / 2
                if (linearRgb(lightness, mid, h).inGamut()) low = mid else high = mid
            }
            rgb = linearRgb(lightness, low, h)
        }
        return Color(encode(rgb[0]), encode(rgb[1]), encode(rgb[2]))
    }

    fun shifted(lightness: Float, chroma: Float = 1f) = Oklch((l + lightness).coerceIn(0f, 1f), c * chroma, h)

    companion object {
        private fun linearRgb(l: Float, c: Float, h: Float): FloatArray {
            val a = c * cos(h * PI / 180).toFloat()
            val b = c * sin(h * PI / 180).toFloat()
            val x = (l + 0.3963377774f * a + 0.2158037573f * b).let { it * it * it }
            val y = (l - 0.1055613458f * a - 0.0638541728f * b).let { it * it * it }
            val z = (l - 0.0894841775f * a - 1.2914855480f * b).let { it * it * it }
            return floatArrayOf(
                4.0767416621f * x - 3.3077115913f * y + 0.2309699292f * z,
                -1.2684380046f * x + 2.6097574011f * y - 0.3413193965f * z,
                -0.0041960863f * x - 0.7034186147f * y + 1.7076147010f * z,
            )
        }

        private fun FloatArray.inGamut() = all { it in -0.0005f..1.0005f }

        private fun encode(v: Float): Float {
            val x = v.coerceIn(0f, 1f)
            return if (x <= 0.0031308f) 12.92f * x else 1.055f * x.pow(1 / 2.4f) - 0.055f
        }

        private fun decode(v: Float): Float = if (v <= 0.04045f) v / 12.92f else ((v + 0.055f) / 1.055f).pow(2.4f)

        /** Lightness, a and b of an sRGB color. */
        fun labOf(color: Color): FloatArray {
            val r = decode(color.red)
            val g = decode(color.green)
            val b = decode(color.blue)
            val x = cbrt(0.4122214708f * r + 0.5363325363f * g + 0.0514459929f * b)
            val y = cbrt(0.2119034982f * r + 0.6806995451f * g + 0.1073969566f * b)
            val z = cbrt(0.0883024619f * r + 0.2817188376f * g + 0.6299787005f * b)
            return floatArrayOf(
                0.2104542553f * x + 0.7936177850f * y - 0.0040720468f * z,
                1.9779984951f * x - 2.4285922050f * y + 0.4505937099f * z,
                0.0259040371f * x + 0.7827717662f * y - 0.8086757660f * z,
            )
        }

        fun of(color: Color): Oklch {
            val (l, a, b) = labOf(color)
            val hue = Math.toDegrees(kotlin.math.atan2(b, a).toDouble()).toFloat()
            return Oklch(l, hypot(a, b), hue)
        }

        /** Perceptual distance; about 0.02 is just noticeable. */
        fun distance(a: Color, b: Color): Float {
            val x = labOf(a)
            val y = labOf(b)
            return sqrt((0..2).sumOf { ((x[it] - y[it]) * (x[it] - y[it])).toDouble() }).toFloat()
        }
    }
}
