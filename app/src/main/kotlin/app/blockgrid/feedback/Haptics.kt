package app.blockgrid.feedback

import android.content.Context
import android.media.AudioAttributes
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.VibrationEffect.Composition.PRIMITIVE_CLICK
import android.os.VibrationEffect.Composition.PRIMITIVE_THUD
import android.os.VibrationEffect.Composition.PRIMITIVE_TICK
import android.os.Vibrator
import android.os.VibratorManager

/** Touch feedback: rich primitives where the device has them, simple pulses everywhere else. */
class Haptics(context: Context) {
    @Volatile var enabled = true

    private val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= 31) {
        context.getSystemService(VibratorManager::class.java)?.defaultVibrator
    } else {
        context.getSystemService(Vibrator::class.java)
    }?.takeIf { it.hasVibrator() }

    private val rich = Build.VERSION.SDK_INT >= 31 &&
        vibrator?.areAllPrimitivesSupported(PRIMITIVE_CLICK, PRIMITIVE_TICK, PRIMITIVE_THUD) == true

    /** Light tap when a piece snaps in. */
    fun snap() = play {
        if (Build.VERSION.SDK_INT >= 31 && rich) {
            VibrationEffect.startComposition().addPrimitive(PRIMITIVE_CLICK, 0.45f).compose()
        } else {
            pulse(12, 70)
        }
    }

    /** Stronger with more lines and a higher combo. */
    fun clear(combo: Int, lines: Int) = play {
        val power = (0.55f + 0.08f * (combo - 1) + 0.12f * (lines - 1)).coerceAtMost(1f)
        val echoes = (combo - 1 + lines - 1).coerceIn(0, 4)
        if (Build.VERSION.SDK_INT >= 31 && rich) {
            val effect = VibrationEffect.startComposition().addPrimitive(PRIMITIVE_CLICK, power)
            if (echoes > 0) effect.addPrimitive(PRIMITIVE_THUD, power, 30)
            repeat(echoes) { effect.addPrimitive(PRIMITIVE_TICK, power * (0.9f - 0.15f * it), 35) }
            effect.compose()
        } else {
            pattern(power, first = 28L, echoes = echoes)
        }
    }

    fun celebrate() = play { pattern(1f, first = 45, echoes = 5) }

    fun gameOver() = play { pulse(90, 130) }

    private fun pulse(millis: Long, amplitude: Int) = VibrationEffect.createOneShot(millis, amplitude)

    private fun pattern(power: Float, first: Long, echoes: Int): VibrationEffect {
        val timings = LongArray(2 + echoes * 2)
        val amplitudes = IntArray(timings.size)
        timings[1] = first
        amplitudes[1] = (255 * power).toInt()
        for (i in 0 until echoes) {
            timings[2 + i * 2] = 45
            timings[3 + i * 2] = 14
            amplitudes[3 + i * 2] = (200 * power * (1f - 0.15f * i)).toInt().coerceAtLeast(1)
        }
        return VibrationEffect.createWaveform(timings, amplitudes, -1)
    }

    private inline fun play(effect: () -> VibrationEffect) {
        val vibrator = vibrator ?: return
        if (!enabled) return
        if (Build.VERSION.SDK_INT >= 33) {
            vibrator.vibrate(effect(), VibrationAttributes.createForUsage(VibrationAttributes.USAGE_TOUCH))
        } else {
            @Suppress("DEPRECATION")
            vibrator.vibrate(effect(), LEGACY_TOUCH)
        }
    }

    private companion object {
        val LEGACY_TOUCH: AudioAttributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
    }
}
