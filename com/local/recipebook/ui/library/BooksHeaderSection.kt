/*
 * ARCH CONTRACT — BooksHeaderSection
 * Role: Library header with brand home/reset button, compact SigilOmniField search bar with live floating hints,
 *       optional Hide (exclude) SigilOmniField, active filter chip strip, and Pin Shelf CTA.
 * Owns: Search expand/collapse focus state and active FilterToken chip strip rendering.
 * Does NOT own: Filter evaluation logic (LibraryFilterEngine), library persistence, or omni-input internals (SigilOmniField).
 * Depends on: ui.shared.BrandHeader, ui.shared.SigilOmniField, ui.shared.LocalOverlayChrome, ui.tour.tourTarget
 * Invariant: Reuse SigilOmniField for search/exclude inputs so main search shares the exact same sigil dropdown & floating hint cloud;
 *            preserve TourTargetId.SEARCH_INPUT_FIELD and TourTargetId.SEARCH_ICON_BUTTON.
 */
/*
 * FILE MAP
 * - BooksHeaderSection: brand header (home/reset), SigilOmniField search bar (collapses to spyglass on X tap),
 *   exclude drawer, filter badge, view toggle
 * - ActiveFilterStrip: typed FilterToken chips + Pin Shelf
 */
package com.local.recipebook.ui.library

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.local.recipebook.core.branding.BrandSkin
import com.local.recipebook.core.modal.TourTargetId
import com.local.recipebook.core.theme.LocalThemeTokens
import com.local.recipebook.data.storage.LibraryViewMode
import com.local.recipebook.ui.shared.BrandHeader
import com.local.recipebook.ui.shared.SigilOmniField
import com.local.recipebook.ui.shared.SigilOption
import com.local.recipebook.ui.shared.SigilSuggestionItem
import com.local.recipebook.ui.tour.tourTarget

private val SEARCH_SIGILS = listOf(
    SigilOption(FilterSigil.MEAL.prefix, FilterSigil.MEAL.label),
    SigilOption(FilterSigil.CATEGORY.prefix, FilterSigil.CATEGORY.label),
    SigilOption(FilterSigil.TAG.prefix, FilterSigil.TAG.label),
    SigilOption(FilterSigil.INGREDIENT.prefix, FilterSigil.INGREDIENT.label),
    SigilOption(FilterSigil.EQUIPMENT.prefix, FilterSigil.EQUIPMENT.label)
)

@Composable
fun BooksHeaderSection(
    brand: BrandSkin,
    activeLayerCount: Int,
    hasLibraryItems: Boolean,
    isSearchExpanded: Boolean,
    includeQuery: String,
    excludeQuery: String,
    isExcludeExpanded: Boolean,
    includeTokens: List<FilterToken>,
    excludeTokens: List<FilterToken>,
    catalogItems: List<SigilSuggestionItem> = emptyList(),
    activeFilterCount: Int,
    isFiltering: Boolean,
    favoritesOnlyFilter: Boolean,
    ratingsEnabled: Boolean,
    viewMode: LibraryViewMode,
    focusManager: FocusManager,
    onIncludeQueryChange: (String) -> Unit,
    onExcludeQueryChange: (String) -> Unit,
    onSearchExpandedChange: (Boolean) -> Unit,
    onToggleExcludeExpanded: () -> Unit,
    onOpenFilterSheet: () -> Unit,
    onToggleViewMode: () -> Unit,
    onClearAllFilters: () -> Unit,
    onOpenSettings: () -> Unit,
    onToggleFavoritesOnly: () -> Unit,
    onRemoveIncludeToken: (FilterToken) -> Unit,
    onRemoveExcludeToken: (FilterToken) -> Unit,
    onOpenPinShelf: () -> Unit
) {
    val tokens = LocalThemeTokens.current
    val includeApplied = remember(includeTokens) {
        includeTokens.map { SigilSuggestionItem(it.sigil.prefix, it.value) }
    }
    val excludeApplied = remember(excludeTokens) {
        excludeTokens.map { SigilSuggestionItem(it.sigil.prefix, it.value) }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (isSearchExpanded && hasLibraryItems) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .animateContentSize(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    SigilOmniField(
                        placeholder = "Search title, \$ingredient, #tag...",
                        sigils = SEARCH_SIGILS,
                        appliedItems = includeApplied,
                        catalogItems = catalogItems,
                        allowCreate = true,
                        defaultPrefix = FilterSigil.TAG.prefix,
                        onAddItem = { item ->
                            onIncludeQueryChange(
                                LibraryFilterEngine.appendTokenToQuery(includeQuery, item.rawToken)
                            )
                        },
                        onRemoveItem = { item ->
                            val token = LibraryFilterEngine.parseSingleToken(item.rawToken)
                            if (token != null) {
                                onIncludeQueryChange(
                                    LibraryFilterEngine.removeTokenFromQuery(includeQuery, token)
                                )
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .tourTarget(TourTargetId.SEARCH_INPUT_FIELD)
                    )

                    Box(contentAlignment = Alignment.TopEnd) {
                        IconButton(onClick = onOpenFilterSheet, modifier = Modifier.size(38.dp)) {
                            Icon(
                                Icons.Rounded.Tune,
                                "Refine filters",
                                tint = if (activeFilterCount > 0) tokens.accent else tokens.textSecondary
                            )
                        }
                        if (activeFilterCount > 0) {
                            Box(
                                modifier = Modifier
                                    .padding(top = 4.dp, end = 4.dp)
                                    .size(16.dp)
                                    .background(tokens.accent, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    activeFilterCount.toString(),
                                    color = tokens.background,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    IconButton(
                        onClick = {
                            onIncludeQueryChange("")
                            onExcludeQueryChange("")
                            onSearchExpandedChange(false)
                            focusManager.clearFocus()
                        },
                        modifier = Modifier.size(38.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Close,
                            "Clear and close search",
                            tint = tokens.textSecondary
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onToggleExcludeExpanded() }
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = if (isExcludeExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = if (excludeTokens.isNotEmpty()) tokens.timerActive else tokens.textSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (excludeTokens.isNotEmpty()) "Hide recipes with (${excludeTokens.size})" else "Hide items (optional)",
                        color = if (excludeTokens.isNotEmpty()) tokens.timerActive else tokens.textSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                if (isExcludeExpanded) {
                    SigilOmniField(
                        accentColor = tokens.timerActive,
                        placeholder = "Hide: \$peanuts, %oven, #spicy...",
                        sigils = SEARCH_SIGILS,
                        appliedItems = excludeApplied,
                        catalogItems = catalogItems,
                        allowCreate = true,
                        defaultPrefix = FilterSigil.INGREDIENT.prefix,
                        onAddItem = { item ->
                            onExcludeQueryChange(
                                LibraryFilterEngine.appendTokenToQuery(excludeQuery, item.rawToken)
                            )
                        },
                        onRemoveItem = { item ->
                            val token = LibraryFilterEngine.parseSingleToken(item.rawToken)
                            if (token != null) {
                                onExcludeQueryChange(
                                    LibraryFilterEngine.removeTokenFromQuery(excludeQuery, token)
                                )
                            }
                        }
                    )
                }
            }
        } else {
            BrandHeader(
                brand = brand,
                activeLayerCount = activeLayerCount,
                onOpenSettings = { onOpenSettings() },
                trailingContent = if (hasLibraryItems) {
                    {
                        Box(contentAlignment = Alignment.TopEnd) {
                            IconButton(
                                onClick = { onSearchExpandedChange(true) },
                                modifier = Modifier.tourTarget(TourTargetId.SEARCH_ICON_BUTTON)
                            ) {
                                Icon(
                                    Icons.Rounded.Search,
                                    "Search library",
                                    tint = if (activeFilterCount > 0) tokens.accent else tokens.textSecondary
                                )
                            }
                            if (activeFilterCount > 0) {
                                Box(
                                    modifier = Modifier
                                        .padding(top = 6.dp, end = 6.dp)
                                        .size(16.dp)
                                        .background(tokens.accent, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        activeFilterCount.toString(),
                                        color = tokens.background,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                        IconButton(onClick = onToggleViewMode) {
                            Icon(
                                imageVector = if (viewMode == LibraryViewMode.SHELF) Icons.Rounded.ViewAgenda else Icons.Rounded.GridView,
                                contentDescription = if (viewMode == LibraryViewMode.SHELF) "Switch to List view" else "Switch to Shelf view",
                                tint = tokens.accent
                            )
                        }
                    }
                } else null
            )
        }

        if (isFiltering) {
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (ratingsEnabled && favoritesOnlyFilter) {
                    item(key = "chip_fav") {
                        InputChip(
                            selected = true,
                            onClick = onToggleFavoritesOnly,
                            label = { Text("Favorites", fontSize = 11.sp) },
                            trailingIcon = { Icon(Icons.Rounded.Close, null, Modifier.size(14.dp)) }
                        )
                    }
                }
                items(includeTokens, key = { "inc_${it.sigil}_${it.value}" }) { token ->
                    InputChip(
                        selected = true,
                        onClick = { onRemoveIncludeToken(token) },
                        label = { Text(token.displayLabel, fontSize = 11.sp) },
                        trailingIcon = { Icon(Icons.Rounded.Close, null, Modifier.size(14.dp)) }
                    )
                }
                items(excludeTokens, key = { "exc_${it.sigil}_${it.value}" }) { token ->
                    InputChip(
                        selected = true,
                        onClick = { onRemoveExcludeToken(token) },
                        label = { Text("-${token.displayLabel}", fontSize = 11.sp, color = tokens.timerActive) },
                        trailingIcon = { Icon(Icons.Rounded.Close, null, Modifier.size(14.dp)) }
                    )
                }
                item(key = "chip_pin_shelf") {
                    AssistChip(
                        onClick = onOpenPinShelf,
                        leadingIcon = {
                            Icon(Icons.Rounded.BookmarkAdd, null, tint = tokens.accent, modifier = Modifier.size(15.dp))
                        },
                        label = { Text("Pin Shelf", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = tokens.accent) }
                    )
                }
                item(key = "chip_clear_all") {
                    TextButton(
                        onClick = onClearAllFilters,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                    ) {
                        Text("Clear", color = tokens.textSecondary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}
