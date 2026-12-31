package com.local.recipebook.ui.shared

import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.local.recipebook.core.branding.BrandSkin
import com.local.recipebook.core.theme.LocalThemeTokens
import java.io.File

@Composable
fun BrandHeader(
    brand: BrandSkin,
    @Suppress("UNUSED_PARAMETER") activeLayerCount: Int,
    @Suppress("UNUSED_PARAMETER") showDevicesButton: Boolean = true,
    @Suppress("UNUSED_PARAMETER") hasActiveTimers: Boolean = false,
    @Suppress("UNUSED_PARAMETER") showUtilityDrawerButton: Boolean = true,
    @Suppress("UNUSED_PARAMETER") showMealPlannerButton: Boolean = true,
    @Suppress("UNUSED_PARAMETER") onOpenDevices: () -> Unit = {},
    @Suppress("UNUSED_PARAMETER") onOpenUtilityDrawer: () -> Unit = {},
    @Suppress("UNUSED_PARAMETER") onOpenMealPlanner: () -> Unit = {},
    @Suppress("UNUSED_PARAMETER") onOpenLayers: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    navigationPrefix: (@Composable () -> Unit)? = null,
    trailingContent: (@Composable () -> Unit)? = null
) {
    val tokens = LocalThemeTokens.current

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            navigationPrefix?.invoke()
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onOpenSettings() }
                    .padding(end = 6.dp, top = 2.dp, bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                BrandLogoMark(
                    iconStyle = brand.iconStyle,
                    customLogoPath = brand.customLogoPath,
                    accentColor = tokens.accent,
                    surfaceColor = tokens.surfaceElevated,
                    borderColor = tokens.border
                )
                Text(
                    text = buildAnnotatedString {
                        withStyle(SpanStyle(color = tokens.accent, fontWeight = FontWeight.ExtraBold)) {
                            append(brand.accentPrefix)
                        }
                        withStyle(SpanStyle(color = tokens.textPrimary, fontWeight = FontWeight.Bold)) {
                            append(brand.primarySuffix)
                        }
                    },
                    fontSize = 23.sp
                )
            }
        }

        if (trailingContent != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                trailingContent()
            }
        }
    }
}

@Composable
fun BrandLogoMark(
    iconStyle: String,
    customLogoPath: String? = null,
    accentColor: Color,
    surfaceColor: Color,
    borderColor: Color,
    modifier: Modifier = Modifier
) {
    val customBitmap = remember(customLogoPath) {
        if (!customLogoPath.isNullOrBlank()) {
            val file = File(customLogoPath)
            if (file.exists()) {
                runCatching { BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap() }.getOrNull()
            } else {
                null
            }
        } else {
            null
        }
    }

    Surface(
        modifier = modifier.size(34.dp),
        shape = RoundedCornerShape(10.dp),
        color = surfaceColor,
        border = BorderStroke(1.dp, borderColor)
    ) {
        if (customBitmap != null) {
            Image(
                bitmap = customBitmap,
                contentDescription = "Brand Logo",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Canvas(modifier = Modifier.fillMaxSize().padding(6.dp)) {
                val w = size.width
                val h = size.height
                when (iconStyle) {
                    "flame_pot" -> {
                        drawRoundRect(
                            color = accentColor,
                            topLeft = Offset(w * 0.16f, h * 0.44f),
                            size = Size(w * 0.68f, h * 0.40f),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.12f, w * 0.12f)
                        )
                        drawLine(
                            color = accentColor,
                            start = Offset(w * 0.06f, h * 0.52f),
                            end = Offset(w * 0.94f, h * 0.52f),
                            strokeWidth = w * 0.10f,
                            cap = StrokeCap.Round
                        )
                        drawCircle(
                            color = accentColor,
                            radius = w * 0.13f,
                            center = Offset(w * 0.50f, h * 0.24f)
                        )
                    }
                    "chef_whisk" -> {
                        drawOval(
                            color = accentColor,
                            topLeft = Offset(w * 0.26f, h * 0.10f),
                            size = Size(w * 0.48f, h * 0.56f),
                            style = Stroke(width = w * 0.10f)
                        )
                        drawLine(
                            color = accentColor,
                            start = Offset(w * 0.50f, h * 0.12f),
                            end = Offset(w * 0.50f, h * 0.90f),
                            strokeWidth = w * 0.11f,
                            cap = StrokeCap.Round
                        )
                    }
                    else -> {
                        val ribbon = Path().apply {
                            moveTo(w * 0.22f, h * 0.08f)
                            lineTo(w * 0.78f, h * 0.08f)
                            lineTo(w * 0.78f, h * 0.92f)
                            lineTo(w * 0.50f, h * 0.74f)
                            lineTo(w * 0.22f, h * 0.92f)
                            close()
                        }
                        drawPath(path = ribbon, color = accentColor)
                        drawCircle(
                            color = surfaceColor,
                            radius = w * 0.13f,
                            center = Offset(w * 0.50f, h * 0.34f)
                        )
                        drawLine(
                            color = surfaceColor,
                            start = Offset(w * 0.50f, h * 0.44f),
                            end = Offset(w * 0.50f, h * 0.62f),
                            strokeWidth = w * 0.09f,
                            cap = StrokeCap.Round
                        )
                    }
                }
            }
        }
    }
}