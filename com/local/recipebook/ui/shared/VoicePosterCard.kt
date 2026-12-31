/*
 * FILE MAP
 * - VoicePosterCard: branded poster card for a single Android TTS voice (uses LocalThemeTokens + LocalOverlayChrome)
 * - VoiceCollectionRow: horizontal carousel shelf row grouping voices (e.g. Recommended Network vs Offline Ready)
 * - VoicePosterShelf: vertical shelf containing the grouped voice collections with inline preview & selection
 */
package com.local.recipebook.ui.shared

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.local.recipebook.core.theme.LocalThemeTokens
import com.local.recipebook.domain.devices.AndroidVoiceOption

@Composable
fun VoicePosterShelf(
    voices: List<AndroidVoiceOption>,
    selectedVoiceName: String,
    cloudTtsEnabled: Boolean,
    cloudTtsEndpoint: String,
    onSelectVoice: (String) -> Unit,
    onPreviewVoice: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalThemeTokens.current
    val networkVoices = voices.filter { it.isNetwork }
    val localVoices = voices.filterNot { it.isNetwork }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (networkVoices.isNotEmpty()) {
            VoiceCollectionRow(
                title = "Recommended • Natural (Network)",
                subtitle = "Warmer, more natural voices — best for guided tours",
                voices = networkVoices,
                selectedVoiceName = selectedVoiceName,
                onSelectVoice = onSelectVoice,
                onPreviewVoice = onPreviewVoice
            )
        }
        if (localVoices.isNotEmpty()) {
            VoiceCollectionRow(
                title = "Offline Ready • Local",
                subtitle = "Instant on-device voices — works with zero internet",
                voices = localVoices,
                selectedVoiceName = selectedVoiceName,
                onSelectVoice = onSelectVoice,
                onPreviewVoice = onPreviewVoice
            )
        }
        if (cloudTtsEnabled && cloudTtsEndpoint.isNotBlank()) {
            Text(
                text = "Cloud AI TTS is active (set in Speakers • Advanced). Your selected device voice is used as offline fallback.",
                color = tokens.textSecondary.copy(alpha = 0.78f),
                fontSize = 11.sp
            )
        }
    }
}

@Composable
fun VoiceCollectionRow(
    title: String,
    subtitle: String,
    voices: List<AndroidVoiceOption>,
    selectedVoiceName: String,
    onSelectVoice: (String) -> Unit,
    onPreviewVoice: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalThemeTokens.current
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Column(modifier = Modifier.padding(horizontal = 2.dp)) {
            Text(
                text = title,
                color = tokens.accent.copy(alpha = 0.92f),
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                color = tokens.textSecondary.copy(alpha = 0.75f),
                fontSize = 10.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(horizontal = 2.dp)
        ) {
            items(voices, key = { it.name }) { voice ->
                VoicePosterCard(
                    voice = voice,
                    isSelected = voice.name == selectedVoiceName,
                    onSelect = { onSelectVoice(voice.name) },
                    onPreview = { onPreviewVoice(voice.name) }
                )
            }
        }
    }
}

@Composable
fun VoicePosterCard(
    voice: AndroidVoiceOption,
    isSelected: Boolean,
    onSelect: () -> Unit,
    onPreview: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalThemeTokens.current
    val chrome = LocalOverlayChrome.current
    val cornerRadius = (chrome.cornerRadiusDp * 0.85f).coerceIn(8f, 22f).dp
    val borderAlpha = chrome.hairlineBorderAlpha.coerceIn(0f, 1f)
    val cardBorder = when {
        isSelected -> BorderStroke(1.5.dp, tokens.accent.copy(alpha = 0.92f))
        borderAlpha > 0f -> BorderStroke(
            OverlayChrome.InnerBorderWidth,
            tokens.accent.copy(alpha = (borderAlpha * 0.65f).coerceIn(0.10f, 0.55f))
        )
        else -> null
    }
    val cardFill = if (isSelected) {
        tokens.accent.copy(alpha = (chrome.itemFillAlpha * 0.35f).coerceIn(0.12f, 0.24f))
    } else {
        tokens.surface.copy(alpha = (chrome.itemFillAlpha + 0.08f).coerceIn(0.24f, 0.62f))
    }

    Surface(
        modifier = modifier
            .width(146.dp)
            .height(104.dp)
            .clickable(onClick = onSelect),
        shape = RoundedCornerShape(cornerRadius),
        color = cardFill,
        shadowElevation = 0.dp,
        border = cardBorder
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(10.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top badge row: network/local icon + active check pip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = if (voice.isNetwork) Icons.Rounded.Cloud else Icons.Rounded.Smartphone,
                        contentDescription = if (voice.isNetwork) "Network voice" else "Offline local voice",
                        tint = if (isSelected) tokens.accent else tokens.textSecondary.copy(alpha = 0.80f),
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = voice.personaTag,
                        color = if (isSelected) tokens.accent else tokens.textSecondary.copy(alpha = 0.80f),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1
                    )
                }
                if (isSelected) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = "Selected voice",
                        tint = tokens.accent,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }

            // Center title + quality subtitle
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = voice.displayName,
                    color = tokens.textPrimary.copy(alpha = 0.95f),
                    fontSize = 13.5.sp,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${voice.qualityLabel} • ${voice.shortCode.ifBlank { "US English" }}",
                    color = tokens.textSecondary.copy(alpha = 0.72f),
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Bottom action strip: waveform indicator + dedicated inline play preview button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.GraphicEq,
                        contentDescription = null,
                        tint = if (isSelected) tokens.accent else tokens.textSecondary.copy(alpha = 0.45f),
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = if (isSelected) "Active" else "Tap to use",
                        color = if (isSelected) tokens.accent else tokens.textSecondary.copy(alpha = 0.65f),
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .background(
                            color = tokens.accent.copy(alpha = if (isSelected) 0.24f else 0.14f),
                            shape = CircleShape
                        )
                        .clickable(onClick = onPreview),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = "Preview ${voice.displayName}",
                        tint = tokens.accent,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        }
    }
}
