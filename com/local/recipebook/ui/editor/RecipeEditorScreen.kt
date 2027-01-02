/*
 * ARCH CONTRACT — RecipeEditorScreen
 * Role: Full in-app recipe editor for metadata, organization, equipment, ingredients, steps, notes, photo, and nutrition.
 * Owns: Draft recipe form state, unsaved-change guard (BackHandler), and derived step prep/cook totals.
 * Does NOT own: Library persistence (RecipeBookAppState) or individual section layouts (RecipeEditorSections / RecipePhotoSection).
 * Depends on: ui.editor.RecipeEditorSections, ui.editor.RecipePhotoSection, domain.nutrition.NutritionEstimator
 * Invariant: Always prompt before discarding unsaved changes; never wipe source recipe until Save is confirmed.
 */
/*
 * FILE MAP
 * - RecipeEditorScreen: full recipe editor with Equipment, Ingredients, Steps, Notes, Photo, Nutrition
 */
package com.local.recipebook.ui.editor

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import com.local.recipebook.core.theme.LocalThemeTokens
import com.local.recipebook.ui.shared.LocalOverlayChrome
import com.local.recipebook.ui.shared.OverlayChrome
import com.local.recipebook.data.schema.*
import com.local.recipebook.domain.nutrition.NutritionEstimator
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecipeEditorScreen(
    existingRecipe: Recipe?,
    isExistingSavedRecipe: Boolean,
    nutritionEnabled: Boolean = true,
    householdEnabled: Boolean = true,
    availableLibraryTags: List<String> = emptyList(),
    availableCollections: List<String> = emptyList(),
    availableRecipes: List<Recipe> = emptyList(),
    availableMeals: List<Meal> = emptyList(),
    onSave: (Recipe, List<Pair<String, MealCourseRole>>) -> Unit,
    onDelete: ((String) -> Unit)? = null,
    onCancel: () -> Unit
) {
    val tokens = LocalThemeTokens.current
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    val showScrollToTop by remember {
        derivedStateOf { listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 250 }
    }

    var showDeleteConfirm by rememberSaveable { mutableStateOf(false) }
    var showDiscardConfirm by rememberSaveable { mutableStateOf(false) }

    val initialTitle = existingRecipe?.title ?: ""
    val initialCategories = remember(existingRecipe) {
        existingRecipe?.effectiveCategories ?: listOf("Everyday Favorites")
    }
    val initialSubtitle = existingRecipe?.subtitle ?: ""
    val initialImagePath = existingRecipe?.imagePath
    val initialServingsText = (existingRecipe?.baseServings ?: 4).toString()
    val initialPrepText = (existingRecipe?.prepMinutes ?: 10).toString()
    val initialCookText = (existingRecipe?.cookMinutes ?: 20).toString()
    val initialTags = existingRecipe?.tags ?: listOf("homemade")
    val initialRelatedRecipeIds = existingRecipe?.relatedRecipeIds ?: emptyList()
    val initialNotes = remember(existingRecipe) { existingRecipe?.notes ?: emptyList() }
    val initialShareWithGuests = existingRecipe?.shareWithGuests ?: true

    val initialAssignedMeals = remember(existingRecipe, availableMeals) {
        val recId = existingRecipe?.id ?: return@remember emptyList()
        availableMeals.mapNotNull { meal ->
            meal.slots.firstOrNull { it.recipeId == recId }?.let { slot ->
                meal.name to slot.role
            }
        }
    }

    var title by remember { mutableStateOf(initialTitle) }
    var categories by remember { mutableStateOf(initialCategories) }
    var subtitle by remember { mutableStateOf(initialSubtitle) }
    var imagePath by remember { mutableStateOf(initialImagePath) }
    var shareWithGuests by remember { mutableStateOf(initialShareWithGuests) }
    var servingsText by remember { mutableStateOf(initialServingsText) }
    var prepText by remember { mutableStateOf(initialPrepText) }
    var cookText by remember { mutableStateOf(initialCookText) }
    var tags by remember { mutableStateOf(initialTags) }
    var relatedRecipeIds by remember { mutableStateOf(initialRelatedRecipeIds) }
    var assignedMeals by remember { mutableStateOf(initialAssignedMeals) }
    var notes by remember { mutableStateOf(initialNotes) }

    val initialCaloriesText = existingRecipe?.nutrition?.caloriesPerServing?.takeIf { it > 0 }?.toString() ?: ""
    val initialProteinText = existingRecipe?.nutrition?.proteinGrams?.takeIf { it > 0 }?.toString() ?: ""
    val initialCarbsText = existingRecipe?.nutrition?.carbsGrams?.takeIf { it > 0 }?.toString() ?: ""
    val initialFatText = existingRecipe?.nutrition?.fatGrams?.takeIf { it > 0 }?.toString() ?: ""

    var caloriesText by remember { mutableStateOf(initialCaloriesText) }
    var proteinText by remember { mutableStateOf(initialProteinText) }
    var carbsText by remember { mutableStateOf(initialCarbsText) }
    var fatText by remember { mutableStateOf(initialFatText) }

    val initialEquipment = remember(existingRecipe) {
        existingRecipe?.equipment ?: listOf(
            EquipmentItem(
                id = "eq_default_1",
                name = "Standard Stovetop",
                specNote = "Medium heat",
                pairableRole = "cooktop",
                isDefaultAssumed = true
            )
        )
    }
    val initialIngredients = remember(existingRecipe) {
        existingRecipe?.ingredients ?: listOf(
            IngredientItem(id = "ing_1", qty = 1.0, unit = "tbsp", name = "")
        )
    }
    val initialSteps = remember(existingRecipe) {
        existingRecipe?.steps ?: listOf(
            ProcedureStep(stepNumber = 1, title = "", summary = "", instruction = "")
        )
    }

    var equipment by remember { mutableStateOf(initialEquipment) }
    var ingredients by remember { mutableStateOf(initialIngredients) }
    var steps by remember { mutableStateOf(initialSteps) }

    val stepPrepSum = remember(steps) { steps.sumOf { it.prepMinutes.coerceAtLeast(0) } }
    val stepCookSum = remember(steps) { steps.sumOf { it.cookMinutes.coerceAtLeast(0) } }
    val prepDerivedFromSteps = stepPrepSum > 0
    val cookDerivedFromSteps = stepCookSum > 0

    val hasUnsavedChanges = remember(
        title, categories, subtitle, imagePath, servingsText, prepText, cookText,
        tags, relatedRecipeIds, assignedMeals, notes, caloriesText, proteinText, carbsText, fatText,
        equipment, ingredients, steps
    ) {
        title != initialTitle ||
                categories != initialCategories ||
                subtitle != initialSubtitle ||
                imagePath != initialImagePath ||
                servingsText != initialServingsText ||
                prepText != initialPrepText ||
                cookText != initialCookText ||
                tags != initialTags ||
                relatedRecipeIds != initialRelatedRecipeIds ||
                assignedMeals != initialAssignedMeals ||
                notes != initialNotes ||
                caloriesText != initialCaloriesText ||
                proteinText != initialProteinText ||
                carbsText != initialCarbsText ||
                fatText != initialFatText ||
                equipment != initialEquipment ||
                ingredients != initialIngredients ||
                steps != initialSteps
    }

    fun requestCancel() {
        if (hasUnsavedChanges) showDiscardConfirm = true else onCancel()
    }

    BackHandler { requestCancel() }

    val allCollectionOptions = remember(availableCollections) {
        (availableCollections + "Everyday Favorites")
            .map { it.trim().removePrefix("&").trim() }
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase() }
            .sorted()
    }

    val canSave = title.isNotBlank() && steps.any { it.instruction.isNotBlank() }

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
                        text = if (isExistingSavedRecipe) "Edit Recipe" else "New Recipe",
                        color = tokens.textPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp
                    )
                    Button(
                        enabled = canSave,
                        onClick = {
                            val cleanEquipment = equipment.filter { it.name.isNotBlank() }
                            val cleanIngredients = ingredients.filter { it.name.isNotBlank() }
                            val validIngIds = cleanIngredients.map { it.id }.toSet()
                            val cleanSteps = steps.filter { it.instruction.isNotBlank() }
                                .mapIndexed { idx, s ->
                                    s.copy(
                                        stepNumber = idx + 1,
                                        title = s.title.ifBlank { "Step ${idx + 1}" },
                                        summary = s.summary.ifBlank { s.instruction.take(55) },
                                        ingredientIds = s.ingredientIds.filter { it in validIngIds }
                                    )
                                }
                            val cleanNotes = notes
                                .map { it.copy(text = it.text.trim()) }
                                .filter { it.text.isNotEmpty() }

                            val cal = caloriesText.trim().toIntOrNull() ?: 0
                            val pro = proteinText.trim().toIntOrNull() ?: 0
                            val carb = carbsText.trim().toIntOrNull() ?: 0
                            val fat = fatText.trim().toIntOrNull() ?: 0
                            val updatedNutrition = if (cal > 0 || pro > 0 || carb > 0 || fat > 0) {
                                NutritionEstimate(
                                    caloriesPerServing = cal,
                                    proteinGrams = pro,
                                    carbsGrams = carb,
                                    fatGrams = fat
                                )
                            } else null

                            val finalStepPrepSum = cleanSteps.sumOf { it.prepMinutes.coerceAtLeast(0) }
                            val finalStepCookSum = cleanSteps.sumOf { it.cookMinutes.coerceAtLeast(0) }
                            val resolvedPrepMinutes = if (finalStepPrepSum > 0) finalStepPrepSum else (prepText.toIntOrNull() ?: 10)
                            val resolvedCookMinutes = if (finalStepCookSum > 0) finalStepCookSum else (cookText.toIntOrNull() ?: 20)

                            val cleanCategories = categories
                                .map { it.trim().removePrefix("&").trim() }
                                .filter { it.isNotEmpty() }
                                .distinctBy { it.lowercase() }
                                .ifEmpty { listOf("Everyday Favorites") }

                            val saved = Recipe(
                                id = existingRecipe?.id ?: "rec_${System.currentTimeMillis()}",
                                bookTitle = cleanCategories.first(),
                                bookTitles = cleanCategories,
                                title = title.trim(),
                                subtitle = subtitle.trim().ifBlank { "${cleanIngredients.size} ingredients • ${cleanSteps.size} steps" },
                                baseServings = servingsText.toIntOrNull()?.coerceAtLeast(1) ?: 4,
                                prepMinutes = resolvedPrepMinutes,
                                cookMinutes = resolvedCookMinutes,
                                difficulty = existingRecipe?.difficulty ?: "Easy",
                                tags = tags.map { it.trim().removePrefix("#").lowercase() }
                                    .filter { it.isNotEmpty() }
                                    .distinct(),
                                ingredients = cleanIngredients,
                                equipment = cleanEquipment,
                                steps = cleanSteps,
                                outdoorMeta = existingRecipe?.outdoorMeta,
                                nutrition = updatedNutrition,
                                notes = cleanNotes,
                                imagePath = imagePath,
                                isFavorite = existingRecipe?.isFavorite ?: false,
                                rating = existingRecipe?.rating ?: 0,
                                relatedRecipeIds = relatedRecipeIds.distinct(),
                                provenance = existingRecipe?.provenance,
                                shareWithGuests = shareWithGuests
                            )
                            onSave(saved, assignedMeals)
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
            item {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = tokens.surface,
                    border = BorderStroke(1.dp, tokens.border.copy(alpha = 0.6f)),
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
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Recipe Title *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = subtitle,
                        onValueChange = { subtitle = it },
                        label = { Text("Short Description (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = servingsText,
                            onValueChange = { servingsText = it },
                            label = { Text("Servings") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = if (prepDerivedFromSteps) stepPrepSum.toString() else prepText,
                            onValueChange = { if (!prepDerivedFromSteps) prepText = it },
                            readOnly = prepDerivedFromSteps,
                            label = { Text(if (prepDerivedFromSteps) "Prep (auto)" else "Prep (m)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = if (cookDerivedFromSteps) stepCookSum.toString() else cookText,
                            onValueChange = { if (!cookDerivedFromSteps) cookText = it },
                            readOnly = cookDerivedFromSteps,
                            label = { Text(if (cookDerivedFromSteps) "Cook (auto)" else "Cook (m)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            item {
                OrganizationSection(
                    categories = categories,
                    suggestedCategories = allCollectionOptions,
                    onUpdateCategories = { categories = it },
                    tags = tags,
                    suggestedTags = availableLibraryTags,
                    onUpdateTags = { tags = it },
                    assignedMeals = assignedMeals,
                    availableMeals = availableMeals,
                    onUpdateMeals = { assignedMeals = it }
                )
            }

            item { EquipmentEditorSection(equipment = equipment, onUpdate = { equipment = it }) }
            item { IngredientEditorSection(ingredients = ingredients, onUpdate = { ingredients = it }) }
            item {
                StepEditorSection(
                    steps = steps,
                    availableIngredients = ingredients,
                    onUpdate = { steps = it }
                )
            }

            item {
                NotesEditorSection(
                    notes = notes,
                    stepCount = steps.size,
                    onUpdate = { notes = it }
                )
            }

            item {
                RecipePhotoSection(
                    imagePath = imagePath,
                    onImagePathChange = { imagePath = it }
                )
            }

            if (nutritionEnabled) {
                item {
                    Surface(
                        color = tokens.surface,
                        shape = RoundedCornerShape(12.dp),
                        border = if (LocalOverlayChrome.current.hairlineBorderAlpha > 0f) BorderStroke(OverlayChrome.InnerBorderWidth, tokens.accent.copy(alpha = (LocalOverlayChrome.current.hairlineBorderAlpha * 0.68f).coerceIn(0f, 1f))) else null
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "NUTRITION & MACROS (PER SERVING)",
                                    color = tokens.accent,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                OutlinedButton(
                                    enabled = ingredients.any { it.name.isNotBlank() },
                                    onClick = {
                                        val est = NutritionEstimator.estimate(
                                            ingredients = ingredients.filter { it.name.isNotBlank() },
                                            servings = servingsText.toIntOrNull()?.coerceAtLeast(1) ?: 4
                                        )
                                        if (est != null) {
                                            caloriesText = est.caloriesPerServing.toString()
                                            proteinText = est.proteinGrams.toString()
                                            carbsText = est.carbsGrams.toString()
                                            fatText = est.fatGrams.toString()
                                        }
                                    },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                    modifier = Modifier.height(28.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = "Auto-estimate macros from ingredients",
                                        tint = tokens.accent,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = "Estimate",
                                        color = tokens.accent,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = caloriesText,
                                    onValueChange = { caloriesText = it.filter(Char::isDigit) },
                                    label = { Text("Calories", fontSize = 12.sp) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = proteinText,
                                    onValueChange = { proteinText = it.filter(Char::isDigit) },
                                    label = { Text("Protein (g)", fontSize = 12.sp) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = carbsText,
                                    onValueChange = { carbsText = it.filter(Char::isDigit) },
                                    label = { Text("Carbs (g)", fontSize = 12.sp) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = fatText,
                                    onValueChange = { fatText = it.filter(Char::isDigit) },
                                    label = { Text("Fat (g)", fontSize = 12.sp) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }

            if (isExistingSavedRecipe && existingRecipe != null && onDelete != null) {
                item {
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { showDeleteConfirm = true },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
                    ) {
                        Text("Delete Recipe", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    if (showDiscardConfirm) {
        AlertDialog(
            onDismissRequest = { showDiscardConfirm = false },
            properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
            containerColor = tokens.surface,
            title = { Text("Discard unsaved changes?", color = tokens.textPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    text = "You have unsaved edits to this recipe. If you leave now, they'll be lost.",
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

    if (showDeleteConfirm && existingRecipe != null && onDelete != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            containerColor = tokens.surface,
            title = { Text("Delete \"${existingRecipe.title}\"?", color = tokens.textPrimary) },
            text = { Text("This will permanently remove the recipe from your local library.", color = tokens.textSecondary) },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteConfirm = false
                    onDelete(existingRecipe.id)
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
