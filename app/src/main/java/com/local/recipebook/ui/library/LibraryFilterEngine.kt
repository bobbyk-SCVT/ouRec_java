package com.local.recipebook.ui.library

import com.local.recipebook.data.schema.Meal
import com.local.recipebook.data.schema.Recipe
import com.local.recipebook.data.storage.SmartShelf
import com.local.recipebook.data.storage.SmartShelfSortOrder

enum class FilterSigil(val prefix: String, val label: String) {
    MEAL("@", "Meal"),
    CATEGORY("&", "Collection"),
    TAG("#", "Tag"),
    INGREDIENT("$", "Ingredient"),
    EQUIPMENT("%", "Equipment"),
    ANY("", "Any")
}

data class FilterToken(
    val sigil: FilterSigil,
    val value: String,
    val raw: String
) {
    val displayLabel: String
        get() = if (sigil == FilterSigil.ANY) value else "${sigil.prefix}$value"
}

object LibraryFilterEngine {

    /**
     * Parses a comma-separated query string into structured FilterTokens.
     * Supports @meal, &collection, #tag, $ingredient, %equipment, and plain text.
     */
    fun parseTokens(rawQuery: String): List<FilterToken> {
        if (rawQuery.isBlank()) return emptyList()
        return rawQuery.split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .mapNotNull { chunk -> parseSingleToken(chunk) }
    }

    fun parseSingleToken(chunk: String): FilterToken? {
        val trimmed = chunk.trim().removePrefix("-").trim()
        if (trimmed.isEmpty()) return null

        val sigil = when {
            trimmed.startsWith("@") -> FilterSigil.MEAL
            trimmed.startsWith("&") -> FilterSigil.CATEGORY
            trimmed.startsWith("#") -> FilterSigil.TAG
            trimmed.startsWith("$") -> FilterSigil.INGREDIENT
            trimmed.startsWith("%") -> FilterSigil.EQUIPMENT
            else -> FilterSigil.ANY
        }

        val value = if (sigil == FilterSigil.ANY) {
            trimmed.lowercase()
        } else {
            trimmed.drop(1).trim().lowercase()
        }

        if (value.isEmpty()) return null
        return FilterToken(
            sigil = sigil,
            value = value,
            raw = trimmed
        )
    }

    /**
     * Removes a single token string from a comma-separated query string.
     */
    fun removeTokenFromQuery(rawQuery: String, tokenToRemove: FilterToken): String {
        return parseTokens(rawQuery)
            .filterNot { it.sigil == tokenToRemove.sigil && it.value == tokenToRemove.value }
            .joinToString(", ") { it.raw }
    }

    /**
     * Appends a token string to a comma-separated query string if not already present.
     */
    fun appendTokenToQuery(rawQuery: String, newTokenRaw: String): String {
        val existing = parseTokens(rawQuery)
        val parsedNew = parseSingleToken(newTokenRaw) ?: return rawQuery
        if (existing.any { it.sigil == parsedNew.sigil && it.value == parsedNew.value }) {
            return rawQuery
        }
        return (existing.map { it.raw } + parsedNew.raw).joinToString(", ")
    }

    /**
     * Builds a lookup map of recipeId -> lowercase meal names containing that recipe.
     */
    fun buildMealNamesByRecipeId(meals: List<Meal>): Map<String, Set<String>> {
        val map = mutableMapOf<String, MutableSet<String>>()
        meals.forEach { meal ->
            val mealName = meal.name.trim().lowercase()
            if (mealName.isEmpty()) return@forEach
            meal.slots.forEach { slot ->
                if (!slot.isInlineCourse && slot.recipeId.isNotBlank()) {
                    map.getOrPut(slot.recipeId) { mutableSetOf() }.add(mealName)
                }
            }
        }
        return map
    }

    fun filterRecipes(
        recipes: List<Recipe>,
        meals: List<Meal>,
        includeQuery: String,
        excludeQuery: String,
        favoritesOnly: Boolean,
        ratingsEnabled: Boolean,
        sortOrder: SmartShelfSortOrder = SmartShelfSortOrder.TITLE_ASC
    ): List<Recipe> {
        val includeTokens = parseTokens(includeQuery)
        val excludeTokens = parseTokens(excludeQuery)
        val mealNamesByRecipeId = if (includeTokens.any { it.sigil == FilterSigil.MEAL } ||
            excludeTokens.any { it.sigil == FilterSigil.MEAL }
        ) {
            buildMealNamesByRecipeId(meals)
        } else {
            emptyMap()
        }

        val matched = recipes.filter { rec ->
            if (ratingsEnabled && favoritesOnly && !rec.isFavorite) return@filter false

            val recMeals = mealNamesByRecipeId[rec.id].orEmpty()
            val matchesAllIncludes = includeTokens.all { token ->
                recipeMatchesToken(rec, recMeals, token)
            }
            if (!matchesAllIncludes) return@filter false

            val matchesAnyExclude = excludeTokens.any { token ->
                recipeMatchesToken(rec, recMeals, token)
            }
            !matchesAnyExclude
        }

        return sortRecipes(matched, sortOrder)
    }

    fun filterRecipesForShelf(
        recipes: List<Recipe>,
        meals: List<Meal>,
        shelf: SmartShelf,
        ratingsEnabled: Boolean
    ): List<Recipe> {
        return filterRecipes(
            recipes = recipes,
            meals = meals,
            includeQuery = shelf.includeQuery,
            excludeQuery = shelf.excludeQuery,
            favoritesOnly = shelf.favoritesOnly,
            ratingsEnabled = ratingsEnabled,
            sortOrder = shelf.sortOrder
        )
    }

    fun filterMeals(
        meals: List<Meal>,
        recipesById: Map<String, Recipe>,
        includeQuery: String,
        excludeQuery: String,
        favoritesOnly: Boolean,
        ratingsEnabled: Boolean
    ): List<Meal> {
        val includeTokens = parseTokens(includeQuery)
        val excludeTokens = parseTokens(excludeQuery)

        return meals.filter { meal ->
            if (ratingsEnabled && favoritesOnly && !meal.isFavorite) return@filter false

            val matchesAllIncludes = includeTokens.all { token ->
                mealMatchesToken(meal, recipesById, token)
            }
            if (!matchesAllIncludes) return@filter false

            val matchesAnyExclude = excludeTokens.any { token ->
                mealMatchesToken(meal, recipesById, token)
            }
            !matchesAnyExclude
        }
    }

    private fun recipeMatchesToken(
        rec: Recipe,
        recMealNames: Set<String>,
        token: FilterToken
    ): Boolean {
        val q = token.value
        if (q.isEmpty()) return true
        return when (token.sigil) {
            FilterSigil.MEAL -> recMealNames.any { it.contains(q) }
            FilterSigil.CATEGORY -> rec.effectiveCategories.any { it.lowercase().contains(q) }
            FilterSigil.TAG -> rec.tags.any { it.trim().removePrefix("#").lowercase().contains(q) }
            FilterSigil.INGREDIENT -> rec.ingredients.any { it.name.lowercase().contains(q) }
            FilterSigil.EQUIPMENT -> rec.equipment.any { it.name.lowercase().contains(q) }
            FilterSigil.ANY -> {
                rec.title.lowercase().contains(q) ||
                        rec.subtitle.lowercase().contains(q) ||
                        recMealNames.any { it.contains(q) } ||
                        rec.effectiveCategories.any { it.lowercase().contains(q) } ||
                        rec.tags.any { it.trim().removePrefix("#").lowercase().contains(q) } ||
                        rec.ingredients.any { it.name.lowercase().contains(q) } ||
                        rec.equipment.any { it.name.lowercase().contains(q) }
            }
        }
    }

    private fun mealMatchesToken(
        meal: Meal,
        recipesById: Map<String, Recipe>,
        token: FilterToken
    ): Boolean {
        val q = token.value
        if (q.isEmpty()) return true
        val mealTags = meal.tags.map { it.trim().removePrefix("#").lowercase() }
        val slotRecipes = meal.slots.mapNotNull { recipesById[it.recipeId] }

        return when (token.sigil) {
            FilterSigil.MEAL -> meal.name.lowercase().contains(q)
            FilterSigil.CATEGORY -> meal.effectiveCategories.any { it.lowercase().contains(q) }
            FilterSigil.TAG -> mealTags.any { it.contains(q) }
            FilterSigil.INGREDIENT -> slotRecipes.any { r -> r.ingredients.any { it.name.lowercase().contains(q) } }
            FilterSigil.EQUIPMENT -> slotRecipes.any { r -> r.equipment.any { it.name.lowercase().contains(q) } }
            FilterSigil.ANY -> {
                meal.name.lowercase().contains(q) ||
                        meal.subtitle.lowercase().contains(q) ||
                        meal.effectiveCategories.any { it.lowercase().contains(q) } ||
                        mealTags.any { it.contains(q) } ||
                        meal.slots.any { it.inlineTitle.lowercase().contains(q) } ||
                        slotRecipes.any { r -> r.title.lowercase().contains(q) }
            }
        }
    }

    private fun sortRecipes(recipes: List<Recipe>, sortOrder: SmartShelfSortOrder): List<Recipe> {
        return when (sortOrder) {
            SmartShelfSortOrder.TITLE_ASC -> recipes.sortedBy { it.title.lowercase() }
            SmartShelfSortOrder.RATING_DESC -> recipes.sortedWith(
                compareByDescending<Recipe> { it.rating }
                    .thenByDescending { it.isFavorite }
                    .thenBy { it.title.lowercase() }
            )
            SmartShelfSortOrder.TIME_ASC -> recipes.sortedWith(
                compareBy<Recipe> { it.totalMinutes.takeIf { m -> m > 0 } ?: Int.MAX_VALUE }
                    .thenBy { it.title.lowercase() }
            )
            SmartShelfSortOrder.NEWEST_FIRST -> recipes
        }
    }
}