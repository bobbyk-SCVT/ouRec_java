/*
 * FILE MAP
 * - AppNavigation: top-level route/overlay router + wispy hoisted GlobalPulloutActionTab
 * - GlobalPulloutActionTab collapses on click-away via a transparent catch-scrim when expanded
 * - Mutually exclusive in-app wispy branded overlays wrapped in SaveableStateHolder
 * - Forwards appState.egressPolicy defaults into BooksScreen -> BooksModalHost -> LibraryExportSheet
 */
package com.local.recipebook.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.local.recipebook.RecipeBookAppState
import com.local.recipebook.core.theme.LocalThemeTokens
import com.local.recipebook.data.storage.LocalRecipeStore
import com.local.recipebook.domain.update.AppUpdateChecker
import com.local.recipebook.domain.update.AppUpdateInfo
import com.local.recipebook.ui.cooking.CookingScreen
import com.local.recipebook.ui.cooking.CookingUtilityDrawer
import com.local.recipebook.ui.cooking.MealCookingScreen
import com.local.recipebook.ui.editor.MealEditorScreen
import com.local.recipebook.ui.editor.RecipeEditorScreen
import com.local.recipebook.ui.library.BooksScreen
import com.local.recipebook.ui.library.MealPlanSheet
import com.local.recipebook.ui.shared.BrandSettingsSheet
import com.local.recipebook.ui.shared.BrandedOverlayFrame
import com.local.recipebook.ui.shared.KitchenDevicesSheet
import com.local.recipebook.ui.shared.LocalOverlayChrome
import com.local.recipebook.ui.shared.OverlayChrome
import com.local.recipebook.ui.shared.WispyHairlineDivider
import com.local.recipebook.ui.shared.WispyPrimaryButton
import kotlinx.coroutines.launch

@Composable
private fun GlobalPulloutActionTab(
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    showDevices: Boolean,
    hasActiveTimers: Boolean,
    showUtilityDrawer: Boolean,
    showMealPlanner: Boolean,
    showCart: Boolean,
    onOpenDevices: () -> Unit,
    onOpenUtilityDrawer: () -> Unit,
    onOpenMealPlanner: () -> Unit,
    onOpenCart: () -> Unit,
    onOpenLayers: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalThemeTokens.current
    val chrome = LocalOverlayChrome.current
    val iconTint = tokens.accent.copy(alpha = 0.82f)
    val tabRadius = chrome.cornerRadiusDp.dp
    val borderAlpha = chrome.hairlineBorderAlpha.coerceIn(0f, 1f)
    val railBorder = if (borderAlpha > 0f) {
        BorderStroke(
            OverlayChrome.InnerBorderWidth,
            if (expanded) tokens.accent.copy(alpha = (borderAlpha * 1.4f).coerceIn(0f, 1f))
            else tokens.accent.copy(alpha = (borderAlpha * 0.85f).coerceIn(0f, 1f))
        )
    } else null

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(topStart = tabRadius, bottomStart = tabRadius),
        color = tokens.surfaceElevated.copy(alpha = (chrome.itemFillAlpha + 0.36f).coerceIn(0.45f, 0.96f)),
        shadowElevation = 6.dp,
        border = railBorder
    ) {
        Column(
            modifier = Modifier
                .animateContentSize()
                .width(52.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (expanded) {
                IconButton(onClick = { onExpandedChange(false); onOpenLayers() }, modifier = Modifier.size(40.dp)) {
                    Icon(Icons.Rounded.Layers, "Layers", tint = iconTint, modifier = Modifier.size(19.dp))
                }
                IconButton(onClick = { onExpandedChange(false); onOpenSettings() }, modifier = Modifier.size(40.dp)) {
                    Icon(Icons.Rounded.Settings, "Settings", tint = iconTint, modifier = Modifier.size(19.dp))
                }
                if (showDevices || hasActiveTimers) {
                    IconButton(onClick = { onExpandedChange(false); onOpenDevices() }, modifier = Modifier.size(40.dp)) {
                        Icon(
                            Icons.AutoMirrored.Rounded.VolumeUp,
                            "Timers",
                            tint = if (hasActiveTimers) tokens.timerActive else iconTint,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
                if (showUtilityDrawer) {
                    IconButton(onClick = { onExpandedChange(false); onOpenUtilityDrawer() }, modifier = Modifier.size(40.dp)) {
                        Icon(Icons.Rounded.Build, "Kitchen Utility Drawer", tint = iconTint, modifier = Modifier.size(19.dp))
                    }
                }
                if (showMealPlanner || showCart) {
                    WispyHairlineDivider(modifier = Modifier.padding(horizontal = 8.dp), verticalPadding = 3.dp)
                }
                if (showMealPlanner) {
                    IconButton(onClick = { onExpandedChange(false); onOpenMealPlanner() }, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Rounded.CalendarMonth, "Meal Planner", tint = iconTint, modifier = Modifier.size(23.dp))
                    }
                }
                if (showCart) {
                    IconButton(onClick = { onExpandedChange(false); onOpenCart() }, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Rounded.ShoppingCart, "Running List", tint = iconTint, modifier = Modifier.size(23.dp))
                    }
                }
                WispyHairlineDivider(modifier = Modifier.padding(horizontal = 8.dp), verticalPadding = 1.dp)
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clickable { onExpandedChange(!expanded) },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (expanded) Icons.Rounded.KeyboardArrowDown else Icons.Rounded.ChevronLeft,
                    contentDescription = if (expanded) "Collapse actions" else "Open quick actions",
                    tint = if (hasActiveTimers && !expanded) tokens.timerActive else iconTint,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

@Composable
fun AppNavigation(appState: RecipeBookAppState) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current
    val deviceState by appState.deviceHub.state.collectAsState()
    var availableUpdate by remember { mutableStateOf<AppUpdateInfo?>(null) }

    val localStore = remember(context) { LocalRecipeStore(context) }
    var showGlobalUtilityDrawer by remember { mutableStateOf(false) }
    var railExpanded by rememberSaveable { mutableStateOf(false) }
    var densityOverrides by remember(localStore) { mutableStateOf(localStore.loadDensityOverrides()) }
    var customSubstitutions by remember(localStore) { mutableStateOf(localStore.loadCustomSubstitutions()) }
    var conversionOverrides by remember(localStore) { mutableStateOf(localStore.loadConversionRuleOverrides()) }

    val overlayStateHolder = rememberSaveableStateHolder()

    fun closeAllRailOverlays() {
        appState.showMealPlannerSheet = false
        appState.mealPlannerInitialTab = 0
        appState.mealPlannerExpandRunningList = false
        showGlobalUtilityDrawer = false
        appState.showDevicesSheet = false
        appState.showLayersSheet = false
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && AppUpdateChecker.shouldRunAutoCheck(context)) {
                AppUpdateChecker.recordAutoCheck(context)
                scope.launch {
                    val found = AppUpdateChecker.checkForUpdate(context)
                    if (found != null) availableUpdate = found
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            if (appState.isSandboxTourActive) {
                val tokens = LocalThemeTokens.current
                Surface(color = tokens.surfaceElevated.copy(alpha = 0.85f), modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .statusBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Sandbox Tour Active (tempStore • no egress)",
                            color = tokens.accent.copy(alpha = 0.88f),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                        TextButton(onClick = appState::exitTourSandbox) {
                            Text("Exit Tour", color = tokens.textPrimary.copy(alpha = 0.88f), fontSize = 12.sp)
                        }
                    }
                }
            }

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when {
                    appState.isCreatingNewMeal || appState.editingMeal != null -> {
                        BackHandler { appState.closeMealEditor() }
                        MealEditorScreen(
                            existingMeal = appState.editingMeal,
                            isExistingSavedMeal = !appState.isCreatingNewMeal && appState.editingMeal != null,
                            nutritionEnabled = appState.layers.nutritionEnabled,
                            availableLibraryTags = appState.allLibraryTags,
                            availableCollections = appState.allCollections,
                            availableRecipes = appState.recipes,
                            onSave = appState::saveMeal,
                            onDelete = appState::deleteMeal,
                            onCancel = appState::closeMealEditor
                        )
                    }

                    appState.isCreatingNew || appState.editingRecipe != null -> {
                        BackHandler { appState.closeEditor() }
                        RecipeEditorScreen(
                            existingRecipe = appState.editingRecipe,
                            isExistingSavedRecipe = !appState.isCreatingNew && appState.editingRecipe != null,
                            nutritionEnabled = appState.layers.nutritionEnabled,
                            availableLibraryTags = appState.allLibraryTags,
                            availableCollections = appState.allCollections,
                            availableRecipes = appState.recipes,
                            availableMeals = appState.savedMeals,
                            onSave = appState::saveRecipeWithMeals,
                            onDelete = appState::deleteRecipe,
                            onCancel = appState::closeEditor
                        )
                    }

                    appState.activeMeal != null -> {
                        val selectedMeal = appState.activeMeal!!
                        val existingSession = appState.activeSessions[selectedMeal.id]
                        BackHandler { appState.closeActiveCookingScreen() }
                        MealCookingScreen(
                            meal = selectedMeal,
                            allRecipes = appState.recipes,
                            deviceHub = appState.deviceHub,
                            nutritionEnabled = appState.layers.nutritionEnabled,
                            initialReadyTimeIso = appState.activeMealReadyTime,
                            initialStepIndex = existingSession?.currentStepIndex ?: 0,
                            initialCompletedStepIds = existingSession?.completedStepIds ?: emptySet(),
                            onUpdateSession = { stepIdx, total, runningTimers, completedIds ->
                                appState.markCookingActive(selectedMeal.id, selectedMeal.name, true, stepIdx, total, runningTimers, completedIds)
                            },
                            onFinishSession = { appState.finishCookingSession(selectedMeal.id) },
                            onBack = appState::closeActiveCookingScreen,
                            onEditMeal = { appState.activeMeal = null; appState.activeMealReadyTime = null; appState.editMeal(it) },
                            onOpenRecipe = { appState.activeMeal = null; appState.activeMealReadyTime = null; appState.activeRecipe = it }
                        )
                    }

                    appState.activeRecipe != null -> {
                        val selected = appState.activeRecipe!!
                        val existingSession = appState.activeSessions[selected.id]
                        BackHandler { appState.closeActiveCookingScreen() }
                        CookingScreen(
                            allRecipes = appState.recipes,
                            onSelectRelatedRecipe = { appState.activeRecipe = it },
                            recipe = selected,
                            brand = appState.brand,
                            layers = appState.layers,
                            deviceHub = appState.deviceHub,
                            weeklyMealPlan = appState.weeklyMealPlan,
                            conversionOverrides = appState.conversionOverrides,
                            initialStepIndex = existingSession?.currentStepIndex ?: 0,
                            initialCompletedStepIds = existingSession?.completedStepIds ?: emptySet(),
                            onUpdateSession = { stepIdx, total, runningTimers, completedIds ->
                                appState.markCookingActive(selected.id, selected.title, false, stepIdx, total, runningTimers, completedIds)
                            },
                            onFinishSession = { appState.finishCookingSession(selected.id) },
                            onSaveConversionOverride = appState::saveConversionOverride,
                            onResetConversionOverride = appState::resetConversionOverride,
                            onUpdateMealPlan = appState::updateMealPlan,
                            onBackToBooks = appState::closeActiveCookingScreen,
                            onEditRecipe = { appState.editingRecipe = selected },
                            onOpenDevices = { closeAllRailOverlays(); appState.showDevicesSheet = true },
                            onOpenMealPlanner = {
                                closeAllRailOverlays()
                                appState.mealPlannerInitialTab = 0
                                appState.mealPlannerExpandRunningList = false
                                appState.showMealPlannerSheet = true
                            },
                            onOpenLayers = { closeAllRailOverlays(); appState.showLayersSheet = true },
                            onOpenSettings = appState::closeActiveCookingScreen,
                            onSaveNotes = appState::updateRecipeNotes
                        )
                    }

                    else -> {
                        BooksScreen(
                            recipes = appState.recipes,
                            meals = appState.savedMeals,
                            activeSessions = appState.activeSessions.values.sortedByDescending { it.lastTouchedEpochMs },
                            brand = appState.brand,
                            layers = appState.layers,
                            deviceHub = appState.deviceHub,
                            geminiApiKey = appState.geminiApiKey,
                            externalBusyLabel = appState.externalImportBusyLabel,
                            externalErrorMessage = appState.externalImportError,
                            onDismissExternalError = { appState.externalImportError = null },
                            onSaveGeminiApiKey = appState::saveGeminiApiKey,
                            onSelectRecipe = {
                                appState.shelfPreviewRecipeByShelf = emptyMap()
                                appState.shelfPreviewMealId = null
                                appState.activeRecipe = it
                            },
                            onEditRecipe = appState::editRecipeFromShelfPreview,
                            onResumeSession = { session ->
                                if (session.isMeal) {
                                    appState.meals.firstOrNull { it.id == session.id }?.let { appState.activeMealReadyTime = null; appState.activeMeal = it }
                                } else {
                                    appState.recipes.firstOrNull { it.id == session.id }?.let { appState.activeRecipe = it }
                                }
                            },
                            onDismissSession = appState::finishCookingSession,
                            onCreateNewRecipe = appState::startNewRecipe,
                            onCreateNewMeal = appState::startNewMeal,
                            onCookMeal = { meal ->
                                appState.shelfPreviewMealId = null
                                appState.activeMealReadyTime = null
                                appState.activeMeal = meal
                            },
                            onEditMeal = appState::editMealFromShelfPreview,
                            onToggleMealFavorite = appState::toggleMealFavorite,
                            onDuplicateRecipe = appState::duplicateRecipe,
                            onToggleFavorite = appState::toggleFavorite,
                            onRateRecipe = appState::updateRating,
                            onSaveRecipeNotes = appState::updateRecipeNotes,
                            onRenameCollection = appState::renameCollection,
                            onBulkAddToMeal = appState::bulkAddToMeal,
                            onBulkRemoveFromMeal = appState::bulkRemoveFromMeal,
                            onBulkAddCategory = appState::bulkAddCategory,
                            onBulkRemoveCategory = appState::bulkRemoveCategory,
                            onBulkAddTag = appState::bulkAddTag,
                            onBulkRemoveTag = appState::bulkRemoveTag,
                            onBulkSetFavorite = appState::bulkSetFavorite,
                            onBulkRate = appState::bulkRate,
                            onBulkDelete = appState::bulkDelete,
                            onImportRawText = appState::openRawTextImport,
                            onImportParsedRecipe = appState::openParsedRecipeDraft,
                            onImportRecipeBundle = appState::importRecipeBundle,
                            onImportPackBundle = appState::importPackBundle,
                            onOpenDevices = { closeAllRailOverlays(); appState.showDevicesSheet = true },
                            onOpenLayers = { closeAllRailOverlays(); appState.showLayersSheet = true },
                            onOpenMealPlanner = {
                                closeAllRailOverlays()
                                appState.mealPlannerInitialTab = 0
                                appState.mealPlannerExpandRunningList = false
                                appState.showMealPlannerSheet = true
                            },
                            onOpenRunningList = { closeAllRailOverlays(); appState.openRunningListShortcut() },
                            onOpenSettings = { appState.showBrandSettingsSheet = true },
                            defaultIncludeNotesInExport = appState.egressPolicy.includeNotes,
                            defaultRedactPrivateNotesInExport = appState.egressPolicy.redactPrivateNotes,
                            previewMealId = appState.shelfPreviewMealId,
                            onPreviewMealIdChange = { appState.shelfPreviewMealId = it },
                            expandedCollectionTitle = appState.shelfExpandedCollectionTitle,
                            onExpandedCollectionTitleChange = { appState.shelfExpandedCollectionTitle = it },
                            previewRecipeByShelf = appState.shelfPreviewRecipeByShelf,
                            onPreviewRecipeByShelfChange = { appState.shelfPreviewRecipeByShelf = it }
                        )
                    }
                }
            }
        }

        // Mutually exclusive in-app wispy overlays inside root Box; SaveableStateHolder preserves each overlay's state
        when {
            appState.showMealPlannerSheet -> {
                overlayStateHolder.SaveableStateProvider("rail_meal_planner") {
                    BackHandler {
                        appState.showMealPlannerSheet = false
                        appState.mealPlannerInitialTab = 0
                        appState.mealPlannerExpandRunningList = false
                    }
                    MealPlanSheet(
                        recipes = appState.recipes,
                        meals = appState.meals,
                        mealPlan = appState.weeklyMealPlan,
                        mealReadyTimes = appState.mealReadyTimes,
                        ongoingGroceryItems = appState.ongoingGroceryItems,
                        brand = appState.brand,
                        nutritionEnabled = appState.layers.nutritionEnabled,
                        ratingsEnabled = appState.layers.ratingsEnabled,
                        includeNotesInCalendar = appState.egressPolicy.includeNotes,
                        redactPrivateNotes = appState.egressPolicy.redactPrivateNotes,
                        checkedGroceryKeys = appState.checkedGroceryKeys,
                        initialTab = appState.mealPlannerInitialTab,
                        initialExpandRunningList = appState.mealPlannerExpandRunningList,
                        onUpdateCheckedGroceryKeys = appState::updateCheckedGroceryKeys,
                        onUpdateMealPlan = appState::updateMealPlan,
                        onUpdateMealReadyTimes = appState::updateMealReadyTimes,
                        onUpdateOngoingGroceryItems = appState::updateOngoingGroceryItems,
                        onSelectRecipe = appState::openRecipeFromPlanner,
                        onCookMeal = appState::openMealFromPlanner,
                        onUpdateMeal = appState::saveMealNoClose,
                        onPromoteMealToLibrary = appState::promoteMealToLibrary,
                        onDismiss = {
                            appState.showMealPlannerSheet = false
                            appState.mealPlannerInitialTab = 0
                            appState.mealPlannerExpandRunningList = false
                        }
                    )
                }
            }

            showGlobalUtilityDrawer -> {
                overlayStateHolder.SaveableStateProvider("rail_utility_drawer") {
                    BackHandler { showGlobalUtilityDrawer = false }
                    CookingUtilityDrawer(
                        onDismiss = { showGlobalUtilityDrawer = false },
                        brand = appState.brand,
                        densityOverrides = densityOverrides,
                        onUpdateDensityOverride = { k, v ->
                            val m = densityOverrides.toMutableMap().apply { if (v == null) remove(k) else put(k, v) }
                            densityOverrides = m
                            localStore.saveDensityOverrides(m)
                        },
                        conversionOverrides = conversionOverrides,
                        customSubstitutions = customSubstitutions,
                        onSaveCustomSubstitution = { sub ->
                            val l = customSubstitutions.toMutableList().apply {
                                val i = indexOfFirst { it.id == sub.id }
                                if (i >= 0) set(i, sub) else add(0, sub)
                            }
                            customSubstitutions = l
                            localStore.saveCustomSubstitutions(l)
                        },
                        onDeleteCustomSubstitution = { subId ->
                            val l = customSubstitutions.filterNot { it.id == subId }
                            customSubstitutions = l
                            localStore.saveCustomSubstitutions(l)
                        }
                    )
                }
            }

            appState.showDevicesSheet -> {
                overlayStateHolder.SaveableStateProvider("rail_devices") {
                    val currentStepText = appState.activeRecipe?.steps?.firstOrNull()?.instruction
                    BackHandler { appState.showDevicesSheet = false }
                    KitchenDevicesSheet(
                        deviceHub = appState.deviceHub,
                        brand = appState.brand,
                        activeRecipeTitle = appState.activeRecipe?.title,
                        activeStepInstruction = currentStepText,
                        onJumpToRecipeId = { targetId ->
                            appState.recipes.firstOrNull { it.id == targetId }?.let { appState.activeRecipe = it }
                        },
                        onDismiss = { appState.showDevicesSheet = false }
                    )
                }
            }

            appState.showLayersSheet -> {
                overlayStateHolder.SaveableStateProvider("rail_layers") {
                    val tokens = LocalThemeTokens.current
                    BackHandler { appState.showLayersSheet = false }
                    BrandedOverlayFrame(
                        brand = appState.brand,
                        heightFraction = 0.65f,
                        onDismiss = { appState.showLayersSheet = false }
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 20.dp, vertical = 18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "Workspace Layers",
                                    color = tokens.textPrimary.copy(alpha = 0.92f),
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Medium,
                                    letterSpacing = 0.2.sp
                                )
                                IconButton(onClick = { appState.showLayersSheet = false }, modifier = Modifier.size(32.dp)) {
                                    Icon(Icons.Rounded.Close, "Close layers", tint = tokens.textSecondary.copy(alpha = 0.72f))
                                }
                            }
                            LayerSwitchRow("Nutrition & Macros", appState.layers.nutritionEnabled) { appState.updateLayers(appState.layers.copy(nutritionEnabled = it)) }
                            LayerSwitchRow("Kitchen Utility Drawer", appState.layers.utilityDrawerEnabled) { appState.updateLayers(appState.layers.copy(utilityDrawerEnabled = it)) }
                            LayerSwitchRow("Connected Kitchen & Timers", appState.layers.connectedKitchenEnabled) { appState.updateLayers(appState.layers.copy(connectedKitchenEnabled = it)) }
                            LayerSwitchRow("Weekly Meal Planner & Grocery", appState.layers.mealPlannerEnabled) { appState.updateLayers(appState.layers.copy(mealPlannerEnabled = it)) }
                            LayerSwitchRow("Favorites & 1–5 Star Ratings", appState.layers.ratingsEnabled) { appState.updateLayers(appState.layers.copy(ratingsEnabled = it)) }
                            WispyHairlineDivider()
                            LayerSwitchRow("Include Notes on Export", appState.egressPolicy.includeNotes) {
                                appState.egressPolicy = appState.egressPolicy.copy(includeNotes = it)
                            }
                            Spacer(Modifier.height(4.dp))
                            WispyPrimaryButton(
                                text = "Preview Guided Sandbox Tour (tempStore)",
                                onClick = { appState.showLayersSheet = false; appState.enterTourSandbox() },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        }

        // Transparent catch-scrim to collapse the expanded side rail on click-away
        if (railExpanded) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { railExpanded = false }
            )
        }

        // Always-accessible global side rail anchored on top of screens AND all in-app fixed-dialog overlays
        GlobalPulloutActionTab(
            expanded = railExpanded,
            onExpandedChange = { railExpanded = it },
            showDevices = appState.layers.connectedKitchenEnabled,
            hasActiveTimers = deviceState.timers.isNotEmpty(),
            showUtilityDrawer = appState.layers.utilityDrawerEnabled,
            showMealPlanner = appState.layers.mealPlannerEnabled,
            showCart = appState.layers.mealPlannerEnabled,
            onOpenDevices = {
                val wasOpen = appState.showDevicesSheet
                closeAllRailOverlays()
                appState.showDevicesSheet = !wasOpen
            },
            onOpenUtilityDrawer = {
                val wasOpen = showGlobalUtilityDrawer
                closeAllRailOverlays()
                if (!wasOpen) {
                    densityOverrides = localStore.loadDensityOverrides()
                    customSubstitutions = localStore.loadCustomSubstitutions()
                    conversionOverrides = localStore.loadConversionRuleOverrides()
                    showGlobalUtilityDrawer = true
                }
            },
            onOpenMealPlanner = {
                val wasOpen = appState.showMealPlannerSheet && appState.mealPlannerInitialTab == 0
                closeAllRailOverlays()
                if (!wasOpen) {
                    appState.mealPlannerInitialTab = 0
                    appState.mealPlannerExpandRunningList = false
                    appState.showMealPlannerSheet = true
                }
            },
            onOpenCart = {
                val wasOpen = appState.showMealPlannerSheet && appState.mealPlannerExpandRunningList
                closeAllRailOverlays()
                if (!wasOpen) {
                    appState.openRunningListShortcut()
                }
            },
            onOpenLayers = {
                val wasOpen = appState.showLayersSheet
                closeAllRailOverlays()
                appState.showLayersSheet = !wasOpen
            },
            onOpenSettings = { appState.showBrandSettingsSheet = true },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(bottom = 24.dp)
        )
    }

    // Main Settings stays as the sole ModalBottomSheet slide-up
    if (appState.showBrandSettingsSheet) {
        BrandSettingsSheet(
            brand = appState.brand,
            themeIndex = appState.themeIndex,
            onSelectThemeIndex = appState::selectTheme,
            onSaveBrand = appState::saveBrand,
            onDismiss = { appState.showBrandSettingsSheet = false }
        )
    }

    availableUpdate?.let { update ->
        val tokens = LocalThemeTokens.current
        AlertDialog(
            onDismissRequest = { availableUpdate = null },
            containerColor = tokens.surface,
            title = { Text("Update Available (v${update.versionName})", color = tokens.textPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(update.notes.ifBlank { "A newer version of the app is ready to download." }, color = tokens.textSecondary, fontSize = 13.sp)
                    if (update.orgUrl.isNotBlank()) {
                        Text(
                            text = "Learn about ${update.orgName.ifBlank { "this release's partner" }} ↗",
                            color = tokens.accent,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.clickable { AppUpdateChecker.openDownloadLink(context, update.orgUrl) }
                        )
                    }
                }
            },
            confirmButton = {
                WispyPrimaryButton(
                    text = "Download",
                    onClick = { availableUpdate = null; AppUpdateChecker.openDownloadLink(context, update.apkUrl) }
                )
            },
            dismissButton = { TextButton(onClick = { availableUpdate = null }) { Text("Later", color = tokens.textSecondary) } }
        )
    }
}

@Composable
private fun LayerSwitchRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val tokens = LocalThemeTokens.current
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = tokens.textPrimary.copy(alpha = 0.88f), fontSize = 14.5.sp)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}