/*
 * FILE MAP
 * - TourFixtures: deterministic, tour-only recipes & meals nested inside tempStore
 * - All IDs use the reserved "tour_fixture_" prefix so they never collide with real user data
 * - Guarantees rules like "#quick" and "$chicken" always match real cards on empty or full libraries
 */
package com.local.recipebook.core.tour

import com.local.recipebook.data.schema.EquipmentItem
import com.local.recipebook.data.schema.IngredientItem
import com.local.recipebook.data.schema.Meal
import com.local.recipebook.data.schema.ProcedureStep
import com.local.recipebook.data.schema.Recipe
import com.local.recipebook.data.schema.StepTimer

object TourFixtures {
    const val ID_PREFIX = "tour_fixture_"

    val lemonHerbSkilletChicken = Recipe(
        id = "${ID_PREFIX}skillet_chicken",
        bookTitle = "Weeknight Staples",
        title = "Lemon Herb Skillet Chicken",
        subtitle = "Crisp, bright 20-minute chicken thighs in one pan.",
        baseServings = 4,
        prepMinutes = 8,
        cookMinutes = 12,
        difficulty = "Easy",
        tags = listOf("quick", "weeknight", "dinner", "one-pan"),
        ingredients = listOf(
            IngredientItem("tf_ing_1", 1.5, "lb", "chicken thighs", "boneless, skinless", "Meat"),
            IngredientItem("tf_ing_2", 2.0, "tbsp", "olive oil", "", "Pantry"),
            IngredientItem("tf_ing_3", 1.0, "whole", "lemon", "zested & juiced", "Produce"),
            IngredientItem("tf_ing_4", 3.0, "cloves", "garlic", "minced", "Produce"),
            IngredientItem("tf_ing_5", 1.0, "tsp", "dried oregano", "", "Spices")
        ),
        equipment = listOf(
            EquipmentItem("tf_eq_1", "Cast iron skillet", "12-inch", pairableRole = "cooktop")
        ),
        steps = listOf(
            ProcedureStep(
                stepNumber = 1,
                title = "Season & Sear",
                summary = "Sear seasoned chicken thighs until golden.",
                instruction = "Pat chicken dry, rub with olive oil, oregano, salt, and pepper. Sear in a hot skillet 5–6 minutes per side.",
                timer = StepTimer("tf_t_1", "Sear side 1", 330, "countdown"),
                prepMinutes = 8,
                cookMinutes = 12
            ),
            ProcedureStep(
                stepNumber = 2,
                title = "Finish with Lemon Garlic",
                summary = "Swirl in garlic and fresh lemon juice.",
                instruction = "Toss minced garlic into the pan for 30 seconds, then deglaze with lemon juice and zest.",
                prepMinutes = 0,
                cookMinutes = 2
            )
        ),
        isFavorite = true,
        rating = 5
    )

    val garlicGingerChickenStirFry = Recipe(
        id = "${ID_PREFIX}chicken_stir_fry",
        bookTitle = "Weeknight Staples",
        title = "Garlic Ginger Chicken Stir-Fry",
        subtitle = "Fast wok-style chicken with crisp snap peas.",
        baseServings = 3,
        prepMinutes = 10,
        cookMinutes = 8,
        difficulty = "Easy",
        tags = listOf("quick", "weeknight", "dinner"),
        ingredients = listOf(
            IngredientItem("tf_ing_6", 1.0, "lb", "chicken breast", "thinly sliced", "Meat"),
            IngredientItem("tf_ing_7", 2.0, "cups", "sugar snap peas", "trimmed", "Produce"),
            IngredientItem("tf_ing_8", 2.0, "tbsp", "soy sauce", "", "Pantry")
        ),
        equipment = listOf(
            EquipmentItem("tf_eq_2", "Wok or large skillet", "", pairableRole = "cooktop")
        ),
        steps = listOf(
            ProcedureStep(
                stepNumber = 1,
                title = "High-Heat Toss",
                summary = "Stir-fry chicken and snap peas over high heat.",
                instruction = "Cook sliced chicken 4 minutes, add snap peas and soy sauce, and toss until glossy.",
                prepMinutes = 10,
                cookMinutes = 8
            )
        ),
        rating = 4
    )

    val allFixtureRecipes: List<Recipe> = listOf(
        lemonHerbSkilletChicken,
        garlicGingerChickenStirFry
    )

    val allFixtureMeals: List<Meal> = emptyList()

    /** Nests tutorial fixtures alongside the user's cloned recipes without duplicates. */
    fun mergeWithUserLibrary(userRecipes: List<Recipe>): List<Recipe> {
        val existingIds = userRecipes.map { it.id }.toSet()
        return userRecipes + allFixtureRecipes.filterNot { it.id in existingIds }
    }
}
