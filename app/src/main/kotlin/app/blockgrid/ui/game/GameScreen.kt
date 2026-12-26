package app.blockgrid.ui.game

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import app.blockgrid.GameViewModel
import app.blockgrid.R
import app.blockgrid.core.Achievement
import app.blockgrid.core.GameState
import app.blockgrid.feedback.Haptics
import app.blockgrid.feedback.SoundPlayer
import app.blockgrid.ui.HighscoreBadge
import app.blockgrid.ui.SystemBarIcons
import app.blockgrid.ui.ZenBadge
import app.blockgrid.ui.achievements.UnlockToast
import app.blockgrid.ui.animateCount
import app.blockgrid.ui.formatScore
import app.blockgrid.ui.theme.GameLook
import app.blockgrid.ui.theme.GameLooks
import app.blockgrid.ui.theme.HeroFont
import app.blockgrid.ui.theme.LocalBlockStyle
import app.blockgrid.ui.theme.LocalLookMode
import app.blockgrid.ui.theme.LocalReducedMotion
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

@Composable
fun GameScreen(
    viewModel: GameViewModel,
    sounds: SoundPlayer,
    haptics: Haptics,
    onHome: () -> Unit,
    onSettings: () -> Unit,
) {
    val game = viewModel.game ?: return
    val reducedMotion = LocalReducedMotion.current
    val stage = remember { GameStage() }
    val renderer = remember { GameRenderer(stage) }
    val scheme = MaterialTheme.colorScheme
    val mode = LocalLookMode.current
    val palette = game.palette
    val look = remember(palette, scheme, mode) { GameLooks.resolve(palette, scheme, mode) }

    stage.reducedMotion = reducedMotion
    stage.particlesEnabled = viewModel.settings.particles
    renderer.style = LocalBlockStyle.current

    // A look that changes together with the palette rolls in as a wave, a theme change is instant.
    var shownPalette by remember { mutableIntStateOf(palette) }
    LaunchedEffect(look) {
        stage.changeLook(look, animated = shownPalette != palette && game.moves > 0)
        shownPalette = palette
    }
    LaunchedEffect(stage) { stage.run() }

    var record by remember { mutableStateOf(false) }
    val over = game.isGameOver
    var finishedBefore by remember { mutableStateOf(over) }
    LaunchedEffect(over) {
        if (!over) {
            finishedBefore = false
            return@LaunchedEffect
        }
        stage.startFill()
        if (finishedBefore && stage.fillTime == 0f) {
            // Coming back to a finished game, for example from the settings: show the result at once.
            stage.skipFill()
            return@LaunchedEffect
        }
        sounds.gameOver()
        haptics.gameOver()
    }

    val measurer = rememberTextMeasurer(cacheSize = 16)
    val resources = LocalResources.current
    val density = LocalDensity.current

    fun textStyle(px: Float) = with(density) { TextStyle(fontFamily = HeroFont, fontSize = px.toSp()) }

    LaunchedEffect(game) {
        val breather = viewModel.breather
        if (breather != null && stage.sweep(breather)) {
            // Waits for a combo text of the same move to leave.
            val busy = stage.texts.any { it.big && it.layout != null }
            stage.layout?.let { l ->
                stage.showText(
                    measurer.measure(resources.getString(R.string.zen_breather), textStyle(l.cell * 0.85f), maxLines = 1),
                    l.boardLeft + l.boardSize / 2, l.boardTop + l.boardSize / 2, big = true, delay = if (busy) 1.1f else 0.2f,
                )
            }
            sounds.clear(combo = 1, lines = 1)
            haptics.snap()
        }
        stage.sync(game)
    }

    fun drop() {
        val slot = stage.heldSlot
        if (slot < 0) return
        val target = stage.preview
        val result = target?.let { viewModel.place(slot, it.row, it.col) }
        if (result == null) {
            // Letting go over the tray is a change of mind, not a mistake.
            val overBoard = stage.layout?.let { stage.centerY(slot) < it.boardBottom } == true
            stage.cancelDrag()
            if (overBoard) sounds.invalid()
            return
        }
        stage.placed(result)
        val l = stage.layout ?: return
        val x = l.boardLeft + (result.col + result.piece.shape.cols / 2f) * l.cell
        val y = l.boardTop + (result.row + result.piece.shape.rows / 2f) * l.cell
        val lines = result.lines
        val combo = result.after.combo
        val power = GameStage.intensity(lines, combo)
        val points = "+" + formatScore(result.points)
        stage.showText(
            measurer.measure(points, textStyle(l.cell * (if (lines > 0) 0.62f + 0.3f * power else 0.42f)), maxLines = 1),
            x, y - l.cell * 0.4f, big = false, delay = 0f,
        )
        if (lines > 0) {
            sounds.clear(combo, lines)
            haptics.clear(combo, lines)
            val shout = when {
                // The record banner takes this spot.
                result.isNewRecord -> null
                combo >= 2 -> resources.getString(R.string.combo, combo)
                lines >= 2 -> resources.getString(R.string.lines_cleared, lines)
                else -> null
            }
            if (shout != null) {
                stage.showText(
                    measurer.measure(shout, textStyle(l.cell * (0.95f + 0.55f * power)), maxLines = 1),
                    l.boardLeft + l.boardSize / 2, if (y - l.cell * 2.5f > l.boardTop + l.cell * 0.6f) y - l.cell * 2.5f else y + l.cell * 1.6f,
                    big = true, delay = 0.08f,
                )
            }
        } else {
            sounds.place()
            haptics.snap()
        }
        if (result.isNewRecord) record = true
    }

    fun undo() {
        stage.rewind()
        record = false
        if (!viewModel.undo()) return
        sounds.pickup()
        haptics.snap()
    }

    var restart by rememberSaveable { mutableStateOf(false) }
    if (restart) {
        AlertDialog(
            onDismissRequest = { restart = false },
            title = { Text(stringResource(R.string.zen_restart_title)) },
            text = { Text(stringResource(R.string.zen_restart_text, formatScore(game.score))) },
            confirmButton = {
                Button({ restart = false; stage.reset(); viewModel.newZenGame() }, shapes = ButtonDefaults.shapes()) {
                    Text(stringResource(R.string.zen_restart))
                }
            },
            dismissButton = {
                TextButton({ restart = false }, shapes = ButtonDefaults.shapes()) { Text(stringResource(R.string.cancel)) }
            },
        )
    }

    if (record) {
        LaunchedEffect(Unit) {
            delay(250)
            stage.celebrate()
            sounds.highscore()
            haptics.celebrate()
            delay(2_300)
            record = false
        }
    }

    // Unlocks wait their turn: first the combo text, then the record banner, then one after another.
    var unlock by remember { mutableStateOf<Achievement?>(null) }
    var unlockVisible by remember { mutableStateOf(false) }
    LaunchedEffect(viewModel) {
        while (true) {
            snapshotFlow { !record && viewModel.freshUnlocks.isNotEmpty() }.first { it }
            delay(900)
            if (record) continue
            unlock = viewModel.freshUnlocks.removeAt(0)
            unlockVisible = true
            sounds.unlock()
            haptics.celebrate()
            withTimeoutOrNull(2_800) { snapshotFlow { unlockVisible }.first { !it } }
            unlockVisible = false
            delay(350)
        }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { stage.cancelDrag() }

    val currentDrop by rememberUpdatedState(::drop)
    SystemBarIcons(dark = look.backgroundTop.luminance() > 0.30f)

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val insets = WindowInsets.safeDrawing
        val direction = LocalLayoutDirection.current
        val layout = GameLayout.compute(
            constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat(), density.density,
            insets.getLeft(density, direction).toFloat(), insets.getTop(density).toFloat(),
            insets.getRight(density, direction).toFloat(), insets.getBottom(density).toFloat(),
        )
        LaunchedEffect(layout) { stage.resize(layout) }

        val filled = game.board.filledCount
        val boardText = stringResource(R.string.board_description, filled)
        Box(
            Modifier
                .fillMaxSize()
                .testTag("stage")
                .semantics { contentDescription = boardText }
                .drawBehind { with(renderer) { drawBoard() } },
        )
        Header(viewModel, game, look, layout, ::undo, { if (game.moves > 0) restart = true }, onHome, onSettings)
        Box(
            Modifier
                .fillMaxSize()
                .drawBehind { with(renderer) { drawEffects() } },
        )
        // Only the tray strip takes touches; a drag that starts there is followed everywhere.
        Tray(game, layout) { modifier ->
            modifier
                .systemGestureExclusion()
                .pointerInput(layout) {
                    val originX = layout.trayLeft - TRAY_MARGIN * layout.density
                    val originY = layout.trayTop - TRAY_MARGIN * layout.density
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val x = down.position.x + originX
                        val y = down.position.y + originY
                        val slot = layout.slotAt(x, y) ?: return@awaitEachGesture
                        if (!stage.pick(slot, x, y)) return@awaitEachGesture
                        down.consume()
                        sounds.pickup()
                        var finished = false
                        try {
                            while (!finished) {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (change.changedToUpIgnoreConsumed()) {
                                    finished = true
                                    currentDrop()
                                } else {
                                    stage.drag(change.position.x + originX, change.position.y + originY)
                                }
                                change.consume()
                            }
                        } finally {
                            if (!finished) stage.cancelDrag()
                        }
                    }
                }
        }
        RecordBanner(record, layout)

        if (over && !stage.fillDone) {
            Box(Modifier.fillMaxSize().clickable(remember { MutableInteractionSource() }, indication = null) { stage.skipFill() })
        }
        Result(
            visible = over && stage.fillDone,
            game = game,
            highscore = viewModel.highscore,
            onUndo = if (viewModel.canUndo) ::undo else null,
            onAgain = {
                record = false
                stage.reset()
                viewModel.newGame()
            },
            onHome = onHome,
        )
        // Above everything, but over the header only: the board and its texts stay free.
        fun dp(px: Float): Dp = with(density) { px.toDp() }
        Box(
            Modifier.absoluteOffset(dp(layout.headerLeft), dp(layout.headerTop)).width(dp(layout.headerWidth)),
            contentAlignment = Alignment.TopCenter,
        ) {
            UnlockToast(unlockVisible, unlock, onDismiss = { unlockVisible = false })
        }
    }
}

private const val TRAY_MARGIN = 20

@Composable
private fun Tray(game: GameState, layout: GameLayout, touch: (Modifier) -> Modifier) {
    val density = LocalDensity.current
    fun dp(px: Float): Dp = with(density) { px.toDp() }
    Row(
        touch(
            Modifier
                .absoluteOffset(dp(layout.trayLeft) - TRAY_MARGIN.dp, dp(layout.trayTop) - TRAY_MARGIN.dp)
                .requiredSizeFromStart(dp(layout.trayWidth) + (2 * TRAY_MARGIN).dp, dp(layout.trayHeight) + (2 * TRAY_MARGIN).dp)
                .testTag("tray"),
        ),
    ) {
        game.tray.forEachIndexed { i, piece ->
            val text = piece?.let {
                val fits = remember(game.board, it.shape) { game.board.fitsAnywhere(it.shape) }
                stringResource(
                    if (fits) R.string.piece_description else R.string.piece_description_blocked,
                    i + 1, it.shape.cols, it.shape.rows,
                )
            }
            Spacer(
                Modifier.weight(1f).fillMaxSize().then(
                    if (text != null) Modifier.semantics { contentDescription = text } else Modifier,
                ),
            )
        }
    }
}

private fun Modifier.requiredSizeFromStart(width: Dp, height: Dp) = size(width, height)

@Composable
private fun Header(
    viewModel: GameViewModel,
    game: GameState,
    look: GameLook,
    layout: GameLayout,
    onUndo: () -> Unit,
    onRestart: () -> Unit,
    onHome: () -> Unit,
    onSettings: () -> Unit,
) {
    val density = LocalDensity.current
    fun dp(px: Float): Dp = with(density) { px.toDp() }
    val content by animateColorAsState(look.onBackground, MaterialTheme.motionScheme.slowEffectsSpec(), label = "content")
    Column(
        Modifier
            .absoluteOffset(dp(layout.headerLeft), dp(layout.headerTop))
            .size(dp(layout.headerWidth), dp(layout.headerHeight)),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            val best = viewModel.highscore
            val narrow = layout.headerWidth < 330 * layout.density
            val height = if (narrow) 32.dp else 40.dp
            if (game.zen) {
                ZenBadge(height = height)
            } else {
                HighscoreBadge(best, progress = if (best == 0L) 0f else (game.score.toDouble() / best).toFloat(), height = height)
            }
            Spacer(Modifier.weight(1f))
            val colors = IconButtonDefaults.iconButtonColors(contentColor = content, disabledContentColor = content.copy(alpha = 0.3f))
            IconButton(onUndo, enabled = viewModel.canUndo, shapes = IconButtonDefaults.shapes(), colors = colors, modifier = Modifier.testTag("undo")) {
                Icon(painterResource(R.drawable.ic_undo), stringResource(R.string.undo))
            }
            if (game.zen) {
                IconButton(onRestart, shapes = IconButtonDefaults.shapes(), colors = colors, modifier = Modifier.testTag("restart")) {
                    Icon(painterResource(R.drawable.ic_replay), stringResource(R.string.zen_restart))
                }
            }
            IconButton(onHome, shapes = IconButtonDefaults.shapes(), colors = colors) {
                Icon(painterResource(R.drawable.ic_home), stringResource(R.string.home))
            }
            IconButton(onSettings, shapes = IconButtonDefaults.shapes(), colors = colors) {
                Icon(painterResource(R.drawable.ic_settings), stringResource(R.string.settings))
            }
        }
        Score(game, look, content, Modifier.fillMaxWidth().weight(1f))
    }
}

/** The running score. While a combo is alive, a turning shape glows behind it and grows with the combo. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Score(game: GameState, look: GameLook, content: Color, modifier: Modifier) {
    val reducedMotion = LocalReducedMotion.current
    val shown by animateCount(game.score)
    val active = game.combo > 0
    val size by animateFloatAsState(
        if (active) 1f + 0.05f * game.combo.coerceAtMost(8) else 0f,
        spring(dampingRatio = 0.5f, stiffness = 300f), label = "combo size",
    )
    val accent by animateColorAsState(look.accent, label = "accent")
    // Fades as the combo is about to run out.
    val strength by animateFloatAsState(1f - 0.28f * game.idleMoves, label = "combo strength")
    val bump = remember { Animatable(1f) }
    LaunchedEffect(game.score) {
        if (game.score > 0 && !reducedMotion) {
            bump.snapTo(1.12f)
            bump.animateTo(1f, spring(dampingRatio = 0.4f, stiffness = 500f))
        }
    }
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val height = maxHeight
        if (size > 0.01f) {
            val turn = if (reducedMotion) {
                null
            } else {
                rememberInfiniteTransition(label = "turn").animateFloat(
                    0f, 360f, infiniteRepeatable(tween(16_000, easing = LinearEasing), RepeatMode.Restart), label = "turn",
                )
            }
            Box(
                Modifier
                    .requiredSize(height * 0.98f)
                    .graphicsLayer {
                        scaleX = size
                        scaleY = size
                        rotationZ = turn?.value ?: 0f
                        alpha = strength
                    }
                    .background(accent, MaterialShapes.Cookie12Sided.toShape()),
            )
        }
        val text = formatScore(shown)
        val measurer = rememberTextMeasurer()
        val style = LocalTextStyle.current.copy(fontFamily = HeroFont)
        val font: TextUnit = with(LocalDensity.current) {
            // Digits and separators differ in width, so the text is measured. With only zeros, the widest
            // digits, the size stays calm while the number counts up.
            val wide = text.map { if (it.isDigit()) '0' else it }.joinToString("").padStart(3, '0')
            val reference = 100.dp
            val width = remember(wide, measurer, style) {
                measurer.measure(wide, style.copy(fontSize = reference.toSp()), maxLines = 1, softWrap = false).size.width.toDp()
            }
            minOf(height * 0.74f, reference * (maxWidth * 0.94f / width)).toSp()
        }
        Text(
            text,
            color = if (active) look.onAccent else content,
            fontSize = font,
            lineHeight = font,
            style = style,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier
                .testTag("score")
                .graphicsLayer { scaleX = bump.value; scaleY = bump.value },
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun RecordBanner(visible: Boolean, layout: GameLayout) {
    val density = LocalDensity.current
    fun dp(px: Float): Dp = with(density) { px.toDp() }
    val motion = MaterialTheme.motionScheme
    Box(
        Modifier.absoluteOffset(dp(layout.boardLeft), dp(layout.boardTop)).size(dp(layout.boardSize)),
        contentAlignment = Alignment.Center,
    ) {
        AnimatedVisibility(
            visible,
            enter = scaleIn(motion.slowSpatialSpec(), initialScale = 0.3f) + fadeIn(motion.fastEffectsSpec()),
            exit = scaleOut(motion.defaultEffectsSpec(), targetScale = 0.8f) + fadeOut(motion.defaultEffectsSpec()),
        ) {
            val spin = remember { Animatable(-60f) }
            val reducedMotion = LocalReducedMotion.current
            LaunchedEffect(Unit) {
                if (reducedMotion) spin.snapTo(0f) else spin.animateTo(0f, spring(dampingRatio = 0.45f, stiffness = 90f))
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(contentAlignment = Alignment.Center) {
                    Box(
                        Modifier
                            .size(132.dp)
                            .graphicsLayer { rotationZ = spin.value }
                            .background(MaterialTheme.colorScheme.tertiaryContainer, MaterialShapes.Sunny.toShape()),
                    )
                    Icon(
                        painterResource(R.drawable.ic_trophy), null, Modifier.size(64.dp),
                        tint = MaterialTheme.colorScheme.onTertiaryContainer,
                    )
                }
                Surface(
                    Modifier.absoluteOffset(y = (-14).dp).semantics { liveRegion = LiveRegionMode.Polite },
                    shape = MaterialTheme.shapes.extraLarge,
                    color = MaterialTheme.colorScheme.tertiary,
                ) {
                    Text(
                        stringResource(R.string.new_record),
                        Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
                        style = MaterialTheme.typography.headlineSmall,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Result(
    visible: Boolean,
    game: GameState,
    highscore: Long,
    onUndo: (() -> Unit)?,
    onAgain: () -> Unit,
    onHome: () -> Unit,
) {
    val motion = MaterialTheme.motionScheme
    AnimatedVisibility(
        visible,
        enter = slideInVertically(motion.slowSpatialSpec()) { it / 2 } + fadeIn(motion.defaultEffectsSpec()),
        exit = slideOutVertically(motion.fastEffectsSpec()) { it / 4 } + fadeOut(motion.fastEffectsSpec()),
    ) {
        Box(Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp), contentAlignment = Alignment.Center) {
            Surface(
                Modifier.widthIn(max = 440.dp).testTag("result"),
                shape = MaterialTheme.shapes.extraExtraLarge,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shadowElevation = 12.dp,
            ) {
                Column(
                    Modifier.verticalScroll(rememberScrollState()).padding(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    val record = game.beatsRecord
                    Text(
                        stringResource(if (record) R.string.new_record else R.string.game_over),
                        style = MaterialTheme.typography.headlineSmall,
                        color = if (record) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                    )
                    val shown by animateCount(game.score, start = 0L, durationMillis = 900)
                    val text = formatScore(shown)
                    Text(
                        text,
                        style = MaterialTheme.typography.displayLarge.let {
                            if (text.length > 7) it.copy(fontSize = it.fontSize * 7 / text.length) else it
                        },
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Stat(stringResource(R.string.highscore), formatScore(highscore), Modifier.weight(1.2f))
                        Stat(stringResource(R.string.stat_lines), formatScore(game.lines.toLong()), Modifier.weight(1f))
                        Stat(stringResource(R.string.stat_combo), formatScore(game.bestCombo.toLong()), Modifier.weight(1f))
                    }
                    val height = ButtonDefaults.LargeContainerHeight
                    Button(
                        onAgain,
                        shapes = ButtonDefaults.shapesFor(height),
                        modifier = Modifier.fillMaxWidth().heightIn(min = height).testTag("again"),
                        contentPadding = ButtonDefaults.contentPaddingFor(height),
                    ) {
                        Icon(painterResource(R.drawable.ic_replay), null, Modifier.size(ButtonDefaults.iconSizeFor(height)))
                        Spacer(Modifier.width(ButtonDefaults.iconSpacingFor(height)))
                        Text(stringResource(R.string.again), style = ButtonDefaults.textStyleFor(height), maxLines = 1)
                    }
                    if (onUndo != null) {
                        val medium = ButtonDefaults.MediumContainerHeight
                        FilledTonalButton(
                            onUndo,
                            shapes = ButtonDefaults.shapesFor(medium),
                            modifier = Modifier.fillMaxWidth().heightIn(min = medium).testTag("undo_end"),
                            contentPadding = ButtonDefaults.contentPaddingFor(medium),
                        ) {
                            Icon(painterResource(R.drawable.ic_undo), null, Modifier.size(ButtonDefaults.iconSizeFor(medium)))
                            Spacer(Modifier.width(ButtonDefaults.iconSpacingFor(medium)))
                            Text(stringResource(R.string.undo), style = ButtonDefaults.textStyleFor(medium), maxLines = 1)
                        }
                    }
                    TextButton(onHome, shapes = ButtonDefaults.shapes()) { Text(stringResource(R.string.home)) }
                }
            }
        }
    }
}

@Composable
private fun Stat(label: String, value: String, modifier: Modifier) {
    Surface(modifier, shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerHighest) {
        Column(Modifier.padding(horizontal = 8.dp, vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, style = MaterialTheme.typography.titleLarge, maxLines = 1)
            Text(
                label, style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
