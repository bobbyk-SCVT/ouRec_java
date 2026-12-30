package com.local.recipebook.domain.math

import java.text.DecimalFormat
import kotlin.math.abs
import kotlin.math.roundToInt

enum class UnitSystem { ORIGINAL, METRIC, IMPERIAL }

enum class OvenMode(val label: String) {
    STANDARD("Standard"),
    CONVECTION("Convection"),
    AIR_FRYER("Air Fryer")
}

data class TempConversionResult(
    val fahrenheit: Int,
    val celsius: Int,
    val gasMark: String,
    val adjustedFahrenheit: Int,
    val adjustedCelsius: Int,
    val modeNote: String?
)

object UnitConverter {
    private val oneDecimal = DecimalFormat("#.#")

    private val KITCHEN_FRACTIONS = listOf(
        0.0 to "",
        0.125 to "⅛",
        0.25 to "¼",
        (1.0 / 3.0) to "⅓",
        0.375 to "⅜",
        0.5 to "½",
        0.625 to "⅝",
        (2.0 / 3.0) to "⅔",
        0.75 to "¾",
        0.875 to "⅞",
        1.0 to ""
    )

    private val GAS_MARK_TABLE = listOf(
        225 to "¼",
        250 to "½",
        275 to "1",
        300 to "2",
        325 to "3",
        350 to "4",
        375 to "5",
        400 to "6",
        425 to "7",
        450 to "8",
        475 to "9",
        500 to "10"
    )

    fun convert(qty: Double, unit: String, target: UnitSystem): Pair<Double, String> {
        if (target == UnitSystem.ORIGINAL) return qty to unit
        val normalized = unit.trim().lowercase()

        return when (target) {
            UnitSystem.METRIC -> when (normalized) {
                "oz" -> (qty * 28.35) to "g"
                "lb", "lbs" -> (qty * 453.59) to "g"
                "cup", "cups" -> (qty * 240.0) to "ml"
                "tbsp" -> (qty * 15.0) to "ml"
                "tsp" -> (qty * 5.0) to "ml"
                else -> qty to unit
            }
            UnitSystem.IMPERIAL -> when (normalized) {
                "g" -> (qty / 28.35) to "oz"
                "kg" -> (qty * 2.2046) to "lb"
                "ml" -> (qty / 240.0) to "cups"
                "l" -> (qty * 4.2268) to "cups"
                else -> qty to unit
            }
            UnitSystem.ORIGINAL -> qty to unit
        }
    }

    /**
     * Ingredient-aware two-way conversion across volume and weight units.
     * Falls back to water density (236.6 g/cup) if an ingredient isn't recognized.
     */
    fun convertAny(
        qty: Double,
        fromUnit: String,
        toUnit: String,
        ingredientName: String = "water",
        densityOverrides: Map<String, Double> = emptyMap()
    ): Double? {
        if (qty <= 0.0) return 0.0
        val fromNorm = IngredientDensity.normalizeUnit(fromUnit)
        val toNorm = IngredientDensity.normalizeUnit(toUnit)
        if (fromNorm == toNorm) return qty

        // Pure volume -> volume (no density needed)
        val fromCups = IngredientDensity.volumeToCups[fromNorm]
        val toCups = IngredientDensity.volumeToCups[toNorm]
        if (fromCups != null && toCups != null) {
            return (qty * fromCups) / toCups
        }

        // Pure weight -> weight (no density needed)
        val fromG = IngredientDensity.weightToGrams[fromNorm]
        val toG = IngredientDensity.weightToGrams[toNorm]
        if (fromG != null && toG != null) {
            return (qty * fromG) / toG
        }

        // Cross volume <-> weight using ingredient density
        val safeIngredient = ingredientName.ifBlank { "water" }
        val grams = IngredientDensity.toGrams(safeIngredient, fromNorm, qty, densityOverrides)
            ?: IngredientDensity.toGrams("water", fromNorm, qty, densityOverrides)
            ?: return null

        return IngredientDensity.fromGrams(safeIngredient, toNorm, grams, densityOverrides)
            ?: IngredientDensity.fromGrams("water", toNorm, grams, densityOverrides)
    }

    /** Formats a cup amount as a friendly kitchen breakdown (e.g., "1 tbsp + 1 tsp"). */
    fun formatMixedVolume(cups: Double): String {
        if (cups <= 0.0) return "0"
        val totalTsp = (cups * 48.0 * 4.0).roundToInt() / 4.0
        val wholeCups = (totalTsp / 48.0).toInt()
        val remAfterCups = totalTsp - (wholeCups * 48.0)
        val tbsp = (remAfterCups / 3.0).toInt()
        val tsp = remAfterCups - (tbsp * 3.0)

        val parts = mutableListOf<String>()
        if (wholeCups > 0) parts += if (wholeCups == 1) "1 cup" else "$wholeCups cups"
        if (tbsp > 0) parts += "$tbsp tbsp"
        if (tsp >= 0.125) parts += "${formatKitchenQty(tsp, "tsp")} tsp"
        return parts.joinToString(" + ").ifBlank { "${formatKitchenQty(totalTsp, "tsp")} tsp" }
    }

    fun convertTemp(
        value: Double,
        isFahrenheit: Boolean,
        ovenMode: OvenMode = OvenMode.STANDARD,
        convectionOffsetF: Int = -25,
        airFryerOffsetF: Int = -25,
        airFryerTimeMultiplier: Double = 0.80,
        ovenCalibrationOffsetF: Int = 0
    ): TempConversionResult {
        val baseF = if (isFahrenheit) value.roundToInt() else ((value * 9.0 / 5.0) + 32.0).roundToInt()
        val baseC = if (isFahrenheit) ((value - 32.0) * 5.0 / 9.0).roundToInt() else value.roundToInt()

        val modeOffsetF = when (ovenMode) {
            OvenMode.STANDARD -> 0
            OvenMode.CONVECTION -> convectionOffsetF
            OvenMode.AIR_FRYER -> airFryerOffsetF
        }
        val adjF = baseF + modeOffsetF + ovenCalibrationOffsetF
        val adjC = ((adjF - 32.0) * 5.0 / 9.0).roundToInt()

        val closestGas = GAS_MARK_TABLE.minByOrNull { abs(it.first - baseF) }
        val gasMark = if (closestGas != null && abs(closestGas.first - baseF) <= 20) {
            "Gas Mark ${closestGas.second}"
        } else {
            "—"
        }

        val modeNote = when (ovenMode) {
            OvenMode.STANDARD -> if (ovenCalibrationOffsetF != 0) {
                "Oven offset applied (${if (ovenCalibrationOffsetF > 0) "+" else ""}${ovenCalibrationOffsetF}°F)"
            } else null
            OvenMode.CONVECTION -> "Convection: ${modeOffsetF}°F from standard"
            OvenMode.AIR_FRYER -> {
                val pct = ((1.0 - airFryerTimeMultiplier) * 100.0).roundToInt()
                "Air Fryer: ${modeOffsetF}°F & check ~$pct% earlier (×${oneDecimal.format(airFryerTimeMultiplier)})"
            }
        }

        return TempConversionResult(
            fahrenheit = baseF,
            celsius = baseC,
            gasMark = gasMark,
            adjustedFahrenheit = adjF,
            adjustedCelsius = adjC,
            modeNote = modeNote
        )
    }

    fun formatKitchenQty(qty: Double, unit: String): String {
        if (qty <= 0.0) return "0"
        val u = unit.trim().lowercase()

        // Metric grams & milliliters: whole numbers under 50, nearest 5 above 50
        if (u == "g" || u == "ml") {
            val rounded = if (qty >= 50.0) ((qty / 5.0).roundToInt() * 5) else qty.roundToInt().coerceAtLeast(1)
            return "$rounded"
        }

        // Liters & kilograms: clean 1-decimal precision (e.g., 1.5 kg)
        if (u == "kg" || u == "l") {
            val rounded = (qty * 10.0).roundToInt() / 10.0
            return oneDecimal.format(rounded.coerceAtLeast(0.1))
        }

        val whole = qty.toInt()
        val frac = qty - whole
        val closest = KITCHEN_FRACTIONS.minByOrNull { abs(it.first - frac) } ?: (0.0 to "")
        val diff = abs(closest.first - frac)

        // If within 0.045 of a standard kitchen fraction, render the clean fraction glyph
        if (diff <= 0.045) {
            val adjustedWhole = if (closest.first == 1.0) whole + 1 else whole
            return when {
                adjustedWhole == 0 && closest.second.isEmpty() -> "⅛"
                adjustedWhole == 0 -> closest.second
                closest.second.isEmpty() -> "$adjustedWhole"
                else -> "$adjustedWhole ${closest.second}"
            }
        }

        // Otherwise cap at 1 clean decimal place (e.g., 1.4 oz instead of 1.410958)
        val rounded = (qty * 10.0).roundToInt() / 10.0
        return oneDecimal.format(rounded.coerceAtLeast(0.1))
    }
}