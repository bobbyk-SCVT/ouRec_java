package com.local.recipebook.domain.export

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import com.local.recipebook.core.branding.BrandSkin
import com.local.recipebook.data.schema.Recipe
import com.local.recipebook.data.storage.CoverArtConfig
import com.local.recipebook.data.storage.CoverBackdropType
import com.local.recipebook.data.storage.CoverColorRole
import com.local.recipebook.data.storage.CoverEmblemContent
import com.local.recipebook.data.storage.CoverEmblemOpacity
import com.local.recipebook.data.storage.CoverEmblemPlacement
import com.local.recipebook.data.storage.CoverEmblemSize
import com.local.recipebook.data.storage.CoverEyebrowSource
import com.local.recipebook.data.storage.CoverTitleAlignment
import com.local.recipebook.data.storage.LocalRecipeStore
import java.io.File
import java.io.FileOutputStream
import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object CookbookPdfExporter {

    // US Letter (8.5 x 11 inches) in PostScript points (72 dpi)
    private const val PAGE_WIDTH = 612
    private const val PAGE_HEIGHT = 792

    // Extra left margin (54pt = 0.75") for 3-hole punch / binder ring clearance
    private const val MARGIN_LEFT = 54f
    private const val MARGIN_RIGHT = 40f
    private const val MARGIN_TOP = 42f
    private const val MARGIN_BOTTOM = 44f

    private val CONTENT_WIDTH = PAGE_WIDTH - MARGIN_LEFT - MARGIN_RIGHT
    private val qtyFormat = DecimalFormat("#.##")

    fun createCookbookPdfUri(
        context: Context,
        recipes: List<Recipe>,
        bookTitle: String,
        brand: BrandSkin,
        accentColorInt: Int,
        coverImagePath: String? = null,
        coverArtConfig: CoverArtConfig? = null,
        includeNotes: Boolean = false,
        redactPrivateNotes: Boolean = true
    ): Result<Pair<Uri, String>> = runCatching {
        require(recipes.isNotEmpty()) { "No recipes selected to export." }
        val resolvedConfig = coverArtConfig ?: LocalRecipeStore(context).loadCoverArtConfig()
        val resolvedCoverPath = coverImagePath
            ?: LocalRecipeStore(context).loadCollectionCovers()[bookTitle.trim().lowercase()]

        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeSlug = bookTitle
            .lowercase()
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .ifBlank { "cookbook" }
        val fileName = RecipeExporter.buildStandardFileName(brand, bookTitle, "pdf")
        val outFile = File(exportDir, fileName)

        FileOutputStream(outFile).use { out ->
            generatePdfToStream(
                recipes = recipes,
                bookTitle = bookTitle,
                brand = brand,
                accentColorInt = accentColorInt,
                coverImagePath = resolvedCoverPath,
                coverArtConfig = resolvedConfig,
                includeNotes = includeNotes,
                redactPrivateNotes = redactPrivateNotes,
                outputStream = out
            )
        }

        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
        uri to fileName
    }

    fun writeCookbookPdfToUri(
        context: Context,
        uri: Uri,
        recipes: List<Recipe>,
        bookTitle: String,
        brand: BrandSkin,
        accentColorInt: Int,
        coverImagePath: String? = null,
        coverArtConfig: CoverArtConfig? = null,
        includeNotes: Boolean = false,
        redactPrivateNotes: Boolean = true
    ): Result<Unit> = runCatching {
        require(recipes.isNotEmpty()) { "No recipes selected to export." }
        val resolvedConfig = coverArtConfig ?: LocalRecipeStore(context).loadCoverArtConfig()
        val resolvedCoverPath = coverImagePath
            ?: LocalRecipeStore(context).loadCollectionCovers()[bookTitle.trim().lowercase()]

        context.contentResolver.openOutputStream(uri)?.use { out ->
            generatePdfToStream(
                recipes = recipes,
                bookTitle = bookTitle,
                brand = brand,
                accentColorInt = accentColorInt,
                coverImagePath = resolvedCoverPath,
                coverArtConfig = resolvedConfig,
                includeNotes = includeNotes,
                redactPrivateNotes = redactPrivateNotes,
                outputStream = out
            )
        } ?: error("Unable to open destination PDF file.")
    }

    private fun generatePdfToStream(
        recipes: List<Recipe>,
        bookTitle: String,
        brand: BrandSkin,
        accentColorInt: Int,
        coverImagePath: String?,
        coverArtConfig: CoverArtConfig,
        includeNotes: Boolean,
        redactPrivateNotes: Boolean,
        outputStream: java.io.OutputStream
    ) {
        val pdf = PdfDocument()
        val inkDark = Color.parseColor("#1C1917")
        val inkMuted = Color.parseColor("#57534E")
        val paperTint = Color.parseColor("#F5F5F4")
        val ruleGray = Color.parseColor("#D6D3D1")

        val logoBitmap = loadBitmapFromPath(brand.customLogoPath)
        val coverBitmap = loadBitmapFromPath(coverImagePath)
        val dateStamp = SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(Date())

        var pageNumber = 1

        if (recipes.size > 1) {
            val coverInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber++).create()
            val coverPage = pdf.startPage(coverInfo)
            drawCoverPage(
                canvas = coverPage.canvas,
                recipes = recipes,
                bookTitle = bookTitle,
                brand = brand,
                logoBitmap = logoBitmap,
                coverBitmap = coverBitmap,
                coverArtConfig = coverArtConfig,
                accentColor = accentColorInt,
                inkDark = inkDark,
                inkMuted = inkMuted,
                paperTint = paperTint,
                ruleGray = ruleGray,
                dateStamp = dateStamp
            )
            pdf.finishPage(coverPage)
        }

        recipes.forEachIndexed { index, recipe ->
            pageNumber = drawRecipePages(
                pdf = pdf,
                startingPageNumber = pageNumber,
                recipe = recipe,
                recipeIndex = index + 1,
                totalRecipes = recipes.size,
                brand = brand,
                logoBitmap = logoBitmap,
                accentColor = accentColorInt,
                inkDark = inkDark,
                inkMuted = inkMuted,
                paperTint = paperTint,
                ruleGray = ruleGray,
                includeNotes = includeNotes,
                redactPrivateNotes = redactPrivateNotes
            )
        }

        coverBitmap?.recycle()
        logoBitmap?.recycle()
        pdf.writeTo(outputStream)
        pdf.close()
    }

    private fun drawCoverPage(
        canvas: Canvas,
        recipes: List<Recipe>,
        bookTitle: String,
        brand: BrandSkin,
        logoBitmap: Bitmap?,
        coverBitmap: Bitmap?,
        coverArtConfig: CoverArtConfig,
        accentColor: Int,
        inkDark: Int,
        inkMuted: Int,
        paperTint: Int,
        ruleGray: Int,
        dateStamp: String
    ) {
        drawBinderPunchGuides(canvas, ruleGray)

        var y = MARGIN_TOP + 12f

        drawLetterheadMark(
            canvas = canvas,
            x = MARGIN_LEFT,
            y = y,
            size = 34f,
            brand = brand,
            logoBitmap = logoBitmap,
            accentColor = accentColor,
            inkDark = inkDark
        )

        val datePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkMuted
            textSize = 10f
            textAlign = Paint.Align.RIGHT
        }
        canvas.drawText(dateStamp.uppercase(), PAGE_WIDTH - MARGIN_RIGHT, y + 21f, datePaint)

        y += 50f

        // Branded Cover Banner Card (uses custom cover photo if present, otherwise CoverArtConfig)
        val bannerHeight = 148f
        val bannerRect = RectF(MARGIN_LEFT, y, PAGE_WIDTH - MARGIN_RIGHT, y + bannerHeight)
        drawBrandedCoverBanner(
            canvas = canvas,
            rect = bannerRect,
            bookTitle = bookTitle,
            recipeCount = recipes.size,
            brand = brand,
            coverBitmap = coverBitmap,
            config = coverArtConfig,
            accentColor = accentColor,
            inkDark = inkDark,
            inkMuted = inkMuted,
            paperTint = paperTint,
            ruleGray = ruleGray
        )
        y += bannerHeight + 24f

        val tocHeaderPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
            textSize = 11f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText("CONTENTS", MARGIN_LEFT, y, tocHeaderPaint)
        y += 10f

        val rulePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ruleGray
            strokeWidth = 1f
        }
        canvas.drawLine(MARGIN_LEFT, y, PAGE_WIDTH - MARGIN_RIGHT, y, rulePaint)
        y += 14f

        val itemTitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkDark
            textSize = 11.5f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        }
        val itemMetaPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkMuted
            textSize = 10f
            textAlign = Paint.Align.RIGHT
        }

        recipes.forEachIndexed { idx, rec ->
            if (y > PAGE_HEIGHT - MARGIN_BOTTOM - 24f) return@forEachIndexed
            val rowBg = RectF(MARGIN_LEFT, y - 3f, PAGE_WIDTH - MARGIN_RIGHT, y + 17f)
            if (idx % 2 == 0) {
                val tintPaint = Paint().apply { color = paperTint }
                canvas.drawRoundRect(rowBg, 4f, 4f, tintPaint)
            }
            val label = "${idx + 1}.  ${rec.title}"
            canvas.drawText(label, MARGIN_LEFT + 6f, y + 11f, itemTitlePaint)
            val meta = "${rec.bookTitle} • ${rec.prepMinutes + rec.cookMinutes}m"
            canvas.drawText(meta, PAGE_WIDTH - MARGIN_RIGHT - 6f, y + 11f, itemMetaPaint)
            y += 22f
        }
    }

    private fun drawBrandedCoverBanner(
        canvas: Canvas,
        rect: RectF,
        bookTitle: String,
        recipeCount: Int,
        brand: BrandSkin,
        coverBitmap: Bitmap?,
        config: CoverArtConfig,
        accentColor: Int,
        inkDark: Int,
        inkMuted: Int,
        paperTint: Int,
        ruleGray: Int
    ) {
        val radius = 12f
        if (coverBitmap != null) {
            drawCenterCroppedRoundedBitmap(
                canvas = canvas,
                bitmap = coverBitmap,
                destRect = rect,
                radius = radius,
                borderColor = ruleGray
            )
            // Soft bottom scrim for title readability on print
            val scrimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, rect.top + rect.height() * 0.35f, 0f, rect.bottom,
                    Color.TRANSPARENT,
                    Color.argb(195, 0, 0, 0),
                    Shader.TileMode.CLAMP
                )
            }
            val clipPath = Path().apply { addRoundRect(rect, radius, radius, Path.Direction.CW) }
            canvas.save()
            canvas.clipPath(clipPath)
            canvas.drawRect(rect, scrimPaint)
            canvas.restore()

            val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 26f
                typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            }
            val subPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(225, 255, 255, 255)
                textSize = 10.5f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            }
            val textWidth = rect.width() - 36f
            val titleHeight = measureWrappedHeight(bookTitle, textWidth, titlePaint)
            val titleY = rect.bottom - 26f - titleHeight
            drawWrappedText(canvas, bookTitle, rect.left + 18f, titleY, textWidth, titlePaint)
            canvas.drawText(
                "Kitchen Edition • $recipeCount Recipes • Formatted for 3-Ring Binder & Print",
                rect.left + 18f,
                rect.bottom - 14f,
                subPaint
            )
            return
        }

        // Print-safe fallback styled by CoverArtConfig
        val clipPath = Path().apply { addRoundRect(rect, radius, radius, Path.Direction.CW) }
        val isSolidAccent = config.backdropColorRole == CoverColorRole.ACCENT
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        when (config.backdropType) {
            CoverBackdropType.SOLID, CoverBackdropType.EDITORIAL, CoverBackdropType.PATTERN -> {
                bgPaint.color = if (isSolidAccent) accentColor else paperTint
            }
            CoverBackdropType.GRADIENT -> {
                val endColor = if (isSolidAccent) accentColor else withAlpha(accentColor, 40)
                val startColor = if (isSolidAccent) withAlpha(accentColor, 220) else paperTint
                bgPaint.shader = LinearGradient(
                    rect.left, rect.top, rect.right, rect.bottom,
                    startColor, endColor, Shader.TileMode.CLAMP
                )
            }
        }

        canvas.save()
        canvas.clipPath(clipPath)
        canvas.drawRect(rect, bgPaint)

        // Optional subtle dot pattern
        if (config.backdropType == CoverBackdropType.PATTERN) {
            val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (isSolidAccent) Color.argb(45, 255, 255, 255) else withAlpha(accentColor, 38)
            }
            val step = 18f
            var py = rect.top + step * 0.5f
            while (py < rect.bottom) {
                var px = rect.left + step * 0.5f
                while (px < rect.right) {
                    canvas.drawCircle(px, py, 1.4f, dotPaint)
                    px += step
                }
                py += step
            }
        }

        // Optional inset editorial frame
        if (config.backdropType == CoverBackdropType.EDITORIAL) {
            val insetRect = RectF(rect.left + 8f, rect.top + 8f, rect.right - 8f, rect.bottom - 8f)
            val framePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (isSolidAccent) Color.argb(130, 255, 255, 255) else withAlpha(accentColor, 120)
                style = Paint.Style.STROKE
                strokeWidth = 1f
            }
            canvas.drawRoundRect(insetRect, radius - 4f, radius - 4f, framePaint)
        }

        // Layer 2: Emblem / Monogram watermark
        if (config.emblemContent != CoverEmblemContent.NONE) {
            val emblemText = when (config.emblemContent) {
                CoverEmblemContent.BRAND_LOGO -> brand.accentPrefix.take(2).ifBlank { "oR" }
                CoverEmblemContent.MONOGRAM -> bookTitle.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "C"
                CoverEmblemContent.KITCHEN_ICON -> "✦"
                CoverEmblemContent.NONE -> ""
            }
            val alpha = when (config.emblemOpacity) {
                CoverEmblemOpacity.SUBTLE -> 32
                CoverEmblemOpacity.SOFT -> 72
                CoverEmblemOpacity.BOLD -> 175
            }
            val emSize = when (config.emblemSize) {
                CoverEmblemSize.SMALL -> 36f
                CoverEmblemSize.MEDIUM -> 58f
                CoverEmblemSize.LARGE -> 82f
            }
            val emblemPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (isSolidAccent) Color.argb(alpha, 255, 255, 255) else withAlpha(accentColor, alpha)
                textSize = emSize
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val emWidth = emblemPaint.measureText(emblemText)
            val (ex, ey) = when (config.emblemPlacement) {
                CoverEmblemPlacement.TOP_LEFT -> (rect.left + 20f) to (rect.top + emSize * 0.9f + 8f)
                CoverEmblemPlacement.TOP_RIGHT -> (rect.right - emWidth - 20f) to (rect.top + emSize * 0.9f + 8f)
                CoverEmblemPlacement.CENTER -> (rect.centerX() - emWidth * 0.5f) to (rect.centerY() + emSize * 0.3f)
                CoverEmblemPlacement.BEHIND_TITLE -> (rect.right - emWidth - 18f) to (rect.bottom - 18f)
            }
            canvas.drawText(emblemText, ex, ey, emblemPaint)
        }
        canvas.restore()

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isSolidAccent) accentColor else withAlpha(accentColor, 110)
            style = Paint.Style.STROKE
            strokeWidth = 1.2f
        }
        canvas.drawRoundRect(rect, radius, radius, borderPaint)

        // Layer 3: Typography
        val textColor = if (isSolidAccent) Color.WHITE else inkDark
        val eyebrowColor = if (isSolidAccent) Color.argb(215, 255, 255, 255) else accentColor
        val metaColor = if (isSolidAccent) Color.argb(220, 255, 255, 255) else inkMuted

        val eyebrow = when (config.eyebrowSource) {
            CoverEyebrowSource.CATEGORY -> "COOKBOOK EDITION"
            CoverEyebrowSource.BRAND -> brand.fullDisplayName.uppercase()
            CoverEyebrowSource.NONE -> ""
        }

        val textAlign = when (config.titleAlignment) {
            CoverTitleAlignment.CENTER -> Layout.Alignment.ALIGN_CENTER
            else -> Layout.Alignment.ALIGN_NORMAL
        }
        val paintAlign = when (config.titleAlignment) {
            CoverTitleAlignment.CENTER -> Paint.Align.CENTER
            else -> Paint.Align.LEFT
        }
        val anchorX = when (config.titleAlignment) {
            CoverTitleAlignment.CENTER -> rect.centerX()
            else -> rect.left + 20f
        }

        val eyebrowPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = eyebrowColor
            textSize = 9.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            this.textAlign = paintAlign
        }
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textColor
            textSize = 27f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        }
        val subPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = metaColor
            textSize = 10.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            this.textAlign = paintAlign
        }

        val maxTextW = rect.width() - 40f
        val titleH = measureWrappedHeight(bookTitle, maxTextW, titlePaint)
        val totalBlockH = (if (eyebrow.isNotBlank()) 14f else 0f) + titleH + 18f
        var ty = when (config.titleAlignment) {
            CoverTitleAlignment.BOTTOM_LEFT -> rect.bottom - totalBlockH - 16f
            else -> rect.centerY() - totalBlockH * 0.5f
        }

        if (eyebrow.isNotBlank()) {
            canvas.drawText(eyebrow, anchorX, ty + 9f, eyebrowPaint)
            ty += 15f
        }
        val layout = StaticLayout.Builder.obtain(bookTitle, 0, bookTitle.length, titlePaint, maxTextW.toInt().coerceAtLeast(1))
            .setAlignment(textAlign)
            .setLineSpacing(1.5f, 1.05f)
            .setIncludePad(false)
            .build()
        canvas.save()
        canvas.translate(rect.left + 20f, ty)
        layout.draw(canvas)
        canvas.restore()
        ty += layout.height + 16f

        canvas.drawText(
            "Kitchen Edition • $recipeCount Recipes • Formatted for 3-Ring Binder & Print",
            anchorX,
            ty,
            subPaint
        )
    }

    private fun withAlpha(color: Int, alpha: Int): Int {
        return Color.argb(alpha.coerceIn(0, 255), Color.red(color), Color.green(color), Color.blue(color))
    }

    private fun drawRecipePages(
        pdf: PdfDocument,
        startingPageNumber: Int,
        recipe: Recipe,
        recipeIndex: Int,
        totalRecipes: Int,
        brand: BrandSkin,
        logoBitmap: Bitmap?,
        accentColor: Int,
        inkDark: Int,
        inkMuted: Int,
        paperTint: Int,
        ruleGray: Int,
        includeNotes: Boolean,
        redactPrivateNotes: Boolean
    ): Int {
        var pageNum = startingPageNumber
        var pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create()
        var page = pdf.startPage(pageInfo)
        var canvas = page.canvas

        drawBinderPunchGuides(canvas, ruleGray)
        drawPageRunningHeader(
            canvas = canvas,
            brand = brand,
            logoBitmap = logoBitmap,
            collectionTitle = recipe.bookTitle,
            pageNumber = pageNum,
            accentColor = accentColor,
            inkDark = inkDark,
            inkMuted = inkMuted,
            ruleGray = ruleGray
        )

        var y = MARGIN_TOP + 34f

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkDark
            textSize = 23f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        }
        y += drawWrappedText(canvas, recipe.title, MARGIN_LEFT, y, CONTENT_WIDTH, titlePaint) + 4f

        if (recipe.subtitle.isNotBlank()) {
            val subPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = inkMuted
                textSize = 11f
                typeface = Typeface.create(Typeface.SERIF, Typeface.ITALIC)
            }
            y += drawWrappedText(canvas, recipe.subtitle, MARGIN_LEFT, y, CONTENT_WIDTH, subPaint) + 8f
        } else {
            y += 4f
        }

        val metaParts = mutableListOf(
            "PREP: ${recipe.prepMinutes} MIN",
            "COOK: ${recipe.cookMinutes} MIN",
            "YIELD: ${recipe.baseServings} SERVINGS",
            recipe.difficulty.uppercase()
        )
        recipe.nutrition?.let { n ->
            if (n.caloriesPerServing > 0 || n.proteinGrams > 0) {
                metaParts.add("${n.caloriesPerServing} KCAL • ${n.proteinGrams}G PROTEIN")
            }
        }

        val metaBoxHeight = 24f
        val metaBoxRect = RectF(MARGIN_LEFT, y, PAGE_WIDTH - MARGIN_RIGHT, y + metaBoxHeight)
        val boxFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = paperTint }
        val boxStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ruleGray
            style = Paint.Style.STROKE
            strokeWidth = 1f
        }
        canvas.drawRoundRect(metaBoxRect, 6f, 6f, boxFill)
        canvas.drawRoundRect(metaBoxRect, 6f, 6f, boxStroke)

        val metaPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkDark
            textSize = 8.8f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText(metaParts.joinToString("   |   "), MARGIN_LEFT + 10f, y + 15.5f, metaPaint)
        y += metaBoxHeight + 14f

        val colGap = 16f
        val leftColWidth = CONTENT_WIDTH * 0.35f
        val rightColX = MARGIN_LEFT + leftColWidth + colGap
        val rightColWidth = CONTENT_WIDTH - leftColWidth - colGap

        val sectionHeaderPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
            textSize = 10.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val ingPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkDark
            textSize = 10f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val stepTitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkDark
            textSize = 10.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val stepBodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkDark
            textSize = 10.5f
            typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
        }
        val timerBadgePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
            textSize = 9f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }

        // Draw Left Column (Optional Dish Photo + Ingredients + Equipment)
        var leftY = y
        val dishPhoto = loadBitmapFromPath(recipe.imagePath)
        if (dishPhoto != null) {
            val photoHeight = 114f
            val destRect = RectF(MARGIN_LEFT, leftY, MARGIN_LEFT + leftColWidth, leftY + photoHeight)
            drawCenterCroppedRoundedBitmap(
                canvas = canvas,
                bitmap = dishPhoto,
                destRect = destRect,
                radius = 8f,
                borderColor = ruleGray
            )
            dishPhoto.recycle()
            leftY += photoHeight + 12f
        }

        canvas.drawText("INGREDIENTS", MARGIN_LEFT, leftY + 10f, sectionHeaderPaint)
        leftY += 18f

        val rulePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ruleGray
            strokeWidth = 0.8f
        }
        canvas.drawLine(MARGIN_LEFT, leftY, MARGIN_LEFT + leftColWidth, leftY, rulePaint)
        leftY += 8f

        recipe.ingredients.forEach { ing ->
            val qtyStr = if (ing.qty > 0.0) "${qtyFormat.format(ing.qty)} " else ""
            val unitStr = if (ing.unit.isNotBlank()) "${ing.unit} " else ""
            val note = ing.prepNote.orEmpty()
            val noteStr = if (note.isNotBlank()) ", $note" else ""
            val line = "▪ $qtyStr$unitStr${ing.name}$noteStr"
            leftY += drawWrappedText(canvas, line, MARGIN_LEFT, leftY, leftColWidth, ingPaint) + 5f
        }

        if (recipe.equipment.isNotEmpty()) {
            leftY += 10f
            canvas.drawText("EQUIPMENT", MARGIN_LEFT, leftY + 10f, sectionHeaderPaint)
            leftY += 18f
            canvas.drawLine(MARGIN_LEFT, leftY, MARGIN_LEFT + leftColWidth, leftY, rulePaint)
            leftY += 8f
            recipe.equipment.forEach { eq ->
                val spec = eq.specNote.orEmpty()
                val eqLine = if (spec.isNotBlank()) "• ${eq.name} ($spec)" else "• ${eq.name}"
                leftY += drawWrappedText(canvas, eqLine, MARGIN_LEFT, leftY, leftColWidth, ingPaint) + 4f
            }
        }

        val dividerX = MARGIN_LEFT + leftColWidth + (colGap / 2f)
        canvas.drawLine(dividerX, y, dividerX, PAGE_HEIGHT - MARGIN_BOTTOM - 64f, rulePaint)

        // Draw Right Column (Numbered Steps with Multi-Page Spillover)
        var rightY = y
        canvas.drawText("INSTRUCTIONS", rightColX, rightY + 10f, sectionHeaderPaint)
        rightY += 18f
        canvas.drawLine(rightColX, rightY, PAGE_WIDTH - MARGIN_RIGHT, rightY, rulePaint)
        rightY += 10f

        var activeRightX = rightColX
        var activeRightWidth = rightColWidth

        recipe.steps.forEach { step ->
            val heading = if (step.title.isNotBlank() && !step.title.equals("Step ${step.stepNumber}", ignoreCase = true)) {
                "${step.stepNumber}. ${step.title}"
            } else {
                "Step ${step.stepNumber}"
            }

            val estHeadingH = measureWrappedHeight(heading, activeRightWidth, stepTitlePaint)
            val estBodyH = measureWrappedHeight(step.instruction, activeRightWidth, stepBodyPaint)
            val estTimerH = if (step.timer != null) 14f else 0f

            if (rightY + estHeadingH + estBodyH + estTimerH > PAGE_HEIGHT - MARGIN_BOTTOM - 58f) {
                drawPageFooter(canvas, brand, recipeIndex, totalRecipes, inkMuted, ruleGray)
                pdf.finishPage(page)

                pageNum++
                pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create()
                page = pdf.startPage(pageInfo)
                canvas = page.canvas

                drawBinderPunchGuides(canvas, ruleGray)
                drawPageRunningHeader(
                    canvas = canvas,
                    brand = brand,
                    logoBitmap = logoBitmap,
                    collectionTitle = "${recipe.title} (Continued)",
                    pageNumber = pageNum,
                    accentColor = accentColor,
                    inkDark = inkDark,
                    inkMuted = inkMuted,
                    ruleGray = ruleGray
                )

                rightY = MARGIN_TOP + 34f
                activeRightX = MARGIN_LEFT
                activeRightWidth = CONTENT_WIDTH
            }

            rightY += drawWrappedText(canvas, heading, activeRightX, rightY, activeRightWidth, stepTitlePaint) + 2f
            rightY += drawWrappedText(canvas, step.instruction, activeRightX, rightY, activeRightWidth, stepBodyPaint) + 3f

            step.timer?.let { timer ->
                val mins = timer.durationSeconds / 60
                val secs = timer.durationSeconds % 60
                val timeLabel = if (secs == 0) "${mins}m" else "${mins}m ${secs}s"
                canvas.drawText("⏱ Timer: ${timer.label} ($timeLabel)", activeRightX, rightY + 9f, timerBadgePaint)
                rightY += 14f
            }

            rightY += 7f
        }

        val notesTop = maxOf(leftY, rightY) + 8f
        val notesBottom = PAGE_HEIGHT - MARGIN_BOTTOM - 16f
        if (notesBottom - notesTop >= 44f) {
            val notesRect = RectF(MARGIN_LEFT, notesTop, PAGE_WIDTH - MARGIN_RIGHT, notesBottom)
            canvas.drawRoundRect(notesRect, 6f, 6f, boxStroke)
            val notesLabelPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = inkMuted
                textSize = 8.5f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            canvas.drawText("KITCHEN NOTES & ADJUSTMENTS:", MARGIN_LEFT + 8f, notesTop + 13f, notesLabelPaint)

            var lineY = notesTop + 26f
            val printableNotes = if (includeNotes) {
                if (redactPrivateNotes) recipe.notes.filterNot { it.isPrivate } else recipe.notes
            } else emptyList()
            if (printableNotes.isNotEmpty()) {
                val noteBodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = inkDark
                    textSize = 9.5f
                    typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
                }
                printableNotes.forEach { note ->
                    if (lineY < notesBottom - 16f) {
                        val tag = note.type.trim().uppercase().ifBlank { "NOTE" }
                        val line = "• [$tag] ${note.text.trim()}"
                        lineY += drawWrappedText(canvas, line, MARGIN_LEFT + 8f, lineY - 8f, CONTENT_WIDTH - 16f, noteBodyPaint) + 4f
                    }
                }
            }
            while (lineY < notesBottom - 6f) {
                canvas.drawLine(MARGIN_LEFT + 8f, lineY, PAGE_WIDTH - MARGIN_RIGHT - 8f, lineY, rulePaint)
                lineY += 14f
            }
        }

        drawPageFooter(canvas, brand, recipeIndex, totalRecipes, inkMuted, ruleGray)
        pdf.finishPage(page)

        return pageNum + 1
    }

    private fun drawCenterCroppedRoundedBitmap(
        canvas: Canvas,
        bitmap: Bitmap,
        destRect: RectF,
        radius: Float,
        borderColor: Int
    ) {
        val destAspect = destRect.width() / destRect.height().coerceAtLeast(1f)
        val srcAspect = bitmap.width.toFloat() / bitmap.height.coerceAtLeast(1)

        val srcRect = if (srcAspect > destAspect) {
            val targetSrcWidth = (bitmap.height * destAspect).toInt()
            val leftOffset = (bitmap.width - targetSrcWidth) / 2
            Rect(leftOffset, 0, leftOffset + targetSrcWidth, bitmap.height)
        } else {
            val targetSrcHeight = (bitmap.width / destAspect).toInt()
            val topOffset = (bitmap.height - targetSrcHeight) / 2
            Rect(0, topOffset, bitmap.width, topOffset + targetSrcHeight)
        }

        val clipPath = Path().apply {
            addRoundRect(destRect, radius, radius, Path.Direction.CW)
        }
        canvas.save()
        canvas.clipPath(clipPath)
        canvas.drawBitmap(bitmap, srcRect, destRect, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
        canvas.restore()

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = borderColor
            style = Paint.Style.STROKE
            strokeWidth = 1f
        }
        canvas.drawRoundRect(destRect, radius, radius, borderPaint)
    }

    private fun drawPageRunningHeader(
        canvas: Canvas,
        brand: BrandSkin,
        logoBitmap: Bitmap?,
        collectionTitle: String,
        pageNumber: Int,
        accentColor: Int,
        inkDark: Int,
        inkMuted: Int,
        ruleGray: Int
    ) {
        drawLetterheadMark(
            canvas = canvas,
            x = MARGIN_LEFT,
            y = MARGIN_TOP - 8f,
            size = 20f,
            brand = brand,
            logoBitmap = logoBitmap,
            accentColor = accentColor,
            inkDark = inkDark,
            fontSize = 13f
        )

        val rightHeaderPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkMuted
            textSize = 9.5f
            textAlign = Paint.Align.RIGHT
        }
        canvas.drawText(
            "${collectionTitle.uppercase()}   •   PAGE $pageNumber",
            PAGE_WIDTH - MARGIN_RIGHT,
            MARGIN_TOP + 6f,
            rightHeaderPaint
        )

        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ruleGray
            strokeWidth = 1f
        }
        canvas.drawLine(MARGIN_LEFT, MARGIN_TOP + 18f, PAGE_WIDTH - MARGIN_RIGHT, MARGIN_TOP + 18f, linePaint)
    }

    private fun drawPageFooter(
        canvas: Canvas,
        brand: BrandSkin,
        recipeIndex: Int,
        totalRecipes: Int,
        inkMuted: Int,
        ruleGray: Int
    ) {
        val footerY = PAGE_HEIGHT - MARGIN_BOTTOM + 14f
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ruleGray
            strokeWidth = 0.8f
        }
        canvas.drawLine(MARGIN_LEFT, footerY - 12f, PAGE_WIDTH - MARGIN_RIGHT, footerY - 12f, linePaint)

        val footerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkMuted
            textSize = 8.5f
        }
        canvas.drawText("Printed from ${brand.fullDisplayName}", MARGIN_LEFT, footerY, footerPaint)

        if (totalRecipes > 1) {
            val countPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = inkMuted
                textSize = 8.5f
                textAlign = Paint.Align.RIGHT
            }
            canvas.drawText("Recipe $recipeIndex of $totalRecipes", PAGE_WIDTH - MARGIN_RIGHT, footerY, countPaint)
        }
    }

    private fun drawBinderPunchGuides(canvas: Canvas, ruleGray: Int) {
        val punchPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ruleGray
            style = Paint.Style.STROKE
            strokeWidth = 0.8f
            pathEffect = DashPathEffect(floatArrayOf(2f, 2f), 0f)
        }
        val punchX = 24f
        val punchRadius = 7f
        listOf(108f, PAGE_HEIGHT / 2f, PAGE_HEIGHT - 108f).forEach { punchY ->
            canvas.drawCircle(punchX, punchY, punchRadius, punchPaint)
        }
    }

    private fun drawLetterheadMark(
        canvas: Canvas,
        x: Float,
        y: Float,
        size: Float,
        brand: BrandSkin,
        logoBitmap: Bitmap?,
        accentColor: Int,
        inkDark: Int,
        fontSize: Float = 20f
    ) {
        val badgeRect = RectF(x, y, x + size, y + size)
        val badgeBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F5F5F4")
        }
        val badgeBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
            style = Paint.Style.STROKE
            strokeWidth = 1.2f
        }
        canvas.drawRoundRect(badgeRect, size * 0.25f, size * 0.25f, badgeBg)

        if (logoBitmap != null) {
            val dest = RectF(x + 1.5f, y + 1.5f, x + size - 1.5f, y + size - 1.5f)
            canvas.drawBitmap(logoBitmap, null, dest, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
        } else {
            val pad = size * 0.22f
            val innerLeft = x + pad
            val innerTop = y + pad
            val innerW = size - (pad * 2f)
            val innerH = size - (pad * 2f)
            val ribbonPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = accentColor
                style = Paint.Style.FILL
            }
            val ribbon = Path().apply {
                moveTo(innerLeft + innerW * 0.20f, innerTop + innerH * 0.06f)
                lineTo(innerLeft + innerW * 0.80f, innerTop + innerH * 0.06f)
                lineTo(innerLeft + innerW * 0.80f, innerTop + innerH * 0.94f)
                lineTo(innerLeft + innerW * 0.50f, innerTop + innerH * 0.74f)
                lineTo(innerLeft + innerW * 0.20f, innerTop + innerH * 0.94f)
                close()
            }
            canvas.drawPath(ribbon, ribbonPaint)
        }
        canvas.drawRoundRect(badgeRect, size * 0.25f, size * 0.25f, badgeBorder)

        val textX = x + size + 8f
        val textBaseline = y + (size * 0.72f)

        val prefixPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
            textSize = fontSize
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val suffixPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkDark
            textSize = fontSize
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }

        canvas.drawText(brand.accentPrefix, textX, textBaseline, prefixPaint)
        val prefixW = prefixPaint.measureText(brand.accentPrefix)
        canvas.drawText(brand.primarySuffix, textX + prefixW, textBaseline, suffixPaint)
    }

    private fun drawWrappedText(
        canvas: Canvas,
        text: String,
        x: Float,
        y: Float,
        width: Float,
        paint: TextPaint
    ): Float {
        if (text.isBlank()) return 0f
        val safeWidth = width.toInt().coerceAtLeast(1)
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, safeWidth)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(1.5f, 1.05f)
            .setIncludePad(false)
            .build()
        canvas.save()
        canvas.translate(x, y)
        layout.draw(canvas)
        canvas.restore()
        return layout.height.toFloat()
    }

    private fun measureWrappedHeight(text: String, width: Float, paint: TextPaint): Float {
        if (text.isBlank()) return 0f
        val safeWidth = width.toInt().coerceAtLeast(1)
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, safeWidth)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(1.5f, 1.05f)
            .setIncludePad(false)
            .build()
        return layout.height.toFloat()
    }

    private fun loadBitmapFromPath(path: String?): Bitmap? {
        if (path.isNullOrBlank()) return null
        val file = File(path)
        if (!file.exists()) return null
        return runCatching { BitmapFactory.decodeFile(file.absolutePath) }.getOrNull()
    }
}
