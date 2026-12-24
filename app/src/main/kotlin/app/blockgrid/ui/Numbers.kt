package app.blockgrid.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import java.text.NumberFormat

fun formatScore(value: Long): String = NumberFormat.getIntegerInstance().format(value)

/** Counts from the number currently shown to [target]; going down (a new game) jumps at once. */
@Composable
fun animateCount(target: Long, start: Long = target, durationMillis: Int = 550): State<Long> {
    var from by remember { mutableLongStateOf(start) }
    var to by remember { mutableLongStateOf(start) }
    val progress = remember { Animatable(1f) }
    val shown = remember { derivedStateOf { from + ((to - from) * progress.value.toDouble()).toLong() } }
    LaunchedEffect(target) {
        val current = shown.value
        progress.snapTo(1f)
        from = if (target < current) target else current
        to = target
        if (from != to) {
            progress.snapTo(0f)
            progress.animateTo(1f, tween(durationMillis, easing = FastOutSlowInEasing))
        }
    }
    return shown
}
