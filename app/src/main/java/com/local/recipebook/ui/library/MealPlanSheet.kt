/*
 * FILE MAP
 * - MealPlanSheet: in-app wispy branded overlay (BrandedOverlayFrame)
 *   so GlobalPulloutActionTab stays visible and tappable on top
 * - Calendar strip stays visible across all 3 tabs (no UI jump on Surprise Me)
 * - Side-rail Cart shortcut (initialExpandRunningList) opens Add Running List Item right over Groceries
 */
package com.local.recipebook.ui.library

import android.app.TimePickerDialog
import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalOverscrollFactory
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.local.recipebook.core.branding.BrandSkin
import com.local.recipebook.core.modal.TourTargetId
import com.local.recipebook.core.theme.LocalThemeTokens
import com.local.recipebook.ui.tour.tourTarget
import com.local.recipebook.data.schema.Meal
import com.local.recipebook.data.schema.Recipe
import com.local.recipebook.data.storage.OngoingGroceryItem
import com.local.recipebook.ui.shared.BrandedOverlayFrame
import com.local.recipebook.ui.shared.NutritionDetailDialog
import com.local.recipebook.ui.shared.NutritionSnapshot
import com.local.recipebook.ui.shared.LocalOverlayChrome
import com.local.recipebook.ui.shared.OverlayChrome
import java.text.DecimalFormat
import java.time.LocalDate
import java.time.LocalTime
import kotlin.random.Random

private val ConsumeNestedScrollConnection = object : NestedScrollConnection {
    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset = available
    override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity = available
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun MealPlanSheet(
    recipes: List<Recipe>,
    meals: List<Meal> = emptyList(),
    mealPlan: Map<String, List<String>>,
    mealReadyTimes: Map<String, String> = emptyMap(),
    ongoingGroceryItems: List<OngoingGroceryItem> = emptyList(),
    brand: BrandSkin = BrandSkin(),
    nutritionEnabled: Boolean,
    ratingsEnabled: Boolean = true,
    includeNotesInCalendar: Boolean = false,
    redactPrivateNotes: Boolean = true,
    checkedGroceryKeys: Set<String>? = null,
    initialTab: Int = 0,
    initialExpandRunningList: Boolean = false,
    onUpdateCheckedGroceryKeys: ((Set<String>) -> Unit)? = null,
    onUpdateMealPlan: (Map<String, List<String>>) -> Unit,
    onUpdateMealReadyTimes: (Map<String, String>) -> Unit = {},
    onUpdateOngoingGroceryItems: (List<OngoingGroceryItem>) -> Unit = {},
    onSelectRecipe: (Recipe) -> Unit,
    onCookMeal: (Meal, String?) -> Unit = { _, _ -> },
    onUpdateMeal: (Meal) -> Unit = {},
    onPromoteMealToLibrary: (mealId: String, newName: String) -> Unit = { _, _ -> },
    onDismiss: () -> Unit
) {
    val tokens = LocalThemeTokens.current
    val context = LocalContext.current
    val qtyFormat = remember { DecimalFormat("#.##") }

    val today = remember { LocalDate.now() }
    val todayKey = remember(today) { today.format(MP_ISO_DATE_FMT) }
    var weekOffset by remember { mutableIntStateOf(0) }
    val visibleDates = remember(today, weekOffset) {
        val start = today.plusDays(weekOffset * 7L)
        (0..6).map { start.plusDays(it.toLong()) }
    }
    val visibleDateKeys = remember(visibleDates) { visibleDates.map { it.format(MP_ISO_DATE_FMT) } }
    val rangeLabel = remember(visibleDates) {
        "${visibleDates.first().format(MP_RANGE_FMT)} – ${visibleDates.last().format(MP_RANGE_FMT)}"
    }

    var selectedGroceryDateKeys by remember(weekOffset) { mutableStateOf(setOf<String>()) }
    var includeOngoingInGroceries by remember { mutableStateOf(false) }
    var isRunningListExpanded by remember(initialExpandRunningList) { mutableStateOf(initialExpandRunningList) }
    var showOngoingEditorDialog by remember(initialExpandRunningList) { mutableStateOf(initialExpandRunningList) }
    var editingOngoingItem by remember(initialExpandRunningList) { mutableStateOf<OngoingGroceryItem?>(null) }

    var addingSideToMeal by remember { mutableStateOf<Meal?>(null) }
    var promotingMeal by remember { mutableStateOf<Meal?>(null) }
    var inspectedNutrition by remember { mutableStateOf<NutritionSnapshot?>(null) }
    var pendingDelete by remember { mutableStateOf<PendingDeleteAction?>(null) }

    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab) }
    var pickingForDateKey by remember { mutableStateOf<String?>(null) }
    var groceryModalDateKey by remember { mutableStateOf<String?>(null) }
    var showClearWeekConfirm by remember { mutableStateOf(false) }
    var localCheckedGroceries by remember { mutableStateOf(setOf<String>()) }
    val checkedGroceries = checkedGroceryKeys ?: localCheckedGroceries
    fun updateCheckedGroceries(next: Set<String>) {
        if (onUpdateCheckedGroceryKeys != null) onUpdateCheckedGroceryKeys(next) else localCheckedGroceries = next
    }

    var groceryQrBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var expandedDayKeys by remember(weekOffset) {
        mutableStateOf(if (todayKey in visibleDateKeys) setOf(todayKey) else emptySet())
    }
    var expandedMealCards by remember { mutableStateOf(setOf<String>()) }
    var expandedCoursePeeks by remember { mutableStateOf(setOf<String>()) }
    var activeServingPillKey by remember { mutableStateOf<String?>(null) }

    var timeFilter by remember { mutableStateOf(MealPlanTimeFilter.ANY) }
    var collectionFilter by remember { mutableStateOf("All") }
    var favoritesOnly by remember { mutableStateOf(false) }
    var pantryKeyword by remember { mutableStateOf("") }
    var suggestedRecipe by remember { mutableStateOf<Recipe?>(null) }
    var suggestionNote by remember { mutableStateOf<String?>(null) }

    val recipesById = remember(recipes) { recipes.associateBy { it.id } }
    val mealsById = remember(meals) { meals.associateBy { it.id } }
    val savedMeals = remember(meals) { meals.filter { it.isSavedToLibrary } }

    fun openReadyTimePicker(cardKey: String, currentIso: String?) {
        val existing = currentIso?.let { runCatching { LocalTime.parse(it, MP_ISO_TIME_FMT) }.getOrNull() }
        val seed = existing ?: LocalTime.of(18, 30)
        TimePickerDialog(
            context,
            { _, hour, minute ->
                val formatted = LocalTime.of(hour, minute).format(MP_ISO_TIME_FMT)
                onUpdateMealReadyTimes(mealReadyTimes + (cardKey to formatted))
            },
            seed.hour,
            seed.minute,
            false
        ).show()
    }

    val flattenedMealPlan = remember(mealPlan, mealsById, recipesById) {
        mealPlan.mapValues { (_, ids) ->
            ids.flatMap { id ->
                val meal = mealsById[id]
                when {
                    meal != null -> meal.slots.mapNotNull { slot ->
                        slot.recipeId.takeIf { it.isNotBlank() && it in recipesById }
                    }
                    id in recipesById -> listOf(id)
                    else -> emptyList()
                }
            }
        }
    }

    val activeGroceryDateKeys = remember(visibleDateKeys, selectedGroceryDateKeys) {
        if (selectedGroceryDateKeys.isEmpty()) visibleDateKeys else visibleDateKeys.filter { it in selectedGroceryDateKeys }
    }
    val groceryScopeLabel = remember(selectedGroceryDateKeys, activeGroceryDateKeys, rangeLabel, includeOngoingInGroceries) {
        val base = if (selectedGroceryDateKeys.isEmpty()) rangeLabel
        else activeGroceryDateKeys.joinToString(", ") { formatMealPlanDateLabel(it, isShortChip = true) }
        if (includeOngoingInGroceries && ongoingGroceryItems.isNotEmpty()) "$base + Running List" else base
    }
    val visibleFlattenedPlan = remember(flattenedMealPlan, activeGroceryDateKeys) {
        activeGroceryDateKeys.associateWith { key -> flattenedMealPlan[key].orEmpty() }.filterValues { it.isNotEmpty() }
    }
    val groupedGroceries = remember(visibleFlattenedPlan, recipes, ongoingGroceryItems, includeOngoingInGroceries) {
        buildGroupedMealPlanGroceries(visibleFlattenedPlan, recipes, ongoingGroceryItems, includeOngoingInGroceries)
    }
    val totalGroceryCount = remember(groupedGroceries) { groupedGroceries.values.sumOf { it.size } }

    fun pickWeightedRandomRecipe() {
        if (recipes.isEmpty()) {
            suggestedRecipe = null
            suggestionNote = "Add or import a few recipes first so Meal Roulette can pick from your library!"
            return
        }
        val kw = pantryKeyword.trim().lowercase()
        val strictMatches = recipes.filter { rec ->
            val totalMins = rec.effectivePrepMinutes + rec.effectiveCookMinutes
            val okTime = timeFilter.maxMinutes == null || totalMins <= timeFilter.maxMinutes!!
            val okBook = collectionFilter == "All" || rec.effectiveCategories.any { it == collectionFilter }
            val okFav = !ratingsEnabled || !favoritesOnly || rec.isFavorite
            val okPantry = kw.isEmpty() ||
                    rec.title.lowercase().contains(kw) ||
                    rec.tags.any { it.lowercase().contains(kw) } ||
                    rec.ingredients.any { it.name.lowercase().contains(kw) }
            okTime && okBook && okFav && okPantry
        }
        val pool = if (strictMatches.isNotEmpty()) {
            suggestionNote = if (strictMatches.size == 1) "1 exact match in your library" else "Picked from ${strictMatches.size} matching recipes"
            strictMatches
        } else {
            suggestionNote = "No exact match for all filters — closest pick from your library:"
            recipes.filter { (!ratingsEnabled || !favoritesOnly || it.isFavorite) }.ifEmpty { recipes }
        }
        val candidates = if (pool.size > 1 && suggestedRecipe != null) {
            pool.filterNot { it.id == suggestedRecipe?.id }.ifEmpty { pool }
        } else pool
        val weightedPool = buildList {
            candidates.forEach { rec ->
                val weight = if (!ratingsEnabled) 1 else {
                    val base = when (rec.rating) { 5 -> 5; 4 -> 4; 3, 0 -> 2; else -> 1 }
                    if (rec.isFavorite) base + 2 else base
                }
                repeat(weight.coerceAtLeast(1)) { add(rec) }
            }
        }
        suggestedRecipe = weightedPool[Random.nextInt(weightedPool.size)]
    }

    LaunchedEffect(selectedTab, recipes.size) {
        if (selectedTab == 2 && suggestedRecipe == null && recipes.isNotEmpty()) pickWeightedRandomRecipe()
    }

    BrandedOverlayFrame(
        brand = brand,
        onDismiss = onDismiss
    ) {
        CompositionLocalProvider(LocalOverscrollFactory provides null) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { activeServingPillKey = null }
                    .nestedScroll(ConsumeNestedScrollConnection)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Meal Planner",
                        color = tokens.textPrimary.copy(alpha = 0.92f),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 0.2.sp
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (selectedTab == 0 && visibleDateKeys.any { mealPlan[it].orEmpty().isNotEmpty() }) {
                            TextButton(
                                onClick = { showClearWeekConfirm = true },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                modifier = Modifier.height(30.dp)
                            ) {
                                Text(
                                    "Clear Week",
                                    color = tokens.textSecondary.copy(alpha = 0.72f),
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                        IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                            Icon(
                                Icons.Rounded.Close,
                                "Close meal planner",
                                tint = tokens.textSecondary.copy(alpha = 0.72f)
                            )
                        }
                    }
                }

                // Calendar strip stays visible across all 3 tabs to prevent UI jumping
                val chrome = LocalOverlayChrome.current
                val cardBorderAlpha = (chrome.hairlineBorderAlpha * 0.68f).coerceIn(0f, 1f)
                Surface(
                    color = tokens.surface.copy(alpha = (chrome.itemFillAlpha + 0.23f).coerceIn(0f, 1f)),
                    shape = RoundedCornerShape((chrome.cornerRadiusDp * 0.55f).coerceIn(4f, 18f).dp),
                    border = if (cardBorderAlpha > 0f) BorderStroke(
                        OverlayChrome.InnerBorderWidth,
                        tokens.accent.copy(alpha = cardBorderAlpha)
                    ) else null,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { weekOffset-- }, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Rounded.ChevronLeft, "Previous 7 days", tint = tokens.accent.copy(alpha = 0.85f))
                        }
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.clickable { weekOffset = 0 }
                        ) {
                            Text(
                                rangeLabel,
                                color = tokens.textPrimary.copy(alpha = 0.90f),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium
                            )
                            if (weekOffset != 0) {
                                Text("Tap to jump to Today", color = tokens.accent.copy(alpha = 0.80f), fontSize = 10.sp)
                            }
                        }
                        IconButton(onClick = { weekOffset++ }, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Rounded.ChevronRight, "Next 7 days", tint = tokens.accent.copy(alpha = 0.85f))
                        }
                    }
                }

                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        modifier = Modifier.tourTarget(TourTargetId.PLANNER_TAB_PLAN),
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 3)
                    ) { Text("7-Day Plan", fontSize = 12.sp) }
                    SegmentedButton(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        modifier = Modifier.tourTarget(TourTargetId.PLANNER_TAB_GROCERIES),
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 3)
                    ) { Text("Groceries ($totalGroceryCount)", fontSize = 12.sp) }
                    SegmentedButton(
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
                        modifier = Modifier.tourTarget(TourTargetId.PLANNER_TAB_SURPRISE),
                        shape = SegmentedButtonDefaults.itemShape(index = 2, count = 3)
                    ) { Text("Surprise Me", fontSize = 12.sp) }
                }

                when (selectedTab) {
                    0 -> MealPlanPlanTab(
                        visibleDates = visibleDates,
                        today = today,
                        mealPlan = mealPlan,
                        flattenedMealPlan = flattenedMealPlan,
                        mealsById = mealsById,
                        recipesById = recipesById,
                        mealReadyTimes = mealReadyTimes,
                        nutritionEnabled = nutritionEnabled,
                        expandedDayKeys = expandedDayKeys,
                        expandedMealCards = expandedMealCards,
                        expandedCoursePeeks = expandedCoursePeeks,
                        activeServingPillKey = activeServingPillKey,
                        onExpandedDayKeysChange = { expandedDayKeys = it },
                        onExpandedMealCardsChange = { expandedMealCards = it },
                        onExpandedCoursePeeksChange = { expandedCoursePeeks = it },
                        onActiveServingPillKeyChange = { activeServingPillKey = it },
                        onInspectNutrition = { inspectedNutrition = it },
                        onExportDayToCalendar = { date, dateKey, entryIds ->
                            exportMealPlanDayToCalendar(
                                context = context,
                                date = date,
                                dateKey = dateKey,
                                dayEntryIds = entryIds,
                                mealsById = mealsById,
                                recipesById = recipesById,
                                recipes = recipes,
                                flattenedMealPlan = flattenedMealPlan,
                                mealReadyTimes = mealReadyTimes,
                                checkedGroceries = checkedGroceries,
                                brand = brand,
                                includeNotesInCalendar = includeNotesInCalendar,
                                redactPrivateNotes = redactPrivateNotes
                            )
                        },
                        onOpenDayGroceries = { groceryModalDateKey = it },
                        onPickForDay = { pickingForDateKey = it },
                        onOpenReadyTimePicker = ::openReadyTimePicker,
                        onClearReadyTime = { onUpdateMealReadyTimes(mealReadyTimes - it) },
                        onUpdateMeal = onUpdateMeal,
                        onUpdateMealPlan = onUpdateMealPlan,
                        onUpdateMealReadyTimes = onUpdateMealReadyTimes,
                        onRequestDelete = { pendingDelete = it },
                        onAddSideToMeal = { addingSideToMeal = it },
                        onPromoteMeal = { promotingMeal = it },
                        onCookMeal = { meal, readyIso -> onDismiss(); onCookMeal(meal, readyIso) },
                        onSelectRecipe = { onDismiss(); onSelectRecipe(it) },
                        modifier = Modifier.weight(1f)
                    )
                    1 -> MealPlanGroceriesTab(
                        visibleDates = visibleDates,
                        rangeLabel = rangeLabel,
                        selectedGroceryDateKeys = selectedGroceryDateKeys,
                        flattenedMealPlan = flattenedMealPlan,
                        ongoingGroceryItems = ongoingGroceryItems,
                        includeOngoingInGroceries = includeOngoingInGroceries,
                        isRunningListExpanded = isRunningListExpanded,
                        groupedGroceries = groupedGroceries,
                        groceryScopeLabel = groceryScopeLabel,
                        checkedGroceries = checkedGroceries,
                        brand = brand,
                        qtyFormat = qtyFormat,
                        onSelectedGroceryDateKeysChange = { selectedGroceryDateKeys = it },
                        onToggleRunningListExpanded = { isRunningListExpanded = !isRunningListExpanded },
                        onIncludeOngoingChange = { enabled ->
                            includeOngoingInGroceries = enabled
                            if (enabled) isRunningListExpanded = true
                        },
                        onAddRunningListItem = { editingOngoingItem = null; showOngoingEditorDialog = true },
                        onEditRunningListItem = { editingOngoingItem = it; showOngoingEditorDialog = true },
                        onUpdateOngoingGroceryItems = onUpdateOngoingGroceryItems,
                        onUpdateCheckedGroceries = ::updateCheckedGroceries,
                        onRequestDelete = { pendingDelete = it },
                        onQrGenerated = { groceryQrBitmap = it },
                        modifier = Modifier.weight(1f)
                    )
                    2 -> MealPlanSurpriseTab(
                        recipes = recipes,
                        visibleDates = visibleDates,
                        mealPlan = mealPlan,
                        nutritionEnabled = nutritionEnabled,
                        ratingsEnabled = ratingsEnabled,
                        timeFilter = timeFilter,
                        collectionFilter = collectionFilter,
                        favoritesOnly = favoritesOnly,
                        pantryKeyword = pantryKeyword,
                        suggestedRecipe = suggestedRecipe,
                        suggestionNote = suggestionNote,
                        onTimeFilterChange = { timeFilter = it },
                        onCollectionFilterChange = { collectionFilter = it },
                        onFavoritesOnlyChange = { favoritesOnly = it },
                        onPantryKeywordChange = { pantryKeyword = it },
                        onSpin = ::pickWeightedRandomRecipe,
                        onInspectNutrition = { inspectedNutrition = it },
                        onSelectRecipe = { onDismiss(); onSelectRecipe(it) },
                        onUpdateMeal = onUpdateMeal,
                        onUpdateMealPlan = onUpdateMealPlan,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }

    inspectedNutrition?.let { NutritionDetailDialog(rootSnapshot = it, onDismiss = { inspectedNutrition = null }) }
    pendingDelete?.let { MealPlanDeleteConfirmDialog(action = it, onDismiss = { pendingDelete = null }) }
    addingSideToMeal?.let { MealPlanAddSideDialog(it, recipes, onUpdateMeal) { addingSideToMeal = null } }
    promotingMeal?.let { MealPlanPromoteDialog(it, recipesById, onPromoteMealToLibrary) { promotingMeal = null } }
    if (showOngoingEditorDialog) {
        MealPlanRunningListEditorDialog(
            existing = editingOngoingItem,
            ongoingGroceryItems = ongoingGroceryItems,
            checkedGroceries = checkedGroceries,
            onUpdateOngoingGroceryItems = onUpdateOngoingGroceryItems,
            onUpdateCheckedGroceries = ::updateCheckedGroceries,
            onRequestDelete = { pendingDelete = it },
            onDismiss = { showOngoingEditorDialog = false }
        )
    }
    if (showClearWeekConfirm) {
        MealPlanClearWeekDialog(
            rangeLabel = rangeLabel,
            visibleDateKeys = visibleDateKeys,
            mealPlan = mealPlan,
            mealReadyTimes = mealReadyTimes,
            onUpdateMealPlan = onUpdateMealPlan,
            onUpdateMealReadyTimes = onUpdateMealReadyTimes,
            onDismiss = { showClearWeekConfirm = false }
        )
    }
    groceryModalDateKey?.let { dateKey ->
        MealPlanDayGroceryDialog(
            dateKey = dateKey,
            flattenedMealPlan = flattenedMealPlan,
            recipes = recipes,
            checkedGroceries = checkedGroceries,
            brand = brand,
            qtyFormat = qtyFormat,
            onUpdateCheckedGroceries = ::updateCheckedGroceries,
            onQrGenerated = { groceryQrBitmap = it },
            onDismiss = { groceryModalDateKey = null }
        )
    }
    groceryQrBitmap?.let { MealPlanGroceryQrDialog(it, brand) { groceryQrBitmap = null } }
    pickingForDateKey?.let { targetDateKey ->
        MealPlanDayPickerDialog(
            targetDateKey = targetDateKey,
            savedMeals = savedMeals,
            recipes = recipes,
            recipesById = recipesById,
            mealPlan = mealPlan,
            nutritionEnabled = nutritionEnabled,
            onUpdateMeal = onUpdateMeal,
            onUpdateMealPlan = onUpdateMealPlan,
            onDismiss = { pickingForDateKey = null }
        )
    }
}