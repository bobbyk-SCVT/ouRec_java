package com.local.recipebook.domain.math

import com.local.recipebook.data.schema.EquipmentItem
import com.local.recipebook.data.schema.ProcedureStep
import com.local.recipebook.data.schema.Recipe
import kotlinx.serialization.Serializable
import kotlin.math.roundToInt

@Serializable
data class ConversionRule(
    val id: String,
    val fromRole: String,
    val toRole: String,
    val targetLabel: String,
    val tempDeltaF: Int = 0,
    val timeMultiplier: Double = 1.0,
    val tip: String = ""
)

data class ConvertedEquipmentResult(
    val targetLabel: String,
    val rule: ConversionRule?,
    val convertedSteps: List<ProcedureStep>,
    val convertedEquipment: List<EquipmentItem>,
    val tip: String,
    val detectedBaseTemp: String? = null,
    val hasPreheatStep: Boolean = false
)

object EquipmentConverter {

    val dryHeatRoles = setOf("oven", "airfryer", "convection", "dutch_oven_roast")
    val wetBraiseRoles = setOf("cooktop", "dutch_oven_braise", "slowcooker", "pressure")

    private val tempRegex = Regex("(\\d{3})\\s*°?\\s*(F|C|degrees?)\\b", RegexOption.IGNORE_CASE)
    private val preheatRegex = Regex(
        "\\b(pre[-\\s]?heat|heat (?:the )?(?:oven|air\\s?fryer|grill|skillet|pan|pot|broiler)|warm (?:the )?oven)\\b",
        RegexOption.IGNORE_CASE
    )

    val defaultRules: List<ConversionRule> = listOf(
        // --- Dry-Heat Family (Oven / Air Fryer / Convection / Dutch Oven Uncovered) ---
        ConversionRule(
            id = "oven_to_airfryer",
            fromRole = "oven",
            toRole = "airfryer",
            targetLabel = "Air Fryer",
            tempDeltaF = -25,
            timeMultiplier = 0.80,
            tip = "Check halfway through; shake the basket or tent with foil if browning fast."
        ),
        ConversionRule(
            id = "oven_to_convection",
            fromRole = "oven",
            toRole = "convection",
            targetLabel = "Convection Oven",
            tempDeltaF = -25,
            timeMultiplier = 0.85,
            tip = "Use a lower rack if the top browns earlier than expected."
        ),
        ConversionRule(
            id = "oven_to_dutch_oven_roast",
            fromRole = "oven",
            toRole = "dutch_oven_roast",
            targetLabel = "Dutch Oven (Uncovered / Roast)",
            tempDeltaF = 0,
            timeMultiplier = 1.00,
            tip = "Preheat the empty pot inside the oven for more even roasting and browning."
        ),
        ConversionRule(
            id = "airfryer_to_oven",
            fromRole = "airfryer",
            toRole = "oven",
            targetLabel = "Oven",
            tempDeltaF = 25,
            timeMultiplier = 1.25,
            tip = "Use a rimmed baking sheet and allow extra preheat time."
        ),
        ConversionRule(
            id = "airfryer_to_dutch_oven_roast",
            fromRole = "airfryer",
            toRole = "dutch_oven_roast",
            targetLabel = "Dutch Oven (Uncovered / Roast)",
            tempDeltaF = 25,
            timeMultiplier = 1.25,
            tip = "Roast uncovered for crispness; preheat the Dutch oven first."
        ),

        // --- Wet / Braise Family (Stovetop / Dutch Oven Covered / Slow Cooker / Instant Pot) ---
        ConversionRule(
            id = "cooktop_to_dutch_oven_braise",
            fromRole = "cooktop",
            toRole = "dutch_oven_braise",
            targetLabel = "Dutch Oven (Covered / Braise)",
            tempDeltaF = 0,
            timeMultiplier = 1.00,
            tip = "Sear on the stovetop, then cover and braise in a 325°F oven; remove lid for the last 10–15 min to reduce."
        ),
        ConversionRule(
            id = "cooktop_to_slowcooker",
            fromRole = "cooktop",
            toRole = "slowcooker",
            targetLabel = "Slow Cooker (Low)",
            tempDeltaF = 0,
            timeMultiplier = 4.00,
            tip = "Reduce added liquid by about 1/4 cup since slow cookers lose very little moisture."
        ),
        ConversionRule(
            id = "cooktop_to_pressure",
            fromRole = "cooktop",
            toRole = "pressure",
            targetLabel = "Pressure Cooker / Instant Pot",
            tempDeltaF = 0,
            timeMultiplier = 0.35,
            tip = "Include at least 1 cup of thin liquid; allow a 10 min natural release."
        ),
        ConversionRule(
            id = "slowcooker_to_dutch_oven_braise",
            fromRole = "slowcooker",
            toRole = "dutch_oven_braise",
            targetLabel = "Dutch Oven (Covered / Braise)",
            tempDeltaF = 0,
            timeMultiplier = 0.35,
            tip = "Braise covered in a 300°F–325°F oven, checking liquid halfway through."
        ),
        ConversionRule(
            id = "pressure_to_dutch_oven_braise",
            fromRole = "pressure",
            toRole = "dutch_oven_braise",
            targetLabel = "Dutch Oven (Covered / Braise)",
            tempDeltaF = 0,
            timeMultiplier = 2.75,
            tip = "Simmer covered in a 325°F oven until tender; add a splash of broth if it reduces too far."
        )
    )

    /**
     * Scans the recipe's steps (prioritizing preheat/oven steps) for an explicit
     * cooking temperature like "425°F" or "200°C".
     */
    fun detectRecipeTemperature(recipe: Recipe): String? {
        val preheatSteps = recipe.steps.filter { isPreheatOrPrepStep(it) }
        val otherSteps = recipe.steps.filterNot { isPreheatOrPrepStep(it) }

        for (step in preheatSteps + otherSteps) {
            val match = tempRegex.find("${step.title} ${step.instruction}")
            if (match != null) {
                val value = match.groupValues[1]
                val unit = if (match.groupValues[2].lowercase().startsWith("c")) "C" else "F"
                return "$value°$unit"
            }
        }
        return null
    }

    /**
     * Returns true if the step explicitly references preheating or warming an appliance.
     */
    fun isPreheatOrPrepStep(step: ProcedureStep): Boolean {
        val text = "${step.title} ${step.instruction}"
        return preheatRegex.containsMatchIn(text)
    }

    /**
     * Detects the primary pairable role from a recipe's equipment list AND text cues.
     * Baking/roasting keywords (bake, preheat, cookie, baking sheet, 350°F, etc.)
     * override a generic "cooktop" fallback so dry-heat recipes get dry-heat swaps.
     */
    fun detectSourceRole(recipe: Recipe): String? {
        val roles = recipe.equipment.mapNotNull { it.pairableRole?.lowercase()?.trim() }.toSet()
        val combinedText = buildString {
            append(recipe.title).append(' ')
            recipe.equipment.forEach {
                append(it.name).append(' ').append(it.specNote).append(' ')
            }
            recipe.steps.forEach {
                append(it.title).append(' ').append(it.instruction).append(' ')
            }
        }.lowercase()

        // 1. Explicit non-cooktop roles take priority
        when {
            "airfryer" in roles -> return "airfryer"
            "convection" in roles -> return "convection"
            "dutch_oven_roast" in roles -> return "dutch_oven_roast"
            "dutch_oven_braise" in roles -> return "dutch_oven_braise"
            "dutch_oven" in roles -> return "dutch_oven_braise"
            "slowcooker" in roles -> return "slowcooker"
            "pressure" in roles -> return "pressure"
            "oven" in roles -> return "oven"
        }

        // 2. Keyword detection (rescues recipes that defaulted to "cooktop" or empty)
        val hasOvenCue = Regex(
            "\\b(oven|bake|baking|baked|baking sheet|cookie sheet|roast|broil|preheat|parchment|muffin tin|cake pan|sheet pan|casserole)\\b"
        ).containsMatchIn(combinedText)
        val hasTempCue = tempRegex.containsMatchIn(combinedText)

        return when {
            "air fryer" in combinedText || "airfryer" in combinedText -> "airfryer"
            "instant pot" in combinedText || "pressure cooker" in combinedText -> "pressure"
            "slow cooker" in combinedText || "crock pot" in combinedText || "crockpot" in combinedText -> "slowcooker"
            "dutch oven" in combinedText -> if (hasOvenCue && "braise" !in combinedText && "stew" !in combinedText) "dutch_oven_roast" else "dutch_oven_braise"
            hasOvenCue || hasTempCue -> "oven"
            "cooktop" in roles -> "cooktop"
            else -> null
        }
    }

    /**
     * Returns true if this equipment row is the primary convertible heat vessel
     * that should render as an interactive dropdown inside BomHeader.
     */
    fun isConvertibleEquipmentItem(item: EquipmentItem, sourceRole: String?): Boolean {
        if (sourceRole == null) return false
        val role = item.pairableRole?.lowercase()?.trim().orEmpty()
        val label = "${item.name} ${item.specNote}".lowercase()
        return when (sourceRole) {
            "oven" -> role == "oven" || "oven" in label || "baking sheet" in label || "stovetop" in label && role == "cooktop"
            "airfryer" -> role == "airfryer" || "air fryer" in label
            "convection" -> role == "convection" || "convection" in label
            "dutch_oven_roast", "dutch_oven_braise" -> role.startsWith("dutch_oven") || "dutch oven" in label
            "slowcooker" -> role == "slowcooker" || "slow cooker" in label || "crock" in label
            "pressure" -> role == "pressure" || "instant pot" in label || "pressure" in label
            "cooktop" -> role == "cooktop" || "stovetop" in label || "skillet" in label || "pot" in label
            else -> false
        }
    }

    /**
     * Returns all compatible conversion rules for a given source role,
     * applying any user-saved custom overrides (matched by rule.id).
     */
    fun getCompatibleRules(
        sourceRole: String?,
        customOverrides: Map<String, ConversionRule> = emptyMap()
    ): List<ConversionRule> {
        if (sourceRole == null) return emptyList()
        return defaultRules
            .filter { it.fromRole == sourceRole }
            .map { base -> customOverrides[base.id] ?: base }
    }

    /**
     * Applies a conversion rule non-destructively to the recipe's steps, timers, and equipment notes.
     * If rule is null, still populates detectedBaseTemp on equipment items that lack a specific temp
     * or sit on a generic "350°F" default when the recipe actually calls for another temperature.
     */
    fun applyConversion(
        recipe: Recipe,
        rule: ConversionRule?
    ): ConvertedEquipmentResult {
        val detectedTemp = detectRecipeTemperature(recipe)
        val hasPreheat = recipe.steps.any { isPreheatOrPrepStep(it) }
        val sourceRole = detectSourceRole(recipe)

        if (rule == null) {
            val smartEquipment = if (detectedTemp != null && sourceRole in dryHeatRoles) {
                recipe.equipment.map { eq ->
                    val isPrimary = isConvertibleEquipmentItem(eq, sourceRole)
                    val noteTrimmed = eq.specNote.trim()
                    val isGenericDefault = noteTrimmed.isBlank() || noteTrimmed.equals("350°F", ignoreCase = true)
                    if (isPrimary && isGenericDefault) {
                        eq.copy(specNote = detectedTemp)
                    } else {
                        eq
                    }
                }
            } else {
                recipe.equipment
            }

            return ConvertedEquipmentResult(
                targetLabel = "Original",
                rule = null,
                convertedSteps = recipe.steps,
                convertedEquipment = smartEquipment,
                tip = "",
                detectedBaseTemp = detectedTemp,
                hasPreheatStep = hasPreheat
            )
        }

        val convertedEquipment = recipe.equipment.map { eq ->
            val matchesRole = eq.pairableRole?.equals(rule.fromRole, ignoreCase = true) == true
            val matchesFallback = isConvertibleEquipmentItem(eq, sourceRole)
            if (matchesRole || matchesFallback) {
                val baseNote = if (
                    (eq.specNote.isBlank() || eq.specNote.trim().equals("350°F", ignoreCase = true)) &&
                    detectedTemp != null
                ) {
                    detectedTemp
                } else {
                    eq.specNote
                }
                eq.copy(
                    name = rule.targetLabel,
                    specNote = shiftTemperaturesInText(baseNote, rule.tempDeltaF),
                    pairableRole = rule.toRole
                )
            } else {
                eq
            }
        }

        val convertedSteps = recipe.steps.map { step ->
            val adjustedTimer = step.timer?.let { timer ->
                val rawMinutes = (timer.durationSeconds / 60.0) * rule.timeMultiplier
                val roundedMinutes = rawMinutes.roundToInt().coerceAtLeast(1)
                timer.copy(durationSeconds = roundedMinutes * 60)
            }
            step.copy(
                instruction = shiftTemperaturesInText(step.instruction, rule.tempDeltaF),
                timer = adjustedTimer
            )
        }

        val preheatTipSuffix = if (
            !hasPreheat &&
            (rule.toRole in dryHeatRoles) &&
            detectedTemp != null
        ) {
            " Preheat to ${shiftTemperaturesInText(detectedTemp, rule.tempDeltaF)} before cooking."
        } else {
            ""
        }

        return ConvertedEquipmentResult(
            targetLabel = rule.targetLabel,
            rule = rule,
            convertedSteps = convertedSteps,
            convertedEquipment = convertedEquipment,
            tip = (rule.tip + preheatTipSuffix).trim(),
            detectedBaseTemp = detectedTemp,
            hasPreheatStep = hasPreheat
        )
    }

    /**
     * Shifts any inline temperatures like "400°F", "400 F", or "200°C" by tempDeltaF.
     * Celsius shifts are approximated using 5/9 and rounded to the nearest 5°C.
     */
    fun shiftTemperaturesInText(text: String, tempDeltaF: Int): String {
        if (tempDeltaF == 0 || text.isBlank()) return text
        return tempRegex.replace(text) { match ->
            val value = match.groupValues[1].toIntOrNull() ?: return@replace match.value
            val unitRaw = match.groupValues[2].lowercase()
            if (unitRaw.startsWith("c")) {
                val deltaC = ((tempDeltaF * 5.0 / 9.0) / 5.0).roundToInt() * 5
                val newTemp = (value + deltaC).coerceAtLeast(50)
                "${newTemp}°C"
            } else {
                val newTemp = (value + tempDeltaF).coerceAtLeast(100)
                "${newTemp}°F"
            }
        }
    }
}