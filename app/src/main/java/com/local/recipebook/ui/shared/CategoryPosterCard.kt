/*
 * FILE MAP
 * - CategoryPosterCard: binder-tab collection card linked to LocalOverlayChrome (cornerRadiusDp + hairline borders)
 */
package com.local.recipebook.ui.shared

import android.graphics.BitmapFactory
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Folder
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
import com.local.recipebook.core.theme.LocalThemeTokens
import kotlinx.coroutines.delay
import java.io.File

@Composable
fun CategoryPosterCard(
    title: String,
    recipeCount: Int,
    coverImagePath: String?,
    fallbackImagePaths: List<String> = emptyList(),
    recipePreviewTitles: List<String> = emptyList(),
    tags: List<String> = emptyList(),
    timeRangeLabel: String? = null,
    averageRatingLabel: String? = null,
    width: Dp = 164.dp,
    height: Dp = 212.dp,
    isExpanded: Boolean = false,
    focusAlpha: Float = 1f,
    textBoost: Float = 0f,
    slideshowIntervalMs: Long = 4_000L,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalThemeTokens.current
    val chrome = LocalOverlayChrome.current
    val cardRadius = chrome.cornerRadiusDp.dp
    val innerFrameRadius = (chrome.cornerRadiusDp - 5f).coerceAtLeast(2f).dp
    val borderAlpha = chrome.hairlineBorderAlpha.coerceIn(0f, 1f)

    val clampedFocus = focusAlpha.coerceIn(0f, 1f)
    val clampedBoost = textBoost.coerceIn(0f, 1f)

    val titleAlpha = lerp(lerp(0.10f, 0.42f, clampedBoost), lerp(0.36f, 0.92f, clampedBoost), clampedFocus)
    val detailAlpha = (clampedFocus * clampedFocus) * lerp(0.18f, 0.78f, clampedBoost)
    val metaAlpha = lerp(lerp(0.08f, 0.36f, clampedBoost), lerp(0.22f, 0.78f, clampedBoost), clampedFocus)
    val badgeAlpha = lerp(lerp(0.10f, 0.44f, clampedBoost), lerp(0.22f, 0.72f, clampedBoost), clampedFocus)
    val outOfFocusScrimAlpha = (1f - clampedFocus) * 0.50f

    val imagePool = remember(coverImagePath, fallbackImagePaths) {
        if (!coverImagePath.isNullOrBlank() && File(coverImagePath).exists()) {
            listOf(coverImagePath)
        } else {
            fallbackImagePaths
                .map { it.trim() }
                .filter { it.isNotEmpty() && File(it).exists() }
                .distinct()
        }
    }

    var activeSlideIndex by remember(imagePool) { mutableIntStateOf(0) }
    LaunchedEffect(imagePool, slideshowIntervalMs) {
        if (imagePool.size <= 1) return@LaunchedEffect
        while (true) {
            delay(slideshowIntervalMs)
            activeSlideIndex = (activeSlideIndex + 1) % imagePool.size
        }
    }

    val currentPath = imagePool.getOrNull(activeSlideIndex % imagePool.size.coerceAtLeast(1))
    val hasPhotos = imagePool.isNotEmpty()

    val borderStroke = if (isExpanded) {
        BorderStroke(2.dp, tokens.accent)
    } else if (borderAlpha <= 0f) {
        null
    } else {
        BorderStroke(1.25.dp, tokens.accent.copy(alpha = (borderAlpha * if (hasPhotos) 1.35f else 1.1f).coerceIn(0f, 1f)))
    }

    Column(
        modifier = modifier
            .width(width)
            .clickable(onClick = onClick)
    ) {
        Surface(
            modifier = Modifier
                .padding(start = 14.dp)
                .width(62.dp)
                .height(8.dp),
            shape = RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp),
            color = if (isExpanded) tokens.accent else tokens.accent.copy(alpha = 0.45f)
        ) {}

        Surface(
            modifier = Modifier
                .size(width = width, height = height)
                .clip(RoundedCornerShape(cardRadius)),
            shape = RoundedCornerShape(cardRadius),
            color = tokens.surfaceElevated,
            border = borderStroke
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                if (hasPhotos && currentPath != null) {
                    Crossfade(
                        targetState = currentPath,
                        animationSpec = tween(durationMillis = 700),
                        label = "category_poster_slideshow"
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
                                        Color.Black.copy(alpha = 0.14f),
                                        Color.Black.copy(alpha = 0.40f),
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
                                Brush.verticalGradient(
                                    colors = listOf(
                                        tokens.surfaceElevated,
                                        tokens.surface,
                                        tokens.accent.copy(alpha = 0.14f)
                                    )
                                )
                            )
                    )
                    Text(
                        text = title.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "C",
                        color = tokens.accent,
                        fontSize = 86.sp,
                        fontWeight = FontWeight.Black,
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(end = 10.dp)
                            .alpha(chrome.watermarkAlpha.coerceIn(0f, 0.35f) * 1.6f)
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(7.dp)
                    ) {
                        Surface(
                            modifier = Modifier.fillMaxSize(),
                            color = Color.Transparent,
                            shape = RoundedCornerShape(innerFrameRadius),
                            border = if (borderAlpha > 0f) BorderStroke(0.75.dp, tokens.accent.copy(alpha = (borderAlpha * 0.9f).coerceIn(0f, 1f))) else null
                        ) {}
                    }
                }

                if (outOfFocusScrimAlpha > 0.01f) {
                    Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = outOfFocusScrimAlpha)))
                }

                Surface(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp)
                        .alpha(badgeAlpha),
                    shape = RoundedCornerShape(6.dp),
                    color = if (hasPhotos) Color.Black.copy(alpha = 0.28f) else tokens.background.copy(alpha = 0.38f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(imageVector = Icons.Rounded.Folder, contentDescription = null, tint = tokens.accent.copy(alpha = 0.80f), modifier = Modifier.size(10.dp))
                        Text(
                            text = "$recipeCount ${if (recipeCount == 1) "recipe" else "recipes"}",
                            color = if (hasPhotos) Color.White else tokens.textPrimary,
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.2.sp
                        )
                    }
                }

                val footerMeta = remember(timeRangeLabel, averageRatingLabel) {
                    listOfNotNull(timeRangeLabel, averageRatingLabel).filter { it.isNotBlank() }.joinToString(" • ")
                }
                val visibleRecipes = remember(recipePreviewTitles) {
                    recipePreviewTitles.map { it.trim() }.filter { it.isNotEmpty() }.take(3)
                }
                val formattedTags = remember(tags) {
                    tags.map { it.trim().removePrefix("#") }.filter { it.isNotEmpty() }.distinct().take(3).joinToString(" ") { "#$it" }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomStart)
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = title,
                        color = if (hasPhotos) Color.White else tokens.textPrimary,
                        fontSize = 15.sp,
                        lineHeight = 18.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.alpha(titleAlpha)
                    )

                    if (visibleRecipes.isNotEmpty()) {
                        Column(modifier = Modifier.fillMaxWidth().alpha(detailAlpha), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            visibleRecipes.forEach { recTitle ->
                                Text(text = "· $recTitle", color = if (hasPhotos) Color.White else tokens.textSecondary, fontSize = 9.5.sp, lineHeight = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }

                    if (formattedTags.isNotBlank()) {
                        Text(text = formattedTags, color = tokens.accent.copy(alpha = 0.85f), fontSize = 9.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.alpha(detailAlpha))
                    }

                    if (footerMeta.isNotBlank()) {
                        HorizontalDivider(color = if (hasPhotos) Color.White.copy(alpha = 0.16f) else tokens.border.copy(alpha = 0.6f), thickness = 0.75.dp, modifier = Modifier.padding(top = 2.dp))
                        Text(text = footerMeta, color = if (hasPhotos) Color.White else tokens.textSecondary, fontSize = 10.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.alpha(metaAlpha))
                    }
                }
            }
        }
    }
}