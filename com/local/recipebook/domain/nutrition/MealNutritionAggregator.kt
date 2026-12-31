package com.local.recipebook.domain.nutrition

import com.local.recipebook.data.schema.Meal
import com.local.recipebook.data.schema.NutritionGroup
import com.local.recipebook.data.schema.Recipe

object MealNutritionAggregator {

    fun aggregateMeal(
        meal: Meal,
        recipesById: Map<String, Recipe>
    ): NutritionGroup {
        var total = NutritionGroup()
        meal.slots.forEach { slot ->
            val recipe = recipesById[slot.recipeId]
            val nutrition = recipe?.nutrition
            if (nutrition == null) {
                total = total.copy(missingRecipeCount = total.missingRecipeCount + 1)
            } else {
                val multiplier = if (slot.servingsOverride != null && recipe.baseServings > 0) {
                    slot.servingsOverride.toDouble() / recipe.baseServings.toDouble()
                } else {
                    1.0
                }
                total += NutritionGroup(
                    calories = (nutrition.caloriesPerServing * multiplier).toInt(),
                    proteinGrams = (nutrition.proteinGrams * multiplier).toInt(),
                    carbsGrams = (nutrition.carbsGrams * multiplier).toInt(),
                    fatGrams = (nutrition.fatGrams * multiplier).toInt()
                )
            }
        }
        return total
    }

    fun aggregateRecipes(recipes: List<Recipe>): NutritionGroup {
        var total = NutritionGroup()
        recipes.forEach { recipe ->
            val n = recipe.nutrition
            if (n == null) {
                total = total.copy(missingRecipeCount = total.missingRecipeCount + 1)
            } else {
                total += NutritionGroup(
                    calories = n.caloriesPerServing,
                    proteinGrams = n.proteinGrams,
                    carbsGrams = n.carbsGrams,
                    fatGrams = n.fatGrams
                )
            }
        }
        return total
    }
}