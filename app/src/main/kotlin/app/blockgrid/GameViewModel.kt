package app.blockgrid

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.blockgrid.core.DealContext
import app.blockgrid.core.GameRules
import app.blockgrid.core.GameState
import app.blockgrid.core.MoveResult
import app.blockgrid.core.PieceGenerator
import app.blockgrid.core.Shape
import app.blockgrid.data.GameStore
import app.blockgrid.data.Saved
import app.blockgrid.data.Settings
import kotlin.random.Random
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class GameViewModel(
    private val store: GameStore,
    private val random: Random = Random.Default,
    private val compute: CoroutineDispatcher = Dispatchers.Default,
) : ViewModel() {

    var loaded by mutableStateOf(false)
        private set
    var settings by mutableStateOf(Settings())
        private set
    var highscore by mutableLongStateOf(0L)
        private set

    /** A game together with what is needed to take back its last move. */
    private class Run(
        val game: GameState,
        /** One move earlier, or `null` if there is nothing to take back. */
        val before: GameState? = null,
        /** The last set dealt, so that the next one brings something new. */
        val dealt: List<Shape> = emptyList(),
        val dealtBefore: List<Shape> = emptyList(),
    )

    private var run by mutableStateOf<Run?>(null)

    /** The current game; stays available after game over so the result can be shown. */
    val game: GameState? get() = run?.game
    val canUndo: Boolean get() = run?.before != null

    val resumable: GameState? get() = game?.takeIf { !it.isGameOver && it.moves > 0 }

    init {
        viewModelScope.launch {
            val saved = store.load()
            settings = saved.settings
            highscore = saved.highscore
            run = saved.game?.let { Run(it, saved.before, it.shapes(), saved.before?.shapes().orEmpty()) }
            loaded = true
            refillTray()
        }
    }

    private fun GameState.shapes(): List<Shape> = tray.mapNotNull { it?.shape }

    fun newGame() {
        run = Run(GameState(bestAtStart = highscore, seed = random.nextInt()))
        refillTray()
        persist()
    }

    /** Applies a move right away. New pieces, if needed, arrive a moment later from [compute]. */
    fun place(slot: Int, row: Int, col: Int): MoveResult? {
        val current = run ?: return null
        val result = GameRules.place(current.game, slot, row, col) ?: return null
        run = Run(result.after, current.game.takeUnless { it.undoUsed }, current.dealt, current.dealt)
        highscore = maxOf(highscore, result.after.score)
        refillTray()
        persist()
        return result
    }

    /**
     * Takes back the last move, once per game. A set dealt since then goes back too, even if it is
     * still being computed, and so does a highscore this move has set.
     */
    fun undo(): Boolean {
        val current = run ?: return false
        val before = current.before ?: return false
        val restored = GameRules.undo(before, current.game) ?: return false
        if (highscore <= current.game.score) highscore = maxOf(before.bestAtStart, before.score)
        run = Run(restored, dealt = current.dealtBefore)
        persist()
        return true
    }

    fun updateSettings(change: (Settings) -> Settings) {
        settings = change(settings)
        persist()
    }

    private fun refillTray() {
        val current = run?.takeIf { it.game.needsTray } ?: return
        val generator = PieceGenerator.of(settings.fairPieces)
        viewModelScope.launch {
            val game = current.game
            val context = DealContext(game.score, game.moves, current.dealt)
            val pieces = withContext(compute) { generator.next(game.board, random, context) }
            // A new game or an undo in the meantime makes these pieces obsolete.
            if (run === current) {
                run = Run(game.withTray(pieces), current.before, pieces.map { it.shape }, current.dealtBefore)
                persist()
            }
        }
    }

    private fun persist() {
        val running = run?.takeUnless { it.game.isGameOver }
        store.save(Saved(settings, highscore, running?.game, running?.before))
    }
}
