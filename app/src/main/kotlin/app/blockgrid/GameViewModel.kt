package app.blockgrid

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.blockgrid.core.Achievement
import app.blockgrid.core.Achievements
import app.blockgrid.core.Breather
import app.blockgrid.core.DealContext
import app.blockgrid.core.GameRules
import app.blockgrid.core.GameState
import app.blockgrid.core.MoveResult
import app.blockgrid.core.PieceGenerator
import app.blockgrid.core.Shape
import app.blockgrid.core.Statistics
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

    /** All finished normal games; a game given up for a new one counts as finished. */
    var statistics by mutableStateOf(Statistics())
        private set

    /** [statistics] without the game that has just ended, for the case that its last move is taken back. */
    private var statisticsBefore = Statistics()

    var achievements by mutableStateOf(Achievements())
        private set

    /** Unlocked while playing, but not shown to the player yet. */
    val freshUnlocks = mutableStateListOf<Achievement>()

    /** A game together with what is needed to take back its last move. */
    private class Run(
        val game: GameState,
        /** One move earlier, or `null` if there is nothing to take back. */
        val before: GameState? = null,
        /** The last set dealt, so that the next one brings something new. */
        val dealt: List<Shape> = emptyList(),
        val dealtBefore: List<Shape> = emptyList(),
        /** The breather that led to [game], if it did. */
        val breather: Breather? = null,
    ) {
        /** Makes room if a zen game is stuck. */
        fun settled(): Run {
            val breather = GameRules.breathe(game) ?: return this
            return Run(breather.after, before, dealt, dealtBefore, breather)
        }
    }

    private var classic by mutableStateOf<Run?>(null)
    private var zen by mutableStateOf<Run?>(null)

    /** Whether [game] is the zen game. Both keep running side by side, only one is on screen. */
    var zenOpen by mutableStateOf(false)
        private set

    private var run: Run?
        get() = if (zenOpen) zen else classic
        set(value) = if (zenOpen) zen = value else classic = value

    /** The current game; stays available after game over so the result can be shown. */
    val game: GameState? get() = run?.game
    val canUndo: Boolean get() = run?.before != null

    /** Set if the current game just had to make room for the next piece. */
    val breather: Breather? get() = run?.breather

    val resumable: GameState? get() = classic?.game?.takeIf { !it.isGameOver && it.moves > 0 }
    val resumableZen: GameState? get() = zen?.game?.takeIf { it.moves > 0 }

    init {
        viewModelScope.launch {
            val saved = store.load()
            settings = saved.settings
            highscore = saved.highscore
            statistics = saved.statistics
            classic = saved.game?.toRun(saved.before)
            zen = saved.zen?.toRun(saved.zenBefore)
            zenOpen = saved.zenOpen && zen != null
            // Whatever was achieved before achievements existed counts, without a fanfare.
            val earlier = Achievements.reachedBy(GameState(score = highscore), statistics)
            achievements = listOfNotNull(classic, zen).fold(saved.achievements.raisedTo(earlier)) { all, it ->
                all.raisedTo(Achievements.reachedBy(it.game, statistics))
            }
            loaded = true
            refillTray(classic)
            refillTray(zen)
        }
    }

    private fun GameState.shapes(): List<Shape> = tray.mapNotNull { it?.shape }

    private fun GameState.toRun(before: GameState?) =
        Run(this, before, shapes(), before?.shapes().orEmpty()).settled()

    /** Starts a new normal game. A zen game is not affected. */
    fun newGame() {
        zenOpen = false
        resumable?.let {
            statistics += it
            award(mapOf(Achievement.GAMES_25 to statistics.games.toLong()))
        }
        start(GameState(bestAtStart = highscore, seed = random.nextInt()))
    }

    /** Starts a new zen game. A normal game is not affected. */
    fun newZenGame() {
        zenOpen = true
        start(GameState(seed = random.nextInt(), zen = true))
    }

    private fun start(game: GameState) {
        run = Run(game)
        refillTray(run)
        persist()
    }

    /** Puts the normal game back on screen. */
    fun openGame() {
        zenOpen = false
        persist()
    }

    /** Puts the zen game on screen, a new one if there is none. */
    fun openZen() {
        zenOpen = true
        if (zen == null) newZenGame() else persist()
    }

    /** Applies a move right away. New pieces, if needed, arrive a moment later from [compute]. */
    fun place(slot: Int, row: Int, col: Int): MoveResult? {
        val current = run ?: return null
        val result = GameRules.place(current.game, slot, row, col) ?: return null
        run = Run(result.after, current.game.takeUnless { it.undoUsed }, current.dealt, current.dealt).settled()
        if (!zenOpen) highscore = maxOf(highscore, result.after.score)
        award(Achievements.reachedBy(result, statistics))
        if (!zenOpen) countIfOver()
        refillTray(run)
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
        if (!zenOpen && current.game.isGameOver) statistics = statisticsBefore
        if (!zenOpen && highscore <= current.game.score) highscore = maxOf(before.bestAtStart, before.score)
        run = Run(restored, dealt = current.dealtBefore)
        persist()
        return true
    }

    fun updateSettings(change: (Settings) -> Settings) {
        settings = change(settings)
        persist()
    }

    private fun refillTray(current: Run?) {
        if (current?.game?.needsTray != true) return
        val generator = PieceGenerator.of(settings.fairPieces)
        viewModelScope.launch {
            val game = current.game
            val context = DealContext(game.score, game.moves, current.dealt)
            val pieces = withContext(compute) { generator.next(game.board, random, context) }
            // A new game or an undo in the meantime makes these pieces obsolete.
            val next = Run(game.withTray(pieces), current.before, pieces.map { it.shape }, current.dealtBefore).settled()
            if (classic === current || zen === current) {
                if (game.zen) {
                    zen = next
                } else {
                    classic = next
                    countIfOver()
                }
                persist()
            }
        }
    }

    /** Call once after each change of the normal game. Purely random pieces can end it, too. */
    private fun countIfOver() {
        val game = classic?.game?.takeIf { it.isGameOver } ?: return
        statisticsBefore = statistics
        statistics += game
        award(mapOf(Achievement.GAMES_25 to statistics.games.toLong()))
    }

    /** Taking back a move takes back no achievement: it was reached, and it can only be reached once. */
    private fun award(reached: Map<Achievement, Long>) {
        val next = achievements.raisedTo(reached)
        freshUnlocks += next.unlocked - achievements.unlocked
        achievements = next
    }

    private fun persist() {
        val running = classic?.takeUnless { it.game.isGameOver }
        store.save(Saved(settings, highscore, running?.game, running?.before, zen?.game, zen?.before, zenOpen, statistics, achievements))
    }
}
