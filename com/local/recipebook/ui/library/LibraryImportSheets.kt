/*
 * ARCH CONTRACT — LibraryImportSheets
 * Role: Unified entry sheet (ImportActionSheet) and supporting import/clone/rename dialogs.
 * Owns: Context-descriptor tiles routing photos/docs to the unified Scan Queue and text to SharedIntakeSheet.
 * Does NOT own: Queue execution (BookScanQueueRunner), triage classification (SharedIntakeClassifier), or modal hosting (BooksModalHost).
 * Depends on: ui.shared.BrandedOverlayFrame, ui.shared.WispyPrimaryButton, ui.shared.WispyGhostButton, ui.tour.tourTarget
 * Invariant: One photo/doc intake path (Scan Queue) and one text intake path (SharedIntakeSheet); explicit bundle files bypass triage.
 */
package com.local.recipebook.ui.library

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.NoteAdd
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import com.local.recipebook.core.branding.BrandSkin
import com.local.recipebook.core.modal.TourTargetId
import com.local.recipebook.core.theme.LocalThemeTokens
import com.local.recipebook.ui.tour.tourTarget
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.local.recipebook.ui.shared.BrandedOverlayFrame
import com.local.recipebook.ui.shared.LocalOverlayChrome
import com.local.recipebook.ui.shared.OverlayChrome
import com.local.recipebook.ui.shared.WispyGhostButton
import com.local.recipebook.ui.shared.WispyHairlineDivider
import com.local.recipebook.ui.shared.WispyPrimaryButton
import com.local.recipebook.data.schema.Recipe
import com.local.recipebook.data.storage.ImportDuplicateMode
import androidx.compose.material.icons.automirrored.rounded.MenuBook

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImportActionSheet(
    brand: BrandSkin,
    hasApiKey: Boolean,
    hasRecipes: Boolean,
    onDismiss: () -> Unit,
    onOpenApiKey: () -> Unit,
    onCameraScan: () -> Unit,
    onImportWholeBook: () -> Unit = {},
    onGalleryPhotos: () -> Unit,
    onScanQrCamera: () -> Unit,
    onOpenUrlImport: () -> Unit,
    onOpenPasteImport: () -> Unit,
    onCreateBlank: () -> Unit,
    onCopyExisting: () -> Unit,
    onImportBundleFile: () -> Unit,
    onScanQrGallery: () -> Unit,
    onSmartImport: () -> Unit = {}
) {
    val tokens = LocalThemeTokens.current
    BrandedOverlayFrame(
        brand = brand,
        onDismiss = onDismiss,
        heightFraction = 0.78f,
        watermarkText = brand.fullDisplayName
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Add to ${brand.fullDisplayName}",
                    color = tokens.textPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
                TextButton(
                    onClick = onOpenApiKey,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                    modifier = Modifier
                        .height(30.dp)
                        .tourTarget(TourTargetId.IMPORT_SET_AI_KEY)
                ) {
                    Text(
                        text = if (hasApiKey) "AI Key Set ✓" else "Set AI Key",
                        color = tokens.accent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            WispyPrimaryButton(
                text = "Scan Page(s)",
                onClick = onImportWholeBook,
                modifier = Modifier.fillMaxWidth().height(50.dp)
            )

            WispyGhostButton(
                text = "Paste or Smart Import",
                onClick = onSmartImport,
                modifier = Modifier.fillMaxWidth().height(46.dp)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ImportGridTile(
                    icon = Icons.Rounded.PhotoLibrary,
                    label = "From Photos",
                    modifier = Modifier.weight(1f),
                    onClick = onGalleryPhotos
                )
                ImportGridTile(
                    icon = Icons.Rounded.QrCodeScanner,
                    label = "Scan QR",
                    modifier = Modifier.weight(1f),
                    onClick = onScanQrCamera
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ImportGridTile(
                    icon = Icons.Rounded.Link,
                    label = "From Web Link",
                    modifier = Modifier.weight(1f),
                    onClick = onOpenUrlImport
                )
                ImportGridTile(
                    icon = Icons.AutoMirrored.Rounded.NoteAdd,
                    label = "Blank Recipe",
                    modifier = Modifier.weight(1f),
                    onClick = onCreateBlank
                )
            }

            if (hasRecipes) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ImportGridTile(
                        icon = Icons.Rounded.ContentCopy,
                        label = "Copy Existing",
                        modifier = Modifier.fillMaxWidth(),
                        onClick = onCopyExisting
                    )
                }
            }

            WispyHairlineDivider()

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onImportBundleFile) {
                    Text(
                        text = "Import File (${brand.bookExtension})",
                        color = tokens.textSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Text("•", color = tokens.border)
                TextButton(onClick = onScanQrGallery) {
                    Icon(
                        imageVector = Icons.Rounded.QrCode2,
                        contentDescription = null,
                        tint = tokens.textSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "QR Photo",
                        color = tokens.textSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
fun CloneRecipeDialog(
    recipes: List<Recipe>,
    nutritionEnabled: Boolean,
    onSelectRecipe: (Recipe) -> Unit,
    onDismiss: () -> Unit
) {
    val tokens = LocalThemeTokens.current
    var cloneQuery by remember { mutableStateOf("") }
    var cloneBook by remember { mutableStateOf("All") }

    val bookOptions = remember(recipes) {
        listOf("All") + recipes.map { it.bookTitle.ifBlank { "Uncategorized" } }.distinct()
    }

    val matchingRecipes = remember(recipes, cloneQuery, cloneBook) {
        recipes.filter { rec ->
            val book = rec.bookTitle.ifBlank { "Uncategorized" }
            val matchesBook = cloneBook == "All" || book == cloneBook
            val q = cloneQuery.trim().removePrefix("#").lowercase()
            val matchesQuery = q.isEmpty() ||
                    rec.title.lowercase().contains(q) ||
                    rec.tags.any { it.lowercase().contains(q) } ||
                    rec.ingredients.any { it.name.lowercase().contains(q) } ||
                    rec.equipment.any { it.name.lowercase().contains(q) }
            matchesBook && matchesQuery
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = tokens.surface,
        title = { Text("Copy Existing Recipe", color = tokens.textPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = cloneQuery,
                    onValueChange = { cloneQuery = it },
                    placeholder = { Text("Search title, ingredient, equipment, or #tag...", fontSize = 13.sp) },
                    singleLine = true,
                    trailingIcon = {
                        if (cloneQuery.isNotEmpty()) {
                            IconButton(onClick = { cloneQuery = "" }) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Clear search",
                                    tint = tokens.textSecondary
                                )
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp)
                )

                if (bookOptions.size > 2) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(bookOptions) { book ->
                            FilterChip(
                                selected = book == cloneBook,
                                onClick = { cloneBook = book },
                                label = { Text(book, fontSize = 11.sp) }
                            )
                        }
                    }
                }

                if (matchingRecipes.isEmpty()) {
                    Text(
                        text = "No matching recipes found.",
                        color = tokens.textSecondary,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(vertical = 12.dp)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.heightIn(max = 280.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(matchingRecipes, key = { it.id }) { rec ->
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelectRecipe(rec) },
                                color = tokens.surfaceElevated,
                                shape = RoundedCornerShape(10.dp),
                                border = if (LocalOverlayChrome.current.hairlineBorderAlpha > 0f) BorderStroke(OverlayChrome.InnerBorderWidth, tokens.accent.copy(alpha = (LocalOverlayChrome.current.hairlineBorderAlpha * 0.68f).coerceIn(0f, 1f))) else null
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = rec.title,
                                        color = tokens.textPrimary,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 14.sp
                                    )
                                    val macroSnippet = if (nutritionEnabled && rec.nutrition != null) {
                                        " • ${rec.nutrition.caloriesPerServing} kcal, ${rec.nutrition.proteinGrams}g P"
                                    } else ""
                                    Text(
                                        text = "${rec.bookTitle} • ${rec.totalMinutes}m$macroSnippet",
                                        color = tokens.textSecondary,
                                        fontSize = 11.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = tokens.textSecondary)
            }
        }
    )
}

@Composable
fun UrlImportDialog(
    brand: BrandSkin,
    urlText: String,
    onUrlChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onDismiss: () -> Unit
) {
    val tokens = LocalThemeTokens.current
    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
        containerColor = tokens.surface,
        title = { Text("Import Recipe from URL", color = tokens.textPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Paste a recipe link (or tap Share → ${brand.fullDisplayName} directly from Chrome or Samsung Internet).",
                    color = tokens.textSecondary,
                    fontSize = 13.sp
                )
                OutlinedTextField(
                    value = urlText,
                    onValueChange = onUrlChange,
                    placeholder = { Text("https://www.seriouseats.com/...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = urlText.isNotBlank(),
                onClick = onSubmit,
                colors = ButtonDefaults.buttonColors(containerColor = tokens.accent)
            ) {
                Text("Fetch Recipe", color = tokens.background, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = tokens.textSecondary)
            }
        }
    )
}

@Composable
fun ApiKeyDialog(
    apiKey: String,
    onApiKeyChange: (String) -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit
) {
    val tokens = LocalThemeTokens.current
    val uriHandler = LocalUriHandler.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = tokens.surface,
        title = { Text("Gemini Vision API Key", color = tokens.textPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Stored locally on your device only. Used exclusively when you choose AI Vision to transcribe handwritten recipe cards.",
                    color = tokens.textSecondary,
                    fontSize = 13.sp
                )
                OutlinedButton(
                    onClick = { uriHandler.openUri("https://aistudio.google.com/api-keys") },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Get Free API Key in Google AI Studio ↗", color = tokens.accent, fontWeight = FontWeight.SemiBold)
                }
                OutlinedTextField(
                    value = apiKey,
                    onValueChange = onApiKeyChange,
                    label = { Text("Paste AIza... API Key") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onSave,
                colors = ButtonDefaults.buttonColors(containerColor = tokens.accent)
            ) {
                Text("Save Key", color = tokens.background, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = tokens.textSecondary)
            }
        }
    )
}

@Composable
fun PasteImportDialog(
    rawText: String,
    onTextChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onDismiss: () -> Unit
) {
    val tokens = LocalThemeTokens.current
    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
        containerColor = tokens.surface,
        title = { Text("Paste Recipe Text", color = tokens.textPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Paste a recipe from Notes, messages, or a webpage. Ingredients, timers, and step links will auto-populate.",
                    color = tokens.textSecondary,
                    fontSize = 13.sp
                )
                OutlinedTextField(
                    value = rawText,
                    onValueChange = onTextChange,
                    placeholder = { Text("Title\nIngredients:\n2 cups flour...\nInstructions:\n1. Bake for 20 minutes...") },
                    minLines = 6,
                    maxLines = 12,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = rawText.isNotBlank(),
                onClick = onSubmit,
                colors = ButtonDefaults.buttonColors(containerColor = tokens.accent)
            ) {
                Text("Parse & Review", color = tokens.background, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = tokens.textSecondary)
            }
        }
    )
}

@Composable
fun RenameCollectionDialog(
    oldName: String,
    draftName: String,
    onNameChange: (String) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val tokens = LocalThemeTokens.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = tokens.surface,
        title = { Text("Rename Collection", color = tokens.textPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "All recipes in \"$oldName\" will move to the new collection name:",
                    color = tokens.textSecondary,
                    fontSize = 13.sp
                )
                OutlinedTextField(
                    value = draftName,
                    onValueChange = onNameChange,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = draftName.trim().isNotEmpty(),
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = tokens.accent)
            ) {
                Text("Rename", color = tokens.background, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = tokens.textSecondary)
            }
        }
    )
}

@Composable
fun DuplicateImportDialog(
    duplicateCount: Int,
    totalCount: Int,
    onChooseMode: (ImportDuplicateMode) -> Unit,
    onDismiss: () -> Unit
) {
    val tokens = LocalThemeTokens.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = tokens.surface,
        title = { Text("Duplicate Recipes Found", color = tokens.textPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Text(
                text = "$duplicateCount of $totalCount recipe(s) in this file already exist in your library. How would you like to import them?",
                color = tokens.textSecondary,
                fontSize = 13.sp
            )
        },
        confirmButton = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = { onChooseMode(ImportDuplicateMode.SKIP_DUPLICATES) },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = tokens.accent)
                ) {
                    Text("Skip Duplicates (New Only)", color = tokens.background, fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = { onChooseMode(ImportDuplicateMode.UPDATE_EXISTING) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Update Existing Recipes", color = tokens.textPrimary)
                }
                OutlinedButton(
                    onClick = { onChooseMode(ImportDuplicateMode.KEEP_BOTH) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Keep Both Copies", color = tokens.textPrimary)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = tokens.textSecondary)
            }
        }
    )
}

@Composable
fun DiscardConfirmDialog(
    message: String,
    onDiscard: () -> Unit,
    onKeepEditing: () -> Unit
) {
    val tokens = LocalThemeTokens.current
    AlertDialog(
        onDismissRequest = onKeepEditing,
        containerColor = tokens.surface,
        title = { Text("Discard changes?", color = tokens.textPrimary, fontWeight = FontWeight.Bold) },
        text = { Text(message, color = tokens.textSecondary, fontSize = 13.sp) },
        confirmButton = {
            TextButton(onClick = onDiscard) {
                Text("Discard", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onKeepEditing) {
                Text("Keep Editing", color = tokens.accent, fontWeight = FontWeight.SemiBold)
            }
        }
    )
}

@Composable
private fun ImportGridTile(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val tokens = LocalThemeTokens.current
    Surface(
        modifier = modifier
            .height(74.dp)
            .clickable(onClick = onClick),
        color = tokens.surfaceElevated,
        shape = RoundedCornerShape(14.dp),
        border = if (LocalOverlayChrome.current.hairlineBorderAlpha > 0f) BorderStroke(OverlayChrome.InnerBorderWidth, tokens.accent.copy(alpha = (LocalOverlayChrome.current.hairlineBorderAlpha * 0.68f).coerceIn(0f, 1f))) else null
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tokens.accent,
                modifier = Modifier.size(22.dp)
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = label,
                color = tokens.textPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
        }
    }
}
