/*
 * FILE MAP
 * - MealPosterCard: stacked-deck meal card linked to LocalOverlayChrome (cornerRadiusDp + hairline borders)
 */
package com.local.recipebook.ui.shared

import android.graphics.BitmapFactory
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.RestaurantMenu
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import com.local.recipebook.core.branding.BrandSkin
import com.local.recipebook.core.theme.LocalThemeTokens
import com.local.recipebook.data.storage.CoverArtConfig
import com.local.recipebook.data.storage.CoverColorRole
import kotlinx.coroutines.delay
import java.io.File

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MealPosterCard(
    title: String,
    courseCount: Int,
    courseLines: List<String>,
    imagePaths: List<String>,
    brand: BrandSkin,
    config: CoverArtConfig,
    modifier: Modifier = Modifier,
    totalMinutes: Int = 0,
    rating: Int = 0,
    showRatings: Boolean = false,
    nutritionSnapshot: NutritionSnapshot? = null,
    showNutrition: Boolean = false,
    width: Dp = 180.dp,
    height: Dp = 212.dp,
    isSelected: Boolean = false,
    isSelectionMode: Boolean = false,
    isFavorite: Boolean = false,
    focusAlpha: Float = 1f,
    textBoost: Float = 0f,
    slideshowIntervalMs: Long = 4_000L,
    onClick: () -> Unit = {},
    onLongClick: (() -> Unit)? = null
) {
    val tokens = LocalThemeTokens.current
    val chrome = LocalOverlayChrome.current
    val cardRadius = chrome.cornerRadiusDp.dp
    val borderAlpha = chrome.hairlineBorderAlpha.coerceIn(0f, 1f)

    val clampedFocus = focusAlpha.coerceIn(0f, 1f)
    val clampedBoost = textBoost.coerceIn(0f, 1f)

    val titleAlpha = lerp(lerp(0.10f, 0.42f, clampedBoost), lerp(0.36f, 0.92f, clampedBoost), clampedFocus)
    val metaAlpha = lerp(lerp(0.08f, 0.36f, clampedBoost), lerp(0.22f, 0.80f, clampedBoost), clampedFocus)
    val badgeAlpha = lerp(lerp(0.10f, 0.44f, clampedBoost), lerp(0.22f, 0.72f, clampedBoost), clampedFocus)
    val outOfFocusScrimAlpha = (1f - clampedFocus) * 0.50f

    val validPaths = remember(imagePaths) {
        imagePaths
            .map { it.trim() }
            .filter { it.isNotEmpty() && File(it).exists() }
            .distinct()
    }

    var activeSlideIndex by remember(validPaths) { mutableIntStateOf(0) }
    LaunchedEffect(validPaths, slideshowIntervalMs) {
        if (validPaths.size <= 1) return@LaunchedEffect
        while (true) {
            delay(slideshowIntervalMs)
            activeSlideIndex = (activeSlideIndex + 1) % validPaths.size
        }
    }

    val currentPath = validPaths.getOrNull(activeSlideIndex % validPaths.size.coerceAtLeast(1))
    val hasPhotos = validPaths.isNotEmpty()

    val backdropBase = when (config.backdropColorRole) {
        CoverColorRole.SURFACE -> tokens.surfaceElevated
        CoverColorRole.BACKGROUND -> tokens.background
        CoverColorRole.ACCENT -> tokens.accent.copy(alpha = 0.22f)
        CoverColorRole.MUTED_ACCENT -> tokens.accent.copy(alpha = 0.18f)
        CoverColorRole.TEXT_PRIMARY -> tokens.surfaceElevated
    }

    val textColor = if (hasPhotos) Color.White else tokens.textPrimary
    val metaColor = if (hasPhotos) Color.White else tokens.textSecondary
    val dividerColor = if (hasPhotos) Color.White.copy(alpha = 0.18f) else tokens.border.copy(alpha = 0.6f)

    val deckOffset = 6.dp
    val totalLayersOffset = deckOffset * 2

    val borderStroke = if (isSelected) {
        BorderStroke(2.dp, tokens.accent)
    } else if (borderAlpha <= 0f) {
        null
    } else {
        BorderStroke(
            width = 1.5.dp,
            color = tokens.accent.copy(alpha = (borderAlpha * if (hasPhotos) 1.5f else 1.25f).coerceIn(0f, 1f))
        )
    }

    Box(
        modifier = modifier.size(
            width = width + totalLayersOffset,
            height = height + totalLayersOffset
        )
    ) {
        Surface(
            modifier = Modifier
                .size(width = width, height = height)
                .align(Alignment.TopEnd),
            shape = RoundedCornerShape(cardRadius),
            color = tokens.surface.copy(alpha = 0.72f),
            border = if (borderAlpha > 0f) BorderStroke(1.dp, tokens.accent.copy(alpha = (borderAlpha * 0.65f).coerceIn(0f, 1f))) else null
        ) {}

        Surface(
            modifier = Modifier
                .size(width = width, height = height)
                .align(Alignment.TopEnd)
                .offset(x = -deckOffset, y = deckOffset),
            shape = RoundedCornerShape(cardRadius),
            color = tokens.surfaceElevated.copy(alpha = 0.88f),
            border = if (borderAlpha > 0f) BorderStroke(1.dp, tokens.accent.copy(alpha = (borderAlpha * 1.05f).coerceIn(0f, 1f))) else null
        ) {}

        Surface(
            modifier = Modifier
                .size(width = width, height = height)
                .align(Alignment.BottomStart)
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
                if (hasPhotos && currentPath != null) {
                    Crossfade(
                        targetState = currentPath,
                        animationSpec = tween(durationMillis = 700),
                        label = "meal_poster_slideshow"
                    ) { path ->
                        val bmp = remember(path) {
                            runCatching { BitmapFactory.decodeFile(path)?.asImageBitmap() }.getOrNull()
                        }
                        if (bmp != null) {
                            Image(
                                bitmap = bmp,
                                contentDescription = title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color.Black.copy(alpha = 0.32f),
                                        Color.Black.copy(alpha = 0.56f),
                                        Color.Black.copy(alpha = 0.84f)
                                    )
                                )
                            )
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(
                                        backdropBase,
                                        tokens.accent.copy(alpha = 0.14f)
                                    )
                                )
                            )
                    )
                }

                if (outOfFocusScrimAlpha > 0.01f) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = outOfFocusScrimAlpha))
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(11.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .alpha(badgeAlpha),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = if (hasPhotos) Color.Black.copy(alpha = 0.28f) else tokens.background.copy(alpha = 0.38f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.RestaurantMenu,
                                    contentDescription = null,
                                    tint = tokens.accent.copy(alpha = 0.80f),
                                    modifier = Modifier.size(10.dp)
                                )
                                Text(
                                    text = "$courseCount ${if (courseCount == 1) "course" else "courses"}",
                                    color = textColor,
                                    fontSize = 8.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = 0.2.sp
                                )
                            }
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (isFavorite && !isSelectionMode) {
                                Icon(Icons.Rounded.Favorite, "Favorite", tint = tokens.accent, modifier = Modifier.size(16.dp))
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
                    }

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "MEAL",
                            color = tokens.accent,
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp,
                            modifier = Modifier.alpha(metaAlpha)
                        )
                        Text(
                            text = title,
                            color = textColor,
                            fontSize = 15.sp,
                            lineHeight = 18.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.alpha(titleAlpha)
                        )

                        if (courseLines.isNotEmpty()) {
                            HorizontalDivider(color = dividerColor, thickness = 0.75.dp)
                            val showOverflow = courseLines.size > 3
                            val visibleCourses = if (showOverflow) courseLines.take(2) else courseLines.take(3)
                            val remainingCount = courseLines.size - visibleCourses.size

                            Column(modifier = Modifier.alpha(metaAlpha), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                visibleCourses.forEach { course ->
                                    Text(text = "• $course", color = metaColor, fontSize = 10.sp, lineHeight = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                if (remainingCount > 0) {
                                    Text(text = "+ $remainingCount more", color = tokens.accent, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                }
                            }
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .alpha(metaAlpha),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        val hasNutrition = showNutrition && nutritionSnapshot != null && nutritionSnapshot.hasData
                        val summaryParts = buildList {
                            if (totalMinutes > 0) add("${totalMinutes}m")
                            if (showRatings && rating > 0) add("★$rating")
                            if (hasNutrition) add("${nutritionSnapshot!!.calories} kcal")
                        }
                        if (summaryParts.isNotEmpty() || hasNutrition) {
                            HorizontalDivider(color = dividerColor, thickness = 0.75.dp)
                        }
                        if (summaryParts.isNotEmpty()) {
                            Text(text = summaryParts.joinToString(" • "), color = textColor, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        if (hasNutrition) {
                            MacroSegmentedBar(snapshot = nutritionSnapshot!!, modifier = Modifier.fillMaxWidth(), height = 4.dp)
                            Text(text = "${nutritionSnapshot.proteinGrams}P  ${nutritionSnapshot.carbsGrams}C  ${nutritionSnapshot.fatGrams}F", color = metaColor, fontSize = 9.sp, maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}