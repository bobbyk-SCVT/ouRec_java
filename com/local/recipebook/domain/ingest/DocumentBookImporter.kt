/*
 * ARCH CONTRACT — DocumentBookImporter
 * Role: Extracts plain text from .txt/.docx files without external dependencies and splits multi-recipe blocks.
 * Owns: Zip/XML text extraction for .docx and separator-based recipe block splitting.
 * Does NOT own: Recipe parsing (RecipeTextParser) or UI staging dialogs.
 * Depends on: android.content.Context, android.net.Uri, java.util.zip.ZipInputStream
 * Invariant: Local-first, zero-network document extraction; never mutate source URIs.
 */
package com.local.recipebook.domain.ingest

import android.content.Context
import android.net.Uri
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.zip.ZipInputStream

object DocumentBookImporter {

    /**
     * Reads plain text from a .txt or .docx file without external libraries.
     */
    fun extractTextFromDocument(context: Context, uri: Uri): Result<String> {
        return runCatching {
            val mime = context.contentResolver.getType(uri)?.lowercase().orEmpty()
            val name = uri.lastPathSegment?.lowercase().orEmpty()

            val text = when {
                mime.contains("wordprocessingml") || name.endsWith(".docx") -> {
                    extractDocxText(context, uri)
                }
                else -> {
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        BufferedReader(InputStreamReader(stream)).readText()
                    } ?: error("Could not open document.")
                }
            }

            if (text.isBlank()) error("No readable text found in document.")
            text.trim()
        }
    }

    /**
     * Splits a multi-recipe document into individual recipe blocks using common
     * separators (form feeds, horizontal rules, or blank-line + Title patterns).
     */
    fun splitIntoRecipeBlocks(rawText: String): List<String> {
        val normalized = rawText.replace("\r\n", "\n").trim()
        if (normalized.isEmpty()) return emptyList()

        // Prefer explicit dividers if the document uses them
        val explicitParts = normalized
            .split(Regex("(\\n\\s*---\\s*\\n|\\n\\s*===\\s*\\n|\\f)"))
            .map { it.trim() }
            .filter { it.length > 30 }

        if (explicitParts.size > 1) return explicitParts

        // Fallback: keep as a single block for review/editing
        return listOf(normalized)
    }

    private fun extractDocxText(context: Context, uri: Uri): String {
        val input = context.contentResolver.openInputStream(uri)
            ?: error("Could not open .docx file.")
        var xml = ""
        ZipInputStream(input).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                if (entry.name == "word/document.xml") {
                    xml = BufferedReader(InputStreamReader(zip)).readText()
                    break
                }
                entry = zip.nextEntry
            }
        }
        if (xml.isBlank()) error("Invalid .docx file (missing document.xml).")

        return xml
            .replace(Regex("</w:p>"), "\n")
            .replace(Regex("<w:tab/>"), "\t")
            .replace(Regex("<[^>]+>"), "")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&apos;", "'")
            .replace(Regex("\n{3,}"), "\n\n")
            .trim()
    }
}
