package app.blockgrid.feedback

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import app.blockgrid.R
import kotlin.math.pow

/** Plays the pre-decoded effects through [SoundPool]; all samples stay in memory for instant starts. */
class SoundPlayer(private val context: Context) {
    @Volatile var enabled = true

    private val pool = SoundPool.Builder()
        .setMaxStreams(10)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build(),
        )
        .build()

    @Volatile private var samples: Map<Int, Int> = emptyMap()

    /** Decodes everything. Call once, off the main thread. */
    fun load() {
        pool.setOnLoadCompleteListener { p, sample, status ->
            // A silent first play opens the audio track, so the first audible sound is not late.
            if (status == 0) p.play(sample, 0f, 0f, 0, 0, 1f)
        }
        samples = (listOf(R.raw.pickup, R.raw.place, R.raw.invalid, R.raw.combo, R.raw.highscore, R.raw.game_over) + CLEARS)
            .associateWith { pool.load(context, it, 1) }
    }

    fun pickup() = play(R.raw.pickup, volume = 0.7f)
    fun place() = play(R.raw.place)
    fun invalid() = play(R.raw.invalid)
    fun highscore() = play(R.raw.highscore, priority = 3)
    /** The shimmer of a combo, but lower and on its own. */
    fun unlock() = play(R.raw.combo, volume = 0.9f, priority = 3, rate = 0.84f)
    fun gameOver() = play(R.raw.game_over, priority = 3)

    /** Climbs one recorded step per combo and keeps rising in pitch beyond the last one. */
    fun clear(combo: Int, lines: Int) {
        val level = combo + lines - 1
        val beyond = (level - CLEARS.size).coerceIn(0, 7)
        play(CLEARS[(level - 1).coerceIn(CLEARS.indices)], priority = 2, rate = 2f.pow(beyond / 12f))
        if (combo >= 3 || lines >= 2) {
            val steps = (level - 2).coerceIn(0, 12)
            play(R.raw.combo, priority = 2, volume = 0.55f + 0.035f * steps, rate = 2f.pow(steps / 18f))
        }
    }

    private fun play(id: Int, volume: Float = 1f, priority: Int = 1, rate: Float = 1f) {
        if (!enabled) return
        val sample = samples[id] ?: return
        pool.play(sample, volume, volume, priority, 0, rate)
    }

    fun pause() = pool.autoPause()
    fun resume() = pool.autoResume()

    private companion object {
        val CLEARS = listOf(
            R.raw.clear_1, R.raw.clear_2, R.raw.clear_3, R.raw.clear_4,
            R.raw.clear_5, R.raw.clear_6, R.raw.clear_7, R.raw.clear_8,
        )
    }
}
