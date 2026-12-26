package app.blockgrid.ui.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.RoundedPolygon
import app.blockgrid.R
import app.blockgrid.core.Achievement
import app.blockgrid.core.GameState
import app.blockgrid.ui.HighscoreBadge
import app.blockgrid.ui.formatScore
import app.blockgrid.ui.game.BlockSprites
import app.blockgrid.ui.theme.GameLooks
import app.blockgrid.ui.theme.LocalBlockStyle
import app.blockgrid.ui.theme.LocalLookMode
import app.blockgrid.ui.theme.LocalReducedMotion
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun HomeScreen(
    highscore: Long,
    gamesPlayed: Int,
    unlocked: Int,
    resumable: GameState?,
    zen: GameState?,
    onPlay: () -> Unit,
    onResume: () -> Unit,
    onZen: () -> Unit,
    onAchievements: () -> Unit,
    onStatistics: () -> Unit,
    onSettings: () -> Unit,
) {
    var confirm by rememberSaveable { mutableStateOf(false) }
    BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding()) {
        val wide = maxWidth > maxHeight
        val viewport = maxHeight
        val hero = if (wide) minOf(maxHeight * 0.48f, maxWidth * 0.4f) else minOf(maxWidth * 0.72f, maxHeight * 0.36f, 380.dp)
        val actions: @Composable () -> Unit = {
            Actions(highscore, resumable, onResume, onPlay = { if (resumable != null) confirm = true else onPlay() })
        }
        val tiles: @Composable () -> Unit = {
            Row(Modifier.widthIn(max = 420.dp).fillMaxWidth().height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Tile(
                    R.drawable.ic_zen, MaterialShapes.Flower, stringResource(R.string.zen),
                    zen?.let { formatScore(it.score) } ?: stringResource(R.string.zen_endless),
                    MaterialTheme.colorScheme.tertiary, MaterialTheme.colorScheme.onTertiary, Modifier.weight(1f).fillMaxHeight().testTag("zen"), onZen,
                )
                Tile(
                    R.drawable.ic_achievements, MaterialShapes.Sunny, stringResource(R.string.achievements),
                    stringResource(R.string.achievement_progress, "$unlocked", "${Achievement.entries.size}"),
                    MaterialTheme.colorScheme.secondary, MaterialTheme.colorScheme.onSecondary,
                    Modifier.weight(1f).fillMaxHeight().testTag("achievements"), onAchievements,
                )
                Tile(
                    R.drawable.ic_statistics, MaterialShapes.Cookie4Sided, stringResource(R.string.statistics),
                    pluralStringResource(R.plurals.games, gamesPlayed, gamesPlayed),
                    MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.onPrimary, Modifier.weight(1f).fillMaxHeight().testTag("statistics"), onStatistics,
                )
            }
        }
        if (wide) {
            Row(
                Modifier.fillMaxSize().padding(horizontal = 32.dp),
                horizontalArrangement = Arrangement.spacedBy(48.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    Modifier.weight(1f).widthIn(max = 420.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Emblem(Modifier.size(hero))
                    tiles()
                }
                Box(Modifier.weight(1f).widthIn(max = 420.dp).verticalScroll(rememberScrollState()).padding(vertical = 16.dp)) { actions() }
            }
            SettingsButton(onSettings, Modifier.align(Alignment.TopEnd))
        } else {
            // Scrolls only on tiny screens or with very large text; the button then moves along.
            Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                FittingHero(
                    viewport = viewport,
                    largest = hero,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
                    hero = { Emblem(Modifier) },
                ) {
                    Column(Modifier.widthIn(max = 420.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        actions()
                        tiles()
                    }
                }
                SettingsButton(onSettings, Modifier.align(Alignment.TopEnd))
            }
        }
    }
    if (confirm && resumable != null) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text(stringResource(R.string.discard_title)) },
            text = { Text(stringResource(R.string.discard_text, formatScore(resumable.score))) },
            confirmButton = {
                Button({ confirm = false; onPlay() }, shapes = ButtonDefaults.shapes()) { Text(stringResource(R.string.new_game)) }
            },
            dismissButton = {
                TextButton({ confirm = false }, shapes = ButtonDefaults.shapes()) { Text(stringResource(R.string.cancel)) }
            },
        )
    }
}

/** Gives [hero] the height that [content] leaves free in [viewport], so that everything is visible at once. */
@Composable
private fun FittingHero(viewport: Dp, largest: Dp, modifier: Modifier, hero: @Composable () -> Unit, content: @Composable () -> Unit) {
    Layout(contents = listOf(hero, content), modifier = modifier) { (heroes, contents), constraints ->
        val margin = 16.dp.roundToPx()
        val gap = 20.dp.roundToPx()
        val below = contents.single().measure(constraints.copy(minWidth = 0, minHeight = 0))
        val free = viewport.roundToPx() - 2 * margin - gap - below.height
        val side = minOf(free, largest.roundToPx(), constraints.maxWidth).coerceAtLeast(SMALLEST_HERO.roundToPx())
        val above = heroes.single().measure(Constraints.fixed(side, side))
        val used = side + gap + below.height
        val height = maxOf(viewport.roundToPx(), used + 2 * margin)
        layout(constraints.maxWidth, height) {
            val top = (height - used) / 2
            above.place((constraints.maxWidth - side) / 2, top)
            below.place((constraints.maxWidth - below.width) / 2, top + side + gap)
        }
    }
}

private val SMALLEST_HERO = 72.dp

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SettingsButton(onClick: () -> Unit, modifier: Modifier) {
    FilledTonalIconButton(
        onClick,
        shapes = IconButtonDefaults.shapes(),
        modifier = modifier.padding(16.dp).size(IconButtonDefaults.mediumContainerSize()),
    ) {
        Icon(painterResource(R.drawable.ic_settings), stringResource(R.string.settings))
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Actions(
    highscore: Long,
    resumable: GameState?,
    onResume: () -> Unit,
    onPlay: () -> Unit,
) {
    Column(
        Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            stringResource(R.string.app_name),
            style = MaterialTheme.typography.displayMedium,
            color = MaterialTheme.colorScheme.primary,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
        HighscoreBadge(highscore, progress = 0f, height = 60.dp)
        Spacer(Modifier)
        if (resumable != null) {
            BigButton(stringResource(R.string.resume), R.drawable.ic_play_arrow, onResume)
            Text(
                stringResource(R.string.resume_score, formatScore(resumable.score)),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            val height = ButtonDefaults.MediumContainerHeight
            FilledTonalButton(
                onPlay,
                shapes = ButtonDefaults.shapesFor(height),
                modifier = Modifier.fillMaxWidth().heightIn(min = height),
                contentPadding = ButtonDefaults.contentPaddingFor(height),
            ) {
                Text(stringResource(R.string.new_game), style = ButtonDefaults.textStyleFor(height))
            }
        } else {
            BigButton(stringResource(R.string.play), R.drawable.ic_play_arrow, onPlay)
        }
    }
}

/** A small way into another part of the app: an icon on a bold shape, a name and one live detail. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Tile(
    icon: Int, shape: RoundedPolygon, title: String, detail: String, color: Color, onColor: Color, modifier: Modifier, onClick: () -> Unit,
) {
    Surface(onClick, modifier, shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Column(Modifier.padding(horizontal = 4.dp, vertical = 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(48.dp).background(color, shape.toShape()), contentAlignment = Alignment.Center) {
                Icon(painterResource(icon), null, Modifier.size(28.dp), tint = onColor)
            }
            Spacer(Modifier.height(8.dp))
            Text(title, style = MaterialTheme.typography.labelLarge, maxLines = 1, softWrap = false)
            Text(
                detail, style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun BigButton(text: String, icon: Int, onClick: () -> Unit) {
    val height = ButtonDefaults.LargeContainerHeight
    Button(
        onClick,
        shapes = ButtonDefaults.shapesFor(height),
        modifier = Modifier.fillMaxWidth().heightIn(min = height).testTag("play"),
        contentPadding = ButtonDefaults.contentPaddingFor(ButtonDefaults.MediumContainerHeight),
    ) {
        Icon(painterResource(icon), null, Modifier.size(ButtonDefaults.iconSizeFor(height)))
        Spacer(Modifier.width(ButtonDefaults.iconSpacingFor(height)))
        Text(text, style = ButtonDefaults.textStyleFor(height), maxLines = 1)
    }
}

/** The app's own mark: interlocking pieces that drop into place one after the other. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Emblem(modifier: Modifier) {
    val look = GameLooks.resolve(0, MaterialTheme.colorScheme, LocalLookMode.current)
    val style = LocalBlockStyle.current
    val reducedMotion = LocalReducedMotion.current
    val drops = remember { List(EMBLEM.size) { Animatable(if (reducedMotion) 1f else 0f) } }
    LaunchedEffect(Unit) {
        drops.forEachIndexed { i, drop ->
            launch {
                delay(90L * i)
                drop.animateTo(1f, spring(dampingRatio = 0.52f, stiffness = 260f))
            }
        }
    }
    Box(modifier, contentAlignment = Alignment.Center) {
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.primaryContainer, MaterialShapes.Cookie9Sided.toShape()))
        Box(
            Modifier.fillMaxSize(0.56f).drawWithCache {
                val cell = this.size.width / 4
                val sprites = BlockSprites(look, cell, style)
                val images = sprites.blocks.map { it.asImageBitmap() }
                onDrawBehind {
                    EMBLEM.forEachIndexed { i, (color, cells) ->
                        val p = drops[i].value
                        withTransform({ translate(top = (p - 1f) * cell * 5f) }) {
                            for ((r, c) in cells) {
                                drawImage(images[color], Offset(c * cell, r * cell), alpha = (p * 2f).coerceIn(0f, 1f))
                            }
                        }
                    }
                }
            },
        )
    }
}

private val EMBLEM: List<Pair<Int, List<Pair<Int, Int>>>> = listOf(
    0 to listOf(3 to 0, 3 to 1, 3 to 2, 2 to 0),
    5 to listOf(3 to 3, 2 to 3, 1 to 3),
    2 to listOf(2 to 1, 2 to 2, 1 to 1, 1 to 2),
    3 to listOf(1 to 0, 0 to 0, 0 to 1),
    6 to listOf(0 to 2, 0 to 3),
)
