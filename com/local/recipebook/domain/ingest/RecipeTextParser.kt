/*
 * ARCH CONTRACT — RecipeTextParser
 * Role: Local heuristic parser converting raw pasted/shared recipe text into a structured Recipe model.
 * Owns: Section detection, step/ingredient heuristics, timer extraction, and default equipment inference.
 * Does NOT own: Network fetching, OCR, or persistence.
 * Depends on: domain.ingest.IngredientLineParser, domain.nutrition.NutritionEstimator, data.schema.*
 * Invariant: Local-first with zero network dependency; reuses IngredientLineParser for all ingredient lines.
 */
package com.local.recipebook.domain.ingest

import com.local.recipebook.data.schema.EquipmentItem
import com.local.recipebook.data.schema.ProcedureStep
import com.local.recipebook.data.schema.Recipe
import com.local.recipebook.data.schema.StepTimer
import com.local.recipebook.domain.nutrition.NutritionEstimator

object RecipeTextParser {
    private val ingredientHeaders = setOf("ingredients", "what you need", "you will need", "for the")
    private val stepHeaders = setOf("instructions", "directions", "method", "steps", "preparation", "procedure")

    private val cookingVerbs = setOf(
        "preheat", "heat", "melt", "add", "stir", "whisk", "mix", "combine", "fold",
        "bake", "roast", "grill", "sear", "saute", "sauté", "simmer", "boil", "cook",
        "pour", "spread", "place", "transfer", "remove", "let", "cool", "serve",
        "season", "chop", "dice", "slice", "mince", "drain", "rinse", "cover", "bring"
    )

    private val unitTokens = setOf(
        "cup", "cups", "tbsp", "tablespoon", "tablespoons", "tsp", "teaspoon", "teaspoons",
        "oz", "ounce", "ounces", "lb", "lbs", "pound", "pounds", "g", "gram", "grams",
        "kg", "ml", "l", "clove", "cloves", "can", "cans", "pinch", "dash", "slice", "slices",
        "piece", "pieces", "fillet", "fillets", "sprig", "sprigs", "bunch", "head", "stalk", "stalks"
    )

    fun parseRawText(rawText: String, defaultBook: String = "Imported Recipes"): Recipe {
        val lines = rawText.lines().map { it.trim() }.filter { it.isNotEmpty() }
        if (lines.isEmpty()) return emptyDraft(defaultBook)

        val titleIndex = lines.indexOfFirst { line ->
            val lower = line.lowercase().trimEnd(':')
            lower !in ingredientHeaders && lower !in stepHeaders && !lower.matches(Regex("^\\d+$")) && line.length >= 3
        }.coerceAtLeast(0)

        val title = lines[titleIndex].take(80)
        var servings = 4
        val ingredientLines = mutableListOf<String>()
        val stepLines = mutableListOf<String>()
        var explicitSection: String? = null

        for ((idx, line) in lines.withIndex()) {
            if (idx == titleIndex) continue
            val lower = line.lowercase().trimEnd(':')

            val servingsMatch = Regex("(?:serves|servings|yield)[:\\s]+(\\d+)").find(lower)
            if (servingsMatch != null) {
                servings = servingsMatch.groupValues[1].toIntOrNull()?.coerceAtLeast(1) ?: servings
                continue
            }

            if (ingredientHeaders.any { lower == it || lower.startsWith("$it ") }) {
                explicitSection = "ingredients"
                continue
            }
            if (stepHeaders.any { lower == it || lower.startsWith("$it ") }) {
                explicitSection = "steps"
                continue
            }

            when (explicitSection) {
                "ingredients" -> {
                    if (isStrongStepLine(line) && !isStrongIngredientLine(line)) {
                        explicitSection = "steps"
                        stepLines.add(line)
                    } else {
                        ingredientLines.add(line)
                    }
                }
                "steps" -> {
                    if (isStrongIngredientLine(line) && !isStrongStepLine(line)) {
                        ingredientLines.add(line)
                    } else {
                        stepLines.add(line)
                    }
                }
                else -> {
                    if (isStrongIngredientLine(line)) {
                        ingredientLines.add(line)
                    } else if (isStrongStepLine(line)) {
                        stepLines.add(line)
                    } else if (line.length <= 45) {
                        ingredientLines.add(line)
                    } else {
                        stepLines.add(line)
                    }
                }
            }
        }

        val parsedIngredients = ingredientLines.mapIndexed { idx, l ->
            IngredientLineParser.parse(l, idx + 1)
        }

        val parsedSteps = stepLines.mapIndexed { idx, rawStep ->
            val cleanText = rawStep.replace(Regex("^(?:step\\s*)?\\d+[.):]\\s*", RegexOption.IGNORE_CASE), "").trim()
            val timer = extractTimer(cleanText, idx + 1)
            val matchedIngIds = parsedIngredients.filter { ing ->
                val keyword = ing.name.lowercase().split(" ").lastOrNull().orEmpty()
                keyword.length >= 3 && cleanText.lowercase().contains(keyword)
            }.map { it.id }

            val headline = cleanText.split(Regex("[.,;]")).firstOrNull()?.take(36)?.trim()
                ?.takeIf { it.length in 4..36 } ?: "Step ${idx + 1}"

            ProcedureStep(
                stepNumber = idx + 1,
                title = headline,
                summary = cleanText.take(55).let { if (cleanText.length > 55) "$it..." else it },
                instruction = cleanText,
                ingredientIds = matchedIngIds,
                timer = timer
            )
        }.ifEmpty {
            listOf(ProcedureStep(stepNumber = 1, title = "Step 1", summary = "", instruction = ""))
        }

        val inferredEquipment = inferDefaultEquipment(title, parsedSteps)

        return Recipe(
            id = "rec_${System.currentTimeMillis()}",
            bookTitle = defaultBook,
            title = title,
            subtitle = "Imported • ${parsedIngredients.size} ingredients • ${parsedSteps.size} steps",
            baseServings = servings,
            prepMinutes = 10,
            cookMinutes = 20,
            difficulty = "Medium",
            tags = listOf("imported"),
            ingredients = parsedIngredients,
            equipment = listOf(inferredEquipment),
            steps = parsedSteps,
            nutrition = NutritionEstimator.estimate(parsedIngredients, servings)
        )
    }

    private fun inferDefaultEquipment(title: String, steps: List<ProcedureStep>): EquipmentItem {
        val combined = buildString {
            append(title).append(' ')
            steps.forEach { append(it.title).append(' ').append(it.instruction).append(' ') }
        }.lowercase()

        val tempMatch = Regex("\\b(\\d{3})\\s*°?\\s*([fc])\\b", RegexOption.IGNORE_CASE).find(combined)
        val detectedTemp = tempMatch?.let { "${it.groupValues[1]}°${it.groupValues[2].uppercase()}" }

        val hasOvenCue = Regex(
            "\\b(oven|bake|baking|baked|baking sheet|cookie sheet|cookie|cookies|roast|broil|preheat|parchment|muffin tin|cake pan|sheet pan|casserole)\\b"
        ).containsMatchIn(combined)

        return when {
            "air fryer" in combined || "airfryer" in combined -> EquipmentItem(
                id = "eq_imp_1",
                name = "Air Fryer",
                specNote = detectedTemp ?: "350°F",
                pairableRole = "airfryer",
                isDefaultAssumed = true
            )
            "instant pot" in combined || "pressure cooker" in combined -> EquipmentItem(
                id = "eq_imp_1",
                name = "Pressure Cooker / Instant Pot",
                specNote = "High pressure",
                pairableRole = "pressure",
                isDefaultAssumed = true
            )
            "slow cooker" in combined || "crock pot" in combined || "crockpot" in combined -> EquipmentItem(
                id = "eq_imp_1",
                name = "Slow Cooker",
                specNote = "Low",
                pairableRole = "slowcooker",
                isDefaultAssumed = true
            )
            "dutch oven" in combined -> {
                val isRoast = hasOvenCue && "braise" !in combined && "stew" !in combined
                EquipmentItem(
                    id = "eq_imp_1",
                    name = if (isRoast) "Dutch Oven (Roast / Uncovered)" else "Dutch Oven (Braise / Covered)",
                    specNote = detectedTemp ?: if (isRoast) "350°F" else "325°F",
                    pairableRole = if (isRoast) "dutch_oven_roast" else "dutch_oven_braise",
                    isDefaultAssumed = true
                )
            }
            hasOvenCue || detectedTemp != null -> EquipmentItem(
                id = "eq_imp_1",
                name = "Oven",
                specNote = detectedTemp ?: "350°F",
                pairableRole = "oven",
                isDefaultAssumed = true
            )
            else -> EquipmentItem(
                id = "eq_imp_1",
                name = "Standard Stovetop",
                specNote = "Medium heat",
                pairableRole = "cooktop",
                isDefaultAssumed = true
            )
        }
    }

    private fun isStrongIngredientLine(line: String): Boolean {
        val clean = line.removePrefix("-").removePrefix("•").removePrefix("*").trim()
        val tokens = clean.lowercase().split(Regex("\\s+"))
        if (tokens.isEmpty()) return false
        val startsWithQty = tokens[0].matches(Regex("^(?:\\d+(?:[./]\\d+)?|[¼½¾⅓⅔⅛⅜⅝⅞])$"))
        val hasUnit = tokens.drop(1).take(2).any { it.trimEnd('.', ',') in unitTokens }
        if (startsWithQty && (hasUnit || clean.length <= 55)) return true
        if (clean.lowercase().endsWith("to taste")) return true
        return false
    }

    private fun isStrongStepLine(line: String): Boolean {
        val clean = line.trim()
        if (clean.matches(Regex("^(?:step\\s*)?\\d+[.):]\\s+.*", RegexOption.IGNORE_CASE))) return true
        val firstWord = clean.split(Regex("\\s+")).firstOrNull()?.lowercase()?.trimEnd(',', ':').orEmpty()
        if (firstWord in cookingVerbs && clean.length > 25) return true
        return clean.length > 75 && clean.count { it == '.' } >= 1
    }

    private fun extractTimer(text: String, stepNum: Int): StepTimer? {
        val match = Regex("(\\d+)\\s*(?:-\\s*\\d+\\s*)?(minute|minutes|min|mins|hour|hours|hr|hrs)\\b", RegexOption.IGNORE_CASE)
            .find(text) ?: return null
        val amount = match.groupValues[1].toIntOrNull() ?: return null
        val unit = match.groupValues[2].lowercase()
        val seconds = if (unit.startsWith("h")) amount * 3600 else amount * 60
        return StepTimer("t_imp_$stepNum", "Step $stepNum Timer", seconds, "Timer")
    }

    private fun emptyDraft(defaultBook: String) = Recipe(
        id = "rec_${System.currentTimeMillis()}",
        bookTitle = defaultBook,
        title = "",
        subtitle = "",
        baseServings = 4,
        prepMinutes = 10,
        cookMinutes = 20,
        difficulty = "Easy",
        tags = listOf("homemade"),
        ingredients = emptyList(),
        equipment = emptyList(),
        steps = listOf(ProcedureStep(1, "Step 1", "", ""))
    )
}
