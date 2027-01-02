/*
 * ARCH CONTRACT — OriginEmblem
 * Role: Lightweight stock sigil catalog and stacked origin emblem renderer (user sigil layered over household sigil).
 * Owns: Stock OriginSigil catalog (24 single-layer icons across mixed themes) and OriginEmblemBadge composable.
 * Does NOT own: Persistence of chosen sigils (PrefsInstallIdentityStore / GuestLocation) or poster card layout.
 * Depends on: androidx.compose.material.icons.Icons, core.theme.LocalThemeTokens
 * Invariant: Keep minimal, monochrome/low-opacity, and wispy so it never overwhelms card artwork or acts as a heavy badge.
 */
package com.local.recipebook.ui.shared

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.local.recipebook.core.theme.LocalThemeTokens

data class OriginSigilOption(
    val id: String,
    val label: String,
    val icon: ImageVector
)

object OriginSigilCatalog {
    val all: List<OriginSigilOption> = listOf(
        OriginSigilOption("home", "Home", Icons.Rounded.Home),
        OriginSigilOption("cottage", "Cabin", Icons.Rounded.Cottage),
        OriginSigilOption("hearth", "Flame", Icons.Rounded.LocalFireDepartment),
        OriginSigilOption("leaf", "Leaf", Icons.Rounded.Eco),
        OriginSigilOption("spa", "Lotus", Icons.Rounded.Spa),
        OriginSigilOption("forest", "Pine", Icons.Rounded.Park),
        OriginSigilOption("sun", "Sun", Icons.Rounded.WbSunny),
        OriginSigilOption("moon", "Moon", Icons.Rounded.NightsStay),
        OriginSigilOption("star", "Star", Icons.Rounded.Star),
        OriginSigilOption("spark", "Spark", Icons.Rounded.AutoAwesome),
        OriginSigilOption("bolt", "Bolt", Icons.Rounded.Bolt),
        OriginSigilOption("water", "Wave", Icons.Rounded.WaterDrop),
        OriginSigilOption("mountain", "Peak", Icons.Rounded.Landscape),
        OriginSigilOption("anchor", "Anchor", Icons.Rounded.Anchor),
        OriginSigilOption("compass", "Compass", Icons.Rounded.Explore),
        OriginSigilOption("music", "Note", Icons.Rounded.MusicNote),
        OriginSigilOption("book", "Book", Icons.AutoMirrored.Rounded.MenuBook),
        OriginSigilOption("coffee", "Cup", Icons.Rounded.LocalCafe),
        OriginSigilOption("heart", "Heart", Icons.Rounded.Favorite),
        OriginSigilOption("diamond", "Gem", Icons.Rounded.Diamond),
        OriginSigilOption("shield", "Shield", Icons.Rounded.Shield),
        OriginSigilOption("key", "Key", Icons.Rounded.Key),
        OriginSigilOption("pet", "Paw", Icons.Rounded.Pets),
        OriginSigilOption("flower", "Bloom", Icons.Rounded.LocalFlorist)
    )

    fun resolve(id: String?): ImageVector =
        all.firstOrNull { it.id.equals(id, ignoreCase = true) }?.icon ?: Icons.Rounded.Home
}

/**
 * Renders the user sigil stacked subtly over the household sigil as a quiet maker's mark.
 */
@Composable
fun OriginEmblemBadge(
    houseSigilId: String? = "home",
    userSigilId: String? = null,
    houseTint: Color? = null,
    userTint: Color? = null,
    size: Dp = 18.dp,
    alpha: Float = 0.55f,
    modifier: Modifier = Modifier
) {
    val tokens = LocalThemeTokens.current
    val resolvedHouseTint = (houseTint ?: tokens.textSecondary).copy(alpha = alpha)
    val resolvedUserTint = (userTint ?: tokens.accent).copy(alpha = (alpha + 0.18f).coerceAtMost(0.9f))

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = OriginSigilCatalog.resolve(houseSigilId),
            contentDescription = null,
            tint = resolvedHouseTint,
            modifier = Modifier.size(size)
        )
        if (!userSigilId.isNullOrBlank()) {
            Icon(
                imageVector = OriginSigilCatalog.resolve(userSigilId),
                contentDescription = null,
                tint = resolvedUserTint,
                modifier = Modifier
                    .size(size * 0.58f)
                    .align(Alignment.BottomEnd)
                    .offset(x = 2.dp, y = 2.dp)
            )
        }
    }
}
