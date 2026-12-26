package app.blockgrid.ui.statistics

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import app.blockgrid.R
import app.blockgrid.core.Statistics
import app.blockgrid.ui.formatScore
import app.blockgrid.ui.theme.LocalReducedMotion

/** A round number of at least [value] whose half is round as well, for the middle line. */
internal fun niceCeiling(value: Long): Long {
    var unit = 10L
    while (true) {
        for (step in listOf(unit, unit * 2, unit * 3, unit * 4, unit * 6, unit * 8)) if (step >= value) return step
        unit *= 10
    }
}

/** The latest scores as bars, oldest on the left. Tapping or dragging picks a game to read its exact score. */
@Composable
internal fun ScoreChart(statistics: Statistics) {
    val scores = statistics.scores
    val scheme = MaterialTheme.colorScheme
    val reducedMotion = LocalReducedMotion.current
    val measurer = rememberTextMeasurer()
    var picked by remember(scores) { mutableIntStateOf(scores.lastIndex) }
    val grow = remember { Animatable(if (reducedMotion) 1f else 0f) }
    val spec = MaterialTheme.motionScheme.slowSpatialSpec<Float>()
    LaunchedEffect(Unit) { grow.animateTo(1f, spec) }
    val description = stringResource(
        R.string.chart_description, scores.size, formatScore(scores.min()), formatScore(scores.max()), formatScore(scores.last()),
    )
    Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.extraLarge, color = scheme.surfaceContainerHigh) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.chart_title), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        formatScore(scores[picked]), style = MaterialTheme.typography.titleLarge, color = scheme.primary,
                        maxLines = 1, modifier = Modifier.testTag("chart_value"),
                    )
                    Text(
                        stringResource(R.string.chart_game, formatScore(statistics.games - scores.size + picked + 1L)),
                        style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant,
                    )
                }
            }
            val top = niceCeiling(maxOf(scores.max(), 1))
            val label = MaterialTheme.typography.labelSmall.copy(color = scheme.onSurfaceVariant)
            val marks = remember(top, label, measurer) { listOf(0L, top / 2, top).map { measurer.measure(formatScore(it), label) } }
            val axis = marks.maxOf { it.size.width }
            Spacer(
                Modifier
                    .fillMaxWidth()
                    .height(190.dp)
                    .testTag("chart")
                    .semantics { contentDescription = description }
                    .pointerInput(scores, axis) {
                        val left = axis + 8.dp.toPx()
                        fun pick(x: Float) {
                            val slot = slotWidth(size.width - left, scores.size, MAX_SLOT.dp.toPx())
                            picked = ((x - left) / slot).toInt().coerceIn(scores.indices)
                        }
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            pick(down.position.x)
                            // Only sideways moves belong to the chart, the page still scrolls.
                            val drag = awaitHorizontalTouchSlopOrCancellation(down.id) { change, _ ->
                                pick(change.position.x)
                                change.consume()
                            } ?: return@awaitEachGesture
                            horizontalDrag(drag.id) {
                                pick(it.position.x)
                                it.consume()
                            }
                        }
                    }
                    .drawBehind {
                        val left = axis + 8.dp.toPx()
                        val half = marks[0].size.height / 2f
                        val base = size.height - half
                        val height = base - half
                        marks.forEachIndexed { i, mark ->
                            val y = base - height * i / 2
                            drawLine(scheme.outlineVariant, Offset(left, y), Offset(size.width, y), 1.dp.toPx())
                            drawText(mark, topLeft = Offset(axis - mark.size.width.toFloat(), y - half))
                        }
                        val slot = slotWidth(size.width - left, scores.size, MAX_SLOT.dp.toPx())
                        val bar = (slot - 2.dp.toPx()).coerceAtLeast(slot * 0.6f)
                        val corner = CornerRadius(minOf(4.dp.toPx(), bar / 2))
                        scores.forEachIndexed { i, score ->
                            val x = left + i * slot + (slot - bar) / 2
                            val tall = (height * score / top * grow.value).coerceIn(minOf(2.dp.toPx(), height), height)
                            drawPath(
                                Path().apply {
                                    addRoundRect(RoundRect(Rect(x, base - tall, x + bar, base), topLeft = corner, topRight = corner))
                                },
                                scheme.primary, alpha = if (i == picked) 1f else 0.45f,
                            )
                        }
                        val average = base - height * statistics.averageScore.coerceAtMost(top) / top
                        drawLine(
                            scheme.onSurface, Offset(left, average), Offset(size.width, average), 1.5.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx())),
                        )
                    },
            )
            Row {
                Text(stringResource(R.string.chart_order), Modifier.weight(1f), style = label)
                Text("- - -  " + stringResource(R.string.chart_average), style = label)
            }
        }
    }
}

/** Few games get wide bars, but never wider than [max]. */
private fun slotWidth(width: Float, count: Int, max: Float) = minOf(width / count, max)

private const val MAX_SLOT = 36
