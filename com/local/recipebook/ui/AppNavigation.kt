/*
 * ARCH CONTRACT — AppNavigation & GlobalPulloutActionTab
 * Role: Top-level route/overlay router and hoisted always-on-top lower-right vertical pullout blade menu.
 * Owns: Active screen routing, mutually exclusive wispy overlays (with SaveableStateHolder + return stack),
 *       GlobalPulloutActionTab expanded/collapsed state, click-away catch-scrim, and GuidedTourOverlay hosting.
 * Does NOT own: Individual screen/overlay internals, recipe persistence (RecipeBookAppState), or timer countdowns (KitchenDeviceHub).
 * Depends on: RecipeBookAppState, ui.shared.BrandedOverlayFrame, ui.shared.LocalOverlayChrome, ui.tour.GuidedTourOverlay, ui.tour.tourTarget
 * Invariant: GlobalPulloutActionTab MUST render at the root Box above all screens and BrandedOverlayFrame overlays;
 *            always auto-collapse on action tap; never invent competing floating FABs or secondary edge tabs.
 */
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
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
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
import com.local.recipebook.core.modal.TourTargetId
import com.local.recipebook.core.tour.TourRegistry
import com.local.recipebook.ui.shared.WispyPrimaryButton
import com.local.recipebook.ui.tour.GuidedTourOverlay
import com.local.recipebook.ui.tour.LocalTourAnchors
import com.local.recipebook.ui.tour.rememberTourAnchorRegistry
import com.local.recipebook.ui.tour.tourTarget
import android.os.Build
import com.local.recipebook.core.identity.PrefsInstallIdentityStore
import com.local.recipebook.data.schema.ActiveSessionMirror
import com.local.recipebook.data.schema.MirroredTimerSnapshot
import com.local.recipebook.data.schema.SessionSyncMode
import com.local.recipebook.data.storage.SafFolderSyncProvider
import com.local.recipebook.domain.devices.LocalSessionServer
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
private fun GlobalPulloutActionTab(
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    showDevices: Boolean,
    hasActiveTimers: Boolean,
    hasUnseenTours: Boolean = false,
    showFirstRunNudge: Boolean = false,
    showUtilityDrawer: Boolean,
    showMealPlanner: Boolean,
    showCart: Boolean,
    onOpenDevices: () -> Unit,
    onOpenUtilityDrawer: () -> Unit,
    onOpenMealPlanner: () -> Unit,
    onOpenCart: () -> Unit,
    onOpenLayers: () -> Unit,
    onOpenSettings: () -> Unit,
    onAddRecipe: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalThemeTokens.current
    val chrome = LocalOverlayChrome.current
    val iconTint = tokens.accent.copy(alpha = if (expanded) 0.88f else 0.68f)
    val tabRadius = chrome.cornerRadiusDp.dp
    val borderAlpha = chrome.hairlineBorderAlpha.coerceIn(0f, 1f)
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(topStart = (tabRadius + 6.dp), bottomStart = (tabRadius + 6.dp)),
        color = tokens.surface.copy(alpha = (chrome.itemFillAlpha * 0.45f).coerceIn(0.10f, 0.36f)),
        shadowElevation = 0.dp,
        border = if (borderAlpha > 0f) {
            BorderStroke(
                OverlayChrome.InnerBorderWidth,
                tokens.accent.copy(alpha = (borderAlpha * (if (expanded) 0.55f else 0.30f)).coerceIn(0f, 0.55f))
            )
        } else null
    ) {
        Column(
            modifier = Modifier
                .animateContentSize()
                .width(52.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (expanded) {
                IconButton(onClick = { onExpandedChange(false); onOpenLayers() }, modifier = Modifier.size(40.dp).tourTarget(TourTargetId.RAIL_LAYERS_ICON)) {
                    Icon(Icons.Rounded.Layers, "Layers", tint = iconTint, modifier = Modifier.size(19.dp))
                }
                IconButton(onClick = { onExpandedChange(false); onOpenSettings() }, modifier = Modifier.size(40.dp).tourTarget(TourTargetId.RAIL_SETTINGS_ICON)) {
                    Box {
                        Icon(Icons.Rounded.Settings, "Settings", tint = iconTint, modifier = Modifier.size(19.dp))
                        if (hasUnseenTours) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .size(7.dp)
                                    .background(tokens.accent, CircleShape)
                            )
                        }
                    }
                }
                if (showDevices || hasActiveTimers) {
                    IconButton(onClick = { onExpandedChange(false); onOpenDevices() }, modifier = Modifier.size(40.dp).tourTarget(TourTargetId.RAIL_SOUND_ICON)) {
                        Icon(
                            Icons.AutoMirrored.Rounded.VolumeUp,
                            "Timers",
                            tint = if (hasActiveTimers) tokens.timerActive else iconTint,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
                if (showUtilityDrawer) {
                    IconButton(onClick = { onExpandedChange(false); onOpenUtilityDrawer() }, modifier = Modifier.size(40.dp).tourTarget(TourTargetId.RAIL_UTILITY_ICON)) {
                        Icon(Icons.Rounded.Build, "Kitchen Utility Drawer", tint = iconTint, modifier = Modifier.size(19.dp))
                    }
                }
                if (showMealPlanner || showCart) {
                    WispyHairlineDivider(modifier = Modifier.padding(horizontal = 8.dp), verticalPadding = 3.dp)
                }
                if (showMealPlanner) {
                    IconButton(onClick = { onExpandedChange(false); onOpenMealPlanner() }, modifier = Modifier.size(48.dp).tourTarget(TourTargetId.RAIL_CALENDAR_ICON)) {
                        Icon(Icons.Rounded.CalendarMonth, "Meal Planner", tint = iconTint, modifier = Modifier.size(23.dp))
                    }
                }
                if (showCart) {
                    IconButton(onClick = { onExpandedChange(false); onOpenCart() }, modifier = Modifier.size(48.dp).tourTarget(TourTargetId.RAIL_CART_ICON)) {
                        Icon(Icons.Rounded.ShoppingCart, "Running List", tint = iconTint, modifier = Modifier.size(23.dp))
                    }
                }
            }
            // Keep Add/Import (+) always accessible above the chevron even when collapsed
            IconButton(
                onClick = { onExpandedChange(false); onAddRecipe() },
                modifier = Modifier
                    .size(44.dp)
                    .tourTarget(TourTargetId.RAIL_IMPORT_ICON)
            ) {
                Icon(Icons.Rounded.Add, "Add or Import Recipe", tint = iconTint, modifier = Modifier.size(23.dp))
            }
            WispyHairlineDivider(modifier = Modifier.padding(horizontal = 8.dp), verticalPadding = 1.dp)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { onExpandedChange(!expanded) },
                contentAlignment = Alignment.Center
            ) {
                Box {
                    Icon(
                        imageVector = if (expanded) Icons.Rounded.KeyboardArrowDown else Icons.Rounded.ChevronLeft,
                        contentDescription = if (expanded) "Collapse actions" else "Open quick tools",
                        tint = if (hasActiveTimers && !expanded) tokens.timerActive else iconTint,
                        modifier = Modifier.size(22.dp)
                    )
                    if ((hasUnseenTours || showFirstRunNudge) && !expanded) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .size(if (showFirstRunNudge) 7.dp else 6.dp)
                                .background(tokens.accent, CircleShape)
                        )
                    }
                }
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
    val identityStore = remember(context) { PrefsInstallIdentityStore(context) }
    val sessionServer = remember(context) { LocalSessionServer(context) }
    val sessionSyncMode by sessionServer.syncMode.collectAsState()
    val lanPeerMirrors by sessionServer.peerMirrors.collectAsState()
    var safPeerMirrors by remember { mutableStateOf<List<ActiveSessionMirror>>(emptyList()) }
    var localClaimedSteps by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    val allPeerMirrors = remember(lanPeerMirrors, safPeerMirrors) {
        (lanPeerMirrors.values + safPeerMirrors)
            .groupBy { it.deviceInstallId }
            .mapValues { (_, list) -> list.maxByOrNull { it.updatedAtEpochMs }!! }
            .values
            .sortedByDescending { it.updatedAtEpochMs }
    }

    DisposableEffect(sessionServer) {
        sessionServer.ensureStartedAndGetUrl()
        onDispose { sessionServer.stop() }
    }

    // Build and push debounced (4s) ActiveSessionMirror to LAN server + Household SAF sessions/ folder
    val activeRecipeNow = appState.activeRecipe
    val activeMealNow = appState.activeMeal
    val activeSessionNow = (activeRecipeNow?.id ?: activeMealNow?.id)?.let { appState.activeSessions[it] }
    LaunchedEffect(
        activeRecipeNow?.id,
        activeMealNow?.id,
        activeSessionNow?.currentStepIndex,
        activeSessionNow?.completedStepIds,
        localClaimedSteps,
        deviceState.timers
    ) {
        val profile = identityStore.loadUserProfile()
        val mirror = ActiveSessionMirror(
            deviceInstallId = profile.installId,
            deviceLabel = Build.MODEL.orEmpty().ifBlank { "Kitchen Device" },
            household = profile.effectiveHousehold,
            authorName = profile.displayName.trim(),
            activeRecipeId = activeRecipeNow?.id ?: activeMealNow?.id,
            activeRecipeTitle = activeRecipeNow?.title ?: activeMealNow?.name.orEmpty(),
            isMeal = activeMealNow != null,
            currentStepNumber = (activeSessionNow?.currentStepIndex ?: 0) + 1,
            completedStepIds = activeSessionNow?.completedStepIds.orEmpty(),
            claimedSteps = if (activeMealNow != null) localClaimedSteps else emptyMap(),
            activeTimers = deviceState.timers.values.map { t ->
                MirroredTimerSnapshot(
                    key = t.key,
                    label = t.label,
                    totalSeconds = t.totalSeconds,
                    remainingSeconds = t.remainingSeconds,
                    isRunning = t.isRunning,
                    isFinished = t.isFinished,
                    endTimeMillis = t.endTimeMillis,
                    ownerName = profile.displayName.trim()
                )
            },
            updatedAtEpochMs = System.currentTimeMillis()
        )
        sessionServer.updateLocalMirror(mirror)
        delay(4_000L)
        val savedUri = SafFolderSyncProvider.loadSavedTreeUri(context)
        val household = profile.effectiveHousehold
        if (savedUri != null && household.isNotBlank()) {
            val provider = SafFolderSyncProvider(context, savedUri)
            if (mirror.activeRecipeId != null || mirror.activeTimers.isNotEmpty()) {
                provider.pushSessionMirror(mirror)
            }
            provider.pullHouseholdSessionMirrors(profile.installId, household)
                .onSuccess { peers ->
                    safPeerMirrors = peers
                    if (peers.isNotEmpty() && sessionServer.syncMode.value == SessionSyncMode.SOLO) {
                        sessionServer.setSyncMode(SessionSyncMode.SYNCED)
                    }
                    val remoteTimers = peers.flatMap { it.activeTimers }
                    appState.deviceHub.updateRemoteTimers(remoteTimers)
                }
        }
    }
    var showGlobalUtilityDrawer by remember { mutableStateOf(false) }
    var railExpanded by rememberSaveable { mutableStateOf(false) }
    var hasExpandedRailOnce by remember(localStore) { mutableStateOf(localStore.hasExpandedPulloutRail()) }
    var devicesInitialTab by remember { mutableIntStateOf(0) }
    var devicesExpandDiagnostics by remember { mutableStateOf(false) }
    var densityOverrides by remember(localStore) { mutableStateOf(localStore.loadDensityOverrides()) }
    var customSubstitutions by remember(localStore) { mutableStateOf(localStore.loadCustomSubstitutions()) }
    var conversionOverrides by remember(localStore) { mutableStateOf(localStore.loadConversionRuleOverrides()) }

    val overlayStateHolder = rememberSaveableStateHolder()
    val tourAnchors = rememberTourAnchorRegistry()
    var activeTourStepIndex by rememberSaveable { mutableIntStateOf(0) }
    var activeTourManifestId by rememberSaveable { mutableStateOf(TourRegistry.CREATE_SHELF_TOUR_ID) }
    var returnToToursOnTourEnd by rememberSaveable { mutableStateOf(false) }
    var brandSettingsStartOnTours by rememberSaveable { mutableStateOf(false) }
    var brandSettingsStartOnStorage by rememberSaveable { mutableStateOf(false) }
    var tourHistory by remember(appState.showBrandSettingsSheet, appState.isSandboxTourActive) {
        mutableStateOf(localStore.loadCompletedTourVersions())
    }

    var overlayReturnStack by rememberSaveable { mutableStateOf(listOf<String>()) }

    fun currentActiveOverlayKey(): String? = when {
        appState.showBrandSettingsSheet -> "SETTINGS"
        appState.showMealPlannerSheet -> if (appState.mealPlannerExpandRunningList) "CART" else "PLANNER"
        showGlobalUtilityDrawer -> "UTILITY"
        appState.showDevicesSheet -> "DEVICES"
        appState.showLayersSheet -> "LAYERS"
        else -> null
    }

    fun closeAllFixedOverlays() {
        appState.showMealPlannerSheet = false
        appState.mealPlannerInitialTab = 0
        appState.mealPlannerExpandRunningList = false
        showGlobalUtilityDrawer = false
        appState.showDevicesSheet = false
        appState.showLayersSheet = false
        appState.showBrandSettingsSheet = false
    }

    fun openFixedOverlay(key: String) {
        val prev = currentActiveOverlayKey()
        if (prev == key) {
            // Tapping the already-open overlay toggles it closed and restores the previous one
            closeAllFixedOverlays()
            val restore = overlayReturnStack.lastOrNull()
            overlayReturnStack = if (restore != null) overlayReturnStack.dropLast(1) else emptyList()
            when (restore) {
                "PLANNER" -> {
                    appState.mealPlannerInitialTab = 0
                    appState.mealPlannerExpandRunningList = false
                    appState.showMealPlannerSheet = true
                }
                "CART" -> appState.openRunningListShortcut()
                "UTILITY" -> showGlobalUtilityDrawer = true
                "DEVICES" -> appState.showDevicesSheet = true
                "LAYERS" -> appState.showLayersSheet = true
                "SETTINGS" -> appState.showBrandSettingsSheet = true
            }
            return
        }
        if (prev != null) {
            overlayReturnStack = overlayReturnStack.filterNot { it == prev } + prev
        }
        closeAllFixedOverlays()
        when (key) {
            "PLANNER" -> {
                appState.mealPlannerInitialTab = 0
                appState.mealPlannerExpandRunningList = false
                appState.showMealPlannerSheet = true
            }
            "CART" -> appState.openRunningListShortcut()
            "UTILITY" -> {
                densityOverrides = localStore.loadDensityOverrides()
                customSubstitutions = localStore.loadCustomSubstitutions()
                conversionOverrides = localStore.loadConversionRuleOverrides()
                showGlobalUtilityDrawer = true
            }
            "DEVICES" -> appState.showDevicesSheet = true
            "LAYERS" -> appState.showLayersSheet = true
            "SETTINGS" -> appState.showBrandSettingsSheet = true
            "IMPORT" -> appState.openAddHub()
        }
    }

    fun dismissActiveOverlay() {
        closeAllFixedOverlays()
        val restore = overlayReturnStack.lastOrNull()
        overlayReturnStack = if (restore != null) overlayReturnStack.dropLast(1) else emptyList()
        when (restore) {
            "PLANNER" -> {
                appState.mealPlannerInitialTab = 0
                appState.mealPlannerExpandRunningList = false
                appState.showMealPlannerSheet = true
            }
            "CART" -> appState.openRunningListShortcut()
            "UTILITY" -> showGlobalUtilityDrawer = true
            "DEVICES" -> appState.showDevicesSheet = true
            "LAYERS" -> appState.showLayersSheet = true
            "SETTINGS" -> appState.showBrandSettingsSheet = true
        }
    }

    fun closeAllRailOverlays() {
        closeAllFixedOverlays()
    }

    fun closeAllOverlaysForTour() {
        overlayReturnStack = emptyList()
        closeAllFixedOverlays()
        railExpanded = false
        appState.dismissNewShelfForTour()
        appState.closeSearchForTour()
        appState.clearSelectionForTour()
        appState.closeExportForTour()
        devicesInitialTab = 0
        devicesExpandDiagnostics = false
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

    CompositionLocalProvider(LocalTourAnchors provides tourAnchors) {
        val rootFocusManager = LocalFocusManager.current
    val rootKeyboard = LocalSoftwareKeyboardController.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectTapGestures(onTap = {
                    rootFocusManager.clearFocus()
                    rootKeyboard?.hide()
                })
            }
    ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    when {
                        appState.isCreatingNewMeal || appState.editingMeal != null -> {
                            BackHandler { appState.closeMealEditor() }
                            MealEditorScreen(
                                existingMeal = appState.editingMeal,
                                isExistingSavedMeal = !appState.isCreatingNewMeal && appState.editingMeal != null,
                                nutritionEnabled = appState.layers.nutritionEnabled,
                                householdEnabled = appState.layers.householdEnabled,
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
                                householdEnabled = appState.layers.householdEnabled,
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
                                initialClaimedSteps = buildMap {
                                    allPeerMirrors
                                        .filter { it.isMeal && it.activeRecipeId == selectedMeal.id }
                                        .forEach { putAll(it.claimedSteps) }
                                    putAll(localClaimedSteps)
                                },
                                onClaimedStepsChange = { updatedClaims ->
                                    localClaimedSteps = updatedClaims
                                },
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
                                onSaveNotes = appState::updateRecipeNotes,
                                sessionSyncMode = sessionSyncMode,
                                peerMirrors = allPeerMirrors,
                                onJumpToPeerSession = { peer ->
                                    val targetId = peer.activeRecipeId ?: return@CookingScreen
                                    if (peer.isMeal) {
                                        appState.meals.firstOrNull { it.id == targetId }?.let {
                                            appState.activeRecipe = null
                                            appState.activeMealReadyTime = null
                                            appState.activeMeal = it
                                        }
                                    } else {
                                        appState.recipes.firstOrNull { it.id == targetId }?.let {
                                            appState.activeMeal = null
                                            appState.activeRecipe = it
                                        }
                                    }
                                }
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
                                onBulkSetShareWithGuests = appState::bulkSetShareWithGuests,
                                onBulkRate = appState::bulkRate,
                                onBulkDelete = appState::bulkDelete,
                                onImportRawText = appState::openRawTextImport,
                                onImportParsedRecipe = appState::openParsedRecipeDraft,
                                onImportRecipeBundle = appState::importRecipeBundle,
                                onImportPackBundle = appState::importPackBundle,
                                onSmartImport = {
                                    val cm = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
                                    val clipText = cm?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()?.trim().orEmpty()
                                    appState.pendingSharedIntake = com.local.recipebook.core.intake.SharedIntakePayload.Text(
                                        text = clipText.ifBlank { "" },
                                        sourceHint = if (clipText.isNotBlank()) "Clipboard" else "Smart Import"
                                    )
                                },
                                openAddHubTrigger = appState.openAddHubTrigger,
                                tourNewShelfDialogTrigger = appState.tourNewShelfDialogTrigger,
                                tourDismissShelfDialogTrigger = appState.tourDismissShelfDialogTrigger,
                                tourSaveDemoShelfTrigger = appState.tourSaveDemoShelfTrigger,
                                tourOpenSearchTrigger = appState.tourOpenSearchTrigger,
                                tourCloseSearchTrigger = appState.tourCloseSearchTrigger,
                                tourSelectDemoRecipesTrigger = appState.tourSelectDemoRecipesTrigger,
                                tourClearSelectionTrigger = appState.tourClearSelectionTrigger,
                                tourOpenExportTrigger = appState.tourOpenExportTrigger,
                                tourCloseExportTrigger = appState.tourCloseExportTrigger,
                                tourDemoShelfTitle = appState.tourDemoShelfTitle,
                                tourDemoShelfInclude = appState.tourDemoShelfInclude,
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
                appState.showBrandSettingsSheet -> {
                    overlayStateHolder.SaveableStateProvider("rail_settings") {
                        BackHandler {
                            brandSettingsStartOnTours = false
                            brandSettingsStartOnStorage = false
                            dismissActiveOverlay()
                        }
                        BrandSettingsSheet(
                            brand = appState.brand,
                            themeIndex = appState.themeIndex,
                            onSelectThemeIndex = appState::selectTheme,
                            onSaveBrand = appState::saveBrand,
                            completedTourVersions = tourHistory,
                            startOnToursExpanded = brandSettingsStartOnTours,
                            startOnStorageExpanded = brandSettingsStartOnStorage,
                            onLaunchTour = { manifest ->
                                closeAllOverlaysForTour()
                                returnToToursOnTourEnd = true
                                brandSettingsStartOnTours = false
                                brandSettingsStartOnStorage = false
                                activeTourManifestId = manifest.id
                                activeTourStepIndex = 0
                                val firstTarget = manifest.steps.firstOrNull { it.targetId != null }?.targetId
                                appState.enterTourSandbox(firstTarget)
                            },
                            onMarkAllToursComplete = {
                                TourRegistry.allManifests.forEach { manifest ->
                                    localStore.markTourCompleted(manifest.id, manifest.version)
                                }
                                tourHistory = TourRegistry.allManifests.associate { it.id to it.version }
                            },
                            onResetTourHistory = {
                                localStore.resetTourHistory()
                                tourHistory = emptyMap()
                            },
                            onDismiss = {
                                brandSettingsStartOnTours = false
                                brandSettingsStartOnStorage = false
                                dismissActiveOverlay()
                            }
                        )
                    }
                }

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
                            onDismiss = { dismissActiveOverlay() }
                        )
                    }
                }

                showGlobalUtilityDrawer -> {
                    overlayStateHolder.SaveableStateProvider("rail_utility_drawer") {
                        BackHandler { dismissActiveOverlay() }
                        CookingUtilityDrawer(
                            onDismiss = { dismissActiveOverlay() },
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
                        BackHandler { dismissActiveOverlay() }
                        KitchenDevicesSheet(
                            deviceHub = appState.deviceHub,
                            initialTab = devicesInitialTab,
                            expandDiagnostics = devicesExpandDiagnostics,
                            brand = appState.brand,
                            activeRecipeTitle = appState.activeRecipe?.title,
                            activeStepInstruction = currentStepText,
                            onJumpToRecipeId = { targetId ->
                                appState.recipes.firstOrNull { it.id == targetId }?.let { appState.activeRecipe = it }
                            },
                            onDismiss = { dismissActiveOverlay() }
                        )
                    }
                }

                appState.showLayersSheet -> {
                    overlayStateHolder.SaveableStateProvider("rail_layers") {
                        val tokens = LocalThemeTokens.current
                        BackHandler { dismissActiveOverlay() }
                        BrandedOverlayFrame(
                            brand = appState.brand,
                            heightFraction = 0.65f,
                            onDismiss = { dismissActiveOverlay() }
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
                                LayerSwitchRow("Household Sync & Guest Shelves", appState.layers.householdEnabled) { appState.updateLayers(appState.layers.copy(householdEnabled = it)) }
                                LayerSwitchRow("Multi-Cook & Brigade Roles", appState.layers.multiCookEnabled) { appState.updateLayers(appState.layers.copy(multiCookEnabled = it)) }
                                WispyHairlineDivider()
                                LayerSwitchRow("Include Notes on Export", appState.egressPolicy.includeNotes) {
                                    appState.egressPolicy = appState.egressPolicy.copy(includeNotes = it)
                                }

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
            val hasUnseenTours = remember(tourHistory) {
                TourRegistry.allManifests.any { (tourHistory[it.id] ?: 0) < it.version }
            }
            GlobalPulloutActionTab(
                expanded = railExpanded,
                onExpandedChange = { next ->
                    railExpanded = next
                    if (next && !hasExpandedRailOnce) {
                        hasExpandedRailOnce = true
                        localStore.markPulloutRailExpanded()
                    }
                },
                showDevices = appState.layers.connectedKitchenEnabled,
                hasActiveTimers = deviceState.timers.isNotEmpty(),
                hasUnseenTours = hasUnseenTours,
                showFirstRunNudge = !hasExpandedRailOnce,
                showUtilityDrawer = appState.layers.utilityDrawerEnabled,
                showMealPlanner = appState.layers.mealPlannerEnabled,
                showCart = appState.layers.mealPlannerEnabled,
                onOpenDevices = { openFixedOverlay("DEVICES") },
                onOpenUtilityDrawer = { openFixedOverlay("UTILITY") },
                onOpenMealPlanner = { openFixedOverlay("PLANNER") },
                onOpenCart = { openFixedOverlay("CART") },
                onOpenLayers = { openFixedOverlay("LAYERS") },
                onOpenSettings = { openFixedOverlay("SETTINGS") },
                onAddRecipe = { openFixedOverlay("IMPORT") },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(bottom = 24.dp)
                    .tourTarget(TourTargetId.PULLOUT_ACTION_TAB)
            )

            if (appState.isSandboxTourActive) {
                val manifest = TourRegistry.findById(activeTourManifestId) ?: TourRegistry.createCustomShelfTour
                // Tie global Hands-Free voice commands into the active tour, ignoring self-echo while TTS is speaking
                LaunchedEffect(manifest.id, activeTourStepIndex) {
                    appState.deviceHub.voiceCommands.collect { cmd ->
                        if (deviceState.isSpeaking) return@collect
                        val currentIdx = activeTourStepIndex.coerceIn(0, manifest.steps.lastIndex)
                        val currentStep = manifest.steps[currentIdx]
                        when (cmd) {
                            com.local.recipebook.domain.devices.KitchenVoiceCommand.NEXT_STEP -> {
                                if (currentIdx < manifest.steps.lastIndex) {
                                    activeTourStepIndex = currentIdx + 1
                                } else {
                                    appState.deviceHub.stopSpeaking()
                                    appState.dismissNewShelfForTour()
                                    localStore.markTourCompleted(manifest.id, manifest.version)
                                    activeTourStepIndex = 0
                                    appState.exitTourSandbox()
                                    if (returnToToursOnTourEnd) {
                                        returnToToursOnTourEnd = false
                                        brandSettingsStartOnTours = true
                                        appState.showBrandSettingsSheet = true
                                    }
                                }
                            }
                            com.local.recipebook.domain.devices.KitchenVoiceCommand.PREV_STEP -> {
                                if (currentIdx > 0) {
                                    activeTourStepIndex = currentIdx - 1
                                }
                            }
                            com.local.recipebook.domain.devices.KitchenVoiceCommand.READ_STEP -> {
                                appState.deviceHub.stopSpeaking()
                                appState.deviceHub.broadcastMessage("${currentStep.title}. ${currentStep.body}", forceVoice = false)
                            }
                            com.local.recipebook.domain.devices.KitchenVoiceCommand.STOP_SPEECH -> {
                                appState.deviceHub.stopSpeaking()
                            }
                            else -> Unit
                        }
                    }
                }
                GuidedTourOverlay(
                    manifest = manifest,
                    stepIndex = activeTourStepIndex.coerceIn(0, manifest.steps.lastIndex),
                    brand = appState.brand,
                    onStepIndexChange = { nextIdx ->
                        activeTourStepIndex = nextIdx
                        val nextStepId = manifest.steps.getOrNull(nextIdx)?.id
                        when (nextStepId) {
                            "rail_layers",
                            "rail_layers_peek",
                            "rail_settings",
                            "rail_sound",
                            "rail_utility",
                            "rail_export",
                            "rail_calendar",
                            "rail_cart",
                            "rail_import",
                            "shelf_fade_out" -> {
                                railExpanded = true
                            }
                            "tour_footer_settings" -> {
                                closeAllOverlaysForTour()
                                railExpanded = true
                            }
                            "bk_open_rail" -> {
                                brandSettingsStartOnStorage = false
                                appState.showBrandSettingsSheet = false
                                railExpanded = false
                            }
                            "bk_settings_icon" -> {
                                brandSettingsStartOnStorage = false
                                appState.showBrandSettingsSheet = false
                                railExpanded = true
                            }
                            "bk_profile",
                            "bk_household",
                            "bk_guests" -> {
                                railExpanded = false
                                brandSettingsStartOnTours = false
                                brandSettingsStartOnStorage = true
                                appState.showBrandSettingsSheet = true
                            }
                            "bk_done" -> {
                                brandSettingsStartOnStorage = false
                                appState.showBrandSettingsSheet = false
                                railExpanded = false
                            }
                            "rail_done",
                            "shelf_peek" -> {
                                railExpanded = false
                            }
                            "tok_hash",
                            "tok_dollar",
                            "tok_percent",
                            "tok_amp_at" -> {
                                appState.openSearchForTour()
                            }
                            "tok_done" -> {
                                appState.closeSearchForTour()
                            }
                            "pp_open_rail",
                            "pg_open_rail",
                            "ps_open_rail",
                            "snd_open_rail",
                            "spk_open_rail",
                            "ai_open_rail" -> {
                                appState.showMealPlannerSheet = false
                                appState.showDevicesSheet = false
                                railExpanded = false
                            }
                            "snd_tap_icon",
                            "spk_tap_icon" -> {
                                appState.showDevicesSheet = false
                                railExpanded = true
                            }
                            "snd_alarm_sound",
                            "snd_voice_picker",
                            "snd_spoken_alerts" -> {
                                railExpanded = false
                                devicesInitialTab = 1
                                devicesExpandDiagnostics = false
                                appState.showDevicesSheet = true
                            }
                            "snd_hands_free" -> {
                                railExpanded = false
                                devicesInitialTab = 2
                                devicesExpandDiagnostics = false
                                appState.showDevicesSheet = true
                            }
                            "snd_chime",
                            "spk_routing",
                            "spk_chime_test" -> {
                                railExpanded = false
                                devicesInitialTab = 3
                                devicesExpandDiagnostics = false
                                appState.showDevicesSheet = true
                            }
                            "spk_ai_voice",
                            "spk_webhook",
                            "spk_diagnostics" -> {
                                railExpanded = false
                                devicesInitialTab = 3
                                devicesExpandDiagnostics = true
                                appState.showDevicesSheet = true
                            }
                            "snd_done",
                            "spk_done" -> {
                                railExpanded = false
                                appState.showDevicesSheet = false
                                appState.showMealPlannerSheet = false
                                appState.closeSearchForTour()
                                appState.clearSelectionForTour()
                            }
                            "ai_set_key_link" -> {
                                railExpanded = false
                                appState.showDevicesSheet = false
                                appState.showMealPlannerSheet = false
                                appState.openAddHub()
                            }
                            "ai_done" -> {
                                appState.showDevicesSheet = false
                            }
                            "ms_intro",
                            "ms_done",
                            "export_wall",
                            "tour_done" -> {
                                appState.clearSelectionForTour()
                            }
                            "ms_bar",
                            "ms_organize",
                            "ms_favorite",
                            "ms_rate",
                            "ms_export",
                            "ms_delete",
                            "ms_clear",
                            "ob_bulk_bar",
                            "ob_bulk_organize",
                            "ob_bulk_favorite",
                            "ob_bulk_rate",
                            "ob_bulk_export",
                            "ob_bulk_delete",
                            "ob_bulk_clear" -> {
                                appState.selectDemoRecipesForTour()
                            }
                            "pp_tap_calendar",
                            "pg_tap_cart",
                            "ps_tap_calendar" -> {
                                appState.showMealPlannerSheet = false
                                railExpanded = true
                            }
                            "ps_tap_surprise_tab" -> {
                                railExpanded = false
                                appState.mealPlannerInitialTab = 0
                                appState.mealPlannerExpandRunningList = false
                                appState.showMealPlannerSheet = true
                            }
                            "pp_date_strip",
                            "pp_tab",
                            "pp_servings",
                            "pp_peek_notes",
                            "pp_calendar_export" -> {
                                appState.mealPlannerInitialTab = 0
                                appState.mealPlannerExpandRunningList = false
                                appState.showMealPlannerSheet = true
                            }
                            "pg_intro",
                            "pg_tab",
                            "pg_scope",
                            "pg_running_list",
                            "pg_share" -> {
                                appState.mealPlannerInitialTab = 1
                                appState.mealPlannerExpandRunningList = false
                                appState.showMealPlannerSheet = true
                            }
                            "ps_intro",
                            "ps_filters",
                            "ps_add_day" -> {
                                appState.mealPlannerInitialTab = 2
                                appState.mealPlannerExpandRunningList = false
                                appState.showMealPlannerSheet = true
                            }
                            "pp_done",
                            "pg_done",
                            "ps_done" -> {
                                appState.showMealPlannerSheet = false
                            }
                            "shelf_enter_title" -> {
                                appState.tourDemoShelfTitle = "Quick Weeknight"
                                appState.tourDemoShelfInclude = ""
                                appState.openNewShelfForTour()
                            }
                            "shelf_enter_rules" -> {
                                appState.tourDemoShelfTitle = "Quick Weeknight"
                                appState.tourDemoShelfInclude = "#quick, \$chicken"
                                appState.openNewShelfForTour()
                            }
                            "shelf_celebrate" -> {
                                appState.saveDemoShelfForTour()
                            }
                            "shelf_fade_out" -> {
                                appState.dismissNewShelfForTour()
                            }
                        }
                    },
                    onStepAction = { stepId ->
                        when (stepId) {
                            "shelf_tap_add" -> appState.openNewShelfForTour()
                            "shelf_tap_save" -> appState.saveDemoShelfForTour()
                            "rail_open",
                            "bk_open_rail" -> railExpanded = true
                            "bk_settings_icon" -> {
                                railExpanded = false
                                brandSettingsStartOnTours = false
                                brandSettingsStartOnStorage = true
                                appState.showBrandSettingsSheet = true
                            }
                            "tok_open_search" -> appState.openSearchForTour()
                            "pp_open_rail",
                            "pg_open_rail",
                            "ps_open_rail",
                            "snd_open_rail",
                            "spk_open_rail",
                            "ai_open_rail" -> railExpanded = true
                            "snd_tap_icon",
                            "spk_tap_icon",
                            "ai_tap_add" -> {
                                railExpanded = false
                                appState.showDevicesSheet = true
                            }
                            "pp_tap_calendar" -> {
                                railExpanded = false
                                appState.mealPlannerInitialTab = 0
                                appState.mealPlannerExpandRunningList = false
                                appState.showMealPlannerSheet = true
                            }
                            "pg_tap_cart" -> {
                                railExpanded = false
                                appState.mealPlannerInitialTab = 1
                                appState.mealPlannerExpandRunningList = false
                                appState.showMealPlannerSheet = true
                            }
                            "ps_tap_calendar" -> {
                                railExpanded = false
                                appState.mealPlannerInitialTab = 0
                                appState.mealPlannerExpandRunningList = false
                                appState.showMealPlannerSheet = true
                            }
                            "ps_tap_surprise_tab" -> {
                                appState.mealPlannerInitialTab = 2
                                appState.mealPlannerExpandRunningList = false
                                appState.showMealPlannerSheet = true
                            }
                        }
                    },
                    onSpeakStep = { speech ->
                        appState.deviceHub.stopSpeaking()
                        appState.deviceHub.broadcastMessage(speech, forceVoice = false)
                    },
                    onLaunchLinkedTour = { linkedId ->
                        appState.deviceHub.stopSpeaking()
                        val nextManifest = TourRegistry.findById(linkedId)
                        if (nextManifest != null) {
                            closeAllOverlaysForTour()
                            activeTourManifestId = nextManifest.id
                            activeTourStepIndex = 0
                        }
                    },
                    onComplete = { completed ->
                        appState.deviceHub.stopSpeaking()
                        appState.dismissNewShelfForTour()
                        localStore.markTourCompleted(completed.id, completed.version)
                        activeTourStepIndex = 0
                        appState.exitTourSandbox()
                        if (returnToToursOnTourEnd) {
                            returnToToursOnTourEnd = false
                            brandSettingsStartOnTours = true
                            appState.showBrandSettingsSheet = true
                        }
                    },
                    onExit = {
                        appState.deviceHub.stopSpeaking()
                        appState.dismissNewShelfForTour()
                        activeTourStepIndex = 0
                        appState.exitTourSandbox()
                        if (returnToToursOnTourEnd) {
                            returnToToursOnTourEnd = false
                            brandSettingsStartOnTours = true
                            appState.showBrandSettingsSheet = true
                        }
                    }
                )
            }
        }
    }

    // Unified 4-bucket Smart Import triage sheet (M2-M5)
    appState.pendingSharedIntake?.let { intakePayload ->
        BackHandler { appState.pendingSharedIntake = null }
        com.local.recipebook.ui.shared.SharedIntakeSheet(
            payload = intakePayload,
            brand = appState.brand,
            recipes = appState.recipes,
            onDismiss = { appState.pendingSharedIntake = null },
            onSnapPayloadChange = { appState.pendingSharedIntake = it },
            geminiApiKey = appState.geminiApiKey,
            onAddGroceries = { candidates ->
                val existingNames = appState.ongoingGroceryItems.map { it.name.lowercase() }.toSet()
                val newItems = candidates
                    .filter { it.cleanName.lowercase() !in existingNames }
                    .distinctBy { it.cleanName.lowercase() }
                    .map { c ->
                        com.local.recipebook.data.storage.OngoingGroceryItem(
                            id = java.util.UUID.randomUUID().toString(),
                            name = c.cleanName,
                            category = c.aisle.displayName
                        )
                    }
                if (newItems.isNotEmpty()) {
                    appState.updateOngoingGroceryItems(appState.ongoingGroceryItems + newItems)
                }
            },
            onImportRecipeText = { rawText ->
                scope.launch { appState.handleIncomingSharedText(context, rawText) }
            },
            onImportRecipeImages = { uris ->
                if (uris.size == 1) {
                    scope.launch { appState.handleIncomingSharedImage(context, uris.first()) }
                } else if (uris.size > 1) {
                    val scanQueueStore = com.local.recipebook.data.storage.ScanQueueStore(context)
                    val items = uris.mapNotNull { u ->
                        com.local.recipebook.ui.library.saveQueuedPageToInternalStorage(context, u)?.let { path ->
                            com.local.recipebook.data.storage.ScanQueueItem(
                                bookTitle = "Shared Pages",
                                imagePath = path,
                                useAi = appState.geminiApiKey.isNotBlank()
                            )
                        }
                    }
                    if (items.isNotEmpty()) {
                        scanQueueStore.enqueue(items)
                        scope.launch(kotlinx.coroutines.Dispatchers.IO) {
                            com.local.recipebook.domain.ingest.BookScanQueueRunner.processNextWave(
                                context,
                                scanQueueStore,
                                appState.geminiApiKey,
                                appState.allLibraryTags
                            ) { }
                        }
                    }
                }
            },
            onAttachCoverPhoto = { recipeId, imageUri ->
                val copied = com.local.recipebook.core.intake.IntakeUriCopier.copyToInternalCache(context, imageUri, "covers")
                if (copied != null) {
                    val target = appState.recipes.firstOrNull { it.id == recipeId }
                    if (target != null) {
                        appState.saveRecipe(target.copy(imagePath = copied.absolutePath))
                    }
                }
            },
            onSavePlanNote = { dayLabel, noteText ->
                val key = dayLabel.lowercase()
                val current = appState.weeklyMealPlan[key].orEmpty()
                if (noteText.isNotBlank() && noteText !in current) {
                    appState.updateMealPlan(appState.weeklyMealPlan + (key to (current + noteText)))
                }
            },
            onSaveRecipeNote = { recipeId, text ->
                val target = appState.recipes.firstOrNull { it.id == recipeId }
                if (target != null) {
                    val today = java.time.LocalDate.now().toString()
                    val newNote = com.local.recipebook.data.schema.RecipeNote(
                        id = java.util.UUID.randomUUID().toString(),
                        type = "tip",
                        date = today,
                        text = text
                    )
                    appState.updateRecipeNotes(recipeId, target.notes + newNote)
                }
            },
            onSaveCustomSubstitution = { ingredient, replacement ->
                val existing = localStore.loadCustomSubstitutions()
                val updated = listOf(
                    com.local.recipebook.data.storage.CustomSubstitution(
                        ingredient = ingredient,
                        replacement = replacement
                    )
                ) + existing
                localStore.saveCustomSubstitutions(updated)
                customSubstitutions = updated
            }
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
