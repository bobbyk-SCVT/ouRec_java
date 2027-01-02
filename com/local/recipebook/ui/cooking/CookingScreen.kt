/*
 * ARCH CONTRACT — CookingScreen
 * Role: Single-recipe active cooking mode with 1/3-band step anchor, timers, scaling, substitutions, and quick notes.
 * Owns: Active step focus, expand-all toggle, serving/unit scaling UI state, BOM check state, and bottom quick note editor.
 * Does NOT own: Active timer countdowns (KitchenDeviceHub) or persistent recipe storage (RecipeBookAppState).
 * Depends on: domain.devices.KitchenDeviceHub, domain.math.EquipmentConverter, domain.math.ServingScaler, ui.cooking.BomHeader, ui.cooking.StepCards
 * Invariant: Respect keepScreenOn when connectedKitchenEnabled; delegate all persistent note/recipe mutations via callbacks.
 */
/*
 * FILE MAP
 * - CookingScreen: recipe cook-mode with 1/3-band step anchor, top read-only Notes briefing (tap-to-scroll),
 *   Expand/Collapse All, timers, BOM, QR, and rotation-safe bottom quick note editor
 */
package com.local.recipebook.ui.cooking

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.UnfoldLess
import androidx.compose.material.icons.rounded.UnfoldMore
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.local.recipebook.core.branding.BrandSkin
import com.local.recipebook.core.modules.WorkspaceLayers
import com.local.recipebook.core.theme.LocalThemeTokens
import com.local.recipebook.data.schema.IngredientItem
import com.local.recipebook.data.schema.Recipe
import com.local.recipebook.data.schema.RecipeNote
import com.local.recipebook.data.storage.LocalRecipeStore
import com.local.recipebook.domain.devices.KitchenDeviceHub
import com.local.recipebook.domain.devices.KitchenVoiceCommand
import com.local.recipebook.domain.export.RecipeQrCodec
import com.local.recipebook.domain.ingest.IngredientLineParser
import com.local.recipebook.domain.math.ConversionRule
import com.local.recipebook.domain.math.EquipmentConverter
import com.local.recipebook.domain.math.ServingScaler
import com.local.recipebook.domain.math.UnitSystem
import com.local.recipebook.domain.subs.IngredientSwap
import kotlinx.coroutines.launch
import com.local.recipebook.data.schema.ActiveSessionMirror
import com.local.recipebook.data.schema.SessionSyncMode
import java.time.LocalDate
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items

private val COOKING_NOTE_STATUS_ORDER = listOf("note", "tip", "amendment", "important", "caution")

private fun nextCookingNoteStatus(current: String): String {
    val idx = COOKING_NOTE_STATUS_ORDER.indexOf(current.trim().lowercase())
    return if (idx < 0 || idx == COOKING_NOTE_STATUS_ORDER.lastIndex) COOKING_NOTE_STATUS_ORDER.first()
    else COOKING_NOTE_STATUS_ORDER[idx + 1]
}

private fun cookingNoteStatusLabel(type: String): String = when (type.trim().lowercase()) {
    "tip" -> "TIP"
    "amendment" -> "AMEND"
    "important" -> "IMPORTANT"
    "caution", "danger", "attention" -> "CAUTION"
    "cook_log" -> "LOG"
    else -> "NOTE"
}

@Composable
private fun cookingNoteStatusColor(type: String): Color {
    val tokens = LocalThemeTokens.current
    return when (type.trim().lowercase()) {
        "caution", "danger" -> MaterialTheme.colorScheme.error
        "important", "attention" -> tokens.timerActive
        else -> tokens.accent
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CookingScreen(
    recipe: Recipe,
    brand: BrandSkin,
    layers: WorkspaceLayers,
    deviceHub: KitchenDeviceHub,
    allRecipes: List<Recipe> = emptyList(),
    weeklyMealPlan: Map<String, List<String>> = emptyMap(),
    conversionOverrides: Map<String, ConversionRule> = emptyMap(),
    initialStepIndex: Int = 0,
    initialCompletedStepIds: Set<String> = emptySet(),
    onUpdateSession: (
        currentStepIndex: Int,
        totalSteps: Int,
        runningTimerCount: Int,
        completedStepIds: Set<String>
    ) -> Unit = { _, _, _, _ -> },
    onFinishSession: () -> Unit = {},
    onSaveConversionOverride: (ConversionRule) -> Unit = {},
    onResetConversionOverride: (String) -> Unit = {},
    onUpdateMealPlan: (Map<String, List<String>>) -> Unit = {},
    onToggleFavorite: (String) -> Unit = {},
    onRateRecipe: (String, Int) -> Unit = { _, _ -> },
    onSaveNotes: (String, List<RecipeNote>) -> Unit = { _, _ -> },
    onSelectRelatedRecipe: (Recipe) -> Unit = {},
    onBackToBooks: () -> Unit,
    onEditRecipe: () -> Unit,
    onOpenDevices: () -> Unit = {},
    onOpenMealPlanner: () -> Unit = {},
    onOpenLayers: () -> Unit,
    onOpenSettings: () -> Unit = {},
    sessionSyncMode: SessionSyncMode = SessionSyncMode.SOLO,
    peerMirrors: List<ActiveSessionMirror> = emptyList(),
    onJumpToPeerSession: (ActiveSessionMirror) -> Unit = {}
) {
    val tokens = LocalThemeTokens.current
    val context = LocalContext.current
    val view = LocalView.current
    val focusManager = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    val deviceState by deviceHub.state.collectAsState()
    val localStore = remember(context) { LocalRecipeStore(context) }

    var densityOverrides by remember(localStore) {
        mutableStateOf(localStore.loadDensityOverrides())
    }
    var customSubstitutions by remember(localStore) {
        mutableStateOf(localStore.loadCustomSubstitutions())
    }

    var activeStep by rememberSaveable(recipe.id) {
        mutableIntStateOf((initialStepIndex + 1).coerceAtLeast(1))
    }
    var expandAllSteps by rememberSaveable(recipe.id) { mutableStateOf(false) }
    var completedStepIds by remember(recipe.id) { mutableStateOf(initialCompletedStepIds) }
    var checkedBom by remember(recipe.id) { mutableStateOf(setOf<String>()) }
    var showPlanDayDialog by remember(recipe.id) { mutableStateOf(false) }
    var showUtilityDrawer by remember(recipe.id) { mutableStateOf(false) }
    var recipeQrBitmap by remember(recipe.id) { mutableStateOf<Bitmap?>(null) }
    var qrErrorMsg by remember(recipe.id) { mutableStateOf<String?>(null) }

    val leadNote = recipe.notes.firstOrNull()
    var bottomNoteText by rememberSaveable(recipe.id, leadNote?.text) {
        mutableStateOf(leadNote?.text.orEmpty())
    }
    var bottomNoteType by rememberSaveable(recipe.id, leadNote?.type) {
        mutableStateOf(leadNote?.type ?: "note")
    }
    var bottomNotePrivate by rememberSaveable(recipe.id, leadNote?.isPrivate) {
        mutableStateOf(leadNote?.isPrivate ?: false)
    }

    var targetServings by remember(recipe.id) { mutableIntStateOf(recipe.baseServings) }
    var unitSystem by remember(recipe.id) { mutableStateOf(UnitSystem.ORIGINAL) }
    var activeSwaps by remember(recipe.id) { mutableStateOf(mapOf<String, IngredientSwap>()) }
    var stepTimeDeltasSec by remember(recipe.id) { mutableStateOf(mapOf<Int, Int>()) }

    val pairedRecipes = remember(recipe.id, recipe.relatedRecipeIds, allRecipes) {
        if (allRecipes.isEmpty() || recipe.relatedRecipeIds.isEmpty()) emptyList()
        else recipe.relatedRecipeIds.distinct().mapNotNull { id ->
            allRecipes.firstOrNull { it.id == id && it.id != recipe.id }
        }
    }
    val referencedByRecipes = remember(recipe.id, allRecipes) {
        if (allRecipes.isEmpty()) emptyList()
        else allRecipes.filter { other ->
            other.id != recipe.id && recipe.id in other.relatedRecipeIds && recipe.id !in recipe.relatedRecipeIds
        }
    }
    val lineageRootId = remember(recipe.id, recipe.provenance) {
        com.local.recipebook.ui.library.recipeLineageRootId(recipe)
    }
    val siblingForks = remember(recipe.id, lineageRootId, allRecipes) {
        if (allRecipes.isEmpty()) emptyList()
        else allRecipes.filter { other ->
            other.id != recipe.id && com.local.recipebook.ui.library.recipeLineageRootId(other) == lineageRootId
        }
    }
    var activeForkId by remember(lineageRootId) {
        mutableStateOf(localStore.loadActiveForkByLineage()[lineageRootId] ?: recipe.id)
    }

    val sourceRole = remember(recipe) { EquipmentConverter.detectSourceRole(recipe) }
    val compatibleRules = remember(sourceRole, conversionOverrides) {
        EquipmentConverter.getCompatibleRules(sourceRole, conversionOverrides)
    }
    var selectedRuleId by remember(recipe.id) { mutableStateOf<String?>(null) }
    var tuningRule by remember { mutableStateOf<ConversionRule?>(null) }

    val activeRule = remember(selectedRuleId, compatibleRules) {
        compatibleRules.firstOrNull { it.id == selectedRuleId }
    }
    val convertedResult = remember(recipe, activeRule) {
        EquipmentConverter.applyConversion(recipe, activeRule)
    }
    val totalCookDeltaMin = stepTimeDeltasSec.values.sum() / 60
    val displayRecipe = remember(recipe, convertedResult, stepTimeDeltasSec) {
        val adjustedSteps = convertedResult.convertedSteps.map { s ->
            val deltaSec = stepTimeDeltasSec[s.stepNumber] ?: 0
            val t = s.timer
            if (t != null && deltaSec != 0) {
                s.copy(timer = t.copy(durationSeconds = (t.durationSeconds + deltaSec).coerceAtLeast(60)))
            } else s
        }
        recipe.copy(
            cookMinutes = (recipe.cookMinutes + totalCookDeltaMin).coerceAtLeast(0),
            equipment = convertedResult.convertedEquipment,
            steps = adjustedSteps
        )
    }

    val runningTimerCount = remember(deviceState.timers, recipe.id) {
        deviceState.timers.values.count { it.recipeId == recipe.id && it.isRunning }
    }

    val progressFraction = if (displayRecipe.steps.isNotEmpty()) {
        (completedStepIds.size.toFloat() / displayRecipe.steps.size.toFloat()).coerceIn(0f, 1f)
    } else 0f

    val finishedTimers = remember(deviceState.timers) {
        deviceState.timers.values.filter { it.isFinished }
    }

    val hasTopNotesBriefing = recipe.notes.any { it.text.isNotBlank() }

    val listState = rememberLazyListState()
    var hasAnchoredOnce by remember(recipe.id) { mutableStateOf(false) }

    val preambleItemCount = remember(qrErrorMsg, finishedTimers.isNotEmpty(), hasTopNotesBriefing) {
        var count = 2 // meta_section + bom_header
        if (qrErrorMsg != null) count++
        if (finishedTimers.isNotEmpty()) count++
        if (hasTopNotesBriefing) count++
        count
    }

    val bottomNoteItemIndex = preambleItemCount + displayRecipe.steps.size

    LaunchedEffect(displayRecipe.steps.size) {
        if (displayRecipe.steps.isNotEmpty() && activeStep > displayRecipe.steps.size) {
            activeStep = displayRecipe.steps.size
        }
    }

    LaunchedEffect(activeStep, displayRecipe.steps.size, preambleItemCount) {
        if (displayRecipe.steps.isEmpty()) return@LaunchedEffect
        val stepIdx = displayRecipe.steps.indexOfFirst { it.stepNumber == activeStep }.coerceAtLeast(0)
        val targetIndex = preambleItemCount + stepIdx
        val viewportHeight = listState.layoutInfo.viewportSize.height
        val offsetPx = if (viewportHeight > 0) -(viewportHeight / 3) else 0
        if (!hasAnchoredOnce) {
            listState.scrollToItem(targetIndex, scrollOffset = offsetPx)
            hasAnchoredOnce = true
        } else {
            listState.animateScrollToItem(targetIndex, scrollOffset = offsetPx)
        }
    }

    LaunchedEffect(activeStep, runningTimerCount, completedStepIds, displayRecipe.steps.size) {
        if (activeStep > 1 || runningTimerCount > 0 || completedStepIds.isNotEmpty()) {
            onUpdateSession(activeStep - 1, displayRecipe.steps.size, runningTimerCount, completedStepIds)
        }
    }

    val scaledIngredients = remember(recipe, targetServings, unitSystem, densityOverrides) {
        ServingScaler.scaleIngredients(recipe, targetServings, unitSystem, densityOverrides)
    }

    fun commitBottomNote() {
        val trimmed = bottomNoteText.trim()
        val updatedNotes = when {
            trimmed.isEmpty() -> if (recipe.notes.isNotEmpty()) recipe.notes.drop(1) else emptyList()
            recipe.notes.isEmpty() -> listOf(
                RecipeNote(
                    id = "note_${System.currentTimeMillis()}",
                    type = bottomNoteType,
                    date = LocalDate.now().toString(),
                    text = trimmed,
                    stepRef = null,
                    isPrivate = bottomNotePrivate
                )
            )
            else -> listOf(
                recipe.notes.first().copy(
                    text = trimmed,
                    type = bottomNoteType,
                    isPrivate = bottomNotePrivate,
                    date = LocalDate.now().toString()
                )
            ) + recipe.notes.drop(1)
        }
        onSaveNotes(recipe.id, updatedNotes)
        focusManager.clearFocus()
    }

    LaunchedEffect(deviceHub, displayRecipe) {
        deviceHub.voiceCommands.collect { cmd ->
            val currentStepObj = displayRecipe.steps.firstOrNull { it.stepNumber == activeStep }
            when (cmd) {
                KitchenVoiceCommand.NEXT_STEP -> {
                    if (activeStep < displayRecipe.steps.size) {
                        val nextNum = activeStep + 1
                        activeStep = nextNum
                        if (deviceHub.state.value.autoReadAfterStepChange) {
                            displayRecipe.steps.firstOrNull { it.stepNumber == nextNum }?.let { nextStep ->
                                deviceHub.broadcastMessage("Step ${nextStep.stepNumber}: ${nextStep.title}. ${nextStep.instruction}", forceVoice = true)
                            }
                        }
                    }
                }
                KitchenVoiceCommand.PREV_STEP -> {
                    if (activeStep > 1) {
                        val prevNum = activeStep - 1
                        activeStep = prevNum
                        if (deviceHub.state.value.autoReadAfterStepChange) {
                            displayRecipe.steps.firstOrNull { it.stepNumber == prevNum }?.let { prevStep ->
                                deviceHub.broadcastMessage("Step ${prevStep.stepNumber}: ${prevStep.title}. ${prevStep.instruction}", forceVoice = true)
                            }
                        }
                    }
                }
                KitchenVoiceCommand.READ_STEP -> {
                    currentStepObj?.let { s ->
                        deviceHub.broadcastMessage("Step ${s.stepNumber}: ${s.title}. ${s.instruction}", forceVoice = true)
                    }
                }
                KitchenVoiceCommand.STOP_SPEECH -> deviceHub.stopSpeaking()
                KitchenVoiceCommand.START_TIMER -> {
                    val t = currentStepObj?.timer
                    if (t != null) {
                        val key = KitchenDeviceHub.timerKey(recipe.id, t.id)
                        if (deviceHub.state.value.timers[key]?.isRunning != true) {
                            deviceHub.toggleTimer(recipe.id, recipe.title, t.id, t.label.ifBlank { "Step ${currentStepObj.stepNumber}" }, t.durationSeconds)
                        }
                    }
                }
                KitchenVoiceCommand.PAUSE_TIMER -> {
                    val t = currentStepObj?.timer
                    if (t != null) {
                        val key = KitchenDeviceHub.timerKey(recipe.id, t.id)
                        if (deviceHub.state.value.timers[key]?.isRunning == true) {
                            deviceHub.toggleTimer(recipe.id, recipe.title, t.id, t.label.ifBlank { "Step ${currentStepObj.stepNumber}" }, t.durationSeconds)
                        }
                    }
                }
                KitchenVoiceCommand.TIMER_STATUS -> {
                    val activeTimers = deviceHub.state.value.timers.values.filter { it.isRunning }
                    val msg = if (activeTimers.isEmpty()) {
                        "No timers are currently running."
                    } else {
                        val summary = activeTimers.joinToString(", ") { t ->
                            val m = t.remainingSeconds / 60
                            val s = t.remainingSeconds % 60
                            val timeStr = if (m > 0) "$m minutes and $s seconds" else "$s seconds"
                            "${t.label} has $timeStr left"
                        }
                        "${activeTimers.size} timer${if (activeTimers.size == 1) "" else "s"} running: $summary."
                    }
                    deviceHub.broadcastMessage(msg, forceVoice = true)
                }
                KitchenVoiceCommand.PEEK_NEXT_STEP -> {
                    val nextStep = displayRecipe.steps.firstOrNull { it.stepNumber == activeStep + 1 }
                    if (nextStep != null) {
                        val detail = nextStep.summary.ifBlank { nextStep.instruction }
                        deviceHub.broadcastMessage("Up next, step ${nextStep.stepNumber}: ${nextStep.title}. $detail", forceVoice = true)
                    } else {
                        deviceHub.broadcastMessage("You are on the last step.", forceVoice = true)
                    }
                }
                KitchenVoiceCommand.STEP_INGREDIENTS -> {
                    val ids = currentStepObj?.ingredientIds.orEmpty().toSet()
                    val matched = if (ids.isEmpty()) {
                        displayRecipe.ingredients
                    } else {
                        displayRecipe.ingredients.filter { it.id in ids }
                    }
                    val msg = if (matched.isEmpty()) {
                        "No specific ingredients listed for this step."
                    } else {
                        "Ingredients: " + matched.joinToString(", ") { "${it.name}" }
                    }
                    deviceHub.broadcastMessage(msg, forceVoice = true)
                }
                KitchenVoiceCommand.DINNER_PLAN -> {
                    deviceHub.broadcastMessage("Check the Meal Planner for tonight's dinner schedule.", forceVoice = true)
                }
                KitchenVoiceCommand.START_DINNER_TIME -> {
                    deviceHub.broadcastMessage("Check the Meal Planner ready time to see when to start dinner.", forceVoice = true)
                }
            }
        }
    }

    DisposableEffect(layers.connectedKitchenEnabled) {
        view.keepScreenOn = layers.connectedKitchenEnabled
        onDispose { view.keepScreenOn = false }
    }

    Scaffold(
        containerColor = tokens.background,
        topBar = {
            Surface(color = tokens.surface) {
                Column(modifier = Modifier.fillMaxWidth().statusBarsPadding()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onBackToBooks) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = tokens.textPrimary)
                        }
                        Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(displayRecipe.title, color = tokens.accent, fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            val totalMins = displayRecipe.effectivePrepMinutes + displayRecipe.effectiveCookMinutes
                            val meta = buildList {
                                if (completedStepIds.isNotEmpty()) add("${completedStepIds.size}/${displayRecipe.steps.size} done")
                                if (totalMins > 0) add("~${totalMins}m total")
                                if (layers.nutritionEnabled && displayRecipe.nutrition != null && displayRecipe.nutrition.caloriesPerServing > 0) {
                                    add("${displayRecipe.nutrition.caloriesPerServing} kcal")
                                }
                            }.joinToString(" • ")
                            val syncLabel = when (sessionSyncMode) {
                                SessionSyncMode.LIVE_PEER -> "Live • ${peerMirrors.size + 1} devices"
                                SessionSyncMode.SYNCED -> {
                                    val peerName = peerMirrors.firstOrNull()?.deviceLabel?.takeIf { it.isNotBlank() }
                                    if (peerName != null) "Synced • $peerName" else "Synced"
                                }
                                SessionSyncMode.SOLO -> "Solo"
                            }
                            val combinedMeta = if (meta.isNotEmpty()) "$meta • $syncLabel" else syncLabel
                            Text(combinedMeta, color = tokens.textSecondary, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (displayRecipe.steps.size > 1) {
                                IconButton(onClick = { expandAllSteps = !expandAllSteps }) {
                                    Icon(
                                        if (expandAllSteps) Icons.Rounded.UnfoldLess else Icons.Rounded.UnfoldMore,
                                        if (expandAllSteps) "Collapse all steps" else "Expand all steps",
                                        tint = if (expandAllSteps) tokens.accent else tokens.textSecondary
                                    )
                                }
                            }
                            IconButton(onClick = onEditRecipe) {
                                Icon(Icons.Rounded.Edit, "Edit recipe", tint = tokens.accent)
                            }
                        }
                    }
                    if (displayRecipe.steps.isNotEmpty()) {
                        LinearProgressIndicator(progress = { progressFraction }, modifier = Modifier.fillMaxWidth().height(3.dp), color = tokens.accent, trackColor = tokens.border)
                    }
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().padding(innerPadding).imePadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(top = 8.dp, bottom = 96.dp)
        ) {
            if (qrErrorMsg != null) {
                item(key = "qr_error") {
                    Surface(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.errorContainer, shape = RoundedCornerShape(10.dp)) {
                        Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(qrErrorMsg!!, color = MaterialTheme.colorScheme.onErrorContainer, fontSize = 13.sp, modifier = Modifier.weight(1f))
                            TextButton(onClick = { qrErrorMsg = null }) { Text("Dismiss") }
                        }
                    }
                }
            }

            val jumpPeer = peerMirrors.firstOrNull { peer ->
                !peer.activeRecipeId.isNullOrBlank() && peer.activeRecipeId != recipe.id
            }
            if (jumpPeer != null) {
                item(key = "peer_session_banner") {
                    val peerWho = jumpPeer.authorName.ifBlank { jumpPeer.deviceLabel }.ifBlank { "Kitchen device" }
                    val peerTitle = jumpPeer.activeRecipeTitle.ifBlank { "another recipe" }
                    Surface(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                        color = tokens.surfaceElevated,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(0.85.dp, tokens.accent.copy(alpha = 0.45f))
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Jump to $peerWho's session? ($peerTitle)",
                                color = tokens.textPrimary,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                onClick = { onJumpToPeerSession(jumpPeer) },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                modifier = Modifier.height(28.dp)
                            ) {
                                Text("Jump", color = tokens.accent, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }

            if (finishedTimers.isNotEmpty()) {
                item(key = "finished_timers") {
                    val bannerText = finishedTimers.joinToString(" • ") { "${it.recipeTitle}: ${it.label}" }
                    Surface(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp), color = tokens.surfaceElevated, shape = RoundedCornerShape(12.dp), border = BorderStroke(1.5.dp, tokens.accent)) {
                        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                                Icon(Icons.Rounded.NotificationsActive, "Timer finished", tint = tokens.accent, modifier = Modifier.size(20.dp))
                                Text("Timer Done: $bannerText", color = tokens.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            }
                            TextButton(onClick = { deviceHub.dismissFinishedTimers() }) { Text("Dismiss", color = tokens.accent, fontWeight = FontWeight.Bold) }
                        }
                    }
                }
            }

            item(key = "meta_section") {
                if (siblingForks.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Versions:",
                            color = tokens.textSecondary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        )
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            item {
                                val isActive = activeForkId == recipe.id
                                FilterChip(
                                    selected = isActive,
                                    onClick = {
                                        localStore.setActiveForkForLineage(lineageRootId, recipe.id)
                                        activeForkId = recipe.id
                                    },
                                    label = {
                                        Text(
                                            text = if (isActive) "This (Active)" else "Set Active",
                                            fontSize = 10.5.sp
                                        )
                                    },
                                    modifier = Modifier.height(28.dp)
                                )
                            }
                            items(siblingForks, key = { "fork_${it.id}" }) { sib ->
                                val isActive = activeForkId == sib.id
                                FilterChip(
                                    selected = isActive,
                                    onClick = {
                                        localStore.setActiveForkForLineage(lineageRootId, sib.id)
                                        activeForkId = sib.id
                                        onSelectRelatedRecipe(sib)
                                    },
                                    label = {
                                        val author = sib.lastEditedBy?.takeIf { it.isNotBlank() }
                                        Text(
                                            text = if (author != null) "${sib.title} • {$author}" else sib.title,
                                            fontSize = 10.5.sp,
                                            maxLines = 1
                                        )
                                    },
                                    modifier = Modifier.height(28.dp)
                                )
                            }
                        }
                    }
                }
                CookingMetaSection(
                    recipe = recipe,
                    layers = layers,
                    weeklyMealPlan = weeklyMealPlan,
                    pairedRecipes = pairedRecipes,
                    referencedByRecipes = referencedByRecipes,
                    onBackToBooks = onBackToBooks,
                    onShowQr = {
                        RecipeQrCodec.encodeRecipeToQrPayload(recipe)
                            .onSuccess { payload ->
                                RecipeQrCodec.generateQrBitmap(payload, sizePx = 760)
                                    .onSuccess { bmp -> recipeQrBitmap = bmp }
                                    .onFailure { err -> qrErrorMsg = err.message ?: "Could not render QR." }
                            }
                            .onFailure { err -> qrErrorMsg = err.message ?: "Recipe is too long for a single QR code." }
                    },
                    onOpenPlanDialog = { showPlanDayDialog = true },
                    onEditRecipe = onEditRecipe,
                    onToggleFavorite = onToggleFavorite,
                    onRateRecipe = onRateRecipe,
                    onSelectRelatedRecipe = onSelectRelatedRecipe
                )
            }

            // Compact read-only top Notes briefing strip (tap scrolls to bottom editor)
            if (hasTopNotesBriefing) {
                val topNote = recipe.notes.first { it.text.isNotBlank() }
                item(key = "top_notes_briefing") {
                    val badgeColor = cookingNoteStatusColor(topNote.type)
                    Surface(
                        color = tokens.surfaceElevated,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .clickable {
                                scope.launch {
                                    listState.animateScrollToItem(bottomNoteItemIndex)
                                }
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = badgeColor.copy(alpha = 0.14f)
                            ) {
                                Text(
                                    text = cookingNoteStatusLabel(topNote.type),
                                    color = badgeColor,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.5.sp,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                )
                            }
                            Text(
                                text = topNote.text.trim(),
                                color = tokens.textPrimary,
                                fontSize = 11.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "Edit ↓",
                                color = tokens.accent,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            item(key = "bom_header") {
                BomHeader(
                    recipe = displayRecipe,
                    layers = layers,
                    targetServings = targetServings,
                    unitSystem = unitSystem,
                    scaledIngredients = scaledIngredients,
                    activeSwaps = activeSwaps,
                    checkedIds = checkedBom,
                    sourceRole = sourceRole,
                    compatibleRules = compatibleRules,
                    activeRule = activeRule,
                    conversionTip = convertedResult.tip,
                    customSubstitutions = customSubstitutions,
                    onSelectRule = { selectedRuleId = it },
                    onTuneRule = { tuningRule = it },
                    onChangeServings = { targetServings = it },
                    onCycleUnits = {
                        unitSystem = when (unitSystem) {
                            UnitSystem.ORIGINAL -> UnitSystem.METRIC
                            UnitSystem.METRIC -> UnitSystem.IMPERIAL
                            UnitSystem.IMPERIAL -> UnitSystem.ORIGINAL
                        }
                    },
                    onApplySwap = { id, swap -> activeSwaps = if (swap == null) activeSwaps - id else activeSwaps + (id to swap) },
                    onToggleChecked = { id -> checkedBom = if (id in checkedBom) checkedBom - id else checkedBom + id }
                )
            }

            itemsIndexed(displayRecipe.steps, key = { _, step -> step.stepNumber }) { _, step ->
                val stepKey = "step_${step.stepNumber}"
                val isCompleted = stepKey in completedStepIds
                val toggleComplete = {
                    val nextCompleted = if (isCompleted) completedStepIds - stepKey else completedStepIds + stepKey
                    completedStepIds = nextCompleted
                    onUpdateSession(activeStep - 1, displayRecipe.steps.size, runningTimerCount, nextCompleted)
                }
                val timer = step.timer
                val globalTimer = timer?.let { deviceState.timers[KitchenDeviceHub.timerKey(recipe.id, it.id)] }
                val rem = globalTimer?.remainingSeconds

                if (step.stepNumber == activeStep) {
                    val stepIngs = scaledIngredients.filter { it.original.id in step.ingredientIds }.map { scaled ->
                        val swap = activeSwaps[scaled.original.id]
                        if (swap != null) {
                            val u = swap.overrideUnit ?: scaled.displayUnit
                            val swappedQty = IngredientLineParser.roundToTwoDecimals(scaled.numericQty * swap.qtyMultiplier)
                            IngredientItem(scaled.original.id, swappedQty, u, swap.replacementName, scaled.original.prepNote, scaled.original.category)
                        } else {
                            scaled.original.copy(qty = IngredientLineParser.roundToTwoDecimals(scaled.numericQty), unit = scaled.displayUnit)
                        }
                    }

                    FocusStepCard(
                        step = step,
                        stepIngredients = stepIngs,
                        layers = layers,
                        remainingSec = rem,
                        isRunning = globalTimer?.isRunning == true,
                        isLastStep = step.stepNumber == displayRecipe.steps.lastOrNull()?.stepNumber,
                        isCompleted = isCompleted,
                        onToggleComplete = toggleComplete,
                        onToggleTimer = {
                            if (timer != null) deviceHub.toggleTimer(recipe.id, recipe.title, timer.id, timer.label.ifBlank { "Step ${step.stepNumber}" }, timer.durationSeconds)
                        },
                        onResetTimer = { if (timer != null) deviceHub.resetTimer(recipe.id, timer.id) },
                        onAdjustTimerMinutes = { deltaMin ->
                            val prev = stepTimeDeltasSec[step.stepNumber] ?: 0
                            stepTimeDeltasSec = stepTimeDeltasSec + (step.stepNumber to (prev + deltaMin * 60))
                        },
                        onPrevStep = if (activeStep > 1) { { activeStep-- } } else null,
                        onNextStep = {
                            val nextCompleted = completedStepIds + stepKey
                            completedStepIds = nextCompleted
                            val nextActive = if (activeStep < displayRecipe.steps.size) activeStep + 1 else activeStep
                            activeStep = nextActive
                            onUpdateSession(nextActive - 1, displayRecipe.steps.size, runningTimerCount, nextCompleted)
                        },
                        onFinishCooking = { onFinishSession(); onBackToBooks() },
                        onReadStep = { deviceHub.broadcastMessage("Step ${step.stepNumber}: ${step.title}. ${step.instruction}", forceVoice = true) },
                        isReadingStep = deviceState.isSpeaking,
                        onStopReading = { deviceHub.stopSpeaking() }
                    )
                } else {
                    CollapsedStepRow(
                        step = step,
                        remainingSec = rem,
                        isCompleted = isCompleted,
                        isExpanded = expandAllSteps,
                        onToggleComplete = toggleComplete,
                        onSelect = { activeStep = step.stepNumber }
                    )
                }
            }

            // Bottom quick note editor: status-cycle badge + privacy lock + immediate save tick
            item(key = "bottom_quick_note") {
                val badgeColor = cookingNoteStatusColor(bottomNoteType)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = badgeColor.copy(alpha = 0.14f),
                            border = BorderStroke(0.75.dp, badgeColor.copy(alpha = 0.6f)),
                            modifier = Modifier.clickable {
                                bottomNoteType = nextCookingNoteStatus(bottomNoteType)
                                if (recipe.notes.isNotEmpty()) {
                                    val updated = listOf(recipe.notes.first().copy(type = bottomNoteType)) + recipe.notes.drop(1)
                                    onSaveNotes(recipe.id, updated)
                                }
                            }
                        ) {
                            Text(
                                text = "${cookingNoteStatusLabel(bottomNoteType)} ↻",
                                color = badgeColor,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.6.sp,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier
                                .clickable {
                                    bottomNotePrivate = !bottomNotePrivate
                                    if (recipe.notes.isNotEmpty()) {
                                        val updated = listOf(recipe.notes.first().copy(isPrivate = bottomNotePrivate)) + recipe.notes.drop(1)
                                        onSaveNotes(recipe.id, updated)
                                    }
                                }
                                .padding(horizontal = 4.dp, vertical = 2.dp)
                        ) {
                            Icon(
                                imageVector = if (bottomNotePrivate) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                                contentDescription = if (bottomNotePrivate) "Private note" else "Public note",
                                tint = if (bottomNotePrivate) tokens.accent else tokens.textSecondary,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = if (bottomNotePrivate) "Private" else "Shareable",
                                color = if (bottomNotePrivate) tokens.accent else tokens.textSecondary,
                                fontSize = 11.sp
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = bottomNoteText,
                            onValueChange = { bottomNoteText = it },
                            placeholder = { Text("Add a quick note…", fontSize = 12.sp) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { commitBottomNote() }),
                            modifier = Modifier.weight(1f)
                        )
                        FilledIconButton(
                            onClick = { commitBottomNote() },
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = tokens.accent,
                                contentColor = tokens.background
                            ),
                            modifier = Modifier.size(42.dp)
                        ) {
                            Icon(Icons.Rounded.Check, "Save note")
                        }
                    }
                }
            }
        }

        if (showUtilityDrawer) {
            CookingUtilityDrawer(
                onDismiss = { showUtilityDrawer = false },
                densityOverrides = densityOverrides,
                onUpdateDensityOverride = { key, gramsPerCup ->
                    val updated = densityOverrides.toMutableMap()
                    if (gramsPerCup == null) updated.remove(key) else updated[key] = gramsPerCup
                    densityOverrides = updated
                    localStore.saveDensityOverrides(updated)
                },
                conversionOverrides = conversionOverrides,
                customSubstitutions = customSubstitutions,
                onSaveCustomSubstitution = { sub ->
                    val updated = customSubstitutions.toMutableList()
                    val idx = updated.indexOfFirst { it.id == sub.id }
                    if (idx >= 0) updated[idx] = sub else updated.add(0, sub)
                    customSubstitutions = updated
                    localStore.saveCustomSubstitutions(updated)
                },
                onDeleteCustomSubstitution = { subId ->
                    val updated = customSubstitutions.filterNot { it.id == subId }
                    customSubstitutions = updated
                    localStore.saveCustomSubstitutions(updated)
                }
            )
        }

        tuningRule?.let { ruleToTune ->
            TuneConversionRuleDialog(
                rule = ruleToTune,
                hasOverride = ruleToTune.id in conversionOverrides,
                onSave = { updated -> onSaveConversionOverride(updated); tuningRule = null },
                onReset = { ruleId -> onResetConversionOverride(ruleId); tuningRule = null },
                onDismiss = { tuningRule = null }
            )
        }

        recipeQrBitmap?.let { qrBmp ->
            RecipeQrDialog(qrBitmap = qrBmp, onDismiss = { recipeQrBitmap = null })
        }

        if (showPlanDayDialog) {
            ScheduleRecipeDialog(
                recipeId = recipe.id,
                recipeTitle = recipe.title,
                weeklyMealPlan = weeklyMealPlan,
                onUpdateMealPlan = onUpdateMealPlan,
                onDismiss = { showPlanDayDialog = false }
            )
        }
    }
}
