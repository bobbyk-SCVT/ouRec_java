package com.local.recipebook.domain.math

import java.util.Locale

object IngredientDensity {

    val defaultGramsPerCup: Map<String, Double> = mapOf(
        "flour" to 120.0,
        "all-purpose flour" to 120.0,
        "all purpose flour" to 120.0,
        "bread flour" to 127.0,
        "whole wheat flour" to 120.0,
        "cake flour" to 114.0,
        "cornstarch" to 128.0,
        "sugar" to 200.0,
        "granulated sugar" to 200.0,
        "white sugar" to 200.0,
        "brown sugar" to 213.0,
        "powdered sugar" to 120.0,
        "confectioners sugar" to 120.0,
        "butter" to 227.0,
        "unsalted butter" to 227.0,
        "salted butter" to 227.0,
        "cocoa powder" to 85.0,
        "oats" to 90.0,
        "rolled oats" to 90.0,
        "rice" to 185.0,
        "white rice" to 185.0,
        "brown rice" to 190.0,
        "quinoa" to 170.0,
        "honey" to 340.0,
        "maple syrup" to 315.0,
        "olive oil" to 216.0,
        "extra virgin olive oil" to 216.0,
        "vegetable oil" to 218.0,
        "canola oil" to 218.0,
        "avocado oil" to 216.0,
        "coconut oil" to 218.0,
        "sesame oil" to 216.0,
        "oil" to 216.0,
        "milk" to 240.0,
        "whole milk" to 240.0,
        "buttermilk" to 240.0,
        "heavy cream" to 238.0,
        "cream" to 238.0,
        "sour cream" to 240.0,
        "yogurt" to 245.0,
        "greek yogurt" to 245.0,
        "cream cheese" to 232.0,
        "parmesan" to 100.0,
        "cheddar" to 113.0,
        "mozzarella" to 113.0,
        "water" to 236.6,
        "broth" to 240.0,
        "chicken broth" to 240.0,
        "beef broth" to 240.0,
        "soy sauce" to 255.0,
        "vinegar" to 238.0,
        "baking powder" to 192.0,
        "baking soda" to 230.0,
        "salt" to 288.0,
        "kosher salt" to 240.0,
        "vanilla extract" to 208.0,
        "vanilla" to 208.0,
        "peanut butter" to 258.0,
        "mayonnaise" to 220.0,
        "mayo" to 220.0,
        "mustard" to 250.0,
        "ketchup" to 240.0,
        "tomato paste" to 262.0,
        "tomato sauce" to 245.0
    )

    /** Curated, deduplicated list for the Smart Kitchen Converter dropdown. */
    val commonPresetIngredients: List<String> = listOf(
        "All-Purpose Flour",
        "Bread Flour",
        "Whole Wheat Flour",
        "Cake Flour",
        "Granulated Sugar",
        "Brown Sugar",
        "Powdered Sugar",
        "Butter",
        "Cocoa Powder",
        "Rolled Oats",
        "White Rice",
        "Brown Rice",
        "Quinoa",
        "Honey",
        "Maple Syrup",
        "Olive Oil",
        "Vegetable Oil",
        "Milk",
        "Buttermilk",
        "Heavy Cream",
        "Sour Cream",
        "Greek Yogurt",
        "Cream Cheese",
        "Water",
        "Soy Sauce",
        "Vinegar",
        "Cornstarch",
        "Baking Powder",
        "Baking Soda",
        "Table Salt",
        "Kosher Salt",
        "Peanut Butter",
        "Tomato Paste"
    )

    private val prepAdjectives = setOf(
        "melted", "softened", "room", "temperature", "chilled", "cold", "warm", "hot",
        "unsalted", "salted", "fresh", "dried", "ground", "chopped", "diced", "minced",
        "sliced", "grated", "shredded", "crushed", "finely", "roughly", "lightly",
        "packed", "sifted", "extra", "virgin", "organic", "raw", "cooked", "frozen"
    )

    val weightToGrams: Map<String, Double> = mapOf(
        "g" to 1.0,
        "kg" to 1000.0,
        "oz" to 28.3495,
        "lb" to 453.592
    )

    val volumeToCups: Map<String, Double> = mapOf(
        "tsp" to 1.0 / 48.0,
        "tbsp" to 1.0 / 16.0,
        "fl oz" to 1.0 / 8.0,
        "cup" to 1.0,
        "pt" to 2.0,
        "qt" to 4.0,
        "gal" to 16.0,
        "ml" to 1.0 / 236.588,
        "l" to 1000.0 / 236.588
    )

    fun stripPrepAdjectives(rawName: String): String {
        val clean = rawName.trim().lowercase().replace(Regex("""\s+"""), " ")
        val stripped = clean.split(" ")
            .filterNot { it in prepAdjectives }
            .joinToString(" ")
        return stripped.ifBlank { clean }
    }

    fun normalizeUnit(raw: String): String {
        val cleaned = raw.trim().lowercase().removeSuffix(".").replace(Regex("""\s+"""), " ")
        return when (cleaned) {
            "c", "cp", "cup", "cups" -> "cup"
            "tsp", "t", "teaspoon", "teaspoons" -> "tsp"
            "tbsp", "tbs", "tb", "tablespoon", "tablespoons" -> "tbsp"
            "fl oz", "fl. oz", "floz", "fluid ounce", "fluid ounces" -> "fl oz"
            "oz", "ounce", "ounces" -> "oz"
            "lb", "lbs", "pound", "pounds" -> "lb"
            "g", "gm", "gram", "grams" -> "g"
            "kg", "kilogram", "kilograms" -> "kg"
            "ml", "milliliter", "milliliters" -> "ml"
            "l", "liter", "liters" -> "l"
            "pt", "pint", "pints" -> "pt"
            "qt", "quart", "quarts" -> "qt"
            "gal", "gallon", "gallons" -> "gal"
            "clove", "cloves" -> "clove"
            "slice", "slices" -> "slice"
            "can", "cans" -> "can"
            "pinch", "pinches" -> "pinch"
            "dash", "dashes" -> "dash"
            else -> cleaned
        }
    }

    fun isWeightUnit(normalizedUnit: String): Boolean = normalizedUnit in weightToGrams

    fun isVolumeUnit(normalizedUnit: String): Boolean = normalizedUnit in volumeToCups

    fun lookupGramsPerCup(
        nameKey: String,
        overrides: Map<String, Double> = emptyMap()
    ): Double? {
        val clean = nameKey.trim().lowercase().replace(Regex("""\s+"""), " ")
        val stripped = stripPrepAdjectives(clean)

        // 1. Check user overrides first (exact, then stripped, then partial)
        if (overrides.isNotEmpty()) {
            overrides[clean]?.let { return it }
            if (stripped.isNotBlank()) {
                overrides[stripped]?.let { return it }
            }
            overrides.entries
                .sortedByDescending { it.key.length }
                .firstOrNull { (k, _) -> clean.contains(k.lowercase()) }
                ?.value
                ?.let { return it }
        }

        // 2. Fallback to built-in defaults
        defaultGramsPerCup[clean]?.let { return it }
        if (stripped.isNotBlank()) {
            defaultGramsPerCup[stripped]?.let { return it }
        }

        return defaultGramsPerCup.entries
            .sortedByDescending { it.key.length }
            .firstOrNull { (k, _) -> clean.contains(k) }
            ?.value
    }

    fun toGrams(
        nameKey: String,
        normalizedUnit: String,
        qty: Double,
        overrides: Map<String, Double> = emptyMap()
    ): Double? {
        weightToGrams[normalizedUnit]?.let { return qty * it }
        val gPerCup = lookupGramsPerCup(nameKey, overrides) ?: return null
        val cups = volumeToCups[normalizedUnit] ?: return null
        return qty * cups * gPerCup
    }

    fun fromGrams(
        nameKey: String,
        targetNormalizedUnit: String,
        grams: Double,
        overrides: Map<String, Double> = emptyMap()
    ): Double? {
        weightToGrams[targetNormalizedUnit]?.let { return grams / it }
        val gPerCup = lookupGramsPerCup(nameKey, overrides) ?: return null
        val cupFactor = volumeToCups[targetNormalizedUnit] ?: return null
        if (gPerCup <= 0.0 || cupFactor <= 0.0) return null
        val cups = grams / gPerCup
        return cups / cupFactor
    }

    fun formatShoppingWeight(grams: Double): String {
        val lbs = grams / 453.592
        return if (lbs >= 1.0) {
            String.format(Locale.US, "%.2f lb", lbs).replace(".00 ", " ")
        } else {
            val oz = grams / 28.3495
            String.format(Locale.US, "%.1f oz", oz).replace(".0 ", " ")
        }
    }

    /** Optional store-friendly hint for butter: 1 stick = 113.4 g (8 Tbsp / 4 oz). */
    fun formatButterStickHint(grams: Double): String {
        val sticks = grams / 113.4
        val rounded = String.format(Locale.US, "%.2f", sticks)
            .replace(".00", "")
            .replace("0", "")
            .trimEnd('.')
        return if (sticks <= 1.0) "$rounded stick" else "$rounded sticks"
    }
}