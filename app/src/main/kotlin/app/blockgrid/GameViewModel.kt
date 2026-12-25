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

    /** The current game; stays available after game over so the result can be shown. */
    var game by mutableStateOf<GameState?>(null)
        private set

    val resumable: GameState? get() = game?.takeIf { !it.isGameOver && it.moves > 0 }

    init {
        viewModelScope.launch {
            val saved = store.load()
            settings = saved.settings
            highscore = saved.highscore
            game = saved.game
            lastSet = saved.game?.tray.orEmpty().mapNotNull { it?.shape }
            loaded = true
            refillTray()
        }
    }

    /** The last set dealt, so that the next one brings something new. */
    private var lastSet: List<Shape> = emptyList()

    fun newGame() {
        lastSet = emptyList()
        game = GameState(bestAtStart = highscore, seed = random.nextInt())
        refillTray()
        persist()
    }

    /** Applies a move right away. New pieces, if needed, arrive a moment later from [compute]. */
    fun place(slot: Int, row: Int, col: Int): MoveResult? {
        val current = game ?: return null
        val result = GameRules.place(current, slot, row, col) ?: return null
        game = result.after
        highscore = maxOf(highscore, result.after.score)
        refillTray()
        persist()
        return result
    }

    fun updateSettings(change: (Settings) -> Settings) {
        settings = change(settings)
        persist()
    }

    private fun refillTray() {
        val current = game?.takeIf { it.needsTray } ?: return
        val generator = PieceGenerator.of(settings.fairPieces)
        viewModelScope.launch {
            val context = DealContext(current.score, current.moves, lastSet)
            val pieces = withContext(compute) { generator.next(current.board, random, context) }
            if (game === current) {
                lastSet = pieces.map { it.shape }
                game = current.withTray(pieces)
                persist()
            }
        }
    }

    private fun persist() {
        store.save(Saved(settings, highscore, game?.takeUnless { it.isGameOver }))
    }
}
