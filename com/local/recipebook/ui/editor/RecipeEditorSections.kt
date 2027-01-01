/*
 * FILE MAP
 * - OrganizationSection, CategoryEditorSection, MealsEditorSection, TagEditorSection
 * - EquipmentEditorSection, IngredientEditorSection, StepEditorSection
 * - NotesEditorSection: editable accent block for RecipeNote (type, General/Step cycle, isPrivate, Done)
 * - RelatedRecipesEditorSection
 */
package com.local.recipebook.ui.editor

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalOverscrollFactory
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Loop
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.local.recipebook.core.theme.LocalThemeTokens
import com.local.recipebook.core.branding.BrandSkin
import com.local.recipebook.ui.shared.BrandedOverlayFrame
import com.local.recipebook.ui.shared.LocalOverlayChrome
import com.local.recipebook.ui.shared.WispyPrimaryButton
import com.local.recipebook.ui.shared.OverlayChrome
import com.local.recipebook.data.schema.EquipmentItem
import com.local.recipebook.data.schema.IngredientItem
import com.local.recipebook.data.schema.Meal
import com.local.recipebook.data.schema.MealCourseRole
import com.local.recipebook.data.schema.ProcedureStep
import com.local.recipebook.data.schema.Recipe
import com.local.recipebook.data.schema.RecipeNote
import com.local.recipebook.data.schema.StepTimer
import com.local.recipebook.domain.ingest.IngredientLineParser
import java.time.LocalDate

private data class EquipmentPreset(
    val name: String,
    val specNote: String,
    val pairableRole: String
)

private val standardEquipmentPresets = listOf(
    EquipmentPreset("Oven", "350°F", "oven"),
    EquipmentPreset("Standard Stovetop", "Medium heat", "cooktop"),
    EquipmentPreset("Air Fryer", "350°F", "airfryer"),
    EquipmentPreset("Convection Oven", "325°F", "convection"),
    EquipmentPreset("Dutch Oven (Roast / Uncovered)", "350°F", "dutch_oven_roast"),
    EquipmentPreset("Dutch Oven (Braise / Covered)", "325°F", "dutch_oven_braise"),
    EquipmentPreset("Slow Cooker", "Low", "slowcooker"),
    EquipmentPreset("Pressure Cooker / Instant Pot", "High pressure", "pressure")
)

private data class PendingSectionDelete(
    val title: String,
    val message: String,
    val confirmLabel: String = "Remove",
    val onConfirm: () -> Unit
)

@Composable
private fun SectionDeleteConfirmDialog(
    action: PendingSectionDelete,
    onDismiss: () -> Unit
) {
    val tokens = LocalThemeTokens.current
    AlertDialog(
        onDismissRequest = onDismiss,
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
                    onDismiss()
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
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = tokens.textSecondary)
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun OrganizationSection(
    categories: List<String>,
    suggestedCategories: List<String>,
    onUpdateCategories: (List<String>) -> Unit,
    tags: List<String>,
    suggestedTags: List<String>,
    onUpdateTags: (List<String>) -> Unit,
    assignedMeals: List<Pair<String, MealCourseRole>>? = null,
    availableMeals: List<Meal> = emptyList(),
    onUpdateMeals: ((List<Pair<String, MealCourseRole>>) -> Unit)? = null
) {
    val tokens = LocalThemeTokens.current
    var showSheet by remember { mutableStateOf(false) }

    val summaryParts = buildList {
        if (categories.isNotEmpty()) {
            add(categories.joinToString(", ") { "&$it" })
        }
        if (assignedMeals != null && assignedMeals.isNotEmpty()) {
            add(assignedMeals.joinToString(", ") { "@${it.first}" })
        }
        if (tags.isNotEmpty()) {
            add(tags.joinToString(" ") { "#$it" })
        }
    }
    val hasContent = summaryParts.isNotEmpty()
    val headerLabel = if (onUpdateMeals != null) "COLLECTIONS, @MEALS & TAGS" else "COLLECTIONS & TAGS"

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { showSheet = true },
        color = tokens.surface,
        shape = RoundedCornerShape(12.dp),
        border = if (LocalOverlayChrome.current.hairlineBorderAlpha > 0f) BorderStroke(OverlayChrome.InnerBorderWidth, tokens.accent.copy(alpha = (LocalOverlayChrome.current.hairlineBorderAlpha * 0.68f).coerceIn(0f, 1f))) else null
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = headerLabel,
                    color = tokens.accent,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (hasContent) summaryParts.joinToString(" • ") else "Tap to add collections & tags...",
                    color = if (hasContent) tokens.textPrimary else tokens.textSecondary,
                    fontSize = 13.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.padding(start = 10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = "Edit organization",
                    tint = tokens.accent,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "Edit",
                    color = tokens.accent,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }

    if (showSheet) {
        Dialog(
            onDismissRequest = { showSheet = false },
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false
            )
        ) {
        BrandedOverlayFrame(
            brand = BrandSkin(),
            heightFraction = 0.84f,
            onDismiss = { showSheet = false }
        ) {
            CompositionLocalProvider(LocalOverscrollFactory provides null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .imePadding()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (onUpdateMeals != null) "Organize Recipe" else "Organize @Meal",
                            color = tokens.textPrimary,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Button(
                            onClick = { showSheet = false },
                            colors = ButtonDefaults.buttonColors(containerColor = tokens.accent)
                        ) {
                            Text("Done", color = tokens.background, fontWeight = FontWeight.Bold)
                        }
                    }

                    CategoryEditorSection(
                        categories = categories,
                        suggestedCategories = suggestedCategories,
                        onUpdate = onUpdateCategories
                    )

                    if (assignedMeals != null && onUpdateMeals != null) {
                        HorizontalDivider(color = tokens.border)
                        MealsEditorSection(
                            assignedMeals = assignedMeals,
                            availableMeals = availableMeals,
                            onUpdate = onUpdateMeals
                        )
                    }

                    HorizontalDivider(color = tokens.border)
                    TagEditorSection(
                        tags = tags,
                        suggestedTags = suggestedTags,
                        onUpdate = onUpdateTags
                    )
                }
            }
        }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CategoryEditorSection(
    categories: List<String>,
    suggestedCategories: List<String>,
    onUpdate: (List<String>) -> Unit
) {
    val tokens = LocalThemeTokens.current
    var draftCollection by remember { mutableStateOf("") }

    fun addNormalizedCollection(raw: String) {
        val clean = raw.trim().removePrefix("&").trim()
        if (clean.isNotEmpty() && categories.none { it.equals(clean, ignoreCase = true) }) {
            onUpdate(categories + clean)
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("COLLECTIONS (&BOOKS)", color = tokens.accent, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            if (categories.size > 1) {
                TextButton(
                    onClick = { onUpdate(categories.take(1)) },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                    modifier = Modifier.height(28.dp)
                ) {
                    Text(
                        text = "Keep primary",
                        color = tokens.textSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        if (categories.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                categories.forEach { cat ->
                    FilterChip(
                        selected = true,
                        onClick = {
                            if (categories.size > 1) {
                                onUpdate(categories.filterNot { it.equals(cat, ignoreCase = true) })
                            }
                        },
                        label = { Text(if (categories.size > 1) "&$cat ✕" else "&$cat", fontSize = 12.sp) }
                    )
                }
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = draftCollection,
                onValueChange = { draftCollection = it },
                label = { Text("Add &collection (e.g. Weeknight, Grilling)") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedButton(
                enabled = draftCollection.trim().removePrefix("&").isNotEmpty(),
                onClick = {
                    addNormalizedCollection(draftCollection)
                    draftCollection = ""
                }
            ) {
                Text("+ Add", color = tokens.accent)
            }
        }

        val unusedSuggestions = suggestedCategories
            .map { it.trim().removePrefix("&").trim() }
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase() }
            .filter { sug -> categories.none { it.equals(sug, ignoreCase = true) } }

        if (unusedSuggestions.isNotEmpty()) {
            Text("Existing collections (tap to add):", color = tokens.textSecondary, fontSize = 12.sp)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                unusedSuggestions.take(12).forEach { sug ->
                    FilterChip(
                        selected = false,
                        onClick = { addNormalizedCollection(sug) },
                        label = { Text("&$sug", fontSize = 12.sp) }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MealsEditorSection(
    assignedMeals: List<Pair<String, MealCourseRole>>,
    availableMeals: List<Meal>,
    onUpdate: (List<Pair<String, MealCourseRole>>) -> Unit
) {
    val tokens = LocalThemeTokens.current
    var draftMealName by remember { mutableStateOf("") }
    var selectedRole by remember { mutableStateOf(MealCourseRole.MAIN) }

    fun addMeal(rawName: String, role: MealCourseRole = selectedRole) {
        val clean = rawName.trim().removePrefix("@").trim()
        if (clean.isNotEmpty() && assignedMeals.none { it.first.equals(clean, ignoreCase = true) }) {
            onUpdate(assignedMeals + (clean to role))
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("MEALS (@BUNDLES)", color = tokens.accent, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            if (assignedMeals.isNotEmpty()) {
                TextButton(
                    onClick = { onUpdate(emptyList()) },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                    modifier = Modifier.height(28.dp)
                ) {
                    Text(
                        text = "Clear all",
                        color = tokens.textSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        if (assignedMeals.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                assignedMeals.forEach { (mealName, role) ->
                    FilterChip(
                        selected = true,
                        onClick = {
                            onUpdate(assignedMeals.filterNot { it.first.equals(mealName, ignoreCase = true) })
                        },
                        label = {
                            Text(
                                text = "@$mealName (${role.label}) ✕",
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    )
                }
            }
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(MealCourseRole.entries) { role ->
                FilterChip(
                    selected = selectedRole == role,
                    onClick = { selectedRole = role },
                    label = { Text(role.label, fontSize = 11.sp) }
                )
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = draftMealName,
                onValueChange = { draftMealName = it },
                label = { Text("Add to @Meal (or type new name)") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedButton(
                enabled = draftMealName.trim().removePrefix("@").isNotEmpty(),
                onClick = {
                    addMeal(draftMealName, selectedRole)
                    draftMealName = ""
                }
            ) {
                Text("+ Add", color = tokens.accent)
            }
        }

        val unusedSuggestions = remember(availableMeals, assignedMeals, draftMealName) {
            val q = draftMealName.trim().removePrefix("@").lowercase()
            availableMeals
                .map { it.name.trim().removePrefix("@").trim() }
                .filter { it.isNotEmpty() }
                .distinctBy { it.lowercase() }
                .filter { sug ->
                    assignedMeals.none { it.first.equals(sug, ignoreCase = true) } &&
                            (q.isEmpty() || sug.lowercase().contains(q))
                }
        }

        if (unusedSuggestions.isNotEmpty()) {
            Text("Existing @Meals (tap to add as ${selectedRole.label}):", color = tokens.textSecondary, fontSize = 12.sp)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                unusedSuggestions.take(12).forEach { mealName ->
                    FilterChip(
                        selected = false,
                        onClick = {
                            addMeal(mealName, selectedRole)
                            draftMealName = ""
                        },
                        label = {
                            Text(
                                text = "@$mealName",
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EquipmentEditorSection(
    equipment: List<EquipmentItem>,
    onUpdate: (List<EquipmentItem>) -> Unit
) {
    val tokens = LocalThemeTokens.current
    var pendingDelete by remember { mutableStateOf<PendingSectionDelete?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("EQUIPMENT", color = tokens.accent, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            TextButton(onClick = {
                val nextId = "eq_${System.currentTimeMillis()}"
                onUpdate(equipment + EquipmentItem(id = nextId, name = ""))
            }) { Text("+ Add Gear", color = tokens.accent) }
        }

        equipment.forEachIndexed { index, item ->
            var menuExpanded by remember(item.id) { mutableStateOf(false) }

            Surface(
                color = tokens.surface,
                shape = RoundedCornerShape(12.dp),
                border = if (LocalOverlayChrome.current.hairlineBorderAlpha > 0f) BorderStroke(OverlayChrome.InnerBorderWidth, tokens.accent.copy(alpha = (LocalOverlayChrome.current.hairlineBorderAlpha * 0.68f).coerceIn(0f, 1f))) else null
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        ExposedDropdownMenuBox(
                            expanded = menuExpanded,
                            onExpandedChange = { menuExpanded = it },
                            modifier = Modifier.weight(1f)
                        ) {
                            OutlinedTextField(
                                value = item.name,
                                onValueChange = { v ->
                                    onUpdate(equipment.mapIndexed { i, e -> if (i == index) e.copy(name = v) else e })
                                },
                                label = { Text("Gear / Vessel (Pick or Type)") },
                                trailingIcon = {
                                    ExposedDropdownMenuDefaults.TrailingIcon(expanded = menuExpanded)
                                },
                                singleLine = true,
                                modifier = Modifier
                                    .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryEditable, enabled = true)
                                    .fillMaxWidth()
                            )

                            ExposedDropdownMenu(
                                expanded = menuExpanded,
                                onDismissRequest = { menuExpanded = false },
                                containerColor = tokens.surfaceElevated
                            ) {
                                standardEquipmentPresets.forEach { preset ->
                                    DropdownMenuItem(
                                        text = {
                                            Column {
                                                Text(
                                                    text = preset.name,
                                                    color = tokens.textPrimary,
                                                    fontWeight = FontWeight.SemiBold,
                                                    fontSize = 14.sp
                                                )
                                                Text(
                                                    text = "Default: ${preset.specNote}",
                                                    color = tokens.textSecondary,
                                                    fontSize = 11.sp
                                                )
                                            }
                                        },
                                        onClick = {
                                            onUpdate(
                                                equipment.mapIndexed { i, e ->
                                                    if (i == index) {
                                                        e.copy(
                                                            name = preset.name,
                                                            specNote = e.specNote.ifBlank { preset.specNote },
                                                            pairableRole = preset.pairableRole
                                                        )
                                                    } else e
                                                }
                                            )
                                            menuExpanded = false
                                        }
                                    )
                                }
                            }
                        }

                        if (equipment.size > 1) {
                            TextButton(onClick = {
                                if (item.name.isBlank() && item.specNote.isBlank()) {
                                    onUpdate(equipment.filterIndexed { i, _ -> i != index })
                                } else {
                                    val label = item.name.ifBlank { "this equipment item" }
                                    pendingDelete = PendingSectionDelete(
                                        title = "Remove Equipment?",
                                        message = "Remove \"$label\" from this recipe?",
                                        onConfirm = {
                                            onUpdate(equipment.filterIndexed { i, _ -> i != index })
                                        }
                                    )
                                }
                            }) {
                                Text("✕", color = tokens.textSecondary)
                            }
                        }
                    }

                    OutlinedTextField(
                        value = item.specNote,
                        onValueChange = { v ->
                            onUpdate(equipment.mapIndexed { i, e -> if (i == index) e.copy(specNote = v) else e })
                        },
                        label = { Text("Spec note (e.g. 350°F, 12\" Cast Iron, Medium Heat)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }

    pendingDelete?.let { action ->
        SectionDeleteConfirmDialog(
            action = action,
            onDismiss = { pendingDelete = null }
        )
    }
}

@Composable
fun IngredientEditorSection(
    ingredients: List<IngredientItem>,
    onUpdate: (List<IngredientItem>) -> Unit
) {
    val tokens = LocalThemeTokens.current
    var pendingDelete by remember { mutableStateOf<PendingSectionDelete?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("INGREDIENTS", color = tokens.accent, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            TextButton(onClick = {
                val nextId = "ing_${System.currentTimeMillis()}"
                onUpdate(ingredients + IngredientItem(id = nextId, qty = 1.0, unit = "cup", name = ""))
            }) { Text("+ Add Ingredient", color = tokens.accent) }
        }

        ingredients.forEachIndexed { index, item ->
            var qtyText by remember(item.id) {
                mutableStateOf(
                    if (item.qty == 0.0) "" else IngredientLineParser.formatQuantity(item.qty)
                )
            }

            Surface(
                color = tokens.surface,
                shape = RoundedCornerShape(12.dp),
                border = if (LocalOverlayChrome.current.hairlineBorderAlpha > 0f) BorderStroke(OverlayChrome.InnerBorderWidth, tokens.accent.copy(alpha = (LocalOverlayChrome.current.hairlineBorderAlpha * 0.68f).coerceIn(0f, 1f))) else null
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = qtyText,
                            onValueChange = { v ->
                                qtyText = v
                                val parsed = IngredientLineParser.parseQuantity(v)
                                if (parsed != null) {
                                    onUpdate(ingredients.mapIndexed { i, ing -> if (i == index) ing.copy(qty = parsed) else ing })
                                } else if (v.isBlank()) {
                                    onUpdate(ingredients.mapIndexed { i, ing -> if (i == index) ing.copy(qty = 0.0) else ing })
                                }
                            },
                            label = { Text("Qty") },
                            placeholder = { Text("1/2") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                            singleLine = true,
                            modifier = Modifier.width(80.dp)
                        )
                        OutlinedTextField(
                            value = item.unit,
                            onValueChange = { v ->
                                onUpdate(ingredients.mapIndexed { i, ing -> if (i == index) ing.copy(unit = v) else ing })
                            },
                            label = { Text("Unit") },
                            singleLine = true,
                            modifier = Modifier.width(84.dp)
                        )
                        OutlinedTextField(
                            value = item.name,
                            onValueChange = { v ->
                                onUpdate(ingredients.mapIndexed { i, ing -> if (i == index) ing.copy(name = v) else ing })
                            },
                            label = { Text("Ingredient") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        if (ingredients.size > 1) {
                            TextButton(onClick = {
                                if (item.name.isBlank()) {
                                    onUpdate(ingredients.filterIndexed { i, _ -> i != index })
                                } else {
                                    pendingDelete = PendingSectionDelete(
                                        title = "Remove Ingredient?",
                                        message = "Remove \"${item.name}\" from this recipe?",
                                        onConfirm = {
                                            onUpdate(ingredients.filterIndexed { i, _ -> i != index })
                                        }
                                    )
                                }
                            }) {
                                Text("✕", color = tokens.textSecondary)
                            }
                        }
                    }
                }
            }
        }
    }

    pendingDelete?.let { action ->
        SectionDeleteConfirmDialog(
            action = action,
            onDismiss = { pendingDelete = null }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StepEditorSection(
    steps: List<ProcedureStep>,
    availableIngredients: List<IngredientItem>,
    onUpdate: (List<ProcedureStep>) -> Unit
) {
    val tokens = LocalThemeTokens.current
    val namedIngredients = availableIngredients.filter { it.name.isNotBlank() }
    var activeStepIndex by remember { mutableIntStateOf(0) }
    var pendingDelete by remember { mutableStateOf<PendingSectionDelete?>(null) }

    LaunchedEffect(steps.size) {
        if (activeStepIndex >= steps.size) {
            activeStepIndex = (steps.size - 1).coerceAtLeast(0)
        }
    }

    fun moveStep(fromIndex: Int, toIndex: Int) {
        if (fromIndex == toIndex || fromIndex !in steps.indices || toIndex !in steps.indices) return
        val mutable = steps.toMutableList()
        val moved = mutable.removeAt(fromIndex)
        mutable.add(toIndex, moved)
        val renumbered = mutable.mapIndexed { idx, s -> s.copy(stepNumber = idx + 1) }
        onUpdate(renumbered)
        activeStepIndex = when (activeStepIndex) {
            fromIndex -> toIndex
            in minOf(fromIndex, toIndex)..maxOf(fromIndex, toIndex) -> {
                if (fromIndex < toIndex) activeStepIndex - 1 else activeStepIndex + 1
            }
            else -> activeStepIndex
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("PROCEDURE STEPS (${steps.size})", color = tokens.accent, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            TextButton(onClick = {
                val num = steps.size + 1
                onUpdate(steps + ProcedureStep(stepNumber = num, title = "", summary = "", instruction = ""))
                activeStepIndex = steps.size
            }) { Text("+ Add Step", color = tokens.accent) }
        }

        steps.forEachIndexed { index, step ->
            val timerMins = (step.timer?.durationSeconds ?: 0) / 60
            val isExpanded = index == activeStepIndex
            val canMoveUp = index > 0
            val canMoveDown = index < steps.lastIndex

            if (isExpanded) {
                Surface(
                    color = tokens.surfaceElevated,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.5.dp, tokens.accent)
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "EDITING STEP ${index + 1}",
                                color = tokens.accent,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (steps.size > 1) {
                                    IconButton(
                                        onClick = { moveStep(index, index - 1) },
                                        enabled = canMoveUp,
                                        modifier = Modifier.size(30.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.ArrowUpward,
                                            contentDescription = "Move step up",
                                            tint = if (canMoveUp) tokens.accent else tokens.textSecondary.copy(alpha = 0.35f),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = { moveStep(index, index + 1) },
                                        enabled = canMoveDown,
                                        modifier = Modifier.size(30.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.ArrowDownward,
                                            contentDescription = "Move step down",
                                            tint = if (canMoveDown) tokens.accent else tokens.textSecondary.copy(alpha = 0.35f),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    TextButton(onClick = {
                                        if (step.title.isBlank() && step.instruction.isBlank()) {
                                            val trimmed = steps.filterIndexed { i, _ -> i != index }
                                                .mapIndexed { idx, s -> s.copy(stepNumber = idx + 1) }
                                            onUpdate(trimmed)
                                            activeStepIndex = (index - 1).coerceAtLeast(0)
                                        } else {
                                            val stepLabel = step.title.ifBlank { "Step ${index + 1}" }
                                            pendingDelete = PendingSectionDelete(
                                                title = "Remove Step?",
                                                message = "Remove \"$stepLabel\" from this recipe?",
                                                onConfirm = {
                                                    val trimmed = steps.filterIndexed { i, _ -> i != index }
                                                        .mapIndexed { idx, s -> s.copy(stepNumber = idx + 1) }
                                                    onUpdate(trimmed)
                                                    activeStepIndex = (index - 1).coerceAtLeast(0)
                                                }
                                            )
                                        }
                                    }) { Text("Remove", color = tokens.textSecondary, fontSize = 12.sp) }
                                }
                            }
                        }

                        OutlinedTextField(
                            value = step.title,
                            onValueChange = { v ->
                                onUpdate(steps.mapIndexed { i, s -> if (i == index) s.copy(title = v) else s })
                            },
                            label = { Text("Step Headline (e.g. Sear Beef)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        OutlinedTextField(
                            value = step.instruction,
                            onValueChange = { v ->
                                val autoSummary = v.take(55).let { if (v.length > 55) "$it..." else it }
                                onUpdate(steps.mapIndexed { i, s -> if (i == index) s.copy(instruction = v, summary = autoSummary) else s })
                            },
                            label = { Text("Detailed Instruction") },
                            minLines = 2,
                            modifier = Modifier.fillMaxWidth()
                        )

                        if (namedIngredients.isNotEmpty()) {
                            Text(
                                text = "Step Ingredients (tap to link):",
                                color = tokens.textSecondary,
                                fontSize = 12.sp
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                namedIngredients.forEach { ing ->
                                    val linked = ing.id in step.ingredientIds
                                    FilterChip(
                                        selected = linked,
                                        onClick = {
                                            val updatedIds = if (linked) {
                                                step.ingredientIds - ing.id
                                            } else {
                                                step.ingredientIds + ing.id
                                            }
                                            onUpdate(steps.mapIndexed { i, s -> if (i == index) s.copy(ingredientIds = updatedIds) else s })
                                        },
                                        label = { Text(ing.name, fontSize = 12.sp) }
                                    )
                                }
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = if (step.prepMinutes == 0) "" else step.prepMinutes.toString(),
                                onValueChange = { v ->
                                    val mins = v.filter(Char::isDigit).toIntOrNull() ?: 0
                                    onUpdate(steps.mapIndexed { i, s -> if (i == index) s.copy(prepMinutes = mins) else s })
                                },
                                label = { Text("Prep (m)", fontSize = 12.sp) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = if (step.cookMinutes == 0) "" else step.cookMinutes.toString(),
                                onValueChange = { v ->
                                    val mins = v.filter(Char::isDigit).toIntOrNull() ?: 0
                                    onUpdate(steps.mapIndexed { i, s -> if (i == index) s.copy(cookMinutes = mins) else s })
                                },
                                label = { Text("Cook (m)", fontSize = 12.sp) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = if (timerMins == 0) "" else timerMins.toString(),
                                onValueChange = { v ->
                                    val mins = v.filter(Char::isDigit).toIntOrNull() ?: 0
                                    val updatedTimer = if (mins > 0) {
                                        StepTimer("t_${index + 1}", step.title.ifBlank { "Step ${index + 1}" }, mins * 60, "Timer")
                                    } else null
                                    onUpdate(steps.mapIndexed { i, s -> if (i == index) s.copy(timer = updatedTimer) else s })
                                },
                                label = { Text("Timer (m)", fontSize = 12.sp) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            } else {
                val headline = step.title.ifBlank {
                    step.instruction.ifBlank { "Tap to edit step..." }
                }
                val metaParts = buildList {
                    if (step.ingredientIds.isNotEmpty()) add("${step.ingredientIds.size} ing")
                    if (step.prepMinutes > 0) add("${step.prepMinutes}m prep")
                    if (step.cookMinutes > 0) add("${step.cookMinutes}m cook")
                    if (timerMins > 0) add("${timerMins}m timer")
                }.joinToString(" • ")

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { activeStepIndex = index },
                    color = tokens.surface,
                    shape = RoundedCornerShape(12.dp),
                    border = if (LocalOverlayChrome.current.hairlineBorderAlpha > 0f) BorderStroke(OverlayChrome.InnerBorderWidth, tokens.accent.copy(alpha = (LocalOverlayChrome.current.hairlineBorderAlpha * 0.68f).coerceIn(0f, 1f))) else null
                ) {
                    Row(
                        modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Step ${index + 1}: $headline",
                                color = tokens.textPrimary,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (metaParts.isNotEmpty()) {
                                Text(text = metaParts, color = tokens.textSecondary, fontSize = 12.sp)
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (steps.size > 1) {
                                IconButton(
                                    onClick = { moveStep(index, index - 1) },
                                    enabled = canMoveUp,
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ArrowUpward,
                                        contentDescription = "Move step up",
                                        tint = if (canMoveUp) tokens.accent else tokens.textSecondary.copy(alpha = 0.35f),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { moveStep(index, index + 1) },
                                    enabled = canMoveDown,
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ArrowDownward,
                                        contentDescription = "Move step down",
                                        tint = if (canMoveDown) tokens.accent else tokens.textSecondary.copy(alpha = 0.35f),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            Text(
                                text = "Edit ▼",
                                color = tokens.accent,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(start = 4.dp, end = 6.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    pendingDelete?.let { action ->
        SectionDeleteConfirmDialog(
            action = action,
            onDismiss = { pendingDelete = null }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NotesEditorSection(
    notes: List<RecipeNote>,
    stepCount: Int,
    onUpdate: (List<RecipeNote>) -> Unit
) {
    val tokens = LocalThemeTokens.current
    val focusManager = LocalFocusManager.current
    var pendingDelete by remember { mutableStateOf<PendingSectionDelete?>(null) }

    Surface(
        color = tokens.surfaceElevated,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, tokens.accent.copy(alpha = 0.5f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (notes.isEmpty()) "NOTES" else "NOTES (${notes.size})",
                    color = tokens.accent,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    letterSpacing = 0.6.sp
                )
                TextButton(
                    onClick = {
                        val newNote = RecipeNote(
                            id = "note_${System.currentTimeMillis()}",
                            type = "tip",
                            date = LocalDate.now().toString(),
                            text = "",
                            stepRef = null,
                            isPrivate = false
                        )
                        onUpdate(notes + newNote)
                    },
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                    modifier = Modifier.height(26.dp)
                ) {
                    Text("+ Add Note", color = tokens.accent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
            }

            notes.forEachIndexed { index, note ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    OutlinedTextField(
                        value = note.text,
                        onValueChange = { v ->
                            onUpdate(notes.mapIndexed { i, n -> if (i == index) n.copy(text = v) else n })
                        },
                        label = {
                            Text(
                                text = "${note.type.replace('_', ' ').replaceFirstChar { it.uppercase() }} • ${note.date.ifBlank { "undated" }}",
                                fontSize = 11.sp
                            )
                        },
                        minLines = 2,
                        maxLines = 4,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            TextButton(
                                onClick = {
                                    val nextType = when (note.type) {
                                        "tip" -> "amendment"
                                        "amendment" -> "cook_log"
                                        else -> "tip"
                                    }
                                    onUpdate(notes.mapIndexed { i, n -> if (i == index) n.copy(type = nextType) else n })
                                },
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                                modifier = Modifier.height(26.dp)
                            ) {
                                Icon(Icons.Rounded.Loop, contentDescription = "Cycle note type", tint = tokens.textSecondary, modifier = Modifier.size(13.dp))
                                Spacer(Modifier.width(3.dp))
                                Text(note.type.replace('_', ' '), color = tokens.textSecondary, fontSize = 11.sp)
                            }
                            if (stepCount > 0) {
                                TextButton(
                                    onClick = {
                                        val nextStep = when {
                                            note.stepRef == null -> 1
                                            note.stepRef < stepCount -> note.stepRef + 1
                                            else -> null
                                        }
                                        onUpdate(notes.mapIndexed { i, n -> if (i == index) n.copy(stepRef = nextStep) else n })
                                    },
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                                    modifier = Modifier.height(26.dp)
                                ) {
                                    Text(
                                        text = note.stepRef?.let { "Step $it" } ?: "General",
                                        color = if (note.stepRef != null) tokens.accent else tokens.textSecondary,
                                        fontSize = 11.sp
                                    )
                                }
                            }
                            IconButton(
                                onClick = {
                                    onUpdate(notes.mapIndexed { i, n -> if (i == index) n.copy(isPrivate = !n.isPrivate) else n })
                                },
                                modifier = Modifier.size(26.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Lock,
                                    contentDescription = "Toggle private note",
                                    tint = if (note.isPrivate) tokens.accent else tokens.textSecondary.copy(alpha = 0.45f),
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TextButton(
                                onClick = {
                                    if (note.text.isBlank()) {
                                        onUpdate(notes.filterIndexed { i, _ -> i != index })
                                    } else {
                                        pendingDelete = PendingSectionDelete(
                                            title = "Remove Note?",
                                            message = "Remove this note?",
                                            onConfirm = { onUpdate(notes.filterIndexed { i, _ -> i != index }) }
                                        )
                                    }
                                },
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                                modifier = Modifier.height(26.dp)
                            ) { Text("Remove", color = tokens.textSecondary, fontSize = 11.sp) }
                            TextButton(
                                onClick = { focusManager.clearFocus() },
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                                modifier = Modifier.height(26.dp)
                            ) { Text("Done", color = tokens.accent, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                        }
                    }
                    if (index < notes.lastIndex) {
                        HorizontalDivider(color = tokens.border.copy(alpha = 0.5f))
                    }
                }
            }
        }
    }

    pendingDelete?.let { action ->
        SectionDeleteConfirmDialog(
            action = action,
            onDismiss = { pendingDelete = null }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TagEditorSection(
    tags: List<String>,
    suggestedTags: List<String>,
    onUpdate: (List<String>) -> Unit
) {
    val tokens = LocalThemeTokens.current
    var draftTag by remember { mutableStateOf("") }

    fun addNormalizedTag(raw: String) {
        val clean = raw.trim().removePrefix("#").lowercase()
        if (clean.isNotEmpty() && tags.none { it.equals(clean, ignoreCase = true) }) {
            onUpdate(tags + clean)
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("TAGS (#CLOUD)", color = tokens.accent, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            if (tags.isNotEmpty()) {
                TextButton(
                    onClick = { onUpdate(emptyList()) },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                    modifier = Modifier.height(28.dp)
                ) {
                    Text(
                        text = "Clear all",
                        color = tokens.textSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        if (tags.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                tags.forEach { tag ->
                    FilterChip(
                        selected = true,
                        onClick = { onUpdate(tags.filterNot { it == tag }) },
                        label = { Text("#$tag ✕", fontSize = 12.sp) }
                    )
                }
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = draftTag,
                onValueChange = { draftTag = it },
                label = { Text("Add #tag (e.g. spicy, quick)") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedButton(
                enabled = draftTag.trim().removePrefix("#").isNotEmpty(),
                onClick = {
                    addNormalizedTag(draftTag)
                    draftTag = ""
                }
            ) {
                Text("+ Tag", color = tokens.accent)
            }
        }

        val unusedSuggestions = suggestedTags.filter { sug ->
            tags.none { it.equals(sug, ignoreCase = true) }
        }
        if (unusedSuggestions.isNotEmpty()) {
            Text("Existing library tags (tap to add):", color = tokens.textSecondary, fontSize = 12.sp)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                unusedSuggestions.take(12).forEach { sug ->
                    FilterChip(
                        selected = false,
                        onClick = { addNormalizedTag(sug) },
                        label = { Text("#$sug", fontSize = 12.sp) }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RelatedRecipesEditorSection(
    currentRecipeId: String?,
    relatedRecipeIds: List<String>,
    availableRecipes: List<Recipe>,
    onUpdate: (List<String>) -> Unit
) {
    val tokens = LocalThemeTokens.current
    var searchQuery by remember { mutableStateOf("") }

    val candidates = remember(availableRecipes, currentRecipeId) {
        availableRecipes.filter { it.id != currentRecipeId }
    }
    if (candidates.isEmpty()) return

    val linkedRecipes = remember(candidates, relatedRecipeIds) {
        relatedRecipeIds.mapNotNull { id -> candidates.firstOrNull { it.id == id } }
    }

    val filteredSuggestions = remember(candidates, relatedRecipeIds, searchQuery) {
        val q = searchQuery.trim().removePrefix("#").lowercase()
        candidates.filter { rec ->
            rec.id !in relatedRecipeIds && (
                    q.isEmpty() ||
                            rec.title.lowercase().contains(q) ||
                            rec.effectiveCategories.any { it.lowercase().contains(q) } ||
                            rec.tags.any { it.lowercase().contains(q) }
                    )
        }.take(8)
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("RELATED RECIPES", color = tokens.accent, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            if (relatedRecipeIds.isNotEmpty()) {
                TextButton(
                    onClick = { onUpdate(emptyList()) },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                    modifier = Modifier.height(28.dp)
                ) {
                    Text(
                        text = "Clear all",
                        color = tokens.textSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        if (linkedRecipes.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                linkedRecipes.forEach { rec ->
                    FilterChip(
                        selected = true,
                        onClick = { onUpdate(relatedRecipeIds - rec.id) },
                        label = { Text("${rec.title} ✕", fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    )
                }
            }
        }

        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            label = { Text("Search recipes to link (e.g. marinara, garlic bread)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        if (filteredSuggestions.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                filteredSuggestions.forEach { rec ->
                    FilterChip(
                        selected = false,
                        onClick = {
                            onUpdate(relatedRecipeIds + rec.id)
                            searchQuery = ""
                        },
                        label = { Text(rec.title, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    )
                }
            }
        }
    }
}