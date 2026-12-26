package app.blockgrid.ui.statistics

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.RoundedPolygon
import app.blockgrid.R
import app.blockgrid.core.Statistics
import app.blockgrid.ui.HighscoreBadge
import app.blockgrid.ui.Page
import app.blockgrid.ui.formatScore

private class Fact(val icon: Int, val shape: RoundedPolygon, val label: Int, val value: Long, val tag: String)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun StatisticsScreen(statistics: Statistics, highscore: Long, onBack: () -> Unit) {
    Page(R.string.statistics, onBack) { padding ->
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .padding(padding)
                .fillMaxWidth()
                .wrapContentWidth(Alignment.CenterHorizontally)
                .widthIn(max = 640.dp)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (highscore > 0) HighscoreBadge(highscore, progress = 0f, height = 60.dp)
            if (statistics.games == 0) {
                Empty()
            } else {
                Facts(
                    listOf(
                        Fact(R.drawable.ic_play_arrow, MaterialShapes.Cookie4Sided, R.string.stat_games, statistics.games.toLong(), "stat_games"),
                        Fact(R.drawable.ic_average, MaterialShapes.Pill, R.string.stat_average, statistics.averageScore, "stat_average"),
                        Fact(R.drawable.ic_lines, MaterialShapes.Cookie7Sided, R.string.stat_lines, statistics.lines, "stat_lines"),
                        Fact(R.drawable.ic_flame, MaterialShapes.SoftBurst, R.string.stat_combo, statistics.bestCombo.toLong(), "stat_combo"),
                    ),
                )
                ScoreChart(statistics)
                Text(
                    stringResource(R.string.statistics_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
        }
    }
}

/** Two tiles per row, or all in one row where there is room. */
@Composable
private fun Facts(facts: List<Fact>) {
    val scheme = MaterialTheme.colorScheme
    val colors = listOf(
        scheme.primary to scheme.onPrimary, scheme.tertiary to scheme.onTertiary,
        scheme.secondary to scheme.onSecondary, scheme.primaryContainer to scheme.onPrimaryContainer,
    )
    BoxWithConstraints {
        val columns = if (maxWidth >= 560.dp) 4 else 2
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            facts.zip(colors).chunked(columns).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { (fact, color) -> FactTile(fact, color.first, color.second, Modifier.weight(1f)) }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun FactTile(fact: Fact, color: Color, onColor: Color, modifier: Modifier) {
    Surface(
        modifier.semantics(mergeDescendants = true) {},
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Box(Modifier.padding(bottom = 6.dp).size(40.dp).background(color, fact.shape.toShape()), contentAlignment = Alignment.Center) {
                Icon(painterResource(fact.icon), null, Modifier.size(22.dp), tint = onColor)
            }
            Text(formatScore(fact.value), style = MaterialTheme.typography.headlineSmall, maxLines = 1, modifier = Modifier.testTag(fact.tag))
            Text(stringResource(fact.label), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Empty() {
    Column(
        Modifier.padding(vertical = 32.dp).widthIn(max = 360.dp).testTag("statistics_empty"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            Modifier.size(168.dp).background(MaterialTheme.colorScheme.primaryContainer, MaterialShapes.Cookie9Sided.toShape()),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painterResource(R.drawable.ic_statistics), null, Modifier.size(88.dp),
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
        Text(
            stringResource(R.string.statistics_empty),
            Modifier.padding(top = 8.dp),
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
        )
        Text(
            stringResource(R.string.statistics_empty_text),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}
