/*
 * ARCH CONTRACT — MealTimelineBuilder
 * Role: Pure chronological multi-cook timeline scheduler with active/passive split, brigade roles, and station bottleneck detection.
 * Owns: Deterministic MealTimelineStep generation, BrigadeRole label formatting, batch baking rounds, and StationBottleneck checks.
 * Does NOT own: UI rendering (MealCookingScreen) or live session sync (LocalSessionServer).
 * Depends on: data.schema.MealSlot, data.schema.MealTimelineStep, data.schema.ProcedureStep, data.schema.Recipe, domain.math.EquipmentConverter
 * Invariant: Keep assignedCook numeric (1..N) and step IDs deterministic so completedStepIds and timers persist across restarts.
 */
package com.local.recipebook.domain.meal

import com.local.recipebook.data.schema.MealSlot
import com.local.recipebook.data.schema.MealTimelineStep
import com.local.recipebook.data.schema.ProcedureStep
import com.local.recipebook.data.schema.Recipe
import com.local.recipebook.domain.math.EquipmentConverter
import kotlin.math.ceil


enum class BrigadeRole(val defaultLabel: String, val shortLabel: String) {
    CHEF("Chef", "Chef"),
    SOUS("Sous Chef", "Sous"),
    PREP("Prep", "Prep"),
    EXPEDITER("Expediter", "Expo");

    companion object {
        val presets: List<String> = listOf("Chef", "Sous", "Prep", "Baker", "Grill", "Drinks")

        fun forLane(laneNumber: Int, totalCooks: Int): BrigadeRole = when {
            totalCooks <= 1 -> CHEF
            laneNumber <= 1 -> CHEF
            laneNumber == 2 -> SOUS
            laneNumber == 3 -> PREP
            else -> EXPEDITER
        }

        fun formatCookBadge(
            laneNumber: Int,
            totalCooks: Int,
            authorName: String = "",
            preferredRole: String = ""
        ): String {
            val cleanName = authorName.trim()
            if (totalCooks <= 1) return cleanName
            val role = preferredRole.trim().ifBlank { forLane(laneNumber, totalCooks).shortLabel }
            return if (cleanName.isNotBlank()) "$role $cleanName" else role
        }
    }
}

data class StationBottleneck(
    val station: String,
    val detail: String,
    val recipeTitles: List<String>
)

object MealTimelineBuilder {

    /**
     * Pure chronological sorter with cook-lane scheduling:
     * - Each slot uses its own `servingsOverride ?: recipe.baseServings`.
     * - Passive steps (bake, roast, simmer, rest, chill, rise) overlap freely on their
     *   natural T-minus window.
     * - Active prep steps are scheduled across [cookCount] workers so no single cook
     *   is double-booked at the same minute.
     * - Steps from the same recipe never leapfrog each other chronologically.
     * - Step IDs are deterministic so completedStepIds and timers persist across restarts.
     */
    fun buildFromSlots(
        slots: List<MealSlot>,
        recipesById: Map<String, Recipe>,
        targetServings: Int = 0,
        cookCount: Int = 1
    ): List<MealTimelineStep> {
        data class RawCandidate(
            val idealOffset: Int,
            val duration: Int,
            val isPassive: Boolean,
            val step: MealTimelineStep,
            val preheatTempKey: String?
        )

        val candidates = mutableListOf<RawCandidate>()
        val tempRegex = Regex("""\b(\d{3})\s*°?\s*([FCfc])\b""")
        val usedIds = mutableMapOf<String, Int>()

        fun uniqueId(base: String): String {
            val count = usedIds.getOrDefault(base, 0)
            usedIds[base] = count + 1
            return if (count == 0) base else "${base}_$count"
        }

        slots.forEach { slot ->
            if (slot.isInlineCourse) {
                val slug = slot.inlineTitle.trim().lowercase().replace(Regex("""\s+"""), "_")
                candidates.add(
                    RawCandidate(
                        idealOffset = 5,
                        duration = 5,
                        isPassive = false,
                        preheatTempKey = null,
                        step = MealTimelineStep(
                            id = uniqueId("ts_inline_${slot.role.name}_$slug"),
                            offsetMinutesBeforeServe = 5,
                            title = slot.inlineTitle,
                            summary = slot.role.label,
                            instruction = "Plate / ready: ${slot.inlineTitle}",
                            courseRef = slot.role,
                            sourceRecipeId = ""
                        )
                    )
                )
                return@forEach
            }

            val rec = recipesById[slot.recipeId] ?: return@forEach
            val effectiveServings = slot.servingsOverride
                ?: if (rec.baseServings > 0) rec.baseServings else targetServings.coerceAtLeast(1)
            val rounds = bakingRoundsFor(rec, effectiveServings)
            val validSteps = rec.steps.filter {
                it.instruction.isNotBlank() || it.title.isNotBlank() || it.summary.isNotBlank()
            }

            if (validSteps.isEmpty()) {
                val baseMins = (rec.effectivePrepMinutes + rec.effectiveCookMinutes).coerceAtLeast(5)
                val totalMins = if (rounds > 1) rec.effectivePrepMinutes + (rec.effectiveCookMinutes * rounds) else baseMins
                candidates.add(
                    RawCandidate(
                        idealOffset = totalMins,
                        duration = baseMins.coerceAtLeast(1),
                        isPassive = false,
                        preheatTempKey = null,
                        step = MealTimelineStep(
                            id = uniqueId("ts_rec_${rec.id}_${slot.role.name}"),
                            offsetMinutesBeforeServe = totalMins,
                            title = rec.title,
                            summary = slot.role.label,
                            instruction = "Start ${rec.title}",
                            courseRef = slot.role,
                            sourceRecipeId = rec.id
                        )
                    )
                )
                return@forEach
            }

            val effectiveDurations = validSteps.map { step ->
                val baseDur = (step.prepMinutes + step.cookMinutes).coerceAtLeast(
                    (step.timer?.durationSeconds ?: 0) / 60
                ).coerceAtLeast(1)
                if (rounds > 1 && isBakeStep(rec, step.title, step.instruction)) {
                    baseDur * rounds
                } else {
                    baseDur
                }
            }

            var cursor = effectiveDurations.sum().coerceAtLeast(5)
            validSteps.forEachIndexed { idx, step ->
                val effDur = effectiveDurations[idx]
                val bakeRoundCount = if (rounds > 1 && isBakeStep(rec, step.title, step.instruction)) rounds else 1
                val isPreheat = EquipmentConverter.isPreheatOrPrepStep(step)
                val isPassive = isPreheat || isPassiveStep(step)
                val preheatKey = if (isPreheat) {
                    tempRegex.find("${step.title} ${step.instruction}")?.let {
                        "${it.groupValues[1]}${it.groupValues[2].uppercase()}"
                    }
                } else null

                candidates.add(
                    RawCandidate(
                        idealOffset = cursor.coerceAtLeast(0),
                        duration = effDur.coerceAtLeast(1),
                        isPassive = isPassive,
                        preheatTempKey = preheatKey,
                        step = MealTimelineStep(
                            id = uniqueId("ts_step_${rec.id}_${step.stepNumber}"),
                            offsetMinutesBeforeServe = cursor.coerceAtLeast(0),
                            title = step.title,
                            summary = step.summary,
                            instruction = step.instruction,
                            courseRef = slot.role,
                            sourceRecipeId = rec.id,
                            sourceStepNumber = step.stepNumber,
                            isPreheat = isPreheat,
                            totalRounds = bakeRoundCount
                        )
                    )
                )
                cursor = (cursor - effDur).coerceAtLeast(0)
            }
        }

        // Deduplicate identical preheat temperatures (keep the earliest one)
        val seenPreheatTemps = mutableSetOf<String>()
        val deduped = candidates
            .sortedByDescending { it.idealOffset }
            .filter { cand ->
                val key = cand.preheatTempKey ?: return@filter true
                seenPreheatTemps.add(key)
            }

        // Schedule active steps across cook lanes working backward from T-0 (SERVE).
        // Enforce strict within-recipe ordering so an earlier step is never scheduled
        // closer to SERVE than a later step from the same recipe.
        val lanes = cookCount.coerceAtLeast(1)
        val cookBusyAtOrAbove = IntArray(lanes) { 0 }
        val minOffsetByRecipe = mutableMapOf<String, Int>()

        val scheduled = deduped
            .sortedWith(
                compareBy<RawCandidate> { it.idealOffset }
                    .thenByDescending { it.step.sourceStepNumber }
            )
            .map { cand ->
                val recId = cand.step.sourceRecipeId
                val recipeFloor = if (recId.isNotBlank()) minOffsetByRecipe[recId] ?: 0 else 0
                val baseOffset = maxOf(cand.idealOffset, recipeFloor)

                val placed = if (cand.isPassive) {
                    cand.step.copy(
                        offsetMinutesBeforeServe = baseOffset,
                        assignedCook = 1
                    )
                } else {
                    var bestLane = 0
                    var bestStart = Int.MAX_VALUE
                    for (lane in 0 until lanes) {
                        val candidateStart = maxOf(baseOffset, cookBusyAtOrAbove[lane])
                        if (candidateStart < bestStart) {
                            bestStart = candidateStart
                            bestLane = lane
                        }
                    }
                    cookBusyAtOrAbove[bestLane] = bestStart + cand.duration
                    cand.step.copy(
                        offsetMinutesBeforeServe = bestStart,
                        assignedCook = bestLane + 1
                    )
                }

                if (recId.isNotBlank()) {
                    minOffsetByRecipe[recId] = placed.offsetMinutesBeforeServe + cand.duration
                }
                placed
            }

        return scheduled.sortedWith(
            compareByDescending<MealTimelineStep> { it.offsetMinutesBeforeServe }
                .thenByDescending { it.isPreheat }
                .thenBy { it.sourceRecipeId }
                .thenBy { it.sourceStepNumber }
                .thenBy { it.assignedCook }
                .thenBy { it.courseRef?.ordinal ?: 99 }
        )
    }

    fun scaleFactorFor(recipe: Recipe, targetServings: Int): Double {
        if (recipe.baseServings <= 0) return 1.0
        return targetServings.toDouble() / recipe.baseServings.toDouble()
    }

    fun bakingRoundsFor(recipe: Recipe, targetServings: Int): Int {
        if (recipe.baseServings <= 0 || targetServings <= recipe.baseServings) return 1
        if (!isBatchBakedRecipe(recipe)) return 1
        return ceil(targetServings.toDouble() / recipe.baseServings.toDouble()).toInt().coerceAtLeast(1)
    }

    private fun isPassiveStep(step: ProcedureStep): Boolean {
        val text = "${step.title.lowercase()} ${step.instruction.lowercase()}"
        val passiveKeywords = listOf(
            "bake", "roast", "simmer", "chill", "refrigerat", "freeze",
            "rest", "cool", "rise", "proof", "marinat", "steep", "soak", "slow cook"
        )
        return step.prepMinutes == 0 && (step.cookMinutes > 0 || passiveKeywords.any { text.contains(it) })
    }

    private fun isBatchBakedRecipe(recipe: Recipe): Boolean {
        val hay = buildString {
            append(recipe.title.lowercase()).append(' ')
            append(recipe.tags.joinToString(" ").lowercase()).append(' ')
            append(recipe.effectiveCategories.joinToString(" ").lowercase())
        }
        return listOf("cookie", "muffin", "biscuit", "scone", "cupcake", "brownie", "baking", "baked", "sheet pan")
            .any { hay.contains(it) }
    }

    private fun isBakeStep(recipe: Recipe, title: String, instruction: String): Boolean {
        if (!isBatchBakedRecipe(recipe)) return false
        val text = "${title.lowercase()} ${instruction.lowercase()}"
        return text.contains("bake") || text.contains("oven") || text.contains("sheet") || text.contains("tray")
    }

    /**
     * Flags shared station bottlenecks (e.g., two courses needing the oven at different temperatures).
     */
    fun detectBottlenecks(
        slots: List<MealSlot>,
        recipesById: Map<String, Recipe>
    ): List<StationBottleneck> {
        val tempRegex = Regex("""\b(\d{3})\s*°?\s*([FCfc])\b""")
        val ovenTempsToRecipes = mutableMapOf<String, MutableList<String>>()
        slots.forEach { slot ->
            val rec = recipesById[slot.recipeId] ?: return@forEach
            val ovenText = buildString {
                rec.equipment.filter { it.pairableRole in setOf("oven", "convection", "dutch_oven_roast") }
                    .forEach { append(it.name).append(' ').append(it.specNote).append(' ') }
                rec.steps.filter { EquipmentConverter.isPreheatOrPrepStep(it) || it.title.contains("bake", ignoreCase = true) }
                    .forEach { append(it.title).append(' ').append(it.instruction).append(' ') }
            }
            val temp = tempRegex.find(ovenText)?.let { "${it.groupValues[1]}°${it.groupValues[2].uppercase()}" }
            if (temp != null) {
                ovenTempsToRecipes.getOrPut(temp) { mutableListOf() }.add(rec.title)
            }
        }
        val bottlenecks = mutableListOf<StationBottleneck>()
        if (ovenTempsToRecipes.size > 1) {
            val summary = ovenTempsToRecipes.entries.joinToString(" vs ") { "${it.key} (${it.value.first()})" }
            bottlenecks.add(
                StationBottleneck(
                    station = "Oven Temp Conflict",
                    detail = summary,
                    recipeTitles = ovenTempsToRecipes.values.flatten().distinct()
                )
            )
        }
        return bottlenecks
    }
}