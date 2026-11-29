package com.bleu.tunneldash

import androidx.compose.ui.graphics.Color

/**
 * A buyable car. The body shape is shared, but every ride has its own livery:
 * [body] paint, [roof] cabin, [trim] accents/spoiler, optional taxi sign and gold sparkle.
 */
data class CarDef(
    val id: String,
    val nameEn: String,
    val nameRu: String,
    val price: Int,
    val body: Color,
    val roof: Color,
    val trim: Color,
    val taxiSign: Boolean = false,
    val gold: Boolean = false
) {
    fun name(ru: Boolean): String = if (ru) nameRu else nameEn
}

object Garage {
    const val defaultCarId = "pulse"

    val cars: List<CarDef> = listOf(
        CarDef(
            id = "pulse", nameEn = "Pulse", nameRu = "Пульс",
            price = 0,
            body = Color(0xFF2F6BFF), roof = Color(0xFF1B48C4), trim = Color(0xFF4FC3F7)
        ),
        CarDef(
            id = "crimson", nameEn = "Crimson", nameRu = "Красный",
            price = 200,
            body = Color(0xFFE53935), roof = Color(0xFFB71C1C), trim = Color(0xFFFF8A80)
        ),
        CarDef(
            id = "cab", nameEn = "Yellow Cab", nameRu = "Такси",
            price = 400,
            body = Color(0xFFFFC107), roof = Color(0xFFF57F17), trim = Color(0xFF212121),
            taxiSign = true
        ),
        CarDef(
            id = "mint", nameEn = "Mint", nameRu = "Мятный",
            price = 700,
            body = Color(0xFF2EAD5B), roof = Color(0xFF1B7A3E), trim = Color(0xFFB9F6CA)
        ),
        CarDef(
            id = "royal", nameEn = "Royal", nameRu = "Королевский",
            price = 1200,
            body = Color(0xFF8E44AD), roof = Color(0xFF5E337D), trim = Color(0xFFE1BEE7)
        ),
        CarDef(
            id = "solar", nameEn = "Solar", nameRu = "Солнечный",
            price = 2000,
            body = Color(0xFFFF8F00), roof = Color(0xFFE65100), trim = Color(0xFFFFE082)
        ),
        CarDef(
            id = "frost", nameEn = "Frost", nameRu = "Морозный",
            price = 3000,
            body = Color(0xFFECEFF1), roof = Color(0xFF90A4AE), trim = Color(0xFF29B6F6)
        ),
        CarDef(
            id = "gold", nameEn = "Gold Rush", nameRu = "Золотой",
            price = 5000,
            body = Color(0xFFFFD700), roof = Color(0xFFB8860B), trim = Color(0xFF3E2723),
            gold = true
        )
    )

    fun byId(id: String): CarDef = cars.firstOrNull { it.id == id } ?: cars.first()
}
