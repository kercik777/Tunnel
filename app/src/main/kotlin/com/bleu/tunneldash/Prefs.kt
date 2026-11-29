package com.bleu.tunneldash

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color

/**
 * Everything is stored locally on the phone (SharedPreferences).
 * Reads are tracked by a Compose state counter, so screens update automatically on writes.
 */
class Prefs(context: Context) {
    private val prefs = context.getSharedPreferences("tunnel_dash_prefs", Context.MODE_PRIVATE)

    private var revision by mutableIntStateOf(0)

    @Suppress("UNUSED_EXPRESSION")
    private inline fun <T> tracked(block: () -> T): T {
        revision // subscribe the caller to changes
        return block()
    }

    private fun bump() {
        revision++
    }

    // ---- Progress ---------------------------------------------------------------------------

    val highScore: Int get() = tracked { prefs.getInt("high_score", 0) }

    val plays: Int get() = tracked { prefs.getInt("plays", 0) }

    /** Saves [score] if it beats the stored best. Returns true when it is a new best. */
    fun recordScore(score: Int): Boolean {
        if (score <= prefs.getInt("high_score", 0)) return false
        prefs.edit().putInt("high_score", score).apply()
        bump()
        return true
    }

    fun recordPlay() {
        prefs.edit().putInt("plays", prefs.getInt("plays", 0) + 1).apply()
        bump()
    }

    // ---- Customization ----------------------------------------------------------------------

    var themeMode: ThemeMode
        get() = tracked {
            runCatching { ThemeMode.valueOf(prefs.getString("theme_mode", null) ?: "System") }
                .getOrDefault(ThemeMode.System)
        }
        set(value) {
            prefs.edit().putString("theme_mode", value.name).apply()
            bump()
        }

    var accentIndex: Int
        get() = tracked { prefs.getInt("accent_index", 0).coerceIn(0, AccentOptions.lastIndex) }
        set(value) {
            prefs.edit().putInt("accent_index", value).apply()
            bump()
        }

    val accent: Color get() = AccentOptions[accentIndex].color

    var dynamicColor: Boolean
        get() = tracked { prefs.getBoolean("dynamic_color", false) }
        set(value) {
            prefs.edit().putBoolean("dynamic_color", value).apply()
            bump()
        }

    var hapticsEnabled: Boolean
        get() = tracked { prefs.getBoolean("haptics", true) }
        set(value) {
            prefs.edit().putBoolean("haptics", value).apply()
            bump()
        }
}

fun formatScore(value: Int): String = if (value <= 0) "—" else "%,d".format(value)
