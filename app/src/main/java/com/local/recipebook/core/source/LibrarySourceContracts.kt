/*
 * FILE MAP
 * - SourceKind: LOCAL_DB | SANDBOX_TEMP | CLOUD_FOLDER | LAN_HUB
 * - SyncPolicy: LOCAL_ONLY | SANDBOX_NO_EGRESS | MANUAL_PUSH_PULL | AUTO_SYNC
 * - EgressPolicy: includeNotes, redactPrivateLogs, allowRemoteEgress, allowCalendarWrite
 * - SourceDescriptor & LibrarySource: swappable seam for local, tempStore, Drive/Dropbox, LAN
 */
package com.local.recipebook.core.source

import com.local.recipebook.data.schema.Meal
import com.local.recipebook.data.schema.Recipe
import com.local.recipebook.data.storage.ImportDuplicateMode
import com.local.recipebook.data.storage.MergeRecipesResult
import kotlinx.serialization.Serializable

@Serializable
enum class SourceKind {
    LOCAL_DB,
    SANDBOX_TEMP,
    CLOUD_FOLDER,
    LAN_HUB
}

@Serializable
enum class SyncPolicy {
    LOCAL_ONLY,
    SANDBOX_NO_EGRESS,
    MANUAL_PUSH_PULL,
    AUTO_SYNC
}

@Serializable
data class EgressPolicy(
    val includeNotes: Boolean = false,
    val redactPrivateNotes: Boolean = true,
    val allowRemoteEgress: Boolean = true,
    val allowCalendarWrite: Boolean = false
)

@Serializable
data class SourceDescriptor(
    val id: String,
    val label: String,
    val kind: SourceKind,
    val syncPolicy: SyncPolicy,
    val readOnly: Boolean = false,
    val endpointHint: String? = null // e.g., Drive folder URI or LAN hub alias; never raw tokens
)

interface LibrarySource {
    val descriptor: SourceDescriptor

    fun loadRecipes(): List<Recipe>
    fun saveRecipes(recipes: List<Recipe>)
    fun upsertRecipe(recipe: Recipe): List<Recipe>
    fun deleteRecipe(recipeId: String): List<Recipe>
    fun mergeRecipesWithRemap(incoming: List<Recipe>, mode: ImportDuplicateMode): MergeRecipesResult

    fun loadMeals(): List<Meal>
    fun saveMeals(meals: List<Meal>)
    fun upsertMeal(meal: Meal): List<Meal>
    fun deleteMeal(mealId: String): List<Meal>

    fun renameCollection(oldName: String, newName: String): List<Recipe>
}

/**
 * In-memory sandbox clone for guided tours & feature previews.
 * Disposes automatically when dropped; never mutates real DB or external endpoints.
 */
class TempSandboxLibrarySource(
    seedRecipes: List<Recipe>,
    seedMeals: List<Meal>,
    baseLabel: String = "Guided Sandbox"
) : LibrarySource {
    override val descriptor = SourceDescriptor(
        id = "sandbox_temp",
        label = baseLabel,
        kind = SourceKind.SANDBOX_TEMP,
        syncPolicy = SyncPolicy.SANDBOX_NO_EGRESS,
        readOnly = false
    )

    private var recipesState: MutableList<Recipe> = seedRecipes.toMutableList()
    private var mealsState: MutableList<Meal> = seedMeals.toMutableList()

    override fun loadRecipes(): List<Recipe> = recipesState.toList()
    override fun saveRecipes(recipes: List<Recipe>) {
        recipesState = recipes.toMutableList()
    }

    override fun upsertRecipe(recipe: Recipe): List<Recipe> {
        val idx = recipesState.indexOfFirst { it.id == recipe.id }
        if (idx >= 0) recipesState[idx] = recipe else recipesState.add(0, recipe)
        return recipesState.toList()
    }

    override fun deleteRecipe(recipeId: String): List<Recipe> {
        recipesState.removeAll { it.id == recipeId }
        return recipesState.toList()
    }

    override fun mergeRecipesWithRemap(incoming: List<Recipe>, mode: ImportDuplicateMode): MergeRecipesResult {
        val remap = mutableMapOf<String, String>()
        var affected = 0
        incoming.forEach { inc ->
            val existingIdx = recipesState.indexOfFirst { it.id == inc.id }
            if (existingIdx < 0) {
                recipesState.add(0, inc)
                remap[inc.id] = inc.id
                affected++
            } else if (mode == ImportDuplicateMode.UPDATE_EXISTING) {
                recipesState[existingIdx] = inc
                remap[inc.id] = inc.id
                affected++
            } else {
                remap[inc.id] = recipesState[existingIdx].id
            }
        }
        return MergeRecipesResult(recipesState.toList(), affected, remap)
    }

    override fun loadMeals(): List<Meal> = mealsState.toList()
    override fun saveMeals(meals: List<Meal>) {
        mealsState = meals.toMutableList()
    }

    override fun upsertMeal(meal: Meal): List<Meal> {
        val idx = mealsState.indexOfFirst { it.id == meal.id }
        if (idx >= 0) mealsState[idx] = meal else mealsState.add(0, meal)
        return mealsState.toList()
    }

    override fun deleteMeal(mealId: String): List<Meal> {
        mealsState.removeAll { it.id == mealId }
        return mealsState.toList()
    }

    override fun renameCollection(oldName: String, newName: String): List<Recipe> {
        val cleanNew = newName.trim().removePrefix("&").trim()
        if (cleanNew.isBlank()) return recipesState.toList()
        recipesState = recipesState.map { rec ->
            val cats = rec.effectiveCategories
            if (cats.any { it.equals(oldName, ignoreCase = true) }) {
                val renamed = cats.map { if (it.equals(oldName, ignoreCase = true)) cleanNew else it }.distinctBy { it.lowercase() }
                rec.copy(bookTitle = renamed.first(), bookTitles = renamed)
            } else rec
        }.toMutableList()
        return recipesState.toList()
    }
}