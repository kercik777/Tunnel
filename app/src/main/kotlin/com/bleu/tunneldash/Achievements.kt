package com.bleu.tunneldash

/** A permanent goal with a one-time coin reward. */
data class Achievement(
    val id: String,
    val titleEn: String,
    val titleRu: String,
    val descEn: String,
    val descRu: String,
    val reward: Int,
    /** Current / goal progress out of the player's lifetime stats. */
    val progress: (Prefs) -> Pair<Int, Int>
) {
    fun title(ru: Boolean) = if (ru) titleRu else titleEn
    fun desc(ru: Boolean) = if (ru) descRu else descEn
    fun isDone(p: Prefs): Boolean = progress(p).let { it.first >= it.second }
}

object Achievements {
    val all: List<Achievement> = listOf(
        Achievement(
            id = "first_run",
            titleEn = "First Steps", titleRu = "Первые шаги",
            descEn = "Finish your first run", descRu = "Заверши свой первый заезд",
            reward = 20,
            progress = { p -> p.plays to 1 }
        ),
        Achievement(
            id = "close_10",
            titleEn = "Near Miss", titleRu = "Впритык",
            descEn = "10 close calls in total", descRu = "10 близких объездов суммарно",
            reward = 50,
            progress = { p -> p.totalCloseCalls to 10 }
        ),
        Achievement(
            id = "close_100",
            titleEn = "Untouchable", titleRu = "Неприкосновенный",
            descEn = "100 close calls in total", descRu = "100 близких объездов суммарно",
            reward = 200,
            progress = { p -> p.totalCloseCalls to 100 }
        ),
        Achievement(
            id = "score_500",
            titleEn = "Speed Demon", titleRu = "Демон скорости",
            descEn = "Score 500 in a single run", descRu = "Набери 500 за один заезд",
            reward = 75,
            progress = { p -> p.highScore to 500 }
        ),
        Achievement(
            id = "score_2000",
            titleEn = "Legend", titleRu = "Легенда",
            descEn = "Score 2000 in a single run", descRu = "Набери 2000 за один заезд",
            reward = 250,
            progress = { p -> p.highScore to 2000 }
        ),
        Achievement(
            id = "coins_100",
            titleEn = "Coin Collector", titleRu = "Коллекционер",
            descEn = "Collect 100 coins", descRu = "Собери 100 монет",
            reward = 100,
            progress = { p -> p.totalCoinsEarned to 100 }
        ),
        Achievement(
            id = "coins_1000",
            titleEn = "Treasury", titleRu = "Казна",
            descEn = "Collect 1000 coins", descRu = "Собери 1000 монет",
            reward = 400,
            progress = { p -> p.totalCoinsEarned to 1000 }
        ),
        Achievement(
            id = "combo_10",
            titleEn = "Combo Master", titleRu = "Мастер комбо",
            descEn = "Chain 10 close calls in one run", descRu = "Свяжи 10 объездов подряд",
            reward = 150,
            progress = { p -> p.bestCombo to 10 }
        ),
        Achievement(
            id = "garage_1",
            titleEn = "New Wheels", titleRu = "Новые колёса",
            descEn = "Unlock your first extra car", descRu = "Открой свою первую доп. машину",
            reward = 50,
            progress = { p -> p.unlockedCars.size to 2 }
        ),
        Achievement(
            id = "dist_5000",
            titleEn = "Marathon", titleRu = "Марафон",
            descEn = "Drive 5 000 m in total", descRu = "Проедь 5 000 м суммарно",
            reward = 150,
            progress = { p -> p.totalDistanceM to 5000 }
        )
    )

    fun byId(id: String): Achievement? = all.firstOrNull { it.id == id }
}
