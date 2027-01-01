/*
 * FILE MAP
 * - OutdoorMeta, NutritionEstimate, RecipeNote
 * - Recipe: core schema + optional ProvenanceStamp + collection aliases
 */
package com.local.recipebook.data.schema

import com.local.recipebook.core.identity.ProvenanceStamp
import kotlinx.serialization.Serializable

@Serializable
data class OutdoorMeta(
    val vessel: String,
    val fuel: String,
    val coalSplit: String,
    val targetTempF: Int? = null
)

@Serializable
data class NutritionEstimate(
    val caloriesPerServing: Int,
    val proteinGrams: Int,
    val carbsGrams: Int,
    val fatGrams: Int
)

@Serializable
data class RecipeNote(
    val id: String,
    val type: String,         // "amendment" | "cook_log" | "tip"
    val date: String,
    val text: String,
    val stepRef: Int? = null,
    val isPrivate: Boolean = false
)

@Serializable
data class Recipe(
    val id: String,
    val bookTitle: String,
    val title: String,
    val subtitle: String,
    val baseServings: Int,
    val prepMinutes: Int,
    val cookMinutes: Int,
    val difficulty: String,
    val tags: List<String>,
    val ingredients: List<IngredientItem>,
    val equipment: List<EquipmentItem>,
    val steps: List<ProcedureStep>,
    val outdoorMeta: OutdoorMeta? = null,
    val nutrition: NutritionEstimate? = null,
    val notes: List<RecipeNote> = emptyList(),
    val imagePath: String? = null,
    val isFavorite: Boolean = false,
    val rating: Int = 0,
    val relatedRecipeIds: List<String> = emptyList(),
    val bookTitles: List<String> = emptyList(),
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
            val combined = (bookTitles + bookTitle)
                .map { it.trim().removePrefix("&").trim() }
                .filter { it.isNotEmpty() }
                .distinctBy { it.lowercase() }
            return if (combined.isNotEmpty()) combined else listOf("Uncategorized")
        }

    val effectivePrepMinutes: Int
        get() {
            val stepSum = steps.sumOf { it.prepMinutes.coerceAtLeast(0) }
            return if (stepSum > 0) stepSum else prepMinutes
        }

    val effectiveCookMinutes: Int
        get() {
            val stepSum = steps.sumOf { it.cookMinutes.coerceAtLeast(0) }
            return if (stepSum > 0) stepSum else cookMinutes
        }

    val totalMinutes: Int
        get() = effectivePrepMinutes + effectiveCookMinutes
}
