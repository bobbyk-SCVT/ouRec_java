/*
 * FILE MAP
 * - VoicePosterShelf: single tall-poster voice carousel with smarter groupings (Studio, Everyday, Offline, All)
 *   and smooth crossfade between groups
 * - Tapping a card focuses it, selects it, and auto-speaks a preview; tapping the Stop/Mute icon kills speech immediately;
 *   scrolling the speaking card out of view or dismissing the sheet also stops speech cleanly
 * - Uses BrandedPosterCard-matched tall portrait ratio (126dp x 176dp), wispy voice watermark iconography,
 *   and crisp readable surface backing so underlying recipe text never bleeds through
 */
package com.local.recipebook.ui.shared

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.SpatialAudioOff
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import androidx.compose.ui.zIndex
import com.local.recipebook.core.theme.LocalThemeTokens
import com.local.recipebook.domain.devices.AndroidVoiceOption
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.pow

private val VOICE_WATERMARKS = listOf(
    Icons.Rounded.RecordVoiceOver,
    Icons.Rounded.GraphicEq,
    Icons.Rounded.Hearing,
    Icons.Rounded.AutoAwesome,
    Icons.Rounded.SpatialAudioOff
)

private data class VoiceCollectionTab(
    val id: String,
    val label: String,
    val icon: ImageVector,
    val voices: List<AndroidVoiceOption>
)

private fun voiceCardDeckZIndex(
    rowState: LazyListState,
    itemKey: Any,
    isFocused: Boolean
): Float {
    if (isFocused) return 30f
    val layoutInfo = rowState.layoutInfo
    val itemInfo = layoutInfo.visibleItemsInfo.firstOrNull { it.key == itemKey } ?: return 0f
    val viewportCenter = (layoutInfo.viewportStartOffset + layoutInfo.viewportEndOffset) / 2f
    val itemCenter = itemInfo.offset + itemInfo.size / 2f
    val normalizedDist = (abs(itemCenter - viewportCenter) / itemInfo.size.coerceAtLeast(1).toFloat())
    return (20f - normalizedDist * 5f).coerceAtLeast(0f)
}

private fun Modifier.voiceHorizontalCardFlow(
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

        val flowScale = lerp(1.06f, 0.74f, t)
        scaleX = baseScale * flowScale
        scaleY = baseScale * flowScale
        alpha = lerp(1f, 0.84f, t * t)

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

@Composable
fun VoicePosterShelf(
    voices: List<AndroidVoiceOption>,
    selectedVoiceName: String,
    isSpeaking: Boolean,
    cloudTtsEnabled: Boolean,
    cloudTtsEndpoint: String,
    onSelectAndPreviewVoice: (String) -> Unit,
    onStopSpeaking: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalThemeTokens.current
    val chrome = LocalOverlayChrome.current
    val pillRadius = (chrome.cornerRadiusDp * 0.65f).coerceIn(6f, 24f).dp
    val scope = rememberCoroutineScope()

    // Stop speech if the Voice shelf leaves composition
    DisposableEffect(Unit) {
        onDispose {
            onStopSpeaking()
        }
    }

    val studioVoices = remember(voices) { voices.filter { it.isNetwork || it.quality >= 400 } }
    val everydayVoices = remember(voices) { voices.filter { !it.isNetwork && it.quality < 400 } }
    val offlineVoices = remember(voices) { voices.filterNot { it.isNetwork } }

    val tabs = remember(voices) {
        buildList {
            if (studioVoices.isNotEmpty()) {
                add(VoiceCollectionTab("studio", "Expressive (${studioVoices.size})", Icons.Rounded.AutoAwesome, studioVoices))
            }
            if (offlineVoices.isNotEmpty()) {
                add(VoiceCollectionTab("offline", "Offline (${offlineVoices.size})", Icons.Rounded.Smartphone, offlineVoices))
            }
            if (everydayVoices.isNotEmpty() && everydayVoices.size != offlineVoices.size) {
                add(VoiceCollectionTab("everyday", "Classic (${everydayVoices.size})", Icons.Rounded.RecordVoiceOver, everydayVoices))
            }
            add(VoiceCollectionTab("all", "All (${voices.size})", Icons.Rounded.GraphicEq, voices))
        }
    }

    var activeTabId by remember(tabs) {
        mutableStateOf("all")
    }
    var speakingVoiceName by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(isSpeaking) {
        if (!isSpeaking) speakingVoiceName = null
    }

    val activeTab = tabs.firstOrNull { it.id == activeTabId } ?: tabs.firstOrNull()

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // 1. Top row: Group filter pills + Stop/Kill speaker button when speaking
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            LazyRow(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                itemsIndexed(tabs, key = { _, t -> t.id }) { _, tab ->
                    val isActive = tab.id == activeTab?.id
                    val pillBorderAlpha = if (isActive) {
                        (chrome.hairlineBorderAlpha * 1.9f).coerceIn(0.28f, 0.72f)
                    } else {
                        (chrome.hairlineBorderAlpha * 0.9f).coerceIn(0.14f, 0.42f)
                    }
                    Surface(
                        onClick = {
                            if (activeTabId != tab.id) {
                                onStopSpeaking()
                                activeTabId = tab.id
                            }
                        },
                        shape = RoundedCornerShape(pillRadius),
                        color = if (isActive) {
                            tokens.accent.copy(alpha = 0.22f)
                        } else {
                            tokens.surfaceElevated.copy(alpha = 0.72f)
                        },
                        border = BorderStroke(
                            if (isActive) OverlayChrome.OuterBorderWidth else OverlayChrome.InnerBorderWidth,
                            tokens.accent.copy(alpha = pillBorderAlpha)
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = null,
                                tint = if (isActive) tokens.accent else tokens.textSecondary.copy(alpha = 0.85f),
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = tab.label,
                                color = if (isActive) tokens.accent else tokens.textPrimary.copy(alpha = 0.82f),
                                fontSize = 11.sp,
                                fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Medium,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            AnimatedVisibility(visible = isSpeaking) {
                Surface(
                    onClick = {
                        speakingVoiceName = null
                        onStopSpeaking()
                    },
                    shape = CircleShape,
                    color = tokens.accent.copy(alpha = 0.24f),
                    border = BorderStroke(1.dp, tokens.accent.copy(alpha = 0.75f)),
                    modifier = Modifier.padding(start = 8.dp).size(30.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.VolumeOff,
                            contentDescription = "Stop voice preview",
                            tint = tokens.accent,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        // 2. Single tall-poster voice carousel with crossfade transition
        if (activeTab != null) {
            AnimatedContent(
                targetState = activeTab,
                transitionSpec = {
                    fadeIn(tween(420, easing = FastOutSlowInEasing)) togetherWith
                        fadeOut(tween(280, easing = FastOutSlowInEasing))
                },
                label = "voice_stream_fade"
            ) { currentTab ->
                val voicesRowState = rememberLazyListState()

                // Auto-stop speech if the speaking card scrolls far out of view
                LaunchedEffect(voicesRowState, speakingVoiceName) {
                    val activeSpk = speakingVoiceName ?: return@LaunchedEffect
                    snapshotFlow { voicesRowState.layoutInfo.visibleItemsInfo.map { it.key } }
                        .collect { visibleKeys ->
                            if (activeSpk !in visibleKeys) {
                                speakingVoiceName = null
                                onStopSpeaking()
                            }
                        }
                }

                LazyRow(
                    state = voicesRowState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(198.dp),
                    contentPadding = PaddingValues(horizontal = 104.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy((-28).dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    itemsIndexed(currentTab.voices, key = { _, v -> v.name }) { idx, voice ->
                        val isSelected = voice.name == selectedVoiceName
                        val isThisSpeaking = isSpeaking && speakingVoiceName == voice.name
                        VoicePosterCard(
                            voice = voice,
                            watermarkIcon = VOICE_WATERMARKS[idx % VOICE_WATERMARKS.size],
                            isSelected = isSelected,
                            isSpeaking = isThisSpeaking,
                            onClick = {
                                if (isThisSpeaking) {
                                    speakingVoiceName = null
                                    onStopSpeaking()
                                } else {
                                    speakingVoiceName = voice.name
                                    onSelectAndPreviewVoice(voice.name)
                                    scope.launch {
                                        voicesRowState.animateScrollToItem(idx)
                                    }
                                }
                            },
                            modifier = Modifier
                                .zIndex(voiceCardDeckZIndex(voicesRowState, voice.name, isSelected))
                                .voiceHorizontalCardFlow(
                                    rowState = voicesRowState,
                                    itemKey = voice.name,
                                    baseScale = if (isSelected) 1.03f else 0.96f
                                )
                        )
                    }
                }
            }
        }

        if (cloudTtsEnabled && cloudTtsEndpoint.isNotBlank()) {
            Text(
                text = "Cloud AI TTS is active (Speakers • Advanced). Device voice is used as offline fallback.",
                color = tokens.textSecondary.copy(alpha = 0.80f),
                fontSize = 11.sp
            )
        }
    }
}

@Composable
fun VoicePosterCard(
    voice: AndroidVoiceOption,
    watermarkIcon: ImageVector,
    isSelected: Boolean,
    isSpeaking: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalThemeTokens.current
    val chrome = LocalOverlayChrome.current
    val cardRadius = (chrome.cornerRadiusDp * 0.9f).coerceIn(10f, 22f).dp

    // Crisp opaque-enough backing so recipe titles behind the overlay never bleed through
    val cardBgTop = if (isSelected) {
        tokens.surfaceElevated.copy(alpha = 0.96f)
    } else {
        tokens.surface.copy(alpha = 0.92f)
    }
    val cardBgBottom = if (isSelected) {
        tokens.accent.copy(alpha = 0.20f)
    } else {
        tokens.surfaceElevated.copy(alpha = 0.94f)
    }

    val borderStroke = if (isSelected) {
        BorderStroke(1.5.dp, tokens.accent.copy(alpha = 0.90f))
    } else {
        BorderStroke(0.75.dp, tokens.accent.copy(alpha = 0.28f))
    }

    // Tall, slender portrait poster ratio matching BrandedPosterCard (126 x 176 dp)
    Surface(
        modifier = modifier
            .width(126.dp)
            .height(176.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(cardRadius),
        color = Color.Transparent,
        shadowElevation = 0.dp,
        border = borderStroke
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(cardBgTop, cardBgBottom)
                    )
                )
        ) {
            // Wispy contemporary voice watermark
            Icon(
                imageVector = watermarkIcon,
                contentDescription = null,
                tint = if (isSelected) tokens.accent else tokens.textSecondary,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .size(96.dp)
                    .offset(x = 18.dp, y = (-6).dp)
                    .alpha(if (isSelected) 0.14f else 0.08f)
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(11.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Top row: Network/Offline badge + Active check
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (voice.isNetwork) Icons.Rounded.Cloud else Icons.Rounded.Smartphone,
                        contentDescription = if (voice.isNetwork) "Network voice" else "Offline voice",
                        tint = if (isSelected) tokens.accent else tokens.textSecondary.copy(alpha = 0.80f),
                        modifier = Modifier.size(14.dp)
                    )
                    if (isSelected) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "Selected voice",
                            tint = tokens.accent,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }

                // Middle poster title block
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = voice.personaTag.uppercase(),
                        color = if (isSelected) tokens.accent.copy(alpha = 0.90f) else tokens.textSecondary.copy(alpha = 0.72f),
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp,
                        maxLines = 1
                    )
                    Text(
                        text = voice.displayName,
                        color = tokens.textPrimary.copy(alpha = 0.98f),
                        fontSize = 15.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                        maxLines = 2,
                        lineHeight = 18.sp,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${voice.qualityLabel} • ${voice.shortCode.ifBlank { "US English" }}",
                        color = tokens.textSecondary.copy(alpha = 0.82f),
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Bottom status strip
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = when {
                            isSpeaking -> "Speaking..."
                            isSelected -> "Tap to replay"
                            else -> "Tap to hear"
                        },
                        color = if (isSpeaking || isSelected) tokens.accent else tokens.textSecondary.copy(alpha = 0.75f),
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1
                    )
                    Icon(
                        imageVector = if (isSpeaking) Icons.Rounded.Stop else Icons.AutoMirrored.Rounded.VolumeUp,
                        contentDescription = if (isSpeaking) "Stop speaking" else "Hear voice",
                        tint = if (isSpeaking || isSelected) tokens.accent else tokens.textSecondary.copy(alpha = 0.70f),
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
    }
}
