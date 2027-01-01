/*
 * FILE MAP
 * - BooksHeaderSection: brand header (home/reset), search bar (collapses to spyglass on focus loss or X tap),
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.local.recipebook.core.branding.BrandSkin
import com.local.recipebook.core.modal.TourTargetId
import com.local.recipebook.core.theme.LocalThemeTokens
import com.local.recipebook.ui.tour.tourTarget
import com.local.recipebook.data.storage.LibraryViewMode
import com.local.recipebook.ui.shared.BrandHeader
import com.local.recipebook.ui.shared.LocalOverlayChrome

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
    val searchFocusRequester = remember { FocusRequester() }
    var searchHasBeenFocused by remember { mutableStateOf(false) }

    LaunchedEffect(isSearchExpanded) {
        if (isSearchExpanded) {
            searchHasBeenFocused = false
            searchFocusRequester.requestFocus()
        }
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
                OutlinedTextField(
                    value = includeQuery,
                    onValueChange = onIncludeQueryChange,
                    placeholder = {
                        Text(
                            "Search title, \$ingredient, #tag...",
                            color = tokens.textSecondary,
                            fontSize = 13.sp
                        )
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(
                        onSearch = { focusManager.clearFocus() },
                        onDone = { focusManager.clearFocus() }
                    ),
                    trailingIcon = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(contentAlignment = Alignment.TopEnd) {
                                IconButton(onClick = onOpenFilterSheet) {
                                    Icon(
                                        Icons.Rounded.Tune,
                                        "Refine filters",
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
                            IconButton(onClick = {
                                onIncludeQueryChange("")
                                onExcludeQueryChange("")
                                onSearchExpandedChange(false)
                                searchHasBeenFocused = false
                                focusManager.clearFocus()
                            }) {
                                Icon(
                                    Icons.Rounded.Close,
                                    "Clear and close search",
                                    tint = tokens.textSecondary
                                )
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(searchFocusRequester)
                        .tourTarget(TourTargetId.SEARCH_INPUT_FIELD)
                        .onFocusChanged { focusState ->
                            if (focusState.isFocused) {
                                searchHasBeenFocused = true
                            } else if (searchHasBeenFocused) {
                                searchHasBeenFocused = false
                                if (includeQuery.isBlank() && excludeQuery.isBlank()) {
                                    onSearchExpandedChange(false)
                                }
                            }
                        },
                    shape = RoundedCornerShape((LocalOverlayChrome.current.cornerRadiusDp * 0.7f).coerceIn(4f, 20f).dp)
                )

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
                    OutlinedTextField(
                        value = excludeQuery,
                        onValueChange = onExcludeQueryChange,
                        placeholder = {
                            Text(
                                "Hide: \$peanuts, %oven, #spicy...",
                                color = tokens.textSecondary,
                                fontSize = 13.sp
                            )
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(
                            onSearch = { focusManager.clearFocus() },
                            onDone = { focusManager.clearFocus() }
                        ),
                        trailingIcon = {
                            if (excludeQuery.isNotEmpty()) {
                                IconButton(onClick = { onExcludeQueryChange(""); focusManager.clearFocus() }) {
                                    Icon(Icons.Rounded.Close, "Clear exclude", tint = tokens.textSecondary)
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape((LocalOverlayChrome.current.cornerRadiusDp * 0.7f).coerceIn(4f, 20f).dp)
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