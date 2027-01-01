/*
 * ARCH CONTRACT — MealPlanGroceriesTab
 * Role: Displays day-filter chips, the persistent Running List card, shared Copy/QR/Share export actions, and aisle-grouped checklist.
 * Owns: Day selection chips, Running List expand/include UI, and fallback export map when only Running List items exist.
 * Does NOT own: Grocery aggregation math (ShoppingListGenerator) or persistent storage (RecipeBookAppState).
 * Depends on: domain.grocery.ShoppingListGenerator, domain.export.RecipeExporter, domain.export.RecipeQrCodec, ui.shared.LocalOverlayChrome
 * Invariant: Always expose Copy / QR Code / Share whenever either scheduled meal groceries OR persistent Running List items exist.
 */
/*
 * FILE MAP
 * - MealPlanGroceryActionRow: shared Copy / QR Code / Share action row
 * - MealPlanGroceriesTab: day filter chips, persistent Running List card, and aisle-grouped checklist
 */
package com.local.recipebook.ui.library

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.local.recipebook.core.branding.BrandSkin
import com.local.recipebook.core.theme.LocalThemeTokens
import com.local.recipebook.ui.shared.LocalOverlayChrome
import com.local.recipebook.ui.shared.OverlayChrome
import com.local.recipebook.data.storage.OngoingGroceryItem
import com.local.recipebook.domain.export.RecipeExporter
import com.local.recipebook.domain.export.RecipeQrCodec
import com.local.recipebook.domain.grocery.GroceryItem
import com.local.recipebook.domain.grocery.ShoppingListGenerator
import java.text.DecimalFormat
import java.time.LocalDate

@Composable
internal fun MealPlanGroceryActionRow(
    itemsMap: Map<String, List<GroceryItem>>,
    checkedGroceries: Set<String>,
    brand: BrandSkin,
    scopeLabel: String,
    onQrGenerated: (Bitmap) -> Unit
) {
    val tokens = LocalThemeTokens.current
    val context = LocalContext.current

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        OutlinedButton(
            onClick = {
                val text = ShoppingListGenerator.formatAsChecklistText(
                    groupedItems = itemsMap,
                    checkedKeys = checkedGroceries,
                    brand = brand,
                    scopeLabel = scopeLabel
                )
                RecipeExporter.copyToClipboard(context, "Grocery List ($scopeLabel)", text)
            },
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.ContentCopy,
                contentDescription = "Copy list",
                tint = tokens.accent,
                modifier = Modifier.size(15.dp)
            )
            Spacer(Modifier.width(4.dp))
            Text("Copy", color = tokens.accent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        }

        OutlinedButton(
            onClick = {
                val text = ShoppingListGenerator.formatAsChecklistText(
                    groupedItems = itemsMap,
                    checkedKeys = checkedGroceries,
                    brand = brand,
                    scopeLabel = scopeLabel
                )
                RecipeQrCodec.generateQrBitmap(text.take(1800), sizePx = 680)
                    .onSuccess(onQrGenerated)
            },
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.QrCode2,
                contentDescription = "Grocery QR Code",
                tint = tokens.accent,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(4.dp))
            Text("QR Code", color = tokens.accent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        }

        Button(
            onClick = {
                val text = ShoppingListGenerator.formatAsChecklistText(
                    groupedItems = itemsMap,
                    checkedKeys = checkedGroceries,
                    brand = brand,
                    scopeLabel = scopeLabel
                )
                RecipeExporter.launchTextShare(
                    context = context,
                    title = "${brand.fullDisplayName} Grocery List ($scopeLabel)",
                    text = text
                )
            },
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
            colors = ButtonDefaults.buttonColors(containerColor = tokens.accent)
        ) {
            Icon(
                imageVector = Icons.Rounded.IosShare,
                contentDescription = "Share list",
                tint = tokens.background,
                modifier = Modifier.size(15.dp)
            )
            Spacer(Modifier.width(4.dp))
            Text("Share", color = tokens.background, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
internal fun MealPlanGroceriesTab(
    visibleDates: List<LocalDate>,
    rangeLabel: String,
    selectedGroceryDateKeys: Set<String>,
    flattenedMealPlan: Map<String, List<String>>,
    ongoingGroceryItems: List<OngoingGroceryItem>,
    includeOngoingInGroceries: Boolean,
    isRunningListExpanded: Boolean,
    groupedGroceries: Map<String, List<GroceryItem>>,
    groceryScopeLabel: String,
    checkedGroceries: Set<String>,
    brand: BrandSkin,
    qtyFormat: DecimalFormat,
    onSelectedGroceryDateKeysChange: (Set<String>) -> Unit,
    onToggleRunningListExpanded: () -> Unit,
    onIncludeOngoingChange: (Boolean) -> Unit,
    onAddRunningListItem: () -> Unit,
    onEditRunningListItem: (OngoingGroceryItem) -> Unit,
    onUpdateOngoingGroceryItems: (List<OngoingGroceryItem>) -> Unit,
    onUpdateCheckedGroceries: (Set<String>) -> Unit,
    onRequestDelete: (PendingDeleteAction) -> Unit,
    onQrGenerated: (Bitmap) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalThemeTokens.current

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            item {
                FilterChip(
                    selected = selectedGroceryDateKeys.isEmpty(),
                    onClick = { onSelectedGroceryDateKeysChange(emptySet()) },
                    label = { Text("All 7 Days", fontSize = 11.sp) }
                )
            }
            items(visibleDates, key = { "gc_${it}" }) { date ->
                val dateKey = date.format(MP_ISO_DATE_FMT)
                val hasItems = flattenedMealPlan[dateKey].orEmpty().isNotEmpty()
                val isSelected = dateKey in selectedGroceryDateKeys
                FilterChip(
                    selected = isSelected,
                    onClick = {
                        onSelectedGroceryDateKeysChange(
                            if (isSelected) selectedGroceryDateKeys - dateKey else selectedGroceryDateKeys + dateKey
                        )
                    },
                    label = {
                        Text(
                            text = if (hasItems) "${date.format(MP_CHIP_DAY_FMT)} •" else date.format(MP_CHIP_DAY_FMT),
                            fontSize = 11.sp
                        )
                    }
                )
            }
        }

        Surface(
            color = tokens.surfaceElevated,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(
                1.dp,
                if (includeOngoingInGroceries) tokens.accent.copy(alpha = 0.65f) else tokens.border
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onToggleRunningListExpanded() },
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = "Running List (${ongoingGroceryItems.size})",
                            color = if (includeOngoingInGroceries) tokens.accent else tokens.textPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Icon(
                            imageVector = if (isRunningListExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = "Toggle running list",
                            tint = tokens.textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        IconButton(
                            onClick = onAddRunningListItem,
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "Add running list item",
                                tint = tokens.accent,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Text(
                            text = "Include",
                            color = tokens.textSecondary,
                            fontSize = 11.sp
                        )
                        Switch(
                            checked = includeOngoingInGroceries,
                            onCheckedChange = onIncludeOngoingChange
                        )
                    }
                }

                if (isRunningListExpanded) {
                    HorizontalDivider(color = tokens.border)
                    if (ongoingGroceryItems.isEmpty()) {
                        Text(
                            text = "No staples or extras saved yet. Tap + to add one.",
                            color = tokens.textSecondary,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(vertical = 4.dp)
                        )
                    } else {
                        ongoingGroceryItems.forEach { ongoing ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onEditRunningListItem(ongoing) }
                                    .padding(vertical = 3.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = ongoing.name,
                                        color = tokens.textPrimary,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = ongoing.category,
                                        color = tokens.textSecondary,
                                        fontSize = 10.sp
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        onRequestDelete(
                                            PendingDeleteAction(
                                                title = "Delete Item?",
                                                message = "Remove \"${ongoing.name}\" from your Running List?",
                                                confirmLabel = "Delete",
                                                onConfirm = {
                                                    val key = ongoingGroceryKey(ongoing)
                                                    onUpdateOngoingGroceryItems(ongoingGroceryItems.filterNot { it.id == ongoing.id })
                                                    if (key in checkedGroceries) {
                                                        onUpdateCheckedGroceries(checkedGroceries - key)
                                                    }
                                                }
                                            )
                                        )
                                    },
                                    modifier = Modifier.size(24.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Remove ${ongoing.name}",
                                        tint = tokens.textSecondary,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        val runningListOnlyMap = if (groupedGroceries.isEmpty() && ongoingGroceryItems.isNotEmpty()) {
            ongoingGroceryItems
                .groupBy { it.category.ifBlank { "Other" } }
                .mapValues { (_, list) ->
                    list.map { ongoing ->
                        GroceryItem(
                            key = ongoingGroceryKey(ongoing),
                            name = ongoing.name,
                            category = ongoing.category.ifBlank { "Other" },
                            totalQty = 0.0,
                            unit = "",
                            recipeSources = listOf("Running List")
                        )
                    }
                }
        } else emptyMap()

        val exportItemsMap = if (groupedGroceries.isNotEmpty()) groupedGroceries else runningListOnlyMap
        val exportScopeLabel = if (groupedGroceries.isNotEmpty()) groceryScopeLabel else "Running List"

        if (exportItemsMap.isNotEmpty()) {
            MealPlanGroceryActionRow(
                itemsMap = exportItemsMap,
                checkedGroceries = checkedGroceries,
                brand = brand,
                scopeLabel = exportScopeLabel,
                onQrGenerated = onQrGenerated
            )
        }

        if (groupedGroceries.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (selectedGroceryDateKeys.isEmpty()) {
                        "Assign meals or recipes to $rangeLabel (or toggle Include on your Running List) to build your grocery list."
                    } else {
                        "No ingredients scheduled for the selected day(s)."
                    },
                    color = tokens.textSecondary,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(horizontal = 12.dp)
                )
            }
        } else {

            if (checkedGroceries.isNotEmpty()) {
                val checkedOngoingCount = ongoingGroceryItems.count { ongoingGroceryKey(it) in checkedGroceries }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (checkedOngoingCount > 0 && includeOngoingInGroceries) {
                        TextButton(
                            onClick = {
                                onRequestDelete(
                                    PendingDeleteAction(
                                        title = "Clear Bought Items?",
                                        message = "Delete $checkedOngoingCount checked item(s) from your Running List?",
                                        confirmLabel = "Clear",
                                        onConfirm = {
                                            val keysToRemove = ongoingGroceryItems
                                                .filter { ongoingGroceryKey(it) in checkedGroceries }
                                                .map { ongoingGroceryKey(it) }
                                                .toSet()
                                            onUpdateOngoingGroceryItems(
                                                ongoingGroceryItems.filterNot { ongoingGroceryKey(it) in keysToRemove }
                                            )
                                            onUpdateCheckedGroceries(checkedGroceries - keysToRemove)
                                        }
                                    )
                                )
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                            modifier = Modifier.height(26.dp)
                        ) {
                            Text(
                                "Clear Bought from Running List ($checkedOngoingCount)",
                                color = tokens.accent,
                                fontSize = 11.sp
                            )
                        }
                    }
                    TextButton(
                        onClick = { onUpdateCheckedGroceries(emptySet()) },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                        modifier = Modifier.height(26.dp)
                    ) {
                        Text("Uncheck All (${checkedGroceries.size})", color = tokens.textSecondary, fontSize = 11.sp)
                    }
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                contentPadding = PaddingValues(bottom = 28.dp)
            ) {
                groupedGroceries.forEach { (category, itemsInCategory) ->
                    item(key = "cat_$category") {
                        Text(
                            text = category.uppercase(),
                            color = tokens.accent,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(top = 6.dp, bottom = 2.dp)
                        )
                    }

                    items(itemsInCategory, key = { it.key }) { item ->
                        val isChecked = item.key in checkedGroceries
                        val matchingOngoing = if (item.key.startsWith("ongoing_")) {
                            ongoingGroceryItems.firstOrNull { ongoingGroceryKey(it) == item.key }
                        } else null

                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onUpdateCheckedGroceries(
                                        if (isChecked) checkedGroceries - item.key else checkedGroceries + item.key
                                    )
                                },
                            color = tokens.surfaceElevated,
                            shape = RoundedCornerShape(10.dp),
                            border = if (LocalOverlayChrome.current.hairlineBorderAlpha > 0f) BorderStroke(OverlayChrome.InnerBorderWidth, tokens.accent.copy(alpha = (LocalOverlayChrome.current.hairlineBorderAlpha * 0.68f).coerceIn(0f, 1f))) else null
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Checkbox(
                                    checked = isChecked,
                                    onCheckedChange = {
                                        onUpdateCheckedGroceries(
                                            if (isChecked) checkedGroceries - item.key else checkedGroceries + item.key
                                        )
                                    }
                                )
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .then(
                                            if (matchingOngoing != null) {
                                                Modifier.clickable { onEditRunningListItem(matchingOngoing) }
                                            } else Modifier
                                        )
                                ) {
                                    Text(
                                        text = if (matchingOngoing != null) matchingOngoing.name else item.formatLine(qtyFormat),
                                        color = if (isChecked) tokens.textSecondary else tokens.textPrimary,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Medium,
                                        textDecoration = if (isChecked) TextDecoration.LineThrough else TextDecoration.None
                                    )
                                    if (item.recipeSources.isNotEmpty()) {
                                        Text(
                                            text = item.recipeSources.joinToString(", "),
                                            color = if (matchingOngoing != null) tokens.accent else tokens.textSecondary,
                                            fontSize = 11.sp
                                        )
                                    }
                                }
                                if (matchingOngoing != null) {
                                    IconButton(
                                        onClick = {
                                            onRequestDelete(
                                                PendingDeleteAction(
                                                    title = "Delete Item?",
                                                    message = "Remove \"${matchingOngoing.name}\" from your Running List?",
                                                    confirmLabel = "Delete",
                                                    onConfirm = {
                                                        onUpdateOngoingGroceryItems(
                                                            ongoingGroceryItems.filterNot { it.id == matchingOngoing.id }
                                                        )
                                                        if (item.key in checkedGroceries) {
                                                            onUpdateCheckedGroceries(checkedGroceries - item.key)
                                                        }
                                                    }
                                                )
                                            )
                                        },
                                        modifier = Modifier.size(24.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Remove ${matchingOngoing.name}",
                                            tint = tokens.textSecondary,
                                            modifier = Modifier.size(16.dp)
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
