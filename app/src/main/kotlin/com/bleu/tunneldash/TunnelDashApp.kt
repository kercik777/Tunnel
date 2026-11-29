package com.bleu.tunneldash

import androidx.activity.compose.BackHandler
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.bleu.tunneldash.game.Tunnel3DGame
import kotlinx.coroutines.delay

@Composable
fun TunnelDashApp() {
    val context = LocalContext.current
    val prefs = remember { Prefs(context.applicationContext) }

    TunnelDashTheme(
        themeMode = prefs.themeMode,
        accent = prefs.accent,
        dynamicColor = prefs.dynamicColor
    ) {
        Surface(color = MaterialTheme.colorScheme.background) {
            var showWelcome by rememberSaveable { mutableStateOf(true) }
            var playing by rememberSaveable { mutableStateOf(false) }

            if (showWelcome) {
                LaunchedEffect(Unit) {
                    delay(1800)
                    showWelcome = false
                }
                WelcomeScreen(accent = prefs.accent)
            } else if (playing) {
                // When the game is paused or over, back returns to the home screen.
                BackHandler { playing = false }
                Tunnel3DGame(
                    accent = prefs.accent,
                    initialBestScore = prefs.highScore,
                    hapticsEnabled = prefs.hapticsEnabled,
                    onExit = { playing = false },
                    onSessionFinished = { score ->
                        prefs.recordScore(score)
                        prefs.recordPlay()
                    }
                )
            } else {
                HomeScreen(prefs = prefs, onPlay = { playing = true })
            }
        }
    }
}
