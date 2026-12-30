/*
 * FILE MAP
 * - LocalRecipeStoreSourceAdapter: wraps LocalRecipeStore as a LibrarySource
 * - createTempSandbox(): clones current library into TempSandboxLibrarySource
 * - migrateBrandIfNeeded(): delegates to LegacyBrandMigrator (quarantined)
 */
package com.local.recipebook.data.storage

import com.local.recipebook.compat.legacy.LegacyBrandMigrator
import com.local.recipebook.compat.legacy.LegacyTelemetrySink
import com.local.recipebook.core.branding.BrandSkin
import com.local.recipebook.core.source.LibrarySource
import com.local.recipebook.core.source.SourceDescriptor
import com.local.recipebook.core.source.SourceKind
import com.local.recipebook.core.source.SyncPolicy
import com.local.recipebook.core.source.TempSandboxLibrarySource
import com.local.recipebook.data.schema.Meal
import com.local.recipebook.data.schema.Recipe

class LocalRecipeStoreSourceAdapter(
    val store: LocalRecipeStore,
    private val telemetry: LegacyTelemetrySink? = null
) : LibrarySource {
    override val descriptor = SourceDescriptor(
        id = "local_db",
        label = "Local Library",
        kind = SourceKind.LOCAL_DB,
        syncPolicy = SyncPolicy.LOCAL_ONLY,
        readOnly = false
    )

    override fun loadRecipes(): List<Recipe> = store.loadRecipes()
    override fun saveRecipes(recipes: List<Recipe>) = store.saveRecipes(recipes)
    override fun upsertRecipe(recipe: Recipe): List<Recipe> = store.upsertRecipe(recipe)
    override fun deleteRecipe(recipeId: String): List<Recipe> = store.deleteRecipe(recipeId)
    override fun mergeRecipesWithRemap(incoming: List<Recipe>, mode: ImportDuplicateMode): MergeRecipesResult =
        store.mergeRecipesWithRemap(incoming, mode)

    override fun loadMeals(): List<Meal> = store.loadMeals()
    override fun saveMeals(meals: List<Meal>) = store.saveMeals(meals)
    override fun upsertMeal(meal: Meal): List<Meal> = store.upsertMeal(meal)
    override fun deleteMeal(mealId: String): List<Meal> = store.deleteMeal(mealId)

    override fun renameCollection(oldName: String, newName: String): List<Recipe> =
        store.renameCollection(oldName, newName)

    fun loadBrandMigrated(): BrandSkin {
        val raw = store.loadBrand()
        val (migrated, changed) = LegacyBrandMigrator.migrateIfNeeded(raw, telemetry)
        if (changed) store.saveBrand(migrated)
        return migrated
    }

    fun createTempSandbox(): TempSandboxLibrarySource =
        TempSandboxLibrarySource(
            seedRecipes = loadRecipes(),
            seedMeals = loadMeals(),
            baseLabel = "Guided Sandbox Clone"
        )
}