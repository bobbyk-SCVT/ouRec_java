/*
 * FILE MAP
 * - MealCourseRole, MealSlot, MealTimelineStep
 * - Meal: includes collections alias + optional ProvenanceStamp
 * - NutritionGroup
 */
package com.local.recipebook.data.schema

import com.local.recipebook.core.identity.ProvenanceStamp
import kotlinx.serialization.Serializable

@Serializable
enum class MealCourseRole(val label: String) {
    MAIN("Main"),
    SIDE("Side"),
    SAUCE("Sauce / Topping"),
    SALAD("Salad"),
    BREAD("Bread"),
    DRINK("Drink"),
    DESSERT("Dessert")
}

@Serializable
data class MealSlot(
    val recipeId: String = "",
    val role: MealCourseRole = MealCourseRole.MAIN,
    val servingsOverride: Int? = null,
    val inlineTitle: String = "",
    val inlineNote: String = "",
    val assignedTo: String? = null,
    val stationRole: String? = null
) {
    val isInlineCourse: Boolean
        get() = recipeId.isBlank() && inlineTitle.isNotBlank()
}

@Serializable
data class MealTimelineStep(
    val id: String,
    val offsetMinutesBeforeServe: Int = 0,
    val instruction: String,
    val courseRef: MealCourseRole? = null,
    val sourceRecipeId: String = "",
    val sourceStepNumber: Int = 0,
    val title: String = "",
    val summary: String = "",
    val isPreheat: Boolean = false,
    val timerDurationSeconds: Int = 0,
    val totalRounds: Int = 1,
    val assignedCook: Int = 1
)

@Serializable
data class Meal(
    val id: String,
    val name: String,
    val subtitle: String = "",
    val targetServings: Int = 4,
    val cookCount: Int = 1,
    val bookTitles: List<String> = emptyList(),
    val tags: List<String> = emptyList(),
    val slots: List<MealSlot> = emptyList(),
    val timelineSteps: List<MealTimelineStep> = emptyList(),
    val notes: String = "",
    val imagePath: String? = null,
    val isFavorite: Boolean = false,
    val rating: Int = 0,
    val isSavedToLibrary: Boolean = true,
    val provenance: ProvenanceStamp? = null,
    val createdBy: String? = null,
    val lastEditedBy: String? = null,
    val updatedAtEpochMs: Long = 0L,
    val shareWithGuests: Boolean = false
) {
    val collections: List<String>
        get() = effectiveCategories

    val effectiveCategories: List<String>
        get() {
            val combined = bookTitles
                .map { it.trim().removePrefix("&").trim() }
                .filter { it.isNotEmpty() }
                .distinctBy { it.lowercase() }
            return if (combined.isNotEmpty()) combined else listOf("Dinners")
        }
}

@Serializable
data class NutritionGroup(
    val calories: Int = 0,
    val proteinGrams: Int = 0,
    val carbsGrams: Int = 0,
    val fatGrams: Int = 0,
    val missingRecipeCount: Int = 0
) {
    operator fun plus(other: NutritionGroup): NutritionGroup = NutritionGroup(
        calories = calories + other.calories,
        proteinGrams = proteinGrams + other.proteinGrams,
        carbsGrams = carbsGrams + other.carbsGrams,
        fatGrams = fatGrams + other.fatGrams,
        missingRecipeCount = missingRecipeCount + other.missingRecipeCount
    )
}
