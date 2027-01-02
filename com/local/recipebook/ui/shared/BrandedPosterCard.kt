/*
 * FILE MAP
 * - PosterKind: RECIPE, MEAL, SHELF
 * - BrandedPosterCard: 3-layer fallback/photo poster card linked to LocalOverlayChrome (cornerRadiusDp + hairline borders)
 */
package com.local.recipebook.ui.shared

import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import com.local.recipebook.core.branding.BrandSkin
import com.local.recipebook.core.theme.LocalThemeTokens
import com.local.recipebook.data.storage.*
import java.io.File
import kotlin.math.abs

enum class PosterKind {
    RECIPE,
    MEAL,
    SHELF
}

private val KITCHEN_ICONS = listOf(
    Icons.Rounded.RestaurantMenu,
    Icons.Rounded.LocalDining,
    Icons.Rounded.SoupKitchen,
    Icons.Rounded.BakeryDining,
    Icons.Rounded.LocalFireDepartment,
    Icons.Rounded.Eco,
    Icons.Rounded.Coffee,
    Icons.Rounded.Cake
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun BrandedPosterCard(
    title: String,
    categoryLabel: String,
    metaLine: String,
    imagePath: String?,
    brand: BrandSkin,
    config: CoverArtConfig,
    modifier: Modifier = Modifier,
    kind: PosterKind = PosterKind.RECIPE,
    badgeText: String? = null,
    description: String = "",
    prepCookLine: String = "",
    nutritionSnapshot: NutritionSnapshot? = null,
    showNutrition: Boolean = false,
    width: Dp = if (kind == PosterKind.MEAL) 172.dp else 148.dp,
    height: Dp = 196.dp,
    isSelected: Boolean = false,
    isSelectionMode: Boolean = false,
    isFavorite: Boolean = false,
    rating: Int = 0,
    hasActiveTimer: Boolean = false,
    isHomeOnly: Boolean = false,
    houseSigilId: String? = null,
    userSigilId: String? = null,
    forkCount: Int = 0,
    focusAlpha: Float = 1f,
    textBoost: Float = 0f,
    onClick: () -> Unit = {},
    onLongClick: (() -> Unit)? = null
) {
    val tokens = LocalThemeTokens.current
    val chrome = LocalOverlayChrome.current
    val cardRadius = chrome.cornerRadiusDp.dp
    val innerFrameRadius = (chrome.cornerRadiusDp - 5f).coerceAtLeast(2f).dp
    val borderAlpha = chrome.hairlineBorderAlpha.coerceIn(0f, 1f)

    val clampedFocus = focusAlpha.coerceIn(0f, 1f)
    val clampedBoost = textBoost.coerceIn(0f, 1f)

    val titleAlpha = lerp(lerp(0.10f, 0.42f, clampedBoost), lerp(0.36f, 0.92f, clampedBoost), clampedFocus)
    val metaAlpha = lerp(lerp(0.08f, 0.36f, clampedBoost), lerp(0.22f, 0.80f, clampedBoost), clampedFocus)
    val detailAlpha = (clampedFocus * clampedFocus) * lerp(0.18f, 0.80f, clampedBoost)
    val badgeAlpha = lerp(lerp(0.10f, 0.44f, clampedBoost), lerp(0.22f, 0.72f, clampedBoost), clampedFocus)
    val outOfFocusScrimAlpha = (1f - clampedFocus) * 0.52f

    val bitmap = remember(imagePath) {
        if (!imagePath.isNullOrBlank() && File(imagePath).exists()) {
            runCatching { BitmapFactory.decodeFile(imagePath)?.asImageBitmap() }.getOrNull()
        } else {
            null
        }
    }
    val showPhoto = bitmap != null && !config.overridePhotos

    val hash = remember(title, categoryLabel, kind) {
        abs((title + categoryLabel + kind.name).hashCode())
    }

    val backdropBase = when (config.backdropColorRole) {
        CoverColorRole.SURFACE -> tokens.surfaceElevated
        CoverColorRole.BACKGROUND -> tokens.background
        CoverColorRole.ACCENT -> tokens.accent
        CoverColorRole.MUTED_ACCENT -> tokens.accent.copy(alpha = 0.22f)
        CoverColorRole.TEXT_PRIMARY -> tokens.textPrimary
    }

    val emblemColor = when (config.emblemColorRole) {
        CoverColorRole.SURFACE -> tokens.surfaceElevated
        CoverColorRole.BACKGROUND -> tokens.background
        CoverColorRole.ACCENT -> tokens.accent
        CoverColorRole.MUTED_ACCENT -> tokens.accent.copy(alpha = 0.5f)
        CoverColorRole.TEXT_PRIMARY -> tokens.textPrimary
    }

    val emblemAlpha = when (config.emblemOpacity) {
        CoverEmblemOpacity.SUBTLE -> 0.12f
        CoverEmblemOpacity.SOFT -> 0.28f
        CoverEmblemOpacity.BOLD -> 0.82f
    }

    val emblemSizeDp = when (config.emblemSize) {
        CoverEmblemSize.SMALL -> 36.dp
        CoverEmblemSize.MEDIUM -> 58.dp
        CoverEmblemSize.LARGE -> 88.dp
    }

    val emblemAlignment = when (config.emblemPlacement) {
        CoverEmblemPlacement.TOP_LEFT -> Alignment.TopStart
        CoverEmblemPlacement.TOP_RIGHT -> Alignment.TopEnd
        CoverEmblemPlacement.CENTER -> Alignment.Center
        CoverEmblemPlacement.BEHIND_TITLE -> Alignment.BottomEnd
    }

    val isDarkBackdrop = showPhoto ||
            config.scrimMode == CoverScrimMode.DARK ||
            (config.scrimMode == CoverScrimMode.AUTO && config.backdropColorRole != CoverColorRole.ACCENT)

    val textColor = when {
        showPhoto -> Color.White
        config.backdropColorRole == CoverColorRole.ACCENT && config.scrimMode == CoverScrimMode.AUTO -> tokens.background
        config.scrimMode == CoverScrimMode.LIGHT -> Color(0xFF1A1A1A)
        else -> tokens.textPrimary
    }

    val metaColor = when {
        showPhoto -> Color.White.copy(alpha = 0.85f)
        config.backdropColorRole == CoverColorRole.ACCENT && config.scrimMode == CoverScrimMode.AUTO -> tokens.background.copy(alpha = 0.85f)
        config.scrimMode == CoverScrimMode.LIGHT -> Color(0xFF444444)
        else -> tokens.textSecondary
    }

    val eyebrowText = when (config.eyebrowSource) {
        CoverEyebrowSource.CATEGORY -> categoryLabel.trim().uppercase()
        CoverEyebrowSource.BRAND -> brand.fullDisplayName.uppercase()
        CoverEyebrowSource.NONE -> ""
    }

    val borderStroke = if (isSelected) {
        BorderStroke(2.dp, tokens.accent)
    } else if (borderAlpha <= 0f) {
        null
    } else if (showPhoto) {
        BorderStroke(1.dp, tokens.border.copy(alpha = borderAlpha.coerceAtMost(0.9f)))
    } else {
        BorderStroke(
            width = if (kind == PosterKind.MEAL) 1.5.dp else 1.dp,
            color = tokens.accent.copy(alpha = (borderAlpha * if (kind == PosterKind.MEAL) 1.4f else 1.1f).coerceIn(0f, 1f))
        )
    }

    Box(
        modifier = modifier.size(
            width = width + if (kind == PosterKind.MEAL) 6.dp else 0.dp,
            height = height + if (kind == PosterKind.MEAL) 6.dp else 0.dp
        )
    ) {
        if (kind == PosterKind.MEAL) {
            Surface(
                modifier = Modifier
                    .size(width = width - 8.dp, height = height - 8.dp)
                    .align(Alignment.TopEnd),
                shape = RoundedCornerShape(cardRadius),
                color = tokens.surface,
                border = if (borderAlpha > 0f) BorderStroke(1.dp, tokens.accent.copy(alpha = (borderAlpha * 0.7f).coerceIn(0f, 1f))) else null
            ) {}
            Surface(
                modifier = Modifier
                    .size(width = width - 4.dp, height = height - 4.dp)
                    .align(Alignment.Center)
                    .offset(x = 2.dp, y = (-2).dp),
                shape = RoundedCornerShape(cardRadius),
                color = tokens.surfaceElevated,
                border = if (borderAlpha > 0f) BorderStroke(1.dp, tokens.accent.copy(alpha = (borderAlpha * 1.1f).coerceIn(0f, 1f))) else null
            ) {}
        }

        Surface(
            modifier = Modifier
                .size(width = width, height = height)
                .align(if (kind == PosterKind.MEAL) Alignment.BottomStart else Alignment.Center)
                .clip(RoundedCornerShape(cardRadius))
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = onLongClick
                ),
            shape = RoundedCornerShape(cardRadius),
            color = backdropBase,
            border = borderStroke
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                if (showPhoto) {
                    Image(
                        bitmap = bitmap!!,
                        contentDescription = title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    FallbackBackdropLayer(
                        config = config,
                        baseColor = backdropBase,
                        accentColor = tokens.accent,
                        variationHash = hash,
                        innerFrameRadius = innerFrameRadius,
                        borderAlpha = borderAlpha
                    )

                    if (config.emblemContent != CoverEmblemContent.NONE) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(12.dp),
                            contentAlignment = emblemAlignment
                        ) {
                            EmblemLayer(
                                content = config.emblemContent,
                                title = title,
                                brand = brand,
                                color = emblemColor,
                                alpha = emblemAlpha,
                                sizeDp = emblemSizeDp,
                                icon = if (kind == PosterKind.MEAL) {
                                    Icons.Rounded.RestaurantMenu
                                } else {
                                    KITCHEN_ICONS[hash % KITCHEN_ICONS.size]
                                }
                            )
                        }
                    }
                }

                val scrimColors = when {
                    showPhoto -> listOf(
                        Color.Transparent,
                        Color.Black.copy(alpha = 0.25f),
                        Color.Black.copy(alpha = 0.85f)
                    )
                    config.scrimMode == CoverScrimMode.LIGHT -> listOf(
                        Color.Transparent,
                        Color.White.copy(alpha = 0.55f),
                        Color.White.copy(alpha = 0.88f)
                    )
                    config.scrimMode == CoverScrimMode.DARK -> listOf(
                        Color.Transparent,
                        Color.Black.copy(alpha = 0.35f),
                        Color.Black.copy(alpha = 0.80f)
                    )
                    else -> listOf(Color.Transparent, Color.Transparent)
                }

                if (scrimColors.any { it != Color.Transparent }) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Brush.verticalGradient(scrimColors))
                    )
                }

                if (outOfFocusScrimAlpha > 0.01f) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = outOfFocusScrimAlpha))
                    )
                }

                val effectiveBadge = badgeText ?: when (kind) {
                    PosterKind.MEAL -> "MEAL"
                    PosterKind.SHELF -> "SHELF"
                    PosterKind.RECIPE -> null
                }
                if (!effectiveBadge.isNullOrBlank()) {
                    Surface(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(8.dp)
                            .alpha(badgeAlpha),
                        shape = RoundedCornerShape(6.dp),
                        color = if (isDarkBackdrop) {
                            Color.Black.copy(alpha = 0.28f)
                        } else {
                            tokens.background.copy(alpha = 0.38f)
                        }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = when (kind) {
                                    PosterKind.MEAL -> Icons.Rounded.RestaurantMenu
                                    PosterKind.SHELF -> Icons.Rounded.Bookmark
                                    PosterKind.RECIPE -> Icons.Rounded.LocalDining
                                },
                                contentDescription = null,
                                tint = tokens.accent.copy(alpha = 0.80f),
                                modifier = Modifier.size(10.dp)
                            )
                            Text(
                                text = effectiveBadge.uppercase(),
                                color = if (isDarkBackdrop) Color.White else tokens.textPrimary,
                                fontSize = 8.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 0.4.sp
                            )
                        }
                    }
                }

                // Top-left: Subtle Home-only indicator (hidden when shared with guests)
                if (isHomeOnly && effectiveBadge.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = tokens.surface.copy(alpha = 0.82f),
                        border = BorderStroke(0.75.dp, tokens.border.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(8.dp)
                            .alpha(badgeAlpha)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = "Home only",
                                tint = tokens.textSecondary,
                                modifier = Modifier.size(11.dp)
                            )
                            Text(
                                text = "Home",
                                color = tokens.textSecondary,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .alpha(badgeAlpha),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (hasActiveTimer) {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .background(tokens.timerActive, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Timer,
                                contentDescription = "Timer running",
                                tint = Color.White,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
                    if (rating > 0 && !isSelectionMode) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = (if (isDarkBackdrop) Color.Black else Color.White).copy(alpha = 0.42f),
                            border = BorderStroke(0.75.dp, tokens.accent.copy(alpha = 0.65f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Star,
                                    contentDescription = "$rating stars",
                                    tint = tokens.accent,
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = "$rating",
                                    color = if (isDarkBackdrop) Color.White else tokens.textPrimary,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                    if (isFavorite && !isSelectionMode) {
                        Surface(
                            shape = CircleShape,
                            color = (if (isDarkBackdrop) Color.Black else Color.White).copy(alpha = 0.42f),
                            border = BorderStroke(0.75.dp, tokens.accent.copy(alpha = 0.65f))
                        ) {
                            Box(
                                modifier = Modifier.size(22.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Favorite,
                                    contentDescription = "Favorite",
                                    tint = tokens.accent,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }
                    }
                    if (isSelectionMode) {
                        Icon(
                            imageVector = if (isSelected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                            contentDescription = null,
                            tint = if (isSelected) tokens.accent else Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                val textAlign = when (config.titleAlignment) {
                    CoverTitleAlignment.CENTER -> TextAlign.Center
                    else -> TextAlign.Start
                }
                val columnAlignment = when (config.titleAlignment) {
                    CoverTitleAlignment.CENTER -> Alignment.CenterHorizontally
                    else -> Alignment.Start
                }
                val boxAlignment = when (config.titleAlignment) {
                    CoverTitleAlignment.CENTER -> Alignment.Center
                    CoverTitleAlignment.LEFT -> Alignment.CenterStart
                    CoverTitleAlignment.BOTTOM_LEFT -> Alignment.BottomStart
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(boxAlignment)
                        .padding(11.dp),
                    horizontalAlignment = columnAlignment,
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    if (eyebrowText.isNotBlank() && !showPhoto) {
                        Text(
                            text = eyebrowText,
                            color = if (config.backdropColorRole == CoverColorRole.ACCENT) tokens.background.copy(alpha = 0.8f) else tokens.accent,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = textAlign,
                            modifier = Modifier.alpha(metaAlpha)
                        )
                    }
                    Text(
                        text = title,
                        color = textColor,
                        fontSize = 14.sp,
                        lineHeight = 16.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = textAlign,
                        modifier = Modifier.alpha(titleAlpha)
                    )

                    if (description.isNotBlank()) {
                        Text(
                            text = description,
                            color = metaColor.copy(alpha = 0.88f),
                            fontSize = 10.sp,
                            lineHeight = 12.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = textAlign,
                            modifier = Modifier.alpha(detailAlpha)
                        )
                    }

                    val timeAndMeta = if (prepCookLine.isNotBlank()) prepCookLine else metaLine
                    if (timeAndMeta.isNotBlank()) {
                        Text(
                            text = timeAndMeta,
                            color = metaColor,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = textAlign,
                            modifier = Modifier.alpha(metaAlpha)
                        )
                    }

                    if (showNutrition && nutritionSnapshot != null && nutritionSnapshot.calories > 0) {
                        val p = nutritionSnapshot.proteinGrams
                        val c = nutritionSnapshot.carbsGrams
                        val f = nutritionSnapshot.fatGrams
                        val totalMacros = (p + c + f).coerceAtLeast(1)

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 2.dp)
                                .alpha(detailAlpha),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "${nutritionSnapshot.calories} kcal • ${p}P ${c}C ${f}F",
                                color = metaColor.copy(alpha = 0.92f),
                                fontSize = 9.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = textAlign
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(3.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(Color.White.copy(alpha = 0.14f)),
                                horizontalArrangement = Arrangement.spacedBy(1.dp)
                            ) {
                                if (p > 0) {
                                    Box(Modifier.weight(p.toFloat() / totalMacros).fillMaxHeight().background(Color(0xFF4ADE80)))
                                }
                                if (c > 0) {
                                    Box(Modifier.weight(c.toFloat() / totalMacros).fillMaxHeight().background(Color(0xFF60A5FA)))
                                }
                                if (f > 0) {
                                    Box(Modifier.weight(f.toFloat() / totalMacros).fillMaxHeight().background(Color(0xFFFBBF24)))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FallbackBackdropLayer(
    config: CoverArtConfig,
    baseColor: Color,
    accentColor: Color,
    variationHash: Int,
    innerFrameRadius: Dp,
    borderAlpha: Float
) {
    val variant = if (config.varyAcrossCards) variationHash % 4 else 0
    val accentStrength = if (config.varyAcrossCards) {
        when (variant) {
            0 -> 0.16f
            1 -> 0.24f
            2 -> 0.12f
            else -> 0.20f
        }
    } else 0.18f

    when (config.backdropType) {
        CoverBackdropType.SOLID -> {
            Box(modifier = Modifier.fillMaxSize().background(baseColor))
        }
        CoverBackdropType.GRADIENT -> {
            val brush = when (variant) {
                0 -> Brush.linearGradient(colors = listOf(baseColor, accentColor.copy(alpha = accentStrength)), start = Offset.Zero, end = Offset(400f, 520f))
                1 -> Brush.verticalGradient(colors = listOf(accentColor.copy(alpha = accentStrength), baseColor))
                2 -> Brush.linearGradient(colors = listOf(accentColor.copy(alpha = accentStrength), baseColor), start = Offset(400f, 0f), end = Offset(0f, 520f))
                else -> Brush.verticalGradient(colors = listOf(baseColor, accentColor.copy(alpha = accentStrength)))
            }
            Box(modifier = Modifier.fillMaxSize().background(brush))
        }
        CoverBackdropType.EDITORIAL -> {
            Box(modifier = Modifier.fillMaxSize().background(baseColor).padding(6.dp)) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = Color.Transparent,
                    shape = RoundedCornerShape(innerFrameRadius),
                    border = if (borderAlpha > 0f) BorderStroke(1.dp, accentColor.copy(alpha = (borderAlpha * 1.2f).coerceIn(0f, 1f))) else null
                ) {}
            }
        }
        CoverBackdropType.PATTERN -> {
            Canvas(modifier = Modifier.fillMaxSize().background(baseColor)) {
                val step = 22.dp.toPx()
                val dotColor = accentColor.copy(alpha = 0.14f)
                var y = step / 2f
                while (y < size.height) {
                    var x = step / 2f
                    while (x < size.width) {
                        drawCircle(color = dotColor, radius = 1.6.dp.toPx(), center = Offset(x, y))
                        x += step
                    }
                    y += step
                }
            }
        }
    }
}

@Composable
private fun EmblemLayer(
    content: CoverEmblemContent,
    title: String,
    brand: BrandSkin,
    color: Color,
    alpha: Float,
    sizeDp: Dp,
    icon: ImageVector
) {
    when (content) {
        CoverEmblemContent.NONE -> Unit
        CoverEmblemContent.BRAND_LOGO -> {
            Text(text = brand.accentPrefix.take(2).ifBlank { "oR" }, color = color, fontSize = (sizeDp.value * 0.65f).sp, fontWeight = FontWeight.Black, modifier = Modifier.alpha(alpha))
        }
        CoverEmblemContent.MONOGRAM -> {
            val letter = title.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "R"
            Text(text = letter, color = color, fontSize = (sizeDp.value * 0.85f).sp, fontWeight = FontWeight.Black, modifier = Modifier.alpha(alpha))
        }
        CoverEmblemContent.KITCHEN_ICON -> {
            Icon(imageVector = icon, contentDescription = null, tint = color, modifier = Modifier.size(sizeDp).alpha(alpha))
        }
    }
}
