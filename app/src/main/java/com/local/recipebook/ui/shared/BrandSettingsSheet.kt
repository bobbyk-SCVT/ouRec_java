/*
 * FILE MAP
 * - BrandSettingsSheet: Theme & Appearance sheet with tucked collapsible sections:
 *   Logo/Wordmark, Color Scheme, 3-Color Override, Surface & Overlay Style (presets + live preview + full-range sliders),
 *   CoverArtEditorCard, and AppInfoCard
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.local.recipebook.core.branding.BrandSkin
import com.local.recipebook.core.branding.OverlayChromeConfig
import com.local.recipebook.core.theme.BuiltInThemes
import com.local.recipebook.core.theme.LocalThemeTokens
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
    onDismiss: () -> Unit
) {
    val tokens = LocalThemeTokens.current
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

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = previewSurface
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .animateContentSize(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 28.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Theme & Appearance",
                        color = tokens.textPrimary,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold
                    )
                    if (showIdentityEditor) {
                        TextButton(onClick = { showResetBrandConfirm = true }) {
                            Text("Reset Brand", color = previewAccent, fontSize = 12.sp)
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
                    shape = RoundedCornerShape(14.dp),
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
                                text = "LOGO EMBLEM",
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
                            text = "CUSTOM BRAND WORDMARK",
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
                                label = { Text("Accent Prefix") },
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
                                label = { Text("Brand Name") },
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
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "COLOR SCHEME",
                        color = previewAccent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = tokens.surfaceElevated,
                        shape = RoundedCornerShape(12.dp),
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
                    shape = RoundedCornerShape(12.dp),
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
                                        label = { Text("${activeSlot.label} Hex (e.g. #E07A5F)", fontSize = 11.sp) },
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
                    shape = RoundedCornerShape(12.dp),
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

                                // Full-Range Fine-tune Sliders
                                OverlaySliderRow(
                                    label = "Backdrop Wash",
                                    value = draftOverlayChrome.veilAlpha,
                                    range = 0.00f..1.00f,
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
                                    onValueChange = { v ->
                                        val next = draftOverlayChrome.copy(cornerRadiusDp = v.coerceIn(4f, 28f))
                                        draftOverlayChrome = next
                                        commitBrand(overlayChrome = next)
                                    }
                                )

                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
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
    onValueChange: (Float) -> Unit
) {
    val tokens = LocalThemeTokens.current
    Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(label, color = tokens.textSecondary, fontSize = 11.sp)
            Text(valueLabel, color = tokens.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.Medium)
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range,
            modifier = Modifier.height(28.dp)
        )
    }
}