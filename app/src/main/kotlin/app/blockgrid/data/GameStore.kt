package app.blockgrid.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import app.blockgrid.core.GameCodec
import app.blockgrid.core.GameRules
import app.blockgrid.core.GameState
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

data class Saved(
    val settings: Settings,
    val highscore: Long,
    val game: GameState?,
    /** [game] one move earlier, as long as that move can be taken back. */
    val before: GameState? = null,
)

/**
 * Everything the app remembers. Writes run in [scope], which outlives any screen, and always store
 * the newest state, so leaving the app right after a move loses nothing.
 */
class GameStore(private val dataStore: DataStore<Preferences>, scope: CoroutineScope) {
    private val pending = MutableStateFlow<Saved?>(null)

    init {
        scope.launch { pending.filterNotNull().collect(::write) }
    }

    suspend fun load(): Saved {
        val p = dataStore.data
            .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
            .first()
        val defaults = Settings()
        val settings = Settings(
            fairPieces = p[FAIR] ?: defaults.fairPieces,
            sound = p[SOUND] ?: defaults.sound,
            haptics = p[HAPTICS] ?: defaults.haptics,
            particles = p[PARTICLES] ?: defaults.particles,
            theme = ThemeMode.entries.find { it.name == p[THEME] } ?: defaults.theme,
            amoled = p[AMOLED] ?: defaults.amoled,
            blockStyle = BlockStyle.entries.find { it.name == p[BLOCK_STYLE] } ?: defaults.blockStyle,
        )
        val game = p[GAME]?.let(GameCodec::decode)
        val before = p[BEFORE]?.let(GameCodec::decode)?.takeIf { game != null && GameRules.undo(it, game) != null }
        return Saved(settings, (p[HIGHSCORE] ?: 0L).coerceAtLeast(0L), game, before)
    }

    fun save(saved: Saved) {
        pending.value = saved
    }

    private suspend fun write(saved: Saved) {
        try {
            dataStore.edit { p ->
                val s = saved.settings
                p[FAIR] = s.fairPieces
                p[SOUND] = s.sound
                p[HAPTICS] = s.haptics
                p[PARTICLES] = s.particles
                p[THEME] = s.theme.name
                p[AMOLED] = s.amoled
                p[BLOCK_STYLE] = s.blockStyle.name
                p[HIGHSCORE] = saved.highscore
                p.putGame(GAME, saved.game)
                p.putGame(BEFORE, saved.before)
            }
        } catch (_: IOException) {
            // For example a full disk: the game goes on, and the next move tries again.
        }
    }

    private fun MutablePreferences.putGame(key: Preferences.Key<String>, game: GameState?) {
        if (game == null) remove(key) else set(key, GameCodec.encode(game))
    }

    private companion object {
        val FAIR = booleanPreferencesKey("fair_pieces")
        val SOUND = booleanPreferencesKey("sound")
        val HAPTICS = booleanPreferencesKey("haptics")
        val PARTICLES = booleanPreferencesKey("particles")
        val THEME = stringPreferencesKey("theme")
        val AMOLED = booleanPreferencesKey("amoled")
        val BLOCK_STYLE = stringPreferencesKey("block_style")
        val HIGHSCORE = longPreferencesKey("highscore")
        val GAME = stringPreferencesKey("game")
        val BEFORE = stringPreferencesKey("game_before")
    }
}
