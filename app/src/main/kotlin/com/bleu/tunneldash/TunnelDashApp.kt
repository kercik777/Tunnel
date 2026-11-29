package com.bleu.tunneldash

import androidx.activity.compose.BackHandler
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.bleu.tunneldash.game.Tunnel3DGame
import kotlinx.coroutines.delay

private enum class AppScreen { Home, Game, Garage, Achievements }

@Composable
fun TunnelDashApp() {
    val context = LocalContext.current
    val prefs = remember { Prefs(context.applicationContext) }

    // Language follows the phone (or the manual override from Settings)
    val strings = remember(prefs.langMode) { Strings(Language.isRussian(prefs.langMode)) }

    CompositionLocalProvider(LocalStrings provides strings) {
        TunnelDashTheme(
            themeMode = prefs.themeMode,
            accent = prefs.accent,
            dynamicColor = prefs.dynamicColor
        ) {
            Surface(color = MaterialTheme.colorScheme.background) {
                var showWelcome by rememberSaveable { mutableStateOf(true) }
                var screen by rememberSaveable { mutableStateOf(AppScreen.Home) }

                if (showWelcome) {
                    LaunchedEffect(Unit) {
                        delay(1600)
                        showWelcome = false
                    }
                    WelcomeScreen(accent = prefs.accent)
                } else {
                    when (screen) {
                        AppScreen.Game -> {
                            // When the game is paused or over, back returns to the home screen.
                            BackHandler { screen = AppScreen.Home }
                            Tunnel3DGame(
                                car = Garage.byId(prefs.selectedCarId),
                                initialBestScore = prefs.highScore,
                                hapticsEnabled = prefs.hapticsEnabled,
                                soundEnabled = prefs.soundEnabled,
                                showTutorialHint = !prefs.tutorialSeen,
                                onExit = { screen = AppScreen.Home },
                                onSessionFinished = { st ->
                                    prefs.recordScore(st.score)
                                    prefs.recordPlay()
                                    prefs.recordRun(
                                        closeCalls = st.closeCalls,
                                        distanceM = st.distanceM,
                                        comboMax = st.bestCombo,
                                        coinsEarned = st.coins
                                    )
                                    prefs.markTutorialSeen()
                                },
                                onTutorialDone = { prefs.markTutorialSeen() }
                            )
                        }

                        AppScreen.Garage -> GarageScreen(
                            prefs = prefs,
                            onBack = { screen = AppScreen.Home }
                        )

                        AppScreen.Achievements -> AchievementsScreen(
                            prefs = prefs,
                            onBack = { screen = AppScreen.Home }
                        )

                        AppScreen.Home -> HomeScreen(
                            prefs = prefs,
                            onPlay = { screen = AppScreen.Game },
                            onGarage = { screen = AppScreen.Garage },
                            onAchievements = { screen = AppScreen.Achievements }
                        )
                    }
                }
            }
        }
    }
}
