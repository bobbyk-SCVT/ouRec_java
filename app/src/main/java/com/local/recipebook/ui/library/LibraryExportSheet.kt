/*
 * FILE MAP
 * - LibraryExportSheet: wispy branded overlay (BrandedOverlayFrame) for Share & Export
 * - Standardized <brand-slug>-<export-slug>-<date>.json.zip naming with editable base name override
 * - Hidden ExportProfile presets with default-safe includeNotes / redactPrivateNotes gating
 */
package com.local.recipebook.ui.library

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.local.recipebook.core.branding.BrandSkin
import com.local.recipebook.core.theme.LocalThemeTokens
import com.local.recipebook.data.schema.Recipe
import com.local.recipebook.domain.export.CookbookPdfExporter
import com.local.recipebook.domain.export.RecipeExporter
import com.local.recipebook.ui.shared.BrandedOverlayFrame
import com.local.recipebook.ui.shared.LocalOverlayChrome
import com.local.recipebook.ui.shared.OverlayChrome
import com.local.recipebook.ui.shared.WispyHairlineDivider
import com.local.recipebook.ui.shared.WispyPrimaryButton
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private enum class ExportScope(val label: String) {
    WHOLE_LIBRARY("Whole Library"),
    COLLECTION("Collection"),
    SINGLE_RECIPE("Single Recipe")
}

private enum class ExportProfile(
    val label: String,
    val includeNotes: Boolean,
    val redactPrivateNotes: Boolean,
    val description: String
) {
    SHARE_CLEAN(
        label = "Shareable (Clean)",
        includeNotes = false,
        redactPrivateNotes = true,
        description = "No personal or private notes included."
    ),
    PUBLIC_NOTES(
        label = "Include Public Notes",
        includeNotes = true,
        redactPrivateNotes = true,
        description = "Includes tips & amendments; private notes stay redacted."
    ),
    FULL_BACKUP(
        label = "Full Backup",
        includeNotes = true,
        redactPrivateNotes = false,
        description = "Includes all notes for personal backup & restore."
    )
}

private enum class ExportFormat(
    val label: String,
    val extension: String,
    val mimeType: String,
    val helperNote: String,
    val isBinaryPdf: Boolean = false
) {
    PRINT_COOKBOOK_PDF(
        label = "Print Cookbook (PDF)",
        extension = ".pdf",
        mimeType = "application/pdf",
        helperNote = "US Letter 2-column cookbook spread with brand letterhead, 3-hole binder margins, and optional kitchen notes.",
        isBinaryPdf = true
    ),
    READABLE_TEXT(
        label = "Readable Text",
        extension = ".txt",
        mimeType = "text/plain",
        helperNote = "Clean formatted text for Messages, WhatsApp, Notes, or email."
    ),
    JSON(
        label = "JSON / Archive",
        extension = ".json.zip",
        mimeType = "application/zip",
        helperNote = "Full structured data backup & portable ouRecipes archive."
    ),
    XML(
        label = "XML",
        extension = ".xml",
        mimeType = "application/xml",
        helperNote = "Structured <recipeBook> XML tree for external parsers or archives."
    ),
    GOOGLE_SHEETS_CSV(
        label = "CSV (Google Sheets)",
        extension = ".csv",
        mimeType = "text/csv",
        helperNote = "Spreadsheet table with columns for macros, times, ingredients, and steps."
    ),
    WORDPRESS_JSON_LD(
        label = "WordPress JSON-LD",
        extension = ".json",
        mimeType = "application/ld+json",
        helperNote = "Schema.org Recipe markup for WP Recipe Maker, Tasty Recipes, or RankMath."
    ),
    WORDPRESS_REST_POST(
        label = "WordPress REST Post",
        extension = ".json",
        mimeType = "application/json",
        helperNote = "Ready-to-POST /wp-json/wp/v2/posts draft with Gutenberg blocks & JSON-LD."
    )
}

private fun slugifyExportPart(raw: String, fallback: String): String {
    return raw.lowercase()
        .replace(Regex("[^a-z0-9]+"), "-")
        .trim('-')
        .ifBlank { fallback }
}

private fun buildExportBaseName(
    brand: BrandSkin,
    bundleDisplayName: String
): String {
    val brandSlug = slugifyExportPart(brand.fullDisplayName, "ourecipes")
    val exportSlug = slugifyExportPart(bundleDisplayName, "library")
    val dateStamp = LocalDate.now().format(DateTimeFormatter.ISO_LOCAL_DATE)
    return "$brandSlug-$exportSlug-$dateStamp"
}

@Composable
fun LibraryExportSheet(
    recipes: List<Recipe>,
    brand: BrandSkin,
    initialSelectedRecipe: Recipe? = null,
    defaultIncludeNotes: Boolean = false,
    defaultRedactPrivateNotes: Boolean = true,
    onDismiss: () -> Unit,
    onError: (String) -> Unit,
    onShowRecipeQr: (Recipe) -> Unit,
    onRequestPdfDownload: (List<Recipe>, String, String) -> Unit,
    onRequestTextDownload: (String, String) -> Unit
) {
    val tokens = LocalThemeTokens.current
    val context = LocalContext.current
    val accentArgb = tokens.accent.toArgb()

    val collections = remember(recipes) {
        recipes.map { it.bookTitle.ifBlank { "Uncategorized" } }.distinct().sorted()
    }
    var exportScope by remember(initialSelectedRecipe) {
        mutableStateOf(
            if (initialSelectedRecipe != null) ExportScope.SINGLE_RECIPE else ExportScope.WHOLE_LIBRARY
        )
    }
    var exportFormat by remember { mutableStateOf(ExportFormat.PRINT_COOKBOOK_PDF) }
    var exportProfile by remember(defaultIncludeNotes, defaultRedactPrivateNotes) {
        mutableStateOf(
            when {
                !defaultIncludeNotes -> ExportProfile.SHARE_CLEAN
                defaultRedactPrivateNotes -> ExportProfile.PUBLIC_NOTES
                else -> ExportProfile.FULL_BACKUP
            }
        )
    }
    var selectedCollection by remember(collections) {
        mutableStateOf(collections.firstOrNull() ?: "Everyday Favorites")
    }
    var selectedRecipeId by remember(recipes, initialSelectedRecipe) {
        mutableStateOf(initialSelectedRecipe?.id ?: recipes.firstOrNull()?.id ?: "")
    }
    var singleRecipeSearch by remember { mutableStateOf("") }

    val selectedRecipes: List<Recipe> = remember(
        recipes,
        exportScope,
        selectedCollection,
        selectedRecipeId,
        exportProfile
    ) {
        val base = when (exportScope) {
            ExportScope.WHOLE_LIBRARY -> recipes
            ExportScope.COLLECTION -> recipes.filter {
                it.bookTitle.ifBlank { "Uncategorized" } == selectedCollection
            }
            ExportScope.SINGLE_RECIPE -> recipes.filter { it.id == selectedRecipeId }
        }
        // Apply hidden ExportProfile note & redaction policy at egress boundary
        base.map { rec ->
            when {
                !exportProfile.includeNotes -> rec.copy(notes = emptyList())
                exportProfile.redactPrivateNotes -> rec.copy(notes = rec.notes.filterNot { it.isPrivate })
                else -> rec
            }
        }
    }

    val bundleDisplayName = when (exportScope) {
        ExportScope.WHOLE_LIBRARY -> "${brand.fullDisplayName} Cookbook"
        ExportScope.COLLECTION -> selectedCollection
        ExportScope.SINGLE_RECIPE -> selectedRecipes.firstOrNull()?.title ?: "Recipe"
    }

    val defaultBaseName = remember(brand, bundleDisplayName) {
        buildExportBaseName(brand, bundleDisplayName)
    }
    var customBaseName by remember(defaultBaseName) { mutableStateOf(defaultBaseName) }
    val effectiveBaseName = slugifyExportPart(customBaseName, defaultBaseName)

    fun buildFormattedTextPayload(): String = when (exportFormat) {
        ExportFormat.PRINT_COOKBOOK_PDF -> ""
        ExportFormat.READABLE_TEXT -> RecipeExporter.formatRecipesAsReadableText(selectedRecipes, brand)
        ExportFormat.JSON -> RecipeExporter.formatAsJson(selectedRecipes, bundleDisplayName)
        ExportFormat.XML -> RecipeExporter.formatAsXml(selectedRecipes, bundleDisplayName, brand)
        ExportFormat.GOOGLE_SHEETS_CSV -> RecipeExporter.formatAsCsv(selectedRecipes)
        ExportFormat.WORDPRESS_JSON_LD -> RecipeExporter.formatAsWordPressJsonLd(selectedRecipes, brand)
        ExportFormat.WORDPRESS_REST_POST -> RecipeExporter.formatAsWordPressRestPost(selectedRecipes, brand)
    }

    val chrome = LocalOverlayChrome.current
    val wispyOutlineBorder = if (chrome.hairlineBorderAlpha > 0f) {
        BorderStroke(
            OverlayChrome.InnerBorderWidth,
            tokens.accent.copy(alpha = (chrome.hairlineBorderAlpha * 0.68f).coerceIn(0f, 1f))
        )
    } else null

    BrandedOverlayFrame(
        brand = brand,
        onDismiss = onDismiss
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Share & Export",
                            color = tokens.textPrimary.copy(alpha = 0.92f),
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Medium,
                            letterSpacing = 0.2.sp
                        )
                        Text(
                            text = "Print a binder-ready PDF cookbook, show a scannable QR, or export a portable archive.",
                            color = tokens.textSecondary.copy(alpha = 0.72f),
                            fontSize = 12.sp
                        )
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close export dialog",
                            tint = tokens.textSecondary.copy(alpha = 0.72f)
                        )
                    }
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "1. Choose what to include (${selectedRecipes.size} recipes)",
                        color = tokens.accent.copy(alpha = 0.85f),
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ExportScope.entries.forEach { scopeOption ->
                            FilterChip(
                                selected = exportScope == scopeOption,
                                onClick = { exportScope = scopeOption },
                                label = { Text(scopeOption.label, fontSize = 12.sp) }
                            )
                        }
                    }

                    if (exportScope == ExportScope.COLLECTION && collections.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(collections) { col ->
                                FilterChip(
                                    selected = selectedCollection == col,
                                    onClick = { selectedCollection = col },
                                    label = { Text(col, fontSize = 12.sp) }
                                )
                            }
                        }
                    }

                    if (exportScope == ExportScope.SINGLE_RECIPE && recipes.isNotEmpty()) {
                        val matchingSingle = remember(recipes, singleRecipeSearch) {
                            val q = singleRecipeSearch.trim().lowercase()
                            if (q.isEmpty()) recipes
                            else recipes.filter {
                                it.title.lowercase().contains(q) || it.bookTitle.lowercase().contains(q)
                            }
                        }
                        OutlinedTextField(
                            value = singleRecipeSearch,
                            onValueChange = { singleRecipeSearch = it },
                            placeholder = { Text("Filter recipes...", fontSize = 12.sp) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp)
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(matchingSingle, key = { it.id }) { rec ->
                                FilterChip(
                                    selected = selectedRecipeId == rec.id,
                                    onClick = { selectedRecipeId = rec.id },
                                    label = { Text(rec.title, fontSize = 12.sp) }
                                )
                            }
                        }
                    }
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "2. Notes & privacy profile",
                        color = tokens.accent.copy(alpha = 0.85f),
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(ExportProfile.entries) { profile ->
                            FilterChip(
                                selected = exportProfile == profile,
                                onClick = { exportProfile = profile },
                                label = { Text(profile.label, fontSize = 12.sp) }
                            )
                        }
                    }
                    Text(
                        text = exportProfile.description,
                        color = tokens.textSecondary.copy(alpha = 0.72f),
                        fontSize = 11.sp
                    )
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "3. Choose export format",
                        color = tokens.accent.copy(alpha = 0.85f),
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(ExportFormat.entries) { fmt ->
                            FilterChip(
                                selected = exportFormat == fmt,
                                onClick = { exportFormat = fmt },
                                label = { Text(fmt.label, fontSize = 12.sp) }
                            )
                        }
                    }
                    Text(
                        text = exportFormat.helperNote,
                        color = tokens.textSecondary.copy(alpha = 0.72f),
                        fontSize = 11.sp
                    )
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "4. File name",
                        color = tokens.accent.copy(alpha = 0.85f),
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium
                    )
                    OutlinedTextField(
                        value = customBaseName,
                        onValueChange = { customBaseName = it },
                        singleLine = true,
                        label = { Text("Base file name", fontSize = 11.sp) },
                        trailingIcon = {
                            if (customBaseName != defaultBaseName) {
                                IconButton(onClick = { customBaseName = defaultBaseName }) {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = "Reset file name",
                                        tint = tokens.textSecondary.copy(alpha = 0.72f)
                                    )
                                }
                            }
                        },
                        supportingText = {
                            Text(
                                text = "Saves as: $effectiveBaseName${exportFormat.extension}",
                                color = tokens.textSecondary.copy(alpha = 0.72f),
                                fontSize = 11.sp
                            )
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp)
                    )
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "5. Deliver or download",
                        color = tokens.accent.copy(alpha = 0.85f),
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium
                    )

                    if (exportFormat.isBinaryPdf) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            WispyPrimaryButton(
                                text = "Print / Share PDF",
                                enabled = selectedRecipes.isNotEmpty(),
                                onClick = {
                                    onDismiss()
                                    CookbookPdfExporter.createCookbookPdfUri(
                                        context = context,
                                        recipes = selectedRecipes,
                                        bookTitle = bundleDisplayName,
                                        brand = brand,
                                        accentColorInt = accentArgb
                                    ).onSuccess { (uri, fileName) ->
                                        RecipeExporter.launchFileShare(
                                            context = context,
                                            uri = uri,
                                            mimeType = "application/pdf",
                                            chooserTitle = "Print or Share $fileName"
                                        )
                                    }.onFailure { err ->
                                        onError(err.message ?: "Failed to generate cookbook PDF.")
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            )

                            OutlinedButton(
                                enabled = selectedRecipes.isNotEmpty(),
                                border = wispyOutlineBorder,
                                onClick = {
                                    val fileName = "$effectiveBaseName.pdf"
                                    onRequestPdfDownload(selectedRecipes, bundleDisplayName, fileName)
                                },
                                modifier = Modifier.weight(1f).height(40.dp),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Download,
                                    contentDescription = "Download PDF",
                                    tint = tokens.accent.copy(alpha = 0.85f),
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("Save PDF", color = tokens.accent.copy(alpha = 0.90f), fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
                            }
                        }
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            WispyPrimaryButton(
                                text = "Copy",
                                enabled = selectedRecipes.isNotEmpty(),
                                onClick = {
                                    val payload = buildFormattedTextPayload()
                                    RecipeExporter.copyToClipboard(
                                        context = context,
                                        label = "${exportFormat.label} (${selectedRecipes.size} recipes)",
                                        text = payload
                                    )
                                },
                                modifier = Modifier.weight(1f)
                            )

                            OutlinedButton(
                                enabled = selectedRecipes.isNotEmpty(),
                                border = wispyOutlineBorder,
                                onClick = {
                                    val payload = buildFormattedTextPayload()
                                    val fileName = "$effectiveBaseName${exportFormat.extension}"
                                    onRequestTextDownload(payload, fileName)
                                },
                                modifier = Modifier.weight(1f).height(40.dp),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Download,
                                    contentDescription = "Download file",
                                    tint = tokens.accent.copy(alpha = 0.85f),
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("Download", color = tokens.accent.copy(alpha = 0.90f), fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
                            }
                        }

                        OutlinedButton(
                            enabled = selectedRecipes.isNotEmpty(),
                            border = wispyOutlineBorder,
                            shape = RoundedCornerShape(12.dp),
                            onClick = {
                                val payload = buildFormattedTextPayload()
                                onDismiss()
                                if (exportFormat == ExportFormat.READABLE_TEXT) {
                                    RecipeExporter.launchTextShare(context, bundleDisplayName, payload)
                                } else {
                                    RecipeExporter.createExportFileUri(
                                        context = context,
                                        content = payload,
                                        baseName = effectiveBaseName,
                                        extension = exportFormat.extension
                                    ).onSuccess { (uri, fileName) ->
                                        RecipeExporter.launchFileShare(
                                            context = context,
                                            uri = uri,
                                            mimeType = exportFormat.mimeType,
                                            chooserTitle = "Share $fileName"
                                        )
                                    }.onFailure { err ->
                                        onError(err.message ?: "Failed to prepare export file.")
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Share ${exportFormat.label} via Apps (Sheets / Drive / Mail)",
                                color = tokens.textPrimary.copy(alpha = 0.88f),
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }

                    WispyHairlineDivider()

                    Text(
                        text = "App & recipe pack transfer",
                        color = tokens.accent.copy(alpha = 0.85f),
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium
                    )

                    if (exportScope == ExportScope.SINGLE_RECIPE && selectedRecipes.size == 1) {
                        OutlinedButton(
                            border = wispyOutlineBorder,
                            shape = RoundedCornerShape(12.dp),
                            onClick = {
                                val target = selectedRecipes.first()
                                onDismiss()
                                onShowRecipeQr(target)
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.QrCode2,
                                contentDescription = "Show QR code",
                                tint = tokens.accent.copy(alpha = 0.85f),
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Show QR Code",
                                color = tokens.accent.copy(alpha = 0.90f),
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }

                    OutlinedButton(
                        enabled = selectedRecipes.isNotEmpty(),
                        border = wispyOutlineBorder,
                        shape = RoundedCornerShape(12.dp),
                        onClick = {
                            onDismiss()
                            RecipeExporter.createRecipeBundleUri(context, selectedRecipes, bundleDisplayName, brand)
                                .onSuccess { (uri, fileName) ->
                                    RecipeExporter.launchFileShare(
                                        context = context,
                                        uri = uri,
                                        mimeType = "application/json",
                                        chooserTitle = "Export $fileName",
                                        extraText = "Open with ${brand.fullDisplayName} to import ${selectedRecipes.size} recipe(s)."
                                    )
                                }
                                .onFailure { err ->
                                    onError(err.message ?: "Failed to create recipe bundle.")
                                }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        val extLabel = if (selectedRecipes.size == 1) brand.fileExtension else brand.bookExtension
                        Text(
                            text = "Export $extLabel Bundle (One-Tap App Import)",
                            color = tokens.textPrimary.copy(alpha = 0.88f),
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    OutlinedButton(
                        enabled = selectedRecipes.isNotEmpty(),
                        border = wispyOutlineBorder,
                        shape = RoundedCornerShape(12.dp),
                        onClick = {
                            onDismiss()
                            val apkResult = RecipeExporter.createAppApkUri(context, brand)
                            val bundleResult = RecipeExporter.createRecipeBundleUri(
                                context,
                                selectedRecipes,
                                bundleDisplayName,
                                brand
                            )
                            if (apkResult.isSuccess && bundleResult.isSuccess) {
                                RecipeExporter.launchAppWithRecipesShare(
                                    context = context,
                                    apkUri = apkResult.getOrThrow().first,
                                    bundleUri = bundleResult.getOrThrow().first,
                                    brand = brand,
                                    recipeCount = selectedRecipes.size
                                )
                            } else {
                                onError(
                                    apkResult.exceptionOrNull()?.message
                                        ?: bundleResult.exceptionOrNull()?.message
                                        ?: "Could not package app and recipes."
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Send ${brand.fullDisplayName} App + ${selectedRecipes.size} Recipes (.apk + ${brand.bookExtension})",
                            color = tokens.accent.copy(alpha = 0.90f),
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }
    }
}