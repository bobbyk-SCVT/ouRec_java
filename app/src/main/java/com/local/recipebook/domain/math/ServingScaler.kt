package com.local.recipebook.domain.math

import com.local.recipebook.data.schema.IngredientItem
import com.local.recipebook.data.schema.Recipe
import com.local.recipebook.domain.ingest.IngredientLineParser
import kotlin.math.roundToInt

data class ScaledIngredient(
    val original: IngredientItem,
    val displayQty: String,
    val displayUnit: String,
    val numericQty: Double
)

object ServingScaler {
    fun scaleIngredients(
        recipe: Recipe,
        targetServings: Int,
        unitSystem: UnitSystem,
        densityOverrides: Map<String, Double> = emptyMap()
    ): List<ScaledIngredient> {
        val factor = targetServings.toDouble() / recipe.baseServings.coerceAtLeast(1)
        return recipe.ingredients.map { item ->
            val rawScaled = item.qty * factor
            val (convertedQty, convertedUnit) = if (
                unitSystem != UnitSystem.ORIGINAL &&
                densityOverrides.isNotEmpty()
            ) {
                val targetUnit = when (unitSystem) {
                    UnitSystem.METRIC -> when (item.unit.trim().lowercase()) {
                        "oz", "lb", "lbs" -> "g"
                        "cup", "cups", "tbsp", "tsp", "fl oz" -> "ml"
                        else -> item.unit
                    }
                    UnitSystem.IMPERIAL -> when (item.unit.trim().lowercase()) {
                        "g" -> "oz"
                        "kg" -> "lb"
                        "ml" -> "cups"
                        "l" -> "cups"
                        else -> item.unit
                    }
                    UnitSystem.ORIGINAL -> item.unit
                }
                val converted = UnitConverter.convertAny(
                    qty = rawScaled,
                    fromUnit = item.unit,
                    toUnit = targetUnit,
                    ingredientName = item.name,
                    densityOverrides = densityOverrides
                )
                if (converted != null) converted to targetUnit
                else UnitConverter.convert(rawScaled, item.unit, unitSystem)
            } else {
                UnitConverter.convert(rawScaled, item.unit, unitSystem)
            }

            val roundedQty = IngredientLineParser.roundToTwoDecimals(convertedQty)
            ScaledIngredient(
                original = item,
                displayQty = IngredientLineParser.formatQuantity(roundedQty),
                displayUnit = convertedUnit,
                numericQty = roundedQty
            )
        }
    }

    fun scaleTimeHint(baseMinutes: Int, baseServings: Int, targetServings: Int): Int {
        val ratio = targetServings.toDouble() / baseServings.coerceAtLeast(1)
        return when {
            ratio >= 1.5 -> (baseMinutes * 1.15).roundToInt()
            ratio <= 0.6 -> (baseMinutes * 0.85).roundToInt()
            else -> baseMinutes
        }
    }
}