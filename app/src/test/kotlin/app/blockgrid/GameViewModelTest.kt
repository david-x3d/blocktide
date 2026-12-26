package app.blockgrid

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import app.blockgrid.core.Achievement
import app.blockgrid.core.Board
import app.blockgrid.core.GameState
import app.blockgrid.core.Piece
import app.blockgrid.core.Shapes
import app.blockgrid.core.Statistics
import app.blockgrid.data.GameStore
import app.blockgrid.data.Saved
import app.blockgrid.data.Settings
import java.io.File
import kotlin.random.Random
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** Saving, dealing and undo without any UI. New pieces only arrive when [deal] is called. */
@OptIn(ExperimentalCoroutinesApi::class)
class GameViewModelTest {
    @get:Rule val folder = TemporaryFolder()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
    private val dataStore by lazy { PreferenceDataStoreFactory.create(scope = scope) { File(folder.root, "game.preferences_pb") } }
    private val store by lazy { GameStore(dataStore, scope) }
    private val dealer = StandardTestDispatcher()

    @Before fun setUp() = Dispatchers.setMain(Dispatchers.Unconfined)

    @After fun tearDown() {
        scope.cancel()
        Dispatchers.resetMain()
    }

    private fun waitFor(condition: () -> Boolean) {
        val end = System.currentTimeMillis() + 5_000
        while (!condition()) {
            check(System.currentTimeMillis() < end) { "timed out" }
            Thread.sleep(5)
        }
    }

    private fun load() = runBlocking { store.load() }
    private fun deal() = dealer.scheduler.advanceUntilIdle()

    /** Starts the app with what is currently stored. */
    private fun start() = GameViewModel(store, Random(1), dealer).also { model -> waitFor { model.loaded } }

    private fun start(saved: Saved): GameViewModel {
        store.save(saved)
        waitFor { load() == saved }
        return start()
    }

    private fun piece(text: String, color: Int = 0) = Piece(Shapes.all.single { it.toString() == text }, color)

    private fun state(vararg pieces: String?, board: Board = Board.EMPTY) = GameState(
        board = board, tray = List(3) { i -> pieces.getOrNull(i)?.let { piece(it, i) } }, moves = 5, nextPaletteAt = 5_000,
    )

    @Test fun `data of version 1_0_4 loads unchanged`() {
        runBlocking {
            dataStore.edit {
                it[longPreferencesKey("highscore")] = 21_680
                it[stringPreferencesKey("game")] = "1;1027;1;1026;0;22:1,-,0:4;1284;2;1;17;9;3;5000;-77;1;11870"
                it[booleanPreferencesKey("sound")] = false
                it[stringPreferencesKey("theme")] = "DARK"
            }
        }
        val model = start()
        assertEquals(21_680, model.highscore)
        assertEquals(1284, model.resumable!!.score)
        assertEquals(Settings(sound = false, theme = app.blockgrid.data.ThemeMode.DARK), model.settings)
        assertFalse(model.canUndo)
        assertTrue("the old highscore counts", model.achievements.isUnlocked(Achievement.SCORE_10K))
        assertTrue("but silently", model.freshUnlocks.isEmpty())
        model.place(2, 7, 7)
        assertTrue(model.canUndo)
        waitFor { load().game == model.game }
    }

    @Test fun `undo after new pieces were dealt brings back the old tray`() {
        val before = state("##")
        val model = start(Saved(Settings(), 100, before))
        model.place(0, 0, 0)
        deal()
        assertEquals(3, model.game!!.tray.count { it != null })
        assertTrue(model.undo())
        assertEquals(before.copy(undoUsed = true), model.game)
        assertFalse(model.undo())
    }

    @Test fun `undo while new pieces are still being computed discards them`() {
        val before = state("##")
        val model = start(Saved(Settings(), 100, before))
        model.place(0, 0, 0)
        assertTrue(model.game!!.needsTray)
        assertTrue(model.undo())
        deal()
        assertEquals(before.copy(undoUsed = true), model.game)
        model.place(0, 3, 3)
        deal()
        assertFalse(model.game!!.needsTray)
        assertFalse("used up for the rest of the game", model.canUndo)
        model.newGame()
        deal()
        model.place(0, 0, 0)
        assertTrue("a new game brings a new undo", model.canUndo)
    }

    @Test fun `undo and its use survive a restart`() {
        val before = state("##", "#")
        start(Saved(Settings(), 100, before)).place(0, 0, 0)
        waitFor { load().before == before }
        val second = start()
        assertTrue(second.undo())
        assertEquals(before.copy(undoUsed = true), second.game)
        second.place(0, 0, 0)
        waitFor { load().game == second.game }
        assertFalse(start().canUndo)
    }

    @Test fun `undo takes back a highscore only if this move has set it`() {
        val model = start(Saved(Settings(), 1_001, state("##", "#").copy(score = 1_000, bestAtStart = 800)))
        model.place(0, 0, 0)
        assertEquals(1_002, model.highscore)
        model.undo()
        assertEquals(1_000, model.highscore)

        val other = start(Saved(Settings(), 5_000, state("##", "#").copy(score = 1_000, bestAtStart = 5_000)))
        other.place(0, 0, 0)
        other.undo()
        assertEquals(5_000, other.highscore)
    }

    @Test fun `zen and normal game live side by side and pieces reach the right one`() {
        val model = start(Saved(Settings(), 100, state("##")))
        model.place(0, 0, 0)
        val normal = model.game!!
        assertTrue(normal.needsTray)
        // Switching while the normal game still waits for its pieces.
        model.openZen()
        assertTrue(model.game!!.zen)
        assertEquals("nothing played yet", null, model.resumableZen)
        deal()
        assertFalse(model.game!!.needsTray)
        repeat(3) { slot -> model.place(slot, 0, 5 * (slot % 2)) ?: model.place(slot, 4, 0) }
        assertEquals("zen never touches the highscore", 100, model.highscore)
        model.openGame()
        assertEquals(normal.board, model.game!!.board)
        assertFalse(model.game!!.needsTray)
        waitFor { load().run { game == model.game && zen == model.resumableZen && !zenOpen } }
        model.newGame()
        assertTrue("a new normal game keeps the zen game", model.resumableZen != null)
    }

    @Test fun `a zen game reopens on screen after a restart`() {
        start(Saved(Settings(), 100, state("##"))).openZen()
        deal()
        waitFor { load().run { zenOpen && zen?.needsTray == false } }
        val model = start()
        assertTrue(model.zenOpen && model.game!!.zen)
        assertEquals(5, model.resumable!!.moves)
    }

    private val checkers = Board(-0x55AA55AA55AA55ABL)

    @Test fun `each finished game counts exactly once, also with undo`() {
        val free = (0 until 64).first { !checkers.isFilled(it / 8, it % 8) }
        val stuckSoon = state("#", "##", "##", board = checkers).copy(score = 500, lines = 4, bestCombo = 2)
        val model = start(Saved(Settings(), 9_000, stuckSoon))
        model.place(0, free / 8, free % 8)
        assertTrue(model.game!!.isGameOver)
        val once = Statistics(games = 1, totalScore = 501, lines = 4, bestCombo = 2, scores = listOf(501))
        assertEquals(once, model.statistics)
        waitFor { load().run { statistics == once && game == null } }

        assertTrue(model.undo())
        assertEquals(Statistics(), model.statistics)
        waitFor { load().run { statistics == Statistics() && game == model.game } }

        model.place(0, free / 8, free % 8)
        assertEquals(once, model.statistics)
        model.newGame()
        assertEquals("already counted when it ended", once, model.statistics)
    }

    @Test fun `a game given up counts, an untouched one does not`() {
        val model = start(Saved(Settings(), 9_000, state("#").copy(score = 70)))
        model.newGame()
        assertEquals(listOf(70L), model.statistics.scores)
        deal()
        model.newGame()
        assertEquals(1, model.statistics.games)
        model.openZen()
        deal()
        model.place(0, 0, 0)
        model.newZenGame()
        assertEquals("zen stays out of it", 1, model.statistics.games)
    }

    @Test fun `an unlock is reported once, even if the move is taken back and repeated`() {
        val model = start(Saved(Settings(), 9_000, state("#", "##", board = Board(0x7FL))))
        model.place(0, 0, 7)
        assertEquals(listOf(Achievement.FIRST_LINE, Achievement.CLEAN_BOARD), model.freshUnlocks.toList())
        model.freshUnlocks.clear()
        model.undo()
        assertTrue(model.achievements.isUnlocked(Achievement.FIRST_LINE))
        model.place(0, 0, 7)
        assertTrue(model.freshUnlocks.isEmpty())
        assertEquals("the line counts once", 1, model.achievements.progress(Achievement.LINES_500))
        waitFor { load().achievements == model.achievements }
    }

    @Test fun `an unrelated earlier state is ignored`() {
        store.save(Saved(Settings(), 0, state("##"), state("#").copy(moves = 2)))
        waitFor { load().game != null }
        assertNull(load().before)
    }
}
