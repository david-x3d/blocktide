package app.blockgrid.ui.achievements

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.blockgrid.R
import app.blockgrid.core.Achievement
import app.blockgrid.ui.theme.LocalReducedMotion

/** Drops in from the top with a freshly earned badge. Tapping it sends it away. */
@Composable
internal fun UnlockToast(visible: Boolean, achievement: Achievement?, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    val motion = MaterialTheme.motionScheme
    val reducedMotion = LocalReducedMotion.current
    val fade = fadeIn(motion.fastEffectsSpec())
    AnimatedVisibility(
        visible && achievement != null,
        modifier,
        enter = if (reducedMotion) {
            fade
        } else {
            fade + slideInVertically(motion.defaultSpatialSpec()) { -it * 3 / 2 } + scaleIn(motion.defaultSpatialSpec(), initialScale = 0.7f)
        },
        exit = if (reducedMotion) {
            fadeOut(motion.defaultEffectsSpec())
        } else {
            fadeOut(motion.defaultEffectsSpec()) + slideOutVertically(motion.defaultEffectsSpec()) { -it }
        },
    ) {
        val shown = achievement ?: return@AnimatedVisibility
        val turn = remember { Animatable(if (reducedMotion) 0f else -200f) }
        LaunchedEffect(Unit) { turn.animateTo(0f, spring(dampingRatio = 0.5f, stiffness = 110f)) }
        Surface(
            onClick = onDismiss,
            modifier = Modifier.widthIn(max = 440.dp).fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }.testTag("unlock"),
            shape = CircleShape,
            color = MaterialTheme.colorScheme.inverseSurface,
            contentColor = MaterialTheme.colorScheme.inverseOnSurface,
            shadowElevation = 8.dp,
        ) {
            Row(
                Modifier.padding(start = 8.dp, top = 6.dp, bottom = 6.dp, end = 28.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AchievementBadge(shown, unlocked = true, size = 60.dp, modifier = Modifier.graphicsLayer { rotationZ = turn.value })
                Column {
                    Text(stringResource(R.string.achievement_unlocked_now), style = MaterialTheme.typography.labelMedium)
                    Text(stringResource(shown.look.title), style = MaterialTheme.typography.headlineSmall, maxLines = 1)
                }
            }
        }
    }
}
