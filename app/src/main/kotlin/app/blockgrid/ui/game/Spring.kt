package app.blockgrid.ui.game

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.sqrt

/** Allocation-free damped spring that can be retargeted at any time without losing its speed. */
class Spring(var value: Float = 0f, private val stiffness: Float = 420f, private val damping: Float = 0.62f) {
    var target = value
    var velocity = 0f

    val resting: Boolean get() = value == target && velocity == 0f

    fun snapTo(to: Float) {
        value = to
        target = to
        velocity = 0f
    }

    /** Advances by [dt] seconds; settles exactly on the target once closer than [precision]. */
    fun step(dt: Float, precision: Float = 0.001f) {
        if (resting) return
        val steps = ceil(dt / MAX_STEP).toInt().coerceAtLeast(1)
        val h = dt / steps
        val friction = 2 * damping * sqrt(stiffness)
        repeat(steps) {
            velocity += (stiffness * (target - value) - friction * velocity) * h
            value += velocity * h
        }
        if (abs(target - value) < precision && abs(velocity) < precision * 40) snapTo(target)
    }

    private companion object {
        const val MAX_STEP = 1f / 240f
    }
}
