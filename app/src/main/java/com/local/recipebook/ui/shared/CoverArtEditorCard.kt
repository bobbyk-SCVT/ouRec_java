package com.local.recipebook.ui.shared

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.local.recipebook.core.branding.BrandSkin
import com.local.recipebook.core.theme.LocalThemeTokens
import com.local.recipebook.ui.shared.LocalOverlayChrome
import com.local.recipebook.ui.shared.OverlayChrome
import com.local.recipebook.data.storage.*

private enum class CoverLayerTab(val label: String) {
    BASE("1. Base"),
    EMBLEM("2. Emblem"),
    TEXT("3. Text")
}

private val SAMPLE_COVERS = listOf(
    Triple("Lemon Herb Chicken", "Dinner", "25m • 4 srv"),
    Triple("Brown Butter Cookies", "Baking", "35m • 24 cookies"),
    Triple("Garlic Miso Ramen", "Weeknight", "20m • 2 srv"),
    Triple("Summer Peach Crisp", "Desserts", "45m • 6 srv")
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CoverArtEditorCard(
    brand: BrandSkin,
    config: CoverArtConfig,
    onConfigChange: (CoverArtConfig) -> Unit,
    modifier: Modifier = Modifier,
    initiallyExpanded: Boolean = false
) {
    val tokens = LocalThemeTokens.current
    var isExpanded by remember { mutableStateOf(initiallyExpanded) }
    var activeTab by remember { mutableStateOf(CoverLayerTab.BASE) }
    var sampleIdx by remember { mutableIntStateOf(0) }
    val sample = SAMPLE_COVERS[sampleIdx % SAMPLE_COVERS.size]

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = tokens.surfaceElevated,
        shape = RoundedCornerShape(14.dp),
        border = if (LocalOverlayChrome.current.hairlineBorderAlpha > 0f) BorderStroke(OverlayChrome.InnerBorderWidth, tokens.accent.copy(alpha = (LocalOverlayChrome.current.hairlineBorderAlpha * 0.68f).coerceIn(0f, 1f))) else null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .animateContentSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header row (always visible)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { isExpanded = !isExpanded },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "BRANDED COVER ART",
                        color = tokens.accent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (config.overridePhotos) {
                            "Overriding all recipe photos with generated poster style"
                        } else {
                            "Generated poster style for recipes without photos"
                        },
                        color = tokens.textSecondary,
                        fontSize = 11.sp
                    )
                }
                Icon(
                    imageVector = if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (isExpanded) "Collapse cover art editor" else "Expand cover art editor",
                    tint = tokens.textSecondary
                )
            }

            if (isExpanded) {
                // Live preview + Randomize / Reset
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BrandedPosterCard(
                        title = sample.first,
                        categoryLabel = sample.second,
                        metaLine = sample.third,
                        imagePath = null,
                        brand = brand,
                        config = config,
                        width = 104.dp,
                        height = 138.dp,
                        onClick = { sampleIdx++ }
                    )

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "LIVE PREVIEW",
                            color = tokens.textSecondary,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Tap the card to cycle sample recipes. Changes save automatically.",
                            color = tokens.textSecondary,
                            fontSize = 11.sp,
                            lineHeight = 15.sp
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            OutlinedButton(
                                onClick = { onConfigChange(randomizeCoverConfig(config.overridePhotos)) },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(32.dp),
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Casino,
                                    contentDescription = null,
                                    tint = tokens.accent,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = "Shuffle",
                                    color = tokens.accent,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1
                                )
                            }
                            OutlinedButton(
                                onClick = { onConfigChange(CoverArtConfig()) },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(32.dp),
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.RestartAlt,
                                    contentDescription = null,
                                    tint = tokens.textSecondary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = "Reset",
                                    color = tokens.textSecondary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                // 3-tab layer strip
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CoverLayerTab.entries.forEach { tab ->
                        val selected = tab == activeTab
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clickable { activeTab = tab },
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) tokens.accent else tokens.surface,
                            border = BorderStroke(1.dp, if (selected) tokens.accent else tokens.border)
                        ) {
                            Text(
                                text = tab.label,
                                color = if (selected) tokens.background else tokens.textPrimary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .padding(vertical = 8.dp, horizontal = 6.dp)
                                    .wrapContentWidth(Alignment.CenterHorizontally)
                            )
                        }
                    }
                }

                HorizontalDivider(color = tokens.border)

                // Active layer controls
                when (activeTab) {
                    CoverLayerTab.BASE -> {
                        OptionSection(label = "Style") {
                            CoverBackdropType.entries.forEach { type ->
                                CompactSelectPill(
                                    label = when (type) {
                                        CoverBackdropType.SOLID -> "Solid"
                                        CoverBackdropType.GRADIENT -> "Gradient"
                                        CoverBackdropType.EDITORIAL -> "Editorial"
                                        CoverBackdropType.PATTERN -> "Pattern"
                                    },
                                    selected = config.backdropType == type,
                                    onClick = { onConfigChange(config.copy(backdropType = type)) }
                                )
                            }
                        }

                        OptionSection(label = "Color Role") {
                            listOf(
                                CoverColorRole.SURFACE to "Surface",
                                CoverColorRole.BACKGROUND to "Bg",
                                CoverColorRole.ACCENT to "Accent",
                                CoverColorRole.MUTED_ACCENT to "Muted"
                            ).forEach { (role, label) ->
                                CompactSelectPill(
                                    label = label,
                                    selected = config.backdropColorRole == role,
                                    onClick = { onConfigChange(config.copy(backdropColorRole = role)) }
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Vary subtly across cards",
                                color = tokens.textPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Switch(
                                checked = config.varyAcrossCards,
                                onCheckedChange = { onConfigChange(config.copy(varyAcrossCards = it)) }
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Override recipe photos",
                                    color = tokens.textPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = "Use this style even on cards with photos",
                                    color = tokens.textSecondary,
                                    fontSize = 10.sp
                                )
                            }
                            Switch(
                                checked = config.overridePhotos,
                                onCheckedChange = { onConfigChange(config.copy(overridePhotos = it)) }
                            )
                        }
                    }

                    CoverLayerTab.EMBLEM -> {
                        OptionSection(label = "Mark") {
                            listOf(
                                CoverEmblemContent.BRAND_LOGO to "Logo",
                                CoverEmblemContent.MONOGRAM to "Letter",
                                CoverEmblemContent.KITCHEN_ICON to "Icon",
                                CoverEmblemContent.NONE to "None"
                            ).forEach { (content, label) ->
                                CompactSelectPill(
                                    label = label,
                                    selected = config.emblemContent == content,
                                    onClick = { onConfigChange(config.copy(emblemContent = content)) }
                                )
                            }
                        }

                        if (config.emblemContent != CoverEmblemContent.NONE) {
                            OptionSection(label = "Color") {
                                listOf(
                                    CoverColorRole.ACCENT to "Accent",
                                    CoverColorRole.TEXT_PRIMARY to "Text",
                                    CoverColorRole.BACKGROUND to "Bg"
                                ).forEach { (role, label) ->
                                    CompactSelectPill(
                                        label = label,
                                        selected = config.emblemColorRole == role,
                                        onClick = { onConfigChange(config.copy(emblemColorRole = role)) }
                                    )
                                }
                            }

                            OptionSection(label = "Size & Opacity") {
                                listOf(
                                    CoverEmblemSize.SMALL to "S",
                                    CoverEmblemSize.MEDIUM to "M",
                                    CoverEmblemSize.LARGE to "L"
                                ).forEach { (sz, label) ->
                                    CompactSelectPill(
                                        label = label,
                                        selected = config.emblemSize == sz,
                                        onClick = { onConfigChange(config.copy(emblemSize = sz)) }
                                    )
                                }
                                Spacer(Modifier.width(4.dp))
                                listOf(
                                    CoverEmblemOpacity.SUBTLE to "12%",
                                    CoverEmblemOpacity.SOFT to "28%",
                                    CoverEmblemOpacity.BOLD to "82%"
                                ).forEach { (op, label) ->
                                    CompactSelectPill(
                                        label = label,
                                        selected = config.emblemOpacity == op,
                                        onClick = { onConfigChange(config.copy(emblemOpacity = op)) }
                                    )
                                }
                            }

                            OptionSection(label = "Placement") {
                                listOf(
                                    CoverEmblemPlacement.TOP_LEFT to "TL",
                                    CoverEmblemPlacement.TOP_RIGHT to "TR",
                                    CoverEmblemPlacement.CENTER to "Center",
                                    CoverEmblemPlacement.BEHIND_TITLE to "Behind"
                                ).forEach { (spot, label) ->
                                    CompactSelectPill(
                                        label = label,
                                        selected = config.emblemPlacement == spot,
                                        onClick = { onConfigChange(config.copy(emblemPlacement = spot)) }
                                    )
                                }
                            }
                        }
                    }

                    CoverLayerTab.TEXT -> {
                        OptionSection(label = "Eyebrow Label") {
                            listOf(
                                CoverEyebrowSource.CATEGORY to "Category",
                                CoverEyebrowSource.BRAND to "Brand",
                                CoverEyebrowSource.NONE to "None"
                            ).forEach { (src, label) ->
                                CompactSelectPill(
                                    label = label,
                                    selected = config.eyebrowSource == src,
                                    onClick = { onConfigChange(config.copy(eyebrowSource = src)) }
                                )
                            }
                        }

                        OptionSection(label = "Title Alignment") {
                            listOf(
                                CoverTitleAlignment.BOTTOM_LEFT to "Bottom-Left",
                                CoverTitleAlignment.LEFT to "Middle-Left",
                                CoverTitleAlignment.CENTER to "Center"
                            ).forEach { (align, label) ->
                                CompactSelectPill(
                                    label = label,
                                    selected = config.titleAlignment == align,
                                    onClick = { onConfigChange(config.copy(titleAlignment = align)) }
                                )
                            }
                        }

                        OptionSection(label = "Contrast Scrim") {
                            listOf(
                                CoverScrimMode.AUTO to "Auto",
                                CoverScrimMode.LIGHT to "Light",
                                CoverScrimMode.DARK to "Dark"
                            ).forEach { (mode, label) ->
                                CompactSelectPill(
                                    label = label,
                                    selected = config.scrimMode == mode,
                                    onClick = { onConfigChange(config.copy(scrimMode = mode)) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OptionSection(
    label: String,
    content: @Composable FlowRowScope.() -> Unit
) {
    val tokens = LocalThemeTokens.current
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(
            text = label.uppercase(),
            color = tokens.textSecondary,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.5.sp
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            content = content
        )
    }
}

@Composable
private fun CompactSelectPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val tokens = LocalThemeTokens.current
    Surface(
        modifier = Modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(8.dp),
        color = if (selected) tokens.accent.copy(alpha = 0.18f) else tokens.surface,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) tokens.accent else tokens.border
        )
    ) {
        Text(
            text = label,
            color = if (selected) tokens.accent else tokens.textPrimary,
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}

private fun randomizeCoverConfig(overridePhotos: Boolean): CoverArtConfig {
    return CoverArtConfig(
        backdropType = CoverBackdropType.entries.random(),
        backdropColorRole = listOf(
            CoverColorRole.SURFACE,
            CoverColorRole.BACKGROUND,
            CoverColorRole.ACCENT,
            CoverColorRole.MUTED_ACCENT
        ).random(),
        varyAcrossCards = true,
        overridePhotos = overridePhotos,
        emblemContent = CoverEmblemContent.entries.random(),
        emblemColorRole = listOf(
            CoverColorRole.ACCENT,
            CoverColorRole.TEXT_PRIMARY,
            CoverColorRole.BACKGROUND
        ).random(),
        emblemOpacity = CoverEmblemOpacity.entries.random(),
        emblemSize = CoverEmblemSize.entries.random(),
        emblemPlacement = CoverEmblemPlacement.entries.random(),
        eyebrowSource = CoverEyebrowSource.entries.random(),
        titleAlignment = CoverTitleAlignment.entries.random(),
        scrimMode = CoverScrimMode.AUTO
    )
}