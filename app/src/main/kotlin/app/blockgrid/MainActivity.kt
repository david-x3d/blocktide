package app.blockgrid

import android.media.AudioManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.blockgrid.ui.App

class MainActivity : ComponentActivity() {
    private val app get() = application as BlockGridApp

    private val viewModel: GameViewModel by viewModels {
        viewModelFactory { initializer { GameViewModel(app.store) } }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        volumeControlStream = AudioManager.STREAM_MUSIC
        preferFastestDisplayMode()
        setContent { App(viewModel, app.sounds, app.haptics) }
    }

    override fun onStart() {
        super.onStart()
        app.sounds.resume()
    }

    override fun onStop() {
        app.sounds.pause()
        super.onStop()
    }

    /** Asks for the highest refresh rate at the current resolution; the system may still say no. */
    private fun preferFastestDisplayMode() {
        @Suppress("DEPRECATION")
        val display = (if (android.os.Build.VERSION.SDK_INT >= 30) display else windowManager.defaultDisplay) ?: return
        val current = display.mode
        val best = display.supportedModes
            .filter { it.physicalWidth == current.physicalWidth && it.physicalHeight == current.physicalHeight }
            .maxByOrNull { it.refreshRate } ?: return
        window.attributes = window.attributes.apply { preferredDisplayModeId = best.modeId }
    }
}
