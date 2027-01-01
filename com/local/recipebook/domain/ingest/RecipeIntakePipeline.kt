/*
 * ARCH CONTRACT — RecipeIntakePipeline
 * Role: BOM-safe content sniffing helper classifying raw bytes/text into ZIP, JSON, XML, or plain text.
 * Owns: IntakeKind classification and UTF-8 BOM stripping.
 * Does NOT own: Actual deserialization, triage UI, or file persistence.
 * Depends on: None (pure Kotlin).
 * Invariant: Single intake classification entry point for file/text payloads; zero Android UI dependencies.
 */
/*
 * FILE MAP
 * - IntakeKind: classified payload types for unified library intake
 * - RecipeIntakePipeline: BOM-safe signature/JSON/XML/text sniffing helper
 */
package com.local.recipebook.domain.ingest

enum class IntakeKind {
    ZIP_ARCHIVE,
    JSON_PAYLOAD,
    XML_PAYLOAD,
    PLAIN_TEXT_FALLBACK,
    EMPTY
}

object RecipeIntakePipeline {
    private val ZIP_MAGIC = byteArrayOf(0x50, 0x4B, 0x03, 0x04)

    fun sniffBytes(bytes: ByteArray): IntakeKind {
        if (bytes.isEmpty()) return IntakeKind.EMPTY
        if (bytes.size >= 4 &&
            bytes[0] == ZIP_MAGIC[0] &&
            bytes[1] == ZIP_MAGIC[1] &&
            bytes[2] == ZIP_MAGIC[2] &&
            bytes[3] == ZIP_MAGIC[3]
        ) {
            return IntakeKind.ZIP_ARCHIVE
        }
        return sniffText(bytes.toString(Charsets.UTF_8))
    }

    fun sniffText(raw: String): IntakeKind {
        val clean = stripBom(raw).trim()
        if (clean.isEmpty()) return IntakeKind.EMPTY
        return when {
            (clean.startsWith("{") && clean.endsWith("}")) ||
                    (clean.startsWith("[") && clean.endsWith("]")) -> IntakeKind.JSON_PAYLOAD
            clean.startsWith("<?xml") || clean.startsWith("<recipeBook") -> IntakeKind.XML_PAYLOAD
            else -> IntakeKind.PLAIN_TEXT_FALLBACK
        }
    }

    fun stripBom(raw: String): String =
        if (raw.startsWith("\uFEFF")) raw.substring(1) else raw
}
