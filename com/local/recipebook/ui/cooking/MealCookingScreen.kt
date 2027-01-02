/*
 * ARCH CONTRACT — MealCookingScreen
 * Role: Multi-course orchestrated meal cooking timeline with T-minus / ready-time scheduling and dish-scoped filtering.
 * Owns: Active timeline step focus, dish filter/pin chips, ready-time picker state, and combined prep & gear summary.
 * Does NOT own: Timeline generation math (MealTimelineBuilder) or active timer lifecycle (KitchenDeviceHub).
 * Depends on: domain.meal.MealTimelineBuilder, domain.devices.KitchenDeviceHub, domain.nutrition.MealNutritionAggregator
 * Invariant: Keep dish color swatches stable across timeline rows and delegate timer/navigation actions via callbacks.
 */
/*
 * FILE MAP
 * - MealCookingScreen: multi-course cook-mode with 1/3-band timeline anchor, dish-scoped filter/pin chips,
 *   Expand All chip on the T-xxm bar, ready-time picker, and rotation-safe state
 */
package com.local.recipebook.ui.cooking

import android.app.TimePickerDialog
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.UnfoldLess
import androidx.compose.material.icons.rounded.UnfoldMore
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.local.recipebook.core.format.QuantityFormatter
import com.local.recipebook.core.modules.WorkspaceLayers
import com.local.recipebook.core.theme.LocalThemeTokens
import com.local.recipebook.data.schema.Meal
import com.local.recipebook.data.schema.MealTimelineStep
import com.local.recipebook.data.schema.ProcedureStep
import com.local.recipebook.data.schema.Recipe
import com.local.recipebook.domain.devices.KitchenDeviceHub
import com.local.recipebook.domain.devices.KitchenVoiceCommand
import com.local.recipebook.domain.ingest.IngredientLineParser
import com.local.recipebook.domain.math.IngredientDensity
import com.local.recipebook.core.identity.PrefsInstallIdentityStore
import com.local.recipebook.domain.meal.BrigadeRole
import com.local.recipebook.domain.meal.MealTimelineBuilder
import com.local.recipebook.domain.nutrition.MealNutritionAggregator
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private val mealCourseSwatchPalette = listOf(
    Color(0xFFF28B66), // Warm Coral
    Color(0xFF6BB5FF), // Sky Blue
    Color(0xFF6ED49B), // Sage Mint
    Color(0xFFF5C156), // Amber Gold
    Color(0xFFC49BFF), // Lavender
    Color(0xFFFF87B2)  // Rose
)

private val CLOCK_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault())
private val ISO_TIME_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.US)

private data class CombinedBomIngredient(
    val displayName: String,
    val totalGrams: Double?,
    val fallbackByUnit: Map<String, Double>,
    val sources: Set<String>
)

private data class DishChipEntry(
    val key: String,
    val label: String,
    val color: Color
)

@Composable
fun MealCookingScreen(
    meal: Meal,
    allRecipes: List<Recipe>,
    deviceHub: KitchenDeviceHub,
    nutritionEnabled: Boolean = true,
    initialReadyTimeIso: String? = null,
    initialStepIndex: Int = 0,
    initialCompletedStepIds: Set<String> = emptySet(),
    initialClaimedSteps: Map<String, String> = emptyMap(),
    onClaimedStepsChange: (Map<String, String>) -> Unit = {},
    onUpdateSession: (
        currentStepIndex: Int,
        totalSteps: Int,
        runningTimerCount: Int,
        completedStepIds: Set<String>
    ) -> Unit = { _, _, _, _ -> },
    onFinishSession: () -> Unit = {},
    onBack: () -> Unit,
    onEditMeal: (Meal) -> Unit,
    onOpenRecipe: (Recipe) -> Unit
) {
    val tokens = LocalThemeTokens.current
    val context = LocalContext.current
    val recipesById = remember(allRecipes) { allRecipes.associateBy { it.id } }
    val deviceState by deviceHub.state.collectAsState()

    var isPrepExpanded by rememberSaveable(meal.id) { mutableStateOf(false) }
    var expandAllSteps by rememberSaveable(meal.id) { mutableStateOf(false) }
    var activeStepIndex by rememberSaveable(meal.id) { mutableIntStateOf(initialStepIndex) }
    var completedStepIds by remember(meal.id) { mutableStateOf(initialCompletedStepIds) }
    var stepTimeDeltasSec by remember(meal.id) { mutableStateOf(mapOf<String, Int>()) }
    var readyTimeIso by rememberSaveable(meal.id, initialReadyTimeIso) { mutableStateOf(initialReadyTimeIso) }

    // Goalpost #5: dish-scoped filter & per-dish constant-view pins
    var selectedDishKey by rememberSaveable(meal.id) { mutableStateOf<String?>(null) }
    var pinnedExpandedDishKeys by rememberSaveable(meal.id) { mutableStateOf(arrayListOf<String>()) }

    val parsedReadyTime = remember(readyTimeIso) {
        readyTimeIso?.let { raw -> runCatching { LocalTime.parse(raw, ISO_TIME_FMT) }.getOrNull() }
    }

    val swatchByKey = remember(meal.slots) {
        val map = mutableMapOf<String, Color>()
        meal.slots.forEachIndexed { idx, slot ->
            val key = if (slot.isInlineCourse) "inline:${slot.inlineTitle.lowercase()}" else slot.recipeId
            if (key !in map) {
                map[key] = mealCourseSwatchPalette[idx % mealCourseSwatchPalette.size]
            }
        }
        map
    }

    val dishChips = remember(meal.slots, recipesById, swatchByKey, tokens.accent) {
        val seen = mutableSetOf<String>()
        buildList {
            meal.slots.forEach { slot ->
                val key = if (slot.isInlineCourse) "inline:${slot.inlineTitle.lowercase()}" else slot.recipeId
                if (seen.add(key)) {
                    val label = if (slot.isInlineCourse) {
                        slot.inlineTitle.ifBlank { slot.role.label }
                    } else {
                        recipesById[slot.recipeId]?.title ?: slot.role.label
                    }
                    add(DishChipEntry(key = key, label = label, color = swatchByKey[key] ?: tokens.accent))
                }
            }
        }
    }

    val runningTimerCount = remember(deviceState.timers, meal.id) {
        deviceState.timers.values.count { it.recipeId == meal.id && it.isRunning }
    }

    val identityStore = remember(context) { PrefsInstallIdentityStore(context) }
    val localProfile = remember(identityStore) { identityStore.loadUserProfile() }
    var activeCookCount by remember(meal.id, meal.cookCount) {
        mutableIntStateOf(meal.cookCount.coerceIn(1, 4))
    }
    var myLaneOnly by remember(meal.id) { mutableStateOf(false) }
    var claimedSteps by remember(meal.id) { mutableStateOf(initialClaimedSteps) }
    val myCookName = remember(localProfile.displayName) { localProfile.displayName.trim().ifBlank { "Me" } }
    LaunchedEffect(initialClaimedSteps) {
        if (initialClaimedSteps.isNotEmpty() && initialClaimedSteps != claimedSteps) {
            claimedSteps = claimedSteps + initialClaimedSteps
        }
    }

    val bottlenecks = remember(meal.slots, recipesById) {
        MealTimelineBuilder.detectBottlenecks(meal.slots, recipesById)
    }

    val timelineSteps = remember(meal, recipesById, activeCookCount) {
        if (meal.timelineSteps.isNotEmpty() && activeCookCount == meal.cookCount) {
            meal.timelineSteps.sortedByDescending { it.offsetMinutesBeforeServe }
        } else {
            MealTimelineBuilder.buildFromSlots(
                slots = meal.slots,
                recipesById = recipesById,
                targetServings = meal.targetServings,
                cookCount = activeCookCount
            )
        }
    }

    val listState = rememberLazyListState()
    var hasAnchoredOnce by remember(meal.id) { mutableStateOf(false) }

    val hasDishStrip = dishChips.size > 1
    val preambleItemCount = remember(meal.subtitle, hasDishStrip) {
        var count = 1 // prep_and_gear
        if (meal.subtitle.isNotBlank()) count++
        if (hasDishStrip) count++
        count
    }

    LaunchedEffect(timelineSteps.size) {
        if (timelineSteps.isNotEmpty() && activeStepIndex > timelineSteps.lastIndex) {
            activeStepIndex = timelineSteps.lastIndex
        }
    }

    LaunchedEffect(deviceHub, timelineSteps.size) {
        deviceHub.voiceCommands.collect { cmd ->
            if (timelineSteps.isEmpty()) return@collect
            when (cmd) {
                KitchenVoiceCommand.NEXT_STEP -> {
                    if (activeStepIndex < timelineSteps.lastIndex) {
                        activeStepIndex += 1
                    }
                }
                KitchenVoiceCommand.PREV_STEP -> {
                    if (activeStepIndex > 0) {
                        activeStepIndex -= 1
                    }
                }
                KitchenVoiceCommand.READ_STEP -> {
                    val step = timelineSteps.getOrNull(activeStepIndex.coerceIn(0, timelineSteps.lastIndex))
                    if (step != null) {
                        deviceHub.stopSpeaking()
                        deviceHub.broadcastMessage(step.instruction, forceVoice = true)
                    }
                }
                KitchenVoiceCommand.STOP_SPEECH -> deviceHub.stopSpeaking()
                else -> Unit
            }
        }
    }

    LaunchedEffect(activeStepIndex, timelineSteps.size, preambleItemCount) {
        if (timelineSteps.isEmpty()) return@LaunchedEffect
        val clamped = activeStepIndex.coerceIn(0, timelineSteps.lastIndex)
        val targetIndex = preambleItemCount + clamped
        val viewportHeight = listState.layoutInfo.viewportSize.height
        val offsetPx = if (viewportHeight > 0) -(viewportHeight / 3) else 0
        if (!hasAnchoredOnce) {
            listState.scrollToItem(targetIndex, scrollOffset = offsetPx)
            hasAnchoredOnce = true
        } else {
            listState.animateScrollToItem(targetIndex, scrollOffset = offsetPx)
        }
    }

    LaunchedEffect(activeStepIndex, runningTimerCount, completedStepIds, timelineSteps.size) {
        if (activeStepIndex > 0 || runningTimerCount > 0 || completedStepIds.isNotEmpty()) {
            onUpdateSession(activeStepIndex, timelineSteps.size, runningTimerCount, completedStepIds)
        }
    }

    val totalWindowMinutes = remember(timelineSteps) {
        timelineSteps.maxOfOrNull { it.offsetMinutesBeforeServe } ?: 0
    }

    val startClockTime = remember(parsedReadyTime, totalWindowMinutes) {
        parsedReadyTime?.minusMinutes(totalWindowMinutes.toLong())
    }

    fun openReadyTimePicker() {
        val seed = parsedReadyTime ?: LocalTime.now().plusMinutes(totalWindowMinutes.toLong().coerceAtLeast(15L))
        TimePickerDialog(
            context,
            { _, hour, minute ->
                readyTimeIso = LocalTime.of(hour, minute).format(ISO_TIME_FMT)
            },
            seed.hour,
            seed.minute,
            false
        ).show()
    }

    val nutritionTotals = remember(meal, recipesById) {
        MealNutritionAggregator.aggregateMeal(meal, recipesById)
    }

    val combinedIngredients = remember(meal, recipesById) {
        val merged = linkedMapOf<String, CombinedBomIngredient>()
        meal.slots.forEach { slot ->
            val rec = recipesById[slot.recipeId] ?: return@forEach
            val effectiveServings = slot.servingsOverride
                ?: if (rec.baseServings > 0) rec.baseServings else meal.targetServings
            val scale = MealTimelineBuilder.scaleFactorFor(rec, effectiveServings)
            rec.ingredients.forEach { ing ->
                val cleanName = ing.name.trim()
                if (cleanName.isEmpty()) return@forEach
                val key = cleanName.lowercase().replace(Regex("""\s+"""), " ")
                val unit = IngredientDensity.normalizeUnit(ing.unit)
                val scaledQty = ing.qty * scale
                val grams = IngredientDensity.toGrams(key, unit, scaledQty)

                val existing = merged[key]
                if (existing == null) {
                    merged[key] = CombinedBomIngredient(
                        displayName = cleanName,
                        totalGrams = grams,
                        fallbackByUnit = if (grams == null) mapOf(unit to scaledQty) else emptyMap(),
                        sources = setOf(rec.title)
                    )
                } else {
                    val updatedGrams = if (existing.totalGrams != null && grams != null) {
                        existing.totalGrams + grams
                    } else {
                        null
                    }
                    val updatedFallback = if (updatedGrams == null) {
                        val m = existing.fallbackByUnit.toMutableMap()
                        m[unit] = (m[unit] ?: 0.0) + scaledQty
                        m
                    } else {
                        emptyMap()
                    }
                    merged[key] = existing.copy(
                        totalGrams = updatedGrams,
                        fallbackByUnit = updatedFallback,
                        sources = existing.sources + rec.title
                    )
                }
            }
        }
        merged.values.toList()
    }

    val combinedEquipment = remember(meal, recipesById) {
        meal.slots
            .mapNotNull { recipesById[it.recipeId] }
            .flatMap { it.equipment }
            .filter { it.name.isNotBlank() }
            .distinctBy { it.name.trim().lowercase() }
    }

    val inlineCourses = remember(meal) {
        meal.slots.filter { it.isInlineCourse }
    }

    fun formatStepTimeLabel(offsetMinutes: Int): String {
        val relative = if (offsetMinutes == 0) "SERVE" else "T-${offsetMinutes}m"
        val ready = parsedReadyTime ?: return relative
        val stepClock = ready.minusMinutes(offsetMinutes.toLong()).format(CLOCK_FMT)
        return "$stepClock • $relative"
    }

    fun resolveProcedureStep(index: Int, step: MealTimelineStep, linkedRecipe: Recipe?): ProcedureStep {
        val base = linkedRecipe?.steps?.firstOrNull { it.stepNumber == step.sourceStepNumber }
            ?: ProcedureStep(
                stepNumber = index + 1,
                title = step.title.ifBlank { step.courseRef?.label ?: "Step" },
                summary = step.summary.ifBlank { formatStepTimeLabel(step.offsetMinutesBeforeServe) },
                instruction = step.instruction
            )
        val deltaSec = stepTimeDeltasSec[step.id] ?: 0
        val t = base.timer
        return if (t != null && deltaSec != 0) {
            base.copy(timer = t.copy(durationSeconds = (t.durationSeconds + deltaSec).coerceAtLeast(60)))
        } else base
    }

    val progressFraction = if (timelineSteps.isNotEmpty()) {
        (completedStepIds.size.toFloat() / timelineSteps.size.toFloat()).coerceIn(0f, 1f)
    } else 0f

    Scaffold(
        containerColor = tokens.background,
        topBar = {
            Surface(color = tokens.surface) {
                Column(modifier = Modifier.fillMaxWidth().statusBarsPadding()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onBack) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back",
                                tint = tokens.textPrimary
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = meal.name,
                                color = tokens.accent,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val meta = buildList {
                                if (completedStepIds.isNotEmpty()) {
                                    add("${completedStepIds.size}/${timelineSteps.size} done")
                                }
                                if (activeCookCount > 1) add("$activeCookCount cooks")
                                if (totalWindowMinutes > 0) add("~${totalWindowMinutes}m total")
                                if (nutritionEnabled && nutritionTotals.calories > 0) {
                                    add("${nutritionTotals.calories} kcal")
                                }
                            }.joinToString(" • ")
                            Text(
                                text = meta,
                                color = tokens.textSecondary,
                                fontSize = 11.sp
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (timelineSteps.size > 1) {
                                IconButton(onClick = { expandAllSteps = !expandAllSteps }) {
                                    Icon(
                                        imageVector = if (expandAllSteps) Icons.Rounded.UnfoldLess else Icons.Rounded.UnfoldMore,
                                        contentDescription = if (expandAllSteps) "Collapse all steps" else "Expand all steps",
                                        tint = if (expandAllSteps) tokens.accent else tokens.textSecondary
                                    )
                                }
                            }
                            IconButton(onClick = { onEditMeal(meal) }) {
                                Icon(
                                    imageVector = Icons.Rounded.Edit,
                                    contentDescription = "Edit meal",
                                    tint = tokens.accent
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .padding(bottom = 8.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = tokens.surfaceElevated,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, if (parsedReadyTime != null) tokens.accent else tokens.border),
                            modifier = Modifier.clickable { openReadyTimePicker() }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Schedule,
                                    contentDescription = "Set ready time",
                                    tint = if (parsedReadyTime != null) tokens.accent else tokens.textSecondary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = if (parsedReadyTime != null && startClockTime != null) {
                                        "Ready ${parsedReadyTime.format(CLOCK_FMT)} • Start ${startClockTime.format(CLOCK_FMT)}"
                                    } else {
                                        "Set ready time (T- relative)"
                                    },
                                    color = if (parsedReadyTime != null) tokens.accent else tokens.textSecondary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                if (parsedReadyTime != null) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Clear ready time",
                                        tint = tokens.textSecondary,
                                        modifier = Modifier
                                            .size(14.dp)
                                            .clickable { readyTimeIso = null }
                                    )
                                }
                            }
                        }
                    }

                    if (timelineSteps.isNotEmpty()) {
                        LinearProgressIndicator(
                            progress = { progressFraction },
                            modifier = Modifier.fillMaxWidth().height(3.dp),
                            color = tokens.accent,
                            trackColor = tokens.border
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(top = 12.dp, bottom = 96.dp)
        ) {
            if (meal.subtitle.isNotBlank()) {
                item(key = "meal_subtitle") {
                    Text(
                        text = meal.subtitle,
                        color = tokens.textSecondary,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
            }

            // Step 33B: Live Cook Count toggle (1 -> 2 -> 3+), Full Timeline / My Lane filter & Station Bottlenecks
            item(key = "brigade_controls") {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        listOf(1 to "Solo", 2 to "2 Cooks", 3 to "3+ Cooks").forEach { (count, label) ->
                            FilterChip(
                                selected = activeCookCount == count,
                                onClick = {
                                    activeCookCount = count
                                    if (count <= 1) myLaneOnly = false
                                },
                                label = { Text(label, fontSize = 11.sp) },
                                modifier = Modifier.height(28.dp)
                            )
                        }
                        if (activeCookCount > 1) {
                            Spacer(modifier = Modifier.weight(1f))
                            FilterChip(
                                selected = myLaneOnly,
                                onClick = { myLaneOnly = !myLaneOnly },
                                label = { Text(if (myLaneOnly) "My Lane" else "Full Timeline", fontSize = 11.sp) },
                                modifier = Modifier.height(28.dp)
                            )
                        }
                    }

                    if (bottlenecks.isNotEmpty()) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            color = tokens.surfaceElevated,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(0.85.dp, tokens.timerActive.copy(alpha = 0.55f))
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                bottlenecks.forEach { b ->
                                    Text(
                                        text = "${b.station}: ${b.detail}",
                                        color = tokens.timerActive,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Collapsible Combined PREP & GEAR header
            item(key = "prep_and_gear") {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .clickable { isPrepExpanded = !isPrepExpanded },
                    color = tokens.surface,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, tokens.border)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "PREP & GEAR",
                                    color = tokens.accent,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${combinedIngredients.size} ingredients • ${combinedEquipment.size} gear items",
                                    color = tokens.textSecondary,
                                    fontSize = 11.sp
                                )
                            }
                            Icon(
                                imageVector = if (isPrepExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                contentDescription = "Toggle prep and gear",
                                tint = tokens.textSecondary
                            )
                        }

                        if (isPrepExpanded) {
                            HorizontalDivider(color = tokens.border)

                            if (combinedEquipment.isNotEmpty()) {
                                Text(
                                    text = "EQUIPMENT",
                                    color = tokens.textSecondary,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = combinedEquipment.joinToString(" • ") { eq ->
                                        if (eq.specNote.isNotBlank()) "${eq.name} (${eq.specNote})" else eq.name
                                    },
                                    color = tokens.textPrimary,
                                    fontSize = 12.sp
                                )
                            }

                            if (combinedIngredients.isNotEmpty()) {
                                Text(
                                    text = "COMBINED INGREDIENTS",
                                    color = tokens.accent,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(top = 4.dp)
                                )
                                combinedIngredients.forEach { item ->
                                    val amountText = if (item.totalGrams != null && item.totalGrams > 0.0) {
                                        IngredientDensity.formatShoppingWeight(item.totalGrams)
                                    } else {
                                        item.fallbackByUnit.entries.joinToString(" + ") { (unit, qty) ->
                                            val q = if (qty > 0.0) "${QuantityFormatter.formatFraction(qty)} " else ""
                                            val u = if (unit.isNotBlank()) "${QuantityFormatter.formatUnit(unit)} " else ""
                                            "$q$u".trim()
                                        }
                                    }
                                    val sourceNote = if (item.sources.size > 1) {
                                        " (${item.sources.joinToString(", ")})"
                                    } else ""
                                    Text(
                                        text = "• $amountText ${item.displayName}$sourceNote",
                                        color = tokens.textPrimary,
                                        fontSize = 12.sp
                                    )
                                }
                            }

                            if (inlineCourses.isNotEmpty()) {
                                Text(
                                    text = "QUICK ITEMS",
                                    color = tokens.accent,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(top = 4.dp)
                                )
                                inlineCourses.forEach { slot ->
                                    Text(
                                        text = "• ${slot.role.label}: ${slot.inlineTitle}",
                                        color = tokens.textPrimary,
                                        fontSize = 12.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Multi-dish chip strip: [All]  [☑ Dish A]  [☐ Dish B]
            if (hasDishStrip) {
                item(key = "dish_chip_strip") {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        item(key = "dish_all") {
                            val isAllSelected = selectedDishKey == null
                            FilterChip(
                                selected = isAllSelected,
                                onClick = { selectedDishKey = null },
                                label = { Text("All", fontSize = 11.sp, fontWeight = FontWeight.SemiBold) }
                            )
                        }
                        items(dishChips, key = { "dish_${it.key}" }) { chip ->
                            val isFiltered = selectedDishKey == chip.key
                            val isPinnedOpen = chip.key in pinnedExpandedDishKeys
                            Surface(
                                color = if (isFiltered) chip.color.copy(alpha = 0.2f) else tokens.surfaceElevated,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(
                                    1.dp,
                                    if (isFiltered || isPinnedOpen) chip.color else tokens.border
                                )
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isPinnedOpen) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank,
                                        contentDescription = if (isPinnedOpen) "Unlock dish steps" else "Keep dish steps expanded",
                                        tint = if (isPinnedOpen) chip.color else tokens.textSecondary,
                                        modifier = Modifier
                                            .size(18.dp)
                                            .clickable {
                                                val next = ArrayList(pinnedExpandedDishKeys)
                                                if (chip.key in next) next.remove(chip.key) else next.add(chip.key)
                                                pinnedExpandedDishKeys = next
                                            }
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = chip.label,
                                        color = if (isFiltered) chip.color else tokens.textPrimary,
                                        fontSize = 11.sp,
                                        fontWeight = if (isFiltered) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier
                                            .clickable {
                                                selectedDishKey = if (isFiltered) null else chip.key
                                            }
                                            .padding(end = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Original ProcedureSteps sorted in T-minus (or real clock) order
            itemsIndexed(timelineSteps, key = { _, step -> step.id }) { index, step ->
                val swatchKey = if (step.sourceRecipeId.isNotBlank()) {
                    step.sourceRecipeId
                } else {
                    "inline:${step.title.lowercase()}"
                }

                // Filter out non-matching dishes when a dish chip is actively selected
                if (selectedDishKey != null && swatchKey != selectedDishKey) {
                    return@itemsIndexed
                }
                // Filter to lead cook lane + any steps claimed by this cook when My Lane is active
                if (activeCookCount > 1 && myLaneOnly &&
                    step.assignedCook != 1 &&
                    !claimedSteps[step.id].equals(myCookName, ignoreCase = true)
                ) {
                    return@itemsIndexed
                }

                val isCompleted = step.id in completedStepIds
                val claimedByName = claimedSteps[step.id]
                val toggleComplete = {
                    val nextCompleted = if (isCompleted) {
                        completedStepIds - step.id
                    } else {
                        completedStepIds + step.id
                    }
                    completedStepIds = nextCompleted
                    onUpdateSession(activeStepIndex, timelineSteps.size, runningTimerCount, nextCompleted)
                }

                val linkedRecipe = step.sourceRecipeId.takeIf { it.isNotBlank() }?.let { recipesById[it] }
                    ?: step.courseRef?.let { role ->
                        meal.slots
                            .firstOrNull { it.role == role && !it.isInlineCourse }
                            ?.let { recipesById[it.recipeId] }
                    }

                val linkedSlot = linkedRecipe?.let { rec ->
                    meal.slots.firstOrNull { it.recipeId == rec.id }
                }

                val swatchColor = swatchByKey[swatchKey] ?: tokens.accent

                val procedureStep = remember(index, step, linkedRecipe, stepTimeDeltasSec[step.id], parsedReadyTime) {
                    resolveProcedureStep(index, step, linkedRecipe)
                }

                val stepIngredients = remember(linkedRecipe, linkedSlot, procedureStep.ingredientIds, meal.targetServings) {
                    if (linkedRecipe == null || procedureStep.ingredientIds.isEmpty()) {
                        emptyList()
                    } else {
                        val effectiveServings = linkedSlot?.servingsOverride
                            ?: if (linkedRecipe.baseServings > 0) linkedRecipe.baseServings else meal.targetServings
                        val scale = MealTimelineBuilder.scaleFactorFor(linkedRecipe, effectiveServings)
                        linkedRecipe.ingredients
                            .filter { it.id in procedureStep.ingredientIds }
                            .map { ing ->
                                ing.copy(
                                    qty = IngredientLineParser.roundToTwoDecimals(ing.qty * scale)
                                )
                            }
                    }
                }

                val globalTimer = deviceState.timers[KitchenDeviceHub.timerKey(meal.id, step.id)]
                val timeLabel = formatStepTimeLabel(step.offsetMinutesBeforeServe)
                val isFocused = index == activeStepIndex
                val isStepExpanded = expandAllSteps || (swatchKey in pinnedExpandedDishKeys)

                if (isFocused) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val roundLabel = if (step.totalRounds > 1) " • ${step.totalRounds} rounds" else ""
                            val cookLabel = if (activeCookCount > 1) {
                                val badge = BrigadeRole.formatCookBadge(
                                    laneNumber = step.assignedCook,
                                    totalCooks = activeCookCount,
                                    authorName = if (step.assignedCook == 1) localProfile.displayName else "",
                                    preferredRole = if (step.assignedCook == 1) localProfile.preferredRole else ""
                                )
                                if (isCompleted && !claimedByName.isNullOrBlank()) " • Ready — {$claimedByName}" else " • $badge"
                            } else "" 
                            Text(
                                text = "$timeLabel • ${linkedRecipe?.title ?: step.courseRef?.label ?: "Course"}$cookLabel$roundLabel",
                                color = swatchColor,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (activeCookCount > 1) {
                                    val claimedBy = claimedSteps[step.id]
                                    val myName = localProfile.displayName.trim().ifBlank { "Me" }
                                    val isClaimedByMe = claimedBy.equals(myName, ignoreCase = true)
                                    Surface(
                                        color = if (claimedBy != null) swatchColor.copy(alpha = 0.16f) else tokens.surfaceElevated,
                                        shape = RoundedCornerShape(8.dp),
                                        border = BorderStroke(0.75.dp, if (claimedBy != null) swatchColor else tokens.border),
                                        modifier = Modifier.clickable {
                                            val updated = if (isClaimedByMe) {
                                                claimedSteps - step.id
                                            } else {
                                                claimedSteps + (step.id to myName)
                                            }
                                            claimedSteps = updated
                                            onClaimedStepsChange(updated)
                                        }
                                    ) {
                                        Text(
                                            text = when {
                                                isClaimedByMe -> "Claimed • {$myName}"
                                                claimedBy != null -> "On {$claimedBy}"
                                                else -> "I've got this"
                                            },
                                            color = if (claimedBy != null) swatchColor else tokens.textSecondary,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                if (timelineSteps.size > 1) {
                                    Surface(
                                        color = if (expandAllSteps) swatchColor.copy(alpha = 0.16f) else tokens.surfaceElevated,
                                        shape = RoundedCornerShape(8.dp),
                                        border = BorderStroke(0.75.dp, if (expandAllSteps) swatchColor else tokens.border),
                                        modifier = Modifier.clickable { expandAllSteps = !expandAllSteps }
                                    ) {
                                        Text(
                                            text = if (expandAllSteps) "Collapse All" else "Expand All",
                                            color = if (expandAllSteps) swatchColor else tokens.textSecondary,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                if (linkedRecipe != null) {
                                    Text(
                                        text = "Open recipe →",
                                        color = tokens.textSecondary,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.clickable { onOpenRecipe(linkedRecipe) }
                                    )
                                }
                            }
                        }

                        FocusStepCard(
                            step = procedureStep,
                            stepIngredients = stepIngredients,
                            layers = WorkspaceLayers(),
                            remainingSec = globalTimer?.remainingSeconds,
                            isRunning = globalTimer?.isRunning == true,
                            isLastStep = index == timelineSteps.lastIndex,
                            isCompleted = isCompleted,
                            accentOverride = swatchColor,
                            onToggleComplete = toggleComplete,
                            onToggleTimer = {
                                val timer = procedureStep.timer ?: return@FocusStepCard
                                deviceHub.toggleTimer(
                                    recipeId = meal.id,
                                    recipeTitle = meal.name,
                                    timerId = step.id,
                                    label = timer.label.ifBlank { procedureStep.title.ifBlank { "Step ${index + 1}" } },
                                    durationSeconds = timer.durationSeconds
                                )
                            },
                            onResetTimer = {
                                deviceHub.resetTimer(meal.id, step.id)
                            },
                            onAdjustTimerMinutes = { deltaMins ->
                                val prev = stepTimeDeltasSec[step.id] ?: 0
                                stepTimeDeltasSec = stepTimeDeltasSec + (step.id to (prev + deltaMins * 60))
                            },
                            onPrevStep = if (activeStepIndex > 0) {
                                { activeStepIndex-- }
                            } else null,
                            onNextStep = {
                                val nextCompleted = completedStepIds + step.id
                                completedStepIds = nextCompleted
                                val nextActive = if (index < timelineSteps.lastIndex) index + 1 else activeStepIndex
                                activeStepIndex = nextActive
                                onUpdateSession(nextActive, timelineSteps.size, runningTimerCount, nextCompleted)
                            },
                            onFinishCooking = {
                                onFinishSession()
                                onBack()
                            }
                        )
                    }
                } else {
                    CollapsedStepRow(
                        step = procedureStep,
                        remainingSec = globalTimer?.remainingSeconds,
                        isCompleted = isCompleted,
                        isExpanded = isStepExpanded,
                        accentOverride = swatchColor,
                        onToggleComplete = toggleComplete,
                        onSelect = { activeStepIndex = index }
                    )
                }
            }
        }
    }
}
