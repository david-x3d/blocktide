package app.blockgrid.ui.achievements

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.blockgrid.R
import app.blockgrid.core.Achievement
import app.blockgrid.core.Achievements
import app.blockgrid.ui.Page
import app.blockgrid.ui.formatScore

@Composable
fun AchievementsScreen(achievements: Achievements, onBack: () -> Unit) {
    Page(R.string.achievements, onBack) { padding ->
        BoxWithConstraints(
            Modifier
                .verticalScroll(rememberScrollState())
                .padding(padding)
                .fillMaxWidth()
                .wrapContentWidth(Alignment.CenterHorizontally)
                .widthIn(max = 840.dp)
                .padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            val columns = (maxWidth / 170.dp).toInt().coerceIn(2, 4)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Summary(achievements.unlocked.size)
                Achievement.entries.chunked(columns).forEach { row ->
                    Row(Modifier.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (achievement in row) Card(achievement, achievements, Modifier.weight(1f).fillMaxHeight())
                    }
                }
            }
        }
    }
}

@Composable
private fun Summary(count: Int) {
    val scheme = MaterialTheme.colorScheme
    val total = Achievement.entries.size
    Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.extraLarge, color = scheme.primaryContainer) {
        Row(
            Modifier.padding(horizontal = 24.dp, vertical = 18.dp),
            horizontalArrangement = Arrangement.spacedBy(20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(painterResource(R.drawable.ic_achievements), null, Modifier.size(48.dp), tint = scheme.onPrimaryContainer)
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    stringResource(R.string.achievements_count, count, total),
                    style = MaterialTheme.typography.titleLarge, color = scheme.onPrimaryContainer,
                    modifier = Modifier.testTag("achievements_count"),
                )
                Progress(count, total)
            }
        }
    }
}

/** Decorative; the text next to it says the same. */
@Composable
private fun Progress(value: Int, target: Int) {
    LinearProgressIndicator(
        progress = { value.toFloat() / target },
        modifier = Modifier.fillMaxWidth().clearAndSetSemantics {},
        color = MaterialTheme.colorScheme.primary,
        trackColor = MaterialTheme.colorScheme.surfaceContainerLowest,
    )
}

@Composable
private fun Card(achievement: Achievement, achievements: Achievements, modifier: Modifier) {
    val look = achievement.look
    val unlocked = achievements.isUnlocked(achievement)
    val state = stringResource(if (unlocked) R.string.achievement_unlocked else R.string.achievement_locked)
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier.semantics(mergeDescendants = true) { stateDescription = state }.testTag("achievement_${achievement.name}"),
        shape = MaterialTheme.shapes.extraLarge,
        color = if (unlocked) scheme.surfaceContainerHigh else scheme.surfaceContainerLow,
    ) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            AchievementBadge(achievement, unlocked, 92.dp)
            Text(
                stringResource(look.title),
                Modifier.padding(top = 12.dp),
                style = MaterialTheme.typography.titleMedium,
                color = if (unlocked) scheme.onSurface else scheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Text(
                stringResource(look.text, formatScore(achievement.target.toLong())),
                Modifier.padding(top = 2.dp),
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            if (!unlocked && achievement.target > 1) {
                val value = achievements.progress(achievement)
                Spacer(Modifier.weight(1f).padding(top = 12.dp))
                Progress(value, achievement.target)
                Text(
                    stringResource(R.string.achievement_progress, formatScore(value.toLong()), formatScore(achievement.target.toLong())),
                    Modifier.padding(top = 6.dp),
                    style = MaterialTheme.typography.labelMedium,
                    color = scheme.onSurfaceVariant,
                )
            }
        }
    }
}
