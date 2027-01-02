/*
 * ARCH CONTRACT — MealEditorScreen
 * Role: Multi-course meal composer and T-minus timeline editor with per-course serving overrides and inline quick items.
 * Owns: Draft meal state, course slots, timeline nudge controls, and unsaved-change guard.
 * Does NOT own: Meal persistence (RecipeBookAppState) or timeline alignment math (MealTimelineBuilder).
 * Depends on: domain.meal.MealTimelineBuilder, domain.nutrition.MealNutritionAggregator, ui.editor.RecipePhotoSection
 * Invariant: Always rebuild timeline cleanly when courses/servings change and guard unsaved edits with BackHandler.
 */
package com.local.recipebook.ui.editor

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalOverscrollFactory
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import com.local.recipebook.core.theme.LocalThemeTokens
import com.local.recipebook.ui.shared.LocalOverlayChrome
import com.local.recipebook.ui.shared.OverlayChrome
import com.local.recipebook.data.schema.Meal
import com.local.recipebook.data.schema.MealCourseRole
import com.local.recipebook.data.schema.MealSlot
import com.local.recipebook.data.schema.MealTimelineStep
import com.local.recipebook.data.schema.Recipe
import com.local.recipebook.domain.meal.MealTimelineBuilder
import com.local.recipebook.domain.nutrition.MealNutritionAggregator
import kotlinx.coroutines.launch

private val courseSwatchPalette = listOf(
    Color(0xFFF28B66), // Warm Coral
    Color(0xFF6BB5FF), // Sky Blue
    Color(0xFF6ED49B), // Sage Mint
    Color(0xFFF5C156), // Amber Gold
    Color(0xFFC49BFF), // Lavender
    Color(0xFFFF87B2)  // Rose
)

private val genericStepTitleRegex = Regex("""^step\s*\d+$""", RegexOption.IGNORE_CASE)

private data class PendingMealEditorDelete(
    val title: String,
    val message: String,
    val confirmLabel: String = "Remove",
    val onConfirm: () -> Unit
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun MealEditorScreen(
    existingMeal: Meal?,
    isExistingSavedMeal: Boolean,
    nutritionEnabled: Boolean = true,
    householdEnabled: Boolean = true,
    availableLibraryTags: List<String> = emptyList(),
    availableCollections: List<String> = emptyList(),
    availableRecipes: List<Recipe> = emptyList(),
    onSave: (Meal) -> Unit,
    onDelete: ((String) -> Unit)? = null,
    onCancel: () -> Unit
) {
    val tokens = LocalThemeTokens.current
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    val recipesById = remember(availableRecipes) { availableRecipes.associateBy { it.id } }

    val showScrollToTop by remember {
        derivedStateOf { listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 250 }
    }

    var showDeleteConfirm by rememberSaveable { mutableStateOf(false) }
    var showDiscardConfirm by rememberSaveable { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<PendingMealEditorDelete?>(null) }

    val initialName = existingMeal?.name ?: ""
    val initialSubtitle = existingMeal?.subtitle ?: ""
    val initialCategories = remember(existingMeal) {
        existingMeal?.effectiveCategories ?: listOf("Dinners")
    }
    val initialTags = existingMeal?.tags ?: emptyList()
    val initialImagePath = existingMeal?.imagePath
    val initialSlots = existingMeal?.slots ?: emptyList()
    val initialTimeline = existingMeal?.timelineSteps ?: emptyList()
    val initialNotes = existingMeal?.notes ?: ""
    val initialShareWithGuests = existingMeal?.shareWithGuests ?: true

    var name by remember { mutableStateOf(initialName) }
    var subtitle by remember { mutableStateOf(initialSubtitle) }
    var categories by remember { mutableStateOf(initialCategories) }
    var tags by remember { mutableStateOf(initialTags) }
    var imagePath by remember { mutableStateOf(initialImagePath) }
    var shareWithGuests by remember { mutableStateOf(initialShareWithGuests) }
    var slots by remember { mutableStateOf(initialSlots) }
    var timelineSteps by remember { mutableStateOf(initialTimeline) }
    var notes by remember { mutableStateOf(initialNotes) }

    // Course picker state
    var pickerRole by remember { mutableStateOf(MealCourseRole.MAIN) }
    var showRecipePicker by remember { mutableStateOf(false) }
    var showInlineCourseDialog by remember { mutableStateOf(false) }
    var nudgingStepId by remember { mutableStateOf<String?>(null) }

    // Map each course's recipeId (or inline title key) to a stable swatch color
    val swatchByKey = remember(slots) {
        val map = mutableMapOf<String, Color>()
        slots.forEachIndexed { idx, slot ->
            val key = if (slot.isInlineCourse) "inline:${slot.inlineTitle.lowercase()}" else slot.recipeId
            if (key !in map) {
                map[key] = courseSwatchPalette[idx % courseSwatchPalette.size]
            }
        }
        map
    }

    fun rebuildTimeline(updatedSlots: List<MealSlot> = slots) {
        timelineSteps = MealTimelineBuilder.buildFromSlots(
            slots = updatedSlots,
            recipesById = recipesById,
            cookCount = existingMeal?.cookCount ?: 1
        )
    }

    val previewNutrition = remember(slots, recipesById, name) {
        MealNutritionAggregator.aggregateMeal(
            Meal(id = "preview", name = name, slots = slots),
            recipesById
        )
    }

    val hasUnsavedChanges = remember(
        name, subtitle, categories, tags, imagePath, slots, timelineSteps, notes
    ) {
        name != initialName ||
                subtitle != initialSubtitle ||
                categories != initialCategories ||
                tags != initialTags ||
                imagePath != initialImagePath ||
                slots != initialSlots ||
                timelineSteps != initialTimeline ||
                notes != initialNotes
    }

    fun requestCancel() {
        if (hasUnsavedChanges) showDiscardConfirm = true else onCancel()
    }

    BackHandler { requestCancel() }

    val allCollectionOptions = remember(availableCollections) {
        (availableCollections + "Dinners" + "Weeknight" + "Entertaining")
            .map { it.trim().removePrefix("&").trim() }
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase() }
            .sorted()
    }

    val canSave = name.trim().removePrefix("@").isNotEmpty() && slots.isNotEmpty()

    Scaffold(
        containerColor = tokens.background,
        topBar = {
            Surface(color = tokens.surface) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = { requestCancel() }) {
                        Text("Cancel", color = tokens.textSecondary)
                    }
                    Text(
                        text = if (isExistingSavedMeal) "Edit @Meal" else "New @Meal",
                        color = tokens.textPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp
                    )
                    Button(
                        enabled = canSave,
                        onClick = {
                            val cleanCategories = categories
                                .map { it.trim().removePrefix("&").trim() }
                                .filter { it.isNotEmpty() }
                                .distinctBy { it.lowercase() }
                                .ifEmpty { listOf("Dinners") }

                            val sortedTimeline = timelineSteps
                                .filter {
                                    it.instruction.isNotBlank() ||
                                            it.title.isNotBlank() ||
                                            it.summary.isNotBlank() ||
                                            it.sourceRecipeId.isNotBlank()
                                }
                                .sortedByDescending { it.offsetMinutesBeforeServe }

                            val saved = Meal(
                                id = existingMeal?.id ?: "meal_${System.currentTimeMillis()}",
                                name = name.trim().removePrefix("@").trim(),
                                subtitle = subtitle.trim(),
                                targetServings = existingMeal?.targetServings ?: 4,
                                cookCount = existingMeal?.cookCount ?: 1,
                                bookTitles = cleanCategories,
                                tags = tags.map { it.trim().removePrefix("#").lowercase() }
                                    .filter { it.isNotEmpty() }
                                    .distinct(),
                                slots = slots,
                                timelineSteps = sortedTimeline,
                                notes = notes.trim(),
                                imagePath = imagePath,
                                isFavorite = existingMeal?.isFavorite ?: false,
                                isSavedToLibrary = existingMeal?.isSavedToLibrary ?: true,
                                shareWithGuests = shareWithGuests
                            )
                            onSave(saved)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = tokens.accent)
                    ) {
                        Text("Save", color = tokens.background, fontWeight = FontWeight.Bold)
                    }
                }
            }
        },
        floatingActionButton = {
            if (showScrollToTop) {
                SmallFloatingActionButton(
                    onClick = { coroutineScope.launch { listState.animateScrollToItem(0) } },
                    containerColor = tokens.surfaceElevated,
                    contentColor = tokens.accent
                ) {
                    Text("↑ Top", fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 10.dp))
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            contentPadding = PaddingValues(top = 12.dp, bottom = 84.dp)
        ) {
            // 1. Core Identity
            item {
                Surface(
                    shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
                    color = tokens.surface,
                    border = androidx.compose.foundation.BorderStroke(1.dp, tokens.border.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Share with guests",
                                color = tokens.textPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = if (shareWithGuests) "Visible to your Home and read-only Guests" else "Home only (backed up, hidden from Guests)",
                                color = tokens.textSecondary,
                                fontSize = 11.5.sp
                            )
                        }
                        Switch(
                            checked = shareWithGuests,
                            onCheckedChange = { shareWithGuests = it },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = tokens.background,
                                checkedTrackColor = tokens.accent
                            )
                        )
                    }
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("@Meal Name * (e.g. Friday Taco Night)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = subtitle,
                        onValueChange = { subtitle = it },
                        label = { Text("Occasion / Menu Description (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // 2. Compact Organization Row (opens single ModalBottomSheet)
            item {
                OrganizationSection(
                    categories = categories,
                    suggestedCategories = allCollectionOptions,
                    onUpdateCategories = { categories = it },
                    tags = tags,
                    suggestedTags = availableLibraryTags,
                    onUpdateTags = { tags = it }
                )
            }

            // 3. Rolled-up Nutrition Preview
            if (nutritionEnabled && previewNutrition.calories > 0) {
                item {
                    Surface(
                        color = tokens.surface,
                        shape = RoundedCornerShape(12.dp),
                        border = if (LocalOverlayChrome.current.hairlineBorderAlpha > 0f) BorderStroke(OverlayChrome.InnerBorderWidth, tokens.accent.copy(alpha = (LocalOverlayChrome.current.hairlineBorderAlpha * 0.68f).coerceIn(0f, 1f))) else null
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "COMBINED @MEAL NUTRITION",
                                color = tokens.accent,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${previewNutrition.calories} kcal • ${previewNutrition.proteinGrams}g P • ${previewNutrition.carbsGrams}g C • ${previewNutrition.fatGrams}g F",
                                color = tokens.timerActive,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            if (previewNutrition.missingRecipeCount > 0) {
                                Text(
                                    text = "${previewNutrition.missingRecipeCount} course(s) missing macro data",
                                    color = tokens.textSecondary,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }
                }
            }

            // 4. Courses / Slots Builder with Per-Recipe Serving Steppers & Color Swatches
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "COURSES IN THIS @MEAL (${slots.size})",
                        color = tokens.accent,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )

                    if (slots.isEmpty()) {
                        Surface(
                            color = tokens.surface,
                            shape = RoundedCornerShape(12.dp),
                            border = if (LocalOverlayChrome.current.hairlineBorderAlpha > 0f) BorderStroke(OverlayChrome.InnerBorderWidth, tokens.accent.copy(alpha = (LocalOverlayChrome.current.hairlineBorderAlpha * 0.68f).coerceIn(0f, 1f))) else null,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Add recipes below — each brings its own default servings, and the app aligns their steps backward from serving.",
                                color = tokens.textSecondary,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    } else {
                        slots.forEachIndexed { index, slot ->
                            val rec = recipesById[slot.recipeId]
                            val courseTitle = if (slot.isInlineCourse) {
                                slot.inlineTitle
                            } else {
                                rec?.title ?: "Removed recipe"
                            }
                            val swatchKey = if (slot.isInlineCourse) "inline:${slot.inlineTitle.lowercase()}" else slot.recipeId
                            val swatchColor = swatchByKey[swatchKey] ?: tokens.accent
                            val currentServings = slot.servingsOverride ?: rec?.baseServings ?: 4
                            val scaleBadge = if (rec != null && rec.baseServings > 0 && currentServings != rec.baseServings) {
                                val factor = MealTimelineBuilder.scaleFactorFor(rec, currentServings)
                                val label = if (factor % 1.0 == 0.0) factor.toInt().toString() else String.format("%.1f", factor)
                                " • ${label}x"
                            } else ""
                            val metaLine = if (rec != null) {
                                "${rec.effectivePrepMinutes + rec.effectiveCookMinutes}m total$scaleBadge"
                            } else {
                                "Quick item"
                            }

                            Surface(
                                color = tokens.surfaceElevated,
                                shape = RoundedCornerShape(12.dp),
                                border = if (LocalOverlayChrome.current.hairlineBorderAlpha > 0f) BorderStroke(OverlayChrome.InnerBorderWidth, tokens.accent.copy(alpha = (LocalOverlayChrome.current.hairlineBorderAlpha * 0.68f).coerceIn(0f, 1f))) else null,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .background(swatchColor, CircleShape)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = slot.role.label.uppercase(),
                                            color = swatchColor,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = courseTitle,
                                            color = tokens.textPrimary,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = metaLine,
                                            color = tokens.textSecondary,
                                            fontSize = 11.sp
                                        )
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        if (rec != null) {
                                            IconButton(
                                                onClick = {
                                                    val nextServings = (currentServings - 1).coerceAtLeast(1)
                                                    val next = slots.mapIndexed { i, s ->
                                                        if (i == index) s.copy(servingsOverride = nextServings) else s
                                                    }
                                                    slots = next
                                                    rebuildTimeline(updatedSlots = next)
                                                },
                                                enabled = currentServings > 1,
                                                modifier = Modifier.size(28.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Remove,
                                                    contentDescription = "Decrease servings",
                                                    tint = if (currentServings > 1) tokens.accent else tokens.textSecondary.copy(alpha = 0.3f),
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                            Text(
                                                text = "$currentServings",
                                                color = tokens.textPrimary,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 4.dp)
                                            )
                                            IconButton(
                                                onClick = {
                                                    val nextServings = currentServings + 1
                                                    val next = slots.mapIndexed { i, s ->
                                                        if (i == index) s.copy(servingsOverride = nextServings) else s
                                                    }
                                                    slots = next
                                                    rebuildTimeline(updatedSlots = next)
                                                },
                                                modifier = Modifier.size(28.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Add,
                                                    contentDescription = "Increase servings",
                                                    tint = tokens.accent,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                        IconButton(
                                            onClick = {
                                                pendingDelete = PendingMealEditorDelete(
                                                    title = "Remove Course?",
                                                    message = "Remove \"$courseTitle\" from this @Meal? The game plan timeline will be rebuilt.",
                                                    onConfirm = {
                                                        val next = slots.filterIndexed { i, _ -> i != index }
                                                        slots = next
                                                        rebuildTimeline(updatedSlots = next)
                                                    }
                                                )
                                            },
                                            modifier = Modifier.size(28.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Close,
                                                contentDescription = "Remove course",
                                                tint = tokens.textSecondary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(MealCourseRole.entries) { role ->
                            FilterChip(
                                selected = pickerRole == role,
                                onClick = { pickerRole = role },
                                label = { Text(role.label, fontSize = 11.sp) }
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { showRecipePicker = true },
                            enabled = availableRecipes.isNotEmpty(),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, tint = tokens.accent, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Add ${pickerRole.label}", color = tokens.accent, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                        }
                        OutlinedButton(
                            onClick = { showInlineCourseDialog = true },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("+ Quick Item", color = tokens.textPrimary, fontSize = 12.sp)
                        }
                    }
                }
            }

            // 5. Auto-Joined Procedural Timeline (T-Minus) with Swatches, Smart Headlines & Nudge Controls
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "COMBINED GAME PLAN (${timelineSteps.size})",
                            color = tokens.accent,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                        TextButton(
                            enabled = slots.isNotEmpty(),
                            onClick = { rebuildTimeline() },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                            modifier = Modifier.height(28.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Reset timeline",
                                tint = tokens.accent,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "Reset",
                                color = tokens.accent,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    if (timelineSteps.isEmpty()) {
                        Text(
                            text = "Add a recipe above to automatically align all steps backward from T-0 (Serve).",
                            color = tokens.textSecondary,
                            fontSize = 12.sp
                        )
                    } else {
                        timelineSteps.sortedByDescending { it.offsetMinutesBeforeServe }.forEach { step ->
                            val linkedRecipe = step.sourceRecipeId.takeIf { it.isNotBlank() }?.let { recipesById[it] }
                                ?: step.courseRef?.let { role ->
                                    slots.firstOrNull { it.role == role && !it.isInlineCourse }?.let { recipesById[it.recipeId] }
                                }
                            val sourceStep = linkedRecipe?.steps?.firstOrNull { it.stepNumber == step.sourceStepNumber }

                            val swatchKey = if (step.sourceRecipeId.isNotBlank()) {
                                step.sourceRecipeId
                            } else {
                                "inline:${step.title.lowercase()}"
                            }
                            val swatchColor = swatchByKey[swatchKey] ?: tokens.accent

                            // Bypass generic "Step 1" / "Step 2" titles in favor of summary or instruction
                            val headline = sequenceOf(
                                step.title,
                                sourceStep?.title,
                                step.summary,
                                sourceStep?.summary,
                                step.instruction,
                                sourceStep?.instruction
                            )
                                .map { it?.trim().orEmpty() }
                                .firstOrNull { it.isNotEmpty() && !genericStepTitleRegex.matches(it) }
                                ?: "Step"

                            val metaLabel = buildList {
                                linkedRecipe?.title?.takeIf { it.isNotBlank() }?.let { add(it) }
                                step.courseRef?.label?.let { add(it) }
                            }.joinToString(" • ")

                            Surface(
                                color = tokens.surface,
                                shape = RoundedCornerShape(10.dp),
                                border = if (LocalOverlayChrome.current.hairlineBorderAlpha > 0f) BorderStroke(OverlayChrome.InnerBorderWidth, tokens.accent.copy(alpha = (LocalOverlayChrome.current.hairlineBorderAlpha * 0.68f).coerceIn(0f, 1f))) else null,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Surface(
                                        color = tokens.surfaceElevated,
                                        shape = RoundedCornerShape(6.dp),
                                        modifier = Modifier.clickable { nudgingStepId = step.id }
                                    ) {
                                        Text(
                                            text = if (step.offsetMinutesBeforeServe == 0) "SERVE" else "T-${step.offsetMinutesBeforeServe}m",
                                            color = tokens.accent,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.sp,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = headline,
                                            color = tokens.textPrimary,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (metaLabel.isNotBlank()) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(7.dp)
                                                        .background(swatchColor, CircleShape)
                                                )
                                                Text(
                                                    text = metaLabel,
                                                    color = tokens.textSecondary,
                                                    fontSize = 10.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                    IconButton(
                                        onClick = {
                                            pendingDelete = PendingMealEditorDelete(
                                                title = "Remove Step?",
                                                message = "Remove \"$headline\" from the Combined Game Plan?",
                                                onConfirm = {
                                                    timelineSteps = timelineSteps.filterNot { it.id == step.id }
                                                }
                                            )
                                        },
                                        modifier = Modifier.size(26.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Remove timeline step",
                                            tint = tokens.textSecondary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 6. Photo & General Meal Notes
            item {
                RecipePhotoSection(
                    imagePath = imagePath,
                    onImagePathChange = { imagePath = it }
                )
            }

            item {
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Overall Meal Notes (optional)") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (isExistingSavedMeal && existingMeal != null && onDelete != null) {
                item {
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { showDeleteConfirm = true },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
                    ) {
                        Text("Delete @Meal", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    pendingDelete?.let { action ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            containerColor = tokens.surface,
            title = {
                Text(
                    text = action.title,
                    color = tokens.textPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp
                )
            },
            text = {
                Text(
                    text = action.message,
                    color = tokens.textSecondary,
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val run = action.onConfirm
                        pendingDelete = null
                        run()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text(
                        text = action.confirmLabel,
                        color = MaterialTheme.colorScheme.onError,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text("Cancel", color = tokens.textSecondary)
                }
            }
        )
    }

    // Tap-to-nudge T-minus offset dialog
    nudgingStepId?.let { targetId ->
        val step = timelineSteps.firstOrNull { it.id == targetId }
        if (step != null) {
            fun nudgeBy(deltaMinutes: Int) {
                timelineSteps = timelineSteps.map { s ->
                    if (s.id == targetId) {
                        s.copy(offsetMinutesBeforeServe = (s.offsetMinutesBeforeServe + deltaMinutes).coerceAtLeast(0))
                    } else s
                }.sortedByDescending { it.offsetMinutesBeforeServe }
            }

            AlertDialog(
                onDismissRequest = { nudgingStepId = null },
                containerColor = tokens.surface,
                title = { Text("Adjust Timing", color = tokens.textPrimary, fontWeight = FontWeight.Bold) },
                text = {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (step.offsetMinutesBeforeServe == 0) "SERVE (T-0)" else "T-${step.offsetMinutesBeforeServe}m before serve",
                            color = tokens.accent,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { nudgeBy(5) }) {
                                Text("Earlier (+5m)", color = tokens.textPrimary, fontSize = 12.sp)
                            }
                            OutlinedButton(
                                onClick = { nudgeBy(-5) },
                                enabled = step.offsetMinutesBeforeServe > 0
                            ) {
                                Text("Later (-5m)", color = tokens.textPrimary, fontSize = 12.sp)
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { nudgeBy(1) }) {
                                Text("+1m", color = tokens.textSecondary, fontSize = 12.sp)
                            }
                            OutlinedButton(
                                onClick = { nudgeBy(-1) },
                                enabled = step.offsetMinutesBeforeServe > 0
                            ) {
                                Text("-1m", color = tokens.textSecondary, fontSize = 12.sp)
                            }
                        }
                    }
                },
                confirmButton = {
                    Button(
                        onClick = { nudgingStepId = null },
                        colors = ButtonDefaults.buttonColors(containerColor = tokens.accent)
                    ) {
                        Text("Done", color = tokens.background, fontWeight = FontWeight.Bold)
                    }
                }
            )
        } else {
            nudgingStepId = null
        }
    }

    if (showRecipePicker) {
        var search by remember { mutableStateOf("") }
        val filtered = remember(availableRecipes, search) {
            val q = search.trim().lowercase()
            if (q.isEmpty()) availableRecipes else availableRecipes.filter {
                it.title.lowercase().contains(q) ||
                        it.effectiveCategories.any { cat -> cat.lowercase().contains(q) }
            }
        }
        AlertDialog(
            onDismissRequest = { showRecipePicker = false },
            containerColor = tokens.surface,
            title = { Text("Pick ${pickerRole.label} Recipe", color = tokens.textPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = search,
                        onValueChange = { search = it },
                        placeholder = { Text("Search recipes...", fontSize = 12.sp) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    CompositionLocalProvider(LocalOverscrollFactory provides null) {
                        LazyColumn(
                            modifier = Modifier.heightIn(max = 260.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(filtered, key = { it.id }) { rec ->
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            val next = slots + MealSlot(
                                                recipeId = rec.id,
                                                role = pickerRole,
                                                servingsOverride = rec.baseServings.coerceAtLeast(1)
                                            )
                                            slots = next
                                            rebuildTimeline(updatedSlots = next)
                                            showRecipePicker = false
                                        },
                                    color = tokens.surfaceElevated,
                                    shape = RoundedCornerShape(10.dp),
                                    border = if (LocalOverlayChrome.current.hairlineBorderAlpha > 0f) BorderStroke(OverlayChrome.InnerBorderWidth, tokens.accent.copy(alpha = (LocalOverlayChrome.current.hairlineBorderAlpha * 0.68f).coerceIn(0f, 1f))) else null
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Text(rec.title, color = tokens.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                        Text(
                                            text = "${rec.effectiveCategories.first()} • ${rec.baseServings} serv • ${rec.totalMinutes}m",
                                            color = tokens.textSecondary,
                                            fontSize = 11.sp
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showRecipePicker = false }) {
                    Text("Cancel", color = tokens.textSecondary)
                }
            }
        )
    }

    if (showInlineCourseDialog) {
        var inlineTitle by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showInlineCourseDialog = false },
            containerColor = tokens.surface,
            title = { Text("Add Quick ${pickerRole.label}", color = tokens.textPrimary, fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = inlineTitle,
                    onValueChange = { inlineTitle = it },
                    label = { Text("Item (e.g. Store-bought salad kit)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    enabled = inlineTitle.trim().isNotEmpty(),
                    onClick = {
                        val next = slots + MealSlot(
                            role = pickerRole,
                            inlineTitle = inlineTitle.trim()
                        )
                        slots = next
                        rebuildTimeline(updatedSlots = next)
                        showInlineCourseDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = tokens.accent)
                ) {
                    Text("Add", color = tokens.background, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showInlineCourseDialog = false }) {
                    Text("Cancel", color = tokens.textSecondary)
                }
            }
        )
    }

    if (showDiscardConfirm) {
        AlertDialog(
            onDismissRequest = { showDiscardConfirm = false },
            properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
            containerColor = tokens.surface,
            title = { Text("Discard unsaved changes?", color = tokens.textPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    text = "You have unsaved edits to this @Meal. If you leave now, they'll be lost.",
                    color = tokens.textSecondary,
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showDiscardConfirm = false
                    onCancel()
                }) {
                    Text("Discard", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardConfirm = false }) {
                    Text("Keep Editing", color = tokens.accent, fontWeight = FontWeight.SemiBold)
                }
            }
        )
    }

    if (showDeleteConfirm && existingMeal != null && onDelete != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            containerColor = tokens.surface,
            title = { Text("Delete \"@${existingMeal.name}\"?", color = tokens.textPrimary) },
            text = { Text("This will remove the @Meal bundle. Your individual recipes will remain untouched.", color = tokens.textSecondary) },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteConfirm = false
                    onDelete(existingMeal.id)
                }) {
                    Text("Delete", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Cancel", color = tokens.textSecondary)
                }
            }
        )
    }
}
