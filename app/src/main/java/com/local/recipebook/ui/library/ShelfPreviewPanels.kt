/*
 * FILE MAP
 * - ShelfMealPreviewDialog / ShelfMealPreviewPanel: meal preview linked to LocalOverlayChrome
 * - ShelfRecipePreviewDialog / ShelfRecipePreviewPanel: recipe preview linked to LocalOverlayChrome
 *   with merged [N srv] <-> [- N +] + macro row and inline status-cycle & tick-editable note
 */
package com.local.recipebook.ui.library

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.local.recipebook.core.modules.WorkspaceLayers
import com.local.recipebook.core.theme.LocalThemeTokens
import com.local.recipebook.data.schema.Meal
import com.local.recipebook.data.schema.Recipe
import com.local.recipebook.data.schema.RecipeNote
import com.local.recipebook.domain.nutrition.MealNutritionAggregator
import com.local.recipebook.ui.shared.LocalOverlayChrome
import com.local.recipebook.ui.shared.NutritionCompactRow
import com.local.recipebook.ui.shared.NutritionSnapshot
import com.local.recipebook.ui.shared.OverlayChrome
import com.local.recipebook.ui.shared.WispyHairlineDivider
import com.local.recipebook.ui.shared.WispyPrimaryButton
import java.time.LocalDate
import kotlin.math.roundToInt

private val NOTE_STATUS_ORDER = listOf("note", "tip", "amendment", "important", "caution")

private fun nextNoteStatus(current: String): String {
    val normalized = current.trim().lowercase()
    val idx = NOTE_STATUS_ORDER.indexOf(normalized)
    return if (idx < 0 || idx == NOTE_STATUS_ORDER.lastIndex) NOTE_STATUS_ORDER.first()
    else NOTE_STATUS_ORDER[idx + 1]
}

private fun noteStatusLabel(type: String): String = when (type.trim().lowercase()) {
    "tip" -> "TIP"
    "amendment" -> "AMEND"
    "important" -> "IMPORTANT"
    "caution", "danger", "attention" -> "CAUTION"
    "cook_log" -> "LOG"
    else -> "NOTE"
}

@Composable
private fun noteStatusColor(type: String): Color {
    val tokens = LocalThemeTokens.current
    return when (type.trim().lowercase()) {
        "caution", "danger" -> MaterialTheme.colorScheme.error
        "important", "attention" -> tokens.timerActive
        else -> tokens.accent
    }
}

private fun formatCourseTimeSummary(rec: Recipe): String {
    val parts = buildList {
        if (rec.prepMinutes > 0) add("${rec.prepMinutes}m prep")
        if (rec.cookMinutes > 0) add("${rec.cookMinutes}m cook")
        if (isEmpty() && rec.totalMinutes > 0) add("${rec.totalMinutes}m total")
        if (rec.steps.isNotEmpty()) {
            add("${rec.steps.size} ${if (rec.steps.size == 1) "step" else "steps"}")
        }
    }
    return parts.joinToString(" • ")
}

internal fun buildRecipeNutritionSnapshot(
    rec: Recipe,
    servingsOverride: Int? = null,
    fromMealName: String? = null
): NutritionSnapshot? {
    val n = rec.nutrition ?: return null
    val baseServ = rec.baseServings.coerceAtLeast(1)
    val effServ = (servingsOverride ?: baseServ).coerceAtLeast(1)
    val scale = effServ.toDouble() / baseServ.toDouble()
    val subtitle = buildList {
        if (effServ != baseServ) add("scaled to $effServ serv")
        else add("per serving")
        if (fromMealName != null) add("from $fromMealName")
    }.joinToString(" • ")

    return NutritionSnapshot(
        title = rec.title,
        subtitle = subtitle,
        calories = (n.caloriesPerServing * scale).roundToInt(),
        proteinGrams = (n.proteinGrams * scale).roundToInt(),
        carbsGrams = (n.carbsGrams * scale).roundToInt(),
        fatGrams = (n.fatGrams * scale).roundToInt()
    )
}

internal fun buildMealNutritionSnapshot(
    meal: Meal,
    recipesById: Map<String, Recipe>
): NutritionSnapshot {
    val totals = MealNutritionAggregator.aggregateMeal(meal, recipesById)
    val contributions = meal.slots.mapNotNull { slot ->
        val rec = recipesById[slot.recipeId] ?: return@mapNotNull null
        buildRecipeNutritionSnapshot(
            rec = rec,
            servingsOverride = slot.servingsOverride,
            fromMealName = meal.name
        )
    }
    return NutritionSnapshot(
        title = meal.name,
        subtitle = "${meal.slots.size} ${if (meal.slots.size == 1) "course" else "courses"}",
        calories = totals.calories,
        proteinGrams = totals.proteinGrams,
        carbsGrams = totals.carbsGrams,
        fatGrams = totals.fatGrams,
        contributions = contributions
    )
}

@Composable
internal fun ShelfMealPreviewDialog(
    meal: Meal,
    recipesById: Map<String, Recipe>,
    layers: WorkspaceLayers,
    mealSnapshot: NutritionSnapshot,
    onInspectNutrition: () -> Unit,
    onJumpToRecipe: (Recipe) -> Unit,
    onEdit: () -> Unit,
    onShare: () -> Unit,
    onCook: () -> Unit,
    onToggleFavorite: (() -> Unit)? = null,
    onRateMeal: ((Int) -> Unit)? = null,
    onUpdateMeal: ((Meal) -> Unit)? = null,
    onAddToMealPlan: (() -> Unit)? = null,
    onAddToGroceryList: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        ShelfMealPreviewPanel(
            meal = meal,
            recipesById = recipesById,
            layers = layers,
            mealSnapshot = mealSnapshot,
            onInspectNutrition = onInspectNutrition,
            onJumpToRecipe = onJumpToRecipe,
            onEdit = onEdit,
            onShare = onShare,
            onCook = onCook,
            onToggleFavorite = onToggleFavorite,
            onRateMeal = onRateMeal,
            onUpdateMeal = onUpdateMeal,
            onAddToMealPlan = onAddToMealPlan,
            onAddToGroceryList = onAddToGroceryList,
            onClose = onDismiss,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
        )
    }
}

@Composable
internal fun ShelfRecipePreviewDialog(
    recipe: Recipe,
    layers: WorkspaceLayers,
    nutritionSnapshot: NutritionSnapshot?,
    onInspectNutrition: () -> Unit,
    onShare: () -> Unit,
    onToggleFavorite: () -> Unit,
    onOpen: () -> Unit,
    onEdit: (() -> Unit)? = null,
    onRateRecipe: ((Int) -> Unit)? = null,
    onSaveNotes: ((String, List<RecipeNote>) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        ShelfRecipePreviewPanel(
            recipe = recipe,
            layers = layers,
            nutritionSnapshot = nutritionSnapshot,
            onInspectNutrition = onInspectNutrition,
            onShare = onShare,
            onToggleFavorite = onToggleFavorite,
            onOpen = onOpen,
            onEdit = onEdit,
            onRateRecipe = onRateRecipe,
            onSaveNotes = onSaveNotes,
            onClose = onDismiss,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
        )
    }
}

@Composable
internal fun ShelfMealPreviewPanel(
    meal: Meal,
    recipesById: Map<String, Recipe>,
    layers: WorkspaceLayers,
    mealSnapshot: NutritionSnapshot,
    onInspectNutrition: () -> Unit,
    onJumpToRecipe: (Recipe) -> Unit,
    onEdit: () -> Unit,
    onShare: () -> Unit,
    onCook: () -> Unit,
    onToggleFavorite: (() -> Unit)? = null,
    onRateMeal: ((Int) -> Unit)? = null,
    onUpdateMeal: ((Meal) -> Unit)? = null,
    onAddToMealPlan: (() -> Unit)? = null,
    onAddToGroceryList: (() -> Unit)? = null,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalThemeTokens.current
    val chrome = LocalOverlayChrome.current
    val cardRadius = chrome.cornerRadiusDp.dp
    val innerRadius = (chrome.cornerRadiusDp * 0.65f).coerceIn(4f, 20f).dp
    val borderAlpha = chrome.hairlineBorderAlpha.coerceIn(0f, 1f)
    val itemBorder = if (borderAlpha > 0f) BorderStroke(OverlayChrome.InnerBorderWidth, tokens.accent.copy(alpha = (borderAlpha * 0.85f).coerceIn(0f, 1f))) else null

    var activeServingPillIdx by remember(meal.id) { mutableStateOf<Int?>(null) }

    var courseServingsByIndex by remember(meal.id, meal.slots) {
        mutableStateOf(
            meal.slots.mapIndexedNotNull { idx, slot ->
                val rec = if (slot.isInlineCourse) null else recipesById[slot.recipeId]
                val initial = (slot.servingsOverride ?: rec?.baseServings ?: 0).coerceAtLeast(1)
                if (rec != null) idx to initial else null
            }.toMap()
        )
    }

    val workingMeal = remember(meal, courseServingsByIndex) {
        val updatedSlots = meal.slots.mapIndexed { idx, slot ->
            val override = courseServingsByIndex[idx]
            if (override != null && !slot.isInlineCourse) {
                slot.copy(servingsOverride = override)
            } else {
                slot
            }
        }
        meal.copy(slots = updatedSlots)
    }

    val liveSnapshot = remember(workingMeal, recipesById) {
        buildMealNutritionSnapshot(workingMeal, recipesById)
    }

    val totalMinutes = remember(meal, recipesById) {
        meal.slots.sumOf { slot ->
            if (slot.isInlineCourse) 0 else recipesById[slot.recipeId]?.totalMinutes ?: 0
        }
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { activeServingPillIdx = null },
        shape = RoundedCornerShape(cardRadius),
        color = tokens.surfaceElevated.copy(alpha = (chrome.itemFillAlpha + 0.45f).coerceIn(0.65f, 0.98f)),
        border = if (borderAlpha > 0f) BorderStroke(OverlayChrome.OuterBorderWidth, tokens.accent.copy(alpha = (borderAlpha * 1.4f).coerceIn(0f, 1f))) else null
    ) {
        Column(
            modifier = Modifier
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = meal.name,
                        color = tokens.accent.copy(alpha = 0.92f),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    val meta = buildList {
                        add("${meal.slots.size} ${if (meal.slots.size == 1) "course" else "courses"}")
                        if (totalMinutes > 0) add("${totalMinutes}m")
                        if (meal.rating > 0 && layers.ratingsEnabled) add("★${meal.rating}")
                    }.joinToString(" • ")
                    Text(text = meta, color = tokens.textSecondary.copy(alpha = 0.78f), fontSize = 12.sp)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (layers.ratingsEnabled && onToggleFavorite != null) {
                        IconButton(onClick = onToggleFavorite, modifier = Modifier.size(32.dp)) {
                            Icon(
                                imageVector = if (meal.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                contentDescription = "Favorite meal",
                                tint = if (meal.isFavorite) tokens.accent else tokens.textSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    IconButton(onClick = onClose, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Rounded.Close, "Close preview", tint = tokens.textSecondary, modifier = Modifier.size(18.dp))
                    }
                }
            }

            if (layers.ratingsEnabled && onRateMeal != null) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("Rating:", color = tokens.textSecondary, fontSize = 11.sp, modifier = Modifier.padding(end = 6.dp))
                    (1..5).forEach { star ->
                        val isFilled = star <= meal.rating
                        IconButton(onClick = { onRateMeal(if (meal.rating == star) 0 else star) }, modifier = Modifier.size(28.dp)) {
                            Icon(
                                imageVector = if (isFilled) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                                contentDescription = "Rate $star stars",
                                tint = if (isFilled) tokens.accent else tokens.textSecondary.copy(alpha = 0.5f),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            if (meal.notes.isNotBlank()) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("NOTE", color = tokens.accent, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp)
                    Text(meal.notes, color = tokens.textPrimary.copy(alpha = 0.9f), fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                }
            }

            if (layers.nutritionEnabled && liveSnapshot.hasData) {
                NutritionCompactRow(snapshot = liveSnapshot, barWidth = 84.dp, showBadge = true, onClick = onInspectNutrition)
                WispyHairlineDivider()
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("COURSES", color = tokens.textSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp)
                meal.slots.forEachIndexed { idx, slot ->
                    val rec = recipesById[slot.recipeId]
                    val label = if (slot.isInlineCourse) slot.inlineTitle else rec?.title ?: "Removed recipe"
                    val currentServings = courseServingsByIndex[idx] ?: slot.servingsOverride ?: rec?.baseServings ?: 1
                    val isEditingThisPill = activeServingPillIdx == idx

                    Surface(
                        shape = RoundedCornerShape(innerRadius),
                        color = tokens.surface.copy(alpha = chrome.itemFillAlpha.coerceIn(0.25f, 0.95f)),
                        border = itemBorder,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = rec != null) {
                                activeServingPillIdx = null
                                if (rec != null) onJumpToRecipe(rec)
                            }
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(slot.role.label.uppercase(), color = tokens.accent, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                    Text(label, color = if (rec != null || slot.isInlineCourse) tokens.textPrimary else tokens.textSecondary, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                if (rec != null) {
                                    Text("View →", color = tokens.accent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }

                            if (rec != null) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text(formatCourseTimeSummary(rec), color = tokens.textSecondary, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(end = 8.dp))
                                    Surface(
                                        color = tokens.surfaceElevated.copy(alpha = 0.7f),
                                        shape = RoundedCornerShape(innerRadius),
                                        border = if (isEditingThisPill) BorderStroke(0.75.dp, tokens.accent) else itemBorder
                                    ) {
                                        if (isEditingThisPill) {
                                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)) {
                                                Text(
                                                    text = "−",
                                                    color = if (currentServings > 1) tokens.accent else tokens.textSecondary.copy(alpha = 0.4f),
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.clickable(enabled = currentServings > 1) {
                                                        val next = currentServings - 1
                                                        val nextMap = courseServingsByIndex + (idx to next)
                                                        courseServingsByIndex = nextMap
                                                        val updatedSlots = meal.slots.mapIndexed { sIdx, s ->
                                                            val ov = nextMap[sIdx]
                                                            if (ov != null && !s.isInlineCourse) s.copy(servingsOverride = ov) else s
                                                        }
                                                        onUpdateMeal?.invoke(meal.copy(slots = updatedSlots))
                                                    }.padding(horizontal = 6.dp)
                                                )
                                                Text("$currentServings", color = tokens.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clickable { activeServingPillIdx = null }.padding(horizontal = 4.dp))
                                                Text(
                                                    text = "+",
                                                    color = tokens.accent,
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.clickable {
                                                        val next = currentServings + 1
                                                        val nextMap = courseServingsByIndex + (idx to next)
                                                        courseServingsByIndex = nextMap
                                                        val updatedSlots = meal.slots.mapIndexed { sIdx, s ->
                                                            val ov = nextMap[sIdx]
                                                            if (ov != null && !s.isInlineCourse) s.copy(servingsOverride = ov) else s
                                                        }
                                                        onUpdateMeal?.invoke(meal.copy(slots = updatedSlots))
                                                    }.padding(horizontal = 6.dp)
                                                )
                                            }
                                        } else {
                                            Text("$currentServings srv", color = tokens.textSecondary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable { activeServingPillIdx = idx }.padding(horizontal = 8.dp, vertical = 3.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (layers.mealPlannerEnabled && (onAddToMealPlan != null || onAddToGroceryList != null)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (onAddToMealPlan != null) {
                        OutlinedButton(onClick = onAddToMealPlan, border = itemBorder, shape = RoundedCornerShape(innerRadius), modifier = Modifier.weight(1f).height(36.dp), contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp)) {
                            Icon(Icons.Rounded.CalendarMonth, null, tint = tokens.accent, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Meal Plan", color = tokens.textPrimary, fontSize = 12.sp)
                        }
                    }
                    if (onAddToGroceryList != null) {
                        OutlinedButton(onClick = onAddToGroceryList, border = itemBorder, shape = RoundedCornerShape(innerRadius), modifier = Modifier.weight(1f).height(36.dp), contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp)) {
                            Icon(Icons.Rounded.ShoppingCart, null, tint = tokens.accent, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Grocery List", color = tokens.textPrimary, fontSize = 12.sp)
                        }
                    }
                }
            }

            WispyHairlineDivider()

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(onClick = onEdit, border = itemBorder, shape = RoundedCornerShape(innerRadius), modifier = Modifier.height(38.dp), contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp)) {
                    Text("Edit", color = tokens.textPrimary, fontSize = 12.sp)
                }
                OutlinedButton(onClick = onShare, border = itemBorder, shape = RoundedCornerShape(innerRadius), modifier = Modifier.height(38.dp), contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp)) {
                    Text("Share", color = tokens.accent, fontSize = 12.sp)
                }
                WispyPrimaryButton(text = "Cook Meal →", onClick = onCook, modifier = Modifier.weight(1f).height(38.dp))
            }
        }
    }
}

@Composable
internal fun ShelfRecipePreviewPanel(
    recipe: Recipe,
    layers: WorkspaceLayers,
    nutritionSnapshot: NutritionSnapshot?,
    onInspectNutrition: () -> Unit,
    onShare: () -> Unit,
    onToggleFavorite: () -> Unit,
    onOpen: () -> Unit,
    onEdit: (() -> Unit)? = null,
    onRateRecipe: ((Int) -> Unit)? = null,
    onSaveNotes: ((String, List<RecipeNote>) -> Unit)? = null,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalThemeTokens.current
    val chrome = LocalOverlayChrome.current
    val cardRadius = chrome.cornerRadiusDp.dp
    val innerRadius = (chrome.cornerRadiusDp * 0.65f).coerceIn(4f, 20f).dp
    val borderAlpha = chrome.hairlineBorderAlpha.coerceIn(0f, 1f)
    val itemBorder = if (borderAlpha > 0f) BorderStroke(OverlayChrome.InnerBorderWidth, tokens.accent.copy(alpha = (borderAlpha * 0.85f).coerceIn(0f, 1f))) else null

    val focusManager = LocalFocusManager.current
    var previewServings by remember(recipe.id, recipe.baseServings) {
        mutableIntStateOf(recipe.baseServings.coerceAtLeast(1))
    }
    var isEditingServings by remember(recipe.id) { mutableStateOf(false) }
    var stepsExpanded by remember(recipe.id) { mutableStateOf(false) }

    val leadNote = recipe.notes.firstOrNull()
    var isEditingNote by remember(recipe.id) { mutableStateOf(false) }
    var draftNoteText by remember(recipe.id, leadNote?.text) {
        mutableStateOf(leadNote?.text.orEmpty())
    }
    var draftNoteType by remember(recipe.id, leadNote?.type) {
        mutableStateOf(leadNote?.type ?: "note")
    }

    fun commitInlineNote() {
        val save = onSaveNotes ?: return
        val trimmed = draftNoteText.trim()
        val updatedNotes = when {
            trimmed.isEmpty() -> if (recipe.notes.isNotEmpty()) recipe.notes.drop(1) else emptyList()
            recipe.notes.isEmpty() -> listOf(
                RecipeNote(
                    id = "note_${System.currentTimeMillis()}",
                    type = draftNoteType,
                    date = LocalDate.now().toString(),
                    text = trimmed,
                    stepRef = null,
                    isPrivate = false
                )
            )
            else -> listOf(
                recipe.notes.first().copy(text = trimmed, type = draftNoteType, date = LocalDate.now().toString())
            ) + recipe.notes.drop(1)
        }
        save(recipe.id, updatedNotes)
        isEditingNote = false
        focusManager.clearFocus()
    }

    fun cycleStatusImmediate() {
        val next = nextNoteStatus(draftNoteType)
        draftNoteType = next
        val save = onSaveNotes
        if (save != null && recipe.notes.isNotEmpty()) {
            val updated = listOf(recipe.notes.first().copy(type = next)) + recipe.notes.drop(1)
            save(recipe.id, updated)
        }
    }

    val scaledSnapshot = remember(recipe, previewServings, nutritionSnapshot) {
        if (nutritionSnapshot == null) null
        else buildRecipeNutritionSnapshot(recipe, servingsOverride = previewServings) ?: nutritionSnapshot
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                isEditingServings = false
                focusManager.clearFocus()
            },
        shape = RoundedCornerShape(cardRadius),
        color = tokens.surfaceElevated.copy(alpha = (chrome.itemFillAlpha + 0.45f).coerceIn(0.65f, 0.98f)),
        border = if (borderAlpha > 0f) BorderStroke(OverlayChrome.OuterBorderWidth, tokens.accent.copy(alpha = (borderAlpha * 1.4f).coerceIn(0f, 1f))) else null
    ) {
        Column(
            modifier = Modifier
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(recipe.title, color = tokens.textPrimary.copy(alpha = 0.94f), fontSize = 18.sp, fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    val meta = buildList {
                        if (recipe.totalMinutes > 0) add("${recipe.totalMinutes}m")
                        if (recipe.ingredients.isNotEmpty()) add("${recipe.ingredients.size} ingredients")
                        if (recipe.steps.isNotEmpty()) add("${recipe.steps.size} ${if (recipe.steps.size == 1) "step" else "steps"}")
                        if (recipe.rating > 0 && layers.ratingsEnabled) add("★${recipe.rating}")
                    }.joinToString(" • ")
                    if (meta.isNotBlank()) Text(meta, color = tokens.textSecondary.copy(alpha = 0.78f), fontSize = 12.sp)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (layers.ratingsEnabled) {
                        IconButton(onClick = onToggleFavorite, modifier = Modifier.size(32.dp)) {
                            Icon(if (recipe.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, "Favorite", tint = if (recipe.isFavorite) tokens.accent else tokens.textSecondary, modifier = Modifier.size(20.dp))
                        }
                    }
                    IconButton(onClick = onClose, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Rounded.Close, "Close preview", tint = tokens.textSecondary, modifier = Modifier.size(18.dp))
                    }
                }
            }

            if (layers.ratingsEnabled && onRateRecipe != null) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("Rating:", color = tokens.textSecondary, fontSize = 11.sp, modifier = Modifier.padding(end = 6.dp))
                    (1..5).forEach { star ->
                        val isFilled = star <= recipe.rating
                        IconButton(onClick = { onRateRecipe(if (recipe.rating == star) 0 else star) }, modifier = Modifier.size(28.dp)) {
                            Icon(if (isFilled) Icons.Rounded.Star else Icons.Rounded.StarOutline, "Rate $star stars", tint = if (isFilled) tokens.accent else tokens.textSecondary.copy(alpha = 0.5f), modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }

            val cleanTags = remember(recipe.tags) {
                recipe.tags.map { it.trim().removePrefix("#") }.filter { it.isNotEmpty() }.distinct()
            }
            if (cleanTags.isNotEmpty()) {
                LazyRow(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(cleanTags, key = { "rtag_$it" }) { tag ->
                        Surface(shape = RoundedCornerShape(innerRadius), color = tokens.surface.copy(alpha = chrome.itemFillAlpha.coerceIn(0.2f, 0.9f)), border = itemBorder) {
                            Text("#$tag", color = tokens.textSecondary, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                        }
                    }
                }
            }

            if (recipe.subtitle.isNotBlank()) {
                Text(recipe.subtitle, color = tokens.textSecondary.copy(alpha = 0.85f), fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }

            if (leadNote != null || onSaveNotes != null) {
                val badgeColor = noteStatusColor(draftNoteType)
                if (isEditingNote && onSaveNotes != null) {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(noteStatusLabel(draftNoteType), color = badgeColor, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp, modifier = Modifier.clickable { cycleStatusImmediate() }.padding(horizontal = 4.dp, vertical = 6.dp))
                        OutlinedTextField(value = draftNoteText, onValueChange = { draftNoteText = it }, placeholder = { Text("Add a quick note…", fontSize = 11.sp) }, singleLine = true, keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done), keyboardActions = KeyboardActions(onDone = { commitInlineNote() }), modifier = Modifier.weight(1f))
                        FilledIconButton(onClick = { commitInlineNote() }, colors = IconButtonDefaults.filledIconButtonColors(containerColor = tokens.accent, contentColor = tokens.background), modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Rounded.Check, "Save note", modifier = Modifier.size(18.dp))
                        }
                    }
                } else if (leadNote != null) {
                    val extraCount = (recipe.notes.size - 1).coerceAtLeast(0)
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(noteStatusLabel(draftNoteType), color = badgeColor, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp, modifier = Modifier.clickable(enabled = onSaveNotes != null) { cycleStatusImmediate() })
                        if (leadNote.isPrivate) Icon(Icons.Rounded.Lock, "Private note", tint = tokens.textSecondary, modifier = Modifier.size(10.dp))
                        Text(
                            text = if (extraCount > 0) "${leadNote.text} (+$extraCount)" else leadNote.text,
                            color = tokens.textPrimary.copy(alpha = 0.9f),
                            fontSize = 12.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f).clickable(enabled = onSaveNotes != null) {
                                draftNoteText = leadNote.text
                                draftNoteType = leadNote.type
                                isEditingNote = true
                            }
                        )
                        if (onSaveNotes != null) {
                            IconButton(onClick = { draftNoteText = leadNote.text; draftNoteType = leadNote.type; isEditingNote = true }, modifier = Modifier.size(22.dp)) {
                                Icon(Icons.Rounded.Edit, "Edit note", tint = tokens.textSecondary, modifier = Modifier.size(13.dp))
                            }
                        }
                    }
                } else {
                    Text("+ Add note", color = tokens.accent.copy(alpha = 0.8f), fontSize = 11.sp, fontWeight = FontWeight.Medium, modifier = Modifier.clickable { draftNoteText = ""; draftNoteType = "note"; isEditingNote = true }.padding(vertical = 2.dp))
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    color = tokens.surface.copy(alpha = chrome.itemFillAlpha.coerceIn(0.25f, 0.9f)),
                    shape = RoundedCornerShape(innerRadius),
                    border = if (isEditingServings) BorderStroke(0.75.dp, tokens.accent) else itemBorder
                ) {
                    if (isEditingServings) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)) {
                            Text("−", color = if (previewServings > 1) tokens.accent else tokens.textSecondary.copy(alpha = 0.4f), fontSize = 14.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clickable(enabled = previewServings > 1) { previewServings-- }.padding(horizontal = 7.dp, vertical = 2.dp))
                            Text("$previewServings", color = tokens.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clickable { isEditingServings = false }.padding(horizontal = 4.dp))
                            Text("+", color = tokens.accent, fontSize = 14.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clickable { previewServings++ }.padding(horizontal = 7.dp, vertical = 2.dp))
                        }
                    } else {
                        Text("$previewServings srv", color = tokens.textSecondary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable { isEditingServings = true }.padding(horizontal = 9.dp, vertical = 4.dp))
                    }
                }

                if (layers.nutritionEnabled && scaledSnapshot != null && scaledSnapshot.hasData) {
                    NutritionCompactRow(snapshot = scaledSnapshot, barWidth = 76.dp, showBadge = true, onClick = onInspectNutrition, modifier = Modifier.weight(1f))
                }
            }

            if (recipe.steps.isNotEmpty()) {
                val visibleSteps = if (stepsExpanded) recipe.steps else recipe.steps.take(3)
                val remaining = recipe.steps.size - 3
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("AT A GLANCE", color = tokens.textSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp)
                    visibleSteps.forEachIndexed { idx, step ->
                        Text("${idx + 1}. ${step.instruction.trim()}", color = tokens.textPrimary.copy(alpha = 0.9f), fontSize = 12.sp, maxLines = if (stepsExpanded) Int.MAX_VALUE else 1, overflow = TextOverflow.Ellipsis)
                    }
                    if (remaining > 0) {
                        Text(if (stepsExpanded) "Show less" else "+ $remaining more ${if (remaining == 1) "step" else "steps"}", color = tokens.accent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable { stepsExpanded = !stepsExpanded }.padding(top = 4.dp, bottom = 2.dp))
                    }
                }
            }

            WispyHairlineDivider()

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (onEdit != null) {
                    OutlinedButton(onClick = onEdit, border = itemBorder, shape = RoundedCornerShape(innerRadius), modifier = Modifier.height(38.dp), contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp)) {
                        Text("Edit", color = tokens.textPrimary, fontSize = 12.sp)
                    }
                }
                OutlinedButton(onClick = onShare, border = itemBorder, shape = RoundedCornerShape(innerRadius), modifier = Modifier.height(38.dp), contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp)) {
                    Text("Share", color = tokens.accent, fontSize = 12.sp)
                }
                WispyPrimaryButton(text = "Open Recipe →", onClick = onOpen, modifier = Modifier.weight(1f).height(38.dp))
            }
        }
    }
}