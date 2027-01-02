/*
 * FILE MAP
 * - Shared date/time formatters & internal models (PendingDeleteAction, TimeFilter)
 * - Nutrition snapshot builders, meal duration calculator, grocery grouping helper
 * - exportDayToCalendar: calendar egress with default-safe includeNotes / redactPrivateNotes gating
 */
package com.local.recipebook.ui.library

import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.provider.CalendarContract
import com.local.recipebook.data.storage.LocalRecipeStore
import com.local.recipebook.core.branding.BrandSkin
import com.local.recipebook.data.schema.Meal
import com.local.recipebook.data.schema.Recipe
import com.local.recipebook.data.storage.OngoingGroceryItem
import com.local.recipebook.domain.grocery.GroceryAisleClassifier
import com.local.recipebook.domain.grocery.GroceryItem
import com.local.recipebook.domain.grocery.ShoppingListGenerator
import com.local.recipebook.domain.meal.MealTimelineBuilder
import com.local.recipebook.domain.nutrition.MealNutritionAggregator
import com.local.recipebook.ui.shared.NutritionSnapshot
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

internal val MP_ISO_DATE_FMT: DateTimeFormatter = DateTimeFormatter.ISO_LOCAL_DATE
internal val MP_SHORT_DAY_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE • MMM d", Locale.getDefault())
internal val MP_CHIP_DAY_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE d", Locale.getDefault())
internal val MP_RANGE_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("MMM d", Locale.getDefault())
internal val MP_CLOCK_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault())
internal val MP_ISO_TIME_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.US)

internal val MP_GROCERY_AISLE_OPTIONS = listOf(
    "Produce",
    "Meat & Seafood",
    "Dairy & Eggs",
    "Bakery",
    "Pantry & Spices",
    "Canned & Jarred",
    "Frozen",
    "Beverages",
    "Household",
    "Other"
)

internal enum class MealPlanTimeFilter(val label: String, val maxMinutes: Int?) {
    ANY("Any Time", null),
    QUICK("≤ 30m", 30),
    WEEKNIGHT("≤ 45m", 45)
}

internal data class PendingDeleteAction(
    val title: String,
    val message: String,
    val confirmLabel: String = "Remove",
    val onConfirm: () -> Unit
)

internal fun ongoingGroceryKey(item: OngoingGroceryItem): String = "ongoing_${item.id}"

internal fun formatMealPlanDateLabel(dateKey: String, isShortChip: Boolean = false): String {
    val date = runCatching { LocalDate.parse(dateKey, MP_ISO_DATE_FMT) }.getOrNull() ?: return dateKey
    return if (isShortChip) date.format(MP_CHIP_DAY_FMT) else date.format(MP_SHORT_DAY_FMT).uppercase()
}

internal fun buildMealPlanRecipeSnapshot(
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

internal fun buildMealPlanMealSnapshot(
    meal: Meal,
    recipesById: Map<String, Recipe>
): NutritionSnapshot {
    val totals = MealNutritionAggregator.aggregateMeal(meal, recipesById)
    val contributions = meal.slots.mapNotNull { slot ->
        val rec = recipesById[slot.recipeId] ?: return@mapNotNull null
        buildMealPlanRecipeSnapshot(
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

internal fun computeMealDurationMinutes(
    meal: Meal,
    recipesById: Map<String, Recipe>
): Int {
    val steps = if (meal.timelineSteps.isNotEmpty()) {
        meal.timelineSteps
    } else {
        MealTimelineBuilder.buildFromSlots(
            slots = meal.slots,
            recipesById = recipesById,
            targetServings = meal.targetServings,
            cookCount = meal.cookCount
        )
    }
    return steps.maxOfOrNull { it.offsetMinutesBeforeServe } ?: 0
}

internal fun buildGroupedMealPlanGroceries(
    forPlan: Map<String, List<String>>,
    recipes: List<Recipe>,
    ongoingGroceryItems: List<OngoingGroceryItem>,
    includeOngoing: Boolean = false
): Map<String, List<GroceryItem>> {
    val rawGrouped = ShoppingListGenerator.buildFromMealPlan(forPlan, recipes)
    val allItems = rawGrouped.entries.flatMap { (category, list) ->
        list.map { item -> category to item }
    }.toMutableList()

    if (includeOngoing && ongoingGroceryItems.isNotEmpty()) {
        ongoingGroceryItems.forEach { ongoing ->
            val item = GroceryItem(
                key = ongoingGroceryKey(ongoing),
                name = ongoing.name,
                totalQty = 0.0,
                unit = "",
                category = ongoing.category,
                recipeSources = listOf("Running list")
            )
            allItems.add(ongoing.category to item)
        }
    }

    return allItems
        .groupBy { (category, item) ->
            GroceryAisleClassifier.classify(item.name, explicitCategory = category)
        }
        .toSortedMap(compareBy { it.sortOrder })
        .mapKeys { (aisle, _) -> aisle.displayName }
        .mapValues { (_, pairs) -> pairs.map { it.second } }
}

internal fun exportMealPlanDayToCalendar(
    context: Context,
    date: LocalDate,
    dateKey: String,
    dayEntryIds: List<String>,
    mealsById: Map<String, Meal>,
    recipesById: Map<String, Recipe>,
    recipes: List<Recipe>,
    flattenedMealPlan: Map<String, List<String>>,
    mealReadyTimes: Map<String, String>,
    checkedGroceries: Set<String>,
    brand: BrandSkin,
    includeNotesInCalendar: Boolean,
    redactPrivateNotes: Boolean
) {
    val validMeals = dayEntryIds.mapIndexedNotNull { idx, id ->
        mealsById[id]?.let { meal -> Triple(idx, meal, mealReadyTimes["${dateKey}_${meal.id}_$idx"]) }
    }
    val validRecipes = dayEntryIds.mapNotNull { recipesById[it] }
    val titles = buildList {
        validMeals.forEach { add(it.second.name) }
        validRecipes.forEach { add(it.title) }
    }
    if (titles.isEmpty()) return

    val dayPlan = mapOf(dateKey to flattenedMealPlan[dateKey].orEmpty())
    val dayGroceries = buildGroupedMealPlanGroceries(
        forPlan = dayPlan,
        recipes = recipes,
        ongoingGroceryItems = emptyList(),
        includeOngoing = false
    )
    val groceryText = ShoppingListGenerator.formatAsChecklistText(
        groupedItems = dayGroceries,
        checkedKeys = checkedGroceries,
        brand = brand,
        scopeLabel = formatMealPlanDateLabel(dateKey, isShortChip = true)
    )

    val description = buildString {
        appendLine("MENU:")
        validMeals.forEach { (_, meal, readyIso) ->
            val readyTime = readyIso?.let { runCatching { LocalTime.parse(it, MP_ISO_TIME_FMT) }.getOrNull() }
            val dur = computeMealDurationMinutes(meal, recipesById)
            val timeNote = if (readyTime != null) {
                val startStr = readyTime.minusMinutes(dur.toLong()).format(MP_CLOCK_FMT)
                " (Start $startStr • Ready ${readyTime.format(MP_CLOCK_FMT)})"
            } else if (dur > 0) {
                " (~${dur}m)"
            } else ""
            appendLine("• ${meal.name}$timeNote")
            if (includeNotesInCalendar && meal.notes.isNotBlank()) {
                appendLine("   Note: ${meal.notes.trim()}")
            }
            meal.slots.forEach { slot ->
                val slotRec = recipesById[slot.recipeId]
                val label = if (slot.isInlineCourse) slot.inlineTitle else slotRec?.title ?: "Removed recipe"
                appendLine("   - ${slot.role.label}: $label")
                if (includeNotesInCalendar && slotRec != null) {
                    val visibleNotes = if (redactPrivateNotes) slotRec.notes.filterNot { it.isPrivate } else slotRec.notes
                    visibleNotes.forEach { note ->
                        appendLine("     * ${note.text.trim()}")
                    }
                }
            }
        }
        validRecipes.forEach { rec ->
            appendLine("• ${rec.title}")
            if (includeNotesInCalendar) {
                val visibleNotes = if (redactPrivateNotes) rec.notes.filterNot { it.isPrivate } else rec.notes
                visibleNotes.forEach { note ->
                    appendLine("   Note: ${note.text.trim()}")
                }
            }
        }
        if (groceryText.isNotBlank()) {
            appendLine()
            append(groceryText)
        }
    }.trim()

    val firstTimedMeal = validMeals.firstOrNull { it.third != null }
    val zone = ZoneId.systemDefault()
    val existingEventId = LocalRecipeStore(context).loadCalendarEventIds()[dateKey]
    val intent = if (existingEventId != null && existingEventId > 0L) {
        Intent(Intent.ACTION_EDIT).apply {
            data = ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, existingEventId)
        }
    } else {
        Intent(Intent.ACTION_INSERT).apply {
            data = CalendarContract.Events.CONTENT_URI
        }
    }.apply {
        putExtra(CalendarContract.Events.TITLE, "Meal Plan: ${titles.joinToString(", ")}")
        putExtra(CalendarContract.Events.DESCRIPTION, description)
        if (firstTimedMeal != null) {
            val readyTime = LocalTime.parse(firstTimedMeal.third!!, MP_ISO_TIME_FMT)
            val dur = computeMealDurationMinutes(firstTimedMeal.second, recipesById).coerceAtLeast(30)
            val startMillis = date.atTime(readyTime.minusMinutes(dur.toLong())).atZone(zone).toInstant().toEpochMilli()
            val endMillis = date.atTime(readyTime).atZone(zone).toInstant().toEpochMilli()
            putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, startMillis)
            putExtra(CalendarContract.EXTRA_EVENT_END_TIME, endMillis)
        } else {
            val startMillis = date.atStartOfDay(zone).toInstant().toEpochMilli()
            putExtra(CalendarContract.EXTRA_EVENT_ALL_DAY, true)
            putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, startMillis)
            putExtra(CalendarContract.EXTRA_EVENT_END_TIME, startMillis + 86_400_000L)
        }
    }
    runCatching { context.startActivity(intent) }
}
