/*
 * ARCH CONTRACT — IngredientLineParser
 * Role: Pure-text parser and formatter for ingredient quantities, fractions, units, names, and prep notes.
 * Owns: Unit alias normalization, unicode/slash fraction parsing, and 2-decimal quantity formatting.
 * Does NOT own: Grocery aisle classification or UI state.
 * Depends on: com.local.recipebook.data.schema.IngredientItem
 * Invariant: Reuse everywhere; never duplicate ingredient quantity/unit regexes in UI composables.
 */
package com.local.recipebook.domain.ingest

import com.local.recipebook.data.schema.IngredientItem
import java.util.Locale
import kotlin.math.roundToLong

object IngredientLineParser {
    private val unitAliases = mapOf(
        "c" to "cup", "c." to "cup", "cup" to "cup", "cups" to "cups",
        "tbsp" to "tbsp", "tbsp." to "tbsp", "tbs" to "tbsp", "tbs." to "tbsp",
        "tablespoon" to "tbsp", "tablespoons" to "tbsp",
        "tsp" to "tsp", "tsp." to "tsp", "teaspoon" to "tsp", "teaspoons" to "tsp",
        "oz" to "oz", "oz." to "oz", "ounce" to "oz", "ounces" to "oz",
        "lb" to "lb", "lb." to "lb", "lbs" to "lbs", "lbs." to "lbs",
        "pound" to "lb", "pounds" to "lbs",
        "g" to "g", "g." to "g", "gram" to "g", "grams" to "g",
        "kg" to "kg", "ml" to "ml", "l" to "L",
        "pt" to "pt", "pt." to "pt", "pint" to "pt", "pints" to "pt",
        "qt" to "qt", "qt." to "qt", "quart" to "qt", "quarts" to "qt",
        "gal" to "gal", "gal." to "gal", "gallon" to "gal", "gallons" to "gal",
        "clove" to "clove", "cloves" to "cloves",
        "can" to "can", "cans" to "cans",
        "jar" to "jar", "jars" to "jars",
        "pkg" to "pkg", "pkg." to "pkg", "package" to "pkg", "packages" to "pkg",
        "pinch" to "pinch", "dash" to "dash",
        "slice" to "slice", "slices" to "slices",
        "sprig" to "sprig", "sprigs" to "sprigs",
        "bunch" to "bunch", "head" to "head",
        "stalk" to "stalk", "stalks" to "stalks"
    )

    private val unicodeFractions = mapOf(
        '¼' to 0.25, '½' to 0.5, '¾' to 0.75,
        '⅓' to 1.0 / 3.0, '⅔' to 2.0 / 3.0,
        '⅛' to 0.125, '⅜' to 0.375, '⅝' to 0.625, '⅞' to 0.875
    )

    fun parse(rawLine: String, index: Int): IngredientItem {
        val cleaned = rawLine
            .removePrefix("-").removePrefix("•").removePrefix("*").trim()
            .replace(Regex("\\s+"), " ")

        val tokens = cleaned.split(" ").toMutableList()
        var qty = 1.0
        var hasExplicitQty = false

        // Parse leading number, mixed fraction ("1 1/2"), slash fraction ("1/2"), or unicode fraction ("½")
        if (tokens.isNotEmpty()) {
            val firstQty = parseQuantityToken(tokens[0])
            if (firstQty != null) {
                qty = firstQty
                hasExplicitQty = true
                tokens.removeAt(0)

                // Check for a trailing fraction token like "1" followed by "1/4" or "¼"
                if (tokens.isNotEmpty()) {
                    val secondQty = parseFractionOnly(tokens[0])
                    if (secondQty != null) {
                        qty += secondQty
                        tokens.removeAt(0)
                    }
                }
            }
        }

        // Parse unit (with or without trailing period, e.g. "c." or "tbsp.")
        var unit = ""
        if (tokens.isNotEmpty()) {
            val candidate = tokens[0].lowercase().trimEnd(',')
            val matchedUnit = unitAliases[candidate] ?: unitAliases[candidate.trimEnd('.')]
            if (matchedUnit != null && tokens.size > 1) {
                unit = matchedUnit
                tokens.removeAt(0)
            }
        }

        val remainder = tokens.joinToString(" ").trim()
        val parts = remainder.split(",", limit = 2)
        val name = parts[0].trim().ifBlank { cleaned }
        val prepNote = parts.getOrNull(1)?.trim().orEmpty()

        return IngredientItem(
            id = "ing_${index}_${System.currentTimeMillis() % 10000}",
            qty = roundToTwoDecimals(if (hasExplicitQty) qty else 1.0),
            unit = unit,
            name = name,
            prepNote = prepNote
        )
    }

    /**
     * Parses a user-entered quantity string such as:
     * "2", "1.5", ".5", "3/4", "1 1/2", "1-1/2", "½", or "1½".
     */
    fun parseQuantity(raw: String): Double? {
        val clean = raw.trim()
            .replace('-', ' ')
            .replace(Regex("\\s+"), " ")
        if (clean.isEmpty()) return null

        val parts = clean.split(" ")
        if (parts.size == 1) {
            return parseQuantityToken(parts[0])?.let { roundToTwoDecimals(it) }
        }
        if (parts.size == 2) {
            val whole = parts[0].toDoubleOrNull() ?: return null
            val frac = parseFractionOnly(parts[1]) ?: return null
            return roundToTwoDecimals(whole + frac)
        }
        return null
    }

    /**
     * Formats any quantity to at most 2 decimal places with trailing zeros stripped.
     * Examples: 2.0 -> "2", 1.50 -> "1.5", 0.3333 -> "0.33".
     */
    fun formatQuantity(qty: Double): String {
        val rounded = roundToTwoDecimals(qty)
        if (rounded == rounded.toLong().toDouble()) {
            return rounded.toLong().toString()
        }
        return String.format(Locale.US, "%.2f", rounded)
            .trimEnd('0')
            .trimEnd('.')
    }

    fun roundToTwoDecimals(value: Double): Double {
        return (value * 100.0).roundToLong() / 100.0
    }

    private fun parseQuantityToken(token: String): Double? {
        val clean = token.trim().trimEnd('.')
        if (clean.length == 1 && clean[0] in unicodeFractions) {
            return unicodeFractions[clean[0]]
        }
        // Mixed unicode like "1½"
        if (clean.length >= 2 && clean.last() in unicodeFractions) {
            val whole = clean.dropLast(1).toDoubleOrNull() ?: return null
            return whole + (unicodeFractions[clean.last()] ?: 0.0)
        }
        if ('/' in clean) {
            return parseFractionOnly(clean)
        }
        return clean.toDoubleOrNull()
    }

    private fun parseFractionOnly(token: String): Double? {
        val clean = token.trim()
        if (clean.length == 1 && clean[0] in unicodeFractions) {
            return unicodeFractions[clean[0]]
        }
        val slashParts = clean.split("/")
        if (slashParts.size == 2) {
            val num = slashParts[0].toDoubleOrNull() ?: return null
            val den = slashParts[1].toDoubleOrNull() ?: return null
            if (den != 0.0) return num / den
        }
        return null
    }
}
