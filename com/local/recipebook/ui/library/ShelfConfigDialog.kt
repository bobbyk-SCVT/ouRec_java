package com.local.recipebook.ui.library

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.local.recipebook.core.branding.BrandSkin
import com.local.recipebook.core.modal.TourTargetId
import com.local.recipebook.core.theme.LocalThemeTokens
import com.local.recipebook.ui.tour.tourTarget
import com.local.recipebook.ui.shared.BrandedOverlayFrame
import com.local.recipebook.ui.shared.LocalOverlayChrome
import com.local.recipebook.ui.shared.OverlayChrome
import com.local.recipebook.ui.shared.WispyGhostButton
import com.local.recipebook.ui.shared.WispyPrimaryButton
import com.local.recipebook.data.schema.Meal
import com.local.recipebook.data.schema.Recipe
import com.local.recipebook.data.storage.SmartShelf
import com.local.recipebook.data.storage.SmartShelfSortOrder

private enum class ShelfPinTab(val label: String) {
    COLLECTIONS("Collections"),
    MEALS("Meals"),
    RECIPES("Recipes")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ShelfConfigDialog(
    existingShelf: SmartShelf?,
    brand: BrandSkin = BrandSkin(),
    tourPrefillTitle: String = "",
    tourPrefillInclude: String = "",
    ratingsEnabled: Boolean,
    availableCollections: List<String> = emptyList(),
    availableMeals: List<Meal> = emptyList(),
    availableRecipes: List<Recipe> = emptyList(),
    onSave: (SmartShelf) -> Unit,
    onDelete: ((String) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val tokens = LocalThemeTokens.current
    val chrome = LocalOverlayChrome.current
    val borderAlpha = chrome.hairlineBorderAlpha.coerceIn(0f, 1f)
    val cardBorder = if (borderAlpha > 0f) BorderStroke(OverlayChrome.InnerBorderWidth, tokens.accent.copy(alpha = (borderAlpha * 0.68f).coerceIn(0f, 1f))) else null
    val isEditing = existingShelf != null

    var title by remember(existingShelf?.id) { mutableStateOf(existingShelf?.title ?: "") }
    var includeQuery by remember(existingShelf?.id) { mutableStateOf(existingShelf?.includeQuery ?: "") }

    LaunchedEffect(tourPrefillTitle) {
        if (tourPrefillTitle.isNotBlank()) {
            title = ""
            tourPrefillTitle.forEach { ch ->
                title += ch
                delay(if (ch == ',' || ch == ' ') 65L else 42L)
            }
        }
    }
    LaunchedEffect(tourPrefillInclude) {
        if (tourPrefillInclude.isNotBlank()) {
            includeQuery = ""
            tourPrefillInclude.forEach { ch ->
                includeQuery += ch
                delay(if (ch == ',') 140L else 48L)
            }
        }
    }
    var excludeQuery by remember(existingShelf?.id) { mutableStateOf(existingShelf?.excludeQuery ?: "") }
    var favoritesOnly by remember(existingShelf?.id) { mutableStateOf(existingShelf?.favoritesOnly ?: false) }
    var sortOrder by remember(existingShelf?.id) {
        mutableStateOf(existingShelf?.sortOrder ?: SmartShelfSortOrder.TITLE_ASC)
    }
    var pinnedCollectionTitles by remember(existingShelf?.id) {
        mutableStateOf(existingShelf?.pinnedCollectionTitles.orEmpty())
    }
    var pinnedMealIds by remember(existingShelf?.id) {
        mutableStateOf(existingShelf?.pinnedMealIds.orEmpty())
    }
    var pinnedRecipeIds by remember(existingShelf?.id) {
        mutableStateOf(existingShelf?.pinnedRecipeIds.orEmpty())
    }
    var showPinPicker by remember { mutableStateOf(false) }

    val mealsById = remember(availableMeals) { availableMeals.associateBy { it.id } }
    val recipesById = remember(availableRecipes) { availableRecipes.associateBy { it.id } }

    BrandedOverlayFrame(
        brand = brand,
        onDismiss = onDismiss,
        heightFraction = 0.88f,
        watermarkText = brand.fullDisplayName
    ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isEditing) "Configure Shelf" else "New Custom Shelf",
                        color = tokens.textPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Rounded.Close, "Close", tint = tokens.textSecondary)
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Shelf Title") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .tourTarget(TourTargetId.SHELF_TITLE_INPUT),
                    shape = RoundedCornerShape(12.dp)
                )

                // Pinned mixed-stream items
                Column(
                    modifier = Modifier.fillMaxWidth().tourTarget(TourTargetId.SHELF_PINNED_SECTION),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "ON THIS SHELF (PINNED)",
                            color = tokens.accent,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                        TextButton(
                            onClick = { showPinPicker = true },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                            modifier = Modifier.height(28.dp)
                        ) {
                            Icon(Icons.Rounded.Add, null, tint = tokens.accent, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(2.dp))
                            Text("Pin", color = tokens.accent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    val hasPins = pinnedCollectionTitles.isNotEmpty() ||
                            pinnedMealIds.isNotEmpty() ||
                            pinnedRecipeIds.isNotEmpty()

                    if (!hasPins) {
                        Text(
                            text = "Optional: pin whole Collections, Meals, or Recipes directly onto this shelf.",
                            color = tokens.textSecondary,
                            fontSize = 11.sp
                        )
                    } else {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(pinnedCollectionTitles.toList().sortedBy { it.lowercase() }, key = { "pin_col_$it" }) { col ->
                                InputChip(
                                    selected = true,
                                    onClick = {
                                        pinnedCollectionTitles = pinnedCollectionTitles.filterNot {
                                            it.equals(col, ignoreCase = true)
                                        }.toSet()
                                    },
                                    label = { Text("& $col", fontSize = 11.sp, maxLines = 1) },
                                    trailingIcon = { Icon(Icons.Rounded.Close, "Unpin $col", Modifier.size(14.dp)) }
                                )
                            }
                            items(pinnedMealIds.toList(), key = { "pin_meal_$it" }) { mealId ->
                                val label = mealsById[mealId]?.name ?: mealId
                                InputChip(
                                    selected = true,
                                    onClick = { pinnedMealIds = pinnedMealIds - mealId },
                                    label = { Text("@ $label", fontSize = 11.sp, maxLines = 1) },
                                    trailingIcon = { Icon(Icons.Rounded.Close, "Unpin $label", Modifier.size(14.dp)) }
                                )
                            }
                            items(pinnedRecipeIds.toList(), key = { "pin_rec_$it" }) { recId ->
                                val label = recipesById[recId]?.title ?: recId
                                InputChip(
                                    selected = true,
                                    onClick = { pinnedRecipeIds = pinnedRecipeIds - recId },
                                    label = { Text(label, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    trailingIcon = { Icon(Icons.Rounded.Close, "Unpin $label", Modifier.size(14.dp)) }
                                )
                            }
                        }
                    }
                }

                // Live rules (Include)
                Column(
                    modifier = Modifier.fillMaxWidth().tourTarget(TourTargetId.SHELF_INCLUDE_INPUT),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "LIVE RULES (INCLUDE)",
                        color = tokens.accent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                    OutlinedTextField(
                        value = includeQuery,
                        onValueChange = { includeQuery = it },
                        placeholder = {
                            Text(
                                text = "e.g. \$chicken, #quick, &dinner",
                                color = tokens.textSecondary,
                                fontSize = 13.sp
                            )
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )
                    Text(
                        text = "Mixed stream: pinned items and rule matches appear together in one shelf.",
                        color = tokens.textSecondary,
                        fontSize = 11.sp
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            FilterSigil.MEAL,
                            FilterSigil.CATEGORY,
                            FilterSigil.TAG,
                            FilterSigil.INGREDIENT,
                            FilterSigil.EQUIPMENT
                        ).forEach { sigil ->
                            Surface(
                                modifier = Modifier.clickable {
                                    val next = if (includeQuery.isBlank() || includeQuery.trimEnd().endsWith(",")) {
                                        "$includeQuery${sigil.prefix}"
                                    } else {
                                        "${includeQuery.trimEnd()}, ${sigil.prefix}"
                                    }
                                    includeQuery = next
                                },
                                shape = RoundedCornerShape(8.dp),
                                color = tokens.surfaceElevated,
                                border = cardBorder
                            ) {
                                Text(
                                    text = "${sigil.prefix} ${sigil.label}",
                                    color = tokens.textPrimary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }

                // Hide (Exclude)
                Column(
                    modifier = Modifier.fillMaxWidth().tourTarget(TourTargetId.SHELF_EXCLUDE_INPUT),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "HIDE (EXCLUDE)",
                        color = tokens.timerActive,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                    OutlinedTextField(
                        value = excludeQuery,
                        onValueChange = { excludeQuery = it },
                        placeholder = {
                            Text(
                                text = "e.g. \$peanuts, %oven, #spicy",
                                color = tokens.textSecondary,
                                fontSize = 13.sp
                            )
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )
                }

                // Sort order
                Column(
                    modifier = Modifier.fillMaxWidth().tourTarget(TourTargetId.SHELF_SORT_ORDER),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "SORT ORDER",
                        color = tokens.textSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SmartShelfSortOrder.entries.forEach { order ->
                            val sortLabel = when (order) {
                                SmartShelfSortOrder.TITLE_ASC -> "Title A–Z"
                                SmartShelfSortOrder.RATING_DESC -> "Top Rated"
                                SmartShelfSortOrder.TIME_ASC -> "Fastest"
                                SmartShelfSortOrder.NEWEST_FIRST -> "Newest"
                            }
                            FilterChip(
                                selected = sortOrder == order,
                                onClick = { sortOrder = order },
                                label = { Text(sortLabel, fontSize = 11.sp) }
                            )
                        }
                    }
                }

                if (ratingsEnabled) {
                    FilterChip(
                        selected = favoritesOnly,
                        onClick = { favoritesOnly = !favoritesOnly },
                        leadingIcon = {
                            Icon(
                                imageVector = if (favoritesOnly) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text("Favorites Only", fontSize = 12.sp) }
                    )
                }

                HorizontalDivider(color = tokens.border)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isEditing &&  onDelete != null) {
                        TextButton(
                            onClick = {
                                onDelete(existingShelf.id)
                                onDismiss()
                            }
                        ) {
                            Text("Remove", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.SemiBold)
                        }
                    } else {
                        Spacer(Modifier.width(1.dp))
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        WispyGhostButton(
                            text = "Cancel",
                            onClick = onDismiss
                        )
                        WispyPrimaryButton(
                            text = if (isEditing) "Save Shelf" else "Create Shelf",
                            modifier = Modifier.tourTarget(TourTargetId.SHELF_SAVE_BUTTON),
                            enabled = title.isNotBlank(),
                            onClick = {
                                val updated = (existingShelf ?: SmartShelf(title = title.trim())).copy(
                                    title = title.trim(),
                                    includeQuery = includeQuery.trim(),
                                    excludeQuery = excludeQuery.trim(),
                                    favoritesOnly = favoritesOnly,
                                    sortOrder = sortOrder,
                                    pinnedCollectionTitles = pinnedCollectionTitles,
                                    pinnedMealIds = pinnedMealIds,
                                    pinnedRecipeIds = pinnedRecipeIds
                                )
                                onSave(updated)
                                onDismiss()
                            }
                        )
                    }
                }
            }
        }

    if (showPinPicker) {
        ShelfPinPickerDialog(
            shelfTitle = title.ifBlank { "Shelf" },
            availableCollections = availableCollections,
            availableMeals = availableMeals,
            availableRecipes = availableRecipes,
            pinnedCollectionTitles = pinnedCollectionTitles,
            pinnedMealIds = pinnedMealIds,
            pinnedRecipeIds = pinnedRecipeIds,
            onToggleCollection = { col ->
                pinnedCollectionTitles = if (pinnedCollectionTitles.any { it.equals(col, ignoreCase = true) }) {
                    pinnedCollectionTitles.filterNot { it.equals(col, ignoreCase = true) }.toSet()
                } else {
                    pinnedCollectionTitles + col
                }
            },
            onToggleMeal = { id ->
                pinnedMealIds = if (id in pinnedMealIds) pinnedMealIds - id else pinnedMealIds + id
            },
            onToggleRecipe = { id ->
                pinnedRecipeIds = if (id in pinnedRecipeIds) pinnedRecipeIds - id else pinnedRecipeIds + id
            },
            onDismiss = { showPinPicker = false }
        )
    }
}

@Composable
private fun ShelfPinPickerDialog(
    shelfTitle: String,
    availableCollections: List<String>,
    availableMeals: List<Meal>,
    availableRecipes: List<Recipe>,
    pinnedCollectionTitles: Set<String>,
    pinnedMealIds: Set<String>,
    pinnedRecipeIds: Set<String>,
    onToggleCollection: (String) -> Unit,
    onToggleMeal: (String) -> Unit,
    onToggleRecipe: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val tokens = LocalThemeTokens.current
    var activeTab by remember { mutableStateOf(ShelfPinTab.COLLECTIONS) }
    var search by remember { mutableStateOf("") }
    val q = search.trim().lowercase()

    val filteredCollections = remember(availableCollections, q) {
        availableCollections.filter { q.isEmpty() || it.lowercase().contains(q) }
    }
    val filteredMeals = remember(availableMeals, q) {
        availableMeals.filter { q.isEmpty() || it.name.lowercase().contains(q) }
    }
    val filteredRecipes = remember(availableRecipes, q) {
        availableRecipes.filter { q.isEmpty() || it.title.lowercase().contains(q) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = tokens.surface,
        title = {
            Text(
                text = "Pin to \"$shelfTitle\"",
                color = tokens.textPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ShelfPinTab.entries.forEach { tab ->
                        FilterChip(
                            selected = activeTab == tab,
                            onClick = { activeTab = tab },
                            label = { Text(tab.label, fontSize = 11.sp) }
                        )
                    }
                }
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text("Search...", fontSize = 12.sp) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 260.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    when (activeTab) {
                        ShelfPinTab.COLLECTIONS -> {
                            items(filteredCollections, key = { "col_$it" }) { col ->
                                val checked = pinnedCollectionTitles.any { it.equals(col, ignoreCase = true) }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onToggleCollection(col) }
                                        .padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Checkbox(checked = checked, onCheckedChange = { onToggleCollection(col) })
                                    Text(col, color = tokens.textPrimary, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                        ShelfPinTab.MEALS -> {
                            items(filteredMeals, key = { "meal_${it.id}" }) { meal ->
                                val checked = meal.id in pinnedMealIds
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onToggleMeal(meal.id) }
                                        .padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Checkbox(checked = checked, onCheckedChange = { onToggleMeal(meal.id) })
                                    Text(meal.name, color = tokens.textPrimary, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                        ShelfPinTab.RECIPES -> {
                            items(filteredRecipes, key = { "rec_${it.id}" }) { rec ->
                                val checked = rec.id in pinnedRecipeIds
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onToggleRecipe(rec.id) }
                                        .padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Checkbox(checked = checked, onCheckedChange = { onToggleRecipe(rec.id) })
                                    Text(rec.title, color = tokens.textPrimary, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = tokens.accent)
            ) {
                Text("Done", color = tokens.background, fontWeight = FontWeight.Bold)
            }
        }
    )
}