package com.local.recipebook.ui.library

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.local.recipebook.core.branding.BrandSkin
import com.local.recipebook.core.modules.WorkspaceLayers
import com.local.recipebook.core.theme.LocalThemeTokens
import com.local.recipebook.ui.shared.LocalOverlayChrome
import com.local.recipebook.ui.shared.OverlayChrome
import com.local.recipebook.data.schema.Meal
import com.local.recipebook.data.schema.Recipe
import com.local.recipebook.domain.devices.ActiveKitchenTimer
import com.local.recipebook.ui.shared.NutritionCompactRow
import com.local.recipebook.ui.shared.NutritionSnapshot

internal typealias RecipeGroup = MutableList<Recipe>
internal typealias GroupedBookEntry = Map.Entry<String, RecipeGroup>

internal fun LazyListScope.booksFlatSearchResultsItems(
    filtered: List<Recipe>,
    layers: WorkspaceLayers,
    timersByRecipeId: Map<String, List<ActiveKitchenTimer>>,
    isSelectionMode: Boolean,
    selectedRecipeIds: Set<String>,
    expandedPreviewByBook: Map<String, String?>,
    haptics: HapticFeedback,
    onExpandedPreviewChange: (Map<String, String?>) -> Unit,
    onToggleRecipeSelection: (String) -> Unit,
    onSelectRecipe: (Recipe) -> Unit,
    onShareRecipe: (Recipe) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onRateRecipe: (String, Int) -> Unit
) {
    item(key = "flat_results_header") {
        val tokens = LocalThemeTokens.current
        Text(
            text = "RESULTS (${filtered.size} recipe${if (filtered.size == 1) "" else "s"})",
            color = tokens.accent,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 16.dp)
        )
    }

    if (filtered.isEmpty()) {
        item(key = "flat_results_empty") {
            val tokens = LocalThemeTokens.current
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                color = tokens.surface,
                shape = RoundedCornerShape(12.dp),
                border = if (LocalOverlayChrome.current.hairlineBorderAlpha > 0f) BorderStroke(OverlayChrome.InnerBorderWidth, tokens.accent.copy(alpha = (LocalOverlayChrome.current.hairlineBorderAlpha * 0.68f).coerceIn(0f, 1f))) else null
            ) {
                Text(
                    text = "No recipes match those filters.",
                    color = tokens.textSecondary,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(16.dp)
                )
            }
        }
    } else {
        items(filtered, key = { "flat_${it.id}" }) { recipe ->
            val isRecipeSelected = recipe.id in selectedRecipeIds
            val isPreviewExpanded = !isSelectionMode && expandedPreviewByBook["_flat"] == recipe.id
            LibraryRecipeCard(
                recipe = recipe,
                layers = layers,
                recipeTimers = timersByRecipeId[recipe.id].orEmpty(),
                isPreviewExpanded = isPreviewExpanded,
                isSelectionMode = isSelectionMode,
                isSelected = isRecipeSelected,
                onTogglePreview = {
                    if (isSelectionMode) {
                        onToggleRecipeSelection(recipe.id)
                    } else {
                        val nextId = if (isPreviewExpanded) null else recipe.id
                        onExpandedPreviewChange(expandedPreviewByBook + ("_flat" to nextId))
                    }
                },
                onLongClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onToggleRecipeSelection(recipe.id)
                },
                onOpenRecipe = {
                    if (isSelectionMode) onToggleRecipeSelection(recipe.id)
                    else onSelectRecipe(recipe)
                },
                onShareRecipe = { onShareRecipe(recipe) },
                onToggleFavorite = { onToggleFavorite(recipe.id) },
                onRate = { stars -> onRateRecipe(recipe.id, stars) }
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
internal fun LazyListScope.booksListViewItems(
    filteredMeals: List<Meal>,
    groupedBooks: List<GroupedBookEntry>,
    recipesById: Map<String, Recipe>,
    collectionCovers: Map<String, String>,
    brand: BrandSkin,
    layers: WorkspaceLayers,
    timersByRecipeId: Map<String, List<ActiveKitchenTimer>>,
    isSelectionMode: Boolean,
    selectedRecipeIds: Set<String>,
    selectedMealIds: Set<String>,
    isMealsExpanded: Boolean,
    expandedMealPreviewId: String?,
    expandedBook: String?,
    expandedPreviewByBook: Map<String, String?>,
    haptics: HapticFeedback,
    onToggleMealsExpanded: () -> Unit,
    onExpandedMealPreviewChange: (String?) -> Unit,
    onExpandedBookChange: (String?) -> Unit,
    onExpandedPreviewChange: (Map<String, String?>) -> Unit,
    onToggleRecipeSelection: (String) -> Unit,
    onToggleMealSelection: (String) -> Unit,
    onToggleCategorySelection: (List<Recipe>) -> Unit,
    onCreateNewMeal: () -> Unit,
    onCookMeal: (Meal) -> Unit,
    onEditMeal: (Meal) -> Unit,
    onShareMeal: (Meal) -> Unit,
    onToggleMealFavorite: (String) -> Unit,
    onJumpToRecipe: (Recipe) -> Unit,
    onSelectRecipe: (Recipe) -> Unit,
    onShareRecipe: (Recipe) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onRateRecipe: (String, Int) -> Unit,
    onInspectNutrition: (NutritionSnapshot) -> Unit,
    onOrganizeCollection: (String, List<Recipe>) -> Unit = { _, _ -> },
    onRenameCollection: (String) -> Unit,
    onPrintCollectionPdf: (String, List<Recipe>) -> Unit,
    onChangeCollectionCover: (String) -> Unit,
    onRemoveCollectionCover: (String) -> Unit
) {
    item(key = "header_meals_section") {
        val tokens = LocalThemeTokens.current
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 2.dp)
                .clickable(onClick = onToggleMealsExpanded),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.RestaurantMenu,
                    contentDescription = "Meals",
                    tint = tokens.accent,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "MEALS (${filteredMeals.size})",
                    color = tokens.accent,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
                Icon(
                    imageVector = if (isMealsExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = null,
                    tint = tokens.textSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
            TextButton(
                onClick = onCreateNewMeal,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                modifier = Modifier.height(28.dp)
            ) {
                Text(
                    text = "+ New Meal",
                    color = tokens.accent,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }

    if (isMealsExpanded) {
        if (filteredMeals.isEmpty()) {
            item(key = "meals_empty_hint") {
                val tokens = LocalThemeTokens.current
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .clickable(onClick = onCreateNewMeal),
                    color = tokens.surface,
                    shape = RoundedCornerShape(12.dp),
                    border = if (LocalOverlayChrome.current.hairlineBorderAlpha > 0f) BorderStroke(OverlayChrome.InnerBorderWidth, tokens.accent.copy(alpha = (LocalOverlayChrome.current.hairlineBorderAlpha * 0.68f).coerceIn(0f, 1f))) else null
                ) {
                    Text(
                        text = "No meals yet — tap to bundle a main, sides, and a game plan.",
                        color = tokens.textSecondary,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }
        } else {
            items(filteredMeals, key = { "meal_${it.id}" }) { meal ->
                val tokens = LocalThemeTokens.current
                val isMealSelected = meal.id in selectedMealIds
                val isPreviewOpen = !isSelectionMode && expandedMealPreviewId == meal.id
                val mealSnapshot = remember(meal, recipesById) {
                    buildMealNutritionSnapshot(meal, recipesById)
                }
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .combinedClickable(
                            onClick = {
                                if (isSelectionMode) {
                                    onToggleMealSelection(meal.id)
                                } else {
                                    onExpandedMealPreviewChange(if (isPreviewOpen) null else meal.id)
                                }
                            },
                            onLongClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                onToggleMealSelection(meal.id)
                            }
                        ),
                    color = tokens.surfaceElevated,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(
                        width = if (isMealSelected) 2.dp else 1.dp,
                        color = if (isMealSelected || isPreviewOpen) tokens.accent else tokens.border
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                if (isSelectionMode) {
                                    Icon(
                                        imageVector = if (isMealSelected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                        contentDescription = null,
                                        tint = if (isMealSelected) tokens.accent else tokens.textSecondary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = meal.name,
                                        color = tokens.accent,
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${meal.slots.size} ${if (meal.slots.size == 1) "course" else "courses"}",
                                        color = tokens.textSecondary,
                                        fontSize = 11.sp
                                    )
                                    if (layers.nutritionEnabled && mealSnapshot.hasData) {
                                        NutritionCompactRow(
                                            snapshot = mealSnapshot,
                                            barWidth = 76.dp,
                                            showBadge = true,
                                            onClick = { onInspectNutrition(mealSnapshot) }
                                        )
                                    }
                                }
                            }
                            if (!isSelectionMode) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = { onShareMeal(meal) },
                                        modifier = Modifier.size(30.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.IosShare,
                                            contentDescription = "Share Meal",
                                            tint = tokens.accent,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    if (layers.ratingsEnabled) {
                                        IconButton(
                                            onClick = { onToggleMealFavorite(meal.id) },
                                            modifier = Modifier.size(30.dp)
                                        ) {
                                            Icon(
                                                imageVector = if (meal.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                                contentDescription = "Favorite Meal",
                                                tint = if (meal.isFavorite) tokens.accent else tokens.textSecondary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = { onEditMeal(meal) },
                                        modifier = Modifier.size(30.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Edit,
                                            contentDescription = "Edit Meal",
                                            tint = tokens.textSecondary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }

                        if (isPreviewOpen) {
                            if (meal.subtitle.isNotBlank()) {
                                Text(
                                    text = meal.subtitle,
                                    color = tokens.textSecondary,
                                    fontSize = 12.sp
                                )
                            }
                            HorizontalDivider(color = tokens.border)
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                meal.slots.forEach { slot ->
                                    val rec = recipesById[slot.recipeId]
                                    val label = if (slot.isInlineCourse) {
                                        slot.inlineTitle
                                    } else {
                                        rec?.title ?: "Removed recipe"
                                    }
                                    val slotSnapshot = remember(rec, slot.servingsOverride, meal.name) {
                                        rec?.let {
                                            buildRecipeNutritionSnapshot(
                                                rec = it,
                                                servingsOverride = slot.servingsOverride,
                                                fromMealName = meal.name
                                            )
                                        }
                                    }
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable(enabled = rec != null) {
                                                    if (rec != null) onJumpToRecipe(rec)
                                                }
                                                .padding(vertical = 2.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "${slot.role.label}: $label",
                                                color = if (rec != null || slot.isInlineCourse) tokens.textPrimary else tokens.textSecondary,
                                                fontSize = 13.sp,
                                                modifier = Modifier.weight(1f)
                                            )
                                            if (rec != null) {
                                                Text(
                                                    text = "View ↓",
                                                    color = tokens.accent,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                            }
                                        }
                                        if (layers.nutritionEnabled && slotSnapshot != null && slotSnapshot.hasData) {
                                            NutritionCompactRow(
                                                snapshot = slotSnapshot,
                                                barWidth = 54.dp,
                                                showBadge = false,
                                                onClick = { onInspectNutrition(slotSnapshot) }
                                            )
                                        }
                                    }
                                }
                            }
                            Button(
                                onClick = { onCookMeal(meal) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 6.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = tokens.accent)
                            ) {
                                Text(
                                    text = "Cook Meal →",
                                    color = tokens.background,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    groupedBooks.forEach { (bookTitle, bookRecipes) ->
        val isExpanded = expandedBook == bookTitle
        val collectionTimers = bookRecipes.flatMap { timersByRecipeId[it.id].orEmpty() }
        val coverPath = collectionCovers[bookTitle.trim().lowercase()]

        item(key = "header_$bookTitle") {
            val allInBookSelected = bookRecipes.isNotEmpty() &&
                    bookRecipes.all { it.id in selectedRecipeIds }

            CollectionHeader(
                bookTitle = bookTitle,
                recipeCount = bookRecipes.size,
                isExpanded = isExpanded,
                isFiltering = false,
                collectionTimers = collectionTimers,
                coverImagePath = coverPath,
                isSelectionMode = isSelectionMode,
                isAllSelected = allInBookSelected,
                onSelectAllClick = { onToggleCategorySelection(bookRecipes) },
                onToggleExpand = { onExpandedBookChange(if (expandedBook == bookTitle) null else bookTitle) },
                onOrganizeClick = { onOrganizeCollection(bookTitle, bookRecipes) },
                onRenameClick = { onRenameCollection(bookTitle) },
                onPrintPdfClick = { onPrintCollectionPdf(bookTitle, bookRecipes) },
                onChangeCoverClick = { onChangeCollectionCover(bookTitle) },
                onRemoveCoverClick = { onRemoveCollectionCover(bookTitle) }
            )
        }

        if (isExpanded) {
            items(bookRecipes, key = { "${bookTitle}_${it.id}" }) { recipe ->
                val isRecipeSelected = recipe.id in selectedRecipeIds
                val isPreviewExpanded = !isSelectionMode && expandedPreviewByBook[bookTitle] == recipe.id
                LibraryRecipeCard(
                    recipe = recipe,
                    layers = layers,
                    recipeTimers = timersByRecipeId[recipe.id].orEmpty(),
                    isPreviewExpanded = isPreviewExpanded,
                    isSelectionMode = isSelectionMode,
                    isSelected = isRecipeSelected,
                    onTogglePreview = {
                        if (isSelectionMode) {
                            onToggleRecipeSelection(recipe.id)
                        } else {
                            val nextId = if (isPreviewExpanded) null else recipe.id
                            onExpandedPreviewChange(expandedPreviewByBook + (bookTitle to nextId))
                        }
                    },
                    onLongClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        onToggleRecipeSelection(recipe.id)
                    },
                    onOpenRecipe = {
                        if (isSelectionMode) onToggleRecipeSelection(recipe.id)
                        else onSelectRecipe(recipe)
                    },
                    onShareRecipe = { onShareRecipe(recipe) },
                    onToggleFavorite = { onToggleFavorite(recipe.id) },
                    onRate = { stars -> onRateRecipe(recipe.id, stars) }
                )
            }
        }
    }
}