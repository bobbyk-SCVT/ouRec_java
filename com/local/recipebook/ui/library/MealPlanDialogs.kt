/*
 * FILE MAP
 * - MealPlanSurpriseTab: weighted random meal roulette tab
 * - Supporting dialogs: Add Side/Extra, Promote Meal, Running List Editor, Clear Week,
 *   Day Grocery Modal, Grocery QR Modal, Add-to-Day Picker, Delete Confirm
 */
package com.local.recipebook.ui.library

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.LocalOverscrollFactory
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.local.recipebook.core.branding.BrandSkin
import com.local.recipebook.core.theme.LocalThemeTokens
import com.local.recipebook.ui.shared.LocalOverlayChrome
import com.local.recipebook.ui.shared.OverlayChrome
import com.local.recipebook.data.schema.Meal
import com.local.recipebook.data.schema.MealCourseRole
import com.local.recipebook.data.schema.MealSlot
import com.local.recipebook.data.schema.Recipe
import com.local.recipebook.data.storage.OngoingGroceryItem
import com.local.recipebook.domain.export.RecipeExporter
import com.local.recipebook.domain.export.RecipeQrCodec
import com.local.recipebook.domain.grocery.GroceryAisleClassifier
import com.local.recipebook.domain.nutrition.MealNutritionAggregator
import com.local.recipebook.ui.shared.NutritionCompactRow
import com.local.recipebook.ui.shared.NutritionSnapshot
import java.text.DecimalFormat
import java.time.LocalDate

@Composable
internal fun MealPlanSurpriseTab(
    recipes: List<Recipe>,
    visibleDates: List<LocalDate>,
    mealPlan: Map<String, List<String>>,
    nutritionEnabled: Boolean,
    ratingsEnabled: Boolean,
    timeFilter: MealPlanTimeFilter,
    collectionFilter: String,
    favoritesOnly: Boolean,
    pantryKeyword: String,
    suggestedRecipe: Recipe?,
    suggestionNote: String?,
    onTimeFilterChange: (MealPlanTimeFilter) -> Unit,
    onCollectionFilterChange: (String) -> Unit,
    onFavoritesOnlyChange: (Boolean) -> Unit,
    onPantryKeywordChange: (String) -> Unit,
    onSpin: () -> Unit,
    onInspectNutrition: (NutritionSnapshot) -> Unit,
    onSelectRecipe: (Recipe) -> Unit,
    onUpdateMeal: (Meal) -> Unit,
    onUpdateMealPlan: (Map<String, List<String>>) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalThemeTokens.current
    val bookOptions = remember(recipes) {
        listOf("All") + recipes.flatMap { it.effectiveCategories }.distinct().sorted()
    }

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 28.dp)
    ) {
        item {
            Text(
                text = "Leave all filters blank for a pure random pick, or narrow by time, favorites, collection, or an ingredient on hand.",
                color = tokens.textSecondary,
                fontSize = 12.sp
            )
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(MealPlanTimeFilter.entries) { tf ->
                    FilterChip(
                        selected = timeFilter == tf,
                        onClick = { onTimeFilterChange(tf) },
                        label = { Text(tf.label, fontSize = 12.sp) }
                    )
                }
                if (ratingsEnabled) {
                    item {
                        FilterChip(
                            selected = favoritesOnly,
                            onClick = { onFavoritesOnlyChange(!favoritesOnly) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Favorite,
                                    contentDescription = "Favorites",
                                    modifier = Modifier.size(14.dp)
                                )
                            },
                            label = { Text("Favorites Only", fontSize = 12.sp) }
                        )
                    }
                }
            }
        }

        if (bookOptions.size > 2) {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(bookOptions) { book ->
                        FilterChip(
                            selected = collectionFilter == book,
                            onClick = { onCollectionFilterChange(book) },
                            label = { Text(book, fontSize = 11.sp) }
                        )
                    }
                }
            }
        }

        item {
            OutlinedTextField(
                value = pantryKeyword,
                onValueChange = onPantryKeywordChange,
                placeholder = { Text("Optional ingredient or #tag (e.g. chicken, pasta)...", fontSize = 12.sp) },
                singleLine = true,
                trailingIcon = {
                    if (pantryKeyword.isNotEmpty()) {
                        IconButton(onClick = { onPantryKeywordChange("") }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear", tint = tokens.textSecondary)
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp)
            )
        }

        item {
            Button(
                onClick = onSpin,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = tokens.accent)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Shuffle,
                    contentDescription = "Spin",
                    tint = tokens.background,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (suggestedRecipe == null) "Surprise Me" else "Spin Again",
                    color = tokens.background,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        if (suggestionNote != null) {
            item {
                Text(
                    text = suggestionNote,
                    color = tokens.textSecondary,
                    fontSize = 11.sp
                )
            }
        }

        if (suggestedRecipe != null) {
            item {
                val pickSnapshot = remember(suggestedRecipe) { buildMealPlanRecipeSnapshot(suggestedRecipe) }
                Surface(
                    color = tokens.surfaceElevated,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.5.dp, tokens.accent)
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
                            Text(
                                text = suggestedRecipe.effectiveCategories.first().uppercase(),
                                color = tokens.accent,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                            if (ratingsEnabled && (suggestedRecipe.isFavorite || suggestedRecipe.rating > 0)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    if (suggestedRecipe.isFavorite) {
                                        Icon(
                                            imageVector = Icons.Rounded.Favorite,
                                            contentDescription = "Favorite",
                                            tint = tokens.accent,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                    if (suggestedRecipe.rating > 0) {
                                        Icon(
                                            imageVector = Icons.Rounded.Star,
                                            contentDescription = "Rating",
                                            tint = tokens.timerActive,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = "${suggestedRecipe.rating}/5",
                                            color = tokens.timerActive,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }

                        Text(
                            text = suggestedRecipe.title,
                            color = tokens.textPrimary,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${suggestedRecipe.effectivePrepMinutes + suggestedRecipe.effectiveCookMinutes} min • ${suggestedRecipe.baseServings} servings • ${suggestedRecipe.ingredients.size} ingredients",
                            color = tokens.textSecondary,
                            fontSize = 12.sp
                        )
                        if (nutritionEnabled && pickSnapshot != null && pickSnapshot.hasData) {
                            NutritionCompactRow(
                                snapshot = pickSnapshot,
                                barWidth = 84.dp,
                                showBadge = true,
                                onClick = { onInspectNutrition(pickSnapshot) }
                            )
                        }

                        Button(
                            onClick = { onSelectRecipe(suggestedRecipe) },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = tokens.accent)
                        ) {
                            Text("Cook Now", color = tokens.background, fontWeight = FontWeight.Bold)
                        }

                        HorizontalDivider(color = tokens.border)

                        Text(
                            text = "ADD TO THIS WEEK'S PLAN:",
                            color = tokens.textSecondary,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(visibleDates, key = { it.toString() }) { date ->
                                val dateKey = date.format(MP_ISO_DATE_FMT)
                                val chipLabel = date.format(MP_CHIP_DAY_FMT)
                                val alreadyOnDay = suggestedRecipe.id in mealPlan[dateKey].orEmpty()
                                FilterChip(
                                    selected = alreadyOnDay,
                                    onClick = {
                                        val newMeal = Meal(
                                            id = "adhoc_${System.currentTimeMillis()}",
                                            name = suggestedRecipe.title,
                                            slots = listOf(MealSlot(recipeId = suggestedRecipe.id, role = MealCourseRole.MAIN)),
                                            isSavedToLibrary = false
                                        )
                                        onUpdateMeal(newMeal)
                                        val current = mealPlan[dateKey].orEmpty()
                                        onUpdateMealPlan(mealPlan + (dateKey to (current + newMeal.id)))
                                    },
                                    label = {
                                        Text(
                                            text = if (alreadyOnDay) "$chipLabel ✓" else "+ $chipLabel",
                                            fontSize = 11.sp
                                        )
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun MealPlanDeleteConfirmDialog(
    action: PendingDeleteAction,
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
internal fun MealPlanAddSideDialog(
    targetMeal: Meal,
    recipes: List<Recipe>,
    onUpdateMeal: (Meal) -> Unit,
    onDismiss: () -> Unit
) {
    val tokens = LocalThemeTokens.current
    var mode by remember(targetMeal) { mutableIntStateOf(0) }
    var inlineTitle by remember(targetMeal) { mutableStateOf("") }
    var recipeQuery by remember(targetMeal) { mutableStateOf("") }
    val filteredSideRecipes = remember(recipes, recipeQuery) {
        val q = recipeQuery.trim().lowercase()
        if (q.isEmpty()) recipes else recipes.filter { it.title.lowercase().contains(q) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = tokens.surface,
        title = {
            Text(
                text = "Add Side / Extra",
                color = tokens.textPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = mode == 0,
                        onClick = { mode = 0 },
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2)
                    ) { Text("Quick Note", fontSize = 11.sp) }
                    SegmentedButton(
                        selected = mode == 1,
                        onClick = { mode = 1 },
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2)
                    ) { Text("Recipe", fontSize = 11.sp) }
                }

                if (mode == 0) {
                    OutlinedTextField(
                        value = inlineTitle,
                        onValueChange = { inlineTitle = it },
                        label = { Text("Extra / Side") },
                        placeholder = { Text("e.g. Bagged Caesar salad, garlic bread", fontSize = 12.sp) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp)
                    )
                } else {
                    OutlinedTextField(
                        value = recipeQuery,
                        onValueChange = { recipeQuery = it },
                        placeholder = { Text("Search recipes...", fontSize = 12.sp) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp)
                    )
                    CompositionLocalProvider(LocalOverscrollFactory provides null) {
                        LazyColumn(
                            modifier = Modifier.heightIn(max = 200.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(filteredSideRecipes, key = { "side_${it.id}" }) { rec ->
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            val nextSlots = targetMeal.slots + MealSlot(
                                                recipeId = rec.id,
                                                role = MealCourseRole.SIDE
                                            )
                                            onUpdateMeal(targetMeal.copy(slots = nextSlots))
                                            onDismiss()
                                        },
                                    color = tokens.surfaceElevated,
                                    shape = RoundedCornerShape(8.dp),
                                    border = if (LocalOverlayChrome.current.hairlineBorderAlpha > 0f) BorderStroke(OverlayChrome.InnerBorderWidth, tokens.accent.copy(alpha = (LocalOverlayChrome.current.hairlineBorderAlpha * 0.68f).coerceIn(0f, 1f))) else null
                                ) {
                                    Text(
                                        text = rec.title,
                                        color = tokens.textPrimary,
                                        fontSize = 13.sp,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (mode == 0) {
                Button(
                    enabled = inlineTitle.isNotBlank(),
                    onClick = {
                        val nextSlots = targetMeal.slots + MealSlot(
                            role = MealCourseRole.SIDE,
                            inlineTitle = inlineTitle.trim()
                        )
                        onUpdateMeal(targetMeal.copy(slots = nextSlots))
                        onDismiss()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = tokens.accent)
                ) {
                    Text("Add", color = tokens.background, fontWeight = FontWeight.Bold)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = tokens.textSecondary)
            }
        }
    )
}

@Composable
internal fun MealPlanPromoteDialog(
    mealToSave: Meal,
    recipesById: Map<String, Recipe>,
    onPromote: (String, String) -> Unit,
    onDismiss: () -> Unit
) {
    val tokens = LocalThemeTokens.current
    var newName by remember(mealToSave) { mutableStateOf(mealToSave.name) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = tokens.surface,
        title = {
            Text(
                text = "Save to Meals Library",
                color = tokens.textPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    label = { Text("Meal Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp)
                )
                Text(
                    text = "Courses included:",
                    color = tokens.textSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
                mealToSave.slots.forEach { slot ->
                    val label = if (slot.isInlineCourse) {
                        slot.inlineTitle
                    } else {
                        recipesById[slot.recipeId]?.title ?: "Removed recipe"
                    }
                    Text(
                        text = "• ${slot.role.label}: $label",
                        color = tokens.textPrimary,
                        fontSize = 12.sp
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = newName.isNotBlank(),
                onClick = {
                    onPromote(mealToSave.id, newName.trim())
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(containerColor = tokens.accent)
            ) {
                Text("Save", color = tokens.background, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = tokens.textSecondary)
            }
        }
    )
}

@Composable
internal fun MealPlanRunningListEditorDialog(
    existing: OngoingGroceryItem?,
    ongoingGroceryItems: List<OngoingGroceryItem>,
    checkedGroceries: Set<String>,
    onUpdateOngoingGroceryItems: (List<OngoingGroceryItem>) -> Unit,
    onUpdateCheckedGroceries: (Set<String>) -> Unit,
    onRequestDelete: (PendingDeleteAction) -> Unit,
    onDismiss: () -> Unit
) {
    val tokens = LocalThemeTokens.current
    var itemName by remember(existing) { mutableStateOf(existing?.name ?: "") }
    var selectedAisle by remember(existing) { mutableStateOf(existing?.category ?: "Pantry & Spices") }
    var aisleManuallyChosen by remember(existing) { mutableStateOf(existing != null) }
    var aisleDropdownExpanded by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = tokens.surface,
        title = {
            Text(
                text = if (existing == null) "Add Running List Item" else "Edit Running List Item",
                color = tokens.textPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = itemName,
                    onValueChange = { typed ->
                        itemName = typed
                        if (!aisleManuallyChosen && typed.isNotBlank()) {
                            selectedAisle = GroceryAisleClassifier
                                .classify(typed.trim(), explicitCategory = "")
                                .displayName
                        }
                    },
                    label = { Text("Item Name") },
                    placeholder = { Text("e.g. Paper towels, 2 lbs apples", fontSize = 12.sp) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp)
                )

                Box(modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = selectedAisle,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Aisle / Location") },
                        trailingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.ArrowDropDown,
                                contentDescription = "Choose aisle"
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { aisleDropdownExpanded = true },
                        enabled = false,
                        colors = OutlinedTextFieldDefaults.colors(
                            disabledTextColor = tokens.textPrimary,
                            disabledBorderColor = tokens.border,
                            disabledLabelColor = tokens.textSecondary,
                            disabledTrailingIconColor = tokens.textSecondary
                        ),
                        shape = RoundedCornerShape(10.dp)
                    )
                    DropdownMenu(
                        expanded = aisleDropdownExpanded,
                        onDismissRequest = { aisleDropdownExpanded = false }
                    ) {
                        MP_GROCERY_AISLE_OPTIONS.forEach { aisle ->
                            DropdownMenuItem(
                                text = { Text(aisle) },
                                onClick = {
                                    selectedAisle = aisle
                                    aisleManuallyChosen = true
                                    aisleDropdownExpanded = false
                                }
                            )
                        }
                    }
                }
                if (!aisleManuallyChosen) {
                    Text(
                        text = "Auto-detected from name • tap to override",
                        color = tokens.textSecondary,
                        fontSize = 11.sp
                    )
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (existing != null) {
                    TextButton(
                        onClick = {
                            onRequestDelete(
                                PendingDeleteAction(
                                    title = "Delete Item?",
                                    message = "Remove \"${existing.name}\" from your Running List?",
                                    confirmLabel = "Delete",
                                    onConfirm = {
                                        val key = ongoingGroceryKey(existing)
                                        onUpdateOngoingGroceryItems(ongoingGroceryItems.filterNot { it.id == existing.id })
                                        if (key in checkedGroceries) {
                                            onUpdateCheckedGroceries(checkedGroceries - key)
                                        }
                                        onDismiss()
                                    }
                                )
                            )
                        }
                    ) {
                        Text("Delete", color = MaterialTheme.colorScheme.error)
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text("Cancel", color = tokens.textSecondary)
                }
                Button(
                    enabled = itemName.isNotBlank(),
                    onClick = {
                        val trimmed = itemName.trim()
                        val updatedList = if (existing == null) {
                            ongoingGroceryItems + OngoingGroceryItem(
                                id = "og_${System.currentTimeMillis()}",
                                name = trimmed,
                                category = selectedAisle
                            )
                        } else {
                            ongoingGroceryItems.map { item ->
                                if (item.id == existing.id) {
                                    item.copy(name = trimmed, category = selectedAisle)
                                } else item
                            }
                        }
                        onUpdateOngoingGroceryItems(updatedList)
                        onDismiss()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = tokens.accent)
                ) {
                    Text(
                        text = if (existing == null) "Add" else "Save",
                        color = tokens.background,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    )
}

@Composable
internal fun MealPlanClearWeekDialog(
    rangeLabel: String,
    visibleDateKeys: List<String>,
    mealPlan: Map<String, List<String>>,
    mealReadyTimes: Map<String, String>,
    onUpdateMealPlan: (Map<String, List<String>>) -> Unit,
    onUpdateMealReadyTimes: (Map<String, String>) -> Unit,
    onDismiss: () -> Unit
) {
    val tokens = LocalThemeTokens.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = tokens.surface,
        title = {
            Text(
                text = "Clear $rangeLabel?",
                color = tokens.textPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp
            )
        },
        text = {
            Text(
                text = "This will remove all scheduled meals and recipes for $rangeLabel. Other weeks will stay intact.",
                color = tokens.textSecondary,
                fontSize = 13.sp
            )
        },
        confirmButton = {
            Button(
                onClick = {
                    val updated = mealPlan.filterKeys { it !in visibleDateKeys }
                    val updatedTimes = mealReadyTimes.filterKeys { key ->
                        visibleDateKeys.none { dateKey -> key.startsWith("${dateKey}_") }
                    }
                    onUpdateMealReadyTimes(updatedTimes)
                    onUpdateMealPlan(updated)
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(containerColor = tokens.accent)
            ) {
                Text("Clear Week", color = tokens.background, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = tokens.textSecondary)
            }
        }
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun MealPlanDayGroceryDialog(
    dateKey: String,
    flattenedMealPlan: Map<String, List<String>>,
    recipes: List<Recipe>,
    checkedGroceries: Set<String>,
    brand: BrandSkin,
    qtyFormat: DecimalFormat,
    onUpdateCheckedGroceries: (Set<String>) -> Unit,
    onQrGenerated: (Bitmap) -> Unit,
    onDismiss: () -> Unit
) {
    val tokens = LocalThemeTokens.current
    val dayPlan = remember(flattenedMealPlan, dateKey) {
        val ids = flattenedMealPlan[dateKey].orEmpty()
        if (ids.isEmpty()) emptyMap() else mapOf(dateKey to ids)
    }
    val dayGrouped = remember(dayPlan, recipes) {
        buildGroupedMealPlanGroceries(
            forPlan = dayPlan,
            recipes = recipes,
            ongoingGroceryItems = emptyList(),
            includeOngoing = false
        )
    }
    val dayLabel = formatMealPlanDateLabel(dateKey)
    val dayChipLabel = formatMealPlanDateLabel(dateKey, isShortChip = true)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = tokens.surface,
        title = {
            Text(
                text = "Groceries • $dayLabel",
                color = tokens.textPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp
            )
        },
        text = {
            if (dayGrouped.isEmpty()) {
                Text("No ingredients for this day.", color = tokens.textSecondary, fontSize = 13.sp)
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    MealPlanGroceryActionRow(
                        itemsMap = dayGrouped,
                        checkedGroceries = checkedGroceries,
                        brand = brand,
                        scopeLabel = dayChipLabel,
                        onQrGenerated = onQrGenerated
                    )
                    CompositionLocalProvider(LocalOverscrollFactory provides null) {
                        LazyColumn(
                            modifier = Modifier.heightIn(max = 320.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            dayGrouped.forEach { (category, itemsInCategory) ->
                                item(key = "day_cat_$category") {
                                    Text(
                                        text = category.uppercase(),
                                        color = tokens.accent,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(top = 4.dp)
                                    )
                                }
                                items(itemsInCategory, key = { "day_${it.key}" }) { item ->
                                    val isChecked = item.key in checkedGroceries
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                onUpdateCheckedGroceries(
                                                    if (isChecked) checkedGroceries - item.key else checkedGroceries + item.key
                                                )
                                            }
                                            .padding(vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Checkbox(
                                            checked = isChecked,
                                            onCheckedChange = {
                                                onUpdateCheckedGroceries(
                                                    if (isChecked) checkedGroceries - item.key else checkedGroceries + item.key
                                                )
                                            },
                                            modifier = Modifier.size(24.dp)
                                        )
                                        Text(
                                            text = item.formatLine(qtyFormat),
                                            color = if (isChecked) tokens.textSecondary else tokens.textPrimary,
                                            fontSize = 13.sp,
                                            textDecoration = if (isChecked) TextDecoration.LineThrough else TextDecoration.None
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = tokens.textSecondary)
            }
        }
    )
}

@Composable
internal fun MealPlanGroceryQrDialog(
    qrBitmap: Bitmap,
    brand: BrandSkin,
    onDismiss: () -> Unit
) {
    val tokens = LocalThemeTokens.current
    val context = LocalContext.current

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = tokens.surface,
        title = { Text("Grocery List QR Code", color = tokens.textPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Scan with any phone camera to copy your shopping checklist straight into Keep, Notes, or Messages.",
                    color = tokens.textSecondary,
                    fontSize = 12.sp
                )
                Box(
                    modifier = Modifier
                        .size(230.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.White)
                        .padding(10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        bitmap = qrBitmap.asImageBitmap(),
                        contentDescription = "Grocery List QR",
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    RecipeQrCodec.createQrPngUri(context, qrBitmap, "${brand.fullDisplayName}_grocery_list")
                        .onSuccess { (uri, fileName) ->
                            RecipeExporter.launchFileShare(
                                context = context,
                                uri = uri,
                                mimeType = "image/png",
                                chooserTitle = "Share $fileName"
                            )
                        }
                },
                colors = ButtonDefaults.buttonColors(containerColor = tokens.accent)
            ) {
                Text("Share QR Image", color = tokens.background, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = tokens.textSecondary)
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
internal fun MealPlanDayPickerDialog(
    targetDateKey: String,
    savedMeals: List<Meal>,
    recipes: List<Recipe>,
    recipesById: Map<String, Recipe>,
    mealPlan: Map<String, List<String>>,
    nutritionEnabled: Boolean,
    onUpdateMeal: (Meal) -> Unit,
    onUpdateMealPlan: (Map<String, List<String>>) -> Unit,
    onDismiss: () -> Unit
) {
    val tokens = LocalThemeTokens.current
    val targetLabel = formatMealPlanDateLabel(targetDateKey)
    var pickerMode by remember(targetDateKey) { mutableIntStateOf(if (savedMeals.isNotEmpty()) 0 else 1) }
    var pickerQuery by remember(targetDateKey) { mutableStateOf("") }
    var pickerBook by remember(targetDateKey) { mutableStateOf("All") }

    val bookOptions = remember(recipes) {
        listOf("All") + recipes.flatMap { it.effectiveCategories }.distinct().sorted()
    }

    val matchingMeals = remember(savedMeals, pickerQuery) {
        val q = pickerQuery.trim().removePrefix("@").lowercase()
        if (q.isEmpty()) savedMeals else savedMeals.filter { meal ->
            meal.name.lowercase().contains(q) || meal.subtitle.lowercase().contains(q)
        }
    }

    val matchingRecipes = remember(recipes, pickerQuery, pickerBook) {
        recipes.filter { rec ->
            val matchesBook = pickerBook == "All" || rec.effectiveCategories.any { it == pickerBook }
            val q = pickerQuery.trim().removePrefix("#").lowercase()
            val matchesQuery = q.isEmpty() ||
                    rec.title.lowercase().contains(q) ||
                    rec.tags.any { it.lowercase().contains(q) } ||
                    rec.ingredients.any { it.name.lowercase().contains(q) }
            matchesBook && matchesQuery
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = tokens.surface,
        title = { Text("Add to $targetLabel", color = tokens.textPrimary, fontWeight = FontWeight.Bold) },
        text = {
            CompositionLocalProvider(LocalOverscrollFactory provides null) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (savedMeals.isNotEmpty()) {
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            SegmentedButton(
                                selected = pickerMode == 0,
                                onClick = { pickerMode = 0 },
                                shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2)
                            ) {
                                Text("Meals (${savedMeals.size})", fontSize = 11.sp)
                            }
                            SegmentedButton(
                                selected = pickerMode == 1,
                                onClick = { pickerMode = 1 },
                                shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2)
                            ) {
                                Text("Recipes (${recipes.size})", fontSize = 11.sp)
                            }
                        }
                    }

                    OutlinedTextField(
                        value = pickerQuery,
                        onValueChange = { pickerQuery = it },
                        placeholder = {
                            Text(
                                text = if (pickerMode == 0) "Search meal name..." else "Search title, ingredient, or #tag...",
                                fontSize = 13.sp
                            )
                        },
                        singleLine = true,
                        trailingIcon = {
                            if (pickerQuery.isNotEmpty()) {
                                IconButton(onClick = { pickerQuery = "" }) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Clear search",
                                        tint = tokens.textSecondary
                                    )
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp)
                    )

                    if (pickerMode == 0) {
                        if (matchingMeals.isEmpty()) {
                            Text(
                                text = "No matching meals found.",
                                color = tokens.textSecondary,
                                fontSize = 13.sp,
                                modifier = Modifier.padding(vertical = 12.dp)
                            )
                        } else {
                            LazyColumn(
                                modifier = Modifier.heightIn(max = 280.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                items(matchingMeals, key = { it.id }) { meal ->
                                    val alreadyOnDay = meal.id in mealPlan[targetDateKey].orEmpty()
                                    val mealNutrition = remember(meal, recipesById) {
                                        MealNutritionAggregator.aggregateMeal(meal, recipesById)
                                    }
                                    val dur = remember(meal, recipesById) { computeMealDurationMinutes(meal, recipesById) }
                                    Surface(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                val updated = mealPlan[targetDateKey].orEmpty() + meal.id
                                                onUpdateMealPlan(mealPlan + (targetDateKey to updated))
                                                onDismiss()
                                            },
                                        color = tokens.surfaceElevated,
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.dp, if (alreadyOnDay) tokens.accent else tokens.border)
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(10.dp),
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = meal.name,
                                                    color = tokens.accent,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 14.sp,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                if (alreadyOnDay) {
                                                    Text(
                                                        text = "Added ✓",
                                                        color = tokens.accent,
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                            }
                                            val meta = buildList {
                                                add("${meal.slots.size} courses")
                                                if (dur > 0) add("~${dur}m")
                                                if (nutritionEnabled && mealNutrition.calories > 0) {
                                                    add("${mealNutrition.calories} kcal, ${mealNutrition.proteinGrams}g P")
                                                }
                                            }.joinToString(" • ")
                                            Text(
                                                text = meta,
                                                color = tokens.textSecondary,
                                                fontSize = 11.sp
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        if (bookOptions.size > 2) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(bookOptions) { book ->
                                    FilterChip(
                                        selected = book == pickerBook,
                                        onClick = { pickerBook = book },
                                        label = { Text(book, fontSize = 11.sp) }
                                    )
                                }
                            }
                        }

                        if (matchingRecipes.isEmpty()) {
                            Text(
                                text = "No matching recipes found.",
                                color = tokens.textSecondary,
                                fontSize = 13.sp,
                                modifier = Modifier.padding(vertical = 12.dp)
                            )
                        } else {
                            LazyColumn(
                                modifier = Modifier.heightIn(max = 280.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                items(matchingRecipes, key = { it.id }) { rec ->
                                    val alreadyOnDay = rec.id in mealPlan[targetDateKey].orEmpty()
                                    Surface(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                val newMeal = Meal(
                                                    id = "adhoc_${System.currentTimeMillis()}",
                                                    name = rec.title,
                                                    slots = listOf(MealSlot(recipeId = rec.id, role = MealCourseRole.MAIN)),
                                                    isSavedToLibrary = false
                                                )
                                                onUpdateMeal(newMeal)
                                                val updated = mealPlan[targetDateKey].orEmpty() + newMeal.id
                                                onUpdateMealPlan(mealPlan + (targetDateKey to updated))
                                                onDismiss()
                                            },
                                        color = tokens.surfaceElevated,
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.dp, if (alreadyOnDay) tokens.accent else tokens.border)
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(10.dp),
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = rec.title,
                                                    color = tokens.textPrimary,
                                                    fontWeight = FontWeight.SemiBold,
                                                    fontSize = 14.sp,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                if (alreadyOnDay) {
                                                    Text(
                                                        text = "Added ✓",
                                                        color = tokens.accent,
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                            }
                                            val macroSnippet = if (nutritionEnabled && rec.nutrition != null) {
                                                " • ${rec.nutrition.caloriesPerServing} kcal, ${rec.nutrition.proteinGrams}g P"
                                            } else ""
                                            Text(
                                                text = "${rec.effectiveCategories.first()} • ${rec.effectivePrepMinutes + rec.effectiveCookMinutes}m$macroSnippet",
                                                color = tokens.textSecondary,
                                                fontSize = 11.sp
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = tokens.textSecondary)
            }
        }
    )
}