package com.local.recipebook.domain.grocery

import kotlinx.serialization.Serializable

@Serializable
enum class GroceryAisle(
    val displayName: String,
    val sortOrder: Int
) {
    PRODUCE("Produce", 1),
    BAKERY("Bakery & Bread", 2),
    MEAT_SEAFOOD("Meat & Seafood", 3),
    DELI("Deli & Prepared", 4),
    DAIRY_EGGS("Dairy & Eggs", 5),
    PANTRY_DRY("Pantry & Dry Goods", 6),
    CANNED_JARRED("Canned & Jarred", 7),
    CONDIMENTS_OILS("Condiments, Oils & Sauces", 8),
    SPICES_BAKING("Spices & Baking", 9),
    FROZEN("Frozen", 10),
    BEVERAGES("Beverages", 11),
    OTHER("Other", 99)
}

object GroceryAisleClassifier {

    private val aisleKeywords: List<Pair<GroceryAisle, List<String>>> = listOf(
        GroceryAisle.PRODUCE to listOf(
            "onion", "garlic", "shallot", "scallion", "green onion", "leek",
            "tomato", "potato", "sweet potato", "carrot", "celery", "pepper", "jalapeno",
            "bell pepper", "mushroom", "broccoli", "cauliflower", "spinach", "kale",
            "lettuce", "arugula", "cabbage", "cucumber", "zucchini", "squash", "eggplant",
            "corn", "avocado", "lemon", "lime", "orange", "apple", "banana", "berry",
            "strawberry", "blueberry", "raspberry", "cilantro", "parsley", "basil",
            "thyme", "rosemary", "dill", "mint", "ginger", "scallions", "chive", "herb",
            "asparagus", "green bean", "snap pea", "radish", "beet", "fresh"
        ),
        GroceryAisle.MEAT_SEAFOOD to listOf(
            "chicken", "beef", "steak", "ground beef", "pork", "bacon", "sausage",
            "ham", "turkey", "lamb", "veal", "duck", "salami", "prosciutto", "brisket",
            "ribs", "salmon", "cod", "tilapia", "tuna", "shrimp", "prawn", "crab",
            "lobster", "scallop", "clam", "mussel", "oyster", "fish", "anchovy"
        ),
        GroceryAisle.DAIRY_EGGS to listOf(
            "milk", "cream", "heavy cream", "half and half", "butter", "cheese",
            "cheddar", "mozzarella", "parmesan", "feta", "ricotta", "cream cheese",
            "goat cheese", "gruyere", "swiss", "yogurt", "sour cream", "buttermilk",
            "egg", "eggs", "ghee"
        ),
        GroceryAisle.BAKERY to listOf(
            "bread", "bun", "roll", "bagel", "baguette", "sourdough", "ciabatta",
            "tortilla", "pita", "naan", "english muffin", "croissant", "brioche",
            "breadcrumb", "panko", "crouton"
        ),
        GroceryAisle.DELI to listOf(
            "hummus", "guacamole", "salsa", "tofu", "tempeh", "rotisserie", "deli"
        ),
        GroceryAisle.FROZEN to listOf(
            "frozen", "ice cream", "sorbet", "puff pastry", "phyllo", "edamame", "peas"
        ),
        GroceryAisle.CANNED_JARRED to listOf(
            "canned", "can ", "diced tomato", "crushed tomato", "tomato paste",
            "tomato sauce", "marinara", "broth", "stock", "bouillon", "beans",
            "black bean", "kidney bean", "chickpea", "lentil", "olive", "caper",
            "pickle", "artichoke", "coconut milk", "roasted red pepper", "jar"
        ),
        GroceryAisle.CONDIMENTS_OILS to listOf(
            "olive oil", "vegetable oil", "canola oil", "sesame oil", "avocado oil",
            "oil", "vinegar", "balsamic", "soy sauce", "tamari", "worcestershire",
            "fish sauce", "hot sauce", "sriracha", "ketchup", "mustard", "dijon",
            "mayo", "mayonnaise", "bbq", "honey", "maple syrup", "miso", "tahini",
            "pesto", "teriyaki", "dressing", "jam", "jelly", "peanut butter"
        ),
        GroceryAisle.SPICES_BAKING to listOf(
            "salt", "pepper", "black pepper", "paprika", "cumin", "chili powder",
            "cayenne", "oregano", "cinnamon", "nutmeg", "clove", "turmeric", "curry",
            "coriander", "cardamom", "garlic powder", "onion powder", "red pepper flake",
            "bay leaf", "seasoning", "flour", "sugar", "brown sugar", "powdered sugar",
            "baking powder", "baking soda", "yeast", "cornstarch", "vanilla", "cocoa",
            "chocolate chip", "molasses", "extract"
        ),
        GroceryAisle.PANTRY_DRY to listOf(
            "pasta", "spaghetti", "penne", "noodle", "ramen", "rice", "quinoa",
            "farro", "barley", "couscous", "oat", "cereal", "cracker", "chip",
            "almond", "walnut", "pecan", "cashew", "peanut", "pine nut", "sesame",
            "raisin", "cranberry", "dried"
        ),
        GroceryAisle.BEVERAGES to listOf(
            "water", "sparkling", "coffee", "tea", "juice", "wine", "beer",
            "soda", "broth", "seltzer", "lemonade", "cider"
        )
    )

    fun classify(ingredientName: String, explicitCategory: String = ""): GroceryAisle {
        val cat = explicitCategory.trim().lowercase()
        if (cat.isNotEmpty()) {
            GroceryAisle.entries.firstOrNull {
                it.displayName.lowercase() == cat || it.name.lowercase() == cat
            }?.let { return it }
        }

        val lower = ingredientName.trim().lowercase()
        if (lower.isEmpty()) return GroceryAisle.OTHER

        // Check explicit "frozen" first so "frozen spinach" lands in Frozen, not Produce
        if (lower.contains("frozen")) return GroceryAisle.FROZEN
        if (lower.contains("canned") || lower.contains("jarred")) return GroceryAisle.CANNED_JARRED
        if (lower.contains("powder") || lower.contains("dried")) return GroceryAisle.SPICES_BAKING

        for ((aisle, keywords) in aisleKeywords) {
            if (keywords.any { kw -> lower.contains(kw) }) {
                return aisle
            }
        }
        return GroceryAisle.OTHER
    }

    fun <T> sortByAisle(items: List<T>, aisleOf: (T) -> GroceryAisle): List<T> {
        return items.sortedBy { aisleOf(it).sortOrder }
    }
}