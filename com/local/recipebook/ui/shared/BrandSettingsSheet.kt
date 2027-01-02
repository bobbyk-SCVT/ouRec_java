/*
 * FILE MAP
 * - BrandSettingsSheet: Theme & Appearance branded fixed dialog (BrandedOverlayFrame) with collapsible sections:
 *   Logo/Wordmark, Color Scheme, 3-Color Override, Surface & Overlay Style (presets + live preview + full-range sliders),
 *   CoverArtEditorCard, Guided Tours (replay & completion status), and AppInfoCard
 */
package com.local.recipebook.ui.shared

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import kotlin.math.pow
import kotlin.math.abs
import androidx.compose.ui.util.lerp
import androidx.compose.ui.zIndex
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.local.recipebook.core.branding.BrandSkin
import com.local.recipebook.core.branding.OverlayChromeConfig
import com.local.recipebook.core.theme.BuiltInThemes
import com.local.recipebook.core.theme.LocalThemeTokens
import com.local.recipebook.core.tour.TourManifest
import com.local.recipebook.core.tour.TourRegistry
import com.local.recipebook.ui.shared.BrandedPosterCard
import com.local.recipebook.data.storage.CoverArtConfig
import com.local.recipebook.data.storage.LocalRecipeStore
import java.io.File
import java.io.FileOutputStream
import kotlin.math.roundToInt

private val ICON_STYLE_OPTIONS = listOf(
    "spoon_bookmark" to "Spoon Bookmark",
    "flame_pot" to "Flame & Pot",
    "chef_whisk" to "Chef Whisk"
)

private val OVERLAY_PRESETS = listOf(
    "wispy" to "Wispy",
    "editorial" to "Editorial",
    "crisp" to "Crisp"
)

private enum class ThemeColorSlot(val label: String) {
    ACCENT("Accent"),
    BACKGROUND("Background"),
    SURFACE("Surface")
}

private val ACCENT_SWATCHES = listOf(
    null to "Default",
    "#E07A5F" to "Terracotta",
    "#F2A65A" to "Amber",
    "#EAB308" to "Gold",
    "#4CAF50" to "Sage",
    "#10B981" to "Emerald",
    "#06B6D4" to "Teal",
    "#3B82F6" to "Cobalt",
    "#8B5CF6" to "Violet",
    "#EC4899" to "Berry",
    "#EF4444" to "Crimson"
)

private val NEUTRAL_SWATCHES = listOf(
    null to "Default",
    "#0D0D0F" to "Obsidian",
    "#14161A" to "Charcoal",
    "#1E2026" to "Slate",
    "#252830" to "Graphite",
    "#1A1614" to "Espresso",
    "#F7F4EF" to "Cream",
    "#EFECE6" to "Oat",
    "#FFFFFF" to "White",
    "#F1F5F9" to "Mist"
)

fun parseCustomAccentColor(hex: String?): Color? {
    if (hex.isNullOrBlank()) return null
    val normalized = hex.trim().let { if (it.startsWith("#")) it else "#$it" }
    if (!Regex("^#([0-9a-fA-F]{6}|[0-9a-fA-F]{8})$").matches(normalized)) return null
    return runCatching {
        Color(android.graphics.Color.parseColor(normalized))
    }.getOrNull()
}

private fun saveUploadedLogoToInternalStorage(context: Context, uri: Uri): String? {
    return runCatching {
        val inputStream = context.contentResolver.openInputStream(uri) ?: return null
        val decoded = inputStream.use { BitmapFactory.decodeStream(it) } ?: return null

        val maxDim = 256
        val scale = minOf(maxDim.toFloat() / decoded.width, maxDim.toFloat() / decoded.height, 1f)
        val targetW = (decoded.width * scale).toInt().coerceAtLeast(1)
        val targetH = (decoded.height * scale).toInt().coerceAtLeast(1)
        val resized = if (scale < 1f) {
            Bitmap.createScaledBitmap(decoded, targetW, targetH, true)
        } else {
            decoded
        }

        val dir = File(context.filesDir, "branding").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val outFile = File(dir, "custom_logo_${System.currentTimeMillis()}.png")
        FileOutputStream(outFile).use { out ->
            resized.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        if (resized !== decoded) decoded.recycle()
        decoded.recycle()
        outFile.absolutePath
    }.getOrNull()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrandSettingsSheet(
    brand: BrandSkin,
    themeIndex: Int,
    onSelectThemeIndex: (Int) -> Unit,
    onSaveBrand: (BrandSkin) -> Unit,
    completedTourVersions: Map<String, Int> = emptyMap(),
    startOnToursExpanded: Boolean = false,
    startOnStorageExpanded: Boolean = false,
    onLaunchTour: (TourManifest) -> Unit = {},
    onMarkAllToursComplete: () -> Unit = {},
    onResetTourHistory: () -> Unit = {},
    onDismiss: () -> Unit
) {
    val tokens = LocalThemeTokens.current
    val chrome = LocalOverlayChrome.current
    val cardRadius = (chrome.cornerRadiusDp * 0.78f).coerceIn(4f, 22f).dp
    val inputRadius = (chrome.cornerRadiusDp * 0.67f).coerceIn(4f, 18f).dp
    val context = LocalContext.current
    val localStore = remember(context) { LocalRecipeStore(context) }

    var draftPrefix by remember(brand) { mutableStateOf(brand.accentPrefix) }
    var draftSuffix by remember(brand) { mutableStateOf(brand.primarySuffix) }
    var draftIconStyle by remember(brand) { mutableStateOf(brand.iconStyle) }
    var draftCustomLogoPath by remember(brand) { mutableStateOf(brand.customLogoPath) }

    var draftAccentHex by remember(brand) { mutableStateOf(brand.customAccentHex) }
    var draftBackgroundHex by remember(brand) { mutableStateOf(brand.customBackgroundHex) }
    var draftSurfaceHex by remember(brand) { mutableStateOf(brand.customSurfaceHex) }
    var draftOverlayChrome by remember(brand) { mutableStateOf(brand.overlayChrome) }

    var coverArtConfig by remember(localStore) {
        mutableStateOf(localStore.loadCoverArtConfig())
    }

    var activeSlot by remember { mutableStateOf(ThemeColorSlot.ACCENT) }
    var customHexInput by remember(activeSlot, draftAccentHex, draftBackgroundHex, draftSurfaceHex) {
        mutableStateOf(
            when (activeSlot) {
                ThemeColorSlot.ACCENT -> draftAccentHex.orEmpty()
                ThemeColorSlot.BACKGROUND -> draftBackgroundHex.orEmpty()
                ThemeColorSlot.SURFACE -> draftSurfaceHex.orEmpty()
            }
        )
    }

    var showIdentityEditor by remember { mutableStateOf(false) }
    var showThemePicker by remember { mutableStateOf(false) }
    var showColorCustomizer by remember { mutableStateOf(false) }
    var showOverlayStyleEditor by remember { mutableStateOf(false) }
    var showResetBrandConfirm by remember { mutableStateOf(false) }

    fun commitBrand(
        prefix: String = draftPrefix,
        suffix: String = draftSuffix,
        iconStyle: String = draftIconStyle,
        customLogoPath: String? = draftCustomLogoPath,
        accentHex: String? = draftAccentHex,
        backgroundHex: String? = draftBackgroundHex,
        surfaceHex: String? = draftSurfaceHex,
        overlayChrome: OverlayChromeConfig = draftOverlayChrome
    ) {
        onSaveBrand(
            brand.copy(
                accentPrefix = prefix.trim().ifBlank { "ouR" },
                primarySuffix = suffix.trim().ifBlank { "ecipes" },
                iconStyle = iconStyle,
                customLogoPath = customLogoPath,
                customAccentHex = accentHex,
                customBackgroundHex = backgroundHex,
                customSurfaceHex = surfaceHex,
                overlayChrome = overlayChrome
            )
        )
    }

    val logoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            val savedPath = saveUploadedLogoToInternalStorage(context, uri)
            if (savedPath != null) {
                draftCustomLogoPath = savedPath
                commitBrand(customLogoPath = savedPath)
            }
        }
    }

    val safeThemeIndex = themeIndex.coerceIn(0, BuiltInThemes.all.lastIndex)
    val baseTheme = BuiltInThemes.all[safeThemeIndex]

    val previewAccent = parseCustomAccentColor(draftAccentHex) ?: baseTheme.accent
    val previewBackground = parseCustomAccentColor(draftBackgroundHex) ?: baseTheme.background
    val previewSurface = parseCustomAccentColor(draftSurfaceHex) ?: baseTheme.surface

    val hasAnyOverride = draftAccentHex != null || draftBackgroundHex != null || draftSurfaceHex != null
    val activeSlotHex = when (activeSlot) {
        ThemeColorSlot.ACCENT -> draftAccentHex
        ThemeColorSlot.BACKGROUND -> draftBackgroundHex
        ThemeColorSlot.SURFACE -> draftSurfaceHex
    }
    val activeSlotDefault = when (activeSlot) {
        ThemeColorSlot.ACCENT -> baseTheme.accent
        ThemeColorSlot.BACKGROUND -> baseTheme.background
        ThemeColorSlot.SURFACE -> baseTheme.surface
    }
    val activeSlotPreviewColor = parseCustomAccentColor(activeSlotHex) ?: activeSlotDefault
    val activeSwatches = if (activeSlot == ThemeColorSlot.ACCENT) ACCENT_SWATCHES else NEUTRAL_SWATCHES
    val isHexInvalid = customHexInput.isNotBlank() && parseCustomAccentColor(customHexInput) == null

    fun setSlotHex(slot: ThemeColorSlot, hex: String?) {
        when (slot) {
            ThemeColorSlot.ACCENT -> {
                draftAccentHex = hex
                commitBrand(accentHex = hex)
            }
            ThemeColorSlot.BACKGROUND -> {
                draftBackgroundHex = hex
                commitBrand(backgroundHex = hex)
            }
            ThemeColorSlot.SURFACE -> {
                draftSurfaceHex = hex
                commitBrand(surfaceHex = hex)
            }
        }
    }

    BrandedOverlayFrame(
        brand = brand,
        onDismiss = onDismiss
    ) {
        var expandAppearance by remember { mutableStateOf(false) }
        var expandTours by remember(startOnToursExpanded) { mutableStateOf(startOnToursExpanded) }
        var showTourSearch by remember { mutableStateOf(false) }
        var tourSearchQuery by remember { mutableStateOf("") }

        val settingsListState = rememberLazyListState()
        LaunchedEffect(startOnStorageExpanded) {
            if (startOnStorageExpanded) {
                settingsListState.animateScrollToItem(index = (settingsListState.layoutInfo.totalItemsCount - 2).coerceAtLeast(0))
            }
        }

        LazyColumn(
            state = settingsListState,
            modifier = Modifier
                .fillMaxWidth()
                .animateContentSize(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Theme & appearance",
                        color = tokens.textPrimary,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (showIdentityEditor) {
                            TextButton(onClick = { showResetBrandConfirm = true }) {
                                Text("Reset Brand", color = previewAccent, fontSize = 12.sp)
                            }
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Close",
                                tint = tokens.textSecondary
                            )
                        }
                    }
                }
            }

            // Live Emblem Preview Card (Tap to expand/collapse Logo & Wordmark editor)
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showIdentityEditor = !showIdentityEditor },
                    color = previewBackground,
                    shape = RoundedCornerShape(cardRadius),
                    border = BorderStroke(
                        width = if (showIdentityEditor) 1.5.dp else 1.dp,
                        color = if (showIdentityEditor) previewAccent else tokens.border
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            BrandLogoMark(
                                iconStyle = draftIconStyle,
                                customLogoPath = draftCustomLogoPath,
                                accentColor = previewAccent,
                                surfaceColor = previewSurface,
                                borderColor = tokens.border
                            )
                            Text(
                                text = buildAnnotatedString {
                                    withStyle(SpanStyle(color = previewAccent, fontWeight = FontWeight.ExtraBold)) {
                                        append(draftPrefix.ifBlank { "ouR" })
                                    }
                                    withStyle(SpanStyle(color = tokens.textPrimary, fontWeight = FontWeight.Bold)) {
                                        append(draftSuffix.ifBlank { "ecipes" })
                                    }
                                },
                                fontSize = 23.sp
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = if (showIdentityEditor) "Hide" else "Edit",
                                color = tokens.textSecondary,
                                fontSize = 12.sp
                            )
                            Icon(
                                imageVector = if (showIdentityEditor) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                contentDescription = if (showIdentityEditor) "Hide brand editor" else "Edit logo and wordmark",
                                tint = tokens.textSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            if (showIdentityEditor) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "App icon",
                                color = previewAccent,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (!draftCustomLogoPath.isNullOrBlank()) {
                                    TextButton(
                                        onClick = {
                                            draftCustomLogoPath = null
                                            commitBrand(customLogoPath = null)
                                        },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                        modifier = Modifier.height(28.dp)
                                    ) {
                                        Text("Remove Upload", color = tokens.textSecondary, fontSize = 11.sp)
                                    }
                                }
                                OutlinedButton(
                                    onClick = {
                                        logoPickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                    modifier = Modifier.height(28.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Upload,
                                        contentDescription = "Upload custom logo",
                                        tint = previewAccent,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = if (draftCustomLogoPath.isNullOrBlank()) "Upload Image" else "Replace Image",
                                        color = previewAccent,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(ICON_STYLE_OPTIONS) { (styleId, label) ->
                                val isSelected = draftCustomLogoPath.isNullOrBlank() && draftIconStyle == styleId
                                FilterChip(
                                    selected = isSelected,
                                    onClick = {
                                        draftCustomLogoPath = null
                                        draftIconStyle = styleId
                                        commitBrand(customLogoPath = null, iconStyle = styleId)
                                    },
                                    label = { Text(label, fontSize = 12.sp) }
                                )
                            }
                        }
                    }
                }

                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "App name",
                            color = previewAccent,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = draftPrefix,
                                onValueChange = {
                                    draftPrefix = it
                                    commitBrand(prefix = it)
                                },
                                label = { Text("Highlighted part") },
                                placeholder = { Text("ouR") },
                                singleLine = true,
                                modifier = Modifier.weight(0.4f)
                            )
                            OutlinedTextField(
                                value = draftSuffix,
                                onValueChange = {
                                    draftSuffix = it
                                    commitBrand(suffix = it)
                                },
                                label = { Text("Rest of name") },
                                placeholder = { Text("ecipes") },
                                singleLine = true,
                                modifier = Modifier.weight(0.6f)
                            )
                        }
                    }
                }
            }

            // Compact Color Scheme Dropdown
            item {
                val chrome = LocalOverlayChrome.current
                val borderAlpha = chrome.hairlineBorderAlpha.coerceIn(0f, 1f)
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { expandAppearance = !expandAppearance },
                    color = tokens.surfaceElevated,
                    shape = RoundedCornerShape(cardRadius),
                    border = if (borderAlpha > 0f) {
                        BorderStroke(
                            width = OverlayChrome.InnerBorderWidth,
                            color = if (expandAppearance) previewAccent else tokens.accent.copy(alpha = (borderAlpha * 0.68f).coerceIn(0f, 1f))
                        )
                    } else null
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Colors & appearance",
                                color = previewAccent,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp
                            )
                            Text(
                                text = "Theme scheme, custom colors & overlay style",
                                color = tokens.textSecondary,
                                fontSize = 12.sp
                            )
                        }
                        Icon(
                            imageVector = if (expandAppearance) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = if (expandAppearance) "Collapse" else "Expand",
                            tint = tokens.textSecondary
                        )
                    }
                }
            }

            if (expandAppearance) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Color theme",
                        color = previewAccent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = tokens.surfaceElevated,
                        shape = RoundedCornerShape(inputRadius),
                        border = BorderStroke(
                            width = if (showThemePicker) 1.5.dp else 1.dp,
                            color = if (showThemePicker) previewAccent else tokens.border
                        )
                    ) {
                        Column(modifier = Modifier.fillMaxWidth().animateContentSize()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { showThemePicker = !showThemePicker }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Box(modifier = Modifier.size(16.dp).clip(CircleShape).background(previewBackground).border(1.dp, baseTheme.border, CircleShape))
                                        Box(modifier = Modifier.size(16.dp).clip(CircleShape).background(previewSurface).border(1.dp, baseTheme.border, CircleShape))
                                        Box(modifier = Modifier.size(16.dp).clip(CircleShape).background(previewAccent))
                                    }
                                    Text(text = baseTheme.name, color = tokens.textPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                }
                                Icon(
                                    imageVector = if (showThemePicker) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                    contentDescription = if (showThemePicker) "Collapse theme picker" else "Expand theme picker",
                                    tint = tokens.textSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }

                            if (showThemePicker) {
                                HorizontalDivider(color = tokens.border)
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    BuiltInThemes.all.forEachIndexed { idx, theme ->
                                        val isSelected = idx == safeThemeIndex
                                        val dotBg = if (isSelected) previewBackground else theme.background
                                        val dotSurface = if (isSelected) previewSurface else theme.surface
                                        val dotAccent = if (isSelected) previewAccent else theme.accent
                                        Surface(
                                            modifier = Modifier.fillMaxWidth().clickable {
                                                onSelectThemeIndex(idx)
                                                showThemePicker = false
                                            },
                                            color = if (isSelected) previewBackground else Color.Transparent,
                                            shape = RoundedCornerShape(8.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                        Box(modifier = Modifier.size(14.dp).clip(CircleShape).background(dotBg).border(1.dp, theme.border, CircleShape))
                                                        Box(modifier = Modifier.size(14.dp).clip(CircleShape).background(dotSurface).border(1.dp, theme.border, CircleShape))
                                                        Box(modifier = Modifier.size(14.dp).clip(CircleShape).background(dotAccent))
                                                    }
                                                    Text(text = theme.name, color = tokens.textPrimary, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium, fontSize = 13.sp)
                                                }
                                                if (isSelected) {
                                                    Icon(Icons.Rounded.Check, "Active color scheme", tint = previewAccent, modifier = Modifier.size(16.dp))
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

            // Collapsible 3-Color Override Card
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = previewBackground,
                    shape = RoundedCornerShape(inputRadius),
                    border = BorderStroke(
                        width = if (showColorCustomizer) 1.5.dp else 1.dp,
                        color = if (showColorCustomizer) previewAccent else tokens.border
                    )
                ) {
                    Column(modifier = Modifier.fillMaxWidth().animateContentSize()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showColorCustomizer = !showColorCustomizer }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Box(modifier = Modifier.size(12.dp).clip(CircleShape).background(previewBackground).border(1.dp, tokens.border, CircleShape))
                                    Box(modifier = Modifier.size(12.dp).clip(CircleShape).background(previewSurface).border(1.dp, tokens.border, CircleShape))
                                    Box(modifier = Modifier.size(12.dp).clip(CircleShape).background(previewAccent))
                                }
                                Text(
                                    text = if (hasAnyOverride) "Customize Colors (Modified)" else "Customize Colors",
                                    color = if (hasAnyOverride) previewAccent else tokens.textPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(if (showColorCustomizer) "Hide" else "Edit", color = tokens.textSecondary, fontSize = 12.sp)
                                Icon(
                                    imageVector = if (showColorCustomizer) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                    contentDescription = if (showColorCustomizer) "Hide color customization" else "Customize theme colors",
                                    tint = tokens.textSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        if (showColorCustomizer) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (hasAnyOverride) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                        Text(
                                            text = "Reset All Colors",
                                            color = previewAccent,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.clickable {
                                                draftAccentHex = null
                                                draftBackgroundHex = null
                                                draftSurfaceHex = null
                                                customHexInput = ""
                                                commitBrand(accentHex = null, backgroundHex = null, surfaceHex = null)
                                            }
                                        )
                                    }
                                }

                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    ThemeColorSlot.entries.forEach { slot ->
                                        val isActive = slot == activeSlot
                                        val slotColor = when (slot) {
                                            ThemeColorSlot.ACCENT -> previewAccent
                                            ThemeColorSlot.BACKGROUND -> previewBackground
                                            ThemeColorSlot.SURFACE -> previewSurface
                                        }
                                        Surface(
                                            modifier = Modifier.weight(1f).clickable { activeSlot = slot },
                                            color = if (isActive) tokens.surfaceElevated else previewSurface,
                                            shape = RoundedCornerShape(8.dp),
                                            border = BorderStroke(if (isActive) 1.5.dp else 1.dp, if (isActive) previewAccent else tokens.border)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Box(modifier = Modifier.size(14.dp).clip(CircleShape).background(slotColor).border(1.dp, tokens.border, CircleShape))
                                                Text(slot.label, color = if (isActive) previewAccent else tokens.textSecondary, fontSize = 11.sp, fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium, maxLines = 1)
                                            }
                                        }
                                    }
                                }

                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(activeSwatches) { (hex, label) ->
                                        val swatchColor = parseCustomAccentColor(hex) ?: activeSlotDefault
                                        val checkColor = if (swatchColor.luminance() > 0.5f) Color(0xFF1A1A1A) else Color.White
                                        val isSelected = (hex == null && activeSlotHex.isNullOrBlank()) ||
                                                (hex != null && activeSlotHex.equals(hex, ignoreCase = true))
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(2.dp),
                                            modifier = Modifier.clickable {
                                                setSlotHex(activeSlot, hex)
                                                customHexInput = hex.orEmpty()
                                            }
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(28.dp)
                                                    .clip(CircleShape)
                                                    .background(swatchColor)
                                                    .border(if (isSelected) 2.dp else 1.dp, if (isSelected) tokens.textPrimary else tokens.border, CircleShape),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                if (isSelected) Icon(Icons.Rounded.Check, label, tint = checkColor, modifier = Modifier.size(14.dp))
                                            }
                                            Text(label, color = if (isSelected) previewAccent else tokens.textSecondary, fontSize = 9.sp, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal)
                                        }
                                    }
                                }

                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Box(modifier = Modifier.size(32.dp).clip(RoundedCornerShape(8.dp)).background(activeSlotPreviewColor).border(1.dp, tokens.border, RoundedCornerShape(8.dp)))
                                    OutlinedTextField(
                                        value = customHexInput,
                                        onValueChange = { raw ->
                                            val cleaned = raw.trim().take(9)
                                            customHexInput = cleaned
                                            if (cleaned.isBlank()) {
                                                setSlotHex(activeSlot, null)
                                            } else {
                                                val normalized = if (cleaned.startsWith("#")) cleaned else "#$cleaned"
                                                if (parseCustomAccentColor(normalized) != null) {
                                                    setSlotHex(activeSlot, normalized.uppercase())
                                                }
                                            }
                                        },
                                        label = { Text("${activeSlot.label} color code (optional)", fontSize = 11.sp) },
                                        placeholder = { Text("#RRGGBB", fontSize = 11.sp) },
                                        isError = isHexInvalid,
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Tucked Collapsible Surface & Overlay Style Editor
            item {
                val activePresetLabel = OVERLAY_PRESETS.firstOrNull { it.first == draftOverlayChrome.preset }?.second ?: "Custom"
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = previewBackground,
                    shape = RoundedCornerShape(inputRadius),
                    border = BorderStroke(
                        width = if (showOverlayStyleEditor) 1.5.dp else 1.dp,
                        color = if (showOverlayStyleEditor) previewAccent else tokens.border
                    )
                ) {
                    Column(modifier = Modifier.fillMaxWidth().animateContentSize()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showOverlayStyleEditor = !showOverlayStyleEditor }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "Surface & Overlay Style ($activePresetLabel)",
                                    color = tokens.textPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Dialogs, drawers, cards & floating rail",
                                    color = tokens.textSecondary,
                                    fontSize = 10.5.sp
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(if (showOverlayStyleEditor) "Hide" else "Edit", color = tokens.textSecondary, fontSize = 12.sp)
                                Icon(
                                    imageVector = if (showOverlayStyleEditor) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                    contentDescription = if (showOverlayStyleEditor) "Hide overlay style" else "Edit overlay style",
                                    tint = tokens.textSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        if (showOverlayStyleEditor) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                // Live Mini Preview
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(92.dp)
                                        .clip(RoundedCornerShape(draftOverlayChrome.cornerRadiusDp.dp))
                                        .background(previewSurface.copy(alpha = draftOverlayChrome.veilAlpha.coerceIn(0f, 1f))),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (draftOverlayChrome.watermarkAlpha > 0f) {
                                        Text(
                                            text = draftPrefix.take(2).ifBlank { "oR" },
                                            color = previewAccent,
                                            fontSize = 68.sp,
                                            fontWeight = FontWeight.Black,
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(end = 12.dp)
                                                .alpha(draftOverlayChrome.watermarkAlpha.coerceIn(0f, 1f))
                                        )
                                    }
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp)
                                            .background(
                                                Brush.horizontalGradient(
                                                    colors = listOf(
                                                        Color.Transparent,
                                                        previewSurface.copy(alpha = draftOverlayChrome.itemFillAlpha.coerceIn(0f, 1f)),
                                                        Color.Transparent
                                                    )
                                                )
                                            ),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        if (draftOverlayChrome.hairlineBorderAlpha > 0f) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(1.dp)
                                                    .background(
                                                        Brush.horizontalGradient(
                                                            colors = listOf(
                                                                Color.Transparent,
                                                                previewAccent.copy(alpha = draftOverlayChrome.hairlineBorderAlpha.coerceIn(0f, 1f)),
                                                                Color.Transparent
                                                            )
                                                        )
                                                    )
                                            )
                                        }
                                        Text("Sample Overlay Card", color = tokens.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                                        val previewBtnBorderAlpha = (draftOverlayChrome.hairlineBorderAlpha * 1.9f).coerceIn(0f, 1f)
                                        Surface(
                                            shape = RoundedCornerShape((draftOverlayChrome.cornerRadiusDp * 0.65f).coerceIn(4f, 24f).dp),
                                            color = previewAccent.copy(alpha = 0.14f),
                                            border = if (previewBtnBorderAlpha > 0f) {
                                                BorderStroke(1.dp, previewAccent.copy(alpha = previewBtnBorderAlpha))
                                            } else null
                                        ) {
                                            Text(
                                                "Primary Action",
                                                color = previewAccent,
                                                fontSize = 10.5.sp,
                                                fontWeight = FontWeight.Medium,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                            )
                                        }
                                        if (draftOverlayChrome.hairlineBorderAlpha > 0f) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(1.dp)
                                                    .background(
                                                        Brush.horizontalGradient(
                                                            colors = listOf(
                                                                Color.Transparent,
                                                                previewAccent.copy(alpha = draftOverlayChrome.hairlineBorderAlpha.coerceIn(0f, 1f)),
                                                                Color.Transparent
                                                            )
                                                        )
                                                    )
                                            )
                                        }
                                    }
                                }

                                // Preset Chips
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OVERLAY_PRESETS.forEach { (presetKey, label) ->
                                        FilterChip(
                                            selected = draftOverlayChrome.preset == presetKey,
                                            onClick = {
                                                val presetConfig = OverlayChromeConfig.forPreset(presetKey)
                                                draftOverlayChrome = presetConfig
                                                commitBrand(overlayChrome = presetConfig)
                                            },
                                            label = { Text(label, fontSize = 11.5.sp) }
                                        )
                                    }
                                }

                                // Dev Tweak Lock States (per-setting lock + overall randomizer)
                                var lockVeil by remember { mutableStateOf(false) }
                                var lockBorder by remember { mutableStateOf(false) }
                                var lockCardFill by remember { mutableStateOf(false) }
                                var lockWatermark by remember { mutableStateOf(false) }
                                var lockRadius by remember { mutableStateOf(false) }

                                // Full-Range Fine-tune Sliders
                                OverlaySliderRow(
                                    label = "Backdrop Wash",
                                    value = draftOverlayChrome.veilAlpha,
                                    range = 0.00f..1.00f,
                                    isLocked = lockVeil,
                                    onToggleLock = { lockVeil = !lockVeil },
                                    onValueChange = { v ->
                                        val next = draftOverlayChrome.copy(veilAlpha = v)
                                        draftOverlayChrome = next
                                        commitBrand(overlayChrome = next)
                                    }
                                )
                                OverlaySliderRow(
                                    label = "Border Softness",
                                    value = draftOverlayChrome.hairlineBorderAlpha,
                                    range = 0.00f..1.00f,
                                    isLocked = lockBorder,
                                    onToggleLock = { lockBorder = !lockBorder },
                                    onValueChange = { v ->
                                        val next = draftOverlayChrome.copy(hairlineBorderAlpha = v)
                                        draftOverlayChrome = next
                                        commitBrand(overlayChrome = next)
                                    }
                                )
                                OverlaySliderRow(
                                    label = "Card Opacity",
                                    value = draftOverlayChrome.itemFillAlpha,
                                    range = 0.00f..1.00f,
                                    isLocked = lockCardFill,
                                    onToggleLock = { lockCardFill = !lockCardFill },
                                    onValueChange = { v ->
                                        val next = draftOverlayChrome.copy(itemFillAlpha = v)
                                        draftOverlayChrome = next
                                        commitBrand(overlayChrome = next)
                                    }
                                )
                                OverlaySliderRow(
                                    label = "Watermark Opacity",
                                    value = draftOverlayChrome.watermarkAlpha,
                                    range = 0.00f..0.40f,
                                    isLocked = lockWatermark,
                                    onToggleLock = { lockWatermark = !lockWatermark },
                                    onValueChange = { v ->
                                        val next = draftOverlayChrome.copy(watermarkAlpha = v)
                                        draftOverlayChrome = next
                                        commitBrand(overlayChrome = next)
                                    }
                                )
                                OverlaySliderRow(
                                    label = "Corner Radius",
                                    value = draftOverlayChrome.cornerRadiusDp,
                                    range = 4f..28f,
                                    valueLabel = "${draftOverlayChrome.cornerRadiusDp.roundToInt()}dp",
                                    isLocked = lockRadius,
                                    onToggleLock = { lockRadius = !lockRadius },
                                    onValueChange = { v ->
                                        val next = draftOverlayChrome.copy(cornerRadiusDp = v.coerceIn(4f, 28f))
                                        draftOverlayChrome = next
                                        commitBrand(overlayChrome = next)
                                    }
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    TextButton(
                                        onClick = {
                                            val rng = kotlin.random.Random
                                            val next = draftOverlayChrome.copy(
                                                veilAlpha = if (lockVeil) draftOverlayChrome.veilAlpha else rng.nextFloat().coerceIn(0.25f, 0.92f),
                                                hairlineBorderAlpha = if (lockBorder) draftOverlayChrome.hairlineBorderAlpha else rng.nextFloat().coerceIn(0.10f, 0.70f),
                                                itemFillAlpha = if (lockCardFill) draftOverlayChrome.itemFillAlpha else rng.nextFloat().coerceIn(0.35f, 0.95f),
                                                watermarkAlpha = if (lockWatermark) draftOverlayChrome.watermarkAlpha else (rng.nextFloat() * 0.18f),
                                                cornerRadiusDp = if (lockRadius) draftOverlayChrome.cornerRadiusDp else (4 + rng.nextInt(25)).toFloat()
                                            )
                                            draftOverlayChrome = next
                                            commitBrand(overlayChrome = next)
                                        },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                        modifier = Modifier.height(28.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Shuffle,
                                            contentDescription = null,
                                            tint = previewAccent,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text("Randomize Unlocked", color = previewAccent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                    TextButton(
                                        onClick = {
                                            val reset = OverlayChromeConfig.forPreset(draftOverlayChrome.preset)
                                            draftOverlayChrome = reset
                                            commitBrand(overlayChrome = reset)
                                        },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                        modifier = Modifier.height(28.dp)
                                    ) {
                                        Text("Reset to Preset", color = previewAccent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Collapsible 3-Layer Fallback Cover Art Editor
            }

            item {
                CoverArtEditorCard(
                    brand = brand.copy(
                        accentPrefix = draftPrefix.trim().ifBlank { "ouR" },
                        primarySuffix = draftSuffix.trim().ifBlank { "ecipes" },
                        iconStyle = draftIconStyle,
                        customLogoPath = draftCustomLogoPath
                    ),
                    config = coverArtConfig,
                    onConfigChange = { updated ->
                        coverArtConfig = updated
                        localStore.saveCoverArtConfig(updated)
                    }
                )
            }

            // App Info & Recent Changes
            item {
                val chrome = LocalOverlayChrome.current
                val tokens = LocalThemeTokens.current
                val borderAlpha = chrome.hairlineBorderAlpha.coerceIn(0f, 1f)
                val sectionBorder = if (borderAlpha > 0f) {
                    BorderStroke(OverlayChrome.InnerBorderWidth, previewAccent.copy(alpha = (borderAlpha * 0.65f).coerceIn(0f, 1f)))
                } else null

                Surface(
                    shape = RoundedCornerShape(chrome.cornerRadiusDp.dp),
                    color = tokens.surfaceElevated,
                    border = sectionBorder,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        val hasUnseenTours = TourRegistry.allManifests.any { (completedTourVersions[it.id] ?: 0) < it.version }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { expandTours = !expandTours },
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "Guided tours",
                                        color = previewAccent,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 0.8.sp
                                    )
                                    if (hasUnseenTours) {
                                        Box(
                                            modifier = Modifier
                                                .size(7.dp)
                                                .background(previewAccent, CircleShape)
                                        )
                                    }
                                }
                                Text(
                                    text = "Walkthroughs & feature refreshers",
                                    color = tokens.textSecondary,
                                    fontSize = 12.sp
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                IconButton(
                                    onClick = {
                                        if (showTourSearch) {
                                            tourSearchQuery = ""
                                            showTourSearch = false
                                        } else {
                                            expandTours = true
                                            showTourSearch = true
                                        }
                                    },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Search,
                                        contentDescription = "Search tours",
                                        tint = if (showTourSearch) previewAccent else tokens.textSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                if (hasUnseenTours) {
                                    WispyGhostButton(
                                        text = "Mark all",
                                        onClick = onMarkAllToursComplete
                                    )
                                }
                                if (completedTourVersions.isNotEmpty()) {
                                    WispyGhostButton(
                                        text = "Reset",
                                        onClick = onResetTourHistory
                                    )
                                }
                                Icon(
                                    imageVector = if (expandTours) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                    contentDescription = null,
                                    tint = tokens.textSecondary
                                )
                            }
                        }

                        if (expandTours) {
                            val trimmedQuery = tourSearchQuery.trim()
                            val filteredManifests = remember(trimmedQuery) {
                                if (trimmedQuery.isEmpty()) {
                                    TourRegistry.allManifests
                                } else {
                                    TourRegistry.allManifests.filter { manifest ->
                                        manifest.matchesSearch(trimmedQuery)
                                    }
                                }
                            }
                            if (showTourSearch) {
                                OutlinedTextField(
                                    value = tourSearchQuery,
                                    onValueChange = { tourSearchQuery = it },
                                    singleLine = true,
                                    placeholder = {
                                        Text(
                                            text = "Search tour topics...",
                                            color = tokens.textSecondary,
                                            fontSize = 12.5.sp
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.Search,
                                            contentDescription = null,
                                            tint = previewAccent,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    },
                                    trailingIcon = {
                                        IconButton(
                                            onClick = {
                                                tourSearchQuery = ""
                                                showTourSearch = false
                                            }
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Close,
                                                contentDescription = "Close search",
                                                tint = tokens.textSecondary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    },
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedTextColor = tokens.textPrimary,
                                        unfocusedTextColor = tokens.textPrimary,
                                        focusedBorderColor = previewAccent,
                                        unfocusedBorderColor = tokens.textSecondary.copy(alpha = 0.35f),
                                        focusedContainerColor = tokens.surface.copy(alpha = (chrome.itemFillAlpha * 0.7f).coerceIn(0.15f, 0.75f)),
                                        unfocusedContainerColor = tokens.surface.copy(alpha = (chrome.itemFillAlpha * 0.55f).coerceIn(0.12f, 0.65f)),
                                        cursorColor = previewAccent
                                    ),
                                    shape = RoundedCornerShape(inputRadius),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            val tourRowState = rememberLazyListState()
                            if (filteredManifests.isEmpty()) {
                                Text(
                                    text = "No tours match \"$trimmedQuery\"",
                                    color = tokens.textSecondary,
                                    fontSize = 12.sp,
                                    modifier = Modifier.padding(vertical = 18.dp, horizontal = 4.dp)
                                )
                            } else
                            LazyRow(
                                state = tourRowState,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy((-28).dp),
                                contentPadding = PaddingValues(horizontal = 104.dp, vertical = 10.dp)
                            ) {
                                items(filteredManifests, key = { it.id }) { manifest ->
                                    val completedVer = completedTourVersions[manifest.id] ?: 0
                                    val isCompleted = completedVer >= manifest.version

                                    val cardZIndex by remember(tourRowState, manifest.id) {
                                        derivedStateOf { tourCardDeckZIndex(tourRowState, manifest.id, false) }
                                    }
                                    Box(
                                        modifier = Modifier
                                            .zIndex(cardZIndex)
                                            .tourHorizontalCardFlow(tourRowState, manifest.id)
                                    ) {
                                        BrandedPosterCard(
                                            title = manifest.title,
                                            categoryLabel = if (isCompleted) "DONE" else "NEW",
                                            metaLine = "${manifest.steps.size} steps • " + if (isCompleted) "Replay" else "Start Tour",
                                            imagePath = null,
                                            brand = brand,
                                            config = coverArtConfig,
                                            description = manifest.summary,
                                            badgeText = if (isCompleted) "✓" else "NEW",
                                            width = 152.dp,
                                            height = 196.dp,
                                            focusAlpha = if (isCompleted) 0.78f else 1f,
                                            textBoost = if (isCompleted) 0.45f else 0.9f,
                                            onClick = { onLaunchTour(manifest) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                StorageSyncSettingsCard(startExpanded = startOnStorageExpanded)
            }

            item {
                AppInfoCard()
            }
        }
    }

    if (showResetBrandConfirm) {
        AlertDialog(
            onDismissRequest = { showResetBrandConfirm = false },
            title = { Text("Reset Brand & Colors?") },
            text = { Text("This resets your logo, wordmark, fallback cover art style, overlay style, and all 3 custom theme colors back to ouRecipes defaults.") },
            confirmButton = {
                TextButton(onClick = {
                    draftPrefix = "ouR"
                    draftSuffix = "ecipes"
                    draftIconStyle = "spoon_bookmark"
                    draftCustomLogoPath = null
                    draftAccentHex = null
                    draftBackgroundHex = null
                    draftSurfaceHex = null
                    draftOverlayChrome = OverlayChromeConfig.WISPY
                    customHexInput = ""
                    coverArtConfig = CoverArtConfig()
                    localStore.saveCoverArtConfig(CoverArtConfig())
                    commitBrand(
                        prefix = "ouR",
                        suffix = "ecipes",
                        iconStyle = "spoon_bookmark",
                        customLogoPath = null,
                        accentHex = null,
                        backgroundHex = null,
                        surfaceHex = null,
                        overlayChrome = OverlayChromeConfig.WISPY
                    )
                    showResetBrandConfirm = false
                }) {
                    Text("Reset", color = previewAccent, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetBrandConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun OverlaySliderRow(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    valueLabel: String = "${(value * 100).roundToInt()}%",
    isLocked: Boolean = false,
    onToggleLock: (() -> Unit)? = null,
    onValueChange: (Float) -> Unit
) {
    val tokens = LocalThemeTokens.current
    Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (onToggleLock != null) {
                    IconButton(
                        onClick = onToggleLock,
                        modifier = Modifier.size(20.dp)
                    ) {
                        Icon(
                            imageVector = if (isLocked) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                            contentDescription = if (isLocked) "Unlock $label" else "Lock $label",
                            tint = if (isLocked) tokens.accent else tokens.textSecondary.copy(alpha = 0.55f),
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }
                Text(label, color = if (isLocked) tokens.accent else tokens.textSecondary, fontSize = 11.sp)
            }
            Text(valueLabel, color = tokens.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.Medium)
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = { if (!isLocked) onValueChange(it) },
            enabled = !isLocked,
            valueRange = range,
            modifier = Modifier.height(28.dp)
        )
    }
}

private fun tourCardDeckZIndex(
    rowState: LazyListState,
    itemKey: Any,
    isHighlighted: Boolean
): Float {
    if (isHighlighted) return 30f
    val layoutInfo = rowState.layoutInfo
    val itemInfo = layoutInfo.visibleItemsInfo.firstOrNull { it.key == itemKey } ?: return 0f
    val viewportCenter = (layoutInfo.viewportStartOffset + layoutInfo.viewportEndOffset) / 2f
    val itemCenter = itemInfo.offset + itemInfo.size / 2f
    val normalizedDist = (abs(itemCenter - viewportCenter) / itemInfo.size.coerceAtLeast(1).toFloat())
    return (20f - normalizedDist * 5f).coerceAtLeast(0f)
}

private fun Modifier.tourHorizontalCardFlow(
    rowState: LazyListState,
    itemKey: Any,
    baseScale: Float = 1f
): Modifier = graphicsLayer {
    val layoutInfo = rowState.layoutInfo
    val itemInfo = layoutInfo.visibleItemsInfo.firstOrNull { it.key == itemKey }
    if (itemInfo != null && itemInfo.size > 0) {
        val viewportCenter = (layoutInfo.viewportStartOffset + layoutInfo.viewportEndOffset) / 2f
        val itemCenter = itemInfo.offset + itemInfo.size / 2f
        val signedDist = (itemCenter - viewportCenter) / itemInfo.size.toFloat()
        val absDist = abs(signedDist).coerceIn(0f, 5f)
        val t = (absDist / 2.8f).coerceIn(0f, 1f)

        cameraDistance = 12f * density

        val flowScale = lerp(1.06f, 0.78f, t)
        scaleX = baseScale * flowScale
        scaleY = baseScale * flowScale
        alpha = lerp(1f, 0.78f, t * t)

        rotationY = (signedDist.coerceIn(-2.5f, 2.5f) * -12f)

        val targetDist = (1f - 0.5f.pow(absDist)) * 1.18f + (absDist * 0.12f)
        val desiredCenterOffset = if (signedDist < 0f) -targetDist else targetDist
        translationX = (desiredCenterOffset - signedDist) * itemInfo.size.toFloat()

        translationY = (absDist.pow(1.6f) * 6f) * density
    } else {
        translationX = 0f
        translationY = 0f
        rotationY = 0f
        scaleX = baseScale
        scaleY = baseScale
        alpha = 1f
    }
}
