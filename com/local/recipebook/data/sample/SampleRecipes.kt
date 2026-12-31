package com.local.recipebook.data.sample

import com.local.recipebook.data.schema.*

object SampleRecipes {
    val campfireSkilletChili = Recipe(
        id = "rec_001",
        bookTitle = "Camp & Dutch Oven",
        title = "Smoky Campfire Dutch Oven Chili",
        subtitle = "Rich seared beef & fire-roasted tomato chili built for cast iron.",
        baseServings = 6,
        prepMinutes = 15,
        cookMinutes = 45,
        difficulty = "Easy",
        tags = listOf("Dutch Oven", "One-Pot", "High-Protein", "Campfire"),
        ingredients = listOf(
            IngredientItem("ing_1", 2.0, "tbsp", "Olive oil", "divided"),
            IngredientItem("ing_2", 2.0, "lb", "Chuck roast", "cut into 1/2-inch cubes"),
            IngredientItem("ing_3", 1.0, "large", "Yellow onion", "diced"),
            IngredientItem("ing_4", 4.0, "cloves", "Garlic", "minced"),
            IngredientItem("ing_5", 2.0, "tbsp", "Chili powder"),
            IngredientItem("ing_6", 1.0, "tsp", "Smoked paprika"),
            IngredientItem("ing_7", 28.0, "oz", "Crushed fire-roasted tomatoes"),
            IngredientItem("ing_8", 15.0, "oz", "Black beans", "drained and rinsed")
        ),
        equipment = listOf(
            EquipmentItem("eq_1", "12\" Cast Iron Dutch Oven", "With flanged lid"),
            EquipmentItem("eq_2", "Charcoal Briquettes", "24 total (16 top / 8 bottom)"),
            EquipmentItem("eq_3", "Long-Handled Wooden Spoon")
        ),
        steps = listOf(
            ProcedureStep(
                stepNumber = 1,
                title = "Prep Coals & Preheat Cast Iron",
                summary = "Heat 8 coals underneath Dutch oven for 5 min",
                instruction = "Light 24 charcoal briquettes in a chimney starter. Place 8 hot coals beneath the 12-inch Dutch oven and let the cast iron preheat until shimmering.",
                        timer = StepTimer("t_1", "Preheat Cast Iron", 300, "Coal Bed"),
            lookAheadBadge = "Sear Next"
        ),
        ProcedureStep(
            stepNumber = 2,
            title = "Sear Chuck Roast",
            summary = "Brown cubed beef in oil — 6 min",
            instruction = "Add olive oil to the hot Dutch oven. Working in a single layer, sear the cubed chuck roast until deeply browned on all sides.",
            ingredientIds = listOf("ing_1", "ing_2"),
            timer = StepTimer("t_2", "Sear Beef", 360, "High Bottom Heat")
        ),
        ProcedureStep(
            stepNumber = 3,
            title = "Bloom Aromatics & Spices",
            summary = "Soften onion & toast spices — 4 min",
            instruction = "Stir in diced yellow onion, minced garlic, chili powder, and smoked paprika. Cook until fragrant and onions turn translucent.",
            ingredientIds = listOf("ing_3", "ing_4", "ing_5", "ing_6"),
            timer = StepTimer("t_3", "Bloom Spices", 240, "Sauté"),
            lookAheadBadge = "30m Simmer"
        ),
        ProcedureStep(
            stepNumber = 4,
            title = "Covered Simmer",
            summary = "Add tomatoes & beans, cover with 16 top coals — 30 min",
            instruction = "Pour in crushed tomatoes and black beans. Place the lid on the Dutch oven and arrange 16 hot coals evenly across the lid. Simmer until beef is tender.",
            ingredientIds = listOf("ing_7", "ing_8"),
            timer = StepTimer("t_4", "Covered Simmer", 1800, "16 Top / 8 Bottom Coals"),
            deviceIntent = DeviceIntent("oven", "set_bake", "Dutch Oven / 350°F Equivalent")
        )
    ),
    outdoorMeta = OutdoorMeta(
    vessel = "12\" Cast Iron Dutch Oven",
    fuel = "Charcoal Briquettes",
    coalSplit = "16 Top / 8 Bottom",
    targetTempF = 350
    ),
    nutrition = NutritionEstimate(
    caloriesPerServing = 460,
    proteinGrams = 38,
    carbsGrams = 24,
    fatGrams = 22
    ),
    notes = listOf(
    RecipeNote(
    id = "note_1",
    type = "tip",
    date = "2026-11-18",
    text = "Rotate lid 90 degrees halfway through the simmer to prevent hot spots.",
    stepRef = 4
    )
    )
    )
    val garlicHerbPanSalmon = Recipe(
        id = "rec_002",
        bookTitle = "Weeknight Skillet",
        title = "Crispy Garlic-Herb Pan Salmon",
        subtitle = "15-minute crisp-skin salmon finished in browned butter and lemon.",
        baseServings = 2,
        prepMinutes = 5,
        cookMinutes = 10,
        difficulty = "Easy",
        tags = listOf("Weeknight", "Stovetop", "High-Protein", "15-Min"),
        ingredients = listOf(
            IngredientItem("s_1", 2.0, "fillets", "Salmon", "skin-on, patted dry"),
            IngredientItem("s_2", 1.0, "tbsp", "Olive oil"),
            IngredientItem("s_3", 2.0, "tbsp", "Unsalted butter"),
            IngredientItem("s_4", 3.0, "cloves", "Garlic", "smashed"),
            IngredientItem("s_5", 1.0, "tbsp", "Fresh thyme leaves"),
            IngredientItem("s_6", 0.5, "whole", "Lemon", "juiced")
        ),
        equipment = listOf(
            EquipmentItem("seq_1", "Standard Stovetop", "Medium-high heat", pairableRole = "cooktop", isDefaultAssumed = true),
            EquipmentItem("seq_2", "10\" Stainless or Cast-Iron Skillet"),
            EquipmentItem("seq_3", "Fish Spatula")
        ),
        steps = listOf(
            ProcedureStep(
                stepNumber = 1,
                title = "Heat Skillet & Season",
                summary = "Warm oil in skillet over medium-high heat — 2 min",
                instruction = "Set your skillet over medium-high heat with olive oil until shimmering. Season salmon fillets generously with salt and pepper.",
                ingredientIds = listOf("s_1", "s_2"),
                timer = StepTimer("st_1", "Preheat Skillet", 120, "Medium-High Stovetop"),
                lookAheadBadge = "Skin-Side Down"
            ),
            ProcedureStep(
                stepNumber = 2,
                title = "Crisp the Skin",
                summary = "Sear skin-side down undisturbed — 5 min",
                instruction = "Lay salmon fillets skin-side down, pressing gently for 10 seconds so the skin stays flat. Cook undisturbed until skin is golden and crisp.",
                ingredientIds = listOf("s_1"),
                timer = StepTimer("st_2", "Crisp Skin", 300, "Medium-High Stovetop"),
                deviceIntent = DeviceIntent("cooktop", "set_heat", "Burner • Medium-High (7/10)")
            ),
            ProcedureStep(
                stepNumber = 3,
                title = "Butter Baste & Finish",
                summary = "Flip, add butter, garlic & thyme, baste — 3 min",
                instruction = "Flip fillets, add butter, smashed garlic, and thyme. Tilt pan and spoon foaming butter over the salmon until internal temp hits 125°F–130°F, then finish with lemon juice.",
                ingredientIds = listOf("s_3", "s_4", "s_5", "s_6"),
                timer = StepTimer("st_3", "Butter Baste", 180, "Low-Medium Heat")
            )
        ),
        nutrition = NutritionEstimate(
            caloriesPerServing = 510,
            proteinGrams = 42,
            carbsGrams = 3,
            fatGrams = 36
        )
    )

    val all = listOf(campfireSkilletChili, garlicHerbPanSalmon)
}
