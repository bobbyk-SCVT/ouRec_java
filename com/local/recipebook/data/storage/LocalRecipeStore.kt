package com.local.recipebook.data.storage

import android.content.Context
import com.local.recipebook.core.branding.BrandSkin
import com.local.recipebook.core.modules.WorkspaceLayers
import com.local.recipebook.data.schema.ActiveCookingSession
import com.local.recipebook.data.schema.Meal
import com.local.recipebook.data.schema.Recipe
import com.local.recipebook.domain.math.ConversionRule
import java.io.File
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

enum class ImportDuplicateMode {
    SKIP_DUPLICATES,
    UPDATE_EXISTING,
    KEEP_BOTH
}

@Serializable
enum class LibraryViewMode {
    SHELF,
    LIST
}

@Serializable
enum class CoverBackdropType {
    SOLID,
    GRADIENT,
    EDITORIAL,
    PATTERN
}

@Serializable
enum class CoverColorRole {
    SURFACE,
    BACKGROUND,
    ACCENT,
    MUTED_ACCENT,
    TEXT_PRIMARY
}

@Serializable
enum class CoverEmblemContent {
    NONE,
    BRAND_LOGO,
    MONOGRAM,
    KITCHEN_ICON
}

@Serializable
enum class CoverEmblemOpacity {
    SUBTLE,
    SOFT,
    BOLD
}

@Serializable
enum class CoverEmblemSize {
    SMALL,
    MEDIUM,
    LARGE
}

@Serializable
enum class CoverEmblemPlacement {
    TOP_LEFT,
    TOP_RIGHT,
    CENTER,
    BEHIND_TITLE
}

@Serializable
enum class CoverEyebrowSource {
    CATEGORY,
    BRAND,
    NONE
}

@Serializable
enum class CoverTitleAlignment {
    LEFT,
    CENTER,
    BOTTOM_LEFT
}

@Serializable
enum class CoverScrimMode {
    AUTO,
    LIGHT,
    DARK
}

@Serializable
data class CoverArtConfig(
    // Layer 1: Backdrop
    val backdropType: CoverBackdropType = CoverBackdropType.GRADIENT,
    val backdropColorRole: CoverColorRole = CoverColorRole.SURFACE,
    val varyAcrossCards: Boolean = true,
    val overridePhotos: Boolean = false,
    // Layer 2: Emblem / Brand Mark
    val emblemContent: CoverEmblemContent = CoverEmblemContent.BRAND_LOGO,
    val emblemColorRole: CoverColorRole = CoverColorRole.ACCENT,
    val emblemOpacity: CoverEmblemOpacity = CoverEmblemOpacity.SUBTLE,
    val emblemSize: CoverEmblemSize = CoverEmblemSize.MEDIUM,
    val emblemPlacement: CoverEmblemPlacement = CoverEmblemPlacement.TOP_RIGHT,
    // Layer 3: Typography
    val eyebrowSource: CoverEyebrowSource = CoverEyebrowSource.CATEGORY,
    val titleAlignment: CoverTitleAlignment = CoverTitleAlignment.BOTTOM_LEFT,
    val scrimMode: CoverScrimMode = CoverScrimMode.AUTO
)

@Serializable
enum class SmartShelfSortOrder {
    TITLE_ASC,
    RATING_DESC,
    TIME_ASC,
    NEWEST_FIRST
}

@Serializable
enum class ShelfDisplayMode {
    ITEMS,
    COLLECTIONS
}

@Serializable
data class SmartShelf(
    val id: String = "shelf_${System.currentTimeMillis()}",
    val title: String,
    val includeQuery: String = "",
    val excludeQuery: String = "",
    val favoritesOnly: Boolean = false,
    val sortOrder: SmartShelfSortOrder = SmartShelfSortOrder.TITLE_ASC,
    val displayMode: ShelfDisplayMode = ShelfDisplayMode.ITEMS,
    val coverImagePath: String? = null,
    val pinnedRecipeIds: Set<String> = emptySet(),
    val pinnedMealIds: Set<String> = emptySet(),
    val pinnedCollectionTitles: Set<String> = emptySet(),
    val guestLocationId: String? = null,
    val isReadOnlyGuest: Boolean = false,
    val includeGuestRecipes: Boolean = false
)

@Serializable
data class OngoingGroceryItem(
    val id: String,
    val name: String,
    val category: String
)

@Serializable
data class CustomSubstitution(
    val id: String = "sub_${System.currentTimeMillis()}",
    val ingredient: String,
    val replacement: String,
    val qtyMultiplier: Double = 1.0,
    val overrideUnit: String? = null
)

@Serializable
private data class OngoingGroceryPayload(
    val items: List<OngoingGroceryItem> = emptyList()
)

@Serializable
private data class MealPlanPayload(
    val days: Map<String, List<String>> = emptyMap()
)

@Serializable
private data class MealReadyTimesPayload(
    val times: Map<String, String> = emptyMap()
)

@Serializable
private data class ConversionRuleOverridesPayload(
    val rules: Map<String, ConversionRule> = emptyMap()
)

@Serializable
private data class DensityOverridesPayload(
    val densities: Map<String, Double> = emptyMap()
)

@Serializable
private data class CustomSubstitutionsPayload(
    val items: List<CustomSubstitution> = emptyList()
)

@Serializable
private data class CollectionCoversPayload(
    val covers: Map<String, String> = emptyMap()
)

@Serializable
private data class SmartShelvesPayload(
    val shelves: List<SmartShelf> = emptyList()
)

data class MergeRecipesResult(
    val recipes: List<Recipe>,
    val affectedCount: Int,
    val idRemap: Map<String, String>
)

class LocalRecipeStore(context: Context) {
    private val json = Json { prettyPrint = true; ignoreUnknownKeys = true; encodeDefaults = true }
    private val recipesFile = File(context.filesDir, "recipes_library.json")
    private val mealsFile = File(context.filesDir, "meals_library.json")
    private val brandFile = File(context.filesDir, "brand_skin.json")
    private val activeSessionsFile = File(context.filesDir, "active_cooking_sessions.json")
    private val prefs by lazy {
        context.getSharedPreferences("recipe_book_prefs", Context.MODE_PRIVATE)
    }

    fun loadActiveSessions(): Map<String, ActiveCookingSession> {
        if (!activeSessionsFile.exists()) return emptyMap()
        return runCatching {
            val sessions: Map<String, ActiveCookingSession> =
                json.decodeFromString(activeSessionsFile.readText())
            sessions
        }.getOrDefault(emptyMap())
    }

    fun saveActiveSessions(sessions: Map<String, ActiveCookingSession>) {
        activeSessionsFile.writeText(json.encodeToString(sessions))
    }

    // --- Guided Tour Progress & Branding (never stored inside recipe JSON) ---
    fun loadCompletedTourVersions(): Map<String, Int> {
        val raw = prefs.getStringSet("completed_tour_versions", null) ?: return emptyMap()
        return raw.mapNotNull { entry ->
            val parts = entry.split(":")
            val id = parts.getOrNull(0)?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val ver = parts.getOrNull(1)?.toIntOrNull() ?: return@mapNotNull null
            id to ver
        }.toMap()
    }

    fun markTourCompleted(tourId: String, version: Int) {
        val updated = loadCompletedTourVersions().toMutableMap()
        updated[tourId] = maxOf(updated[tourId] ?: 0, version)
        val encoded = updated.entries.map { "${it.key}:${it.value}" }.toSet()
        prefs.edit().putStringSet("completed_tour_versions", encoded).apply()
    }

    fun resetTourHistory() {
        prefs.edit().remove("completed_tour_versions").apply()
    }

    fun hasExpandedPulloutRail(): Boolean =
        prefs.getBoolean("has_expanded_pullout_rail", false)

    fun markPulloutRailExpanded() {
        if (!hasExpandedPulloutRail()) {
            prefs.edit().putBoolean("has_expanded_pullout_rail", true).apply()
        }
    }

    fun loadThemeIndex(maxThemes: Int): Int {
        val saved = prefs.getInt("theme_index", 0)
        return saved.coerceIn(0, (maxThemes - 1).coerceAtLeast(0))
    }

    fun saveThemeIndex(index: Int) {
        prefs.edit().putInt("theme_index", index).apply()
    }

    fun loadGeminiApiKey(): String = prefs.getString("gemini_api_key", "") ?: ""

    fun saveGeminiApiKey(key: String) {
        prefs.edit().putString("gemini_api_key", key.trim()).apply()
    }

    fun loadWorkspaceLayers(): WorkspaceLayers {
        val raw = prefs.getString("workspace_layers", null) ?: return WorkspaceLayers()
        return runCatching {
            json.decodeFromString<WorkspaceLayers>(raw)
        }.getOrDefault(WorkspaceLayers())
    }

    fun saveWorkspaceLayers(layers: WorkspaceLayers) {
        prefs.edit().putString("workspace_layers", json.encodeToString(layers)).apply()
    }

    // --- Library View & Filter Preferences ---

    fun loadLibraryViewMode(): LibraryViewMode {
        val raw = prefs.getString("library_view_mode", null) ?: return LibraryViewMode.SHELF
        return runCatching { LibraryViewMode.valueOf(raw) }.getOrDefault(LibraryViewMode.SHELF)
    }

    fun saveLibraryViewMode(mode: LibraryViewMode) {
        prefs.edit().putString("library_view_mode", mode.name).apply()
    }

    fun loadExcludeFilterExpanded(): Boolean {
        return prefs.getBoolean("exclude_filter_expanded", false)
    }

    fun saveExcludeFilterExpanded(expanded: Boolean) {
        prefs.edit().putBoolean("exclude_filter_expanded", expanded).apply()
    }

    // --- Cover Art Config Persistence ---

    fun loadCoverArtConfig(): CoverArtConfig {
        val raw = prefs.getString("cover_art_config", null) ?: return CoverArtConfig()
        return runCatching {
            json.decodeFromString<CoverArtConfig>(raw)
        }.getOrDefault(CoverArtConfig())
    }

    fun saveCoverArtConfig(config: CoverArtConfig) {
        prefs.edit().putString("cover_art_config", json.encodeToString(config)).apply()
    }

    // --- Smart Shelves (Pinned Searches) Persistence ---

    fun loadSmartShelves(): List<SmartShelf> {
        val raw = prefs.getString("smart_shelves", null)
        val loaded = if (raw != null) {
            runCatching {
                json.decodeFromString<SmartShelvesPayload>(raw).shelves
            }.getOrDefault(emptyList())
        } else {
            emptyList()
        }

        if (loaded.isEmpty()) {
            val defaultShelf = SmartShelf(
                id = "shelf_everything_default",
                title = "Everything",
                displayMode = ShelfDisplayMode.ITEMS
            )
            saveSmartShelves(listOf(defaultShelf))
            return listOf(defaultShelf)
        }
        return loaded
    }

    fun saveSmartShelves(shelves: List<SmartShelf>) {
        prefs.edit().putString("smart_shelves", json.encodeToString(SmartShelvesPayload(shelves))).apply()
    }

    fun upsertSmartShelf(shelf: SmartShelf): List<SmartShelf> {
        val current = loadSmartShelves().toMutableList()
        val idx = current.indexOfFirst { it.id == shelf.id }
        if (idx >= 0) current[idx] = shelf else current.add(0, shelf)
        saveSmartShelves(current)
        return current
    }

    fun deleteSmartShelf(shelfId: String): List<SmartShelf> {
        val updated = loadSmartShelves().filterNot { it.id == shelfId }
        saveSmartShelves(updated)
        return updated
    }

    // --- Active Fork Selection per Lineage (Rule 3D-safe) ---

    fun loadActiveForkByLineage(): Map<String, String> {
        val raw = prefs.getString("active_fork_by_lineage", null) ?: return emptyMap()
        return runCatching {
            json.decodeFromString<Map<String, String>>(raw)
        }.getOrDefault(emptyMap())
    }

    fun setActiveForkForLineage(lineageRootId: String, recipeId: String) {
        val updated = loadActiveForkByLineage().toMutableMap()
        updated[lineageRootId] = recipeId
        prefs.edit().putString("active_fork_by_lineage", json.encodeToString(updated)).apply()
    }

    fun loadWeeklyMealPlan(): Map<String, List<String>> {
        val raw = prefs.getString("weekly_meal_plan", null) ?: return emptyMap()
        return runCatching {
            json.decodeFromString<MealPlanPayload>(raw).days
        }.getOrDefault(emptyMap())
    }

    fun saveWeeklyMealPlan(plan: Map<String, List<String>>) {
        prefs.edit().putString("weekly_meal_plan", json.encodeToString(MealPlanPayload(plan))).apply()
    }

    fun loadMealReadyTimes(): Map<String, String> {
        val raw = prefs.getString("meal_ready_times", null) ?: return emptyMap()
        return runCatching {
            json.decodeFromString<MealReadyTimesPayload>(raw).times
        }.getOrDefault(emptyMap())
    }

    fun saveMealReadyTimes(times: Map<String, String>) {
        prefs.edit().putString("meal_ready_times", json.encodeToString(MealReadyTimesPayload(times))).apply()
    }

    // --- Local-only OS Calendar eventId tracking (one-way opt-in push; NEVER synced to household folder) ---

    fun loadCalendarEventIds(): Map<String, Long> {
        val raw = prefs.getString("local_calendar_event_ids", null) ?: return emptyMap()
        return runCatching {
            json.decodeFromString<Map<String, Long>>(raw)
        }.getOrDefault(emptyMap())
    }

    fun saveCalendarEventId(dateKey: String, eventId: Long) {
        val updated = loadCalendarEventIds().toMutableMap()
        updated[dateKey] = eventId
        prefs.edit().putString("local_calendar_event_ids", json.encodeToString(updated)).apply()
    }

    fun removeCalendarEventId(dateKey: String) {
        val updated = loadCalendarEventIds().toMutableMap()
        if (updated.remove(dateKey) != null) {
            prefs.edit().putString("local_calendar_event_ids", json.encodeToString(updated)).apply()
        }
    }

    fun loadOngoingGroceryItems(): List<OngoingGroceryItem> {
        val raw = prefs.getString("ongoing_grocery_items", null) ?: return emptyList()
        return runCatching {
            json.decodeFromString<OngoingGroceryPayload>(raw).items
        }.getOrDefault(emptyList())
    }

    fun saveOngoingGroceryItems(items: List<OngoingGroceryItem>) {
        prefs.edit().putString("ongoing_grocery_items", json.encodeToString(OngoingGroceryPayload(items))).apply()
    }

    fun loadCheckedGroceryKeys(): Set<String> {
        return prefs.getStringSet("checked_grocery_keys", null)?.toSet() ?: emptySet()
    }

    fun saveCheckedGroceryKeys(keys: Set<String>) {
        prefs.edit().putStringSet("checked_grocery_keys", keys.toSet()).apply()
    }

    fun loadConversionRuleOverrides(): Map<String, ConversionRule> {
        val raw = prefs.getString("equipment_conversion_overrides", null) ?: return emptyMap()
        return runCatching {
            json.decodeFromString<ConversionRuleOverridesPayload>(raw).rules
        }.getOrDefault(emptyMap())
    }

    fun saveConversionRuleOverrides(overrides: Map<String, ConversionRule>) {
        prefs.edit()
            .putString(
                "equipment_conversion_overrides",
                json.encodeToString(ConversionRuleOverridesPayload(overrides))
            )
            .apply()
    }

    fun loadDensityOverrides(): Map<String, Double> {
        val raw = prefs.getString("ingredient_density_overrides", null) ?: return emptyMap()
        return runCatching {
            json.decodeFromString<DensityOverridesPayload>(raw).densities
        }.getOrDefault(emptyMap())
    }

    fun saveDensityOverrides(overrides: Map<String, Double>) {
        prefs.edit()
            .putString(
                "ingredient_density_overrides",
                json.encodeToString(DensityOverridesPayload(overrides))
            )
            .apply()
    }

    fun loadCustomSubstitutions(): List<CustomSubstitution> {
        val raw = prefs.getString("custom_substitutions", null) ?: return emptyList()
        return runCatching {
            json.decodeFromString<CustomSubstitutionsPayload>(raw).items
        }.getOrDefault(emptyList())
    }

    fun saveCustomSubstitutions(items: List<CustomSubstitution>) {
        prefs.edit()
            .putString(
                "custom_substitutions",
                json.encodeToString(CustomSubstitutionsPayload(items))
            )
            .apply()
    }

    fun loadCollectionCovers(): Map<String, String> {
        val raw = prefs.getString("collection_covers", null) ?: return emptyMap()
        return runCatching {
            json.decodeFromString<CollectionCoversPayload>(raw).covers
        }.getOrDefault(emptyMap())
    }

    fun saveCollectionCovers(covers: Map<String, String>) {
        prefs.edit()
            .putString(
                "collection_covers",
                json.encodeToString(CollectionCoversPayload(covers))
            )
            .apply()
    }

    fun loadRecipes(): List<Recipe> {
        if (!recipesFile.exists()) {
            saveRecipes(emptyList())
            return emptyList()
        }
        return runCatching {
            json.decodeFromString<List<Recipe>>(recipesFile.readText())
        }.getOrDefault(emptyList())
    }

    fun saveRecipes(recipes: List<Recipe>) {
        recipesFile.writeText(json.encodeToString(recipes))
    }

    fun upsertRecipe(recipe: Recipe): List<Recipe> {
        val current = loadRecipes().toMutableList()
        val idx = current.indexOfFirst { it.id == recipe.id }
        if (idx >= 0) current[idx] = recipe else current.add(0, recipe)
        saveRecipes(current)
        return current
    }

    fun toggleFavorite(recipeId: String): List<Recipe> {
        val updated = loadRecipes().map { rec ->
            if (rec.id == recipeId) rec.copy(isFavorite = !rec.isFavorite) else rec
        }
        saveRecipes(updated)
        return updated
    }

    fun updateRating(recipeId: String, rating: Int): List<Recipe> {
        val safeRating = rating.coerceIn(0, 5)
        val updated = loadRecipes().map { rec ->
            if (rec.id == recipeId) rec.copy(rating = safeRating) else rec
        }
        saveRecipes(updated)
        return updated
    }

    fun deleteRecipe(recipeId: String): List<Recipe> {
        val updated = loadRecipes().filterNot { it.id == recipeId }
        saveRecipes(updated)
        return updated
    }

    fun renameCollection(oldName: String, newName: String): List<Recipe> {
        val trimmedNew = newName.trim().removePrefix("&").trim()
        if (trimmedNew.isBlank() || oldName.equals(trimmedNew, ignoreCase = false)) {
            return loadRecipes()
        }
        val covers = loadCollectionCovers().toMutableMap()
        val oldKey = oldName.trim().lowercase()
        val newKey = trimmedNew.lowercase()
        if (oldKey in covers) {
            covers[newKey] = covers.remove(oldKey)!!
            saveCollectionCovers(covers)
        }

        val updated = loadRecipes().map { rec ->
            val currentCats = rec.effectiveCategories
            if (currentCats.any { it.equals(oldName, ignoreCase = true) }) {
                val renamedCats = currentCats
                    .map { if (it.equals(oldName, ignoreCase = true)) trimmedNew else it }
                    .distinctBy { it.lowercase() }
                rec.copy(
                    bookTitle = renamedCats.first(),
                    bookTitles = renamedCats
                )
            } else {
                rec
            }
        }
        saveRecipes(updated)
        return updated
    }

    fun mergeRecipesWithRemap(
        incoming: List<Recipe>,
        mode: ImportDuplicateMode
    ): MergeRecipesResult {
        val current = loadRecipes().toMutableList()
        var affectedCount = 0
        val idRemap = mutableMapOf<String, String>()

        incoming.forEach { rawRec ->
            val matchIdx = current.indexOfFirst { existing ->
                existing.title.trim().equals(rawRec.title.trim(), ignoreCase = true) &&
                        existing.bookTitle.trim().equals(rawRec.bookTitle.trim(), ignoreCase = true)
            }

            when {
                matchIdx < 0 -> {
                    current.add(0, rawRec)
                    idRemap[rawRec.id] = rawRec.id
                    affectedCount++
                }
                mode == ImportDuplicateMode.SKIP_DUPLICATES -> {
                    idRemap[rawRec.id] = current[matchIdx].id
                }
                mode == ImportDuplicateMode.UPDATE_EXISTING -> {
                    val existing = current[matchIdx]
                    current[matchIdx] = rawRec.copy(
                        id = existing.id,
                        imagePath = rawRec.imagePath ?: existing.imagePath,
                        isFavorite = existing.isFavorite || rawRec.isFavorite,
                        rating = if (rawRec.rating > 0) rawRec.rating else existing.rating
                    )
                    idRemap[rawRec.id] = existing.id
                    affectedCount++
                }
                mode == ImportDuplicateMode.KEEP_BOTH -> {
                    val copyId = "rec_${System.currentTimeMillis()}_${affectedCount}_copy"
                    current.add(
                        0,
                        rawRec.copy(
                            id = copyId,
                            title = "${rawRec.title} (Imported)"
                        )
                    )
                    idRemap[rawRec.id] = copyId
                    affectedCount++
                }
            }
        }

        saveRecipes(current)
        return MergeRecipesResult(
            recipes = current,
            affectedCount = affectedCount,
            idRemap = idRemap
        )
    }

    fun mergeRecipes(
        incoming: List<Recipe>,
        mode: ImportDuplicateMode
    ): Pair<List<Recipe>, Int> {
        val result = mergeRecipesWithRemap(incoming, mode)
        return result.recipes to result.affectedCount
    }

    // --- First-Class Meal Persistence ---

    fun loadMeals(): List<Meal> {
        if (!mealsFile.exists()) {
            saveMeals(emptyList())
            return emptyList()
        }
        return runCatching {
            json.decodeFromString<List<Meal>>(mealsFile.readText())
        }.getOrDefault(emptyList())
    }

    fun saveMeals(meals: List<Meal>) {
        mealsFile.writeText(json.encodeToString(meals))
    }

    fun upsertMeal(meal: Meal): List<Meal> {
        val current = loadMeals().toMutableList()
        val idx = current.indexOfFirst { it.id == meal.id }
        if (idx >= 0) current[idx] = meal else current.add(0, meal)
        saveMeals(current)
        return current
    }

    fun deleteMeal(mealId: String): List<Meal> {
        val updated = loadMeals().filterNot { it.id == mealId }
        saveMeals(updated)
        return updated
    }

    fun toggleMealFavorite(mealId: String): List<Meal> {
        val updated = loadMeals().map { meal ->
            if (meal.id == mealId) meal.copy(isFavorite = !meal.isFavorite) else meal
        }
        saveMeals(updated)
        return updated
    }

    fun mergeMeals(
        incoming: List<Meal>,
        recipeIdRemap: Map<String, String>,
        mode: ImportDuplicateMode
    ): Pair<List<Meal>, Int> {
        val current = loadMeals().toMutableList()
        var affectedCount = 0

        incoming.forEach { rawMeal ->
            val remappedSlots = rawMeal.slots.map { slot ->
                slot.copy(recipeId = recipeIdRemap[slot.recipeId] ?: slot.recipeId)
            }
            val preparedMeal = rawMeal.copy(slots = remappedSlots)

            val matchIdx = current.indexOfFirst { existing ->
                existing.name.trim().equals(preparedMeal.name.trim(), ignoreCase = true)
            }

            when {
                matchIdx < 0 -> {
                    current.add(0, preparedMeal)
                    affectedCount++
                }
                mode == ImportDuplicateMode.SKIP_DUPLICATES -> Unit
                mode == ImportDuplicateMode.UPDATE_EXISTING -> {
                    val existing = current[matchIdx]
                    current[matchIdx] = preparedMeal.copy(
                        id = existing.id,
                        isFavorite = existing.isFavorite || preparedMeal.isFavorite
                    )
                    affectedCount++
                }
                mode == ImportDuplicateMode.KEEP_BOTH -> {
                    current.add(
                        0,
                        preparedMeal.copy(
                            id = "meal_${System.currentTimeMillis()}_${affectedCount}_copy",
                            name = "${preparedMeal.name} (Imported)"
                        )
                    )
                    affectedCount++
                }
            }
        }

        saveMeals(current)
        return current to affectedCount
    }

    fun loadBrand(): BrandSkin {
        if (!brandFile.exists()) return BrandSkin()
        val loaded = runCatching {
            json.decodeFromString<BrandSkin>(brandFile.readText())
        }.getOrDefault(BrandSkin())

        // Migrate old default brand silently to ouRecipes
        val isLegacyBrand = loaded.accentPrefix == "heR" && loaded.primarySuffix == "ecipes"
        val isLegacyExt = loaded.fileExtension == ".heRecipe" || loaded.bookExtension == ".heBook" || loaded.uriScheme == "herecipe"

        return if (isLegacyBrand || isLegacyExt) {
            val migrated = loaded.copy(
                accentPrefix = if (isLegacyBrand) "ouR" else loaded.accentPrefix,
                fileExtension = if (loaded.fileExtension == ".heRecipe") ".ouRecipe" else loaded.fileExtension,
                bookExtension = if (loaded.bookExtension == ".heBook") ".ouRBook" else loaded.bookExtension,
                uriScheme = if (loaded.uriScheme == "herecipe") "ourecipe" else loaded.uriScheme
            )
            saveBrand(migrated)
            migrated
        } else {
            loaded
        }
    }

    fun saveBrand(brand: BrandSkin) {
        brandFile.writeText(json.encodeToString(brand))
    }
}
