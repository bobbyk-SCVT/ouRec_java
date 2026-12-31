package com.local.recipebook.core.intake

import com.local.recipebook.domain.grocery.GroceryAisleClassifier
import com.local.recipebook.domain.ingest.WebRecipeImporter
import java.util.UUID

object SharedIntakeClassifier {

    private val COOKING_VERBS = Regex(
        """\b(preheat|simmer|bake|roast|saut[eé]|whisk|fold|dice|mince|chop|boil|braise|broil|grill|stir|blend|marinate|sear|knead|proof|minutes?|hours?|degrees?|°[fc]|instructions?|directions?|steps?|method|ingredients?)\b""",
        RegexOption.IGNORE_CASE
    )

    private val SUB_PATTERN = Regex(
        """^(.+?)\s+(?:instead\s+of|for|in\s+place\s+of|replaces?|sub(?:stitute)?\s+for)\s+(.+?)[.!?]*$""",
        RegexOption.IGNORE_CASE
    )

    private val DAY_PATTERN = Regex(
        """\b(monday|tuesday|wednesday|thursday|friday|saturday|sunday|tonight|tomorrow|weekend|taco\s+night|meal\s+prep)\b""",
        RegexOption.IGNORE_CASE
    )

    private val QTY_PREFIX = Regex(
        """^[-*•\u2022\u25e6\u2023\d\s/¼½¾⅓⅔⅛⅜⅝⅞.]+(?:cup|cups|tbsp|tablespoon|tablespoons|tsp|teaspoon|teaspoons|oz|ounce|ounces|lb|lbs|pound|pounds|g|kg|ml|l|bag|bags|box|boxes|can|cans|bunch|bunches|clove|cloves|pinch|dash|pkg|pack|packs|jar|jars|bottle|bottles)?\.?\s*""",
        RegexOption.IGNORE_CASE
    )

    fun classify(payload: SharedIntakePayload): IntakeClassification = when (payload) {
        is SharedIntakePayload.Bundle -> IntakeClassification(
            bucket = IntakeBucket.RECIPES,
            bypass = IntakeBypassAction.BUNDLE_IMPORT,
            reason = "Explicit recipe pack / bundle",
            confidence = 1f,
            suggestedTitle = payload.label
        )

        is SharedIntakePayload.Images -> IntakeClassification(
            bucket = IntakeBucket.RECIPES,
            bypass = IntakeBypassAction.NONE,
            reason = if (payload.uris.size > 1) "Multi-page photo set" else "Image ready for scan or cover photo",
            confidence = 0.7f,
            suggestedTitle = payload.label
        )

        is SharedIntakePayload.Text -> classifyText(payload.text)
    }

    fun classifyText(rawText: String): IntakeClassification {
        val text = rawText.trim()
        if (text.isBlank()) {
            return IntakeClassification(IntakeBucket.GROCERY, reason = "Empty text", confidence = 0.1f)
        }

        // 1. Single URL -> Recipes (Web import)
        val firstUrl = WebRecipeImporter.extractFirstUrl(text)
        if (firstUrl != null && text.length <= firstUrl.length + 40) {
            return IntakeClassification(
                bucket = IntakeBucket.RECIPES,
                reason = "Web link detected",
                confidence = 0.95f,
                isUrl = true,
                suggestedTitle = firstUrl
            )
        }

        // 2. Substitution tip -> Brain Data
        val lines = text.lines().map { it.trim() }.filter { it.isNotEmpty() }
        if (lines.size == 1) {
            val subMatch = SUB_PATTERN.find(lines.first())
            if (subMatch != null) {
                val repl = subMatch.groupValues[1].trim()
                val orig = subMatch.groupValues[2].trim()
                return IntakeClassification(
                    bucket = IntakeBucket.BRAIN_DATA,
                    reason = "Substitution tip detected",
                    confidence = 0.85f,
                    suggestedTitle = "Sub: $orig → $repl",
                    suggestedSub = orig to repl
                )
            }
        }

        // 3. Grocery candidate extraction
        val groceryItems = extractGroceryCandidates(text)
        val verbHits = COOKING_VERBS.findAll(text).count()
        val hasRecipeStructure = verbHits >= 2 ||
            text.contains("ingredients", ignoreCase = true) ||
            text.contains("instructions", ignoreCase = true) ||
            text.contains("directions", ignoreCase = true)

        if (hasRecipeStructure) {
            return IntakeClassification(
                bucket = IntakeBucket.RECIPES,
                reason = "Recipe structure & cooking verbs detected",
                confidence = 0.9f,
                groceryCandidates = groceryItems,
                suggestedTitle = lines.firstOrNull()?.take(60).orEmpty()
            )
        }

        // 4. Planning hint (day name + short note)
        val dayMatch = DAY_PATTERN.find(text)
        if (dayMatch != null && lines.size <= 3 && groceryItems.size <= 2) {
            return IntakeClassification(
                bucket = IntakeBucket.PLANNING,
                reason = "Mentions ${dayMatch.value}",
                confidence = 0.78f,
                detectedDayHint = dayMatch.value,
                groceryCandidates = groceryItems,
                suggestedTitle = text.take(60)
            )
        }

        // 5. Short list (comma / bullet / newline) without cooking verbs -> Grocery
        val looksLikeList = groceryItems.size >= 2 ||
            (lines.size == 1 && text.split(" ").size <= 6 && !text.endsWith("."))

        if (looksLikeList && verbHits == 0) {
            return IntakeClassification(
                bucket = IntakeBucket.GROCERY,
                reason = "Looks like ${groceryItems.size} grocery item(s)",
                confidence = 0.88f,
                groceryCandidates = groceryItems
            )
        }

        // 6. Default short snippet -> Brain Data (note/tip)
        if (text.length < 180 && verbHits <= 1) {
            return IntakeClassification(
                bucket = IntakeBucket.BRAIN_DATA,
                reason = "Short kitchen note or tip",
                confidence = 0.6f,
                groceryCandidates = groceryItems,
                suggestedTitle = lines.firstOrNull()?.take(60).orEmpty()
            )
        }

        // Fallback -> Recipes
        return IntakeClassification(
            bucket = IntakeBucket.RECIPES,
            reason = "Multi-line text — ready to parse as recipe",
            confidence = 0.65f,
            groceryCandidates = groceryItems,
            suggestedTitle = lines.firstOrNull()?.take(60).orEmpty()
        )
    }

    fun extractGroceryCandidates(rawText: String): List<ParsedGroceryCandidate> {
        val rawItems = rawText
            .replace(Regex("""\s+and\s+""", RegexOption.IGNORE_CASE), "\n")
            .split(Regex("""[,\n;]+"""))
            .map { it.trim().removePrefix("-").removePrefix("*").removePrefix("•").trim() }
            .filter { it.isNotBlank() && it.length <= 80 }
            .distinctBy { it.lowercase() }

        return rawItems.map { raw ->
            val stripped = raw.replace(QTY_PREFIX, "").trim().ifBlank { raw }
            val aisle = GroceryAisleClassifier.classify(stripped)
            ParsedGroceryCandidate(
                id = UUID.randomUUID().toString(),
                rawLine = raw,
                cleanName = raw,
                aisle = aisle,
                checked = true
            )
        }
    }
}
