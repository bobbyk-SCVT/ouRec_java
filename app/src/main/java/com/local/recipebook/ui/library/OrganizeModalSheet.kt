package com.local.recipebook.ui.library

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.local.recipebook.core.theme.LocalThemeTokens

enum class OrganizeKind(val prefix: String, val label: String) {
    SHELF("+", "Shelf"),
    COLLECTION("&", "Collection"),
    MEAL("@", "Meal"),
    TAG("#", "Tag")
}

data class OrganizeChipItem(
    val kind: OrganizeKind,
    val value: String,
    val id: String? = null
) {
    val key: String get() = "${kind.name}:${(id ?: value).trim().lowercase()}"
    val displayText: String get() = "${kind.prefix} $value"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OrganizeModalSheet(
    title: String,
    allowedKinds: Set<OrganizeKind> = OrganizeKind.entries.toSet(),
    appliedItems: List<OrganizeChipItem>,
    availableShelves: List<OrganizeChipItem> = emptyList(),
    availableCollections: List<String> = emptyList(),
    availableMeals: List<String> = emptyList(),
    availableTags: List<String> = emptyList(),
    onAddItem: (OrganizeChipItem) -> Unit,
    onRemoveItem: (OrganizeChipItem) -> Unit,
    onDismiss: () -> Unit
) {
    val tokens = LocalThemeTokens.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var query by remember { mutableStateOf("") }
    var activeFilterKind by remember { mutableStateOf<OrganizeKind?>(null) }

    val orderedKinds = remember(allowedKinds) {
        OrganizeKind.entries.filter { it in allowedKinds }
    }
    val defaultKind = remember(orderedKinds) {
        when {
            OrganizeKind.TAG in orderedKinds -> OrganizeKind.TAG
            else -> orderedKinds.firstOrNull() ?: OrganizeKind.SHELF
        }
    }

    val parsedInput = remember(query, activeFilterKind, defaultKind) {
        val rawChunk = query.substringAfterLast(",").trim()
        val detectedKind = when {
            rawChunk.startsWith("+") && OrganizeKind.SHELF in allowedKinds -> OrganizeKind.SHELF
            rawChunk.startsWith("&") && OrganizeKind.COLLECTION in allowedKinds -> OrganizeKind.COLLECTION
            rawChunk.startsWith("@") && OrganizeKind.MEAL in allowedKinds -> OrganizeKind.MEAL
            rawChunk.startsWith("#") && OrganizeKind.TAG in allowedKinds -> OrganizeKind.TAG
            else -> activeFilterKind
        }
        val needle = if (rawChunk.length > 1 && rawChunk.first().toString() in orderedKinds.map { it.prefix }) {
            rawChunk.drop(1).trim()
        } else {
            rawChunk
        }
        detectedKind to needle
    }

    val appliedKeys = remember(appliedItems) { appliedItems.map { it.key }.toSet() }

    val catalogItems = remember(
        orderedKinds,
        availableShelves,
        availableCollections,
        availableMeals,
        availableTags
    ) {
        buildList {
            if (OrganizeKind.SHELF in orderedKinds) {
                addAll(availableShelves.map { it.copy(kind = OrganizeKind.SHELF) })
            }
            if (OrganizeKind.COLLECTION in orderedKinds) {
                availableCollections
                    .map { it.trim().removePrefix("&").trim() }
                    .filter { it.isNotEmpty() }
                    .distinctBy { it.lowercase() }
                    .forEach { add(OrganizeChipItem(OrganizeKind.COLLECTION, it)) }
            }
            if (OrganizeKind.MEAL in orderedKinds) {
                availableMeals
                    .map { it.trim().removePrefix("@").trim() }
                    .filter { it.isNotEmpty() }
                    .distinctBy { it.lowercase() }
                    .forEach { add(OrganizeChipItem(OrganizeKind.MEAL, it)) }
            }
            if (OrganizeKind.TAG in orderedKinds) {
                availableTags
                    .map { it.trim().removePrefix("#").trim().lowercase() }
                    .filter { it.isNotEmpty() }
                    .distinct()
                    .forEach { add(OrganizeChipItem(OrganizeKind.TAG, it)) }
            }
        }
    }

    fun commitChunk(raw: String) {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return
        val matchedKind = orderedKinds.firstOrNull { trimmed.startsWith(it.prefix) }
        val kind = matchedKind ?: activeFilterKind ?: defaultKind
        val rawValue = if (matchedKind != null) trimmed.removePrefix(matchedKind.prefix).trim() else trimmed
        val normalizedValue = if (kind == OrganizeKind.TAG) rawValue.lowercase() else rawValue
        if (normalizedValue.isEmpty()) return

        val existingMatch = catalogItems.firstOrNull {
            it.kind == kind && it.value.equals(normalizedValue, ignoreCase = true)
        }
        onAddItem(existingMatch ?: OrganizeChipItem(kind, normalizedValue))
    }

    fun commitQueryBuffer() {
        query.split(",").forEach { commitChunk(it) }
        query = ""
    }

    val (lockedKind, needle) = parsedInput
    val lowerNeedle = needle.lowercase()

    val matchingHints = remember(catalogItems, appliedKeys, lockedKind, lowerNeedle) {
        catalogItems
            .filter { it.key !in appliedKeys }
            .filter { lockedKind == null || it.kind == lockedKind }
            .filter { lowerNeedle.isEmpty() || it.value.lowercase().contains(lowerNeedle) }
            .let { list ->
                if (lockedKind != null || lowerNeedle.isNotEmpty()) {
                    list.take(18)
                } else {
                    // Interleave across kinds when browsing with an empty query
                    val byKind = list.groupBy { it.kind }
                    val maxDepth = byKind.values.maxOfOrNull { it.size } ?: 0
                    buildList {
                        for (i in 0 until maxDepth) {
                            for (k in orderedKinds) {
                                byKind[k]?.getOrNull(i)?.let { add(it) }
                            }
                        }
                    }.take(18)
                }
            }
    }

    val createCandidate = remember(needle, lockedKind, defaultKind, catalogItems, appliedKeys) {
        val clean = if ((lockedKind ?: defaultKind) == OrganizeKind.TAG) needle.lowercase() else needle
        if (clean.isEmpty()) {
            null
        } else {
            val kind = lockedKind ?: defaultKind
            val candidate = OrganizeChipItem(kind, clean)
            val alreadyExists = candidate.key in appliedKeys ||
                    catalogItems.any { it.kind == kind && it.value.equals(clean, ignoreCase = true) }
            if (alreadyExists) null else candidate
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = tokens.surface,
        dragHandle = { BottomSheetDefaults.DragHandle(color = tokens.border) }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    color = tokens.textPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = {
                        if (query.isNotBlank()) commitQueryBuffer()
                        onDismiss()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = tokens.accent),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    modifier = Modifier.height(34.dp)
                ) {
                    Text("Done", color = tokens.background, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }

            // 1. Single scrolling Applied strip (tap to remove)
            if (appliedItems.isNotEmpty()) {
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(appliedItems, key = { "applied_${it.key}" }) { item ->
                        InputChip(
                            selected = true,
                            onClick = { onRemoveItem(item) },
                            label = {
                                Text(
                                    text = item.displayText,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            trailingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Remove ${item.displayText}",
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        )
                    }
                }
            } else {
                Text(
                    text = "Nothing applied yet — type or tap a hint below.",
                    color = tokens.textSecondary,
                    fontSize = 12.sp
                )
            }

            // 2. Smart omni-input
            OutlinedTextField(
                value = query,
                onValueChange = { updated ->
                    if (updated.contains(",")) {
                        val parts = updated.split(",")
                        parts.dropLast(1).forEach { commitChunk(it) }
                        query = parts.last()
                    } else {
                        query = updated
                    }
                },
                placeholder = {
                    val hint = orderedKinds.joinToString(", ") { "${it.prefix} ${it.label}" }
                    Text(
                        text = "Filter or add ($hint)...",
                        color = tokens.textSecondary,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { commitQueryBuffer() }),
                trailingIcon = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (query.isNotBlank()) {
                            IconButton(onClick = { commitQueryBuffer() }, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Rounded.Add, "Add item", tint = tokens.accent, modifier = Modifier.size(20.dp))
                            }
                            IconButton(onClick = { query = "" }, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Rounded.Close, "Clear input", tint = tokens.textSecondary, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )

            // 3. Single unified hint row: 1-tap sigil toggles + live mixed/filtered hints
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items(orderedKinds, key = { "toggle_${it.name}" }) { kind ->
                    val isSelected = activeFilterKind == kind || lockedKind == kind
                    Surface(
                        modifier = Modifier.clickable {
                            activeFilterKind = if (activeFilterKind == kind) null else kind
                        },
                        shape = RoundedCornerShape(8.dp),
                        color = if (isSelected) tokens.accent.copy(alpha = 0.18f) else tokens.surfaceElevated,
                        border = BorderStroke(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (isSelected) tokens.accent else tokens.border
                        )
                    ) {
                        Text(
                            text = kind.prefix,
                            color = if (isSelected) tokens.accent else tokens.textPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }

                createCandidate?.let { candidate ->
                    item(key = "create_${candidate.key}") {
                        AssistChip(
                            onClick = {
                                onAddItem(candidate)
                                query = ""
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = null,
                                    tint = tokens.accent,
                                    modifier = Modifier.size(15.dp)
                                )
                            },
                            label = {
                                Text(
                                    text = "Create ${candidate.displayText}",
                                    color = tokens.accent,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1
                                )
                            }
                        )
                    }
                }

                items(matchingHints, key = { "hint_${it.key}" }) { hint ->
                    FilterChip(
                        selected = false,
                        onClick = {
                            onAddItem(hint)
                            query = ""
                        },
                        label = {
                            Text(
                                text = hint.displayText,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    )
                }
            }
        }
    }
}