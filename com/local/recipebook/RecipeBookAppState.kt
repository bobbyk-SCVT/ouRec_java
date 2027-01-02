/*
 * FILE MAP
 * - RecipeBookAppState: central state over LibrarySource (local DB or tempStore)
 * - Identity & lineage hooks: installId, mint/edit/fork stamps, custody-safe imports
 * - Modal & return-target hooks: ModalOwnerState, editor return-to-preview, sandbox tour
 */
package com.local.recipebook

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.local.recipebook.core.branding.BrandSkin
import com.local.recipebook.core.identity.LineageRole
import com.local.recipebook.core.identity.PrefsInstallIdentityStore
import com.local.recipebook.core.identity.ProvenanceStamp
import com.local.recipebook.core.identity.RecipeStampCodec
import com.local.recipebook.core.modal.ModalEntry
import com.local.recipebook.core.modal.ModalOwnerState
import com.local.recipebook.core.modal.ReturnTarget
import com.local.recipebook.core.modal.TourTargetId
import com.local.recipebook.core.modules.WorkspaceLayers
import com.local.recipebook.core.source.EgressPolicy
import com.local.recipebook.core.source.LibrarySource
import com.local.recipebook.core.source.SourceKind
import com.local.recipebook.core.source.TempSandboxLibrarySource
import com.local.recipebook.core.tour.TourFixtures
import com.local.recipebook.core.theme.BuiltInThemes
import com.local.recipebook.data.schema.ActiveCookingSession
import com.local.recipebook.data.schema.Meal
import com.local.recipebook.data.schema.MealCourseRole
import com.local.recipebook.data.schema.MealSlot
import com.local.recipebook.data.schema.Recipe
import com.local.recipebook.data.storage.ImportDuplicateMode
import com.local.recipebook.data.storage.LocalRecipeStore
import com.local.recipebook.data.storage.LocalRecipeStoreSourceAdapter
import com.local.recipebook.data.storage.OngoingGroceryItem
import com.local.recipebook.domain.devices.KitchenDeviceHub
import com.local.recipebook.domain.export.RecipeExporter
import com.local.recipebook.domain.export.RecipeTransferBundle
import com.local.recipebook.domain.ingest.GeminiVisionImporter
import com.local.recipebook.domain.ingest.OcrRecipeImporter
import com.local.recipebook.domain.ingest.RecipeTextParser
import com.local.recipebook.domain.ingest.WebRecipeImporter
import com.local.recipebook.domain.math.ConversionRule

private sealed class EditorReturnState {
    data class ShelfRecipePreview(
        val recipeId: String,
        val previewByShelf: Map<String, String>
    ) : EditorReturnState()

    data class ShelfMealPreview(
        val mealId: String
    ) : EditorReturnState()
}

@Stable
class RecipeBookAppState(
    val store: LocalRecipeStore,
    val deviceHub: KitchenDeviceHub,
    initialSource: LibrarySource = LocalRecipeStoreSourceAdapter(store),
    private val identityStore: PrefsInstallIdentityStore? = null
) {
    val installId: String = identityStore?.getOrCreateInstallId() ?: "inst_local_default"

    var activeSource: LibrarySource by mutableStateOf(initialSource)
        private set

    private var savedLocalSource: LibrarySource = initialSource

    val isSandboxTourActive: Boolean
        get() = activeSource.descriptor.kind == SourceKind.SANDBOX_TEMP

    var egressPolicy by mutableStateOf(EgressPolicy(includeNotes = false, redactPrivateNotes = true))
    var modalOwner by mutableStateOf(ModalOwnerState())

    var recipes by mutableStateOf(activeSource.loadRecipes())
    var meals by mutableStateOf(activeSource.loadMeals())
    var brand by mutableStateOf(store.loadBrand())
    var geminiApiKey by mutableStateOf(store.loadGeminiApiKey())
    var themeIndex by mutableIntStateOf(store.loadThemeIndex(BuiltInThemes.all.size))
    var layers by mutableStateOf(store.loadWorkspaceLayers())
    private var preTourLayersSnapshot: WorkspaceLayers? = null
    var weeklyMealPlan by mutableStateOf(store.loadWeeklyMealPlan())
    var mealReadyTimes by mutableStateOf(store.loadMealReadyTimes())
    var ongoingGroceryItems by mutableStateOf(store.loadOngoingGroceryItems())
    var checkedGroceryKeys by mutableStateOf(store.loadCheckedGroceryKeys())
    var conversionOverrides by mutableStateOf(store.loadConversionRuleOverrides())

    // Hoisted Shelf / Collection preview state
    var shelfPreviewMealId by mutableStateOf<String?>(null)
    var shelfExpandedCollectionTitle by mutableStateOf<String?>(null)
    var shelfPreviewRecipeByShelf: Map<String, String> by mutableStateOf(emptyMap())

    private var pendingEditorReturn: EditorReturnState? = null

    var activeSessions by mutableStateOf(store.loadActiveSessions())
        private set

    var activeRecipe by mutableStateOf<Recipe?>(null)
    var isCreatingNew by mutableStateOf(false)
    var editingRecipe by mutableStateOf<Recipe?>(null)

    var isCreatingNewMeal by mutableStateOf(false)
    var editingMeal by mutableStateOf<Meal?>(null)

    var showLayersSheet by mutableStateOf(false)
    var showDevicesSheet by mutableStateOf(false)
    var showMealPlannerSheet by mutableStateOf(false)
    var mealPlannerInitialTab by mutableIntStateOf(0)
    var mealPlannerExpandRunningList by mutableStateOf(false)
    var returnToMealPlanner by mutableStateOf(false)
    var showMealsSheet by mutableStateOf(false)
    var showBrandSettingsSheet by mutableStateOf(false)
    var pendingSharedIntake by mutableStateOf<com.local.recipebook.core.intake.SharedIntakePayload?>(null)
    var openAddHubTrigger by mutableStateOf(0)
    // Driven by GuidedTourOverlay during create_custom_shelf tour (tempStore only)
    var tourNewShelfDialogTrigger by mutableStateOf(0)
    var tourDismissShelfDialogTrigger by mutableStateOf(0)
    var tourSaveDemoShelfTrigger by mutableStateOf(0)
    var tourDemoShelfTitle by mutableStateOf("")
    var tourDemoShelfInclude by mutableStateOf("")
    fun openNewShelfForTour() { tourNewShelfDialogTrigger++ }
    fun dismissNewShelfForTour() { tourDismissShelfDialogTrigger++ }
    fun saveDemoShelfForTour() { tourSaveDemoShelfTrigger++ }
    var tourOpenSearchTrigger by mutableStateOf(0)
    var tourCloseSearchTrigger by mutableStateOf(0)
    fun openSearchForTour() { tourOpenSearchTrigger++ }
    fun closeSearchForTour() { tourCloseSearchTrigger++ }
    var tourSelectDemoRecipesTrigger by mutableStateOf(0)
    var tourClearSelectionTrigger by mutableStateOf(0)
    fun selectDemoRecipesForTour() { tourSelectDemoRecipesTrigger++ }
    fun clearSelectionForTour() { tourClearSelectionTrigger++ }
    var tourOpenExportTrigger by mutableStateOf(0)
    var tourCloseExportTrigger by mutableStateOf(0)
    fun openExportForTour() { tourOpenExportTrigger++ }
    fun closeExportForTour() { tourCloseExportTrigger++ }
    fun openAddHub() {
        openAddHubTrigger++
    }

    var externalImportBusyLabel by mutableStateOf<String?>(null)
    var externalImportError by mutableStateOf<String?>(null)

    var activeMeal by mutableStateOf<Meal?>(null)
    var activeMealReadyTime by mutableStateOf<String?>(null)

    val savedMeals by derivedStateOf { meals.filter { it.isSavedToLibrary } }

    val allLibraryTags by derivedStateOf {
        (recipes.flatMap { it.tags } + savedMeals.flatMap { it.tags })
            .map { it.trim().removePrefix("#").lowercase() }
            .filter { it.isNotEmpty() }
            .distinct()
            .sorted()
    }

    val allCollections by derivedStateOf {
        (recipes.flatMap { it.collections } + savedMeals.flatMap { it.collections })
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .sorted()
    }

    /** Clones current library into tempStore for side-effect-free guided tours. */
    fun enterTourSandbox(initialTarget: TourTargetId? = TourTargetId.PULLOUT_ACTION_TAB) {
        if (preTourLayersSnapshot == null) {
            preTourLayersSnapshot = layers
            layers = WorkspaceLayers.allEnabled()
        }
        if (isSandboxTourActive) return
        savedLocalSource = activeSource
        val tempStore = TempSandboxLibrarySource(
            seedRecipes = TourFixtures.mergeWithUserLibrary(recipes),
            seedMeals = meals,
            baseLabel = "Guided Sandbox Clone"
        )
        switchLibrarySource(tempStore)
        modalOwner = modalOwner.copy(
            tourStepTarget = initialTarget,
            activeModal = ModalEntry(key = "tour_sandbox", sandboxPreviewOnly = true)
        )
    }

    /** Drops tempStore and restores the authoritative local/remote source without undo logs. */
    fun exitTourSandbox() {
        preTourLayersSnapshot?.let { saved ->
            layers = saved
            preTourLayersSnapshot = null
        }
        if (!isSandboxTourActive) return
        modalOwner = modalOwner.copy(tourStepTarget = null, activeModal = null)
        switchLibrarySource(savedLocalSource)
    }

    fun switchLibrarySource(nextSource: LibrarySource) {
        activeSource = nextSource
        recipes = nextSource.loadRecipes()
        meals = nextSource.loadMeals()
        egressPolicy = if (nextSource.descriptor.kind == SourceKind.SANDBOX_TEMP) {
            egressPolicy.copy(allowRemoteEgress = false, allowCalendarWrite = false)
        } else {
            egressPolicy.copy(allowRemoteEgress = true)
        }
    }

    fun restoreInstallId(previousId: String): Result<String> {
        val store = identityStore ?: return Result.failure(IllegalStateException("Identity store unavailable"))
        return store.restoreInstallId(previousId)
    }

    private fun ensureStampForSave(recipe: Recipe, existing: Recipe?): ProvenanceStamp {
        val currentStamp = recipe.provenance ?: existing?.provenance
        return when {
            currentStamp == null -> RecipeStampCodec.mintInitialStamp(
                installId = installId,
                role = LineageRole.AUTHORED,
                existingBaseId = recipe.id
            )
            existing == null -> RecipeStampCodec.touchCustody(currentStamp, installId)
            else -> RecipeStampCodec.bumpEditStamp(currentStamp, installId)
        }
    }

    fun openRunningListShortcut() {
        mealPlannerInitialTab = 1
        mealPlannerExpandRunningList = true
        showMealPlannerSheet = true
    }

    fun openRecipeFromPlanner(recipe: Recipe) {
        returnToMealPlanner = true
        showMealPlannerSheet = false
        activeMeal = null
        activeMealReadyTime = null
        modalOwner = modalOwner.copy(
            activeModal = ModalEntry("recipe_cook", returnTarget = ReturnTarget.MealPlanner)
        )
        activeRecipe = recipe
    }

    fun openMealFromPlanner(meal: Meal, readyTimeIso: String? = null) {
        returnToMealPlanner = true
        showMealPlannerSheet = false
        activeRecipe = null
        activeMealReadyTime = readyTimeIso
        modalOwner = modalOwner.copy(
            activeModal = ModalEntry("meal_cook", returnTarget = ReturnTarget.MealPlanner)
        )
        activeMeal = meal
    }

    fun closeActiveCookingScreen() {
        activeRecipe = null
        activeMeal = null
        activeMealReadyTime = null
        modalOwner = modalOwner.copy(activeModal = null)
        if (returnToMealPlanner) {
            returnToMealPlanner = false
            showMealPlannerSheet = true
        }
    }

    fun markCookingActive(
        id: String,
        title: String,
        isMeal: Boolean,
        currentStepIndex: Int,
        totalSteps: Int,
        runningTimerCount: Int = 0,
        completedStepIds: Set<String> = activeSessions[id]?.completedStepIds ?: emptySet()
    ) {
        val existing = activeSessions[id]
        val updated = activeSessions + (
                id to ActiveCookingSession(
                    id = id,
                    title = title,
                    isMeal = isMeal,
                    currentStepIndex = currentStepIndex,
                    totalSteps = totalSteps,
                    startedAtEpochMs = existing?.startedAtEpochMs ?: System.currentTimeMillis(),
                    lastTouchedEpochMs = System.currentTimeMillis(),
                    runningTimerCount = runningTimerCount,
                    completedStepIds = completedStepIds
                )
                )
        activeSessions = updated
        if (!isSandboxTourActive) store.saveActiveSessions(updated)
    }

    fun finishCookingSession(id: String) {
        val updated = activeSessions - id
        activeSessions = updated
        if (!isSandboxTourActive) store.saveActiveSessions(updated)
    }

    fun selectTheme(index: Int) {
        val safeIndex = index.coerceIn(0, BuiltInThemes.all.lastIndex)
        themeIndex = safeIndex
        if (!isSandboxTourActive) store.saveThemeIndex(safeIndex)
    }

    fun saveBrand(updated: BrandSkin) {
        brand = updated
        if (!isSandboxTourActive) store.saveBrand(updated)
    }

    fun saveGeminiApiKey(key: String) {
        store.saveGeminiApiKey(key)
        geminiApiKey = store.loadGeminiApiKey()
    }

    fun updateLayers(updated: WorkspaceLayers) {
        layers = updated
        if (!isSandboxTourActive) store.saveWorkspaceLayers(updated)
    }

    fun updateMealPlan(updated: Map<String, List<String>>) {
        weeklyMealPlan = updated
        if (!isSandboxTourActive) {
            store.saveWeeklyMealPlan(updated)
            cleanupOrphanedAdHocMeals(updated)
        }
    }

    private fun cleanupOrphanedAdHocMeals(plan: Map<String, List<String>>) {
        val referencedIds = plan.values.flatten().toSet()
        val hasOrphans = meals.any { !it.isSavedToLibrary && it.id !in referencedIds }
        if (hasOrphans) {
            val cleaned = meals.filter { it.isSavedToLibrary || it.id in referencedIds }
            meals = cleaned
            activeSource.saveMeals(cleaned)
        }
    }

    fun promoteMealToLibrary(mealId: String, newName: String) {
        val trimmed = newName.trim()
        val updated = meals.map { meal ->
            if (meal.id == mealId) {
                meal.copy(name = trimmed.ifBlank { meal.name }, isSavedToLibrary = true)
            } else meal
        }
        meals = updated
        activeSource.saveMeals(updated)
    }

    fun saveMealNoClose(meal: Meal) {
        meals = activeSource.upsertMeal(meal)
    }

    fun updateMealReadyTimes(updated: Map<String, String>) {
        mealReadyTimes = updated
        if (!isSandboxTourActive) store.saveMealReadyTimes(updated)
    }

    fun updateOngoingGroceryItems(updated: List<OngoingGroceryItem>) {
        ongoingGroceryItems = updated
        if (!isSandboxTourActive) store.saveOngoingGroceryItems(updated)
    }

    fun updateCheckedGroceryKeys(updated: Set<String>) {
        checkedGroceryKeys = updated
        if (!isSandboxTourActive) store.saveCheckedGroceryKeys(updated)
    }

    fun startNewMeal() {
        showMealsSheet = false
        showMealPlannerSheet = false
        returnToMealPlanner = false
        pendingEditorReturn = null
        editingMeal = null
        isCreatingNewMeal = true
    }

    fun editMeal(meal: Meal) {
        showMealsSheet = false
        showMealPlannerSheet = false
        returnToMealPlanner = false
        pendingEditorReturn = null
        editingMeal = meal
        isCreatingNewMeal = false
    }

    fun editMealFromShelfPreview(meal: Meal) {
        showMealsSheet = false
        showMealPlannerSheet = false
        returnToMealPlanner = false
        pendingEditorReturn = EditorReturnState.ShelfMealPreview(meal.id)
        shelfPreviewMealId = null
        editingMeal = meal
        isCreatingNewMeal = false
    }

    fun closeMealEditor() {
        val returnTarget = pendingEditorReturn
        pendingEditorReturn = null
        isCreatingNewMeal = false
        editingMeal = null
        if (returnTarget is EditorReturnState.ShelfMealPreview) {
            if (meals.any { it.id == returnTarget.mealId }) {
                shelfPreviewMealId = returnTarget.mealId
            }
        }
    }

    fun saveMeal(meal: Meal) {
        val existing = meals.firstOrNull { it.id == meal.id }
        val profileLabel = identityStore?.loadUserProfile()?.labelOrFallback
        val stamped = meal.copy(
            createdBy = meal.createdBy ?: existing?.createdBy ?: profileLabel,
            lastEditedBy = profileLabel ?: meal.lastEditedBy,
            updatedAtEpochMs = System.currentTimeMillis()
        )
        meals = activeSource.upsertMeal(stamped)
        closeMealEditor()
    }

    fun deleteMeal(mealId: String) {
        meals = activeSource.deleteMeal(mealId)
        if (!isSandboxTourActive) onRecordDeletedTombstone?.invoke(mealId)
        finishCookingSession(mealId)
        if (activeMeal?.id == mealId) {
            activeMeal = null
            activeMealReadyTime = null
        }
        if (pendingEditorReturn is EditorReturnState.ShelfMealPreview &&
            (pendingEditorReturn as EditorReturnState.ShelfMealPreview).mealId == mealId
        ) {
            pendingEditorReturn = null
        }
        closeMealEditor()
    }

    fun toggleMealFavorite(mealId: String) {
        val updated = meals.map { if (it.id == mealId) it.copy(isFavorite = !it.isFavorite) else it }
        meals = updated
        activeSource.saveMeals(updated)
    }

    fun saveConversionOverride(rule: ConversionRule) {
        val updated = conversionOverrides + (rule.id to rule)
        conversionOverrides = updated
        if (!isSandboxTourActive) store.saveConversionRuleOverrides(updated)
    }

    fun resetConversionOverride(ruleId: String) {
        val updated = conversionOverrides - ruleId
        conversionOverrides = updated
        if (!isSandboxTourActive) store.saveConversionRuleOverrides(updated)
    }

    fun startNewRecipe() {
        pendingEditorReturn = null
        editingRecipe = null
        isCreatingNew = true
    }

    fun editRecipeFromShelfPreview(recipe: Recipe) {
        if (shelfPreviewRecipeByShelf.isNotEmpty()) {
            pendingEditorReturn = EditorReturnState.ShelfRecipePreview(
                recipeId = recipe.id,
                previewByShelf = shelfPreviewRecipeByShelf
            )
            shelfPreviewRecipeByShelf = emptyMap()
        } else {
            pendingEditorReturn = null
        }
        editingRecipe = recipe
        isCreatingNew = false
    }

    /** Explicit fork: mints a fresh baseID under installId while preserving forkedFromBaseId. */
    fun duplicateRecipe(source: Recipe) {
        val sourceStamp = source.provenance ?: RecipeStampCodec.mintInitialStamp(
            installId = installId,
            role = LineageRole.IMPORTED,
            existingBaseId = source.id
        )
        val forkedStamp = RecipeStampCodec.forkStamp(sourceStamp, installId)
        pendingEditorReturn = null
        editingRecipe = source.copy(
            id = forkedStamp.baseId,
            title = "${source.title} (Fork)",
            provenance = forkedStamp
        )
        isCreatingNew = true
    }

    fun saveRecipe(saved: Recipe) {
        val existing = recipes.firstOrNull { it.id == saved.id }
        val profileLabel = identityStore?.loadUserProfile()?.labelOrFallback
        val stamped = saved.copy(
            provenance = ensureStampForSave(saved, existing),
            createdBy = saved.createdBy ?: existing?.createdBy ?: profileLabel,
            lastEditedBy = profileLabel ?: saved.lastEditedBy,
            updatedAtEpochMs = System.currentTimeMillis()
        )
        recipes = activeSource.upsertRecipe(stamped)
        if (activeRecipe?.id == stamped.id) activeRecipe = stamped
        closeEditor()
    }

    fun saveRecipeWithMeals(
        saved: Recipe,
        assignedMeals: List<Pair<String, MealCourseRole>>
    ) {
        val existing = recipes.firstOrNull { it.id == saved.id }
        val stamped = saved.copy(provenance = ensureStampForSave(saved, existing))
        recipes = activeSource.upsertRecipe(stamped)

        val desiredByLowerName = assignedMeals.associate { (name, role) ->
            val clean = name.trim().removePrefix("@").trim()
            clean.lowercase() to (clean to role)
        }

        val currentMeals = activeSource.loadMeals().toMutableList()
        val matchedLowerNames = mutableSetOf<String>()

        for (i in currentMeals.indices) {
            val meal = currentMeals[i]
            val key = meal.name.trim().lowercase()
            val desired = desiredByLowerName[key]
            if (desired != null && meal.isSavedToLibrary) {
                matchedLowerNames.add(key)
                val updatedSlots = meal.slots.filterNot { it.recipeId == stamped.id } +
                        MealSlot(recipeId = stamped.id, role = desired.second)
                currentMeals[i] = meal.copy(slots = updatedSlots)
            } else if (meal.isSavedToLibrary && meal.slots.any { it.recipeId == stamped.id }) {
                currentMeals[i] = meal.copy(slots = meal.slots.filterNot { it.recipeId == stamped.id })
            }
        }

        val now = System.currentTimeMillis()
        var newIdx = 0
        desiredByLowerName.forEach { (lowerKey, pair) ->
            if (lowerKey !in matchedLowerNames && pair.first.isNotEmpty()) {
                currentMeals.add(
                    0,
                    Meal(
                        id = "meal_${now}_${newIdx++}",
                        name = pair.first,
                        slots = listOf(MealSlot(recipeId = stamped.id, role = pair.second)),
                        isSavedToLibrary = true
                    )
                )
            }
        }

        activeSource.saveMeals(currentMeals)
        meals = currentMeals

        if (activeRecipe?.id == stamped.id) activeRecipe = stamped
        closeEditor()
    }

    var onRecordDeletedTombstone: ((String) -> Unit)? = null

    fun deleteRecipe(deleteId: String) {
        recipes = activeSource.deleteRecipe(deleteId)
        if (!isSandboxTourActive) onRecordDeletedTombstone?.invoke(deleteId)
        finishCookingSession(deleteId)
        if (activeRecipe?.id == deleteId) activeRecipe = null
        if (pendingEditorReturn is EditorReturnState.ShelfRecipePreview &&
            (pendingEditorReturn as EditorReturnState.ShelfRecipePreview).recipeId == deleteId
        ) {
            pendingEditorReturn = null
        }
        closeEditor()
    }

    fun closeEditor() {
        val returnTarget = pendingEditorReturn
        pendingEditorReturn = null
        isCreatingNew = false
        editingRecipe = null
        if (returnTarget is EditorReturnState.ShelfRecipePreview) {
            if (recipes.any { it.id == returnTarget.recipeId }) {
                shelfPreviewRecipeByShelf = returnTarget.previewByShelf
            }
        }
    }

    fun toggleFavorite(recipeId: String) {
        val updated = recipes.map { if (it.id == recipeId) it.copy(isFavorite = !it.isFavorite) else it }
        recipes = updated
        activeSource.saveRecipes(updated)
    }
    /** Updates recipe notes immediately without bumping core provenance/versioning. */
    fun updateRecipeNotes(recipeId: String, notes: List<com.local.recipebook.data.schema.RecipeNote>) {
        val updated = recipes.map { if (it.id == recipeId) it.copy(notes = notes) else it }
        recipes = updated
        activeSource.saveRecipes(updated)
        if (activeRecipe?.id == recipeId) {
            activeRecipe = activeRecipe?.copy(notes = notes)
        }
    }
    fun updateRating(recipeId: String, stars: Int) {
        val safe = stars.coerceIn(0, 5)
        val updated = recipes.map { if (it.id == recipeId) it.copy(rating = safe) else it }
        recipes = updated
        activeSource.saveRecipes(updated)
    }

    fun renameCollection(oldName: String, newName: String) {
        recipes = activeSource.renameCollection(oldName, newName)
    }

    private fun splitBulkInput(raw: String, prefix: String, lowercase: Boolean = false): List<String> =
        raw.split(",")
            .map { part ->
                val cleaned = part.trim().removePrefix(prefix).trim()
                if (lowercase) cleaned.lowercase() else cleaned
            }
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase() }

    fun bulkAddToMeal(recipeIds: Set<String>, rawMealNames: String) {
        val mealNames = splitBulkInput(rawMealNames, prefix = "@")
        if (mealNames.isEmpty() || recipeIds.isEmpty()) return

        val currentMeals = activeSource.loadMeals().toMutableList()
        var nowOffset = 0L

        mealNames.forEach { mealName ->
            val targetKey = mealName.lowercase()
            val existingIdx = currentMeals.indexOfFirst {
                it.isSavedToLibrary && it.name.trim().lowercase() == targetKey
            }
            if (existingIdx >= 0) {
                val meal = currentMeals[existingIdx]
                val existingIds = meal.slots.map { it.recipeId }.toSet()
                val newSlots = recipeIds.filterNot { it in existingIds }
                    .map { MealSlot(recipeId = it, role = MealCourseRole.SIDE) }
                if (newSlots.isNotEmpty()) currentMeals[existingIdx] = meal.copy(slots = meal.slots + newSlots)
            } else {
                val newSlots = recipeIds.map { MealSlot(recipeId = it, role = MealCourseRole.MAIN) }
                currentMeals.add(
                    0,
                    Meal(
                        id = "meal_${System.currentTimeMillis() + nowOffset++}",
                        name = mealName,
                        slots = newSlots,
                        isSavedToLibrary = true
                    )
                )
            }
        }
        activeSource.saveMeals(currentMeals)
        meals = currentMeals
    }

    fun bulkRemoveFromMeal(recipeIds: Set<String>, rawMealName: String) {
        val mealName = rawMealName.trim().removePrefix("@").trim()
        if (mealName.isEmpty() || recipeIds.isEmpty()) return
        val targetKey = mealName.lowercase()
        val updatedMeals = meals.map { meal ->
            if (meal.isSavedToLibrary && meal.name.trim().lowercase() == targetKey) {
                meal.copy(slots = meal.slots.filterNot { it.recipeId in recipeIds })
            } else meal
        }
        activeSource.saveMeals(updatedMeals)
        meals = updatedMeals
    }

    fun bulkAddCategory(recipeIds: Set<String>, mealIds: Set<String>, rawCategories: String) {
        val categories = splitBulkInput(rawCategories, prefix = "&")
        if (categories.isEmpty()) return
        if (recipeIds.isNotEmpty()) {
            val updated = recipes.map { rec ->
                if (rec.id in recipeIds) {
                    val toAdd = categories.filter { cat -> rec.collections.none { it.equals(cat, ignoreCase = true) } }
                    if (toAdd.isNotEmpty()) rec.copy(bookTitles = (rec.collections + toAdd).distinct()) else rec
                } else rec
            }
            recipes = updated
            activeSource.saveRecipes(updated)
        }
        if (mealIds.isNotEmpty()) {
            val updated = meals.map { meal ->
                if (meal.id in mealIds) {
                    val toAdd = categories.filter { cat -> meal.collections.none { it.equals(cat, ignoreCase = true) } }
                    if (toAdd.isNotEmpty()) meal.copy(bookTitles = (meal.collections + toAdd).distinct()) else meal
                } else meal
            }
            meals = updated
            activeSource.saveMeals(updated)
        }
    }

    fun bulkRemoveCategory(recipeIds: Set<String>, mealIds: Set<String>, rawCategory: String) {
        val category = rawCategory.trim().removePrefix("&").trim()
        if (category.isEmpty()) return
        if (recipeIds.isNotEmpty()) {
            val updated = recipes.map { rec ->
                if (rec.id in recipeIds) rec.copy(bookTitles = rec.collections.filterNot { it.equals(category, ignoreCase = true) }) else rec
            }
            recipes = updated
            activeSource.saveRecipes(updated)
        }
        if (mealIds.isNotEmpty()) {
            val updated = meals.map { meal ->
                if (meal.id in mealIds) meal.copy(bookTitles = meal.collections.filterNot { it.equals(category, ignoreCase = true) }) else meal
            }
            meals = updated
            activeSource.saveMeals(updated)
        }
    }

    fun bulkAddTag(recipeIds: Set<String>, mealIds: Set<String>, rawTags: String) {
        val tags = splitBulkInput(rawTags, prefix = "#", lowercase = true)
        if (tags.isEmpty()) return
        if (recipeIds.isNotEmpty()) {
            val updated = recipes.map { rec ->
                if (rec.id in recipeIds) {
                    val existingLower = rec.tags.map { it.trim().removePrefix("#").lowercase() }.toSet()
                    val toAdd = tags.filterNot { it in existingLower }
                    if (toAdd.isNotEmpty()) rec.copy(tags = rec.tags + toAdd) else rec
                } else rec
            }
            recipes = updated
            activeSource.saveRecipes(updated)
        }
        if (mealIds.isNotEmpty()) {
            val updated = meals.map { meal ->
                if (meal.id in mealIds) {
                    val existingLower = meal.tags.map { it.trim().removePrefix("#").lowercase() }.toSet()
                    val toAdd = tags.filterNot { it in existingLower }
                    if (toAdd.isNotEmpty()) meal.copy(tags = meal.tags + toAdd) else meal
                } else meal
            }
            meals = updated
            activeSource.saveMeals(updated)
        }
    }

    fun bulkRemoveTag(recipeIds: Set<String>, mealIds: Set<String>, rawTag: String) {
        val tag = rawTag.trim().removePrefix("#").lowercase()
        if (tag.isEmpty()) return
        if (recipeIds.isNotEmpty()) {
            val updated = recipes.map { rec ->
                if (rec.id in recipeIds) rec.copy(tags = rec.tags.filterNot { it.trim().removePrefix("#").equals(tag, ignoreCase = true) }) else rec
            }
            recipes = updated
            activeSource.saveRecipes(updated)
        }
        if (mealIds.isNotEmpty()) {
            val updated = meals.map { meal ->
                if (meal.id in mealIds) meal.copy(tags = meal.tags.filterNot { it.trim().removePrefix("#").equals(tag, ignoreCase = true) }) else meal
            }
            meals = updated
            activeSource.saveMeals(updated)
        }
    }

    fun bulkSetFavorite(recipeIds: Set<String>, mealIds: Set<String>, isFavorite: Boolean) {
        if (recipeIds.isNotEmpty()) {
            val updated = recipes.map { if (it.id in recipeIds) it.copy(isFavorite = isFavorite) else it }
            recipes = updated
            activeSource.saveRecipes(updated)
        }
        if (mealIds.isNotEmpty()) {
            val updated = meals.map { if (it.id in mealIds) it.copy(isFavorite = isFavorite) else it }
            meals = updated
            activeSource.saveMeals(updated)
        }
    }

    fun bulkSetShareWithGuests(recipeIds: Set<String>, mealIds: Set<String>, shareWithGuests: Boolean) {
        val now = System.currentTimeMillis()
        if (recipeIds.isNotEmpty()) {
            val updated = recipes.map {
                if (it.id in recipeIds) it.copy(shareWithGuests = shareWithGuests, updatedAtEpochMs = now) else it
            }
            recipes = updated
            activeSource.saveRecipes(updated)
        }
        if (mealIds.isNotEmpty()) {
            val updated = meals.map {
                if (it.id in mealIds) it.copy(shareWithGuests = shareWithGuests, updatedAtEpochMs = now) else it
            }
            meals = updated
            activeSource.saveMeals(updated)
        }
    }

    fun bulkRate(recipeIds: Set<String>, mealIds: Set<String>, stars: Int) {
        val safe = stars.coerceIn(1, 5)
        if (recipeIds.isNotEmpty()) {
            val updated = recipes.map { if (it.id in recipeIds) it.copy(rating = safe) else it }
            recipes = updated
            activeSource.saveRecipes(updated)
        }
    }

    fun bulkDelete(recipeIds: Set<String>, mealIds: Set<String>) {
        if (recipeIds.isNotEmpty()) {
            recipeIds.forEach { id -> recipes = activeSource.deleteRecipe(id); finishCookingSession(id) }
            if (activeRecipe?.id in recipeIds) activeRecipe = null
        }
        if (mealIds.isNotEmpty()) {
            mealIds.forEach { id -> meals = activeSource.deleteMeal(id); finishCookingSession(id) }
            if (activeMeal?.id in mealIds) { activeMeal = null; activeMealReadyTime = null }
        }
        val removed = recipeIds + mealIds
        if (removed.isNotEmpty()) {
            val updatedPlan = weeklyMealPlan.mapValues { (_, ids) -> ids.filterNot { it in removed } }.filterValues { it.isNotEmpty() }
            if (updatedPlan != weeklyMealPlan) updateMealPlan(updatedPlan)
        }
    }

    fun openRawTextImport(raw: String) {
        val parsed = RecipeTextParser.parseRawText(raw)
        val stamped = parsed.provenance ?: RecipeStampCodec.mintInitialStamp(installId, LineageRole.AUTHORED, parsed.id)
        pendingEditorReturn = null
        editingRecipe = parsed.copy(provenance = stamped)
        isCreatingNew = true
    }

    fun openParsedRecipeDraft(draft: Recipe) {
        val stamped = draft.provenance ?: RecipeStampCodec.mintInitialStamp(installId, LineageRole.IMPORTED, draft.id)
        pendingEditorReturn = null
        editingRecipe = draft.copy(provenance = RecipeStampCodec.touchCustody(stamped, installId))
        isCreatingNew = true
    }

    fun importRecipeBundle(importedList: List<Recipe>, duplicateMode: ImportDuplicateMode) {
        val custodyTagged = importedList.map { rec ->
            val stamp = rec.provenance ?: RecipeStampCodec.mintInitialStamp(installId, LineageRole.IMPORTED, rec.id)
            rec.copy(provenance = RecipeStampCodec.touchCustody(stamp, installId))
        }
        val res = activeSource.mergeRecipesWithRemap(custodyTagged, duplicateMode)
        recipes = res.recipes
        externalImportError = if (res.affectedCount == 0) {
            "All recipes in that file were already in your library."
        } else {
            "Imported ${res.affectedCount} recipe(s) into your library."
        }
    }

    fun importPackBundle(bundle: RecipeTransferBundle, duplicateMode: ImportDuplicateMode) {
        val custodyRecipes = bundle.recipes.map { rec ->
            val stamp = rec.provenance ?: RecipeStampCodec.mintInitialStamp(installId, LineageRole.IMPORTED, rec.id)
            rec.copy(provenance = RecipeStampCodec.touchCustody(stamp, installId))
        }
        val recResult = activeSource.mergeRecipesWithRemap(custodyRecipes, duplicateMode)
        recipes = recResult.recipes

        val mealCount = if (bundle.meals.isNotEmpty()) {
            val currentMeals = activeSource.loadMeals().toMutableList()
            var affected = 0
            bundle.meals.forEach { rawMeal ->
                val remapped = rawMeal.copy(slots = rawMeal.slots.map { it.copy(recipeId = recResult.idRemap[it.recipeId] ?: it.recipeId) })
                val idx = currentMeals.indexOfFirst { it.id == remapped.id || it.name.equals(remapped.name, ignoreCase = true) }
                if (idx < 0) { currentMeals.add(0, remapped); affected++ }
                else if (duplicateMode == ImportDuplicateMode.UPDATE_EXISTING) { currentMeals[idx] = remapped; affected++ }
            }
            activeSource.saveMeals(currentMeals)
            meals = currentMeals
            affected
        } else 0

        externalImportError = when {
            recResult.affectedCount == 0 && mealCount == 0 -> "Everything in that file was already in your library."
            mealCount > 0 -> "Imported ${recResult.affectedCount} recipe(s) and $mealCount meal(s)."
            else -> "Imported ${recResult.affectedCount} recipe(s) into your library."
        }
    }

    suspend fun handleIncomingSharedText(context: Context, sharedPayload: String) {
        val detectedUrl = WebRecipeImporter.extractFirstUrl(sharedPayload)
        if (detectedUrl != null) {
            externalImportBusyLabel = "Fetching Web Recipe..."
            externalImportError = null
            WebRecipeImporter.importFromUrl(detectedUrl, context) { externalImportBusyLabel = it }
                .onSuccess { openParsedRecipeDraft(it); activeRecipe = null }
                .onFailure { externalImportError = it.message ?: "Could not extract recipe from webpage." }
            externalImportBusyLabel = null
        } else {
            openRawTextImport(sharedPayload)
            activeRecipe = null
        }
    }

    suspend fun handleIncomingSharedImage(context: Context, imageUri: Uri) {
        externalImportBusyLabel = if (geminiApiKey.isNotBlank()) "Reading Handwriting..." else "Scanning Image..."
        externalImportError = null
        val result = if (geminiApiKey.isNotBlank()) {
            GeminiVisionImporter.importHandwritingFromUri(context, imageUri, geminiApiKey, allLibraryTags) { externalImportBusyLabel = it }
        } else {
            OcrRecipeImporter.importFromUri(context, imageUri) { externalImportBusyLabel = it }
        }
        result.onSuccess { openParsedRecipeDraft(it); activeRecipe = null }
            .onFailure { externalImportError = it.message ?: "Could not extract recipe from shared image." }
        externalImportBusyLabel = null
    }

    suspend fun handleIncomingBundle(context: Context, bundleUri: Uri) {
        externalImportBusyLabel = "Importing Recipe Pack..."
        externalImportError = null
        RecipeExporter.importBundleFromUri(context, bundleUri)
            .onSuccess { bundle ->
                importPackBundle(bundle, ImportDuplicateMode.UPDATE_EXISTING)
                activeRecipe = if (bundle.recipes.size == 1 && bundle.meals.isEmpty()) {
                    recipes.find { it.title.equals(bundle.recipes.first().title, ignoreCase = true) }
                } else null
                closeEditor()
                closeMealEditor()
                if (bundle.meals.isNotEmpty()) showMealsSheet = true
            }
            .onFailure { externalImportError = it.message ?: "Could not import recipe bundle file." }
        externalImportBusyLabel = null
    }
}

@Composable
fun rememberRecipeBookAppState(context: Context): RecipeBookAppState {
    val appContext = context.applicationContext
    val store = remember { LocalRecipeStore(appContext) }
    val identityStore = remember { PrefsInstallIdentityStore(appContext) }
    val source = remember { LocalRecipeStoreSourceAdapter(store) }
    val deviceHub = remember { KitchenDeviceHub(appContext) }
    DisposableEffect(Unit) { onDispose { deviceHub.release() } }
    return remember(store, identityStore, source, deviceHub) {
        RecipeBookAppState(
            store = store,
            deviceHub = deviceHub,
            initialSource = source,
            identityStore = identityStore
        ).apply {
            onRecordDeletedTombstone = { id ->
                com.local.recipebook.data.storage.SafFolderSyncProvider.recordDeletedTombstone(appContext, id)
            }
        }
    }
}
