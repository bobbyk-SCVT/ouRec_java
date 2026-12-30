/*
 * FILE MAP
 * - LegacyPathTag: telemetry keys for sunset tracking (remove once hits == 0)
 * - LegacyBrandMigrator: heR/herecipe -> ouR/ourecipe quarantine
 * - LegacyBundleUpcaster: v1 PortableRecipeBundle / raw arrays -> RecipeTransferBundle
 * - LegacyDedupeAdapter: title+collection fallback (demoted behind baseID lineage)
 */
package com.local.recipebook.compat.legacy

import com.local.recipebook.core.branding.BrandSkin
import com.local.recipebook.data.schema.Recipe
import com.local.recipebook.domain.export.RecipeTransferBundle
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.decodeFromJsonElement

enum class LegacyPathTag {
    BRAND_HER_TO_OUR,
    BUNDLE_V1_UPCAST,
    TEXT_ARRAY_UPCAST,
    TITLE_COLLECTION_DEDUPE,
    UNSTAMPED_QR_IMPORT
}

interface LegacyTelemetrySink {
    fun recordLegacyHit(tag: LegacyPathTag, detail: String? = null)
}

object LegacyBrandMigrator {
    fun migrateIfNeeded(loaded: BrandSkin, telemetry: LegacyTelemetrySink? = null): Pair<BrandSkin, Boolean> {
        val isLegacyBrand = loaded.accentPrefix == "heR" && loaded.primarySuffix == "ecipes"
        val isLegacyExt = loaded.fileExtension == ".heRecipe" ||
                loaded.bookExtension == ".heBook" ||
                loaded.uriScheme == "herecipe"

        if (!isLegacyBrand && !isLegacyExt) return loaded to false

        telemetry?.recordLegacyHit(LegacyPathTag.BRAND_HER_TO_OUR, loaded.uriScheme)
        val migrated = loaded.copy(
            accentPrefix = if (isLegacyBrand) "ouR" else loaded.accentPrefix,
            fileExtension = if (loaded.fileExtension == ".heRecipe") ".ouRecipe" else loaded.fileExtension,
            bookExtension = if (loaded.bookExtension == ".heBook") ".ouRBook" else loaded.bookExtension,
            uriScheme = if (loaded.uriScheme == "herecipe") "ourecipe" else loaded.uriScheme
        )
        return migrated to true
    }
}

object LegacyBundleUpcaster {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun tryUpcastRawJson(raw: String, telemetry: LegacyTelemetrySink? = null): RecipeTransferBundle? {
        val trimmed = raw.trim()
        return when {
            trimmed.startsWith("[") -> {
                telemetry?.recordLegacyHit(LegacyPathTag.TEXT_ARRAY_UPCAST)
                val list = runCatching { json.decodeFromString<List<Recipe>>(trimmed) }.getOrNull() ?: return null
                RecipeTransferBundle(bundleTitle = "Legacy Recipe Array", recipes = list)
            }
            trimmed.contains("\"sha256Checksum\"") && trimmed.contains("\"recipe\"") -> {
                telemetry?.recordLegacyHit(LegacyPathTag.BUNDLE_V1_UPCAST)
                val recipe = runCatching {
                    val obj = json.parseToJsonElement(trimmed) as? JsonObject ?: return@runCatching null
                    val recipeElem = obj["recipe"] ?: return@runCatching null
                    json.decodeFromJsonElement<Recipe>(recipeElem)
                }.getOrNull() ?: return null
                RecipeTransferBundle(bundleTitle = "Legacy v1 Bundle", recipes = listOf(recipe))
            }
            else -> null
        }
    }
}

object LegacyDedupeAdapter {
    fun findFallbackMatchIndex(
        existing: List<Recipe>,
        incoming: Recipe,
        telemetry: LegacyTelemetrySink? = null
    ): Int {
        val incCollections = incoming.effectiveCategories.map { it.lowercase() }.toSet()
        val idx = existing.indexOfFirst { rec ->
            rec.title.trim().equals(incoming.title.trim(), ignoreCase = true) &&
                    rec.effectiveCategories.any { it.lowercase() in incCollections }
        }
        if (idx >= 0) telemetry?.recordLegacyHit(LegacyPathTag.TITLE_COLLECTION_DEDUPE, incoming.title)
        return idx
    }
}