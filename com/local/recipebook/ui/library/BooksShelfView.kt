/*
 * ARCH CONTRACT — BooksShelfView
 * Role: Renders unified SmartShelf cover-flow carousels (ITEMS & COLLECTIONS) with Whisper-to-Wake text boost and boosted fling.
 * Owns: Cover-flow geometry (horizontalCardFlow), edge/vertical fades, shelf header controls, and inline collection expansion.
 * Does NOT own: Filtering logic (LibraryFilterEngine) or SmartShelf persistence (LocalRecipeStore).
 * Depends on: ui.shared.BrandedPosterCard, ui.shared.MealPosterCard, ui.shared.CategoryPosterCard, ui.library.LibraryFilterEngine
 * Invariant: Keep shelf containers open/transparent with verticalShelfFade/horizontalEdgeFade and calm Title Case headers.
 */
/*
 * FILE MAP
 * - booksShelfViewItems: LazyListScope builder for filtered & literal shelf carousels + note indicators on posters
 * - horizontalCardFlow / verticalShelfFade / horizontalEdgeFade helpers
 */
package com.local.recipebook.ui.library

import android.graphics.BitmapFactory
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.FlingBehavior
import androidx.compose.foundation.gestures.ScrollScope
import androidx.compose.foundation.gestures.ScrollableDefaults
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import androidx.compose.ui.zIndex
import com.local.recipebook.core.branding.BrandSkin
import com.local.recipebook.core.modules.WorkspaceLayers
import com.local.recipebook.core.modal.TourTargetId
import com.local.recipebook.core.theme.LocalThemeTokens
import com.local.recipebook.ui.tour.tourTarget
import com.local.recipebook.data.schema.Meal
import com.local.recipebook.data.schema.Recipe
import com.local.recipebook.data.storage.CoverArtConfig
import com.local.recipebook.data.storage.ShelfDisplayMode
import com.local.recipebook.data.storage.SmartShelf
import com.local.recipebook.domain.devices.ActiveKitchenTimer
import com.local.recipebook.core.identity.PrefsInstallIdentityStore
import com.local.recipebook.ui.shared.BrandedPosterCard
import com.local.recipebook.ui.shared.CategoryPosterCard
import com.local.recipebook.ui.shared.MealPosterCard
import com.local.recipebook.ui.shared.NutritionSnapshot
import com.local.recipebook.ui.shared.PosterKind
import java.io.File
import java.util.Locale
import kotlin.math.abs
import kotlin.math.pow

@Composable
private fun rememberBoostedFlingBehavior(
    minVelocityPx: Float = 800f,   // slow drags stay 1:1 and precise
    maxMultiplier: Float = 2.2f,   // fast flicks get up to 2.2x throw
    maxVelocityPx: Float = 10000f  // safety ceiling so it doesn't overshoot wildly
): FlingBehavior {
    val defaultFling = ScrollableDefaults.flingBehavior()
    return remember(defaultFling, minVelocityPx, maxMultiplier, maxVelocityPx) {
        object : FlingBehavior {
            override suspend fun ScrollScope.performFling(initialVelocity: Float): Float {
                val absVel = abs(initialVelocity)
                val boosted = if (absVel <= minVelocityPx) {
                    initialVelocity
                } else {
                    val t = ((absVel - minVelocityPx) / 3500f).coerceIn(0f, 1f)
                    val mult = lerp(1f, maxMultiplier, t)
                    (initialVelocity * mult).coerceIn(-maxVelocityPx, maxVelocityPx)
                }
                return with(defaultFling) { performFling(boosted) }
            }
        }
    }
}

private fun Modifier.horizontalEdgeFade(
    edgeColor: Color,
    fadeWidth: Dp = 28.dp
): Modifier = drawWithContent {
    drawContent()
    val fadePx = fadeWidth.toPx()
    drawRect(
        brush = Brush.horizontalGradient(
            colors = listOf(edgeColor, Color.Transparent),
            startX = 0f,
            endX = fadePx
        ),
        size = Size(fadePx, size.height)
    )
    drawRect(
        brush = Brush.horizontalGradient(
            colors = listOf(Color.Transparent, edgeColor),
            startX = size.width - fadePx,
            endX = size.width
        ),
        topLeft = Offset(size.width - fadePx, 0f),
        size = Size(fadePx, size.height)
    )
}

private fun Modifier.verticalShelfFade(
    surfaceColor: Color
): Modifier = background(
    brush = Brush.verticalGradient(
        colorStops = arrayOf(
            0.0f to surfaceColor.copy(alpha = 0f),
            0.30f to surfaceColor,
            0.78f to surfaceColor.copy(alpha = 0.65f),
            1.0f to surfaceColor.copy(alpha = 0f)
        )
    )
)

private fun cardFocusScore(
    rowState: LazyListState,
    itemKey: Any,
    isPreviewSelected: Boolean
): Float {
    if (isPreviewSelected) return 1f
    val layoutInfo = rowState.layoutInfo
    val itemInfo = layoutInfo.visibleItemsInfo.firstOrNull { it.key == itemKey } ?: return 0.4f
    if (itemInfo.size <= 0) return 1f
    val viewportCenter = (layoutInfo.viewportStartOffset + layoutInfo.viewportEndOffset) / 2f
    val itemCenter = itemInfo.offset + itemInfo.size / 2f
    val normalizedDist = (abs(itemCenter - viewportCenter) / itemInfo.size.toFloat())
    return (1f - (normalizedDist / 1.5f)).coerceIn(0f, 1f)
}

private fun cardDeckZIndex(
    rowState: LazyListState,
    itemKey: Any,
    isPreviewSelected: Boolean
): Float {
    if (isPreviewSelected) return 30f
    val layoutInfo = rowState.layoutInfo
    val itemInfo = layoutInfo.visibleItemsInfo.firstOrNull { it.key == itemKey } ?: return 0f
    val viewportCenter = (layoutInfo.viewportStartOffset + layoutInfo.viewportEndOffset) / 2f
    val itemCenter = itemInfo.offset + itemInfo.size / 2f
    val normalizedDist = (abs(itemCenter - viewportCenter) / itemInfo.size.coerceAtLeast(1).toFloat())
    return (20f - normalizedDist * 5f).coerceAtLeast(0f)
}

private fun Modifier.horizontalCardFlow(
    rowState: LazyListState,
    itemKey: Any,
    baseScale: Float = 1f
): Modifier = graphicsLayer {
    val layoutInfo = rowState.layoutInfo
    val itemInfo = layoutInfo.visibleItemsInfo.firstOrNull { it.key == itemKey }
    if (itemInfo != null && itemInfo.size > 0) {
        val viewportCenter = (layoutInfo.viewportStartOffset + layoutInfo.viewportEndOffset) / 2f
        val itemCenter = itemInfo.offset + itemInfo.size / 2f
        val signedDist = (itemCenter - viewportCenter) / itemInfo.size.toFloat()
        val absDist = abs(signedDist).coerceIn(0f, 5f)
        val t = (absDist / 2.8f).coerceIn(0f, 1f)

        cameraDistance = 12f * density

        val flowScale = lerp(1.08f, 0.72f, t)
        scaleX = baseScale * flowScale
        scaleY = baseScale * flowScale
        alpha = lerp(1f, 0.78f, t * t)

        rotationY = (signedDist.coerceIn(-2.5f, 2.5f) * -12f)

        val targetDist = (1f - 0.5f.pow(absDist)) * 1.18f + (absDist * 0.12f)
        val desiredCenterOffset = if (signedDist < 0f) -targetDist else targetDist
        translationX = (desiredCenterOffset - signedDist) * itemInfo.size.toFloat()

        translationY = (absDist.pow(1.6f) * 6f) * density
    } else {
        translationX = 0f
        translationY = 0f
        rotationY = 0f
        scaleX = baseScale
        scaleY = baseScale
        alpha = 1f
    }
}

private fun formatRecipePrepCookLine(
    recipe: Recipe,
    ratingsEnabled: Boolean
): String = buildList {
    val hasSplit = recipe.prepMinutes > 0 || recipe.cookMinutes > 0
    if (hasSplit) {
        if (recipe.prepMinutes > 0) add("P ${recipe.prepMinutes}m")
        if (recipe.cookMinutes > 0) add("C ${recipe.cookMinutes}m")
    } else if (recipe.totalMinutes > 0) {
        add("${recipe.totalMinutes}m")
    }
    if (recipe.baseServings > 0) add("${recipe.baseServings} srv")
    if (recipe.rating > 0 && ratingsEnabled) add("★${recipe.rating}")
    if (recipe.notes.isNotEmpty()) {
        add(if (recipe.notes.size == 1) "1 note" else "${recipe.notes.size} notes")
    }
}.joinToString(" • ")

private fun formatRecipePosterMeta(
    recipe: Recipe,
    ratingsEnabled: Boolean
): String = buildList {
    if (recipe.totalMinutes > 0) add("${recipe.totalMinutes}m")
    if (recipe.rating > 0 && ratingsEnabled) add("★${recipe.rating}")
    if (recipe.baseServings > 0) add("${recipe.baseServings} srv")
    if (recipe.notes.isNotEmpty()) {
        add(if (recipe.notes.size == 1) "1 note" else "${recipe.notes.size} notes")
    }
}.joinToString(" • ")

internal fun LazyListScope.booksShelfViewItems(
    recipes: List<Recipe>,
    meals: List<Meal>,
    recipesById: Map<String, Recipe>,
    groupedBooks: List<GroupedBookEntry>,
    smartShelves: List<SmartShelf>,
    collectionCovers: Map<String, String>,
    coverArtConfig: CoverArtConfig,
    brand: BrandSkin,
    layers: WorkspaceLayers,
    timersByRecipeId: Map<String, List<ActiveKitchenTimer>>,
    isSelectionMode: Boolean,
    selectedRecipeIds: Set<String>,
    selectedMealIds: Set<String>,
    previewMealId: String?,
    expandedCollectionTitle: String?,
    previewRecipeByShelf: Map<String, String>,
    isFiltering: Boolean = false,
    @Suppress("UNUSED_PARAMETER") listState: LazyListState? = null,
    haptics: HapticFeedback,
    onPreviewMealIdChange: (String?) -> Unit,
    onExpandedCollectionChange: (String?) -> Unit,
    onPreviewRecipeByShelfChange: (Map<String, String>) -> Unit,
    onToggleRecipeSelection: (String) -> Unit,
    onToggleMealSelection: (String) -> Unit,
    onToggleCategorySelection: (List<Recipe>) -> Unit,
    onEditShelf: (SmartShelf) -> Unit,
    onDeleteShelf: (String) -> Unit,
    onMoveShelfUp: (String) -> Unit = {},
    onMoveShelfDown: (String) -> Unit = {},
    onOpenNewShelfDialog: () -> Unit,
    onCreateNewMeal: () -> Unit,
    onCookMeal: (Meal) -> Unit,
    onEditMeal: (Meal) -> Unit,
    onShareMeal: (Meal) -> Unit,
    onJumpToRecipe: (Recipe) -> Unit,
    onSelectRecipe: (Recipe) -> Unit,
    onShareRecipe: (Recipe) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onInspectNutrition: (NutritionSnapshot) -> Unit,
    onRequestCollectionCover: (String) -> Unit
) {
    fun focusMeal(mealId: String?) {
        onPreviewRecipeByShelfChange(emptyMap())
        onExpandedCollectionChange(null)
        onPreviewMealIdChange(mealId)
    }

    fun focusRecipe(shelfKey: String, recipeId: String?) {
        onPreviewMealIdChange(null)
        if (!shelfKey.startsWith("col_")) {
            onExpandedCollectionChange(null)
        }
        onPreviewRecipeByShelfChange(
            if (recipeId == null) emptyMap() else mapOf(shelfKey to recipeId)
        )
    }

    fun focusCollection(bookTitle: String?) {
        onPreviewMealIdChange(null)
        onPreviewRecipeByShelfChange(emptyMap())
        onExpandedCollectionChange(bookTitle)
    }

    val allBooksByKey = groupedBooks.associateBy { it.key.trim().lowercase(Locale.US) }

    // --- Filtered Poster View (Meals first, then Recipes) ---
    if (isFiltering) {
        val searchKey = "_search_shelf"
        val selectedMeal = if (isSelectionMode) null else meals.firstOrNull { it.id == previewMealId }
        val selectedRecipe = if (isSelectionMode) null else recipes.firstOrNull { it.id == previewRecipeByShelf[searchKey] }
        val isShelfFocused = selectedMeal != null || selectedRecipe != null

        item(key = "shelf_search_results") {
            val tokens = LocalThemeTokens.current
    val context = androidx.compose.ui.platform.LocalContext.current
    val localProfile = remember(context) { PrefsInstallIdentityStore(context).loadUserProfile() }
    val activeForkByLineage = remember(context) { com.local.recipebook.data.storage.LocalRecipeStore(context).loadActiveForkByLineage() }
            val rowState = rememberLazyListState()
            val flingBehavior = rememberBoostedFlingBehavior()
            val isRowScrolling = rowState.isScrollInProgress
            val textBoost by animateFloatAsState(
                targetValue = if (isRowScrolling) 1f else 0f,
                animationSpec = tween(durationMillis = if (isRowScrolling) 120 else 450),
                label = "search_text_boost"
            )
            val totalCount = meals.size + recipes.size
            val shelfScale by animateFloatAsState(
                targetValue = if (isShelfFocused) 1.015f else 1f,
                label = "search_shelf_scale"
            )
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .zIndex(if (isShelfFocused) 1f else 0f)
                    .graphicsLayer {
                        scaleX = shelfScale
                        scaleY = shelfScale
                    }
                    .verticalShelfFade(surfaceColor = tokens.surface),
                shape = RectangleShape,
                color = Color.Transparent
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp)
                        .horizontalEdgeFade(edgeColor = tokens.background),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Results",
                            color = tokens.textPrimary.copy(alpha = if (isShelfFocused) 0.90f else 0.68f),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            letterSpacing = 0.2.sp
                        )
                        Text(
                            text = "$totalCount",
                            color = tokens.textSecondary.copy(alpha = if (isShelfFocused) 0.70f else 0.42f),
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Normal
                        )
                    }

                    if (totalCount == 0) {
                        Text(
                            text = "No meals or recipes match those filters.",
                            color = tokens.textSecondary,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp)
                        )
                    } else {
                        LazyRow(
                            state = rowState,
                            flingBehavior = flingBehavior,
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(horizontal = 104.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy((-28).dp),
                            verticalAlignment = Alignment.Bottom
                        ) {
                            items(meals, key = { "sfm_${it.id}" }) { meal ->
                                val itemKey = "sfm_${meal.id}"
                                val isBulkSelected = meal.id in selectedMealIds
                                val isPreviewSelected = !isSelectionMode && selectedMeal?.id == meal.id
                                val itemScale by animateFloatAsState(
                                    targetValue = if (isPreviewSelected) 1.06f else 1f,
                                    label = "search_meal_scale_${meal.id}"
                                )
                                val courseLines = meal.slots.map { slot ->
                                    if (slot.isInlineCourse) slot.inlineTitle
                                    else recipesById[slot.recipeId]?.title ?: "Removed recipe"
                                }
                                val photoPool = meal.slots.mapNotNull { slot ->
                                    if (slot.isInlineCourse) null else recipesById[slot.recipeId]?.imagePath
                                }
                                val totalMinutes = meal.slots.sumOf { slot ->
                                    if (slot.isInlineCourse) 0 else recipesById[slot.recipeId]?.totalMinutes ?: 0
                                }
                                val mealSnapshot = remember(meal, recipesById) {
                                    buildMealNutritionSnapshot(meal, recipesById)
                                }
                                MealPosterCard(
                                    title = meal.name,
                                    courseCount = meal.slots.size,
                                    courseLines = courseLines,
                                    imagePaths = photoPool,
                                    brand = brand,
                                    config = coverArtConfig,
                                    totalMinutes = totalMinutes,
                                    rating = meal.rating,
                                    showRatings = layers.ratingsEnabled,
                                    nutritionSnapshot = mealSnapshot,
                                    showNutrition = layers.nutritionEnabled,
                                    isSelectionMode = isSelectionMode,
                                    isSelected = if (isSelectionMode) isBulkSelected else isPreviewSelected,
                                    isFavorite = layers.ratingsEnabled && meal.isFavorite,
                                    focusAlpha = cardFocusScore(rowState, itemKey, isPreviewSelected),
                                    textBoost = textBoost,
                                    modifier = Modifier
                                        .zIndex(cardDeckZIndex(rowState, itemKey, isPreviewSelected))
                                        .horizontalCardFlow(rowState, itemKey, itemScale),
                                    onClick = {
                                        if (isSelectionMode) onToggleMealSelection(meal.id)
                                        else focusMeal(if (isPreviewSelected) null else meal.id)
                                    },
                                    onLongClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onToggleMealSelection(meal.id)
                                    }
                                )
                            }

                            val collapsedSearchRecipes = collapseRecipeForks(recipes, activeForkByLineage)
                            items(collapsedSearchRecipes, key = { "sfr_${it.first.id}" }) { (recipe, forkCount) ->
                                val itemKey = "sfr_${recipe.id}"
                                val isBulkSelected = recipe.id in selectedRecipeIds
                                val isPreviewSelected = !isSelectionMode && selectedRecipe?.id == recipe.id
                                val itemScale by animateFloatAsState(
                                    targetValue = if (isPreviewSelected) 1.06f else 1f,
                                    label = "search_recipe_scale_${recipe.id}"
                                )
                                val meta = formatRecipePosterMeta(recipe, layers.ratingsEnabled)
                                val prepCookLine = formatRecipePrepCookLine(recipe, layers.ratingsEnabled)
                                val recipeSnapshot = remember(recipe) {
                                    buildRecipeNutritionSnapshot(recipe)
                                }
                                BrandedPosterCard(
                                    title = recipe.title,
                                    categoryLabel = recipe.effectiveCategories.firstOrNull().orEmpty(),
                                    metaLine = meta,
                                    imagePath = recipe.imagePath,
                                    brand = brand,
                                    config = coverArtConfig,
                                    kind = PosterKind.RECIPE,
                                    description = recipe.subtitle,
                                    prepCookLine = prepCookLine,
                                    nutritionSnapshot = recipeSnapshot,
                                    showNutrition = layers.nutritionEnabled,
                                    isSelectionMode = isSelectionMode,
                                    isSelected = if (isSelectionMode) isBulkSelected else isPreviewSelected,
                                    isFavorite = layers.ratingsEnabled && recipe.isFavorite,
                                    rating = if (layers.ratingsEnabled) recipe.rating else 0,
                                    hasActiveTimer = timersByRecipeId[recipe.id].orEmpty().isNotEmpty(),
                                    isHomeOnly = !recipe.shareWithGuests,
                                    houseSigilId = localProfile.houseSigilId,
                                    userSigilId = localProfile.userSigilId,
                                    forkCount = forkCount,
                                    focusAlpha = cardFocusScore(rowState, itemKey, isPreviewSelected),
                                    textBoost = textBoost,
                                    modifier = Modifier
                                        .zIndex(cardDeckZIndex(rowState, itemKey, isPreviewSelected))
                                        .horizontalCardFlow(rowState, itemKey, itemScale),
                                    onClick = {
                                        if (isSelectionMode) onToggleRecipeSelection(recipe.id)
                                        else focusRecipe(searchKey, if (isPreviewSelected) null else recipe.id)
                                    },
                                    onLongClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onToggleRecipeSelection(recipe.id)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
        return
    }

    // 1. Unified Literal Bookshelves (can hold Books/Collections, Meals, and loose Recipes together)
    if (smartShelves.isNotEmpty()) {
        smartShelves.forEachIndexed { index, shelf ->
            val isFirst = index == 0
            val isLast = index == smartShelves.lastIndex
            val shelfKey = "shelf_${shelf.id}"

            val ruleMatchedRecipes = LibraryFilterEngine.filterRecipesForShelf(
                recipes = recipes,
                meals = meals,
                shelf = shelf,
                ratingsEnabled = layers.ratingsEnabled
            )
            val ruleMatchedMeals = LibraryFilterEngine.filterMeals(
                meals = meals,
                recipesById = recipesById,
                includeQuery = shelf.includeQuery,
                excludeQuery = shelf.excludeQuery,
                favoritesOnly = shelf.favoritesOnly,
                ratingsEnabled = layers.ratingsEnabled
            )

            val shelfRecipes = (
                    ruleMatchedRecipes + recipes.filter { it.id in shelf.pinnedRecipeIds }
                    ).distinctBy { it.id }

            val shelfMeals = (
                    ruleMatchedMeals + meals.filter { it.id in shelf.pinnedMealIds }
                    ).distinctBy { it.id }

            val pinnedBooks = shelf.pinnedCollectionTitles
                .mapNotNull { title -> allBooksByKey[title.trim().lowercase(Locale.US)] }
                .map { it.key to it.value }

            val ruleBooks = if (shelf.displayMode == ShelfDisplayMode.COLLECTIONS) {
                shelfRecipes
                    .flatMap { recipe ->
                        recipe.effectiveCategories
                            .ifEmpty { listOf("Uncategorized") }
                            .map { cat -> cat to recipe }
                    }
                    .groupBy({ it.first }, { it.second })
                    .entries
                    .sortedBy { it.key.lowercase(Locale.US) }
                    .map { it.key to it.value }
            } else {
                emptyList()
            }

            val shelfBooks = (pinnedBooks + ruleBooks)
                .distinctBy { it.first.trim().lowercase(Locale.US) }

            val looseRecipes = if (shelf.displayMode == ShelfDisplayMode.COLLECTIONS) {
                recipes.filter { it.id in shelf.pinnedRecipeIds }
            } else {
                shelfRecipes
            }

            val looseMeals = if (shelf.displayMode == ShelfDisplayMode.COLLECTIONS) {
                meals.filter { it.id in shelf.pinnedMealIds }
            } else {
                shelfMeals
            }

            val activeBookEntry = shelfBooks.firstOrNull { it.first == expandedCollectionTitle }
            val selectedMeal = if (isSelectionMode) null else looseMeals.firstOrNull { it.id == previewMealId }
            val selectedRecipe = if (isSelectionMode) null else looseRecipes.firstOrNull { it.id == previewRecipeByShelf[shelfKey] }
            val isShelfFocused = activeBookEntry != null || selectedMeal != null || selectedRecipe != null
            val totalShelfCount = shelfBooks.size + looseMeals.size + looseRecipes.size

            item(key = "shelf_container_${shelf.id}") {
                val tokens = LocalThemeTokens.current
                val context = androidx.compose.ui.platform.LocalContext.current
                val localProfile = remember(context) { PrefsInstallIdentityStore(context).loadUserProfile() }
    val activeForkByLineage = remember(context) { com.local.recipebook.data.storage.LocalRecipeStore(context).loadActiveForkByLineage() }
                val rowState = rememberLazyListState()
                val flingBehavior = rememberBoostedFlingBehavior()
                val isRowScrolling = rowState.isScrollInProgress
                val rowTextBoost by animateFloatAsState(
                    targetValue = if (isRowScrolling) 1f else 0f,
                    animationSpec = tween(durationMillis = if (isRowScrolling) 120 else 450),
                    label = "row_text_boost_${shelf.id}"
                )
                val shelfScale by animateFloatAsState(
                    targetValue = if (isShelfFocused) 1.015f else 1f,
                    label = "shelf_scale_${shelf.id}"
                )
                val headerIconAlpha = if (isShelfFocused) 0.92f else 0.42f
                val headerIcon = if (shelfBooks.isNotEmpty() && looseRecipes.isEmpty() && looseMeals.isEmpty()) {
                    Icons.Rounded.Folder
                } else {
                    Icons.Rounded.Bookmarks
                }

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .zIndex(if (isShelfFocused) 1f else 0f)
                        .graphicsLayer {
                            scaleX = shelfScale
                            scaleY = shelfScale
                        }
                        .verticalShelfFade(surfaceColor = tokens.surface),
                    shape = RectangleShape,
                    color = Color.Transparent
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp)
                            .horizontalEdgeFade(edgeColor = tokens.background),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = headerIcon,
                                    contentDescription = null,
                                    tint = tokens.accent.copy(alpha = headerIconAlpha),
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = shelf.title,
                                    color = tokens.textPrimary.copy(alpha = if (isShelfFocused) 0.90f else 0.68f),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    letterSpacing = 0.2.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                Text(
                                    text = "$totalShelfCount",
                                    color = tokens.textSecondary.copy(alpha = if (isShelfFocused) 0.70f else 0.42f),
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Normal
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { onMoveShelfUp(shelf.id) },
                                    enabled = !isFirst,
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ArrowUpward,
                                        contentDescription = "Move shelf up",
                                        tint = if (!isFirst) tokens.textSecondary.copy(alpha = headerIconAlpha) else tokens.textSecondary.copy(alpha = 0.16f),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { onMoveShelfDown(shelf.id) },
                                    enabled = !isLast,
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ArrowDownward,
                                        contentDescription = "Move shelf down",
                                        tint = if (!isLast) tokens.textSecondary.copy(alpha = headerIconAlpha) else tokens.textSecondary.copy(alpha = 0.16f),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { onEditShelf(shelf) },
                                    modifier = Modifier
                                        .size(28.dp)
                                        .then(
                                            if (shelf.id == "tour_demo_quick_weeknight") {
                                                Modifier.tourTarget(TourTargetId.NEW_SHELF_GEAR_BUTTON)
                                            } else {
                                                Modifier
                                            }
                                        )
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Settings,
                                        contentDescription = "Configure shelf",
                                        tint = tokens.accent.copy(alpha = headerIconAlpha),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { onDeleteShelf(shelf.id) },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Unpin shelf",
                                        tint = tokens.textSecondary.copy(alpha = headerIconAlpha),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }

                        if (totalShelfCount == 0) {
                            Text(
                                text = "Nothing on this shelf yet. Pin books, meals, or recipes using multi-select, or tap ⚙ to add filters.",
                                color = tokens.textSecondary,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(horizontal = 24.dp)
                            )
                        } else {
                            Box(modifier = Modifier.fillMaxWidth()) {
                                LazyRow(
                                    state = rowState,
                                    flingBehavior = flingBehavior,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .zIndex(0f),
                                    contentPadding = PaddingValues(horizontal = 104.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.spacedBy((-28).dp),
                                    verticalAlignment = Alignment.Bottom
                                ) {
                                    items(shelfBooks, key = { "cat_poster_${shelf.id}_${it.first}" }) { (bookTitle, bookRecipes) ->
                                        val itemKey = "cat_poster_${shelf.id}_$bookTitle"
                                        val isCatExpanded = expandedCollectionTitle == bookTitle
                                        val catScale by animateFloatAsState(
                                            targetValue = if (isCatExpanded) 1.06f else 1f,
                                            label = "cat_scale_${shelf.id}_$bookTitle"
                                        )
                                        val coverPath = collectionCovers[bookTitle.trim().lowercase(Locale.US)]
                                        val fallbackPhotos = remember(bookRecipes) {
                                            bookRecipes.mapNotNull { it.imagePath }
                                        }
                                        val timeRangeLabel = remember(bookRecipes) {
                                            val times = bookRecipes.map { it.totalMinutes }.filter { it > 0 }
                                            when {
                                                times.isEmpty() -> null
                                                times.min() == times.max() -> "${times.min()}m"
                                                else -> "${times.min()}m–${times.max()}m"
                                            }
                                        }
                                        val averageRatingLabel = remember(bookRecipes, layers.ratingsEnabled) {
                                            if (!layers.ratingsEnabled) null
                                            else {
                                                val rated = bookRecipes.map { it.rating }.filter { it > 0 }
                                                if (rated.isEmpty()) null
                                                else {
                                                    val avg = rated.average()
                                                    if (avg % 1.0 == 0.0) "★${avg.toInt()}"
                                                    else String.format(Locale.US, "★%.1f", avg)
                                                }
                                            }
                                        }
                                        val previewTitles = remember(bookRecipes) {
                                            bookRecipes.map { it.title }
                                        }
                                        val collectionTags = remember(bookRecipes) {
                                            bookRecipes.flatMap { it.tags }.distinct()
                                        }
                                        CategoryPosterCard(
                                            title = bookTitle,
                                            recipeCount = bookRecipes.size,
                                            coverImagePath = coverPath,
                                            fallbackImagePaths = fallbackPhotos,
                                            recipePreviewTitles = previewTitles,
                                            tags = collectionTags,
                                            timeRangeLabel = timeRangeLabel,
                                            averageRatingLabel = averageRatingLabel,
                                            isExpanded = isCatExpanded,
                                            focusAlpha = cardFocusScore(rowState, itemKey, isCatExpanded),
                                            textBoost = rowTextBoost,
                                            modifier = Modifier
                                                .zIndex(cardDeckZIndex(rowState, itemKey, isCatExpanded))
                                                .horizontalCardFlow(rowState, itemKey, catScale),
                                            onClick = {
                                                focusCollection(if (isCatExpanded) null else bookTitle)
                                            }
                                        )
                                    }

                                    items(looseMeals, key = { "sm_${shelf.id}_${it.id}" }) { meal ->
                                        val itemKey = "sm_${shelf.id}_${meal.id}"
                                        val isBulkSelected = meal.id in selectedMealIds
                                        val isPreviewSelected = !isSelectionMode && selectedMeal?.id == meal.id
                                        val itemScale by animateFloatAsState(
                                            targetValue = if (isPreviewSelected) 1.06f else 1f,
                                            label = "meal_scale_${shelf.id}_${meal.id}"
                                        )
                                        val courseLines = meal.slots.map { slot ->
                                            if (slot.isInlineCourse) slot.inlineTitle
                                            else recipesById[slot.recipeId]?.title ?: "Removed recipe"
                                        }
                                        val photoPool = meal.slots.mapNotNull { slot ->
                                            if (slot.isInlineCourse) null else recipesById[slot.recipeId]?.imagePath
                                        }
                                        val totalMinutes = meal.slots.sumOf { slot ->
                                            if (slot.isInlineCourse) 0 else recipesById[slot.recipeId]?.totalMinutes ?: 0
                                        }
                                        val mealSnapshot = remember(meal, recipesById) {
                                            buildMealNutritionSnapshot(meal, recipesById)
                                        }
                                        MealPosterCard(
                                            title = meal.name,
                                            courseCount = meal.slots.size,
                                            courseLines = courseLines,
                                            imagePaths = photoPool,
                                            brand = brand,
                                            config = coverArtConfig,
                                            totalMinutes = totalMinutes,
                                            rating = meal.rating,
                                            showRatings = layers.ratingsEnabled,
                                            nutritionSnapshot = mealSnapshot,
                                            showNutrition = layers.nutritionEnabled,
                                            isSelectionMode = isSelectionMode,
                                            isSelected = if (isSelectionMode) isBulkSelected else isPreviewSelected,
                                            isFavorite = layers.ratingsEnabled && meal.isFavorite,
                                            focusAlpha = cardFocusScore(rowState, itemKey, isPreviewSelected),
                                            textBoost = rowTextBoost,
                                            modifier = Modifier
                                                .zIndex(cardDeckZIndex(rowState, itemKey, isPreviewSelected))
                                                .horizontalCardFlow(rowState, itemKey, itemScale),
                                            onClick = {
                                                if (isSelectionMode) onToggleMealSelection(meal.id)
                                                else focusMeal(if (isPreviewSelected) null else meal.id)
                                            },
                                            onLongClick = {
                                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                onToggleMealSelection(meal.id)
                                            }
                                        )
                                    }

                                    val collapsedLooseRecipes = collapseRecipeForks(looseRecipes, activeForkByLineage)
                                    items(collapsedLooseRecipes, key = { "sr_${shelf.id}_${it.first.id}" }) { (recipe, forkCount) ->
                                        val itemKey = "sr_${shelf.id}_${recipe.id}"
                                        val isBulkSelected = recipe.id in selectedRecipeIds
                                        val isPreviewSelected = !isSelectionMode && selectedRecipe?.id == recipe.id
                                        val itemScale by animateFloatAsState(
                                            targetValue = if (isPreviewSelected) 1.06f else 1f,
                                            label = "recipe_scale_${shelf.id}_${recipe.id}"
                                        )
                                        val meta = formatRecipePosterMeta(recipe, layers.ratingsEnabled)
                                        val prepCookLine = formatRecipePrepCookLine(recipe, layers.ratingsEnabled)
                                        val recipeSnapshot = remember(recipe) {
                                            buildRecipeNutritionSnapshot(recipe)
                                        }
                                        BrandedPosterCard(
                                            title = recipe.title,
                                            categoryLabel = "",
                                            metaLine = meta,
                                            imagePath = recipe.imagePath,
                                            brand = brand,
                                            config = coverArtConfig,
                                            kind = PosterKind.RECIPE,
                                            description = recipe.subtitle,
                                            prepCookLine = prepCookLine,
                                            nutritionSnapshot = recipeSnapshot,
                                            showNutrition = layers.nutritionEnabled,
                                            isSelectionMode = isSelectionMode,
                                            isSelected = if (isSelectionMode) isBulkSelected else isPreviewSelected,
                                            isFavorite = layers.ratingsEnabled && recipe.isFavorite,
                                            rating = if (layers.ratingsEnabled) recipe.rating else 0,
                                            hasActiveTimer = timersByRecipeId[recipe.id].orEmpty().isNotEmpty(),
                                    isHomeOnly = !recipe.shareWithGuests,
                                    houseSigilId = localProfile.houseSigilId,
                                    userSigilId = localProfile.userSigilId,
                                    forkCount = forkCount,
                                            focusAlpha = cardFocusScore(rowState, itemKey, isPreviewSelected),
                                            textBoost = rowTextBoost,
                                            modifier = Modifier
                                                .zIndex(cardDeckZIndex(rowState, itemKey, isPreviewSelected))
                                                .horizontalCardFlow(rowState, itemKey, itemScale),
                                            onClick = {
                                                if (isSelectionMode) onToggleRecipeSelection(recipe.id)
                                                else focusRecipe(shelfKey, if (isPreviewSelected) null else recipe.id)
                                            },
                                            onLongClick = {
                                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                onToggleRecipeSelection(recipe.id)
                                            }
                                        )
                                    }
                                }

                                if (activeBookEntry != null) {
                                    val bookTitle = activeBookEntry.first
                                    val bookRecipes = activeBookEntry.second
                                    val expandedRowState = rememberLazyListState()
                                    val expandedFlingBehavior = rememberBoostedFlingBehavior()
                                    val isExpandedScrolling = expandedRowState.isScrollInProgress
                                    val expandedTextBoost by animateFloatAsState(
                                        targetValue = if (isExpandedScrolling) 1f else 0f,
                                        animationSpec = tween(durationMillis = if (isExpandedScrolling) 120 else 450),
                                        label = "expanded_text_boost_${shelf.id}_$bookTitle"
                                    )
                                    val colShelfKey = "col_${shelf.id}_$bookTitle"
                                    val coverPath = collectionCovers[bookTitle.trim().lowercase(Locale.US)]
                                    val activeColRecipe = if (isSelectionMode) null else bookRecipes.firstOrNull { it.id == previewRecipeByShelf[colShelfKey] }
                                    val allInBookSelected = bookRecipes.isNotEmpty() && bookRecipes.all { it.id in selectedRecipeIds }
                                    val coverBitmap = remember(coverPath) {
                                        if (!coverPath.isNullOrBlank() && File(coverPath).exists()) {
                                            runCatching { BitmapFactory.decodeFile(coverPath)?.asImageBitmap() }.getOrNull()
                                        } else {
                                            null
                                        }
                                    }

                                    Surface(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 112.dp, start = 16.dp, end = 16.dp, bottom = 6.dp)
                                            .zIndex(2f),
                                        shape = RoundedCornerShape(18.dp),
                                        color = tokens.surfaceElevated,
                                        shadowElevation = 12.dp,
                                        border = BorderStroke(
                                            width = 1.5.dp,
                                            color = tokens.accent.copy(alpha = 0.65f)
                                        )
                                    ) {
                                        Box(modifier = Modifier.fillMaxWidth()) {
                                            if (coverBitmap != null) {
                                                Image(
                                                    bitmap = coverBitmap,
                                                    contentDescription = null,
                                                    contentScale = ContentScale.Crop,
                                                    alpha = 0.28f,
                                                    modifier = Modifier.matchParentSize()
                                                )
                                                Box(
                                                    modifier = Modifier
                                                        .matchParentSize()
                                                        .background(
                                                            Brush.verticalGradient(
                                                                colors = listOf(
                                                                    tokens.background.copy(alpha = 0.52f),
                                                                    tokens.background.copy(alpha = 0.80f),
                                                                    tokens.background.copy(alpha = 0.94f)
                                                                )
                                                            )
                                                        )
                                                )
                                            }

                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(vertical = 12.dp),
                                                verticalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(horizontal = 12.dp),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                        modifier = Modifier.weight(1f)
                                                    ) {
                                                        Text(
                                                            text = bookTitle,
                                                            color = tokens.textPrimary.copy(alpha = 0.90f),
                                                            fontSize = 14.sp,
                                                            fontWeight = FontWeight.SemiBold,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                            modifier = Modifier.weight(1f, fill = false)
                                                        )
                                                        Text(
                                                            text = "${bookRecipes.size}",
                                                            color = tokens.textSecondary.copy(alpha = 0.65f),
                                                            fontSize = 12.sp,
                                                            fontWeight = FontWeight.Normal
                                                        )
                                                    }
                                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                                        if (isSelectionMode) {
                                                            TextButton(
                                                                onClick = { onToggleCategorySelection(bookRecipes) },
                                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                                                modifier = Modifier.height(28.dp)
                                                            ) {
                                                                Text(
                                                                    text = if (allInBookSelected) "Deselect All" else "Select All",
                                                                    color = tokens.accent,
                                                                    fontSize = 11.sp,
                                                                    fontWeight = FontWeight.SemiBold
                                                                )
                                                            }
                                                        } else {
                                                            TextButton(
                                                                onClick = { onRequestCollectionCover(bookTitle) },
                                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                                                modifier = Modifier.height(28.dp)
                                                            ) {
                                                                Text(
                                                                    text = if (coverPath != null) "Cover" else "+ Cover",
                                                                    color = tokens.accent,
                                                                    fontSize = 11.sp,
                                                                    fontWeight = FontWeight.SemiBold
                                                                )
                                                            }
                                                        }
                                                        IconButton(
                                                            onClick = { focusCollection(null) },
                                                            modifier = Modifier.size(28.dp)
                                                        ) {
                                                            Icon(
                                                                imageVector = Icons.Rounded.Close,
                                                                contentDescription = "Collapse collection",
                                                                tint = tokens.textSecondary,
                                                                modifier = Modifier.size(16.dp)
                                                            )
                                                        }
                                                    }
                                                }

                                                LazyRow(
                                                    state = expandedRowState,
                                                    flingBehavior = expandedFlingBehavior,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .horizontalEdgeFade(edgeColor = tokens.surfaceElevated, fadeWidth = 20.dp),
                                                    contentPadding = PaddingValues(horizontal = 104.dp, vertical = 10.dp),
                                                    horizontalArrangement = Arrangement.spacedBy((-28).dp)
                                                ) {
                                                    val collapsedBookRecipes = collapseRecipeForks(bookRecipes, activeForkByLineage)
                                                    items(collapsedBookRecipes, key = { "sc_${shelf.id}_${bookTitle}_${it.first.id}" }) { (recipe, forkCount) ->
                                                        val itemKey = "sc_${shelf.id}_${bookTitle}_${recipe.id}"
                                                        val isBulkSelected = recipe.id in selectedRecipeIds
                                                        val isPreviewSelected = !isSelectionMode && activeColRecipe?.id == recipe.id
                                                        val itemScale by animateFloatAsState(
                                                            targetValue = if (isPreviewSelected) 1.06f else 1f,
                                                            label = "col_recipe_scale_${shelf.id}_${bookTitle}_${recipe.id}"
                                                        )
                                                        val meta = formatRecipePosterMeta(recipe, layers.ratingsEnabled)
                                                        val prepCookLine = formatRecipePrepCookLine(recipe, layers.ratingsEnabled)
                                                        val recipeSnapshot = remember(recipe) {
                                                            buildRecipeNutritionSnapshot(recipe)
                                                        }
                                                        BrandedPosterCard(
                                                            title = recipe.title,
                                                            categoryLabel = "",
                                                            metaLine = meta,
                                                            imagePath = recipe.imagePath,
                                                            brand = brand,
                                                            config = coverArtConfig,
                                                            kind = PosterKind.RECIPE,
                                                            description = recipe.subtitle,
                                                            prepCookLine = prepCookLine,
                                                            nutritionSnapshot = recipeSnapshot,
                                                            showNutrition = layers.nutritionEnabled,
                                                            isSelectionMode = isSelectionMode,
                                                            isSelected = if (isSelectionMode) isBulkSelected else isPreviewSelected,
                                                            isFavorite = layers.ratingsEnabled && recipe.isFavorite,
                                                            rating = if (layers.ratingsEnabled) recipe.rating else 0,
                                                            hasActiveTimer = timersByRecipeId[recipe.id].orEmpty().isNotEmpty(),
                                    isHomeOnly = !recipe.shareWithGuests,
                                    houseSigilId = localProfile.houseSigilId,
                                    userSigilId = localProfile.userSigilId,
                                    forkCount = forkCount,
                                                            focusAlpha = cardFocusScore(expandedRowState, itemKey, isPreviewSelected),
                                                            textBoost = expandedTextBoost,
                                                            modifier = Modifier
                                                                .zIndex(cardDeckZIndex(expandedRowState, itemKey, isPreviewSelected))
                                                                .horizontalCardFlow(expandedRowState, itemKey, itemScale),
                                                            onClick = {
                                                                if (isSelectionMode) onToggleRecipeSelection(recipe.id)
                                                                else focusRecipe(colShelfKey, if (isPreviewSelected) null else recipe.id)
                                                            },
                                                            onLongClick = {
                                                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                                onToggleRecipeSelection(recipe.id)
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
                    }
                }
            }
        }
    }

    // 2. Add Custom Shelf CTA Footer (Editorial Hairline)
    item(key = "add_custom_shelf_footer") {
        val tokens = LocalThemeTokens.current
        val lineColor = tokens.accent.copy(alpha = 0.16f)

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(1.dp)
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(Color.Transparent, lineColor)
                        )
                    )
            )
            Surface(
                onClick = onOpenNewShelfDialog,
                color = Color.Transparent,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.tourTarget(TourTargetId.ADD_SHELF_BUTTON)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.BookmarkAdd,
                        contentDescription = null,
                        tint = tokens.accent.copy(alpha = 0.48f),
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "Add custom shelf",
                        color = tokens.textSecondary.copy(alpha = 0.58f),
                        fontWeight = FontWeight.Medium,
                        fontSize = 11.sp,
                        letterSpacing = 0.4.sp
                    )
                }
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(1.dp)
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(lineColor, Color.Transparent)
                        )
                    )
            )
        }
    }
}

internal fun recipeLineageRootId(recipe: Recipe): String =
    recipe.provenance?.forkedFromBaseId?.takeIf { it.isNotBlank() }
        ?: recipe.provenance?.baseId?.takeIf { it.isNotBlank() }
        ?: recipe.id

internal fun collapseRecipeForks(
    recipes: List<Recipe>,
    activeForkByLineage: Map<String, String>
): List<Pair<Recipe, Int>> {
    if (recipes.isEmpty()) return emptyList()
    return recipes
        .groupBy { recipeLineageRootId(it) }
        .values
        .map { group ->
            if (group.size == 1) {
                group.first() to 1
            } else {
                val rootId = recipeLineageRootId(group.first())
                val preferredId = activeForkByLineage[rootId]
                val active = group.firstOrNull { it.id == preferredId }
                    ?: group.maxByOrNull { it.updatedAtEpochMs }
                    ?: group.first()
                active to group.size
            }
        }
}
