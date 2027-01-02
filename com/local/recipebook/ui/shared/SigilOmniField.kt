/*
 * ARCH CONTRACT — SigilOmniField
 * Role: Compact single-line reusable tag/sigil omni-input with left sigil selector dropdown, prominent inline + add button, removable applied chips, and floating live-suggestion hint cloud.
 * Owns: Input buffer state, optional single-entry sigil lock (auto-clears on select/commit/clear to match all sigils), floating hint cloud visibility, and comma/Done commit handling.
 * Does NOT own: Persistence, recipe/meal mutation, or filter evaluation math (LibraryFilterEngine).
 * Depends on: ui.shared.LocalOverlayChrome, ui.shared.OverlayChrome, core.theme.LocalThemeTokens
 * Invariant: Always pair sigils with plain-English labels in the selector menu; keep layout strictly 1 line when idle with zero vertical layout jump from suggestions.
 */
package com.local.recipebook.ui.shared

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
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.PopupProperties
import com.local.recipebook.core.theme.LocalThemeTokens

data class SigilOption(
    val prefix: String,
    val label: String,
    val id: String = prefix
)

data class SigilSuggestionItem(
    val prefix: String,
    val value: String,
    val id: String? = null
) {
    val key: String get() = "$prefix:${(id ?: value).trim().lowercase()}"
    val displayText: String
        get() = when (prefix) {
            "[" -> "[$value]"
            "{" -> "{$value}"
            else -> "$prefix $value"
        }
    val rawToken: String
        get() = when (prefix) {
            "[" -> "[$value]"
            "{" -> "{$value}"
            else -> "$prefix$value"
        }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SigilOmniField(
    label: String? = null,
    accentColor: Color? = null,
    placeholder: String = "Search or tap # $ & @ to filter…",
    helperText: String? = null,
    sigils: List<SigilOption>,
    appliedItems: List<SigilSuggestionItem>,
    catalogItems: List<SigilSuggestionItem>,
    allowCreate: Boolean = true,
    defaultPrefix: String = sigils.firstOrNull()?.prefix ?: "#",
    onAddItem: (SigilSuggestionItem) -> Unit,
    onRemoveItem: (SigilSuggestionItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalThemeTokens.current
    val chrome = LocalOverlayChrome.current
    val tint = accentColor ?: tokens.accent
    val inputRadius = (chrome.cornerRadiusDp * 0.7f).coerceIn(4f, 20f).dp
    val pillRadius = (chrome.cornerRadiusDp * 0.45f).coerceIn(4f, 14f).dp
    val borderAlpha = chrome.hairlineBorderAlpha.coerceIn(0f, 1f)
    val softBorder = if (borderAlpha > 0f) {
        BorderStroke(OverlayChrome.InnerBorderWidth, tint.copy(alpha = (borderAlpha * 0.68f).coerceIn(0f, 1f)))
    } else null

    var query by remember { mutableStateOf("") }
    // null = unlocked (matches all sigils). Selecting a sigil locks it for this entry only.
    var lockedSigil by remember { mutableStateOf<String?>(null) }
    var showSigilMenu by remember { mutableStateOf(false) }
    var isFocused by remember { mutableStateOf(false) }
    var dismissCloudManually by remember { mutableStateOf(false) }

    val prefixes = remember(sigils) { sigils.map { it.prefix } }
    val appliedKeys = remember(appliedItems) { appliedItems.map { it.key }.toSet() }

    val parsedInput = remember(query, lockedSigil, prefixes) {
        val rawChunk = query.substringAfterLast(",").trim()
        val typedPrefix = prefixes.firstOrNull { rawChunk.startsWith(it) }
        val effectivePrefix = typedPrefix ?: lockedSigil
        val needle = if (typedPrefix != null) {
            rawChunk.removePrefix(typedPrefix).trim()
        } else {
            rawChunk
        }
        effectivePrefix to needle
    }

    val (activePrefixFilter, needle) = parsedInput
    val lowerNeedle = needle.lowercase()

    fun commitChunk(raw: String) {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return
        val matchedPrefix = prefixes.firstOrNull { trimmed.startsWith(it) }
        val prefix = matchedPrefix ?: lockedSigil ?: defaultPrefix
        val rawValue = if (matchedPrefix != null) trimmed.removePrefix(matchedPrefix).trim() else trimmed
        val normalizedValue = if (prefix == "#") rawValue.lowercase() else rawValue
        if (normalizedValue.isEmpty()) return

        val existing = catalogItems.firstOrNull {
            it.prefix == prefix && it.value.equals(normalizedValue, ignoreCase = true)
        }
        if (existing != null) {
            onAddItem(existing)
        } else if (allowCreate) {
            onAddItem(SigilSuggestionItem(prefix = prefix, value = normalizedValue))
        }
    }

    fun commitQueryBuffer() {
        query.split(",").forEach { commitChunk(it) }
        query = ""
        lockedSigil = null
        dismissCloudManually = true
    }

    val matchingHints = remember(catalogItems, appliedKeys, activePrefixFilter, lowerNeedle) {
        catalogItems
            .filter { it.key !in appliedKeys }
            .filter { activePrefixFilter == null || it.prefix == activePrefixFilter }
            .filter { lowerNeedle.isEmpty() || it.value.lowercase().contains(lowerNeedle) }
            .take(16)
    }

    val canCommitQuery = query.trim().isNotEmpty()
    val showHintCloud = !dismissCloudManually && (isFocused || query.isNotEmpty()) && matchingHints.isNotEmpty()

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (!label.isNullOrBlank()) {
            Text(
                text = label,
                color = tint,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium
            )
        }

        // 1. Applied removable chips strip (only takes space when items exist)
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
        }

        // 2. Single-line compact input + left sigil picker + right prominent Add button + floating hint cloud
        Box(modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = query,
                onValueChange = { updated ->
                    dismissCloudManually = false
                    if (updated.contains(",")) {
                        val parts = updated.split(",")
                        parts.dropLast(1).forEach { commitChunk(it) }
                        query = parts.last()
                        lockedSigil = null
                    } else {
                        query = updated
                        if (updated.isEmpty()) lockedSigil = null
                    }
                },
                placeholder = {
                    Text(
                        text = placeholder,
                        color = tokens.textSecondary,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { commitQueryBuffer() }),
                leadingIcon = {
                    Box {
                        Row(
                            modifier = Modifier
                                .padding(start = 6.dp)
                                .clickable { showSigilMenu = true }
                                .padding(horizontal = 6.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = activePrefixFilter ?: "All",
                                color = if (activePrefixFilter != null) tint else tokens.textSecondary,
                                fontSize = if (activePrefixFilter != null) 14.sp else 12.sp,
                                fontWeight = if (activePrefixFilter != null) FontWeight.Bold else FontWeight.Medium
                            )
                            Icon(
                                imageVector = Icons.Rounded.ArrowDropDown,
                                contentDescription = "Choose tag type",
                                tint = tint,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        DropdownMenu(
                            expanded = showSigilMenu,
                            onDismissRequest = { showSigilMenu = false },
                            containerColor = tokens.surfaceElevated
                        ) {
                            if (sigils.size > 1) {
                                val allActive = lockedSigil == null
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = "All types",
                                            color = if (allActive) tint else tokens.textPrimary,
                                            fontWeight = if (allActive) FontWeight.SemiBold else FontWeight.Normal,
                                            fontSize = 13.sp
                                        )
                                    },
                                    trailingIcon = if (allActive) {
                                        {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = null,
                                                tint = tint,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    } else null,
                                    onClick = {
                                        lockedSigil = null
                                        showSigilMenu = false
                                        dismissCloudManually = false
                                    }
                                )
                            }
                            sigils.forEach { sigil ->
                                val isActive = sigil.prefix == lockedSigil
                                DropdownMenuItem(
                                    text = {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text(
                                                text = sigil.prefix,
                                                color = if (isActive) tint else tokens.textPrimary,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 14.sp
                                            )
                                            Text(
                                                text = sigil.label,
                                                color = if (isActive) tint else tokens.textPrimary,
                                                fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal,
                                                fontSize = 13.sp
                                            )
                                        }
                                    },
                                    trailingIcon = if (isActive) {
                                        {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = null,
                                                tint = tint,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    } else null,
                                    onClick = {
                                        lockedSigil = if (lockedSigil == sigil.prefix) null else sigil.prefix
                                        showSigilMenu = false
                                        dismissCloudManually = false
                                    }
                                )
                            }
                        }
                    }
                },
                trailingIcon = {
                    Row(
                        modifier = Modifier.padding(end = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        if (query.isNotEmpty()) {
                            IconButton(
                                onClick = {
                                    query = ""
                                    lockedSigil = null
                                },
                                modifier = Modifier.size(30.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Clear input",
                                    tint = tokens.textSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                        FilledIconButton(
                            onClick = { commitQueryBuffer() },
                            enabled = canCommitQuery,
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = tint,
                                contentColor = tokens.background,
                                disabledContainerColor = tokens.surfaceElevated.copy(alpha = 0.5f),
                                disabledContentColor = tokens.textSecondary.copy(alpha = 0.4f)
                            ),
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "Add item",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = tokens.surfaceElevated.copy(alpha = 0.90f),
                    unfocusedContainerColor = tokens.surfaceElevated.copy(alpha = 0.84f),
                    focusedBorderColor = tint,
                    unfocusedBorderColor = tokens.border.copy(alpha = 0.85f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { state ->
                        isFocused = state.isFocused
                        if (state.isFocused) dismissCloudManually = false
                    },
                shape = RoundedCornerShape(inputRadius)
            )

            // Floating hint cloud (zero layout jump)
            DropdownMenu(
                expanded = showHintCloud,
                onDismissRequest = { dismissCloudManually = true },
                properties = PopupProperties(focusable = false),
                containerColor = tokens.surfaceElevated.copy(alpha = 0.96f),
                modifier = Modifier.fillMaxWidth(0.86f)
            ) {
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    matchingHints.forEach { hint ->
                        Surface(
                            modifier = Modifier.clickable {
                                onAddItem(hint)
                                query = ""
                                lockedSigil = null
                            },
                            shape = RoundedCornerShape(pillRadius),
                            color = tokens.surface,
                            border = softBorder
                        ) {
                            Text(
                                text = hint.displayText,
                                color = tokens.textPrimary,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }

        if (!helperText.isNullOrBlank()) {
            Text(
                text = helperText,
                color = tokens.textSecondary,
                fontSize = 11.sp
            )
        }
    }
}
