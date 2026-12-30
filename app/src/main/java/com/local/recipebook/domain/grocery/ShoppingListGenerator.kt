package com.local.recipebook.domain.grocery

import com.local.recipebook.core.branding.BrandSkin
import com.local.recipebook.core.format.QuantityFormatter
import com.local.recipebook.data.schema.Recipe
import com.local.recipebook.domain.math.IngredientDensity
import java.text.DecimalFormat

data class GroceryItem(
    val key: String,
    val name: String,
    val totalQty: Double,
    val unit: String,
    val category: String,
    val recipeSources: List<String>,
    val approxWeightLabel: String? = null
) {
    fun formatLine(qtyFormat: DecimalFormat? = null): String {
        val qtyStr = if (totalQty > 0.0) "${QuantityFormatter.formatFraction(totalQty)} " else ""
        val unitStr = if (unit.isNotBlank()) "${QuantityFormatter.formatUnit(unit)} " else ""
        val base = "$qtyStr$unitStr$name".trim()
        return if (!approxWeightLabel.isNullOrBlank()) "$base ($approxWeightLabel)" else base
    }
}

object ShoppingListGenerator {
    private val qtyFormat = DecimalFormat("#.##")

    private val CATEGORY_ORDER = listOf(
        "Produce",
        "Meat & Seafood",
        "Dairy & Eggs",
        "Bakery & Grains",
        "Pantry & Spices",
        "Canned & Jarred",
        "Frozen",
        "Other"
    )

    fun buildFromMealPlan(
        mealPlan: Map<String, List<String>>,
        allRecipes: List<Recipe>
    ): Map<String, List<GroceryItem>> {
        val recipeById = allRecipes.associateBy { it.id }
        val scheduledRecipes = mealPlan.values
            .flatten()
            .mapNotNull { recipeById[it] }
        return buildFromRecipes(scheduledRecipes)
    }

    fun buildFromRecipes(recipes: List<Recipe>): Map<String, List<GroceryItem>> {
        if (recipes.isEmpty()) return emptyMap()

        data class Accumulator(
            val displayName: String,
            var qty: Double,
            val unit: String,
            val category: String,
            val sources: LinkedHashSet<String>
        )

        val buckets = LinkedHashMap<String, Accumulator>()

        recipes.forEach { recipe ->
            recipe.ingredients.forEach { ing ->
                val cleanName = ing.name.trim()
                if (cleanName.isEmpty()) return@forEach

                val normUnit = IngredientDensity.normalizeUnit(ing.unit)
                val baseNameKey = IngredientDensity.stripPrepAdjectives(cleanName)
                val normalizedCategory = normalizeCategory(ing.category, baseNameKey)
                val bucketKey = "$baseNameKey|$normUnit"

                val existing = buckets[bucketKey]
                if (existing != null) {
                    existing.qty += ing.qty
                    existing.sources.add(recipe.title)
                } else {
                    val displayLabel = baseNameKey.replaceFirstChar { it.uppercase() }
                    buckets[bucketKey] = Accumulator(
                        displayName = displayLabel,
                        qty = ing.qty,
                        unit = ing.unit.trim(),
                        category = normalizedCategory,
                        sources = linkedSetOf(recipe.title)
                    )
                }
            }
        }

        val items = buckets.entries.map { (key, acc) ->
            val normUnit = IngredientDensity.normalizeUnit(acc.unit)
            val grams = if (acc.qty > 0.0 && normUnit.isNotBlank() && normUnit != "whole" && normUnit != "clove" && normUnit != "cloves" && normUnit != "fillet" && normUnit != "fillets" && normUnit != "large" && normUnit != "medium" && normUnit != "small") {
                IngredientDensity.toGrams(acc.displayName.lowercase(), normUnit, acc.qty)
            } else {
                null
            }
            val weightLabel = if (grams != null && grams > 0.0) {
                IngredientDensity.formatShoppingWeight(grams)
            } else {
                null
            }

            GroceryItem(
                key = key,
                name = acc.displayName,
                totalQty = acc.qty,
                unit = acc.unit,
                category = acc.category,
                recipeSources = acc.sources.toList(),
                approxWeightLabel = weightLabel
            )
        }

        val grouped = items.groupBy { it.category }
        val ordered = LinkedHashMap<String, List<GroceryItem>>()

        CATEGORY_ORDER.forEach { cat ->
            grouped[cat]?.let { list ->
                ordered[cat] = list.sortedBy { it.name.lowercase() }
            }
        }
        grouped.keys
            .filter { it !in ordered }
            .sorted()
            .forEach { extraCat ->
                ordered[extraCat] = grouped.getValue(extraCat).sortedBy { it.name.lowercase() }
            }

        return ordered
    }

    fun formatAsChecklistText(
        groupedItems: Map<String, List<GroceryItem>>,
        checkedKeys: Set<String>,
        brand: BrandSkin,
        scopeLabel: String? = null
    ): String {
        if (groupedItems.isEmpty()) return ""
        val header = if (!scopeLabel.isNullOrBlank()) {
            "${brand.fullDisplayName.uppercase()} — GROCERY LIST ($scopeLabel)"
        } else {
            "${brand.fullDisplayName.uppercase()} — GROCERY LIST"
        }
        return buildString {
            appendLine(header)
            appendLine()
            groupedItems.forEach { (category, items) ->
                val remaining = items.filterNot { it.key in checkedKeys }
                if (remaining.isNotEmpty()) {
                    appendLine("${category.uppercase()}:")
                    remaining.forEach { item ->
                        appendLine(item.formatLine(qtyFormat))
                    }
                    appendLine()
                }
            }
            append("Generated by ${brand.fullDisplayName}")
        }.trim()
    }

    private fun normalizeCategory(rawCategory: String?, ingredientName: String): String {
        val raw = rawCategory.orEmpty().trim()
        if (raw.isNotEmpty()) {
            return when (raw.lowercase()) {
                "produce", "vegetable", "vegetables", "fruit", "herbs" -> "Produce"
                "meat", "poultry", "seafood", "fish", "protein" -> "Meat & Seafood"
                "dairy", "eggs", "cheese" -> "Dairy & Eggs"
                "bakery", "bread", "grains", "pasta" -> "Bakery & Grains"
                "pantry", "spices", "seasoning", "oil", "baking" -> "Pantry & Spices"
                "canned", "jarred", "condiments" -> "Canned & Jarred"
                "frozen" -> "Frozen"
                else -> raw.replaceFirstChar { it.uppercase() }
            }
        }

        val lower = ingredientName.lowercase()
        return when {
            listOf("garlic", "onion", "tomato", "pepper", "cilantro", "parsley", "basil", "lemon", "lime", "spinach", "carrot", "potato", "lettuce", "avocado", "ginger", "scallion", "mushroom").any { it in lower } -> "Produce"
            listOf("chicken", "beef", "pork", "salmon", "shrimp", "bacon", "sausage", "turkey", "steak", "cod").any { it in lower } -> "Meat & Seafood"
            listOf("milk", "butter", "cheese", "cream", "yogurt", "egg", "parmesan", "mozzarella", "cheddar").any { it in lower } -> "Dairy & Eggs"
            listOf("flour", "sugar", "salt", "pepper", "oil", "vinegar", "cumin", "paprika", "oregano", "cinnamon", "baking", "soy sauce", "honey", "vanilla", "yeast").any { it in lower } -> "Pantry & Spices"
            listOf("bread", "tortilla", "pasta", "spaghetti", "rice", "oats", "noodle").any { it in lower } -> "Bakery & Grains"
            listOf("broth", "stock", "beans", "tomato paste", "coconut milk", "mustard", "mayo").any { it in lower } -> "Canned & Jarred"
            else -> "Other"
        }
    }
}