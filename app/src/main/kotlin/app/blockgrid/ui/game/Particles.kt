package app.blockgrid.ui.game

import app.blockgrid.core.CellColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Fixed pool of particles in flat arrays: nothing is allocated while playing. They fade by
 * shrinking, so all particles of one color and size can go to the GPU in a single call.
 */
class Particles(private val capacity: Int = 1_200) {
    private val x = FloatArray(capacity)
    private val y = FloatArray(capacity)
    private val vx = FloatArray(capacity)
    private val vy = FloatArray(capacity)
    private val size = FloatArray(capacity)
    private val age = FloatArray(capacity)
    private val life = FloatArray(capacity)
    private val gravity = FloatArray(capacity)
    private val color = ByteArray(capacity)
    private val square = BooleanArray(capacity)
    private val random = Random(17)

    var count = 0
        private set

    // Draw batches: bucket = (square, color, size level)
    private val points = FloatArray(capacity * 2)
    private val bucketOf = IntArray(capacity)
    private val starts = IntArray(BUCKETS + 1)
    private val cursor = IntArray(BUCKETS)

    fun clear() {
        count = 0
    }

    /** Sprays [amount] sparks around the direction ([dirX], [dirY]); all speeds are in [unit] per second. */
    fun burst(
        atX: Float, atY: Float, amount: Int, colorIndex: Int, unit: Float,
        dirX: Float = 0f, dirY: Float = 0f, confetti: Boolean = false,
    ) {
        repeat(amount) {
            if (count == capacity) return
            val i = count++
            val angle = random.nextFloat() * 2 * PI.toFloat()
            val speed = unit * (if (confetti) 3f + 13f * random.nextFloat() else 1.5f + 6.5f * random.nextFloat())
            x[i] = atX
            y[i] = atY
            vx[i] = cos(angle) * speed * (if (confetti) 0.45f else 1f) + dirX * unit
            vy[i] = sin(angle) * speed * (if (confetti) 0.45f else 1f) + dirY * unit
            size[i] = unit * (if (confetti) 0.16f + 0.14f * random.nextFloat() else 0.08f + 0.16f * random.nextFloat())
            life[i] = if (confetti) 1.3f + 1.1f * random.nextFloat() else 0.35f + 0.5f * random.nextFloat()
            gravity[i] = unit * (if (confetti) 17f else 20f)
            age[i] = 0f
            color[i] = colorIndex.toByte()
            square[i] = confetti && random.nextBoolean()
        }
    }

    fun step(dt: Float) {
        val drag = 1f - 1.6f * dt
        var i = 0
        while (i < count) {
            age[i] += dt
            if (age[i] >= life[i]) {
                moveLastTo(i)
                continue
            }
            vy[i] += gravity[i] * dt
            vx[i] *= drag
            vy[i] *= drag
            x[i] += vx[i] * dt
            y[i] += vy[i] * dt
            i++
        }
    }

    private fun moveLastTo(i: Int) {
        val last = --count
        x[i] = x[last]; y[i] = y[last]; vx[i] = vx[last]; vy[i] = vy[last]
        size[i] = size[last]; age[i] = age[last]; life[i] = life[last]
        gravity[i] = gravity[last]; color[i] = color[last]; square[i] = square[last]
    }

    /** Hands out ready-to-draw point batches. [maxSize] must be at least the largest particle size. */
    fun forEachBatch(
        maxSize: Float,
        draw: (points: FloatArray, offset: Int, count: Int, color: Int, square: Boolean, size: Float) -> Unit,
    ) {
        if (count == 0) return
        starts.fill(0)
        for (i in 0 until count) {
            val left = 1f - age[i] / life[i]
            val level = (size[i] * minOf(1f, left * 1.8f) / maxSize * LEVELS).toInt().coerceIn(0, LEVELS - 1)
            val bucket = ((if (square[i]) CellColors.COUNT else 0) + color[i]) * LEVELS + level
            bucketOf[i] = bucket
            starts[bucket + 1]++
        }
        for (b in 0 until BUCKETS) starts[b + 1] += starts[b]
        starts.copyInto(cursor, 0, 0, BUCKETS)
        for (i in 0 until count) {
            val p = cursor[bucketOf[i]]++ * 2
            points[p] = x[i]
            points[p + 1] = y[i]
        }
        for (b in 0 until BUCKETS) {
            val n = starts[b + 1] - starts[b]
            if (n == 0) continue
            val group = b / LEVELS
            draw(
                points, starts[b] * 2, n * 2, group % CellColors.COUNT, group >= CellColors.COUNT,
                maxSize * (b % LEVELS + 0.7f) / LEVELS,
            )
        }
    }

    private companion object {
        const val LEVELS = 6
        const val BUCKETS = CellColors.COUNT * 2 * LEVELS
    }
}
