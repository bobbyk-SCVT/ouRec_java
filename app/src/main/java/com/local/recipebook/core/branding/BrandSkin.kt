/*
 * FILE MAP
 * - OverlayChromeConfig: serializable preset + fine-tune values driving all overlays, cards, streams & buttons
 * - BrandSkin: single-source-of-truth branding, theme hex overrides, and overlay chrome config
 */
package com.local.recipebook.core.branding

import kotlinx.serialization.Serializable

@Serializable
data class OverlayChromeConfig(
    val preset: String = "wispy",
    val veilAlpha: Float = 0.58f,
    val hairlineBorderAlpha: Float = 0.18f,
    val itemFillAlpha: Float = 0.42f,
    val watermarkAlpha: Float = 0.045f,
    val cornerRadiusDp: Float = 18f
) {
    companion object {
        val WISPY = OverlayChromeConfig(
            preset = "wispy",
            veilAlpha = 0.58f,
            hairlineBorderAlpha = 0.18f,
            itemFillAlpha = 0.42f,
            watermarkAlpha = 0.045f,
            cornerRadiusDp = 18f
        )
        val EDITORIAL = OverlayChromeConfig(
            preset = "editorial",
            veilAlpha = 0.72f,
            hairlineBorderAlpha = 0.28f,
            itemFillAlpha = 0.62f,
            watermarkAlpha = 0.07f,
            cornerRadiusDp = 12f
        )
        val CRISP = OverlayChromeConfig(
            preset = "crisp",
            veilAlpha = 0.84f,
            hairlineBorderAlpha = 0.48f,
            itemFillAlpha = 0.88f,
            watermarkAlpha = 0.03f,
            cornerRadiusDp = 6f
        )

        fun forPreset(preset: String): OverlayChromeConfig = when (preset.lowercase()) {
            "editorial" -> EDITORIAL
            "crisp" -> CRISP
            else -> WISPY
        }
    }
}

@Serializable
data class BrandSkin(
    val accentPrefix: String = "ouR",
    val primarySuffix: String = "ecipes",
    val iconStyle: String = "spoon_bookmark",
    val fileExtension: String = ".ouRecipe",
    val bookExtension: String = ".ouRBook",
    val uriScheme: String = "ourecipe",
    val customAccentHex: String? = null,
    val customLogoPath: String? = null,
    val customBackgroundHex: String? = null,
    val customSurfaceHex: String? = null,
    val overlayChrome: OverlayChromeConfig = OverlayChromeConfig.WISPY
) {
    val fullDisplayName: String
        get() = "$accentPrefix$primarySuffix"
}