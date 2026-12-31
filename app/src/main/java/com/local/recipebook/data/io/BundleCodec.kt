/*
 * FILE MAP
 * - PortableRecipeBundle: v1 bundle kept for compat/legacy up-casting
 * - BundleCodec: encodes with EgressPolicy + content-aware SHA-256 checksum
 */
package com.local.recipebook.data.io

import com.local.recipebook.core.branding.BrandSkin
import com.local.recipebook.core.source.EgressPolicy
import com.local.recipebook.data.schema.Recipe
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.security.MessageDigest

@Serializable
data class PortableRecipeBundle(
    val formatVersion: String = "1.0",
    val senderBrand: BrandSkin,
    val recipe: Recipe,
    val sha256Checksum: String
)

object BundleCodec {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun encodeRecipe(
        recipe: Recipe,
        senderBrand: BrandSkin,
        includePublicNotes: Boolean = true,
        policy: EgressPolicy = EgressPolicy(includeNotes = includePublicNotes)
    ): String {
        val clean = ShareSanitizer.sanitizeForEgress(recipe, policy)
        val bundle = PortableRecipeBundle(
            senderBrand = senderBrand,
            recipe = clean,
            sha256Checksum = checksumFor(clean)
        )
        return json.encodeToString(bundle)
    }

    fun decodeBundle(rawJson: String): Result<PortableRecipeBundle> = runCatching {
        val bundle = json.decodeFromString<PortableRecipeBundle>(rawJson)
        val expected = checksumFor(bundle.recipe)
        require(bundle.sha256Checksum == expected) { "Checksum mismatch: file may be corrupted." }
        bundle
    }

    private fun checksumFor(r: Recipe): String {
        val payload = json.encodeToString(r.copy(notes = emptyList()))
        return MessageDigest.getInstance("SHA-256")
            .digest(payload.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
    }
}