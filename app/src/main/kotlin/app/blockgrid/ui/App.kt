package app.blockgrid.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.core.view.WindowCompat
import app.blockgrid.GameViewModel
import app.blockgrid.feedback.Haptics
import app.blockgrid.feedback.SoundPlayer
import app.blockgrid.ui.achievements.AchievementsScreen
import app.blockgrid.ui.game.GameScreen
import app.blockgrid.ui.home.HomeScreen
import app.blockgrid.ui.settings.SettingsScreen
import app.blockgrid.ui.statistics.StatisticsScreen
import app.blockgrid.ui.theme.AppTheme

private enum class Screen { HOME, GAME, SETTINGS, STATISTICS, ACHIEVEMENTS }

@Composable
fun App(viewModel: GameViewModel, sounds: SoundPlayer, haptics: Haptics) {
    val reducedMotion = rememberReducedMotion()
    val settings = viewModel.settings
    SideEffect {
        sounds.enabled = settings.sound
        haptics.enabled = settings.haptics
    }

    AppTheme(settings, reducedMotion) {
        var screen by rememberSaveable { mutableStateOf(Screen.HOME) }
        var settingsFromGame by rememberSaveable { mutableStateOf(false) }

        // The saved game may be gone after the process was killed on the result screen.
        LaunchedEffect(viewModel.loaded) {
            if (viewModel.loaded && screen == Screen.GAME && viewModel.game == null) screen = Screen.HOME
        }
        BackHandler(enabled = screen != Screen.HOME) {
            screen = if (screen == Screen.SETTINGS && settingsFromGame) Screen.GAME else Screen.HOME
        }

        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            if (!viewModel.loaded) return@Box
            val spatial = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
            val effects = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
            AnimatedContent(
                targetState = screen,
                transitionSpec = {
                    if (reducedMotion) {
                        fadeIn(effects) togetherWith fadeOut(effects)
                    } else {
                        (fadeIn(effects) + scaleIn(spatial, initialScale = 0.9f)) togetherWith
                            (fadeOut(effects) + scaleOut(effects, targetScale = 1.06f))
                    }
                },
                label = "screen",
            ) { target ->
                when (target) {
                    Screen.HOME -> {
                        SystemBarIcons(dark = MaterialTheme.colorScheme.background.luminance() > 0.4f)
                        HomeScreen(
                            highscore = viewModel.highscore,
                            gamesPlayed = viewModel.statistics.games,
                            resumable = viewModel.resumable,
                            zen = viewModel.resumableZen,
                            onPlay = { viewModel.newGame(); screen = Screen.GAME },
                            onResume = { viewModel.openGame(); screen = Screen.GAME },
                            onZen = { viewModel.openZen(); screen = Screen.GAME },
                            unlocked = viewModel.achievements.unlocked.size,
                            onAchievements = { screen = Screen.ACHIEVEMENTS },
                            onStatistics = { screen = Screen.STATISTICS },
                            onSettings = { settingsFromGame = false; screen = Screen.SETTINGS },
                        )
                    }

                    // Each mode gets a screen of its own, so no animation leaks from one into the other.
                    Screen.GAME -> key(viewModel.zenOpen) {
                        GameScreen(
                            viewModel = viewModel,
                            sounds = sounds,
                            haptics = haptics,
                            onHome = { screen = Screen.HOME },
                            onSettings = { settingsFromGame = true; screen = Screen.SETTINGS },
                        )
                    }

                    Screen.SETTINGS -> {
                        SystemBarIcons(dark = MaterialTheme.colorScheme.background.luminance() > 0.4f)
                        SettingsScreen(
                            settings = settings,
                            onChange = viewModel::updateSettings,
                            onBack = { screen = if (settingsFromGame) Screen.GAME else Screen.HOME },
                        )
                    }

                    Screen.ACHIEVEMENTS -> {
                        SystemBarIcons(dark = MaterialTheme.colorScheme.background.luminance() > 0.4f)
                        AchievementsScreen(viewModel.achievements, onBack = { screen = Screen.HOME })
                    }

                    Screen.STATISTICS -> {
                        SystemBarIcons(dark = MaterialTheme.colorScheme.background.luminance() > 0.4f)
                        StatisticsScreen(viewModel.statistics, viewModel.highscore, onBack = { screen = Screen.HOME })
                    }
                }
            }
        }
    }
}

/** Keeps status and navigation bar icons readable on the current background. */
@Composable
fun SystemBarIcons(dark: Boolean) {
    val window = LocalActivity.current?.window ?: return
    LaunchedEffect(dark, window) {
        WindowCompat.getInsetsController(window, window.decorView).run {
            isAppearanceLightStatusBars = dark
            isAppearanceLightNavigationBars = dark
        }
    }
}
