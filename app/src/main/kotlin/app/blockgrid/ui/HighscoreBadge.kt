package app.blockgrid.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.blockgrid.R
import app.blockgrid.ui.theme.HeroFont
import app.blockgrid.ui.theme.LocalReducedMotion

private val Gold = Brush.verticalGradient(listOf(Color(0xFFFFF0A8), Color(0xFFFFC93C), Color(0xFFFF9F1C)))
private val Bronze = Color(0xFF5A3200)
private val Night = Color(0xFF231A10)

/**
 * The highscore as a golden badge. The pill fills up as [progress] (current score relative to the
 * record) approaches 1; its dark ground keeps the gold readable on every palette.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun HighscoreBadge(value: Long, progress: Float, modifier: Modifier = Modifier, height: Dp = 40.dp) {
    val label = stringResource(R.string.highscore)
    val reducedMotion = LocalReducedMotion.current
    val filled by animateFloatAsState(progress.coerceIn(0f, 1f), MaterialTheme.motionScheme.slowEffectsSpec(), label = "record progress")
    val leading = progress >= 1f
    val turn = remember { Animatable(0f) }
    // Every new best makes the trophy kick.
    LaunchedEffect(leading, value) {
        if (leading && value > 0 && !reducedMotion) {
            turn.snapTo(-24f)
            turn.animateTo(0f, spring(dampingRatio = 0.3f, stiffness = 260f))
        }
    }
    val shown = animateCount(value).value
    Row(
        modifier
            .height(height)
            .clip(CircleShape)
            .background(Night.copy(alpha = 0.88f))
            .drawBehind { drawRect(Color(0xFFFFB51F).copy(alpha = 0.34f), size = Size(size.width * filled, size.height)) }
            .semantics(mergeDescendants = true) { contentDescription = label },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .padding(start = height * 0.09f)
                .size(height * 0.82f)
                .graphicsLayer { rotationZ = turn.value }
                .background(Gold, MaterialShapes.Cookie9Sided.toShape()),
            contentAlignment = Alignment.Center,
        ) {
            Icon(painterResource(R.drawable.ic_trophy), null, Modifier.size(height * 0.5f), tint = Bronze)
        }
        val font = with(LocalDensity.current) { (height * 0.54f).toSp() }
        Text(
            formatScore(shown),
            style = TextStyle(brush = Gold, fontFamily = HeroFont, fontSize = font, lineHeight = font),
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(start = height * 0.22f, end = height * 0.42f).testTag("highscore"),
        )
    }
}

private val Jade = Brush.verticalGradient(listOf(Color(0xFFD9FFF1), Color(0xFF7FE8C8), Color(0xFF3CC3A6)))
private val Pine = Color(0xFF00382D)

/** Takes the place of the highscore in a zen game, where there is nothing to beat. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ZenBadge(modifier: Modifier = Modifier, height: Dp = 40.dp) {
    Row(
        modifier.height(height).clip(CircleShape).background(Night.copy(alpha = 0.88f)).semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.padding(start = height * 0.09f).size(height * 0.82f).background(Jade, MaterialShapes.Flower.toShape()),
            contentAlignment = Alignment.Center,
        ) {
            Icon(painterResource(R.drawable.ic_zen), null, Modifier.size(height * 0.56f), tint = Pine)
        }
        val font = with(LocalDensity.current) { (height * 0.54f).toSp() }
        Text(
            stringResource(R.string.zen),
            style = TextStyle(brush = Jade, fontFamily = HeroFont, fontSize = font, lineHeight = font),
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(start = height * 0.22f, end = height * 0.42f),
        )
    }
}
