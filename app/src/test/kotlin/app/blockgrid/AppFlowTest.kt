package app.blockgrid

import android.graphics.Bitmap
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.lifecycle.ViewModelStore
import app.blockgrid.core.Achievement
import app.blockgrid.core.Achievements
import app.blockgrid.core.Board
import app.blockgrid.core.CellColors
import app.blockgrid.core.GameState
import app.blockgrid.core.PaletteSchedule
import app.blockgrid.core.Piece
import app.blockgrid.core.Shapes
import app.blockgrid.core.Statistics
import app.blockgrid.data.BlockStyle
import app.blockgrid.data.GameStore
import app.blockgrid.data.Saved
import app.blockgrid.data.Settings
import app.blockgrid.data.ThemeMode
import app.blockgrid.feedback.Haptics
import app.blockgrid.feedback.SoundPlayer
import app.blockgrid.ui.App
import app.blockgrid.ui.game.GameLayout
import java.io.File
import kotlin.random.Random
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** Drives the real app with real touch gestures. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "de-w412dp-h915dp-420dpi")
class AppFlowTest {
    @get:Rule val rule = createComposeRule()
    @get:Rule val folder = TemporaryFolder()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
    private lateinit var store: GameStore
    private lateinit var viewModel: GameViewModel
    private val models = ViewModelStore()

    private fun launch(settings: Settings = Settings(theme = ThemeMode.LIGHT), highscore: Long = 0, game: GameState? = null) =
        launch(Saved(settings, highscore, game))

    private fun launch(saved: Saved) {
        val dataStore = PreferenceDataStoreFactory.create(scope = scope) { File(folder.root, "game.preferences_pb") }
        store = GameStore(dataStore, scope)
        runBlocking { store.save(saved) }
        waitFor { runBlocking { store.load() } == saved }
        viewModel = GameViewModel(store, Random(1), Dispatchers.Unconfined).also { models.put("game", it) }
        rule.mainClock.autoAdvance = false
        val context = RuntimeEnvironment.getApplication()
        rule.setContent { App(viewModel, SoundPlayer(context), Haptics(context)) }
        waitFor { viewModel.loaded }
        frames(700)
    }

    private fun waitFor(condition: () -> Boolean) {
        val end = System.currentTimeMillis() + 5_000
        while (!condition()) {
            check(System.currentTimeMillis() < end) { "timed out" }
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            Thread.sleep(5)
        }
    }

    private fun frames(millis: Long) = rule.mainClock.advanceTimeBy(millis)

    private fun screenshot(name: String) {
        val dir = System.getProperty("screenshots").orEmpty()
        if (dir.isEmpty()) return
        val bitmap = rule.onRoot().captureToImage().asAndroidBitmap()
        File(dir).mkdirs()
        File(dir, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private val layout by lazy {
        val size = rule.onRoot().fetchSemanticsNode().size
        GameLayout.compute(size.width.toFloat(), size.height.toFloat(), rule.density.density)
    }

    private fun touchFor(slot: Int, row: Int, col: Int): Offset {
        val shape = viewModel.game!!.tray[slot]!!.shape
        val x = layout.slotCenterX(slot)
        val y = layout.trayCenterY
        val wantedX = layout.boardLeft + (col + shape.cols / 2f) * layout.cell
        val wantedY = layout.boardTop + (row + shape.rows / 2f) * layout.cell
        return Offset(
            x + (wantedX - layout.liftCenterX(shape, slot, x)) / GameLayout.DRAG_RATIO,
            y + (wantedY - layout.liftCenterY(shape, y)) / GameLayout.DRAG_RATIO,
        )
    }

    private fun pickUp(slot: Int) = rule.onRoot().performTouchInput { down(Offset(layout.slotCenterX(slot), layout.trayCenterY)) }

    private fun moveTo(slot: Int, row: Int, col: Int) {
        val to = touchFor(slot, row, col)
        rule.onRoot().performTouchInput { moveTo(to) }
    }

    private fun release() = rule.onRoot().performTouchInput { up() }

    private fun play(slot: Int, row: Int, col: Int) {
        pickUp(slot); frames(160); moveTo(slot, row, col); frames(60); release()
    }

    private fun shape(text: String) = Shapes.all.single { it.toString() == text }

    private fun board(vararg rows: String): Pair<Board, CellColors> {
        var bits = 0L
        var colors = CellColors()
        rows.forEachIndexed { r, line ->
            line.forEachIndexed { c, ch ->
                if (ch != '.') { bits = bits or Board.cellMask(r, c); colors = colors.painted(Board.cellMask(r, c), ch - '0') }
            }
        }
        return Board(bits) to colors
    }

    private fun seedFor(palette: Int) = (0..100_000).first { PaletteSchedule.paletteAt(it, 1) == palette }

    private fun demo(vararg pieces: String, combo: Int = 0, palette: Int = 0, score: Long = 4_484): GameState {
        val (bits, colors) = board(
            "..5.....", "..5.....", "0056.111", ".441....", ".441.3..", ".44.133.", "2222222.", "0..00.4.",
        )
        val step = if (palette == 0) 0 else 1
        return GameState(
            board = bits, colors = colors, combo = combo, bestCombo = combo, score = score, moves = 40, lines = 12,
            tray = List(3) { i -> pieces.getOrNull(i)?.let { Piece(shape(it), (i * 2 + 1) % 7) } },
            seed = if (palette == 0) 1 else seedFor(palette), paletteStep = step, nextPaletteAt = score + 5_000, bestAtStart = 21_680,
        )
    }

    @Test fun `first start, play and place a piece by dragging`() {
        launch()
        rule.onNodeWithText("Spielen").assertIsDisplayed()
        screenshot("home_first")
        rule.onNodeWithTag("play").performClick()
        frames(900)
        val piece = viewModel.game!!.tray[0]!!
        play(0, 2, 2)
        assertEquals(piece.shape.maskAt(2, 2), viewModel.game!!.board.bits)
        frames(900)
        rule.onNodeWithTag("score").assertTextEquals(piece.shape.cellCount.toString())
        waitFor { runBlocking { store.load() }.game == viewModel.game }
    }

    @Test fun `resuming, line preview, clear with combo`() {
        launch(highscore = 21_680, game = demo("#/#", "###", "##/##", combo = 3, palette = 1))
        screenshot("home_resume")
        rule.onNodeWithText("Weiterspielen").performClick()
        frames(900)
        screenshot("game")
        pickUp(0); frames(200); moveTo(0, 6, 7); frames(100)
        screenshot("drag_preview")
        release()
        assertEquals(4, viewModel.game!!.combo)
        assertEquals(4_484L + 2 + 400, viewModel.game!!.score)
        frames(130); screenshot("clear_1")
        frames(150); screenshot("clear_2")
        // The next piece goes down while the effects still run.
        pickUp(1); frames(32); moveTo(1, 3, 5); frames(16); release()
        assertNull(viewModel.game!!.tray[1])
        frames(1_500)
        rule.onNodeWithTag("score").assertTextEquals("4.889")
    }

    @Test fun `an occupied target sends the piece back`() {
        launch(highscore = 21_680, game = demo("###/###/###", "#", "##"))
        rule.onNodeWithTag("play").performClick()
        frames(900)
        val before = viewModel.game
        play(0, 3, 1)
        frames(800)
        assertEquals(before, viewModel.game)
        play(0, 0, 3)
        assertEquals("overlaps too", before, viewModel.game)
    }

    @Test fun `losing shows the result and Nochmal starts over`() {
        val (bits, colors) = board(
            "1.1.1.1.", ".2.2.2.2", "3.3.3.3.", ".4.4.4.4", "5.5.5.5.", ".6.6.6.6", "0.0.0.0.", ".1.1.1.1",
        )
        launch(highscore = 500, game = GameState(
            board = bits, colors = colors, score = 499, moves = 20, lines = 4, bestCombo = 2, bestAtStart = 500,
            nextPaletteAt = 6_000, tray = listOf(Piece(shape("#"), 0), Piece(shape("##"), 1), Piece(shape("##"), 2)),
        ))
        rule.onNodeWithTag("play").performClick()
        frames(900)
        play(0, 0, 1)
        // One gap closed: two neighbours never fit on this pattern.
        assertTrue(viewModel.game!!.isGameOver)
        frames(700); screenshot("game_over_fill")
        frames(2_500); screenshot("game_over")
        rule.onNodeWithTag("result").assertIsDisplayed()
        waitFor { runBlocking { store.load() }.game == null }
        rule.onNodeWithTag("again").performClick()
        frames(900)
        assertFalse(viewModel.game!!.isGameOver)
        assertEquals(0, viewModel.game!!.moves)
        val piece = viewModel.game!!.tray[1]!!
        play(1, 0, 0)
        assertEquals(piece.shape.cellCount.toLong(), viewModel.game!!.score)
    }

    @Test fun `undo takes back a clear, once, and the choice survives a restart`() {
        launch(highscore = 21_680, game = demo("#/#", "###", "##/##", combo = 3, palette = 1))
        rule.onNodeWithTag("play").performClick()
        frames(900)
        rule.onNodeWithTag("undo").assertIsNotEnabled()
        val before = viewModel.game!!
        play(0, 6, 7)
        frames(200)
        assertEquals(4, viewModel.game!!.combo)
        waitFor { runBlocking { store.load() }.before == before }
        rule.onNodeWithTag("undo").performClick()
        frames(900)
        screenshot("undone")
        assertEquals(before.copy(undoUsed = true), viewModel.game)
        rule.onNodeWithTag("score").assertTextEquals("4.484")
        rule.onNodeWithTag("undo").assertIsNotEnabled()
        waitFor { runBlocking { store.load() }.let { it.game == viewModel.game && it.before == null } }
        play(0, 6, 7)
        frames(200)
        assertEquals("the piece is back in the tray and works", 4, viewModel.game!!.combo)
        rule.onNodeWithTag("undo").assertIsNotEnabled()
    }

    @Test fun `the move that ended the game can be taken back`() {
        val (bits, colors) = board(
            "1.1.1.1.", ".2.2.2.2", "3.3.3.3.", ".4.4.4.4", "5.5.5.5.", ".6.6.6.6", "0.0.0.0.", ".1.1.1.1",
        )
        launch(highscore = 500, game = GameState(
            board = bits, colors = colors, score = 500, moves = 20, lines = 4, bestCombo = 2, bestAtStart = 500,
            nextPaletteAt = 6_000, tray = listOf(Piece(shape("#"), 0), Piece(shape("##"), 1), Piece(shape("##"), 2)),
        ))
        rule.onNodeWithTag("play").performClick()
        frames(900)
        play(0, 0, 1)
        assertEquals(501, viewModel.highscore)
        frames(3_500)
        rule.onNodeWithTag("undo_end").performScrollTo().performClick()
        frames(900)
        rule.onNodeWithTag("result").assertDoesNotExist()
        assertFalse(viewModel.game!!.isGameOver)
        assertEquals("the record of that move is gone too", 500, viewModel.highscore)
        waitFor { runBlocking { store.load() }.let { it.game == viewModel.game && it.highscore == 500L } }
        play(0, 0, 1)
        frames(3_500)
        rule.onNodeWithTag("result").assertIsDisplayed()
        rule.onNodeWithTag("undo_end").assertDoesNotExist()
    }

    @Test fun `zen makes room instead of ending and leaves the normal game alone`() {
        val (bits, colors) = board(
            "1.1.1.1.", ".2.2.2.2", "3.3.3.3.", ".4.4.4.4", "5.5.5.5.", ".6.6.6.6", "0.0.0.0.", ".1.1.1.1",
        )
        val normal = demo("#/#", "###", "##/##", combo = 3, palette = 1)
        val zen = GameState(
            board = bits, colors = colors, score = 30_000, moves = 20, lines = 4, bestCombo = 2, nextPaletteAt = 36_000, zen = true,
            tray = listOf(Piece(shape("#"), 0), Piece(shape("##"), 1), Piece(shape("##"), 2)),
        )
        launch(Saved(Settings(theme = ThemeMode.LIGHT), 21_680, normal, zen = zen))
        rule.onNodeWithTag("zen").performScrollTo().performClick()
        frames(900)
        play(0, 0, 1)
        frames(420); screenshot("zen_breather")
        assertFalse(viewModel.game!!.isGameOver)
        assertTrue(viewModel.game!!.board.filledCount < 33)
        assertEquals(30_001, viewModel.game!!.score)
        assertEquals(21_680, viewModel.highscore)
        frames(4_000)
        rule.onNodeWithTag("result").assertDoesNotExist()
        screenshot("zen")
        rule.onNodeWithTag("undo").performClick()
        frames(900)
        assertEquals(zen.copy(undoUsed = true), viewModel.game)
        waitFor { runBlocking { store.load() }.let { it.zen == viewModel.game && it.game == normal && it.zenOpen } }
        rule.onNodeWithContentDescription("Startseite").performClick()
        frames(900)
        screenshot("home_zen")
        rule.onNodeWithTag("play").performClick()
        frames(900)
        assertEquals("the normal game is untouched", normal, viewModel.game)
        assertEquals(zen.copy(undoUsed = true), viewModel.resumableZen)
    }

    @Test fun `starting zen over needs a confirmation`() {
        launch(Saved(Settings(theme = ThemeMode.LIGHT), 0, null, zen = demo("#/#", "###", "##/##").copy(zen = true), zenOpen = true))
        rule.onNodeWithTag("zen").performScrollTo().performClick()
        frames(900)
        rule.onNodeWithTag("restart").performClick()
        frames(400)
        rule.onNodeWithText("Abbrechen").performClick()
        frames(400)
        assertEquals(40, viewModel.game!!.moves)
        rule.onNodeWithTag("restart").performClick()
        frames(400)
        rule.onNodeWithText("Neu beginnen").performClick()
        frames(900)
        assertEquals(0, viewModel.game!!.moves)
        assertTrue(viewModel.game!!.zen)
    }

    @Test fun `statistics start with a friendly empty page`() {
        launch()
        rule.onNodeWithTag("statistics").performScrollTo().performClick()
        frames(900)
        rule.onNodeWithTag("statistics_empty").assertIsDisplayed()
        screenshot("statistics_empty")
    }

    private val history = listOf(
        1_240L, 3_870, 2_115, 8_902, 5_330, 640, 12_480, 7_215, 9_980, 4_410, 15_260, 11_035, 3_190, 21_680, 6_720, 13_845, 9_110, 17_390, 2_480, 12_904,
    )

    @Test fun `statistics show totals and single games`() {
        val statistics = Statistics(history.size, history.sum(), 812, 9, history)
        launch(Saved(Settings(theme = ThemeMode.LIGHT), 21_680, null, statistics = statistics))
        rule.onNodeWithTag("statistics").performScrollTo().performClick()
        frames(1_500)
        rule.onNodeWithTag("stat_games", useUnmergedTree = true).assertTextEquals("20")
        rule.onNodeWithTag("stat_lines", useUnmergedTree = true).assertTextEquals("812")
        rule.onNodeWithTag("chart_value").assertTextEquals("12.904")
        rule.onNodeWithTag("chart").performScrollTo()
        frames(300)
        screenshot("statistics")
        rule.onNodeWithTag("chart").performTouchInput { down(Offset(width * 0.99f, height / 2f)) }
        for (i in 1..20) rule.onNodeWithTag("chart").performTouchInput { moveBy(Offset(-width * 0.05f, 0f)) }
        rule.onNodeWithTag("chart").performTouchInput { up() }
        frames(300)
        rule.onNodeWithTag("chart_value").assertTextEquals("1.240")
        rule.onNodeWithTag("chart").performTouchInput { down(center); up() }
        rule.waitForIdle()
        frames(300)
        rule.onNodeWithTag("chart_value").assertTextEquals("9.980")
        rule.onNodeWithContentDescription("Zurück").performClick()
        frames(900)
        rule.onNodeWithTag("play").assertExists()
    }

    @Test @Config(qualifiers = "de-w915dp-h412dp-420dpi")
    fun `statistics in landscape and amoled`() {
        val scores = List(50) { history[it % 20] * (it + 10) / 30 }
        launch(Saved(Settings(theme = ThemeMode.DARK, amoled = true), 1_234_567, null, statistics = Statistics(130, 1_900_000, 6_012, 14, scores)))
        rule.onNodeWithTag("statistics").performClick()
        frames(1_500)
        screenshot("statistics_landscape")
        rule.mainClock.autoAdvance = true
        rule.onNodeWithTag("chart").performScrollTo()
        rule.mainClock.autoAdvance = false
        frames(300)
        screenshot("statistics_landscape_chart")
    }

    @Test fun `achievements are celebrated once, after the combo text`() {
        launch(highscore = 21_680, game = demo("#/#", "###", "##/##", combo = 4, palette = 1))
        rule.onNodeWithTag("play").performClick()
        frames(900)
        play(0, 6, 7)
        frames(500)
        rule.onNodeWithTag("unlock").assertDoesNotExist()
        frames(1_300)
        rule.onNodeWithText("Elektrisiert").assertIsDisplayed()
        screenshot("unlock")
        frames(3_200)
        rule.onNodeWithTag("unlock").assertDoesNotExist()
        rule.onNodeWithTag("undo").performClick()
        frames(900)
        play(0, 6, 7)
        frames(2_500)
        rule.onNodeWithTag("unlock").assertDoesNotExist()
        assertTrue(viewModel.achievements.isUnlocked(Achievement.COMBO_5))
        waitFor { runBlocking { store.load() }.achievements == viewModel.achievements }
    }

    @Test fun `the record banner goes first`() {
        launch(highscore = 21_680, game = demo("#/#", "###", "#", combo = 9, palette = 5, score = 21_600))
        rule.onNodeWithTag("play").performClick()
        frames(900)
        play(0, 6, 7)
        for (step in 1..24) {
            frames(100)
            rule.onNodeWithTag("unlock").assertDoesNotExist()
        }
        frames(2_000)
        rule.onNodeWithText("Neuer Highscore!").assertDoesNotExist()
        rule.onNodeWithText("Feuer und Flamme").assertIsDisplayed()
        rule.onNodeWithTag("unlock").performClick()
        frames(900)
        rule.onNodeWithTag("unlock").assertDoesNotExist()
    }

    private fun some() = Achievements().raisedTo(
        mapOf(
            Achievement.FIRST_LINE to 1L, Achievement.CROSS to 1, Achievement.FOUR_LINES to 3, Achievement.COMBO_5 to 5,
            Achievement.COMBO_10 to 7, Achievement.COLORS to 2, Achievement.LINES_500 to 312, Achievement.GAMES_25 to 11,
        ),
    )

    @Test @Config(qualifiers = "de-w412dp-h1700dp-420dpi")
    fun `achievements show badges and progress`() {
        launch(Saved(Settings(theme = ThemeMode.LIGHT), 21_680, null, achievements = some()))
        rule.onNodeWithTag("achievements").performScrollTo().performClick()
        frames(900)
        rule.onNodeWithTag("achievements_count").assertTextEquals("4 von 12 freigeschaltet")
        rule.onNodeWithTag("achievement_COMBO_10").assertTextContains("7 / 10")
        screenshot("achievements")
    }

    @Test @Config(qualifiers = "de-w412dp-h1700dp-420dpi")
    fun `all achievements unlocked`() {
        val all = Achievements().raisedTo(Achievement.entries.associateWith { it.target.toLong() })
        launch(Saved(Settings(theme = ThemeMode.DARK), 61_680, null, achievements = all))
        rule.onNodeWithTag("achievements").performScrollTo().performClick()
        frames(900)
        screenshot("achievements_all")
    }

    @Test @Config(qualifiers = "en-w915dp-h412dp-420dpi")
    fun `achievements in landscape and amoled`() {
        launch(Saved(Settings(theme = ThemeMode.DARK, amoled = true), 21_680, demo("#/#", combo = 4, palette = 5), achievements = some()))
        screenshot("home_landscape_amoled")
        rule.onNodeWithTag("achievements").performClick()
        frames(900)
        screenshot("achievements_landscape")
        rule.onNodeWithContentDescription("Back").performClick()
        frames(900)
        rule.onNodeWithTag("play").performClick()
        frames(900)
        screenshot("landscape_amoled")
    }

    private fun homeFits(name: String) {
        launch(settings = Settings(theme = ThemeMode.DARK), highscore = 35_257, game = demo("#/#", score = 14))
        screenshot(name)
        val screen = rule.onRoot().fetchSemanticsNode().size
        for (tag in listOf("play", "zen", "achievements", "statistics")) {
            val node = rule.onNodeWithTag(tag).fetchSemanticsNode()
            val bottom = node.positionInRoot.y + node.size.height
            assertTrue("$tag ends at $bottom of ${screen.height}", bottom <= screen.height)
        }
    }

    @Test @Config(qualifiers = "de-w360dp-h730dp-xhdpi") fun `home fits without scrolling`() = homeFits("home_fits")

    @Test @Config(qualifiers = "de-w360dp-h640dp-xhdpi") fun `home fits on short phones`() = homeFits("home_fits_short")

    @Test @Config(qualifiers = "en-w320dp-h533dp-hdpi")
    fun `home on small phones in English`() {
        launch(Saved(Settings(theme = ThemeMode.LIGHT), 1_234_567, demo("#/#", combo = 4, palette = 5).copy(zen = false), achievements = some()))
        screenshot("home_small")
        rule.mainClock.autoAdvance = true
        rule.onNodeWithTag("achievements").performScrollTo().assertIsDisplayed()
        screenshot("home_small_end")
        rule.onNodeWithTag("play").performScrollTo()
        rule.mainClock.autoAdvance = false
        rule.onNodeWithTag("play").performClick()
        frames(900)
        screenshot("game_small_high")
    }

    private fun scoreFits(score: Long) {
        launch(game = demo("#/#", score = score))
        rule.onNodeWithTag("play").performClick()
        frames(900)
        screenshot("score_$score")
        val results = mutableListOf<TextLayoutResult>()
        rule.onNodeWithTag("score").performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(results) }
        val result = results.single()
        val width = result.multiParagraph.maxIntrinsicWidth
        assertTrue("$score needs $width of ${layout.headerWidth} pixels", width <= layout.headerWidth)
    }

    @Test fun `scores with five digits fit`() = scoreFits(30000)

    @Test fun `scores with six digits fit`() = scoreFits(888888)

    @Test fun `scores with seven digits fit`() = scoreFits(8888888)

    @Test fun `beating the highscore celebrates`() {
        launch(highscore = 21_680, game = demo("#/#", "###", "#", combo = 7, palette = 5, score = 21_600))
        rule.onNodeWithTag("play").performClick()
        frames(900)
        play(0, 6, 7)
        assertTrue(viewModel.highscore > 21_680)
        frames(900)
        screenshot("record")
        rule.onNodeWithText("Neuer Highscore!").assertIsDisplayed()
        frames(3_500)
        rule.onNodeWithText("Neuer Highscore!").assertDoesNotExist()
    }

    @Test fun `palette changes as a wave`() {
        launch(highscore = 21_680, game = demo("#/#", "###", "#", combo = 1, palette = 13).copy(nextPaletteAt = 4_500))
        rule.onNodeWithTag("play").performClick()
        frames(900)
        play(0, 6, 7)
        assertEquals(2, viewModel.game!!.paletteStep)
        frames(420); screenshot("palette_wave")
    }

    @Test fun `settings are applied and stored`() {
        launch()
        rule.onNodeWithContentDescription("Einstellungen").performClick()
        frames(900)
        screenshot("settings")
        rule.onNodeWithTag("setting_Schlaue Teile").performScrollTo().performClick()
        rule.onNodeWithTag("setting_Sound").performScrollTo().performClick()
        rule.onNodeWithTag("setting_AMOLED-Schwarz").performScrollTo().performClick()
        rule.onNodeWithText("Dunkel").performScrollTo().performClick()
        rule.onNodeWithTag("style_GLASS").performScrollTo().performClick()
        frames(900)
        screenshot("settings_amoled")
        val expected = Settings(fairPieces = false, sound = false, amoled = true, theme = ThemeMode.DARK, blockStyle = BlockStyle.GLASS)
        assertEquals(expected, viewModel.settings)
        waitFor { runBlocking { store.load() }.settings == expected }
        rule.onNodeWithContentDescription("Zurück").performClick()
        frames(900)
        assertNotNull(rule.onNodeWithTag("play").fetchSemanticsNode())
    }

    @Test @Config(qualifiers = "de-w915dp-h412dp-420dpi")
    fun `landscape is playable down to the last row`() {
        launch(highscore = 21_680, game = demo("#", "#../.#./..#", ".#/#.", combo = 2, palette = 2))
        screenshot("home_landscape")
        rule.onNodeWithTag("play").performScrollTo().performClick()
        frames(900)
        screenshot("landscape")
        play(0, 7, 7)
        assertTrue(viewModel.game!!.board.isFilled(7, 7))
    }

    @Test @Config(qualifiers = "de-w320dp-h533dp-hdpi")
    fun `small phones work`() {
        launch(highscore = 21_680, game = demo("#/#/#/#/#", "#####", "###/###/###", combo = 2, palette = 12))
        rule.onNodeWithTag("play").performScrollTo().performClick()
        frames(900)
        screenshot("small")
        play(1, 0, 3)
        assertNull(viewModel.game!!.tray[1])
    }
}
