/*
 * ARCH CONTRACT — BooksModalHost
 * Role: Extracted dialog/sheet host for BooksScreen covering shelves, filters, scan queue inbox, export, and unified import sheets.
 * Owns: Dialog/sheet visibility wiring from BooksModalHostData to BooksModalHostCallbacks.
 * Does NOT own: Library state persistence (LocalRecipeStore) or queue worker execution (BookScanQueueRunner).
 * Depends on: ui.library.ImportCookbookDialog, ui.library.ScanReviewInboxDialog, ui.library.ImportActionSheet, ui.library.LibraryExportSheet
 * Invariant: Unified photo/doc scanning routes through ImportCookbookDialog -> BookScanQueueRunner -> ScanReviewInboxDialog.
 */
/*
 * FILE MAP
 * - BooksModalHostData & BooksModalHostCallbacks: internal state/action contracts
 * - BooksModalHost: extracted dialog/sheet owner + real bulk-organize appliedItems + onSaveRecipeNotes
 *   + egressPolicy defaults forwarded to LibraryExportSheet
 */
package com.local.recipebook.ui.library

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.local.recipebook.core.branding.BrandSkin
import com.local.recipebook.core.modules.WorkspaceLayers
import com.local.recipebook.core.theme.LocalThemeTokens
import com.local.recipebook.data.schema.ActiveCookingSession
import com.local.recipebook.data.schema.Meal
import com.local.recipebook.data.schema.Recipe
import com.local.recipebook.data.schema.RecipeNote
import com.local.recipebook.data.storage.CustomSubstitution
import com.local.recipebook.data.storage.ImportDuplicateMode
import com.local.recipebook.data.storage.LibraryViewMode
import com.local.recipebook.data.storage.ScanQueueItem
import com.local.recipebook.data.storage.ScanQueueStatus
import com.local.recipebook.data.storage.SmartShelf
import com.local.recipebook.domain.math.ConversionRule
import com.local.recipebook.ui.cooking.CookingUtilityDrawer
import com.local.recipebook.ui.shared.KeystoneCropDialog
import com.local.recipebook.ui.shared.NutritionDetailDialog
import com.local.recipebook.ui.shared.NutritionSnapshot

internal data class BooksModalHostData(
    val brand: BrandSkin,
    val layers: WorkspaceLayers,
    val viewMode: LibraryViewMode,
    val isSelectionMode: Boolean,
    val recipes: List<Recipe>,
    val meals: List<Meal>,
    val recipesById: Map<String, Recipe>,
    val smartShelves: List<SmartShelf>,
    val availableCategories: List<String>,
    val availableMealNames: List<String>,
    val availableLibraryTags: List<String>,
    val organizingCollection: Pair<String, List<Recipe>>?,
    val previewMealId: String?,
    val previewRecipeByShelf: Map<String, String>,
    val showNewShelfDialog: Boolean,
    val tourDemoShelfTitle: String = "",
    val tourDemoShelfInclude: String = "",
    val editingShelf: SmartShelf?,
    val pendingDeleteShelf: SmartShelf?,
    val showFilterSheet: Boolean,
    val includeQuery: String,
    val excludeQuery: String,
    val favoritesOnlyFilter: Boolean,
    val filteredCount: Int,
    val showPinShelfDialog: Boolean,
    val draftShelfTitle: String,
    val showScanInbox: Boolean,
    val scanQueueItems: List<ScanQueueItem>,
    val pendingKeystoneRequest: Pair<Uri, KeystoneTarget>?,
    val coverTargetCollection: String?,
    val showQueueBookTitleDialog: Boolean,
    val draftQueueBookTitle: String,
    val pendingBulkCoverPath: String?,
    val queuedPageCount: Int,
    val queuedDocBlockCount: Int,
    val pendingBatchTags: List<String>,
    val pendingBatchCategories: List<String>,
    val pendingBatchMeals: List<String>,
    val showDiscardCookbookConfirm: Boolean,
    val showCoverSourceDialog: Boolean,
    val activeBulkMode: BulkEditMode?,
    val selectedRecipeIds: Set<String>,
    val selectedMealIds: Set<String>,
    val showBulkDeleteConfirm: Boolean,
    val inspectedNutrition: NutritionSnapshot?,
    val showUtilityDrawer: Boolean,
    val densityOverrides: Map<String, Double>,
    val conversionOverrides: Map<String, ConversionRule>,
    val customSubstitutions: List<CustomSubstitution>,
    val activeRecipeQr: Pair<Recipe, Bitmap>?,
    val multiPageUris: List<Uri>,
    val multiPageUseAi: Boolean,
    val geminiApiKey: String,
    val renamingCollectionName: String?,
    val draftCollectionRename: String,
    val pendingDuplicateImport: Pair<List<Recipe>, Int>?,
    val showExportSheet: Boolean,
    val exportFocusRecipe: Recipe?,
    val defaultIncludeNotesInExport: Boolean = false,
    val defaultRedactPrivateNotesInExport: Boolean = true,
    val showActionSheet: Boolean,
    val showClonePicker: Boolean,
    val showUrlImport: Boolean,
    val draftUrlText: String,
    val showApiKeyDialog: Boolean,
    val draftApiKey: String,
    val showPasteImport: Boolean,
    val rawImportText: String,
    val pendingDismissSession: ActiveCookingSession?,
    val discardConfirmMessage: String?
)

internal data class BooksModalHostCallbacks(
    val onDismissOrganizeCollection: () -> Unit,
    val onUpsertShelf: (SmartShelf) -> Unit,
    val onDeleteShelf: (String) -> Unit,
    val onDismissNewShelf: () -> Unit,
    val onDismissEditingShelf: () -> Unit,
    val onDismissDeleteShelf: () -> Unit,
    val onBulkAddTag: (Set<String>, Set<String>, String) -> Unit,
    val onBulkRemoveTag: (Set<String>, Set<String>, String) -> Unit,
    val onBulkAddCategory: (Set<String>, Set<String>, String) -> Unit,
    val onBulkRemoveCategory: (Set<String>, Set<String>, String) -> Unit,
    val onBulkAddToMeal: (Set<String>, String) -> Unit,
    val onBulkRemoveFromMeal: (Set<String>, String) -> Unit,
    val onBulkRate: (Set<String>, Set<String>, Int) -> Unit,
    val onBulkDelete: (Set<String>, Set<String>) -> Unit,
    val onClearSelection: () -> Unit,
    val onPreviewMealIdChange: (String?) -> Unit,
    val onPreviewRecipeByShelfChange: (Map<String, String>) -> Unit,
    val onSelectRecipe: (Recipe) -> Unit,
    val onEditRecipe: (Recipe) -> Unit,
    val onToggleFavorite: (String) -> Unit,
    val onRateRecipe: (String, Int) -> Unit,
    val onSaveRecipeNotes: (String, List<RecipeNote>) -> Unit = { _, _ -> },
    val onOpenExportForRecipe: (Recipe) -> Unit,
    val onInspectNutrition: (NutritionSnapshot) -> Unit,
    val onDismissNutrition: () -> Unit,
    val onEditMeal: (Meal) -> Unit,
    val onShareMeal: (Meal) -> Unit,
    val onCookMeal: (Meal) -> Unit,
    val onToggleMealFavorite: (String) -> Unit,
    val onUpdateMeal: (Meal) -> Unit,
    val onOpenMealPlanner: () -> Unit,
    val onOpenRunningList: () -> Unit,
    val onIncludeQueryChange: (String) -> Unit,
    val onExcludeQueryChange: (String) -> Unit,
    val onFavoritesOnlyChange: (Boolean) -> Unit,
    val onResetFilters: () -> Unit,
    val onDismissFilterSheet: () -> Unit,
    val onOpenPinShelfFromFilter: () -> Unit,
    val onDraftShelfTitleChange: (String) -> Unit,
    val onDismissPinShelf: () -> Unit,
    val onDismissScanInbox: () -> Unit,
    val onApproveScanItem: (ScanQueueItem) -> Unit,
    val onMergeScanItems: (ScanQueueItem, ScanQueueItem) -> Unit,
    val onRetryScanItem: (ScanQueueItem) -> Unit,
    val onDiscardScanItem: (ScanQueueItem) -> Unit,
    val onApproveAllReadyScans: (List<ScanQueueItem>) -> Unit,
    val onStartQueueWorker: () -> Unit = {},
    val onKeystoneCropped: (Uri, KeystoneTarget) -> Unit,
    val onKeystoneCanceled: (KeystoneTarget) -> Unit,
    val onDraftQueueBookTitleChange: (String) -> Unit,
    val onBatchTagsChange: (List<String>) -> Unit,
    val onBatchCategoriesChange: (List<String>) -> Unit,
    val onBatchMealsChange: (List<String>) -> Unit,
    val onCoverCamera: () -> Unit,
    val onCoverGallery: (PickVisualMediaRequest) -> Unit,
    val onRemoveBulkCover: () -> Unit,
    val onAddPageCamera: () -> Unit,
    val onAddPagesGallery: (PickVisualMediaRequest) -> Unit,
    val onAddDocument: () -> Unit,
    val onStartQueue: () -> Unit,
    val onDismissQueueBookDialog: () -> Unit,
    val onConfirmDiscardCookbook: () -> Unit,
    val onKeepEditingCookbook: () -> Unit,
    val onDismissCoverSourceDialog: () -> Unit,
    val onLaunchCoverCamera: () -> Unit,
    val onLaunchCoverGallery: (PickVisualMediaRequest) -> Unit,
    val onDismissBulkMode: () -> Unit,
    val onDismissBulkDeleteConfirm: () -> Unit,
    val onDismissUtilityDrawer: () -> Unit,
    val onUpdateDensityOverride: (String, Double?) -> Unit,
    val onSaveCustomSubstitution: (CustomSubstitution) -> Unit,
    val onDeleteCustomSubstitution: (String) -> Unit,
    val onDismissRecipeQr: () -> Unit,
    val onToggleMultiPageAi: (Boolean) -> Unit,
    val onRequestApiKey: () -> Unit,
    val onRemoveMultiPage: (Int) -> Unit,
    val onSnapMultiPage: () -> Unit,
    val onAddMultiPagePhotos: (PickVisualMediaRequest) -> Unit,
    val onScanMultiPage: () -> Unit,
    val onDismissMultiPage: () -> Unit,
    val onRenameCollectionChange: (String) -> Unit,
    val onConfirmRenameCollection: (String, String) -> Unit,
    val onDismissRenameCollection: () -> Unit,
    val onChooseDuplicateMode: (List<Recipe>, ImportDuplicateMode) -> Unit,
    val onDismissDuplicateImport: () -> Unit,
    val onDismissExportSheet: () -> Unit,
    val onExportError: (String) -> Unit,
    val onShowRecipeQr: (Recipe) -> Unit,
    val onRequestPdfDownload: (List<Recipe>, String, String) -> Unit,
    val onRequestTextDownload: (String, String) -> Unit,
    val onDismissActionSheet: () -> Unit,
    val onOpenCameraScan: () -> Unit,
    val onOpenGalleryPhotos: () -> Unit,
    val onOpenQrCamera: () -> Unit,
    val onOpenQrGallery: () -> Unit,
    val onOpenUrlImport: () -> Unit,
    val onOpenPasteImport: () -> Unit,
    val onCreateBlank: () -> Unit,
    val onSmartImport: () -> Unit = {},
    val onCopyExisting: () -> Unit,
    val onImportBundleFile: () -> Unit,
    val onImportWholeBook: () -> Unit,
    val onDuplicateRecipe: (Recipe) -> Unit,
    val onDismissClonePicker: () -> Unit,
    val onDraftUrlChange: (String) -> Unit,
    val onSubmitUrl: () -> Unit,
    val onDismissUrlImport: () -> Unit,
    val onDraftApiKeyChange: (String) -> Unit,
    val onSaveApiKey: () -> Unit,
    val onDismissApiKey: () -> Unit,
    val onRawImportTextChange: (String) -> Unit,
    val onSubmitRawImport: () -> Unit,
    val onDismissPasteImport: () -> Unit,
    val onConfirmDismissSession: (ActiveCookingSession) -> Unit,
    val onDismissSessionConfirm: () -> Unit,
    val onConfirmDiscardGeneric: () -> Unit,
    val onKeepEditingGeneric: () -> Unit
)

@Composable
internal fun BooksModalHost(
    data: BooksModalHostData,
    callbacks: BooksModalHostCallbacks
) {
    val tokens = LocalThemeTokens.current

    data.organizingCollection?.let { (collectionTitle, collectionRecipes) ->
        val recipeIds = remember(collectionRecipes) { collectionRecipes.map { it.id }.toSet() }
        val shelfCatalog = remember(data.smartShelves) {
            data.smartShelves.map { OrganizeChipItem(OrganizeKind.SHELF, it.title, id = it.id) }
        }
        val appliedItems = remember(collectionTitle, collectionRecipes, data.smartShelves) {
            buildList {
                data.smartShelves.forEach { shelf ->
                    if (shelf.pinnedCollectionTitles.any { it.equals(collectionTitle, ignoreCase = true) }) {
                        add(OrganizeChipItem(OrganizeKind.SHELF, shelf.title, id = shelf.id))
                    }
                }
                collectionRecipes.flatMap { it.tags }
                    .map { it.trim().removePrefix("#").lowercase() }
                    .filter { it.isNotEmpty() }.distinct()
                    .forEach { add(OrganizeChipItem(OrganizeKind.TAG, it)) }
            }
        }
        OrganizeModalSheet(
            title = "Organize $collectionTitle",
            allowedKinds = setOf(OrganizeKind.SHELF, OrganizeKind.TAG),
            appliedItems = appliedItems,
            availableShelves = shelfCatalog,
            availableTags = data.availableLibraryTags,
            onAddItem = { item ->
                when (item.kind) {
                    OrganizeKind.SHELF -> {
                        val target = data.smartShelves.firstOrNull {
                            (item.id != null && it.id == item.id) || it.title.equals(item.value, ignoreCase = true)
                        }
                        val updated = if (target != null) {
                            val existing = target.pinnedCollectionTitles.filterNot { it.equals(collectionTitle, ignoreCase = true) }.toSet()
                            target.copy(pinnedCollectionTitles = existing + collectionTitle)
                        } else SmartShelf(title = item.value, pinnedCollectionTitles = setOf(collectionTitle))
                        callbacks.onUpsertShelf(updated)
                    }
                    OrganizeKind.TAG -> callbacks.onBulkAddTag(recipeIds, emptySet(), item.value)
                    OrganizeKind.COLLECTION, OrganizeKind.MEAL -> Unit
                }
            },
            onRemoveItem = { item ->
                when (item.kind) {
                    OrganizeKind.SHELF -> {
                        val target = data.smartShelves.firstOrNull {
                            (item.id != null && it.id == item.id) || it.title.equals(item.value, ignoreCase = true)
                        }
                        if (target != null) {
                            val updated = target.pinnedCollectionTitles.filterNot { it.equals(collectionTitle, ignoreCase = true) }.toSet()
                            callbacks.onUpsertShelf(target.copy(pinnedCollectionTitles = updated))
                        }
                    }
                    OrganizeKind.TAG -> callbacks.onBulkRemoveTag(recipeIds, emptySet(), item.value)
                    OrganizeKind.COLLECTION, OrganizeKind.MEAL -> Unit
                }
            },
            onDismiss = callbacks.onDismissOrganizeCollection
        )
    }

    if (data.viewMode == LibraryViewMode.SHELF && !data.isSelectionMode) {
        val activeMeal = data.previewMealId?.let { id -> data.meals.firstOrNull { it.id == id } }
        val activeRecipe = data.previewRecipeByShelf.values.firstOrNull()?.let { data.recipesById[it] }
        if (activeMeal != null) {
            val snap = remember(activeMeal, data.recipesById) { buildMealNutritionSnapshot(activeMeal, data.recipesById) }
            ShelfMealPreviewDialog(
                meal = activeMeal,
                recipesById = data.recipesById,
                layers = data.layers,
                mealSnapshot = snap,
                onInspectNutrition = { callbacks.onInspectNutrition(snap) },
                onJumpToRecipe = callbacks.onSelectRecipe,
                onEdit = { callbacks.onEditMeal(activeMeal) },
                onShare = { callbacks.onShareMeal(activeMeal) },
                onCook = { callbacks.onPreviewMealIdChange(null); callbacks.onCookMeal(activeMeal) },
                onToggleFavorite = { callbacks.onToggleMealFavorite(activeMeal.id) },
                onRateMeal = { stars -> callbacks.onBulkRate(emptySet(), setOf(activeMeal.id), stars) },
                onUpdateMeal = callbacks.onUpdateMeal,
                onAddToMealPlan = callbacks.onOpenMealPlanner,
                onAddToGroceryList = callbacks.onOpenRunningList,
                onDismiss = { callbacks.onPreviewMealIdChange(null) }
            )
        } else if (activeRecipe != null) {
            val snap = remember(activeRecipe) { buildRecipeNutritionSnapshot(activeRecipe) }
            ShelfRecipePreviewDialog(
                recipe = activeRecipe,
                layers = data.layers,
                nutritionSnapshot = snap,
                onInspectNutrition = { snap?.let(callbacks.onInspectNutrition) },
                onShare = { callbacks.onOpenExportForRecipe(activeRecipe) },
                onToggleFavorite = { callbacks.onToggleFavorite(activeRecipe.id) },
                onOpen = { callbacks.onSelectRecipe(activeRecipe) },
                onEdit = { callbacks.onEditRecipe(activeRecipe) },
                onRateRecipe = { stars -> callbacks.onRateRecipe(activeRecipe.id, stars) },
                onSaveNotes = callbacks.onSaveRecipeNotes,
                onDismiss = { callbacks.onPreviewRecipeByShelfChange(emptyMap()) }
            )
        }
    }

    if (data.showNewShelfDialog) {
        ShelfConfigDialog(
            brand = data.brand,
            tourPrefillTitle = data.tourDemoShelfTitle,
            tourPrefillInclude = data.tourDemoShelfInclude,
            existingShelf = null,
            ratingsEnabled = data.layers.ratingsEnabled,
            availableCollections = data.availableCategories,
            availableMeals = data.meals,
            availableRecipes = data.recipes,
            onSave = callbacks.onUpsertShelf,
            onDismiss = callbacks.onDismissNewShelf
        )
    }

    data.editingShelf?.let { shelf ->
        ShelfConfigDialog(
            brand = data.brand,
            existingShelf = shelf,
            ratingsEnabled = data.layers.ratingsEnabled,
            availableCollections = data.availableCategories,
            availableMeals = data.meals,
            availableRecipes = data.recipes,
            onSave = callbacks.onUpsertShelf,
            onDelete = callbacks.onDeleteShelf,
            onDismiss = callbacks.onDismissEditingShelf
        )
    }

    data.pendingDeleteShelf?.let { shelf ->
        AlertDialog(
            onDismissRequest = callbacks.onDismissDeleteShelf,
            containerColor = tokens.surface,
            title = { Text("Delete \"${shelf.title}\" shelf?", color = tokens.textPrimary, fontWeight = FontWeight.Bold) },
            text = { Text("This only removes the shelf from your home screen.", color = tokens.textSecondary, fontSize = 13.sp) },
            confirmButton = {
                TextButton(onClick = { callbacks.onDeleteShelf(shelf.id); callbacks.onDismissDeleteShelf() }) {
                    Text("Delete", color = tokens.accent, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = { TextButton(onClick = callbacks.onDismissDeleteShelf) { Text("Cancel", color = tokens.textSecondary) } }
        )
    }

    if (data.showFilterSheet) {
        FilterBottomSheet(
            includeQuery = data.includeQuery,
            excludeQuery = data.excludeQuery,
            favoritesOnly = data.favoritesOnlyFilter,
            ratingsEnabled = data.layers.ratingsEnabled,
            availableTags = data.availableLibraryTags,
            availableCategories = data.availableCategories,
            availableMeals = data.availableMealNames,
            matchingRecipeCount = data.filteredCount,
            onIncludeQueryChange = callbacks.onIncludeQueryChange,
            onExcludeQueryChange = callbacks.onExcludeQueryChange,
            onFavoritesOnlyChange = callbacks.onFavoritesOnlyChange,
            onResetAll = callbacks.onResetFilters,
            onPinAsShelf = callbacks.onOpenPinShelfFromFilter,
            onDismiss = callbacks.onDismissFilterSheet
        )
    }

    if (data.showPinShelfDialog) {
        AlertDialog(
            onDismissRequest = callbacks.onDismissPinShelf,
            containerColor = tokens.surface,
            title = { Text("Pin as Smart Shelf", color = tokens.textPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Save this filter as a permanent carousel.", color = tokens.textSecondary, fontSize = 12.sp)
                    OutlinedTextField(
                        value = data.draftShelfTitle,
                        onValueChange = callbacks.onDraftShelfTitleChange,
                        placeholder = { Text("e.g. Weeknight Chicken", color = tokens.textSecondary) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = data.draftShelfTitle.isNotBlank(),
                    onClick = {
                        callbacks.onUpsertShelf(
                            SmartShelf(
                                title = data.draftShelfTitle.trim(),
                                includeQuery = data.includeQuery.trim(),
                                excludeQuery = data.excludeQuery.trim(),
                                favoritesOnly = data.favoritesOnlyFilter
                            )
                        )
                        callbacks.onDismissPinShelf()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = tokens.accent)
                ) { Text("Pin Shelf", color = tokens.background, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = callbacks.onDismissPinShelf) { Text("Cancel", color = tokens.textSecondary) } }
        )
    }

    if (data.showScanInbox) {
        ScanReviewInboxDialog(
            queueItems = data.scanQueueItems,
            onApprove = callbacks.onApproveScanItem,
            onEdit = callbacks.onApproveScanItem,
            onMergeWithPrevious = callbacks.onMergeScanItems,
            onRetryFourMore = callbacks.onRetryScanItem,
            onDiscard = callbacks.onDiscardScanItem,
            onApproveAllReady = {
                val ready = data.scanQueueItems.filter { it.status == ScanQueueStatus.READY_FOR_REVIEW && it.parsedRecipe != null }
                callbacks.onApproveAllReadyScans(ready)
            },
            onDismiss = callbacks.onDismissScanInbox
        )
    }

    data.pendingKeystoneRequest?.let { (uri, target) ->
        KeystoneCropDialog(
            sourceUri = uri,
            title = when (target) {
                KeystoneTarget.BULK_COVER, KeystoneTarget.COLLECTION_COVER -> "Crop Cover Art"
                KeystoneTarget.QR_SCAN -> "Crop QR Code"
                KeystoneTarget.BULK_PAGE, KeystoneTarget.SINGLE_PAGE -> "Flatten & Crop Page"
            },
            onCropped = { cropped -> callbacks.onKeystoneCropped(cropped, target) },
            onCancel = { callbacks.onKeystoneCanceled(target) }
        )
    }

    if (data.showQueueBookTitleDialog) {
        ImportCookbookDialog(
            bookTitle = data.draftQueueBookTitle,
            onBookTitleChange = callbacks.onDraftQueueBookTitleChange,
            coverImagePath = data.pendingBulkCoverPath,
            queuedPageCount = data.queuedPageCount,
            queuedDocBlockCount = data.queuedDocBlockCount,
            batchTags = data.pendingBatchTags,
            batchCategories = data.pendingBatchCategories,
            batchMeals = data.pendingBatchMeals,
            existingTags = data.availableLibraryTags,
            existingCategories = data.availableCategories,
            existingMeals = data.availableMealNames,
            onBatchTagsChange = callbacks.onBatchTagsChange,
            onBatchCategoriesChange = callbacks.onBatchCategoriesChange,
            onBatchMealsChange = callbacks.onBatchMealsChange,
            onCoverCamera = callbacks.onCoverCamera,
            onCoverGallery = { callbacks.onCoverGallery(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            onRemoveCover = callbacks.onRemoveBulkCover,
            onAddPageCamera = callbacks.onAddPageCamera,
            onAddPagesGallery = { callbacks.onAddPagesGallery(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            onAddDocument = callbacks.onAddDocument,
            onStartQueue = {
                callbacks.onStartQueue()
                callbacks.onStartQueueWorker()
            },
            onDismiss = callbacks.onDismissQueueBookDialog
        )
    }

    if (data.showDiscardCookbookConfirm) {
        DiscardConfirmDialog(
            message = "Discard your cookbook import draft?",
            onDiscard = callbacks.onConfirmDiscardCookbook,
            onKeepEditing = callbacks.onKeepEditingCookbook
        )
    }

    if (data.showCoverSourceDialog && data.coverTargetCollection != null) {
        AlertDialog(
            onDismissRequest = callbacks.onDismissCoverSourceDialog,
            containerColor = tokens.surface,
            title = { Text("Set Cover Art", color = tokens.textPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = callbacks.onLaunchCoverCamera, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Rounded.PhotoCamera, null, tint = tokens.accent)
                        Spacer(Modifier.width(8.dp))
                        Text("Take Photo (Camera)", color = tokens.textPrimary)
                    }
                    OutlinedButton(
                        onClick = { callbacks.onLaunchCoverGallery(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.PhotoLibrary, null, tint = tokens.accent)
                        Spacer(Modifier.width(8.dp))
                        Text("Choose from Gallery", color = tokens.textPrimary)
                    }
                }
            },
            confirmButton = { TextButton(onClick = callbacks.onDismissCoverSourceDialog) { Text("Cancel", color = tokens.textSecondary) } }
        )
    }

    data.activeBulkMode?.let { mode ->
        when (mode) {
            BulkEditMode.ORGANIZE -> {
                val total = data.selectedRecipeIds.size + data.selectedMealIds.size
                val shelfCatalog = remember(data.smartShelves) {
                    data.smartShelves.map { OrganizeChipItem(OrganizeKind.SHELF, it.title, id = it.id) }
                }
                val appliedItems = remember(data.selectedRecipeIds, data.selectedMealIds, data.recipes, data.meals, data.smartShelves) {
                    buildList {
                        data.smartShelves.forEach { shelf ->
                            val rPinned = data.selectedRecipeIds.isEmpty() || data.selectedRecipeIds.all { it in shelf.pinnedRecipeIds }
                            val mPinned = data.selectedMealIds.isEmpty() || data.selectedMealIds.all { it in shelf.pinnedMealIds }
                            if (rPinned && mPinned) add(OrganizeChipItem(OrganizeKind.SHELF, shelf.title, id = shelf.id))
                        }
                        val recCats = data.selectedRecipeIds.flatMap { id -> data.recipesById[id]?.collections.orEmpty() }
                        val mealCats = data.selectedMealIds.flatMap { id -> data.meals.firstOrNull { it.id == id }?.collections.orEmpty() }
                        (recCats + mealCats).map { it.trim().removePrefix("&") }.filter { it.isNotEmpty() }
                            .distinctBy { it.lowercase() }
                            .forEach { add(OrganizeChipItem(OrganizeKind.COLLECTION, it)) }

                        if (data.selectedRecipeIds.isNotEmpty()) {
                            data.meals.filter { m -> m.slots.any { it.recipeId in data.selectedRecipeIds } }
                                .map { it.name.trim() }.filter { it.isNotEmpty() }.distinctBy { it.lowercase() }
                                .forEach { add(OrganizeChipItem(OrganizeKind.MEAL, it)) }
                        }

                        val recTags = data.selectedRecipeIds.flatMap { id -> data.recipesById[id]?.tags.orEmpty() }
                        val mealTags = data.selectedMealIds.flatMap { id -> data.meals.firstOrNull { it.id == id }?.tags.orEmpty() }
                        (recTags + mealTags).map { it.trim().removePrefix("#").lowercase() }.filter { it.isNotEmpty() }
                            .distinct()
                            .forEach { add(OrganizeChipItem(OrganizeKind.TAG, it)) }
                    }
                }
                OrganizeModalSheet(
                    title = "Organize $total item${if (total == 1) "" else "s"}",
                    allowedKinds = if (data.selectedRecipeIds.isNotEmpty()) OrganizeKind.entries.toSet()
                    else setOf(OrganizeKind.SHELF, OrganizeKind.COLLECTION, OrganizeKind.TAG),
                    appliedItems = appliedItems,
                    availableShelves = shelfCatalog,
                    availableCollections = data.availableCategories,
                    availableMeals = data.availableMealNames,
                    availableTags = data.availableLibraryTags,
                    onAddItem = { item ->
                        when (item.kind) {
                            OrganizeKind.SHELF -> {
                                val target = data.smartShelves.firstOrNull {
                                    (item.id != null && it.id == item.id) || it.title.equals(item.value, ignoreCase = true)
                                }
                                val updated = target?.copy(
                                    pinnedRecipeIds = target.pinnedRecipeIds + data.selectedRecipeIds,
                                    pinnedMealIds = target.pinnedMealIds + data.selectedMealIds
                                ) ?: SmartShelf(
                                    title = item.value,
                                    pinnedRecipeIds = data.selectedRecipeIds,
                                    pinnedMealIds = data.selectedMealIds
                                )
                                callbacks.onUpsertShelf(updated)
                            }
                            OrganizeKind.COLLECTION -> callbacks.onBulkAddCategory(data.selectedRecipeIds, data.selectedMealIds, item.value)
                            OrganizeKind.MEAL -> callbacks.onBulkAddToMeal(data.selectedRecipeIds, item.value)
                            OrganizeKind.TAG -> callbacks.onBulkAddTag(data.selectedRecipeIds, data.selectedMealIds, item.value)
                        }
                    },
                    onRemoveItem = { item ->
                        when (item.kind) {
                            OrganizeKind.SHELF -> {
                                val target = data.smartShelves.firstOrNull {
                                    (item.id != null && it.id == item.id) || it.title.equals(item.value, ignoreCase = true)
                                }
                                if (target != null) {
                                    callbacks.onUpsertShelf(
                                        target.copy(
                                            pinnedRecipeIds = target.pinnedRecipeIds - data.selectedRecipeIds,
                                            pinnedMealIds = target.pinnedMealIds - data.selectedMealIds
                                        )
                                    )
                                }
                            }
                            OrganizeKind.COLLECTION -> callbacks.onBulkRemoveCategory(data.selectedRecipeIds, data.selectedMealIds, item.value)
                            OrganizeKind.MEAL -> callbacks.onBulkRemoveFromMeal(data.selectedRecipeIds, item.value)
                            OrganizeKind.TAG -> callbacks.onBulkRemoveTag(data.selectedRecipeIds, data.selectedMealIds, item.value)
                        }
                    },
                    onDismiss = callbacks.onDismissBulkMode
                )
            }
            BulkEditMode.RATE -> BulkRateDialog(
                totalCount = data.selectedRecipeIds.size + data.selectedMealIds.size,
                onSelectRating = { stars -> callbacks.onBulkRate(data.selectedRecipeIds, data.selectedMealIds, stars); callbacks.onDismissBulkMode() },
                onDismiss = callbacks.onDismissBulkMode
            )
        }
    }

    if (data.showBulkDeleteConfirm) {
        val total = data.selectedRecipeIds.size + data.selectedMealIds.size
        AlertDialog(
            onDismissRequest = callbacks.onDismissBulkDeleteConfirm,
            containerColor = tokens.surface,
            title = { Text("Delete $total selected item${if (total == 1) "" else "s"}?", color = tokens.textPrimary, fontWeight = FontWeight.Bold) },
            text = { Text("Permanently delete from your library?", color = tokens.textSecondary, fontSize = 13.sp) },
            confirmButton = {
                Button(
                    onClick = {
                        val r = data.selectedRecipeIds
                        val m = data.selectedMealIds
                        callbacks.onClearSelection()
                        callbacks.onBulkDelete(r, m)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Delete", color = MaterialTheme.colorScheme.onError, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = callbacks.onDismissBulkDeleteConfirm) { Text("Cancel", color = tokens.textSecondary) } }
        )
    }

    data.inspectedNutrition?.let { NutritionDetailDialog(rootSnapshot = it, onDismiss = callbacks.onDismissNutrition) }

    if (data.showUtilityDrawer) {
        CookingUtilityDrawer(
            onDismiss = callbacks.onDismissUtilityDrawer,
            densityOverrides = data.densityOverrides,
            onUpdateDensityOverride = callbacks.onUpdateDensityOverride,
            conversionOverrides = data.conversionOverrides,
            customSubstitutions = data.customSubstitutions,
            onSaveCustomSubstitution = callbacks.onSaveCustomSubstitution,
            onDeleteCustomSubstitution = callbacks.onDeleteCustomSubstitution
        )
    }

    data.activeRecipeQr?.let { (_, bmp) ->
        Dialog(onDismissRequest = callbacks.onDismissRecipeQr) {
            Box(
                modifier = Modifier.size(280.dp).clip(RoundedCornerShape(20.dp)).background(Color.White)
                    .clickable(onClick = callbacks.onDismissRecipeQr).padding(16.dp),
                contentAlignment = Alignment.Center
            ) { Image(bmp.asImageBitmap(), "Recipe QR Code", Modifier.fillMaxSize()) }
        }
    }

    if (data.multiPageUris.isNotEmpty()) {
        MultiPageStagingDialog(
            pageUris = data.multiPageUris,
            useAi = data.multiPageUseAi,
            hasApiKey = data.geminiApiKey.isNotBlank(),
            onToggleUseAi = callbacks.onToggleMultiPageAi,
            onRequestApiKey = callbacks.onRequestApiKey,
            onRemovePage = callbacks.onRemoveMultiPage,
            onSnapPage = callbacks.onSnapMultiPage,
            onAddPhotos = { callbacks.onAddMultiPagePhotos(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            onScan = callbacks.onScanMultiPage,
            onDismiss = callbacks.onDismissMultiPage
        )
    }

    data.renamingCollectionName?.let { oldName ->
        RenameCollectionDialog(
            oldName = oldName,
            draftName = data.draftCollectionRename,
            onNameChange = callbacks.onRenameCollectionChange,
            onConfirm = { callbacks.onConfirmRenameCollection(oldName, data.draftCollectionRename.trim()) },
            onDismiss = callbacks.onDismissRenameCollection
        )
    }

    data.pendingDuplicateImport?.let { (list, count) ->
        DuplicateImportDialog(
            duplicateCount = count,
            totalCount = list.size,
            onChooseMode = { mode -> callbacks.onChooseDuplicateMode(list, mode) },
            onDismiss = callbacks.onDismissDuplicateImport
        )
    }

    if (data.showExportSheet) {
        LibraryExportSheet(
            recipes = data.recipes,
            brand = data.brand,
            initialSelectedRecipe = data.exportFocusRecipe,
            defaultIncludeNotes = data.defaultIncludeNotesInExport,
            defaultRedactPrivateNotes = data.defaultRedactPrivateNotesInExport,
            onDismiss = callbacks.onDismissExportSheet,
            onError = callbacks.onExportError,
            onShowRecipeQr = callbacks.onShowRecipeQr,
            onRequestPdfDownload = callbacks.onRequestPdfDownload,
            onRequestTextDownload = callbacks.onRequestTextDownload
        )
    }

    if (data.showActionSheet) {
        ImportActionSheet(
            brand = data.brand,
            hasApiKey = data.geminiApiKey.isNotBlank(),
            hasRecipes = data.recipes.isNotEmpty(),
            onDismiss = callbacks.onDismissActionSheet,
            onOpenApiKey = callbacks.onRequestApiKey,
            onCameraScan = callbacks.onOpenCameraScan,
            onGalleryPhotos = callbacks.onOpenGalleryPhotos,
            onScanQrCamera = callbacks.onOpenQrCamera,
            onOpenUrlImport = callbacks.onOpenUrlImport,
            onOpenPasteImport = callbacks.onOpenPasteImport,
            onCreateBlank = callbacks.onCreateBlank,
            onSmartImport = callbacks.onSmartImport,
            onCopyExisting = callbacks.onCopyExisting,
            onImportBundleFile = callbacks.onImportBundleFile,
            onScanQrGallery = callbacks.onOpenQrGallery,
            onImportWholeBook = callbacks.onImportWholeBook
        )
    }

    if (data.showClonePicker) {
        CloneRecipeDialog(
            recipes = data.recipes,
            nutritionEnabled = data.layers.nutritionEnabled,
            onSelectRecipe = callbacks.onDuplicateRecipe,
            onDismiss = callbacks.onDismissClonePicker
        )
    }

    if (data.showUrlImport) {
        UrlImportDialog(
            brand = data.brand,
            urlText = data.draftUrlText,
            onUrlChange = callbacks.onDraftUrlChange,
            onSubmit = callbacks.onSubmitUrl,
            onDismiss = callbacks.onDismissUrlImport
        )
    }

    if (data.showApiKeyDialog) {
        ApiKeyDialog(
            apiKey = data.draftApiKey,
            onApiKeyChange = callbacks.onDraftApiKeyChange,
            onSave = callbacks.onSaveApiKey,
            onDismiss = callbacks.onDismissApiKey
        )
    }

    if (data.showPasteImport) {
        PasteImportDialog(
            rawText = data.rawImportText,
            onTextChange = callbacks.onRawImportTextChange,
            onSubmit = callbacks.onSubmitRawImport,
            onDismiss = callbacks.onDismissPasteImport
        )
    }

    data.pendingDismissSession?.let { session ->
        AlertDialog(
            onDismissRequest = callbacks.onDismissSessionConfirm,
            containerColor = tokens.surface,
            title = { Text("End Cooking Session?", color = tokens.textPrimary, fontWeight = FontWeight.Bold) },
            text = { Text("Dismiss \"${session.title}\" from your Now Cooking bar?", color = tokens.textSecondary, fontSize = 13.sp) },
            confirmButton = {
                Button(
                    onClick = { callbacks.onConfirmDismissSession(session) },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Dismiss", color = MaterialTheme.colorScheme.onError, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = callbacks.onDismissSessionConfirm) { Text("Cancel", color = tokens.textSecondary) } }
        )
    }

    data.discardConfirmMessage?.let { msg ->
        DiscardConfirmDialog(
            message = msg,
            onDiscard = callbacks.onConfirmDiscardGeneric,
            onKeepEditing = callbacks.onKeepEditingGeneric
        )
    }
}
