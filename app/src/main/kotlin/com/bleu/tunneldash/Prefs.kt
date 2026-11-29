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

    /** Banked coins — spend them in the Garage. */
    val coins: Int get() = tracked { prefs.getInt("coins", 0) }

    /** Coins ever collected (spent ones still count) — used by achievements. */
    val totalCoinsEarned: Int get() = tracked { prefs.getInt("total_coins_earned", 0) }

    val totalCloseCalls: Int get() = tracked { prefs.getInt("total_close_calls", 0) }

    /** Total distance of all runs, in metres. */
    val totalDistanceM: Int get() = tracked { prefs.getInt("total_distance_m", 0) }

    val bestCombo: Int get() = tracked { prefs.getInt("best_combo", 0) }

    val tutorialSeen: Boolean get() = tracked { prefs.getBoolean("tutorial_seen", false) }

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

    fun markTutorialSeen() {
        if (prefs.getBoolean("tutorial_seen", false)) return
        prefs.edit().putBoolean("tutorial_seen", true).apply()
        bump()
    }

    /** Adds coins earned during a run to the bank + lifetime counters. */
    fun bankRunCoins(earned: Int) {
        if (earned <= 0) return
        prefs.edit()
            .putInt("coins", prefs.getInt("coins", 0) + earned)
            .putInt("total_coins_earned", prefs.getInt("total_coins_earned", 0) + earned)
            .apply()
        bump()
    }

    fun spendCoins(amount: Int): Boolean {
        val current = prefs.getInt("coins", 0)
        if (amount < 0 || current < amount) return false
        prefs.edit().putInt("coins", current - amount).apply()
        bump()
        return true
    }

    /** One call at the end of a run — keeps every lifetime counter in sync. */
    fun recordRun(closeCalls: Int, distanceM: Int, comboMax: Int, coinsEarned: Int) {
        val editor = prefs.edit()
        editor.putInt("total_close_calls", prefs.getInt("total_close_calls", 0) + closeCalls)
        editor.putInt("total_distance_m", prefs.getInt("total_distance_m", 0) + distanceM)
        if (comboMax > prefs.getInt("best_combo", 0)) editor.putInt("best_combo", comboMax)
        editor.apply()
        bankRunCoins(coinsEarned)
    }

    // ---- Garage ------------------------------------------------------------------------------

    val unlockedCars: Set<String>
        get() = tracked {
            prefs.getStringSet("unlocked_cars", null) ?: setOf(Garage.defaultCarId)
        }

    var selectedCarId: String
        get() = tracked { prefs.getString("selected_car", Garage.defaultCarId) ?: Garage.defaultCarId }
        set(value) {
            prefs.edit().putString("selected_car", value).apply()
            bump()
        }

    fun isCarUnlocked(id: String): Boolean = unlockedCars.contains(id)

    /** Unlocks [id]; returns false if it is already owned. */
    fun unlockCar(id: String): Boolean {
        if (isCarUnlocked(id)) return false
        val next = unlockedCars + id
        prefs.edit().putStringSet("unlocked_cars", next).apply()
        bump()
        return true
    }

    // ---- Achievements ------------------------------------------------------------------------

    val claimedAchievements: Set<String>
        get() = tracked { prefs.getStringSet("claimed_ach", null) ?: emptySet() }

    /** Claims the reward once; returns true when it actually paid out. */
    fun claimAchievement(id: String, reward: Int): Boolean {
        if (claimedAchievements.contains(id)) return false
        val next = claimedAchievements + id
        prefs.edit().putStringSet("claimed_ach", next).apply()
        bump()
        bankRunCoins(reward)
        return true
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

    var soundEnabled: Boolean
        get() = tracked { prefs.getBoolean("sound", true) }
        set(value) {
            prefs.edit().putBoolean("sound", value).apply()
            bump()
        }

    var langMode: LangMode
        get() = tracked {
            runCatching { LangMode.valueOf(prefs.getString("lang_mode", null) ?: "Auto") }
                .getOrDefault(LangMode.Auto)
        }
        set(value) {
            prefs.edit().putString("lang_mode", value.name).apply()
            bump()
        }

    /** Wipes every stored statistic (used by "Reset progress" in Settings). */
    fun resetProgress() {
        prefs.edit().clear().apply()
        bump()
    }
}

fun formatScore(value: Int): String = if (value <= 0) "—" else "%,d".format(value)
