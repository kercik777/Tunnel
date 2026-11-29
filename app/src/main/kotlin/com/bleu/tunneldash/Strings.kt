package com.bleu.tunneldash

import androidx.compose.runtime.staticCompositionLocalOf
import java.util.Locale

/**
 * Language selection.
 *  - [Auto]  — follow the phone's locale (Russian phones get Russian, everything else English)
 *  - [En] / [Ru] — explicit override from Settings
 */
enum class LangMode { Auto, En, Ru }

object Language {
    fun isRussian(mode: LangMode): Boolean = when (mode) {
        LangMode.Auto -> Locale.getDefault().language.equals("ru", ignoreCase = true)
        LangMode.En -> false
        LangMode.Ru -> true
    }
}

/** Every visible string of the game, in English and Russian. */
class Strings(val ru: Boolean) {

    /* ---------------------------------- Home ---------------------------------- */

    val studio: String get() = "BLEU STUDIO"
    val appTitle: String get() = "Tunnel Dash"

    val statBest: String get() = if (ru) "Рекорд" else "High score"
    val statRuns: String get() = if (ru) "Заезды" else "Runs"
    val statRank: String get() = if (ru) "Ранг" else "Rank"
    val statCoins: String get() = if (ru) "Монеты" else "Coins"
    val statDistance: String get() = if (ru) "Дистанция" else "Distance"
    val statCloseCalls: String get() = if (ru) "Близкие объезды" else "Close calls"
    val statBestCombo: String get() = if (ru) "Лучшее комбо" else "Best combo"

    fun rank(score: Int): String = when {
        score >= 5000 -> if (ru) "Легенда" else "Legend"
        score >= 2000 -> if (ru) "Ас" else "Ace"
        score >= 500 -> if (ru) "Гонщик" else "Driver"
        else -> if (ru) "Новичок" else "Rookie"
    }

    val noRunsYet: String
        get() = if (ru) "Пока нет заездов. Нажми «Играть», чтобы поставить первый рекорд."
        else "No runs yet. Tap Play to set your first score."

    val aboutTitle: String get() = if (ru) "Об игре" else "About the game"
    val aboutBody: String
        get() = if (ru) {
            "Мчись сквозь шоссейный портал, вентиляционный тоннель и неоновый город. " +
                "Переключай полосы, пролетай вплотную к машинам за бонусы, собирай монеты " +
                "и держись, пока скорость растёт."
        } else {
            "Race through a highway portal, a jet-fan tunnel and a neon city. " +
                "Drag left and right to slip between the cars, thread close calls for bonus points, " +
                "grab coins and see how long you can survive as the speed climbs."
        }

    val howToTitle: String get() = if (ru) "Как играть" else "How to play"
    val howToDragT: String get() = if (ru) "Свайп" else "Drag"
    val howToDragB: String get() = if (ru) "Меняй полосы" else "Slide between lanes"
    val howToCloseT: String get() = if (ru) "Впритык" else "Close calls"
    val howToCloseB: String get() = if (ru) "Объезды = бонус" else "Skim past cars for bonus"
    val howToSurviveT: String get() = if (ru) "Выживи" else "Survive"
    val howToSurviveB: String get() = if (ru) "Скорость растёт" else "Speed keeps climbing"

    val tags: List<String>
        get() = if (ru) listOf("аркада", "высокая скорость", "свайпы", "рекорд")
        else listOf("arcade", "fast pace", "drag to steer", "high score")

    val garageCard: String get() = if (ru) "Гараж" else "Garage"
    val garageCardSub: String get() = if (ru) "Машины и прокачка" else "Cars & rides"
    val achievementsCard: String get() = if (ru) "Достижения" else "Achievements"
    val achievementsCardSub: String get() = if (ru) "Награды за прогресс" else "Progress rewards"

    val playLabel: String get() = if (ru) "Играть" else "Play"
    val settingsDesc: String get() = if (ru) "Настройки" else "Settings"
    val shareDesc: String get() = if (ru) "Поделиться счётом" else "Share your score"
    val shareNoRuns: String
        get() = if (ru) "Сначала сыграй заезд, потом делись рекордом"
        else "Play a run first, then share your score"

    /* -------------------------------- Settings -------------------------------- */

    val settingsTitle: String get() = if (ru) "Настройки" else "Settings"
    val settingsSubtitle: String get() = if (ru) "Сделай Tunnel Dash своим" else "Make Tunnel Dash yours"
    val sectionAppearance: String get() = if (ru) "Оформление" else "Appearance"
    val sectionGame: String get() = if (ru) "Игра" else "Game"
    val sectionCommunity: String get() = if (ru) "Сообщество" else "Community"
    val sectionLanguage: String get() = if (ru) "Язык" else "Language"

    fun themeLabel(mode: ThemeMode): String = when (mode) {
        ThemeMode.System -> if (ru) "Система" else "System"
        ThemeMode.Light -> if (ru) "Светлая" else "Light"
        ThemeMode.Dark -> if (ru) "Тёмная" else "Dark"
    }
    val theme: String get() = if (ru) "Тема" else "Theme"
    val accentColor: String get() = if (ru) "Акцентный цвет" else "Accent color"

    fun accentName(name: String): String = when (name) {
        "Violet" -> if (ru) "Фиолетовый" else "Violet"
        "Blue" -> if (ru) "Синий" else "Blue"
        "Teal" -> if (ru) "Бирюзовый" else "Teal"
        "Orange" -> if (ru) "Оранжевый" else "Orange"
        "Pink" -> if (ru) "Розовый" else "Pink"
        "Green" -> if (ru) "Зелёный" else "Green"
        "Neon" -> if (ru) "Неоновый" else "Neon"
        else -> name
    }

    val matchPhone: String get() = if (ru) "Цвета телефона" else "Match phone colors"
    val matchPhoneSub: String
        get() = if (ru) "Использовать цвета обоев рабочего стола"
        else "Use your wallpaper colors for the app"

    val haptics: String get() = if (ru) "Вибро" else "Haptics"
    val hapticsSub: String
        get() = if (ru) "Вибрация при объездах и столкновениях"
        else "Vibrate on close calls and crashes"

    val sound: String get() = if (ru) "Звук" else "Sound"
    val soundSub: String get() = if (ru) "Мотор, эффекты и музыка" else "Engine and effects"

    val language: String get() = if (ru) "Язык интерфейса" else "Interface language"
    val langAuto: String get() = if (ru) "Авто" else "Auto"
    val langEn: String get() = "English"
    val langRu: String get() = "Русский"

    val xTitle: String get() = "X (Twitter)"
    val xSub: String get() = "@Bleueyis"
    val discordTitle: String get() = "Discord"
    val discordSub: String
        get() = if (ru) "Присоединяйся · удерживай, чтобы скопировать"
        else "Join the community · hold to copy invite"
    val rateTitle: String get() = if (ru) "Оценка и отзывы" else "Rate & feedback"
    val rateSub: String
        get() = if (ru) "Расскажи, что думаешь, в Discord"
        else "Tell us what you think on Discord"
    val versionLine: String get() = "Tunnel Dash v2.0.0 · Bleu Studio"
    val linkCopied: String get() = if (ru) "Ссылка скопирована" else "Link copied"

    val resetProgress: String get() = if (ru) "Сбросить прогресс" else "Reset progress"
    val resetTitle: String get() = if (ru) "Сбросить прогресс?" else "Reset progress?"
    val resetBody: String
        get() = if (ru) "Рекорд, монеты, машины и достижения будут удалены. Необратимо."
        else "High score, coins, cars and achievements will be deleted. This cannot be undone."
    val resetConfirm: String get() = if (ru) "Сбросить" else "Reset"
    val cancel: String get() = if (ru) "Отмена" else "Cancel"

    /* -------------------------------- Welcome --------------------------------- */

    val welcomeTitle: String get() = if (ru) "Добро пожаловать в Tunnel Dash" else "Welcome to Tunnel Dash"
    val welcomeBody: String
        get() = if (ru) "Уворачивайся от машин, собирай монеты\nи побей свой лучший счёт"
        else "Dodge the cars, grab the coins\nand beat your best score"

    /* --------------------------------- Game ----------------------------------- */

    fun placeLabel(place: Int): String = when (place) {
        0 -> if (ru) "ШОССЕЙНЫЙ ПОРТАЛ" else "HIGHWAY PORTAL"
        1 -> if (ru) "ВЕНТИЛЯЦИОННЫЙ ТОННЕЛЬ" else "JET-FAN TUNNEL"
        else -> if (ru) "НЕОНОВЫЙ ГОРОД" else "NEON CITY"
    }

    fun closeCall(bonus: Int): String =
        if (ru) "БЛИЗКИЙ ОБЪЕЗД +$bonus" else "CLOSE CALL +$bonus"

    fun combo(n: Int): String = if (ru) "КОМБО ×$n" else "COMBO ×$n"

    val steerHint: String
        get() = if (ru) "Тяни влево и вправо, чтобы рулить"
        else "Swipe left or right to steer"
    val tutorialHint: String
        get() = if (ru) "Свайпай влево-вправо — переключай полосы и собирай монеты"
        else "Swipe left / right to change lanes and grab coins"

    val pausedTitle: String get() = if (ru) "Пауза" else "Paused"
    fun pausedBody(score: Int): String = if (ru) "Счёт: $score" else "Score: $score"
    val resume: String get() = if (ru) "Продолжить" else "Resume"
    val restart: String get() = if (ru) "Заново" else "Restart"
    val exit: String get() = if (ru) "Выйти" else "Exit"
    val home: String get() = if (ru) "Меню" else "Home"

    val newBest: String get() = if (ru) "НОВЫЙ РЕКОРД!" else "NEW RECORD!"
    val runEnded: String get() = if (ru) "ЗАЕЗД ОКОНЧЕН" else "RUN OVER"
    val playAgain: String get() = if (ru) "Ещё раз" else "Play Again"

    val pShield: String get() = if (ru) "ЩИТ" else "SHIELD"
    val pMagnet: String get() = if (ru) "МАГНИТ" else "MAGNET"
    val pX2: String get() = "×2"

    val hudExit: String get() = if (ru) "Выйти из игры" else "Exit game"
    val hudPause: String get() = if (ru) "Пауза" else "Pause game"
    fun scoreA11y(score: Int): String = if (ru) "Счёт $score" else "Score $score"
    val gameViewA11y: String
        get() = if (ru) "Игровой тоннель. Тяни влево или вправо, чтобы рулить."
        else "Tunnel game view. Drag left or right to steer."
    val countdownA11y: String get() = if (ru) "Старт через %d" else "Starting in %d"

    /* -------------------------------- Garage ---------------------------------- */

    val garageTitle: String get() = if (ru) "Гараж" else "Garage"
    val garageSubtitle: String
        get() = if (ru) "Выбери тачку — цвет влияет на машину в игре"
        else "Pick your ride — it colors your car in-game"
    val locked: String get() = if (ru) "ЗАКРЫТО" else "LOCKED"
    val selected: String get() = if (ru) "ВЫБРАНА" else "SELECTED"
    val select: String get() = if (ru) "ВЫБРАТЬ" else "SELECT"
    val buy: String get() = if (ru) "КУПИТЬ" else "BUY"
    val notEnough: String
        get() = if (ru) "Недостаточно монет"
        else "Not enough coins"
    fun ownedCount(unlocked: Int, total: Int): String =
        if (ru) "$unlocked / $total машин" else "$unlocked / $total cars"

    /* ----------------------------- Achievements -------------------------------- */

    val achievementsTitle: String get() = if (ru) "Достижения" else "Achievements"
    val achievementsSubtitle: String
        get() = if (ru) "Выполняй цели и забирай монеты"
        else "Hit goals, claim coins"
    val claim: String get() = if (ru) "ЗАБРАТЬ" else "CLAIM"
    val claimed: String get() = if (ru) "Получено" else "Claimed"
    fun reward(n: Int): String = "+$n"
    fun progress(cur: Int, goal: Int): String = "$cur / $goal"

    /* -------------------------------- Share ----------------------------------- */

    fun shareText(score: Int): String = if (score > 0) {
        if (ru) "Я набрал ${formatScore(score)} в Tunnel Dash! Сможешь больше?"
        else "I scored ${formatScore(score)} in Tunnel Dash! Can you beat it?"
    } else {
        if (ru) "Попробуй Tunnel Dash — уворачивайся от машин и побей мой счёт!"
        else "Try Tunnel Dash — dodge the cars and beat my score!"
    }
    val shareChooser: String get() = if (ru) "Поделиться счётом" else "Share your score"
    val shareCardLabel: String get() = if (ru) "РЕКОРД" else "HIGH SCORE"
    val shareImageFailed: String
        get() = if (ru) "Не удалось создать картинку"
        else "Image share failed"

    /* ------------------------------- Helpers ---------------------------------- */

    fun meters(m: Int): String = if (ru) "$m м" else "$m m"
}

/** Default strings follow the phone locale; Settings can override through [LocalStrings]. */
val LocalStrings = staticCompositionLocalOf { Strings(Language.isRussian(LangMode.Auto)) }
