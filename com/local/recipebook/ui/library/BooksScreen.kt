/*
 * ARCH CONTRACT — BooksScreen
 * Role: Top-level library host screen coordinating shelf/list views, filtering, bulk selection, scan queue worker, and modal host.
 * Owns: Filter queries, selection state, SmartShelf list state, camera/document launchers, and BooksModalHost wiring.
 * Does NOT own: Shelf cover-flow rendering (BooksShelfView) or modal dialog implementations (BooksModalHost).
 * Depends on: ui.library.BooksShelfView, ui.library.BooksListView, ui.library.BooksModalHost, domain.ingest.BookScanQueueRunner
 * Invariant: Keep BooksScreen slim by delegating modal/UI sections; preserve startup scan-queue recovery.
 */
/*
 * FILE MAP
 * - PulloutActionTab: hoisted/collapsing quick actions (keeps QR/Export/Add/Layers)
 * - BooksContentBody: extracted LazyColumn + PulloutActionTab to stay under JVM 64KB method limit
 * - BooksScreenModals: extracted BooksModalHostData + BooksModalHostCallbacks builder to keep BooksScreen() well under 64KB
 * - BooksScreen: slim screen shell with startup scan-queue worker + egressPolicy defaults wired to BooksModalHost
 */
package com.local.recipebook.ui.library

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.local.recipebook.core.branding.BrandSkin
import com.local.recipebook.core.modules.WorkspaceLayers
import com.local.recipebook.core.theme.LocalThemeTokens
import com.local.recipebook.data.schema.ActiveCookingSession
import com.local.recipebook.data.schema.Meal
import com.local.recipebook.data.schema.Recipe
import com.local.recipebook.data.schema.RecipeNote
import com.local.recipebook.data.storage.*
import com.local.recipebook.domain.devices.ActiveKitchenTimer
import com.local.recipebook.domain.devices.KitchenDeviceHub
import com.local.recipebook.domain.export.*
import com.local.recipebook.domain.ingest.*
import com.local.recipebook.ui.shared.LocalOverlayChrome
import com.local.recipebook.ui.shared.NutritionSnapshot
import com.local.recipebook.ui.shared.OverlayChrome
import com.local.recipebook.ui.shared.WispyGhostButton
import com.local.recipebook.ui.shared.WispyPrimaryButton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class ActiveModal {
    NONE, ACTION_SHEET, EXPORT_SHEET, MULTI_PAGE_STAGING, CLONE_PICKER, URL_IMPORT, PASTE_IMPORT, API_KEY
}

@Composable
private fun PulloutActionTab(
    showDevices: Boolean,
    hasActiveTimers: Boolean,
    showUtilityDrawer: Boolean,
    showMealPlanner: Boolean,
    showCart: Boolean,
    showShare: Boolean,
    onOpenDevices: () -> Unit,
    onOpenUtilityDrawer: () -> Unit,
    onOpenMealPlanner: () -> Unit,
    onOpenCart: () -> Unit,
    onShare: () -> Unit,
    onAdd: () -> Unit,
    onOpenLayers: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalThemeTokens.current
    var expanded by rememberSaveable { mutableStateOf(false) }
    val hasSecondary = showShare || showUtilityDrawer || showDevices || hasActiveTimers

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(topStart = 20.dp, bottomStart = 20.dp),
        color = tokens.surfaceElevated,
        shadowElevation = 10.dp,
        border = BorderStroke(1.dp, if (expanded) tokens.accent else tokens.border)
    ) {
        Column(modifier = Modifier.animateContentSize().width(52.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            if (expanded) {
                IconButton(onClick = { expanded = false; onOpenLayers() }, modifier = Modifier.size(40.dp)) {
                    Icon(Icons.Rounded.Layers, "Layers", tint = tokens.accent, modifier = Modifier.size(19.dp))
                }
                if (showDevices || hasActiveTimers) {
                    IconButton(onClick = { expanded = false; onOpenDevices() }, modifier = Modifier.size(40.dp)) {
                        Icon(Icons.AutoMirrored.Rounded.VolumeUp, "Timers", tint = if (hasActiveTimers) tokens.timerActive else tokens.accent, modifier = Modifier.size(19.dp))
                    }
                }
                if (showUtilityDrawer) {
                    IconButton(onClick = { expanded = false; onOpenUtilityDrawer() }, modifier = Modifier.size(40.dp)) {
                        Icon(Icons.Rounded.Build, "Utility", tint = tokens.accent, modifier = Modifier.size(19.dp))
                    }
                }
                if (showShare) {
                    IconButton(onClick = { expanded = false; onShare() }, modifier = Modifier.size(40.dp)) {
                        Icon(Icons.Rounded.IosShare, "Share or Export", tint = tokens.accent, modifier = Modifier.size(19.dp))
                    }
                }
                if (hasSecondary && (showMealPlanner || showCart)) {
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp), color = tokens.border)
                }
                if (showMealPlanner) {
                    IconButton(onClick = { expanded = false; onOpenMealPlanner() }, modifier = Modifier.size(50.dp)) {
                        Icon(Icons.Rounded.CalendarMonth, "Meal Planner", tint = tokens.accent, modifier = Modifier.size(25.dp))
                    }
                }
                if (showCart) {
                    IconButton(onClick = { expanded = false; onOpenCart() }, modifier = Modifier.size(50.dp)) {
                        Icon(Icons.Rounded.ShoppingCart, "Running List", tint = tokens.accent, modifier = Modifier.size(25.dp))
                    }
                }
                IconButton(onClick = { expanded = false; onAdd() }, modifier = Modifier.size(52.dp)) {
                    Icon(Icons.Rounded.Add, "Add or Import", tint = tokens.accent, modifier = Modifier.size(28.dp))
                }
                HorizontalDivider(modifier = Modifier.padding(horizontal = 10.dp), color = tokens.border)
            }
            Box(
                modifier = Modifier.fillMaxWidth().height(48.dp).clickable { expanded = !expanded },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (expanded) Icons.Rounded.KeyboardArrowDown else Icons.Rounded.ChevronLeft,
                    contentDescription = if (expanded) "Collapse actions" else "Open quick actions",
                    tint = if (hasActiveTimers && !expanded) tokens.timerActive else tokens.accent,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BooksContentBody(
    listState: LazyListState,
    innerPadding: PaddingValues,
    brand: BrandSkin,
    layers: WorkspaceLayers,
    activeLayerCount: Int,
    recipes: List<Recipe>,
    meals: List<Meal>,
    filtered: List<Recipe>,
    filteredMeals: List<Meal>,
    recipesById: Map<String, Recipe>,
    groupedBooks: List<GroupedBookEntry>,
    smartShelves: List<SmartShelf>,
    collectionCovers: Map<String, String>,
    coverArtConfig: CoverArtConfig,
    activeQueueItems: List<ScanQueueItem>,
    activeSessions: List<ActiveCookingSession>,
    timersByRecipeId: Map<String, List<ActiveKitchenTimer>>,
    hasActiveTimers: Boolean,
    effectiveError: String?,
    effectiveBusy: Boolean,
    viewMode: LibraryViewMode,
    isSearchExpanded: Boolean,
    includeQuery: String,
    excludeQuery: String,
    isExcludeExpanded: Boolean,
    includeTokens: List<FilterToken>,
    excludeTokens: List<FilterToken>,
    activeFilterCount: Int,
    isFiltering: Boolean,
    favoritesOnlyFilter: Boolean,
    isSelectionMode: Boolean,
    selectedRecipeIds: Set<String>,
    selectedMealIds: Set<String>,
    previewMealId: String?,
    expandedCollectionTitle: String?,
    previewRecipeByShelf: Map<String, String>,
    isMealsExpanded: Boolean,
    expandedMealPreviewId: String?,
    expandedBook: String?,
    expandedPreviewByBook: HashMap<String, String?>,
    focusManager: FocusManager,
    haptics: HapticFeedback,
    onIncludeQueryChange: (String) -> Unit,
    onExcludeQueryChange: (String) -> Unit,
    onSearchExpandedChange: (Boolean) -> Unit,
    onToggleExcludeExpanded: () -> Unit,
    onOpenFilterSheet: () -> Unit,
    onToggleViewMode: () -> Unit,
    onClearAllFilters: () -> Unit,
    onHomeReset: () -> Unit,
    onToggleFavoritesOnly: () -> Unit,
    onRemoveIncludeToken: (FilterToken) -> Unit,
    onRemoveExcludeToken: (FilterToken) -> Unit,
    onOpenPinShelf: () -> Unit,
    onOpenScanInbox: () -> Unit,
    onResumeSession: (ActiveCookingSession) -> Unit,
    onRequestDismissSession: (ActiveCookingSession) -> Unit,
    onDismissError: () -> Unit,
    onQuickScanQr: () -> Unit,
    onQuickImportFile: () -> Unit,
    onPreviewMealIdChange: (String?) -> Unit,
    onExpandedCollectionChange: (String?) -> Unit,
    onPreviewRecipeByShelfChange: (Map<String, String>) -> Unit,
    onToggleRecipeSelection: (String) -> Unit,
    onToggleMealSelection: (String) -> Unit,
    onToggleCategorySelection: (List<Recipe>) -> Unit,
    onEditShelf: (SmartShelf) -> Unit,
    onDeleteShelf: (String) -> Unit,
    onMoveShelfUp: (String) -> Unit,
    onMoveShelfDown: (String) -> Unit,
    onOpenNewShelfDialog: () -> Unit,
    onCreateNewMeal: () -> Unit,
    onCookMeal: (Meal) -> Unit,
    onEditMeal: (Meal) -> Unit,
    onShareMeal: (Meal) -> Unit,
    onToggleMealFavorite: (String) -> Unit,
    onJumpToRecipe: (Recipe) -> Unit,
    onSelectRecipe: (Recipe) -> Unit,
    onShareRecipe: (Recipe) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onRateRecipe: (String, Int) -> Unit,
    onInspectNutrition: (NutritionSnapshot) -> Unit,
    onRequestCollectionCover: (String) -> Unit,
    onToggleMealsExpanded: () -> Unit,
    onExpandedMealPreviewChange: (String?) -> Unit,
    onExpandedBookChange: (String?) -> Unit,
    onExpandedPreviewChange: (HashMap<String, String?>) -> Unit,
    onOrganizeCollection: (String, List<Recipe>) -> Unit,
    onRenameCollection: (String) -> Unit,
    onPrintCollectionPdf: (String, List<Recipe>) -> Unit,
    onRemoveCollectionCover: (String) -> Unit,
    onOpenDevices: () -> Unit,
    onOpenUtilityDrawer: () -> Unit,
    onOpenMealPlanner: () -> Unit,
    onOpenRunningList: () -> Unit,
    onOpenExportSheet: () -> Unit,
    onOpenActionSheet: () -> Unit,
    onOpenLayers: () -> Unit
) {
    val tokens = LocalThemeTokens.current

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(innerPadding)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { focusManager.clearFocus() }
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 84.dp)
        ) {
            item(key = "header") {
                BooksHeaderSection(
                    brand = brand,
                    activeLayerCount = activeLayerCount,
                    hasLibraryItems = recipes.isNotEmpty() || meals.isNotEmpty(),
                    isSearchExpanded = isSearchExpanded,
                    includeQuery = includeQuery,
                    excludeQuery = excludeQuery,
                    isExcludeExpanded = isExcludeExpanded,
                    includeTokens = includeTokens,
                    excludeTokens = excludeTokens,
                    activeFilterCount = activeFilterCount,
                    isFiltering = isFiltering,
                    favoritesOnlyFilter = favoritesOnlyFilter,
                    ratingsEnabled = layers.ratingsEnabled,
                    viewMode = viewMode,
                    focusManager = focusManager,
                    onIncludeQueryChange = onIncludeQueryChange,
                    onExcludeQueryChange = onExcludeQueryChange,
                    onSearchExpandedChange = onSearchExpandedChange,
                    onToggleExcludeExpanded = onToggleExcludeExpanded,
                    onOpenFilterSheet = onOpenFilterSheet,
                    onToggleViewMode = onToggleViewMode,
                    onClearAllFilters = onClearAllFilters,
                    onOpenSettings = onHomeReset,
                    onToggleFavoritesOnly = onToggleFavoritesOnly,
                    onRemoveIncludeToken = onRemoveIncludeToken,
                    onRemoveExcludeToken = onRemoveExcludeToken,
                    onOpenPinShelf = onOpenPinShelf
                )
            }

            if (activeQueueItems.isNotEmpty()) {
                item(key = "scan_queue_pill") {
                    Surface(
                        color = tokens.surfaceElevated,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.5.dp, tokens.accent),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .clickable(onClick = onOpenScanInbox)
                    ) {
                        Row(
                            Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Cookbook Scan Queue (${activeQueueItems.size})", color = tokens.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Text("Review →", color = tokens.accent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            if (activeSessions.isNotEmpty()) {
                item(key = "now_cooking_bar") {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(activeSessions, key = { "active_${it.id}" }) { s ->
                            Surface(
                                color = tokens.surfaceElevated,
                                shape = RoundedCornerShape(20.dp),
                                border = BorderStroke(1.5.dp, tokens.accent),
                                modifier = Modifier.clickable { onResumeSession(s) }
                            ) {
                                Row(
                                    Modifier.padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(Modifier.size(8.dp).background(tokens.accent, CircleShape))
                                    Text(s.title, color = tokens.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    IconButton(onClick = { onRequestDismissSession(s) }, modifier = Modifier.size(20.dp)) {
                                        Icon(Icons.Rounded.Close, "Dismiss", tint = tokens.textSecondary, modifier = Modifier.size(14.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (effectiveError != null) {
                item {
                    Surface(
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Row(
                            Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(effectiveError, color = MaterialTheme.colorScheme.onErrorContainer, fontSize = 13.sp, modifier = Modifier.weight(1f))
                            TextButton(onClick = onDismissError) { Text("Dismiss") }
                        }
                    }
                }
            }

            if (recipes.isEmpty() && meals.isEmpty()) {
                item {
                    val chrome = LocalOverlayChrome.current
                    val borderAlpha = chrome.hairlineBorderAlpha.coerceIn(0f, 1f)
                    val cardBorder = if (borderAlpha > 0f) {
                        BorderStroke(
                            OverlayChrome.InnerBorderWidth,
                            tokens.accent.copy(alpha = (borderAlpha * 0.68f).coerceIn(0f, 1f))
                        )
                    } else null
                    Surface(
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                        color = tokens.surface.copy(alpha = (chrome.itemFillAlpha + 0.25f).coerceIn(0.45f, 0.96f)),
                        shape = RoundedCornerShape(chrome.cornerRadiusDp.dp),
                        border = cardBorder
                    ) {
                        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(
                                "Your ${brand.fullDisplayName} Library is Empty",
                                color = tokens.textPrimary,
                                fontSize = 19.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                WispyPrimaryButton(
                                    text = "Scan QR",
                                    onClick = onQuickScanQr,
                                    modifier = Modifier.weight(1f)
                                )
                                WispyGhostButton(
                                    text = "Import File",
                                    onClick = onQuickImportFile,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            } else {
                when {
                    viewMode == LibraryViewMode.SHELF -> booksShelfViewItems(
                        recipes = if (isFiltering) filtered else recipes,
                        meals = if (isFiltering) filteredMeals else meals,
                        recipesById = recipesById,
                        groupedBooks = groupedBooks,
                        smartShelves = smartShelves,
                        collectionCovers = collectionCovers,
                        coverArtConfig = coverArtConfig,
                        brand = brand,
                        layers = layers,
                        listState = listState,
                        timersByRecipeId = timersByRecipeId,
                        isSelectionMode = isSelectionMode,
                        selectedRecipeIds = selectedRecipeIds,
                        selectedMealIds = selectedMealIds,
                        previewMealId = previewMealId,
                        expandedCollectionTitle = expandedCollectionTitle,
                        previewRecipeByShelf = previewRecipeByShelf,
                        isFiltering = isFiltering,
                        haptics = haptics,
                        onPreviewMealIdChange = onPreviewMealIdChange,
                        onExpandedCollectionChange = onExpandedCollectionChange,
                        onPreviewRecipeByShelfChange = onPreviewRecipeByShelfChange,
                        onToggleRecipeSelection = onToggleRecipeSelection,
                        onToggleMealSelection = onToggleMealSelection,
                        onToggleCategorySelection = onToggleCategorySelection,
                        onEditShelf = onEditShelf,
                        onDeleteShelf = onDeleteShelf,
                        onMoveShelfUp = onMoveShelfUp,
                        onMoveShelfDown = onMoveShelfDown,
                        onOpenNewShelfDialog = onOpenNewShelfDialog,
                        onCreateNewMeal = onCreateNewMeal,
                        onCookMeal = onCookMeal,
                        onEditMeal = onEditMeal,
                        onShareMeal = onShareMeal,
                        onJumpToRecipe = onJumpToRecipe,
                        onSelectRecipe = onSelectRecipe,
                        onShareRecipe = onShareRecipe,
                        onToggleFavorite = onToggleFavorite,
                        onInspectNutrition = onInspectNutrition,
                        onRequestCollectionCover = onRequestCollectionCover
                    )
                    isFiltering -> booksFlatSearchResultsItems(
                        filtered = filtered,
                        layers = layers,
                        timersByRecipeId = timersByRecipeId,
                        isSelectionMode = isSelectionMode,
                        selectedRecipeIds = selectedRecipeIds,
                        expandedPreviewByBook = expandedPreviewByBook,
                        haptics = haptics,
                        onExpandedPreviewChange = { onExpandedPreviewChange(HashMap(it)) },
                        onToggleRecipeSelection = onToggleRecipeSelection,
                        onSelectRecipe = onSelectRecipe,
                        onShareRecipe = onShareRecipe,
                        onToggleFavorite = onToggleFavorite,
                        onRateRecipe = onRateRecipe
                    )
                    else -> booksListViewItems(
                        filteredMeals = filteredMeals,
                        groupedBooks = groupedBooks,
                        recipesById = recipesById,
                        collectionCovers = collectionCovers,
                        brand = brand,
                        layers = layers,
                        timersByRecipeId = timersByRecipeId,
                        isSelectionMode = isSelectionMode,
                        selectedRecipeIds = selectedRecipeIds,
                        selectedMealIds = selectedMealIds,
                        isMealsExpanded = isMealsExpanded,
                        expandedMealPreviewId = expandedMealPreviewId,
                        expandedBook = expandedBook,
                        expandedPreviewByBook = expandedPreviewByBook,
                        haptics = haptics,
                        onToggleMealsExpanded = onToggleMealsExpanded,
                        onExpandedMealPreviewChange = onExpandedMealPreviewChange,
                        onExpandedBookChange = onExpandedBookChange,
                        onExpandedPreviewChange = { onExpandedPreviewChange(HashMap(it)) },
                        onToggleRecipeSelection = onToggleRecipeSelection,
                        onToggleMealSelection = onToggleMealSelection,
                        onToggleCategorySelection = onToggleCategorySelection,
                        onCreateNewMeal = onCreateNewMeal,
                        onCookMeal = onCookMeal,
                        onEditMeal = onEditMeal,
                        onShareMeal = onShareMeal,
                        onToggleMealFavorite = onToggleMealFavorite,
                        onJumpToRecipe = onJumpToRecipe,
                        onSelectRecipe = onSelectRecipe,
                        onShareRecipe = onShareRecipe,
                        onToggleFavorite = onToggleFavorite,
                        onRateRecipe = onRateRecipe,
                        onInspectNutrition = onInspectNutrition,
                        onOrganizeCollection = onOrganizeCollection,
                        onRenameCollection = onRenameCollection,
                        onPrintCollectionPdf = onPrintCollectionPdf,
                        onChangeCollectionCover = onRequestCollectionCover,
                        onRemoveCollectionCover = onRemoveCollectionCover
                    )
                }
            }
        }


    }
}

@Composable
private fun BooksScreenModals(
    data: BooksModalHostData,
    callbacks: BooksModalHostCallbacks
) {
    BooksModalHost(data = data, callbacks = callbacks)
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun BooksScreen(
    recipes: List<Recipe>,
    meals: List<Meal> = emptyList(),
    activeSessions: List<ActiveCookingSession> = emptyList(),
    brand: BrandSkin,
    layers: WorkspaceLayers,
    deviceHub: KitchenDeviceHub,
    geminiApiKey: String,
    externalBusyLabel: String? = null,
    externalErrorMessage: String? = null,
    onDismissExternalError: () -> Unit = {},
    onSaveGeminiApiKey: (String) -> Unit,
    onSelectRecipe: (Recipe) -> Unit,
    onEditRecipe: (Recipe) -> Unit = {},
    onResumeSession: (ActiveCookingSession) -> Unit = {},
    onDismissSession: (String) -> Unit = {},
    onCreateNewRecipe: () -> Unit,
    onCreateNewMeal: () -> Unit = {},
    onCookMeal: (Meal) -> Unit = {},
    onEditMeal: (Meal) -> Unit = {},
    onUpdateMeal: (Meal) -> Unit = {},
    onToggleMealFavorite: (String) -> Unit = {},
    onDuplicateRecipe: (Recipe) -> Unit,
    onToggleFavorite: (String) -> Unit = {},
    onRateRecipe: (String, Int) -> Unit = { _, _ -> },
    onSaveRecipeNotes: (String, List<RecipeNote>) -> Unit = { _, _ -> },
    onRenameCollection: (String, String) -> Unit = { _, _ -> },
    onBulkAddToMeal: (Set<String>, String) -> Unit = { _, _ -> },
    onBulkRemoveFromMeal: (Set<String>, String) -> Unit = { _, _ -> },
    onBulkAddCategory: (Set<String>, Set<String>, String) -> Unit = { _, _, _ -> },
    onBulkRemoveCategory: (Set<String>, Set<String>, String) -> Unit = { _, _, _ -> },
    onBulkAddTag: (Set<String>, Set<String>, String) -> Unit = { _, _, _ -> },
    onBulkRemoveTag: (Set<String>, Set<String>, String) -> Unit = { _, _, _ -> },
    onBulkSetFavorite: (Set<String>, Set<String>, Boolean) -> Unit = { _, _, _ -> },
    onBulkRate: (Set<String>, Set<String>, Int) -> Unit = { _, _, _ -> },
    onBulkDelete: (Set<String>, Set<String>) -> Unit = { _, _ -> },
    onImportRawText: (String) -> Unit,
    onImportParsedRecipe: (Recipe) -> Unit,
    onImportRecipeBundle: (List<Recipe>, ImportDuplicateMode) -> Unit = { _, _ -> },
    onImportPackBundle: (RecipeTransferBundle, ImportDuplicateMode) -> Unit = { _, _ -> },
    onSmartImport: () -> Unit = {},
    openAddHubTrigger: Int = 0,
    tourNewShelfDialogTrigger: Int = 0,
    tourDismissShelfDialogTrigger: Int = 0,
    tourSaveDemoShelfTrigger: Int = 0,
    tourOpenSearchTrigger: Int = 0,
    tourCloseSearchTrigger: Int = 0,
    tourSelectDemoRecipesTrigger: Int = 0,
    tourClearSelectionTrigger: Int = 0,
    tourOpenExportTrigger: Int = 0,
    tourCloseExportTrigger: Int = 0,
    tourDemoShelfTitle: String = "",
    tourDemoShelfInclude: String = "",
    onOpenDevices: () -> Unit = {},
    onOpenLayers: () -> Unit,
    onOpenMealPlanner: () -> Unit,
    onOpenRunningList: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    defaultIncludeNotesInExport: Boolean = false,
    defaultRedactPrivateNotesInExport: Boolean = true,
    previewMealId: String? = null,
    onPreviewMealIdChange: (String?) -> Unit = {},
    expandedCollectionTitle: String? = null,
    onExpandedCollectionTitleChange: (String?) -> Unit = {},
    previewRecipeByShelf: Map<String, String> = emptyMap(),
    onPreviewRecipeByShelfChange: (Map<String, String>) -> Unit = {}
) {
    val tokens = LocalThemeTokens.current
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val focusManager = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    val listState = rememberSaveable(saver = LazyListState.Saver) { LazyListState() }
    val deviceState by deviceHub.state.collectAsState()
    val accentArgb = tokens.accent.toArgb()

    val localStore = remember(context) { LocalRecipeStore(context) }
    val scanQueueStore = remember(context) { ScanQueueStore(context) }

    var densityOverrides by remember(localStore) { mutableStateOf(localStore.loadDensityOverrides()) }
    var customSubstitutions by remember(localStore) { mutableStateOf(localStore.loadCustomSubstitutions()) }
    var conversionOverrides by remember(localStore) { mutableStateOf(localStore.loadConversionRuleOverrides()) }
    var collectionCovers by remember(localStore) { mutableStateOf(localStore.loadCollectionCovers()) }
    val coverArtConfig by remember(localStore) { mutableStateOf(localStore.loadCoverArtConfig()) }
    var smartShelves by remember(localStore) { mutableStateOf(localStore.loadSmartShelves()) }
    var viewMode by remember(localStore) { mutableStateOf(localStore.loadLibraryViewMode()) }
    var isExcludeExpanded by remember(localStore) { mutableStateOf(localStore.loadExcludeFilterExpanded()) }

    var showNewShelfDialog by rememberSaveable { mutableStateOf(false) }
    var savedRealShelvesBackup by remember { mutableStateOf<List<SmartShelf>?>(null) }

    LaunchedEffect(tourNewShelfDialogTrigger) {
        if (tourNewShelfDialogTrigger > 0) {
            if (savedRealShelvesBackup == null) savedRealShelvesBackup = smartShelves
            showNewShelfDialog = true
        }
    }
    LaunchedEffect(tourSaveDemoShelfTrigger) {
        if (tourSaveDemoShelfTrigger > 0) {
            if (savedRealShelvesBackup == null) savedRealShelvesBackup = smartShelves
            val demoShelf = SmartShelf(
                id = "tour_demo_quick_weeknight",
                title = tourDemoShelfTitle.ifBlank { "Quick Weeknight" },
                includeQuery = tourDemoShelfInclude.ifBlank { "#quick, \$chicken" }
            )
            smartShelves = listOf(demoShelf) + smartShelves.filterNot { it.id == demoShelf.id }
            showNewShelfDialog = false
        }
    }
    LaunchedEffect(tourDismissShelfDialogTrigger) {
        if (tourDismissShelfDialogTrigger > 0) {
            showNewShelfDialog = false
            savedRealShelvesBackup?.let { backup ->
                smartShelves = backup
                savedRealShelvesBackup = null
            }
        }
    }
    var editingShelf by remember { mutableStateOf<SmartShelf?>(null) }
    var pendingDeleteShelf by remember { mutableStateOf<SmartShelf?>(null) }
    var organizingCollection by remember { mutableStateOf<Pair<String, List<Recipe>>?>(null) }

    var scanQueueItems by remember(scanQueueStore) { mutableStateOf(scanQueueStore.loadQueue()) }
    var showScanInbox by rememberSaveable { mutableStateOf(false) }
    var isQueueWorkerRunning by remember { mutableStateOf(false) }
    var showQueueBookTitleDialog by rememberSaveable { mutableStateOf(false) }
    var showDiscardCookbookConfirm by remember { mutableStateOf(false) }
    var draftQueueBookTitle by rememberSaveable { mutableStateOf("") }
    var pendingBulkQueueUris by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var pendingBulkCameraUri by rememberSaveable { mutableStateOf<Uri?>(null) }
    var pendingKeystoneRequest by remember { mutableStateOf<Pair<Uri, KeystoneTarget>?>(null) }
    var pendingBulkCoverPath by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingBulkDocBlocks by remember { mutableStateOf<List<String>>(emptyList()) }
    var pendingBulkCoverCameraUri by rememberSaveable { mutableStateOf<Uri?>(null) }
    var pendingBatchTags by remember { mutableStateOf<List<String>>(emptyList()) }
    var pendingBatchCategories by remember { mutableStateOf<List<String>>(emptyList()) }
    var pendingBatchMeals by remember { mutableStateOf<List<String>>(emptyList()) }

    var includeQuery by rememberSaveable { mutableStateOf("") }
    var isSearchExpanded by rememberSaveable { mutableStateOf(false) }
    var excludeQuery by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(tourOpenSearchTrigger) {
        if (tourOpenSearchTrigger > 0) {
            isSearchExpanded = true
        }
    }
    LaunchedEffect(tourCloseSearchTrigger) {
        if (tourCloseSearchTrigger > 0) {
            isSearchExpanded = false
            includeQuery = ""
            excludeQuery = ""
        }
    }
    var favoritesOnlyFilter by rememberSaveable { mutableStateOf(false) }
    var showFilterSheet by rememberSaveable { mutableStateOf(false) }
    var showPinShelfDialog by rememberSaveable { mutableStateOf(false) }
    var draftShelfTitle by rememberSaveable { mutableStateOf("") }
    var showUtilityDrawer by remember { mutableStateOf(false) }

    var coverTargetCollection by rememberSaveable { mutableStateOf<String?>(null) }
    var showCoverSourceDialog by rememberSaveable { mutableStateOf(false) }
    var pendingCoverCameraUri by rememberSaveable { mutableStateOf<Uri?>(null) }

    var selectedRecipeIds by remember { mutableStateOf(setOf<String>()) }
    var selectedMealIds by remember { mutableStateOf(setOf<String>()) }
    var activeBulkMode by remember { mutableStateOf<BulkEditMode?>(null) }
    var showBulkDeleteConfirm by remember { mutableStateOf(false) }
    val isSelectionMode = selectedRecipeIds.isNotEmpty() || selectedMealIds.isNotEmpty()

    fun clearSelection() { selectedRecipeIds = emptySet(); selectedMealIds = emptySet(); activeBulkMode = null; showBulkDeleteConfirm = false }
    LaunchedEffect(tourSelectDemoRecipesTrigger) {
        if (tourSelectDemoRecipesTrigger > 0 && selectedRecipeIds.isEmpty()) {
            selectedRecipeIds = recipes.take(2).map { it.id }.toSet()
        }
    }
    LaunchedEffect(tourClearSelectionTrigger) {
        if (tourClearSelectionTrigger > 0) {
            clearSelection()
        }
    }
    BackHandler(enabled = isSelectionMode) { clearSelection() }

    var activeModal by rememberSaveable { mutableStateOf(ActiveModal.NONE) }
    LaunchedEffect(openAddHubTrigger) {
        if (openAddHubTrigger > 0) {
            activeModal = ActiveModal.ACTION_SHEET
        }
    }
    var discardConfirmTarget by remember { mutableStateOf<ActiveModal?>(null) }
    var pendingDismissSession by remember { mutableStateOf<ActiveCookingSession?>(null) }
    var inspectedNutrition by remember { mutableStateOf<NutritionSnapshot?>(null) }

    var draftApiKey by remember(geminiApiKey) { mutableStateOf(geminiApiKey) }
    var draftUrlText by rememberSaveable { mutableStateOf("") }
    var rawImportText by rememberSaveable { mutableStateOf("") }

    var renamingCollectionName by remember { mutableStateOf<String?>(null) }
    var draftCollectionRename by remember { mutableStateOf("") }
    var pendingDuplicateImport by remember { mutableStateOf<Pair<List<Recipe>, Int>?>(null) }

    var pendingDownloadContent by remember { mutableStateOf<String?>(null) }
    var pendingPdfDownloadSpec by remember { mutableStateOf<Pair<List<Recipe>, String>?>(null) }
    var activeRecipeQr by remember { mutableStateOf<Pair<Recipe, Bitmap>?>(null) }
    var exportFocusRecipe by remember { mutableStateOf<Recipe?>(null) }

    var pendingCameraUri by rememberSaveable { mutableStateOf<Uri?>(null) }
    var multiPageUriStrings by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
    val multiPageUris = remember(multiPageUriStrings) { multiPageUriStrings.map { Uri.parse(it) } }
    var multiPageUseAi by rememberSaveable { mutableStateOf(false) }
    var pendingQrCameraUri by rememberSaveable { mutableStateOf<Uri?>(null) }
    var pendingCameraAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    var isScanning by remember { mutableStateOf(false) }
    var scanStatusLabel by remember { mutableStateOf("Scanning...") }
    var scanErrorMessage by remember { mutableStateOf<String?>(null) }

    var isMealsExpanded by rememberSaveable { mutableStateOf(false) }
    var expandedMealPreviewId by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingScrollToRecipeKey by remember { mutableStateOf<String?>(null) }

    val recipesById = remember(recipes) { recipes.associateBy { it.id } }
    LaunchedEffect(tourOpenExportTrigger) {
        if (tourOpenExportTrigger > 0) {
            exportFocusRecipe = selectedRecipeIds.firstOrNull()?.let { recipesById[it] } ?: recipes.firstOrNull()
            activeModal = ActiveModal.EXPORT_SHEET
        }
    }
    LaunchedEffect(tourCloseExportTrigger) {
        if (tourCloseExportTrigger > 0 && activeModal == ActiveModal.EXPORT_SHEET) {
            activeModal = ActiveModal.NONE
            exportFocusRecipe = null
        }
    }
    val availableLibraryTags = remember(recipes, meals) {
        (recipes.flatMap { it.tags } + meals.flatMap { it.tags }).map { it.trim().removePrefix("#").lowercase() }.filter { it.isNotEmpty() }.distinct().sorted()
    }
    val availableCategories = remember(recipes, meals) {
        (recipes.flatMap { it.collections } + meals.flatMap { it.collections }).map { it.trim().removePrefix("&") }.filter { it.isNotEmpty() }.distinct().sortedBy { it.lowercase() }
    }
    val availableMealNames = remember(meals) { meals.map { it.name.trim() }.filter { it.isNotEmpty() }.distinct().sortedBy { it.lowercase() } }

    fun startQueueWorker() {
        if (isQueueWorkerRunning) return
        isQueueWorkerRunning = true
        scope.launch(Dispatchers.IO) {
            try {
                val hasPending = scanQueueStore.loadQueue().any {
                    it.status == ScanQueueStatus.PENDING || it.status == ScanQueueStatus.PROCESSING
                }
                if (!hasPending) return@launch
                BookScanQueueRunner.processNextWave(
                    context,
                    scanQueueStore,
                    geminiApiKey,
                    availableLibraryTags
                ) { updatedQueue ->
                    scope.launch {
                        withContext(Dispatchers.Main) {
                            scanQueueItems = updatedQueue
                        }
                    }
                }
            } finally {
                withContext(Dispatchers.Main) {
                    isQueueWorkerRunning = false
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        delay(1200L)
        startQueueWorker()
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) pendingCameraAction?.invoke() else scanErrorMessage = "Camera permission is required to scan recipes."
        pendingCameraAction = null
    }
    fun runWithCameraPermission(action: () -> Unit) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) action()
        else { pendingCameraAction = action; cameraPermissionLauncher.launch(Manifest.permission.CAMERA) }
    }

    val bulkCoverCameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val uri = pendingBulkCoverCameraUri; pendingBulkCoverCameraUri = null
        if (ok && uri != null) pendingKeystoneRequest = uri to KeystoneTarget.BULK_COVER else showQueueBookTitleDialog = true
    }
    val bulkCoverGalleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) pendingKeystoneRequest = uri to KeystoneTarget.BULK_COVER else showQueueBookTitleDialog = true
    }
    val bulkCameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val uri = pendingBulkCameraUri; pendingBulkCameraUri = null
        if (ok && uri != null) pendingKeystoneRequest = uri to KeystoneTarget.BULK_PAGE else showQueueBookTitleDialog = true
    }
    val bulkBookPickerLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(30)) { uris ->
        if (uris.isNotEmpty()) pendingBulkQueueUris = pendingBulkQueueUris + uris; showQueueBookTitleDialog = true
    }
    val bulkDocumentPickerLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let {
            DocumentBookImporter.extractTextFromDocument(context, it)
                .onSuccess { txt -> pendingBulkDocBlocks = pendingBulkDocBlocks + DocumentBookImporter.splitIntoRecipeBlocks(txt) }
                .onFailure { err -> scanErrorMessage = err.message ?: "Could not read document." }
        }
        showQueueBookTitleDialog = true
    }
    val coverCameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val uri = pendingCoverCameraUri; pendingCoverCameraUri = null
        if (ok && uri != null) pendingKeystoneRequest = uri to KeystoneTarget.COLLECTION_COVER else coverTargetCollection = null
    }
    val coverGalleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) pendingKeystoneRequest = uri to KeystoneTarget.COLLECTION_COVER else coverTargetCollection = null
    }
    val qrCameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val uri = pendingQrCameraUri; pendingQrCameraUri = null
        if (ok && uri != null) pendingKeystoneRequest = uri to KeystoneTarget.QR_SCAN
    }
    val qrGalleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let { pendingKeystoneRequest = it to KeystoneTarget.QR_SCAN }
    }
    val downloadFileLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("*/*")) { uri ->
        val txt = pendingDownloadContent; val pdf = pendingPdfDownloadSpec
        pendingDownloadContent = null; pendingPdfDownloadSpec = null
        uri?.let {
            when {
                pdf != null -> CookbookPdfExporter.writeCookbookPdfToUri(context, it, pdf.first, pdf.second, brand, accentArgb)
                txt != null -> RecipeExporter.writeTextToUri(context, it, txt)
                else -> Result.success(Unit)
            }.onFailure { err -> scanErrorMessage = err.message ?: "Export failed." }
        }
    }
    val photoPickerLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(10)) { uris ->
        when (uris.size) {
            1 -> pendingKeystoneRequest = uris.first() to KeystoneTarget.SINGLE_PAGE
            in 2..Int.MAX_VALUE -> { multiPageUriStrings = ArrayList(multiPageUriStrings + uris.map { it.toString() }); activeModal = ActiveModal.MULTI_PAGE_STAGING }
            else -> if (multiPageUriStrings.isNotEmpty()) activeModal = ActiveModal.MULTI_PAGE_STAGING
        }
    }
    val bundleFilePickerLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let {
            isScanning = true; scanStatusLabel = "Importing Pack..."; scanErrorMessage = null
            scope.launch {
                RecipeExporter.importBundleFromUri(context, it).onSuccess { bundle ->
                    if (bundle.meals.isNotEmpty()) onImportPackBundle(bundle, ImportDuplicateMode.UPDATE_EXISTING)
                    else {
                        val dupCount = bundle.recipes.count { inc ->
                            val cats = inc.collections.map { c -> c.lowercase() }.toSet()
                            recipes.any { ex -> ex.title.equals(inc.title, true) && ex.collections.any { c -> c.lowercase() in cats } }
                        }
                        if (dupCount > 0) pendingDuplicateImport = bundle.recipes to dupCount
                        else onImportRecipeBundle(bundle.recipes, ImportDuplicateMode.SKIP_DUPLICATES)
                    }
                }.onFailure { err -> scanErrorMessage = err.message ?: "Could not import bundle." }
                isScanning = false
            }
        }
    }
    val fullResCameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val uri = pendingCameraUri; pendingCameraUri = null
        if (ok && uri != null) pendingKeystoneRequest = uri to KeystoneTarget.SINGLE_PAGE
        else if (multiPageUriStrings.isNotEmpty()) activeModal = ActiveModal.MULTI_PAGE_STAGING
    }

    fun openRecipeQrDialog(recipe: Recipe) {
        RecipeQrCodec.encodeRecipeToQrPayload(recipe)
            .mapCatching { RecipeQrCodec.generateQrBitmap(it, sizePx = 760).getOrThrow() }
            .onSuccess { activeRecipeQr = recipe to it }
            .onFailure { scanErrorMessage = it.message ?: "Could not render QR code." }
    }

    fun processImageUris(uris: List<Uri>, useAi: Boolean) {
        if (uris.isEmpty()) return
        isScanning = true; scanStatusLabel = if (useAi) "Reading Handwriting..." else "Scanning Text..."; scanErrorMessage = null
        scope.launch {
            val res = if (useAi) GeminiVisionImporter.importHandwritingFromUris(context, uris, geminiApiKey, availableLibraryTags) { scanStatusLabel = it }
            else OcrRecipeImporter.importFromUris(context, uris) { scanStatusLabel = it }
            isScanning = false
            res.onSuccess(onImportParsedRecipe).onFailure { scanErrorMessage = it.message ?: "Could not extract recipe." }
        }
    }

    val includeTokens = remember(includeQuery) { LibraryFilterEngine.parseTokens(includeQuery) }
    val excludeTokens = remember(excludeQuery) { LibraryFilterEngine.parseTokens(excludeQuery) }
    val activeFilterCount = includeTokens.size + excludeTokens.size + (if (layers.ratingsEnabled && favoritesOnlyFilter) 1 else 0)
    val isFiltering = activeFilterCount > 0
    val filteredMeals = remember(meals, recipesById, includeQuery, excludeQuery, favoritesOnlyFilter, layers.ratingsEnabled) {
        LibraryFilterEngine.filterMeals(meals, recipesById, includeQuery, excludeQuery, favoritesOnlyFilter, layers.ratingsEnabled)
    }
    val filtered = remember(recipes, meals, includeQuery, excludeQuery, favoritesOnlyFilter, layers.ratingsEnabled) {
        LibraryFilterEngine.filterRecipes(recipes, meals, includeQuery, excludeQuery, favoritesOnlyFilter, layers.ratingsEnabled)
    }
    val groupedBooks = remember(filtered) {
        val map = linkedMapOf<String, MutableList<Recipe>>()
        filtered.forEach { rec -> rec.collections.forEach { map.getOrPut(it) { mutableListOf() }.add(rec) } }
        map.entries.toList().sortedBy { it.key.lowercase() }
    }
    var expandedBook by rememberSaveable { mutableStateOf(recipes.firstOrNull()?.collections?.firstOrNull()) }
    LaunchedEffect(groupedBooks) { if (expandedBook != null && groupedBooks.none { it.key == expandedBook }) expandedBook = groupedBooks.firstOrNull()?.key }
    var expandedPreviewByBook by rememberSaveable { mutableStateOf(HashMap<String, String?>()) }
    val effectiveBusy = isScanning || externalBusyLabel != null
    val effectiveBusyLabel = externalBusyLabel ?: scanStatusLabel
    val effectiveError = scanErrorMessage ?: externalErrorMessage

    LaunchedEffect(pendingScrollToRecipeKey) {
        val target = pendingScrollToRecipeKey ?: return@LaunchedEffect
        delay(60)
        listState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == target }?.index?.let { listState.animateScrollToItem(it) }
        pendingScrollToRecipeKey = null
    }

    fun clearAllFilters() { includeQuery = ""; excludeQuery = ""; favoritesOnlyFilter = false; isSearchExpanded = false; focusManager.clearFocus() }
    fun shareMealAsText(meal: Meal) {
        val text = buildString {
            appendLine(meal.name); if (meal.subtitle.isNotBlank()) appendLine(meal.subtitle); appendLine()
            meal.slots.forEach { slot ->
                val label = if (slot.isInlineCourse) slot.inlineTitle else recipesById[slot.recipeId]?.title ?: "Removed recipe"
                appendLine("• ${slot.role.label}: $label")
            }
            append("Shared from ${brand.fullDisplayName}")
        }.trim()
        RecipeExporter.launchTextShare(context, meal.name, text)
    }

    val timersByRecipeId = remember(deviceState.timers) { deviceState.timers.values.groupBy { it.recipeId } }
    val activeLayerCount = listOf(layers.nutritionEnabled, layers.mealPlannerEnabled, layers.utilityDrawerEnabled, layers.connectedKitchenEnabled, layers.ratingsEnabled).count { it }
    val activeQueueItems = remember(scanQueueItems) { scanQueueItems.filterNot { it.status == ScanQueueStatus.DISCARDED } }

    Scaffold(
        containerColor = tokens.background,
        floatingActionButtonPosition = FabPosition.Center,
        floatingActionButton = {
            if (isSelectionMode) {
                BulkSelectionBar(
                    selectedRecipeCount = selectedRecipeIds.size,
                    selectedMealCount = selectedMealIds.size,
                    ratingsEnabled = layers.ratingsEnabled,
                    onClear = ::clearSelection,
                    onOpenMode = { activeBulkMode = it },
                    onToggleFavoriteAll = {
                        val anyFav = selectedRecipeIds.any { recipesById[it]?.isFavorite == false } || selectedMealIds.any { id -> meals.firstOrNull { it.id == id }?.isFavorite == false }
                        onBulkSetFavorite(selectedRecipeIds, selectedMealIds, anyFav)
                    },
                    onExportSelected = {
                        exportFocusRecipe = selectedRecipeIds.firstOrNull()?.let { recipesById[it] }
                        activeModal = ActiveModal.EXPORT_SHEET
                    },
                    onDeleteSelected = { showBulkDeleteConfirm = true }
                )
            } else if (effectiveBusy) {
                ExtendedFloatingActionButton(onClick = {}, containerColor = tokens.surfaceElevated, contentColor = tokens.accent) {
                    Text(effectiveBusyLabel, fontWeight = FontWeight.Bold)
                }
            }
        }
    ) { innerPadding ->
        BooksContentBody(
            listState = listState,
            innerPadding = innerPadding,
            brand = brand,
            layers = layers,
            activeLayerCount = activeLayerCount,
            recipes = recipes,
            meals = meals,
            filtered = filtered,
            filteredMeals = filteredMeals,
            recipesById = recipesById,
            groupedBooks = groupedBooks,
            smartShelves = smartShelves,
            collectionCovers = collectionCovers,
            coverArtConfig = coverArtConfig,
            activeQueueItems = activeQueueItems,
            activeSessions = activeSessions,
            timersByRecipeId = timersByRecipeId,
            hasActiveTimers = deviceState.timers.isNotEmpty(),
            effectiveError = effectiveError,
            effectiveBusy = effectiveBusy,
            viewMode = viewMode,
            isSearchExpanded = isSearchExpanded,
            includeQuery = includeQuery,
            excludeQuery = excludeQuery,
            isExcludeExpanded = isExcludeExpanded,
            includeTokens = includeTokens,
            excludeTokens = excludeTokens,
            activeFilterCount = activeFilterCount,
            isFiltering = isFiltering,
            favoritesOnlyFilter = favoritesOnlyFilter,
            isSelectionMode = isSelectionMode,
            selectedRecipeIds = selectedRecipeIds,
            selectedMealIds = selectedMealIds,
            previewMealId = previewMealId,
            expandedCollectionTitle = expandedCollectionTitle,
            previewRecipeByShelf = previewRecipeByShelf,
            isMealsExpanded = isMealsExpanded,
            expandedMealPreviewId = expandedMealPreviewId,
            expandedBook = expandedBook,
            expandedPreviewByBook = expandedPreviewByBook,
            focusManager = focusManager,
            haptics = haptics,
            onIncludeQueryChange = { includeQuery = it },
            onExcludeQueryChange = { excludeQuery = it },
            onSearchExpandedChange = { isSearchExpanded = it },
            onToggleExcludeExpanded = { val next = !isExcludeExpanded; isExcludeExpanded = next; localStore.saveExcludeFilterExpanded(next) },
            onOpenFilterSheet = { showFilterSheet = true },
            onToggleViewMode = { val next = if (viewMode == LibraryViewMode.SHELF) LibraryViewMode.LIST else LibraryViewMode.SHELF; viewMode = next; localStore.saveLibraryViewMode(next) },
            onClearAllFilters = ::clearAllFilters,
            onHomeReset = {
                clearAllFilters()
                onExpandedCollectionTitleChange(null)
                onPreviewRecipeByShelfChange(emptyMap())
                onPreviewMealIdChange(null)
            },
            onToggleFavoritesOnly = { favoritesOnlyFilter = !favoritesOnlyFilter },
            onRemoveIncludeToken = { token -> includeQuery = LibraryFilterEngine.removeTokenFromQuery(includeQuery, token) },
            onRemoveExcludeToken = { token -> excludeQuery = LibraryFilterEngine.removeTokenFromQuery(excludeQuery, token) },
            onOpenPinShelf = { draftShelfTitle = ""; showPinShelfDialog = true },
            onOpenScanInbox = { showScanInbox = true },
            onResumeSession = onResumeSession,
            onRequestDismissSession = { pendingDismissSession = it },
            onDismissError = { scanErrorMessage = null; onDismissExternalError() },
            onQuickScanQr = { runWithCameraPermission { val u = createTempCaptureUri(context); pendingQrCameraUri = u; qrCameraLauncher.launch(u) } },
            onQuickImportFile = { bundleFilePickerLauncher.launch(arrayOf("*/*")) },
            onPreviewMealIdChange = onPreviewMealIdChange,
            onExpandedCollectionChange = onExpandedCollectionTitleChange,
            onPreviewRecipeByShelfChange = onPreviewRecipeByShelfChange,
            onToggleRecipeSelection = { selectedRecipeIds = if (it in selectedRecipeIds) selectedRecipeIds - it else selectedRecipeIds + it },
            onToggleMealSelection = { selectedMealIds = if (it in selectedMealIds) selectedMealIds - it else selectedMealIds + it },
            onToggleCategorySelection = { bookRecs ->
                val ids = bookRecs.map { it.id }.toSet()
                selectedRecipeIds = if (ids.all { it in selectedRecipeIds }) selectedRecipeIds - ids else selectedRecipeIds + ids
            },
            onEditShelf = { editingShelf = it },
            onDeleteShelf = { id -> pendingDeleteShelf = smartShelves.firstOrNull { it.id == id } },
            onMoveShelfUp = { id ->
                val i = smartShelves.indexOfFirst { it.id == id }
                if (i > 0) {
                    val m = smartShelves.toMutableList()
                    val item = m.removeAt(i)
                    m.add(i - 1, item)
                    smartShelves = m
                    localStore.saveSmartShelves(m)
                }
            },
            onMoveShelfDown = { id ->
                val i = smartShelves.indexOfFirst { it.id == id }
                if (i in 0 until smartShelves.lastIndex) {
                    val m = smartShelves.toMutableList()
                    val item = m.removeAt(i)
                    m.add(i + 1, item)
                    smartShelves = m
                    localStore.saveSmartShelves(m)
                }
            },
            onOpenNewShelfDialog = { showNewShelfDialog = true },
            onCreateNewMeal = onCreateNewMeal,
            onCookMeal = onCookMeal,
            onEditMeal = onEditMeal,
            onShareMeal = ::shareMealAsText,
            onToggleMealFavorite = onToggleMealFavorite,
            onJumpToRecipe = { rec ->
                clearAllFilters()
                val cat = rec.collections.first()
                expandedBook = cat
                expandedPreviewByBook = HashMap(expandedPreviewByBook + (cat to rec.id))
                pendingScrollToRecipeKey = "${cat}_${rec.id}"
            },
            onSelectRecipe = onSelectRecipe,
            onShareRecipe = { exportFocusRecipe = it; activeModal = ActiveModal.EXPORT_SHEET },
            onToggleFavorite = onToggleFavorite,
            onRateRecipe = onRateRecipe,
            onInspectNutrition = { inspectedNutrition = it },
            onRequestCollectionCover = { coverTargetCollection = it; showCoverSourceDialog = true },
            onToggleMealsExpanded = { isMealsExpanded = !isMealsExpanded },
            onExpandedMealPreviewChange = { expandedMealPreviewId = it },
            onExpandedBookChange = { expandedBook = it },
            onExpandedPreviewChange = { expandedPreviewByBook = it },
            onOrganizeCollection = { title, recs -> organizingCollection = title to recs },
            onRenameCollection = { renamingCollectionName = it; draftCollectionRename = it },
            onPrintCollectionPdf = { title, recs ->
                CookbookPdfExporter.createCookbookPdfUri(context, recs, title, brand, accentArgb)
                    .onSuccess { (u, n) -> RecipeExporter.launchFileShare(context, u, "application/pdf", n) }
            },
            onRemoveCollectionCover = { title ->
                val m = collectionCovers.toMutableMap().apply { remove(title.trim().lowercase()) }
                collectionCovers = m
                localStore.saveCollectionCovers(m)
            },
            onOpenDevices = onOpenDevices,
            onOpenUtilityDrawer = {
                densityOverrides = localStore.loadDensityOverrides()
                customSubstitutions = localStore.loadCustomSubstitutions()
                conversionOverrides = localStore.loadConversionRuleOverrides()
                showUtilityDrawer = true
            },
            onOpenMealPlanner = onOpenMealPlanner,
            onOpenRunningList = onOpenRunningList,
            onOpenExportSheet = { exportFocusRecipe = null; activeModal = ActiveModal.EXPORT_SHEET },
            onOpenActionSheet = { activeModal = ActiveModal.ACTION_SHEET },
            onOpenLayers = onOpenLayers
        )
    }

    val modalData = remember(
        brand, layers, viewMode, isSelectionMode, recipes, meals, recipesById, smartShelves,
        availableCategories, availableMealNames, availableLibraryTags, organizingCollection,
        previewMealId, previewRecipeByShelf, showNewShelfDialog, editingShelf, pendingDeleteShelf,
        showFilterSheet, includeQuery, excludeQuery, favoritesOnlyFilter, filtered.size,
        showPinShelfDialog, draftShelfTitle, showScanInbox, scanQueueItems, pendingKeystoneRequest,
        coverTargetCollection, showQueueBookTitleDialog, draftQueueBookTitle, pendingBulkCoverPath,
        pendingBulkQueueUris.size, pendingBulkDocBlocks.size, pendingBatchTags, pendingBatchCategories,
        pendingBatchMeals, showDiscardCookbookConfirm, showCoverSourceDialog, activeBulkMode,
        selectedRecipeIds, selectedMealIds, showBulkDeleteConfirm, inspectedNutrition, showUtilityDrawer,
        densityOverrides, conversionOverrides, customSubstitutions, activeRecipeQr, activeModal,
        multiPageUris, multiPageUseAi, geminiApiKey, renamingCollectionName, draftCollectionRename,
        pendingDuplicateImport, exportFocusRecipe, defaultIncludeNotesInExport, defaultRedactPrivateNotesInExport,
        draftUrlText, draftApiKey, rawImportText, pendingDismissSession, discardConfirmTarget
    ) {
        BooksModalHostData(
            brand = brand, layers = layers, viewMode = viewMode, isSelectionMode = isSelectionMode,
            recipes = recipes, meals = meals, recipesById = recipesById, smartShelves = smartShelves,
            availableCategories = availableCategories, availableMealNames = availableMealNames, availableLibraryTags = availableLibraryTags,
            organizingCollection = organizingCollection, previewMealId = previewMealId, previewRecipeByShelf = previewRecipeByShelf,
            showNewShelfDialog = showNewShelfDialog,
            tourDemoShelfTitle = tourDemoShelfTitle,
            tourDemoShelfInclude = tourDemoShelfInclude, editingShelf = editingShelf, pendingDeleteShelf = pendingDeleteShelf,
            showFilterSheet = showFilterSheet, includeQuery = includeQuery, excludeQuery = excludeQuery, favoritesOnlyFilter = favoritesOnlyFilter,
            filteredCount = filtered.size, showPinShelfDialog = showPinShelfDialog, draftShelfTitle = draftShelfTitle,
            showScanInbox = showScanInbox, scanQueueItems = scanQueueItems, pendingKeystoneRequest = pendingKeystoneRequest,
            coverTargetCollection = coverTargetCollection, showQueueBookTitleDialog = showQueueBookTitleDialog,
            draftQueueBookTitle = draftQueueBookTitle, pendingBulkCoverPath = pendingBulkCoverPath,
            queuedPageCount = pendingBulkQueueUris.size, queuedDocBlockCount = pendingBulkDocBlocks.size,
            pendingBatchTags = pendingBatchTags, pendingBatchCategories = pendingBatchCategories, pendingBatchMeals = pendingBatchMeals,
            showDiscardCookbookConfirm = showDiscardCookbookConfirm, showCoverSourceDialog = showCoverSourceDialog,
            activeBulkMode = activeBulkMode, selectedRecipeIds = selectedRecipeIds, selectedMealIds = selectedMealIds,
            showBulkDeleteConfirm = showBulkDeleteConfirm, inspectedNutrition = inspectedNutrition, showUtilityDrawer = showUtilityDrawer,
            densityOverrides = densityOverrides, conversionOverrides = conversionOverrides, customSubstitutions = customSubstitutions,
            activeRecipeQr = activeRecipeQr, multiPageUris = if (activeModal == ActiveModal.MULTI_PAGE_STAGING) multiPageUris else emptyList(),
            multiPageUseAi = multiPageUseAi, geminiApiKey = geminiApiKey, renamingCollectionName = renamingCollectionName,
            draftCollectionRename = draftCollectionRename, pendingDuplicateImport = pendingDuplicateImport,
            showExportSheet = activeModal == ActiveModal.EXPORT_SHEET, exportFocusRecipe = exportFocusRecipe,
            defaultIncludeNotesInExport = defaultIncludeNotesInExport,
            defaultRedactPrivateNotesInExport = defaultRedactPrivateNotesInExport,
            showActionSheet = activeModal == ActiveModal.ACTION_SHEET, showClonePicker = activeModal == ActiveModal.CLONE_PICKER,
            showUrlImport = activeModal == ActiveModal.URL_IMPORT, draftUrlText = draftUrlText,
            showApiKeyDialog = activeModal == ActiveModal.API_KEY, draftApiKey = draftApiKey,
            showPasteImport = activeModal == ActiveModal.PASTE_IMPORT, rawImportText = rawImportText,
            pendingDismissSession = pendingDismissSession,
            discardConfirmMessage = discardConfirmTarget?.let {
                when (it) {
                    ActiveModal.MULTI_PAGE_STAGING -> "Discard ${multiPageUris.size} queued page(s)?"
                    ActiveModal.URL_IMPORT -> "Discard the link you entered?"
                    ActiveModal.PASTE_IMPORT -> "Discard the recipe text you pasted?"
                    else -> "Discard changes?"
                }
            }
        )
    }

    val modalCallbacks = remember(localStore, scanQueueStore, context, geminiApiKey) {
        BooksModalHostCallbacks(
            onDismissOrganizeCollection = { organizingCollection = null },
            onUpsertShelf = { smartShelves = localStore.upsertSmartShelf(it) },
            onDeleteShelf = { smartShelves = localStore.deleteSmartShelf(it) },
            onDismissNewShelf = { showNewShelfDialog = false },
            onDismissEditingShelf = { editingShelf = null },
            onDismissDeleteShelf = { pendingDeleteShelf = null },
            onBulkAddTag = onBulkAddTag, onBulkRemoveTag = onBulkRemoveTag,
            onBulkAddCategory = onBulkAddCategory, onBulkRemoveCategory = onBulkRemoveCategory,
            onBulkAddToMeal = onBulkAddToMeal, onBulkRemoveFromMeal = onBulkRemoveFromMeal,
            onBulkRate = onBulkRate, onBulkDelete = onBulkDelete, onClearSelection = ::clearSelection,
            onPreviewMealIdChange = onPreviewMealIdChange, onPreviewRecipeByShelfChange = onPreviewRecipeByShelfChange,
            onSelectRecipe = onSelectRecipe, onEditRecipe = onEditRecipe, onToggleFavorite = onToggleFavorite,
            onRateRecipe = onRateRecipe, onSaveRecipeNotes = onSaveRecipeNotes,
            onOpenExportForRecipe = { exportFocusRecipe = it; activeModal = ActiveModal.EXPORT_SHEET },
            onInspectNutrition = { inspectedNutrition = it }, onDismissNutrition = { inspectedNutrition = null },
            onEditMeal = onEditMeal, onShareMeal = ::shareMealAsText, onCookMeal = onCookMeal,
            onToggleMealFavorite = onToggleMealFavorite, onUpdateMeal = onUpdateMeal,
            onOpenMealPlanner = onOpenMealPlanner, onOpenRunningList = onOpenRunningList,
            onIncludeQueryChange = { includeQuery = it }, onExcludeQueryChange = { excludeQuery = it },
            onFavoritesOnlyChange = { favoritesOnlyFilter = it }, onResetFilters = ::clearAllFilters,
            onDismissFilterSheet = { showFilterSheet = false },
            onOpenPinShelfFromFilter = { showFilterSheet = false; draftShelfTitle = ""; showPinShelfDialog = true },
            onDraftShelfTitleChange = { draftShelfTitle = it },
            onDismissPinShelf = { showPinShelfDialog = false; draftShelfTitle = ""; clearAllFilters() },
            onDismissScanInbox = { showScanInbox = false },
            onApproveScanItem = { item -> item.parsedRecipe?.let { onImportParsedRecipe(it); scanQueueItems = scanQueueStore.removeItem(item.id) } },
            onMergeScanItems = { prev, cur -> val r1 = prev.parsedRecipe; val r2 = cur.parsedRecipe; if (r1 != null && r2 != null) { scanQueueStore.updateItem(prev.id) { it.copy(parsedRecipe = mergeScannedRecipes(r1, r2)) }; scanQueueItems = scanQueueStore.removeItem(cur.id) } },
            onRetryScanItem = { scanQueueItems = scanQueueStore.grantFourMoreAttempts(it.id); startQueueWorker() },
            onDiscardScanItem = { scanQueueItems = scanQueueStore.removeItem(it.id) },
            onApproveAllReadyScans = { ready ->
                onImportRecipeBundle(ready.mapNotNull { it.parsedRecipe }, ImportDuplicateMode.KEEP_BOTH)
                var cur = scanQueueItems; ready.forEach { cur = scanQueueStore.removeItem(it.id) }; scanQueueItems = cur
            },
            onKeystoneCropped = { cropped, target ->
                pendingKeystoneRequest = null
                when (target) {
                    KeystoneTarget.BULK_COVER -> { saveCollectionCoverToInternalStorage(context, cropped)?.let { pendingBulkCoverPath = it }; showQueueBookTitleDialog = true }
                    KeystoneTarget.BULK_PAGE -> { pendingBulkQueueUris = pendingBulkQueueUris + cropped; showQueueBookTitleDialog = true }
                    KeystoneTarget.SINGLE_PAGE -> { multiPageUriStrings = ArrayList(multiPageUriStrings + cropped.toString()); activeModal = ActiveModal.MULTI_PAGE_STAGING }
                    KeystoneTarget.COLLECTION_COVER -> {
                        val book = coverTargetCollection; coverTargetCollection = null
                        book?.let { saveCollectionCoverToInternalStorage(context, cropped)?.let { p -> val m = collectionCovers.toMutableMap().apply { put(it.trim().lowercase(), p) }; collectionCovers = m; localStore.saveCollectionCovers(m) } }
                    }
                    KeystoneTarget.QR_SCAN -> {
                        isScanning = true; scanStatusLabel = "Reading Recipe QR..."
                        scope.launch { RecipeQrCodec.scanRecipeFromImageUri(context, cropped).onSuccess(onImportParsedRecipe).onFailure { scanErrorMessage = it.message }; isScanning = false }
                    }
                }
            },
            onKeystoneCanceled = { target ->
                pendingKeystoneRequest = null
                when (target) {
                    KeystoneTarget.BULK_COVER, KeystoneTarget.BULK_PAGE -> showQueueBookTitleDialog = true
                    KeystoneTarget.SINGLE_PAGE -> if (multiPageUriStrings.isNotEmpty()) activeModal = ActiveModal.MULTI_PAGE_STAGING
                    KeystoneTarget.COLLECTION_COVER -> coverTargetCollection = null
                    KeystoneTarget.QR_SCAN -> Unit
                }
            },
            onDraftQueueBookTitleChange = { draftQueueBookTitle = it },
            onBatchTagsChange = { pendingBatchTags = it }, onBatchCategoriesChange = { pendingBatchCategories = it }, onBatchMealsChange = { pendingBatchMeals = it },
            onCoverCamera = { showQueueBookTitleDialog = false; runWithCameraPermission { val u = createTempCaptureUri(context); pendingBulkCoverCameraUri = u; bulkCoverCameraLauncher.launch(u) } },
            onCoverGallery = { showQueueBookTitleDialog = false; bulkCoverGalleryLauncher.launch(it) },
            onRemoveBulkCover = { pendingBulkCoverPath = null },
            onAddPageCamera = { showQueueBookTitleDialog = false; runWithCameraPermission { val u = createTempCaptureUri(context); pendingBulkCameraUri = u; bulkCameraLauncher.launch(u) } },
            onAddPagesGallery = { showQueueBookTitleDialog = false; bulkBookPickerLauncher.launch(it) },
            onAddDocument = { showQueueBookTitleDialog = false; bulkDocumentPickerLauncher.launch(arrayOf("application/vnd.openxmlformats-officedocument.wordprocessingml.document", "text/plain")) },
            onStartQueue = {
                val title = draftQueueBookTitle.trim().ifBlank { "Cookbook Import" }
                pendingBulkCoverPath?.let { p -> val m = collectionCovers.toMutableMap().apply { put(title.lowercase(), p) }; collectionCovers = m; localStore.saveCollectionCovers(m) }
                val items = pendingBulkQueueUris.mapNotNull { u -> saveQueuedPageToInternalStorage(context, u)?.let { ScanQueueItem(bookTitle = title, imagePath = it, useAi = geminiApiKey.isNotBlank(), batchTags = pendingBatchTags, batchCategories = pendingBatchCategories, batchMeals = pendingBatchMeals) } }
                if (items.isNotEmpty()) { scanQueueItems = scanQueueStore.enqueue(items); startQueueWorker() }
                pendingBulkDocBlocks.forEach(onImportRawText)
                showQueueBookTitleDialog = false; pendingBulkCoverPath = null; pendingBulkQueueUris = emptyList(); pendingBulkDocBlocks = emptyList(); pendingBatchTags = emptyList(); pendingBatchCategories = emptyList(); pendingBatchMeals = emptyList(); draftQueueBookTitle = ""
            },
            onDismissQueueBookDialog = {
                if (draftQueueBookTitle.isNotBlank() || pendingBulkCoverPath != null || pendingBulkQueueUris.isNotEmpty() || pendingBulkDocBlocks.isNotEmpty()) showDiscardCookbookConfirm = true
                else showQueueBookTitleDialog = false
            },
            onConfirmDiscardCookbook = { showDiscardCookbookConfirm = false; showQueueBookTitleDialog = false; pendingBulkCoverPath = null; pendingBulkQueueUris = emptyList(); pendingBulkDocBlocks = emptyList(); draftQueueBookTitle = "" },
            onKeepEditingCookbook = { showDiscardCookbookConfirm = false },
            onDismissCoverSourceDialog = { showCoverSourceDialog = false; coverTargetCollection = null },
            onLaunchCoverCamera = { showCoverSourceDialog = false; runWithCameraPermission { val u = createTempCaptureUri(context); pendingCoverCameraUri = u; coverCameraLauncher.launch(u) } },
            onLaunchCoverGallery = { showCoverSourceDialog = false; coverGalleryLauncher.launch(it) },
            onDismissBulkMode = { activeBulkMode = null },
            onDismissBulkDeleteConfirm = { showBulkDeleteConfirm = false },
            onDismissUtilityDrawer = { showUtilityDrawer = false },
            onUpdateDensityOverride = { k, v -> val m = densityOverrides.toMutableMap().apply { if (v == null) remove(k) else put(k, v) }; densityOverrides = m; localStore.saveDensityOverrides(m) },
            onSaveCustomSubstitution = { sub -> val l = customSubstitutions.toMutableList().apply { val i = indexOfFirst { it.id == sub.id }; if (i >= 0) set(i, sub) else add(0, sub) }; customSubstitutions = l; localStore.saveCustomSubstitutions(l) },
            onDeleteCustomSubstitution = { subId -> val l = customSubstitutions.filterNot { it.id == subId }; customSubstitutions = l; localStore.saveCustomSubstitutions(l) },
            onDismissRecipeQr = { activeRecipeQr = null },
            onToggleMultiPageAi = { multiPageUseAi = it },
            onRequestApiKey = { activeModal = ActiveModal.API_KEY },
            onRemoveMultiPage = { multiPageUriStrings = ArrayList(multiPageUriStrings).apply { removeAt(it) } },
            onSnapMultiPage = { runWithCameraPermission { val u = createTempCaptureUri(context); pendingCameraUri = u; fullResCameraLauncher.launch(u) } },
            onAddMultiPagePhotos = { photoPickerLauncher.launch(it) },
            onScanMultiPage = { val q = multiPageUris; val ai = multiPageUseAi; multiPageUriStrings = arrayListOf(); activeModal = ActiveModal.NONE; processImageUris(q, ai) },
            onDismissMultiPage = { if (multiPageUris.isNotEmpty()) discardConfirmTarget = ActiveModal.MULTI_PAGE_STAGING else activeModal = ActiveModal.NONE },
            onRenameCollectionChange = { draftCollectionRename = it },
            onConfirmRenameCollection = { oldName, target -> renamingCollectionName = null; expandedBook = target; onRenameCollection(oldName, target) },
            onDismissRenameCollection = { renamingCollectionName = null },
            onChooseDuplicateMode = { list, mode -> pendingDuplicateImport = null; onImportRecipeBundle(list, mode) },
            onDismissDuplicateImport = { pendingDuplicateImport = null },
            onDismissExportSheet = { activeModal = ActiveModal.NONE; exportFocusRecipe = null },
            onExportError = { scanErrorMessage = it },
            onShowRecipeQr = ::openRecipeQrDialog,
            onRequestPdfDownload = { recs, title, name -> pendingPdfDownloadSpec = recs to title; pendingDownloadContent = null; activeModal = ActiveModal.NONE; exportFocusRecipe = null; downloadFileLauncher.launch(name) },
            onRequestTextDownload = { payload, name -> pendingDownloadContent = payload; pendingPdfDownloadSpec = null; activeModal = ActiveModal.NONE; exportFocusRecipe = null; downloadFileLauncher.launch(name) },
            onDismissActionSheet = { activeModal = ActiveModal.NONE },
            onOpenCameraScan = { activeModal = ActiveModal.NONE; multiPageUriStrings = arrayListOf(); multiPageUseAi = geminiApiKey.isNotBlank(); runWithCameraPermission { val u = createTempCaptureUri(context); pendingCameraUri = u; fullResCameraLauncher.launch(u) } },
            onOpenGalleryPhotos = { activeModal = ActiveModal.NONE; multiPageUriStrings = arrayListOf(); multiPageUseAi = geminiApiKey.isNotBlank(); photoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            onOpenQrCamera = { activeModal = ActiveModal.NONE; runWithCameraPermission { val u = createTempCaptureUri(context); pendingQrCameraUri = u; qrCameraLauncher.launch(u) } },
            onOpenQrGallery = { activeModal = ActiveModal.NONE; qrGalleryLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            onOpenUrlImport = { activeModal = ActiveModal.URL_IMPORT },
            onOpenPasteImport = { activeModal = ActiveModal.PASTE_IMPORT },
            onSmartImport = { activeModal = ActiveModal.NONE; onSmartImport() },
            onCreateBlank = { activeModal = ActiveModal.NONE; onCreateNewRecipe() },
            onCopyExisting = { activeModal = ActiveModal.CLONE_PICKER },
            onImportBundleFile = { activeModal = ActiveModal.NONE; bundleFilePickerLauncher.launch(arrayOf("*/*")) },
            onImportWholeBook = { activeModal = ActiveModal.NONE; draftQueueBookTitle = ""; pendingBulkCoverPath = null; pendingBulkQueueUris = emptyList(); pendingBulkDocBlocks = emptyList(); showQueueBookTitleDialog = true },
            onDuplicateRecipe = { activeModal = ActiveModal.NONE; onDuplicateRecipe(it) },
            onDismissClonePicker = { activeModal = ActiveModal.NONE },
            onDraftUrlChange = { draftUrlText = it },
            onSubmitUrl = {
                val url = draftUrlText; draftUrlText = ""; activeModal = ActiveModal.NONE; isScanning = true; scanStatusLabel = "Fetching Web Recipe..."
                scope.launch { WebRecipeImporter.importFromUrl(url, context) { scanStatusLabel = it }.onSuccess(onImportParsedRecipe).onFailure { scanErrorMessage = it.message }; isScanning = false }
            },
            onDismissUrlImport = { if (draftUrlText.isNotBlank()) discardConfirmTarget = ActiveModal.URL_IMPORT else activeModal = ActiveModal.NONE },
            onDraftApiKeyChange = { draftApiKey = it },
            onSaveApiKey = { onSaveGeminiApiKey(draftApiKey); activeModal = ActiveModal.NONE },
            onDismissApiKey = { activeModal = ActiveModal.NONE },
            onRawImportTextChange = { rawImportText = it },
            onSubmitRawImport = { val raw = rawImportText; rawImportText = ""; activeModal = ActiveModal.NONE; onImportRawText(raw) },
            onDismissPasteImport = { if (rawImportText.isNotBlank()) discardConfirmTarget = ActiveModal.PASTE_IMPORT else activeModal = ActiveModal.NONE },
            onConfirmDismissSession = { pendingDismissSession = null; onDismissSession(it.id) },
            onDismissSessionConfirm = { pendingDismissSession = null },
            onConfirmDiscardGeneric = {
                when (discardConfirmTarget) {
                    ActiveModal.MULTI_PAGE_STAGING -> multiPageUriStrings = arrayListOf()
                    ActiveModal.URL_IMPORT -> draftUrlText = ""
                    ActiveModal.PASTE_IMPORT -> rawImportText = ""
                    else -> Unit
                }
                discardConfirmTarget = null; activeModal = ActiveModal.NONE
            },
            onKeepEditingGeneric = { discardConfirmTarget = null }
        )
    }

    BooksScreenModals(data = modalData, callbacks = modalCallbacks)
}
