package com.local.recipebook.domain.nutrition

import com.local.recipebook.data.schema.IngredientItem
import com.local.recipebook.data.schema.NutritionEstimate
import kotlin.math.roundToInt

object NutritionEstimator {

    private data class MacroProfile(
        val keywords: List<String>,
        val kcalPer100g: Double,
        val proteinPer100g: Double,
        val carbsPer100g: Double,
        val fatPer100g: Double,
        val gramsPerCup: Double = 150.0,
        val gramsPerPiece: Double = 100.0
    )

    private val PROFILES = listOf(
        // Fats & Oils
        MacroProfile(listOf("olive oil", "vegetable oil", "canola oil", "avocado oil", "coconut oil", "sesame oil", "oil"), 884.0, 0.0, 0.0, 100.0, gramsPerCup = 218.0, gramsPerPiece = 14.0),
        MacroProfile(listOf("butter", "ghee", "margarine"), 717.0, 0.9, 0.1, 81.0, gramsPerCup = 227.0, gramsPerPiece = 113.0),
        MacroProfile(listOf("mayonnaise", "mayo"), 680.0, 1.0, 0.6, 75.0, gramsPerCup = 220.0, gramsPerPiece = 15.0),
        MacroProfile(listOf("lard", "shortening", "bacon fat"), 900.0, 0.0, 0.0, 100.0, gramsPerCup = 205.0, gramsPerPiece = 14.0),

        // Flours, Baking & Sugars
        MacroProfile(listOf("almond flour", "almond meal"), 571.0, 21.0, 21.0, 50.0, gramsPerCup = 96.0, gramsPerPiece = 96.0),
        MacroProfile(listOf("coconut flour"), 400.0, 16.0, 60.0, 13.0, gramsPerCup = 112.0, gramsPerPiece = 112.0),
        MacroProfile(listOf("all-purpose flour", "bread flour", "whole wheat flour", "cake flour", "flour"), 364.0, 10.3, 76.3, 1.0, gramsPerCup = 120.0, gramsPerPiece = 120.0),
        MacroProfile(listOf("cornstarch", "corn starch", "arrowroot", "tapioca starch"), 381.0, 0.3, 91.3, 0.1, gramsPerCup = 128.0, gramsPerPiece = 8.0),
        MacroProfile(listOf("rolled oats", "oats", "oatmeal"), 389.0, 16.9, 66.3, 6.9, gramsPerCup = 90.0, gramsPerPiece = 90.0),
        MacroProfile(listOf("breadcrumbs", "panko"), 395.0, 13.0, 72.0, 5.0, gramsPerCup = 108.0, gramsPerPiece = 60.0),
        MacroProfile(listOf("brown sugar"), 380.0, 0.1, 98.1, 0.0, gramsPerCup = 213.0, gramsPerPiece = 213.0),
        MacroProfile(listOf("powdered sugar", "confectioners sugar", "icing sugar"), 389.0, 0.0, 99.8, 0.0, gramsPerCup = 120.0, gramsPerPiece = 120.0),
        MacroProfile(listOf("granulated sugar", "white sugar", "cane sugar", "sugar"), 387.0, 0.0, 100.0, 0.0, gramsPerCup = 200.0, gramsPerPiece = 200.0),
        MacroProfile(listOf("honey", "agave"), 304.0, 0.3, 82.4, 0.0, gramsPerCup = 340.0, gramsPerPiece = 21.0),
        MacroProfile(listOf("maple syrup", "corn syrup", "molasses"), 260.0, 0.0, 67.0, 0.0, gramsPerCup = 315.0, gramsPerPiece = 20.0),
        MacroProfile(listOf("chocolate chips", "dark chocolate", "semisweet chocolate", "milk chocolate", "chocolate"), 535.0, 5.5, 60.0, 31.0, gramsPerCup = 170.0, gramsPerPiece = 170.0),
        MacroProfile(listOf("cocoa powder", "unsweetened cocoa"), 228.0, 19.6, 57.9, 13.7, gramsPerCup = 86.0, gramsPerPiece = 86.0),

        // Dairy & Eggs
        MacroProfile(listOf("egg yolk"), 322.0, 15.9, 3.6, 26.5, gramsPerCup = 243.0, gramsPerPiece = 17.0),
        MacroProfile(listOf("egg white"), 52.0, 10.9, 0.7, 0.2, gramsPerCup = 243.0, gramsPerPiece = 33.0),
        MacroProfile(listOf("egg", "eggs"), 143.0, 12.6, 0.7, 9.5, gramsPerCup = 243.0, gramsPerPiece = 50.0),
        MacroProfile(listOf("heavy cream", "whipping cream", "double cream"), 340.0, 2.8, 2.8, 36.0, gramsPerCup = 238.0, gramsPerPiece = 238.0),
        MacroProfile(listOf("half and half", "half-and-half"), 130.0, 3.0, 4.3, 11.5, gramsPerCup = 242.0, gramsPerPiece = 242.0),
        MacroProfile(listOf("sour cream", "creme fraiche"), 198.0, 2.4, 4.6, 19.4, gramsPerCup = 230.0, gramsPerPiece = 230.0),
        MacroProfile(listOf("cream cheese", "mascarpone"), 342.0, 6.2, 4.1, 34.2, gramsPerCup = 232.0, gramsPerPiece = 226.0),
        MacroProfile(listOf("greek yogurt", "yogurt"), 97.0, 9.0, 3.6, 5.0, gramsPerCup = 245.0, gramsPerPiece = 245.0),
        MacroProfile(listOf("ricotta"), 174.0, 11.3, 3.0, 13.0, gramsPerCup = 246.0, gramsPerPiece = 246.0),
        MacroProfile(listOf("parmesan", "parmigiano", "pecorino"), 431.0, 38.5, 4.1, 28.6, gramsPerCup = 100.0, gramsPerPiece = 100.0),
        MacroProfile(listOf("cheddar", "mozzarella", "gruyere", "monterey jack", "swiss cheese", "feta", "goat cheese", "cheese"), 365.0, 24.0, 2.2, 29.5, gramsPerCup = 113.0, gramsPerPiece = 28.0),
        MacroProfile(listOf("buttermilk", "whole milk", "skim milk", "2% milk", "milk"), 61.0, 3.2, 4.8, 3.3, gramsPerCup = 244.0, gramsPerPiece = 244.0),
        MacroProfile(listOf("coconut milk"), 230.0, 2.3, 5.5, 23.8, gramsPerCup = 240.0, gramsPerPiece = 400.0),

        // Meat, Poultry & Seafood
        MacroProfile(listOf("chicken breast", "turkey breast"), 165.0, 31.0, 0.0, 3.6, gramsPerCup = 140.0, gramsPerPiece = 175.0),
        MacroProfile(listOf("chicken thigh", "chicken drumstick", "chicken wing", "whole chicken", "chicken"), 209.0, 26.0, 0.0, 10.9, gramsPerCup = 140.0, gramsPerPiece = 130.0),
        MacroProfile(listOf("ground turkey", "turkey"), 189.0, 27.0, 0.0, 8.3, gramsPerCup = 140.0, gramsPerPiece = 454.0),
        MacroProfile(listOf("bacon", "pancetta"), 541.0, 37.0, 1.4, 42.0, gramsPerCup = 130.0, gramsPerPiece = 12.0),
        MacroProfile(listOf("sausage", "chorizo", "bratwurst", "kielbasa"), 301.0, 16.0, 2.0, 25.0, gramsPerCup = 150.0, gramsPerPiece = 85.0),
        MacroProfile(listOf("pork tenderloin", "pork chop", "pork loin", "pork shoulder", "pork"), 242.0, 27.0, 0.0, 14.0, gramsPerCup = 140.0, gramsPerPiece = 170.0),
        MacroProfile(listOf("ham", "prosciutto"), 145.0, 21.0, 1.5, 5.5, gramsPerCup = 140.0, gramsPerPiece = 28.0),
        MacroProfile(listOf("ground beef", "chuck roast", "brisket", "short rib", "ribeye", "sirloin", "flank steak", "steak", "beef"), 250.0, 26.0, 0.0, 15.5, gramsPerCup = 140.0, gramsPerPiece = 225.0),
        MacroProfile(listOf("lamb"), 282.0, 25.0, 0.0, 20.0, gramsPerCup = 140.0, gramsPerPiece = 170.0),
        MacroProfile(listOf("salmon", "trout"), 208.0, 20.4, 0.0, 13.4, gramsPerCup = 150.0, gramsPerPiece = 170.0),
        MacroProfile(listOf("tuna"), 132.0, 28.0, 0.0, 1.3, gramsPerCup = 154.0, gramsPerPiece = 142.0),
        MacroProfile(listOf("shrimp", "prawns"), 99.0, 24.0, 0.2, 0.3, gramsPerCup = 145.0, gramsPerPiece = 15.0),
        MacroProfile(listOf("cod", "halibut", "tilapia", "haddock", "mahi", "snapper", "fish"), 105.0, 22.8, 0.0, 0.9, gramsPerCup = 150.0, gramsPerPiece = 170.0),

        // Grains, Pasta & Legumes
        MacroProfile(listOf("white rice", "jasmine rice", "basmati rice", "arborio rice", "brown rice", "rice"), 365.0, 7.1, 80.0, 0.7, gramsPerCup = 185.0, gramsPerPiece = 185.0),
        MacroProfile(listOf("spaghetti", "penne", "macaroni", "fettuccine", "linguine", "orzo", "noodles", "pasta"), 371.0, 13.0, 75.0, 1.5, gramsPerCup = 105.0, gramsPerPiece = 105.0),
        MacroProfile(listOf("quinoa", "couscous", "farro", "barley"), 368.0, 14.1, 64.2, 6.1, gramsPerCup = 170.0, gramsPerPiece = 170.0),
        MacroProfile(listOf("tortilla", "naan", "pita"), 312.0, 8.2, 55.0, 7.1, gramsPerCup = 60.0, gramsPerPiece = 45.0),
        MacroProfile(listOf("bread", "baguette", "sourdough", "brioche", "bun", "roll"), 265.0, 9.0, 49.0, 3.2, gramsPerCup = 60.0, gramsPerPiece = 35.0),
        MacroProfile(listOf("black beans", "kidney beans", "pinto beans", "cannellini", "white beans", "chickpeas", "garbanzo", "beans", "lentils"), 127.0, 8.7, 22.8, 0.5, gramsPerCup = 175.0, gramsPerPiece = 425.0),
        MacroProfile(listOf("tofu", "tempeh"), 144.0, 17.3, 2.8, 8.7, gramsPerCup = 252.0, gramsPerPiece = 396.0),

        // Nuts, Seeds & Nut Butters
        MacroProfile(listOf("peanut butter", "almond butter", "tahini"), 588.0, 25.0, 20.0, 50.0, gramsPerCup = 258.0, gramsPerPiece = 16.0),
        MacroProfile(listOf("walnuts", "pecans", "almonds", "cashews", "peanuts", "pistachios", "pine nuts", "hazelnuts"), 607.0, 18.0, 18.0, 54.0, gramsPerCup = 120.0, gramsPerPiece = 28.0),
        MacroProfile(listOf("chia seeds", "flaxseed", "sesame seeds", "sunflower seeds", "pumpkin seeds"), 534.0, 19.0, 29.0, 42.0, gramsPerCup = 140.0, gramsPerPiece = 10.0),

        // Produce & Aromatics
        MacroProfile(listOf("avocado"), 160.0, 2.0, 8.5, 14.7, gramsPerCup = 150.0, gramsPerPiece = 150.0),
        MacroProfile(listOf("sweet potato", "russet potato", "yukon gold", "potatoes", "potato"), 77.0, 2.0, 17.5, 0.1, gramsPerCup = 150.0, gramsPerPiece = 170.0),
        MacroProfile(listOf("onion", "shallot", "leek", "scallion", "green onion"), 40.0, 1.1, 9.3, 0.1, gramsPerCup = 160.0, gramsPerPiece = 150.0),
        MacroProfile(listOf("garlic"), 149.0, 6.4, 33.1, 0.5, gramsPerCup = 136.0, gramsPerPiece = 5.0),
        MacroProfile(listOf("tomato paste"), 82.0, 4.3, 18.9, 0.5, gramsPerCup = 262.0, gramsPerPiece = 170.0),
        MacroProfile(listOf("crushed tomatoes", "diced tomatoes", "tomato sauce", "marinara", "tomatoes", "tomato"), 24.0, 1.1, 5.2, 0.2, gramsPerCup = 240.0, gramsPerPiece = 125.0),
        MacroProfile(listOf("bell pepper", "jalapeno", "poblano", "chili pepper", "carrot", "celery", "broccoli", "cauliflower", "zucchini", "squash", "mushroom", "spinach", "kale", "cabbage", "asparagus", "green beans", "peas", "corn"), 34.0, 2.0, 6.8, 0.3, gramsPerCup = 120.0, gramsPerPiece = 110.0),
        MacroProfile(listOf("banana"), 89.0, 1.1, 22.8, 0.3, gramsPerCup = 150.0, gramsPerPiece = 118.0),
        MacroProfile(listOf("apple", "pear", "peach", "mango", "pineapple"), 55.0, 0.4, 14.2, 0.2, gramsPerCup = 135.0, gramsPerPiece = 180.0),
        MacroProfile(listOf("blueberries", "strawberries", "raspberries", "blackberries", "berries"), 48.0, 0.8, 11.5, 0.3, gramsPerCup = 148.0, gramsPerPiece = 148.0),
        MacroProfile(listOf("lemon juice", "lime juice", "lemon", "lime", "orange"), 29.0, 0.4, 9.3, 0.2, gramsPerCup = 244.0, gramsPerPiece = 65.0),

        // Pantry Liquids, Condiments & Seasonings
        MacroProfile(listOf("soy sauce", "tamari", "worcestershire", "fish sauce"), 53.0, 8.1, 4.9, 0.6, gramsPerCup = 255.0, gramsPerPiece = 15.0),
        MacroProfile(listOf("vinegar", "balsamic", "apple cider vinegar", "rice vinegar"), 21.0, 0.0, 0.9, 0.0, gramsPerCup = 240.0, gramsPerPiece = 15.0),
        MacroProfile(listOf("chicken broth", "beef broth", "vegetable broth", "chicken stock", "beef stock", "stock", "broth"), 15.0, 1.5, 1.1, 0.5, gramsPerCup = 240.0, gramsPerPiece = 240.0),
        MacroProfile(listOf("wine", "beer", "bourbon", "rum", "brandy"), 85.0, 0.1, 2.6, 0.0, gramsPerCup = 236.0, gramsPerPiece = 236.0),
        MacroProfile(listOf("water", "ice"), 0.0, 0.0, 0.0, 0.0, gramsPerCup = 237.0, gramsPerPiece = 237.0),
        MacroProfile(listOf("salt", "baking powder", "baking soda", "yeast", "black pepper", "cinnamon", "paprika", "cumin", "oregano", "basil", "thyme", "rosemary", "parsley", "cilantro", "ginger", "turmeric", "chili powder", "cayenne", "nutmeg", "vanilla"), 25.0, 1.0, 5.0, 0.4, gramsPerCup = 100.0, gramsPerPiece = 3.0)
    )

    fun estimate(
        ingredients: List<IngredientItem>,
        servings: Int
    ): NutritionEstimate? {
        if (ingredients.isEmpty()) return null
        val safeServings = servings.coerceAtLeast(1)

        var totalCalories = 0.0
        var totalProtein = 0.0
        var totalCarbs = 0.0
        var totalFat = 0.0
        var matchedAny = false

        for (ing in ingredients) {
            val cleanName = ing.name.trim().lowercase()
            if (cleanName.isEmpty()) continue

            val profile = PROFILES.firstOrNull { p ->
                p.keywords.any { kw -> cleanName.contains(kw) }
            } ?: continue

            matchedAny = true
            val qty = if (ing.qty > 0.0) ing.qty else 1.0
            val grams = convertToGrams(qty, ing.unit, profile)
            val factor = grams / 100.0

            totalCalories += profile.kcalPer100g * factor
            totalProtein += profile.proteinPer100g * factor
            totalCarbs += profile.carbsPer100g * factor
            totalFat += profile.fatPer100g * factor
        }

        if (!matchedAny) return null

        val calPerServing = (totalCalories / safeServings).roundToInt()
        val proPerServing = (totalProtein / safeServings).roundToInt()
        val carbPerServing = (totalCarbs / safeServings).roundToInt()
        val fatPerServing = (totalFat / safeServings).roundToInt()

        if (calPerServing <= 0 && proPerServing <= 0 && carbPerServing <= 0 && fatPerServing <= 0) {
            return null
        }

        return NutritionEstimate(
            caloriesPerServing = calPerServing,
            proteinGrams = proPerServing,
            carbsGrams = carbPerServing,
            fatGrams = fatPerServing
        )
    }

    private fun convertToGrams(qty: Double, rawUnit: String, profile: MacroProfile): Double {
        val u = rawUnit.trim().lowercase().trimEnd('.', ',')
        return when (u) {
            "g", "gram", "grams" -> qty
            "kg", "kilogram", "kilograms" -> qty * 1000.0
            "oz", "ounce", "ounces" -> qty * 28.3495
            "lb", "lbs", "pound", "pounds" -> qty * 453.592
            "cup", "cups", "c" -> qty * profile.gramsPerCup
            "tbsp", "tbs", "tablespoon", "tablespoons" -> qty * (profile.gramsPerCup / 16.0)
            "tsp", "teaspoon", "teaspoons" -> qty * (profile.gramsPerCup / 48.0)
            "ml", "milliliter", "milliliters" -> qty * (profile.gramsPerCup / 236.588)
            "l", "liter", "liters" -> qty * (profile.gramsPerCup * 4.22675)
            "fl oz", "floz" -> qty * (profile.gramsPerCup / 8.0)
            "pinch", "dash" -> 0.5 * qty
            "can", "cans" -> qty * 400.0
            "stick", "sticks" -> qty * 113.0
            else -> qty * profile.gramsPerPiece
        }
    }
}