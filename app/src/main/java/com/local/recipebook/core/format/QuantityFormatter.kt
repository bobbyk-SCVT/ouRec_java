package com.local.recipebook.core.format

import java.text.DecimalFormat
import kotlin.math.abs
import kotlin.math.floor

object QuantityFormatter {
    private val unicodeFractions = listOf(
        1.0 / 8.0 to "⅛",
        1.0 / 4.0 to "¼",
        1.0 / 3.0 to "⅓",
        3.0 / 8.0 to "⅜",
        1.0 / 2.0 to "½",
        5.0 / 8.0 to "⅝",
        2.0 / 3.0 to "⅔",
        3.0 / 4.0 to "¾",
        7.0 / 8.0 to "⅞"
    )

    private val fallbackFmt = DecimalFormat("#.##")

    /**
     * Converts a decimal quantity (e.g. 1.25, 0.333, 2.0) into a kitchen fraction (e.g. "1 ¼", "⅓", "2").
     * Falls back to a clean 2-decimal number if it doesn't match a common fraction.
     */
    fun formatFraction(value: Double, tolerance: Double = 0.03): String {
        if (value <= 0.0) return "0"

        val whole = floor(value).toInt()
        val remainder = value - whole

        if (remainder < tolerance) return whole.toString()
        if (1.0 - remainder < tolerance) return (whole + 1).toString()

        val match = unicodeFractions.minByOrNull { abs(it.first - remainder) }
        if (match != null && abs(match.first - remainder) <= tolerance) {
            return if (whole > 0) "$whole ${match.second}" else match.second
        }

        return fallbackFmt.format(value)
    }

    /**
     * Formats cooking units for quick visual distinction (e.g. "tbsp" -> "Tbsp", "tsp" -> "tsp").
     */
    fun formatUnit(unit: String): String {
        val trimmed = unit.trim()
        return when (trimmed.lowercase()) {
            "tbsp", "tbsp.", "tbs", "tbs.", "tablespoon", "tablespoons" -> "Tbsp"
            "tsp", "tsp.", "teaspoon", "teaspoons" -> "tsp"
            else -> trimmed
        }
    }

    /**
     * Replaces standalone decimals followed by common cooking units inside procedure text
     * (e.g. "Add 0.5 cup water") with fractions ("Add ½ cup water"), while leaving
     * metric weights or temperatures like "375.5°F" untouched. Also capitalizes "Tbsp".
     */
    fun replaceDecimalsInText(text: String): String {
        val decimalRegex = Regex(
            """\b(\d+\.\d+)\b(?=\s*(?:cups?|tbsp|tablespoons?|tsp|teaspoons?|oz|ounces?|lbs?|pounds?|cloves?|pinch(?:es)?|inch(?:es)?|in|quarts?|qt|pints?|pt|gallons?|gal)\b)""",
            RegexOption.IGNORE_CASE
        )
        val tbspRegex = Regex("""\btbsp\.?\b""", RegexOption.IGNORE_CASE)

        return decimalRegex.replace(text) { matchResult ->
            val num = matchResult.value.toDoubleOrNull()
            if (num != null) formatFraction(num) else matchResult.value
        }.let { updated ->
            tbspRegex.replace(updated, "Tbsp")
        }
    }
}