/*
 * FILE MAP
 * - MealPlanPlanTab: 7-day planner list with borderless wispy day/meal surfaces (WispyItemSurface)
 * - 2-line course rows: focus-aware [6 srv] <-> [- 6 +] edit pill, open icon, always-visible notes, tap-title procedure peek
 */
package com.local.recipebook.ui.library

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.ui.platform.LocalContext
import com.local.recipebook.data.storage.LocalRecipeStore
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.local.recipebook.core.theme.LocalThemeTokens
import com.local.recipebook.data.schema.Meal
import com.local.recipebook.data.schema.Recipe
import com.local.recipebook.domain.nutrition.MealNutritionAggregator
import com.local.recipebook.ui.shared.DayNutritionStrip
import com.local.recipebook.ui.shared.NutritionCompactRow
import com.local.recipebook.ui.shared.NutritionSnapshot
import com.local.recipebook.ui.shared.LocalOverlayChrome
import com.local.recipebook.ui.shared.OverlayChrome
import com.local.recipebook.ui.shared.WispyHairlineDivider
import com.local.recipebook.ui.shared.WispyItemSurface
import com.local.recipebook.ui.shared.WispyPrimaryButton
import java.time.LocalDate
import java.time.LocalTime

@Composable
internal fun MealPlanPlanTab(
    visibleDates: List<LocalDate>,
    today: LocalDate,
    mealPlan: Map<String, List<String>>,
    flattenedMealPlan: Map<String, List<String>>,
    mealsById: Map<String, Meal>,
    recipesById: Map<String, Recipe>,
    mealReadyTimes: Map<String, String>,
    nutritionEnabled: Boolean,
    expandedDayKeys: Set<String>,
    expandedMealCards: Set<String>,
    expandedCoursePeeks: Set<String>,
    activeServingPillKey: String?,
    onExpandedDayKeysChange: (Set<String>) -> Unit,
    onExpandedMealCardsChange: (Set<String>) -> Unit,
    onExpandedCoursePeeksChange: (Set<String>) -> Unit,
    onActiveServingPillKeyChange: (String?) -> Unit,
    onInspectNutrition: (NutritionSnapshot) -> Unit,
    onExportDayToCalendar: (LocalDate, String, List<String>) -> Unit,
    onOpenDayGroceries: (String) -> Unit,
    onPickForDay: (String) -> Unit,
    onOpenReadyTimePicker: (String, String?) -> Unit,
    onClearReadyTime: (String) -> Unit,
    onUpdateMeal: (Meal) -> Unit,
    onUpdateMealPlan: (Map<String, List<String>>) -> Unit,
    onUpdateMealReadyTimes: (Map<String, String>) -> Unit,
    onRequestDelete: (PendingDeleteAction) -> Unit,
    onAddSideToMeal: (Meal) -> Unit,
    onPromoteMeal: (Meal) -> Unit,
    onCookMeal: (Meal, String?) -> Unit,
    onSelectRecipe: (Recipe) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalThemeTokens.current
    val context = LocalContext.current
    val calendarEventIds = remember(context) { LocalRecipeStore(context).loadCalendarEventIds() }

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(bottom = 28.dp)
    ) {
        items(visibleDates, key = { it.toString() }) { date ->
            val dateKey = date.format(MP_ISO_DATE_FMT)
            val dayChipLabel = date.format(MP_CHIP_DAY_FMT)
            val isToday = date == today
            val isDayExpanded = dateKey in expandedDayKeys
            val dayEntryIds = mealPlan[dateKey].orEmpty()
            val dayExpandedRecipes = flattenedMealPlan[dateKey].orEmpty().mapNotNull { recipesById[it] }
            val dayNutrition = remember(dayExpandedRecipes) {
                MealNutritionAggregator.aggregateRecipes(dayExpandedRecipes)
            }
            val validEntries = remember(dayEntryIds, mealsById, recipesById) {
                dayEntryIds.mapIndexedNotNull { idx, id ->
                    when {
                        id in mealsById -> Triple(idx, mealsById[id]!!, null as Recipe?)
                        id in recipesById -> Triple(idx, null as Meal?, recipesById[id]!!)
                        else -> null
                    }
                }
            }
            val dayContributions = remember(validEntries, recipesById) {
                validEntries.mapNotNull { (_, meal, rec) ->
                    when {
                        meal != null -> buildMealPlanMealSnapshot(meal, recipesById).takeIf { it.hasData }
                        rec != null -> buildMealPlanRecipeSnapshot(rec)
                        else -> null
                    }
                }
            }
            val daySnapshot = remember(dateKey, dayNutrition, dayContributions) {
                NutritionSnapshot(
                    title = formatMealPlanDateLabel(dateKey),
                    subtitle = "Daily total",
                    calories = dayNutrition.calories,
                    proteinGrams = dayNutrition.proteinGrams,
                    carbsGrams = dayNutrition.carbsGrams,
                    fatGrams = dayNutrition.fatGrams,
                    contributions = dayContributions
                )
            }

            WispyItemSurface(
                elevated = isToday || isDayExpanded,
                accentHighlight = isToday
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .weight(1f)
                            .clickable {
                                onActiveServingPillKeyChange(null)
                                onExpandedDayKeysChange(
                                    if (isDayExpanded) expandedDayKeys - dateKey else expandedDayKeys + dateKey
                                )
                            }
                    ) {
                        Icon(
                            imageVector = if (isDayExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = if (isDayExpanded) "Collapse day" else "Expand day",
                            tint = tokens.textSecondary.copy(alpha = 0.72f),
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = if (isToday) {
                                "${date.format(MP_SHORT_DAY_FMT)} (Today)"
                            } else {
                                date.format(MP_SHORT_DAY_FMT)
                            },
                            color = if (isToday) tokens.accent.copy(alpha = 0.90f) else tokens.textPrimary.copy(alpha = 0.88f),
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium
                        )
                        if (!isDayExpanded && validEntries.isNotEmpty()) {
                            Text(
                                text = "• ${validEntries.size}",
                                color = tokens.textSecondary.copy(alpha = 0.70f),
                                fontSize = 11.sp
                            )
                        }
                        if (nutritionEnabled && dayNutrition.calories > 0) {
                            Text(
                                text = "${dayNutrition.calories} kcal",
                                color = tokens.timerActive,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.clickable { onInspectNutrition(daySnapshot) }
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (validEntries.isNotEmpty()) {
                            val hasLinkedEvent = calendarEventIds[dateKey] != null
                            IconButton(
                                onClick = { onExportDayToCalendar(date, dateKey, dayEntryIds) },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    imageVector = if (hasLinkedEvent) Icons.Rounded.EventAvailable else Icons.Rounded.Event,
                                    contentDescription = if (hasLinkedEvent) "Update $dateKey on calendar" else "Add $dateKey to calendar",
                                    tint = if (hasLinkedEvent) tokens.accent.copy(alpha = 0.85f) else tokens.textSecondary.copy(alpha = 0.72f),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                        if (dayExpandedRecipes.isNotEmpty()) {
                            IconButton(
                                onClick = { onOpenDayGroceries(dateKey) },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ShoppingCart,
                                    contentDescription = "Grocery list for $dateKey",
                                    tint = tokens.textSecondary.copy(alpha = 0.72f),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                        IconButton(
                            onClick = { onPickForDay(dateKey) },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "Add meal or recipe to $dateKey",
                                tint = tokens.accent.copy(alpha = 0.85f)
                            )
                        }
                    }
                }

                AnimatedVisibility(visible = isDayExpanded) {
                    Column(
                        modifier = Modifier.padding(top = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (nutritionEnabled && daySnapshot.hasData) {
                            DayNutritionStrip(
                                snapshot = daySnapshot,
                                onClick = { onInspectNutrition(daySnapshot) }
                            )
                        }

                        if (validEntries.isEmpty()) {
                            Text(
                                text = "Nothing planned yet",
                                color = tokens.textSecondary.copy(alpha = 0.65f),
                                fontSize = 12.sp
                            )
                        } else {
                            validEntries.forEach { (rawIdx, meal, rec) ->
                                if (meal != null) {
                                    val cardKey = "${dateKey}_${meal.id}_$rawIdx"
                                    val isExpanded = cardKey in expandedMealCards
                                    val mealSnapshot = remember(meal, recipesById) {
                                        buildMealPlanMealSnapshot(meal, recipesById)
                                    }
                                    val durationMins = remember(meal, recipesById) {
                                        computeMealDurationMinutes(meal, recipesById)
                                    }
                                    val readyTimeIso = mealReadyTimes[cardKey]
                                    val parsedReady = remember(readyTimeIso) {
                                        readyTimeIso?.let { runCatching { LocalTime.parse(it, MP_ISO_TIME_FMT) }.getOrNull() }
                                    }

                                    WispyItemSurface(accentHighlight = meal.isSavedToLibrary) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    onActiveServingPillKeyChange(null)
                                                    onExpandedMealCardsChange(
                                                        if (isExpanded) expandedMealCards - cardKey else expandedMealCards + cardKey
                                                    )
                                                },
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(
                                                modifier = Modifier.weight(1f),
                                                verticalArrangement = Arrangement.spacedBy(3.dp)
                                            ) {
                                                Text(
                                                    text = meal.name,
                                                    color = if (meal.isSavedToLibrary) tokens.accent.copy(alpha = 0.90f) else tokens.textPrimary.copy(alpha = 0.92f),
                                                    fontSize = 14.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                val meta = buildList {
                                                    add("${meal.slots.size} ${if (meal.slots.size == 1) "course" else "courses"}")
                                                    if (durationMins > 0) add("~${durationMins}m")
                                                }.joinToString(" • ")
                                                Text(
                                                    text = meta,
                                                    color = tokens.textSecondary.copy(alpha = 0.72f),
                                                    fontSize = 11.sp
                                                )
                                                if (nutritionEnabled && mealSnapshot.hasData) {
                                                    NutritionCompactRow(
                                                        snapshot = mealSnapshot,
                                                        barWidth = 76.dp,
                                                        showBadge = true,
                                                        onClick = { onInspectNutrition(mealSnapshot) }
                                                    )
                                                }
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(8.dp))
                                                        .clickable { onOpenReadyTimePicker(cardKey, readyTimeIso) }
                                                        .padding(vertical = 2.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Schedule,
                                                        contentDescription = "Set ready time",
                                                        tint = if (parsedReady != null) tokens.accent else tokens.textSecondary.copy(alpha = 0.65f),
                                                        modifier = Modifier.size(13.dp)
                                                    )
                                                    Text(
                                                        text = if (parsedReady != null) {
                                                            val startStr = parsedReady.minusMinutes(durationMins.toLong()).format(MP_CLOCK_FMT)
                                                            "Ready ${parsedReady.format(MP_CLOCK_FMT)} • Start $startStr"
                                                        } else {
                                                            "Set ready time"
                                                        },
                                                        color = if (parsedReady != null) tokens.accent else tokens.textSecondary.copy(alpha = 0.70f),
                                                        fontSize = 11.sp,
                                                        fontWeight = if (parsedReady != null) FontWeight.SemiBold else FontWeight.Normal
                                                    )
                                                    if (parsedReady != null) {
                                                        Icon(
                                                            imageVector = Icons.Rounded.Close,
                                                            contentDescription = "Clear ready time",
                                                            tint = tokens.textSecondary,
                                                            modifier = Modifier
                                                                .size(13.dp)
                                                                .clickable { onClearReadyTime(cardKey) }
                                                        )
                                                    }
                                                }
                                            }
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(
                                                    imageVector = if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                                    contentDescription = if (isExpanded) "Collapse courses" else "Expand courses",
                                                    tint = tokens.textSecondary.copy(alpha = 0.70f),
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                IconButton(
                                                    onClick = {
                                                        val detail = if (meal.isSavedToLibrary) {
                                                            "Remove \"${meal.name}\" from $dayChipLabel? The saved meal will stay in your library."
                                                        } else {
                                                            "Remove \"${meal.name}\" from $dayChipLabel?"
                                                        }
                                                        onRequestDelete(
                                                            PendingDeleteAction(
                                                                title = "Remove from Plan?",
                                                                message = detail,
                                                                onConfirm = {
                                                                    val updatedList = dayEntryIds.toMutableList().apply {
                                                                        removeAt(rawIdx)
                                                                    }
                                                                    onUpdateMealReadyTimes(mealReadyTimes - cardKey)
                                                                    onUpdateMealPlan(mealPlan + (dateKey to updatedList))
                                                                }
                                                            )
                                                        )
                                                    },
                                                    modifier = Modifier.size(24.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Close,
                                                        contentDescription = "Remove meal",
                                                        tint = tokens.textSecondary.copy(alpha = 0.70f),
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                }
                                            }
                                        }

                                        AnimatedVisibility(visible = isExpanded) {
                                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                                WispyHairlineDivider()

                                                if (meal.notes.isNotBlank()) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                    ) {
                                                        Text(
                                                            text = "NOTE",
                                                            color = tokens.accent,
                                                            fontSize = 9.sp,
                                                            fontWeight = FontWeight.Bold
                                                        )
                                                        Text(
                                                            text = meal.notes,
                                                            color = tokens.textSecondary,
                                                            fontSize = 11.sp,
                                                            maxLines = 2,
                                                            overflow = TextOverflow.Ellipsis,
                                                            modifier = Modifier.weight(1f)
                                                        )
                                                    }
                                                }

                                                meal.slots.forEachIndexed { slotIdx, slot ->
                                                    val slotRec = recipesById[slot.recipeId]
                                                    val label = if (slot.isInlineCourse) {
                                                        slot.inlineTitle
                                                    } else {
                                                        slotRec?.title ?: "Removed recipe"
                                                    }
                                                    val currentServings = (slot.servingsOverride ?: slotRec?.baseServings ?: 1).coerceAtLeast(1)
                                                    val slotSnapshot = remember(slotRec, currentServings, meal.name) {
                                                        slotRec?.let {
                                                            buildMealPlanRecipeSnapshot(
                                                                rec = it,
                                                                servingsOverride = currentServings,
                                                                fromMealName = meal.name
                                                            )
                                                        }
                                                    }
                                                    val coursePeekKey = "${cardKey}_slot_$slotIdx"
                                                    val isPeekExpanded = coursePeekKey in expandedCoursePeeks
                                                    val isEditingServings = activeServingPillKey == coursePeekKey

                                                    Column(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                                    ) {
                                                        Row(
                                                            modifier = Modifier.fillMaxWidth(),
                                                            horizontalArrangement = Arrangement.SpaceBetween,
                                                            verticalAlignment = Alignment.CenterVertically
                                                        ) {
                                                            Row(
                                                                modifier = Modifier
                                                                    .weight(1f)
                                                                    .clickable(enabled = slotRec != null && slotRec.steps.isNotEmpty()) {
                                                                        onActiveServingPillKeyChange(null)
                                                                        onExpandedCoursePeeksChange(
                                                                            if (isPeekExpanded) expandedCoursePeeks - coursePeekKey
                                                                            else expandedCoursePeeks + coursePeekKey
                                                                        )
                                                                    },
                                                                verticalAlignment = Alignment.CenterVertically,
                                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                            ) {
                                                                Text(
                                                                    text = "${slot.role.label}: $label",
                                                                    color = if (slotRec != null || slot.isInlineCourse) tokens.textPrimary else tokens.textSecondary,
                                                                    fontSize = 12.sp,
                                                                    fontWeight = FontWeight.Medium,
                                                                    maxLines = 1,
                                                                    overflow = TextOverflow.Ellipsis,
                                                                    modifier = Modifier.weight(1f, fill = false)
                                                                )
                                                                if (slotRec != null && slotRec.steps.isNotEmpty()) {
                                                                    Icon(
                                                                        imageVector = if (isPeekExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                                                        contentDescription = "Peek procedure steps",
                                                                        tint = tokens.textSecondary,
                                                                        modifier = Modifier.size(15.dp)
                                                                    )
                                                                }
                                                            }
                                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                                if (slotRec != null) {
                                                                    IconButton(
                                                                        onClick = { onSelectRecipe(slotRec) },
                                                                        modifier = Modifier.size(26.dp)
                                                                    ) {
                                                                        Icon(
                                                                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                                                            contentDescription = "Open ${slotRec.title}",
                                                                            tint = tokens.accent,
                                                                            modifier = Modifier.size(15.dp)
                                                                        )
                                                                    }
                                                                }
                                                                IconButton(
                                                                    onClick = {
                                                                        val itemTitle = if (slot.isInlineCourse) slot.inlineTitle else slotRec?.title ?: "course"
                                                                        val isLastSlot = meal.slots.size == 1
                                                                        val message = if (isLastSlot) {
                                                                            "Remove \"$itemTitle\" from \"${meal.name}\"? Since it's the last course, this will also remove \"${meal.name}\" from $dayChipLabel."
                                                                        } else {
                                                                            "Remove \"$itemTitle\" from \"${meal.name}\"?"
                                                                        }
                                                                        onRequestDelete(
                                                                            PendingDeleteAction(
                                                                                title = if (slot.isInlineCourse) "Remove Extra?" else "Remove Course?",
                                                                                message = message,
                                                                                onConfirm = {
                                                                                    val updatedSlots = meal.slots.toMutableList().apply {
                                                                                        removeAt(slotIdx)
                                                                                    }
                                                                                    if (updatedSlots.isEmpty()) {
                                                                                        val updatedList = dayEntryIds.toMutableList().apply {
                                                                                            removeAt(rawIdx)
                                                                                        }
                                                                                        onUpdateMealReadyTimes(mealReadyTimes - cardKey)
                                                                                        onUpdateMealPlan(mealPlan + (dateKey to updatedList))
                                                                                    } else {
                                                                                        onUpdateMeal(meal.copy(slots = updatedSlots))
                                                                                    }
                                                                                }
                                                                            )
                                                                        )
                                                                    },
                                                                    modifier = Modifier.size(24.dp)
                                                                ) {
                                                                    Icon(
                                                                        imageVector = Icons.Rounded.Close,
                                                                        contentDescription = "Remove course",
                                                                        tint = tokens.textSecondary,
                                                                        modifier = Modifier.size(14.dp)
                                                                    )
                                                                }
                                                            }
                                                        }

                                                        if (slotRec != null) {
                                                            Row(
                                                                modifier = Modifier.fillMaxWidth(),
                                                                verticalAlignment = Alignment.CenterVertically,
                                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                            ) {
                                                                val chrome = LocalOverlayChrome.current
                                                                val cardBorderAlpha = (chrome.hairlineBorderAlpha * 0.68f).coerceIn(0f, 1f)
                                                                Surface(
                                                                    color = tokens.surfaceElevated.copy(alpha = (chrome.itemFillAlpha + 0.23f).coerceIn(0f, 1f)),
                                                                    shape = RoundedCornerShape((chrome.cornerRadiusDp * 0.45f).coerceIn(4f, 14f).dp),
                                                                    border = if (isEditingServings || cardBorderAlpha > 0f) BorderStroke(
                                                                        OverlayChrome.InnerBorderWidth,
                                                                        if (isEditingServings) tokens.accent.copy(alpha = 0.45f)
                                                                        else tokens.accent.copy(alpha = cardBorderAlpha)
                                                                    ) else null
                                                                ) {
                                                                    if (isEditingServings) {
                                                                        Row(
                                                                            verticalAlignment = Alignment.CenterVertically,
                                                                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                                                                        ) {
                                                                            Text(
                                                                                text = "−",
                                                                                color = if (currentServings > 1) tokens.accent else tokens.textSecondary.copy(alpha = 0.4f),
                                                                                fontSize = 13.sp,
                                                                                fontWeight = FontWeight.Bold,
                                                                                modifier = Modifier
                                                                                    .clickable(enabled = currentServings > 1) {
                                                                                        val updatedSlots = meal.slots.toMutableList().apply {
                                                                                            this[slotIdx] = slot.copy(servingsOverride = currentServings - 1)
                                                                                        }
                                                                                        onUpdateMeal(meal.copy(slots = updatedSlots))
                                                                                    }
                                                                                    .padding(horizontal = 6.dp)
                                                                            )
                                                                            Text(
                                                                                text = "$currentServings",
                                                                                color = tokens.textPrimary,
                                                                                fontSize = 11.sp,
                                                                                fontWeight = FontWeight.Bold,
                                                                                modifier = Modifier
                                                                                    .clickable { onActiveServingPillKeyChange(null) }
                                                                                    .padding(horizontal = 4.dp)
                                                                            )
                                                                            Text(
                                                                                text = "+",
                                                                                color = tokens.accent,
                                                                                fontSize = 13.sp,
                                                                                fontWeight = FontWeight.Bold,
                                                                                modifier = Modifier
                                                                                    .clickable {
                                                                                        val updatedSlots = meal.slots.toMutableList().apply {
                                                                                            this[slotIdx] = slot.copy(servingsOverride = currentServings + 1)
                                                                                        }
                                                                                        onUpdateMeal(meal.copy(slots = updatedSlots))
                                                                                    }
                                                                                    .padding(horizontal = 6.dp)
                                                                            )
                                                                        }
                                                                    } else {
                                                                        Text(
                                                                            text = "$currentServings srv",
                                                                            color = tokens.textSecondary,
                                                                            fontSize = 11.sp,
                                                                            fontWeight = FontWeight.SemiBold,
                                                                            modifier = Modifier
                                                                                .clickable { onActiveServingPillKeyChange(coursePeekKey) }
                                                                                .padding(horizontal = 8.dp, vertical = 3.dp)
                                                                        )
                                                                    }
                                                                }

                                                                if (nutritionEnabled && slotSnapshot != null && slotSnapshot.hasData) {
                                                                    NutritionCompactRow(
                                                                        snapshot = slotSnapshot,
                                                                        barWidth = 54.dp,
                                                                        showBadge = false,
                                                                        onClick = { onInspectNutrition(slotSnapshot) }
                                                                    )
                                                                }
                                                            }
                                                        }

                                                        if (slotRec != null && slotRec.notes.isNotEmpty()) {
                                                            Column(
                                                                modifier = Modifier
                                                                    .fillMaxWidth()
                                                                    .padding(start = 6.dp),
                                                                verticalArrangement = Arrangement.spacedBy(1.dp)
                                                            ) {
                                                                slotRec.notes.forEach { note ->
                                                                    Row(
                                                                        verticalAlignment = Alignment.CenterVertically,
                                                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                                    ) {
                                                                        if (note.isPrivate) {
                                                                            Icon(
                                                                                imageVector = Icons.Rounded.Lock,
                                                                                contentDescription = "Private note",
                                                                                tint = tokens.textSecondary,
                                                                                modifier = Modifier.size(10.dp)
                                                                            )
                                                                        }
                                                                        Text(
                                                                            text = "${note.type.uppercase()}: ${note.text}",
                                                                            color = tokens.accent,
                                                                            fontSize = 11.sp,
                                                                            maxLines = if (isPeekExpanded) 2 else 1,
                                                                            overflow = TextOverflow.Ellipsis
                                                                        )
                                                                    }
                                                                }
                                                            }
                                                        }

                                                        AnimatedVisibility(visible = isPeekExpanded && slotRec != null) {
                                                            slotRec?.let { recPeek ->
                                                                Column(
                                                                    modifier = Modifier
                                                                        .fillMaxWidth()
                                                                        .padding(start = 10.dp, top = 2.dp, bottom = 2.dp),
                                                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                                                ) {
                                                                    recPeek.steps.forEachIndexed { sIdx, step ->
                                                                        val line = step.summary.ifBlank { step.instruction }.trim()
                                                                        Text(
                                                                            text = "${sIdx + 1}. $line",
                                                                            color = tokens.textSecondary,
                                                                            fontSize = 11.sp,
                                                                            maxLines = 1,
                                                                            overflow = TextOverflow.Ellipsis
                                                                        )
                                                                    }
                                                                }
                                                            }
                                                        }
                                                    }
                                                }

                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    listOf(1 to "1 cook", 2 to "2 cooks", 3 to "All hands").forEach { (c, label) ->
                                                        FilterChip(
                                                            selected = meal.cookCount == c || (c == 3 && meal.cookCount >= 3),
                                                            onClick = { onUpdateMeal(meal.copy(cookCount = c)) },
                                                            label = { Text(label, fontSize = 10.sp) },
                                                            modifier = Modifier.height(26.dp)
                                                        )
                                                    }
                                                }

                                                TextButton(
                                                    onClick = { onAddSideToMeal(meal) },
                                                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                                                    modifier = Modifier.height(28.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Add,
                                                        contentDescription = "Add side or extra",
                                                        tint = tokens.accent,
                                                        modifier = Modifier.size(14.dp)
                                                    )
                                                    Spacer(Modifier.width(4.dp))
                                                    Text(
                                                        text = "Add side / extra",
                                                        color = tokens.accent,
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.SemiBold
                                                    )
                                                }

                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    if (!meal.isSavedToLibrary) {
                                                        OutlinedButton(
                                                            onClick = { onPromoteMeal(meal) },
                                                            modifier = Modifier
                                                                .weight(1f)
                                                                .height(34.dp),
                                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                                                        ) {
                                                            Text(
                                                                text = "Save as Meal",
                                                                color = tokens.accent,
                                                                fontSize = 11.sp,
                                                                fontWeight = FontWeight.SemiBold,
                                                                maxLines = 1
                                                            )
                                                        }
                                                    }
                                                    WispyPrimaryButton(
                                                        text = "Cook →",
                                                        onClick = { onCookMeal(meal, readyTimeIso) },
                                                        modifier = Modifier.weight(1f).height(34.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                } else if (rec != null) {
                                    val recSnapshot = remember(rec) { buildMealPlanRecipeSnapshot(rec) }
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "• ${rec.title}",
                                                color = tokens.textPrimary,
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.Medium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                IconButton(
                                                    onClick = { onSelectRecipe(rec) },
                                                    modifier = Modifier.size(26.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                                        contentDescription = "Open ${rec.title}",
                                                        tint = tokens.accent,
                                                        modifier = Modifier.size(15.dp)
                                                    )
                                                }
                                                IconButton(
                                                    onClick = {
                                                        onRequestDelete(
                                                            PendingDeleteAction(
                                                                title = "Remove from Plan?",
                                                                message = "Remove \"${rec.title}\" from $dayChipLabel?",
                                                                onConfirm = {
                                                                    val updatedList = dayEntryIds.toMutableList().apply {
                                                                        removeAt(rawIdx)
                                                                    }
                                                                    onUpdateMealPlan(mealPlan + (dateKey to updatedList))
                                                                }
                                                            )
                                                        )
                                                    },
                                                    modifier = Modifier.size(24.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Close,
                                                        contentDescription = "Remove recipe",
                                                        tint = tokens.textSecondary,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                }
                                            }
                                        }
                                        if (rec.notes.isNotEmpty()) {
                                            Text(
                                                text = "${rec.notes.first().type.uppercase()}: ${rec.notes.first().text}",
                                                color = tokens.accent,
                                                fontSize = 11.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.padding(start = 10.dp)
                                            )
                                        }
                                        if (nutritionEnabled && recSnapshot != null && recSnapshot.hasData) {
                                            NutritionCompactRow(
                                                snapshot = recSnapshot,
                                                barWidth = 64.dp,
                                                showBadge = false,
                                                onClick = { onInspectNutrition(recSnapshot) },
                                                modifier = Modifier.padding(start = 10.dp)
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
