package com.local.recipebook.domain.export

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import androidx.core.content.FileProvider
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import com.local.recipebook.data.schema.Recipe
import com.local.recipebook.domain.ingest.RecipeTextParser
import com.local.recipebook.domain.math.UnitConverter
import java.io.File
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.suspendCancellableCoroutine

object RecipeQrCodec {
    private const val MAX_QR_CHARS = 2200
    private val scanner by lazy { BarcodeScanning.getClient() }

    /**
     * Formats a Recipe as pure, human-readable prose/lists with NO leading `Word:` URI-like tokens.
     * That prevents Android/iOS camera scanners from mistaking the text for a custom app scheme
     * ("you don't have the app") and ensures every phone shows clean, readable text right away.
     */
    fun encodeRecipeToQrPayload(recipe: Recipe): Result<String> = runCatching {
        val fullCard = buildUniversalRecipeCard(recipe, compact = false)
        if (fullCard.length <= MAX_QR_CHARS) {
            return@runCatching fullCard
        }

        val compactCard = buildUniversalRecipeCard(recipe, compact = true)
        require(compactCard.length <= MAX_QR_CHARS) {
            "This recipe is too long for a single QR code (${compactCard.length} chars)."
        }
        compactCard
    }

    fun buildUniversalRecipeCard(recipe: Recipe, compact: Boolean = false): String = buildString {
        // Strip colons from the title line so Android's Intent URI parser never treats it as a scheme
        val safeTitle = recipe.title.trim().replace(":", " -").uppercase()
        appendLine(safeTitle)
        if (!compact && recipe.subtitle.isNotBlank()) {
            appendLine(recipe.subtitle.trim())
        }
        appendLine("${recipe.baseServings} servings • ${recipe.prepMinutes} min prep • ${recipe.cookMinutes} min cook")

        appendLine()
        appendLine("Ingredients")
        recipe.ingredients.forEach { ing ->
            val q = if (ing.qty > 0.0) "${UnitConverter.formatKitchenQty(ing.qty, ing.unit)} " else ""
            val u = if (ing.unit.isNotBlank()) "${ing.unit} " else ""
            val note = if (!compact && ing.prepNote.isNotBlank()) " (${ing.prepNote})" else ""
            appendLine("- $q$u${ing.name}$note".trimEnd())
        }

        appendLine()
        appendLine("Instructions")
        recipe.steps.forEach { step ->
            val cleanInstr = step.instruction.replace(Regex("\\s+"), " ").trim()
            val stepPrefix = if (!compact && step.title.isNotBlank() &&
                !step.title.equals("Step ${step.stepNumber}", ignoreCase = true)
            ) {
                "${step.title.replace(":", "")} - "
            } else {
                ""
            }
            appendLine("${step.stepNumber}. $stepPrefix$cleanInstr")
            if (!compact) appendLine()
        }
    }.trim()

    fun decodeRecipeFromQrPayload(rawText: String): Result<Recipe> = runCatching {
        val trimmed = rawText.trim()
        require(trimmed.length >= 15) {
            "QR code did not contain a valid recipe."
        }
        val parsed = RecipeTextParser.parseRawText(trimmed, defaultBook = "QR Imports")
        require(parsed.ingredients.isNotEmpty() || parsed.steps.isNotEmpty()) {
            "Could not recognize recipe ingredients or steps in that QR code."
        }
        parsed.copy(
            id = "rec_${System.currentTimeMillis()}",
            tags = (parsed.tags + "qr").distinct()
        )
    }

    fun generateQrBitmap(content: String, sizePx: Int = 760): Result<Bitmap> = runCatching {
        require(content.isNotBlank()) { "QR content is empty." }
        val hints = mapOf(
            EncodeHintType.CHARACTER_SET to "UTF-8",
            EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.L,
            EncodeHintType.MARGIN to 2
        )
        val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
        val width = matrix.width
        val height = matrix.height
        val pixels = IntArray(width * height)
        for (y in 0 until height) {
            val offset = y * width
            for (x in 0 until width) {
                pixels[offset + x] = if (matrix[x, y]) Color.BLACK else Color.WHITE
            }
        }
        Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply {
            setPixels(pixels, 0, width, 0, 0, width, height)
        }
    }

    fun createQrPngUri(context: Context, bitmap: Bitmap, fileSlug: String): Result<Pair<Uri, String>> = runCatching {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeName = fileSlug.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifBlank { "recipe_qr" }
        val fileName = "${safeName}-qr.png"
        val file = File(dir, fileName)
        file.outputStream().use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        uri to fileName
    }

    suspend fun scanRecipeFromImageUri(context: Context, uri: Uri): Result<Recipe> = runCatching {
        val image = InputImage.fromFilePath(context, uri)
        val barcodes = suspendCancellableCoroutine<List<Barcode>> { cont ->
            scanner.process(image)
                .addOnSuccessListener { if (cont.isActive) cont.resume(it) }
                .addOnFailureListener { if (cont.isActive) cont.resumeWithException(it) }
        }
        val rawValue = barcodes.firstNotNullOfOrNull { it.rawValue?.takeIf { v -> v.isNotBlank() } }
            ?: error("No QR code detected in that photo. Make sure the full QR square is clear and well-lit.")

        decodeRecipeFromQrPayload(rawValue).getOrThrow()
    }
}
