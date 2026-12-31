/*
 * FILE MAP
 * - RecipeTransferBundle: versioned transfer container for recipes + meals
 * - RecipeExporter: formatters (text/JSON/XML/CSV/JSON-LD/WP REST), .json.zip archive export/import,
 *   RecipeIntakePipeline sniffing/BOM-stripping, legacy normalization, and includeNotes / redactPrivateNotes gating
 */
package com.local.recipebook.domain.export

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.core.content.FileProvider
import com.local.recipebook.core.branding.BrandSkin
import com.local.recipebook.data.schema.Meal
import com.local.recipebook.data.schema.Recipe
import com.local.recipebook.data.schema.RecipeNote
import com.local.recipebook.domain.ingest.IntakeKind
import com.local.recipebook.domain.ingest.RecipeIntakePipeline
import java.io.File
import java.io.FileOutputStream
import java.text.DecimalFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

@Serializable
data class RecipeTransferBundle(
    val format: String = "ouRecipeBundle",
    val version: Int = 2,
    val bundleTitle: String,
    val exportedAtEpochMs: Long = System.currentTimeMillis(),
    val recipes: List<Recipe>,
    val meals: List<Meal> = emptyList()
)

object RecipeExporter {
    private val json = Json {
        ignoreUnknownKeys = true
        prettyPrint = true
        encodeDefaults = true
    }

    private val qtyFormat = DecimalFormat("#.##")

    private fun slugify(raw: String, fallback: String): String = raw
        .lowercase()
        .replace(Regex("[^a-z0-9]+"), "-")
        .trim('-')
        .ifBlank { fallback }

    fun buildStandardFileName(brand: BrandSkin, bundleName: String, extension: String): String {
        val brandSlug = slugify(brand.fullDisplayName, "ourecipes")
        val exportSlug = slugify(bundleName, "library")
        val dateStamp = LocalDate.now().format(DateTimeFormatter.ISO_LOCAL_DATE)
        val cleanExt = if (extension.startsWith(".")) extension else ".$extension"
        return "$brandSlug-$exportSlug-$dateStamp$cleanExt"
    }

    private fun filterNotesForExport(
        notes: List<RecipeNote>,
        includeNotes: Boolean,
        redactPrivateNotes: Boolean
    ): List<RecipeNote> {
        if (!includeNotes || notes.isEmpty()) return emptyList()
        return if (redactPrivateNotes) notes.filterNot { it.isPrivate } else notes
    }

    private fun sanitizeRecipesForExport(
        recipes: List<Recipe>,
        includeNotes: Boolean,
        redactPrivateNotes: Boolean
    ): List<Recipe> = recipes.map { rec ->
        val filteredNotes = filterNotesForExport(rec.notes, includeNotes, redactPrivateNotes)
        if (filteredNotes == rec.notes) rec else rec.copy(notes = filteredNotes)
    }

    private fun sanitizeMealsForExport(
        meals: List<Meal>,
        includeNotes: Boolean
    ): List<Meal> = if (includeNotes) meals else meals.map { meal ->
        if (meal.notes.isBlank()) meal else meal.copy(notes = "")
    }

    private fun formatNoteLine(note: RecipeNote): String = buildString {
        val label = note.type.trim().uppercase().ifBlank { "NOTE" }
        append("[$label")
        if (note.date.isNotBlank()) append(" • ${note.date}")
        note.stepRef?.let { append(" • Step $it") }
        append("] ")
        append(note.text.trim())
    }

    fun formatRecipesAsReadableText(
        recipes: List<Recipe>,
        brand: BrandSkin,
        includeNotes: Boolean = false,
        redactPrivateNotes: Boolean = true
    ): String {
        if (recipes.isEmpty()) return ""
        return recipes.joinToString("\n\n==============================\n\n") { rec ->
            val exportNotes = filterNotesForExport(rec.notes, includeNotes, redactPrivateNotes)
            buildString {
                appendLine(rec.title.uppercase())
                if (rec.subtitle.isNotBlank()) appendLine(rec.subtitle)
                appendLine(
                    "Collection: ${rec.effectiveCategories.joinToString(", ")} • Prep: ${rec.effectivePrepMinutes}m • Cook: ${rec.effectiveCookMinutes}m • Servings: ${rec.baseServings}"
                )
                rec.nutrition?.let { n ->
                    if (n.caloriesPerServing > 0 || n.proteinGrams > 0) {
                        appendLine("Macros/Serving: ${n.caloriesPerServing} kcal | ${n.proteinGrams}g P | ${n.carbsGrams}g C | ${n.fatGrams}g F")
                    }
                }
                if (rec.tags.isNotEmpty()) appendLine("Tags: ${rec.tags.joinToString(" ") { "#$it" }}")
                if (exportNotes.isNotEmpty()) {
                    appendLine()
                    appendLine("NOTES:")
                    exportNotes.forEach { appendLine("• ${formatNoteLine(it)}") }
                }
                if (rec.ingredients.isNotEmpty()) {
                    appendLine()
                    appendLine("INGREDIENTS:")
                    rec.ingredients.forEach { ing ->
                        val qtyStr = if (ing.qty > 0.0) "${qtyFormat.format(ing.qty)} " else ""
                        val unitStr = if (ing.unit.isNotBlank()) "${ing.unit} " else ""
                        val note = ing.prepNote.orEmpty()
                        val noteStr = if (note.isNotBlank()) " ($note)" else ""
                        appendLine("• $qtyStr$unitStr${ing.name}$noteStr")
                    }
                }
                if (rec.steps.isNotEmpty()) {
                    appendLine()
                    appendLine("STEPS:")
                    rec.steps.forEach { step ->
                        val stepTitle = if (step.title.isNotBlank() && !step.title.equals("Step ${step.stepNumber}", ignoreCase = true)) {
                            "${step.title}: "
                        } else ""
                        appendLine("${step.stepNumber}. $stepTitle${step.instruction}")
                    }
                }
                appendLine()
                append("Shared from ${brand.fullDisplayName}")
            }
        }
    }

    fun formatAsJson(
        recipes: List<Recipe>,
        bundleName: String,
        meals: List<Meal> = emptyList(),
        includeNotes: Boolean = false,
        redactPrivateNotes: Boolean = true
    ): String {
        val bundle = RecipeTransferBundle(
            bundleTitle = bundleName,
            recipes = sanitizeRecipesForExport(recipes, includeNotes, redactPrivateNotes),
            meals = sanitizeMealsForExport(meals, includeNotes)
        )
        return json.encodeToString(bundle)
    }

    fun formatAsXml(
        recipes: List<Recipe>,
        bundleName: String,
        brand: BrandSkin,
        includeNotes: Boolean = false,
        redactPrivateNotes: Boolean = true
    ): String = buildString {
        appendLine("""<?xml version="1.0" encoding="UTF-8"?>""")
        appendLine("""<recipeBook app="${escapeXml(brand.fullDisplayName)}" title="${escapeXml(bundleName)}" count="${recipes.size}">""")
        recipes.forEach { rec ->
            val exportNotes = filterNotesForExport(rec.notes, includeNotes, redactPrivateNotes)
            appendLine("""  <recipe id="${escapeXml(rec.id)}" difficulty="${escapeXml(rec.difficulty)}">""")
            appendLine("""    <collection>${escapeXml(rec.bookTitle)}</collection>""")
            appendLine("""    <title>${escapeXml(rec.title)}</title>""")
            appendLine("""    <subtitle>${escapeXml(rec.subtitle)}</subtitle>""")
            appendLine("""    <yield servings="${rec.baseServings}" prepMinutes="${rec.prepMinutes}" cookMinutes="${rec.cookMinutes}" />""")
            rec.nutrition?.let { n ->
                appendLine("""    <nutrition calories="${n.caloriesPerServing}" proteinGrams="${n.proteinGrams}" carbsGrams="${n.carbsGrams}" fatGrams="${n.fatGrams}" />""")
            }
            if (rec.tags.isNotEmpty()) {
                appendLine("""    <tags>""")
                rec.tags.forEach { appendLine("""      <tag>${escapeXml(it)}</tag>""") }
                appendLine("""    </tags>""")
            }
            if (exportNotes.isNotEmpty()) {
                appendLine("""    <notes>""")
                exportNotes.forEach { note ->
                    val stepAttr = note.stepRef?.let { """ stepRef="$it"""" } ?: ""
                    val privAttr = if (note.isPrivate) """ isPrivate="true"""" else ""
                    appendLine("""      <note type="${escapeXml(note.type)}" date="${escapeXml(note.date)}"$stepAttr$privAttr>${escapeXml(note.text)}</note>""")
                }
                appendLine("""    </notes>""")
            }
            appendLine("""    <ingredients>""")
            rec.ingredients.forEach { ing ->
                appendLine("""      <ingredient id="${escapeXml(ing.id)}" qty="${qtyFormat.format(ing.qty)}" unit="${escapeXml(ing.unit)}" category="${escapeXml(ing.category)}" prepNote="${escapeXml(ing.prepNote)}">${escapeXml(ing.name)}</ingredient>""")
            }
            appendLine("""    </ingredients>""")
            if (rec.equipment.isNotEmpty()) {
                appendLine("""    <equipment>""")
                rec.equipment.forEach { eq ->
                    appendLine("""      <item id="${escapeXml(eq.id)}" role="${escapeXml(eq.pairableRole)}" specNote="${escapeXml(eq.specNote)}">${escapeXml(eq.name)}</item>""")
                }
                appendLine("""    </equipment>""")
            }
            appendLine("""    <steps>""")
            rec.steps.forEach { step ->
                val timerAttr = step.timer?.let { """ timerSeconds="${it.durationSeconds}" timerLabel="${escapeXml(it.label)}"""" } ?: ""
                appendLine("""      <step number="${step.stepNumber}" title="${escapeXml(step.title)}"$timerAttr>${escapeXml(step.instruction)}</step>""")
            }
            appendLine("""    </steps>""")
            appendLine("""  </recipe>""")
        }
        appendLine("""</recipeBook>""")
    }

    fun formatAsCsv(
        recipes: List<Recipe>,
        includeNotes: Boolean = false,
        redactPrivateNotes: Boolean = true
    ): String {
        val headers = buildList {
            add("ID"); add("Collection"); add("Title"); add("Subtitle"); add("Difficulty")
            add("Servings"); add("PrepMinutes"); add("CookMinutes")
            add("CaloriesPerServing"); add("ProteinGrams"); add("CarbsGrams"); add("FatGrams")
            add("Tags"); add("Ingredients"); add("Steps")
            if (includeNotes) add("Notes")
        }
        return buildString {
            appendLine(headers.joinToString(",") { escapeCsv(it) })
            recipes.forEach { rec ->
                val ingList = rec.ingredients.joinToString(" | ") { ing ->
                    val q = if (ing.qty > 0.0) "${qtyFormat.format(ing.qty)} " else ""
                    val u = if (ing.unit.isNotBlank()) "${ing.unit} " else ""
                    "$q$u${ing.name}".trim()
                }
                val stepList = rec.steps.joinToString(" | ") { "${it.stepNumber}. ${it.instruction}" }
                val row = buildList {
                    add(rec.id); add(rec.bookTitle); add(rec.title); add(rec.subtitle); add(rec.difficulty)
                    add(rec.baseServings.toString()); add(rec.prepMinutes.toString()); add(rec.cookMinutes.toString())
                    add((rec.nutrition?.caloriesPerServing ?: 0).toString())
                    add((rec.nutrition?.proteinGrams ?: 0).toString())
                    add((rec.nutrition?.carbsGrams ?: 0).toString())
                    add((rec.nutrition?.fatGrams ?: 0).toString())
                    add(rec.tags.joinToString(", ")); add(ingList); add(stepList)
                    if (includeNotes) {
                        val exportNotes = filterNotesForExport(rec.notes, true, redactPrivateNotes)
                        add(exportNotes.joinToString(" | ") { formatNoteLine(it) })
                    }
                }
                appendLine(row.joinToString(",") { escapeCsv(it) })
            }
        }
    }

    fun formatAsWordPressJsonLd(recipes: List<Recipe>, brand: BrandSkin): String {
        val items: List<JsonObject> = recipes.map { rec ->
            buildJsonObject {
                put("@context", "https://schema.org")
                put("@type", "Recipe")
                put("name", rec.title)
                put("description", rec.subtitle)
                put("recipeCategory", rec.bookTitle)
                put("keywords", rec.tags.joinToString(", "))
                put("prepTime", "PT${rec.prepMinutes}M")
                put("cookTime", "PT${rec.cookMinutes}M")
                put("totalTime", "PT${rec.prepMinutes + rec.cookMinutes}M")
                put("recipeYield", "${rec.baseServings} servings")
                put("author", buildJsonObject {
                    put("@type", "Organization")
                    put("name", brand.fullDisplayName)
                })
                rec.nutrition?.let { n ->
                    if (n.caloriesPerServing > 0 || n.proteinGrams > 0) {
                        put("nutrition", buildJsonObject {
                            put("@type", "NutritionInformation")
                            put("calories", "${n.caloriesPerServing} calories")
                            put("proteinContent", "${n.proteinGrams} g")
                            put("carbohydrateContent", "${n.carbsGrams} g")
                            put("fatContent", "${n.fatGrams} g")
                        })
                    }
                }
                put("recipeIngredient", buildJsonArray {
                    rec.ingredients.forEach { ing ->
                        val q = if (ing.qty > 0.0) "${qtyFormat.format(ing.qty)} " else ""
                        val u = if (ing.unit.isNotBlank()) "${ing.unit} " else ""
                        val noteStr = ing.prepNote.orEmpty()
                        val note = if (noteStr.isNotBlank()) ", $noteStr" else ""
                        add(JsonPrimitive("$q$u${ing.name}$note".trim()))
                    }
                })
                put("recipeInstructions", buildJsonArray {
                    rec.steps.forEach { step ->
                        add(buildJsonObject {
                            put("@type", "HowToStep")
                            put("position", step.stepNumber)
                            put("name", step.title.ifBlank { "Step ${step.stepNumber}" })
                            put("text", step.instruction)
                        })
                    }
                })
            }
        }
        return if (items.size == 1) json.encodeToString(items.first()) else json.encodeToString(JsonArray(items))
    }

    fun formatAsWordPressRestPost(
        recipes: List<Recipe>,
        brand: BrandSkin,
        includeNotes: Boolean = false,
        redactPrivateNotes: Boolean = true
    ): String {
        val posts = recipes.map { rec ->
            val exportNotes = filterNotesForExport(rec.notes, includeNotes, redactPrivateNotes)
            val htmlContent = buildString {
                if (rec.subtitle.isNotBlank()) {
                    appendLine("<!-- wp:paragraph -->")
                    appendLine("<p><em>${escapeXml(rec.subtitle)}</em></p>")
                    appendLine("<!-- /wp:paragraph -->")
                }
                appendLine("<!-- wp:paragraph -->")
                appendLine("<p><strong>Collection:</strong> ${escapeXml(rec.bookTitle)} | <strong>Prep:</strong> ${rec.prepMinutes} mins | <strong>Cook:</strong> ${rec.cookMinutes} mins | <strong>Servings:</strong> ${rec.baseServings}</p>")
                appendLine("<!-- /wp:paragraph -->")
                rec.nutrition?.let { n ->
                    if (n.caloriesPerServing > 0 || n.proteinGrams > 0) {
                        appendLine("<!-- wp:paragraph -->")
                        appendLine("<p><strong>Nutrition per serving:</strong> ${n.caloriesPerServing} kcal • ${n.proteinGrams}g protein • ${n.carbsGrams}g carbs • ${n.fatGrams}g fat</p>")
                        appendLine("<!-- /wp:paragraph -->")
                    }
                }
                if (exportNotes.isNotEmpty()) {
                    appendLine("<!-- wp:heading -->\n<h2>Notes</h2>\n<!-- /wp:heading -->")
                    appendLine("<!-- wp:list -->\n<ul>")
                    exportNotes.forEach { appendLine("  <li>${escapeXml(formatNoteLine(it))}</li>") }
                    appendLine("</ul>\n<!-- /wp:list -->")
                }
                appendLine("<!-- wp:heading -->\n<h2>Ingredients</h2>\n<!-- /wp:heading -->")
                appendLine("<!-- wp:list -->\n<ul>")
                rec.ingredients.forEach { ing ->
                    val q = if (ing.qty > 0.0) "${qtyFormat.format(ing.qty)} " else ""
                    val u = if (ing.unit.isNotBlank()) "${ing.unit} " else ""
                    val noteStr = ing.prepNote.orEmpty()
                    val note = if (noteStr.isNotBlank()) " (${escapeXml(noteStr)})" else ""
                    appendLine("  <li>$q$u${escapeXml(ing.name)}$note</li>")
                }
                appendLine("</ul>\n<!-- /wp:list -->")
                appendLine("<!-- wp:heading -->\n<h2>Instructions</h2>\n<!-- /wp:heading -->")
                appendLine("<!-- wp:list {\"ordered\":true} -->\n<ol>")
                rec.steps.forEach { appendLine("  <li>${escapeXml(it.instruction)}</li>") }
                appendLine("</ol>\n<!-- /wp:list -->")
                val singleJsonLd = formatAsWordPressJsonLd(listOf(rec), brand)
                appendLine("<!-- wp:html -->\n<script type=\"application/ld+json\">\n$singleJsonLd\n</script>\n<!-- /wp:html -->")
            }
            buildJsonObject {
                put("title", rec.title)
                put("status", "draft")
                put("excerpt", rec.subtitle)
                put("content", htmlContent)
                put("meta", buildJsonObject {
                    put("ourecipe_id", rec.id)
                    put("ourecipe_collection", rec.bookTitle)
                    put("ourecipe_tags", rec.tags.joinToString(","))
                })
            }
        }
        return if (posts.size == 1) json.encodeToString(posts.first()) else json.encodeToString(JsonArray(posts))
    }

    fun copyToClipboard(context: Context, label: String, text: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
        Toast.makeText(context, "$label copied to clipboard", Toast.LENGTH_SHORT).show()
    }

    fun writeTextToUri(context: Context, uri: Uri, content: String): Result<Unit> = runCatching {
        context.contentResolver.openOutputStream(uri)?.use { out ->
            out.write(content.toByteArray(Charsets.UTF_8))
        } ?: error("Unable to open destination file for writing.")
    }

    fun createExportFileUri(
        context: Context,
        content: String,
        baseName: String,
        extension: String
    ): Result<Pair<Uri, String>> = runCatching {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeSlug = slugify(baseName, "export")
        val cleanExt = if (extension.startsWith(".")) extension else ".$extension"
        val fileName = "$safeSlug$cleanExt"
        val outFile = File(exportDir, fileName)
        if (cleanExt.endsWith(".zip", ignoreCase = true)) {
            val innerJsonName = "${safeSlug}.json"
            ZipOutputStream(FileOutputStream(outFile)).use { zos ->
                zos.putNextEntry(ZipEntry(innerJsonName))
                zos.write(content.toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }
        } else {
            outFile.writeText(content, Charsets.UTF_8)
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
        uri to fileName
    }

    fun createRecipeBundleUri(
        context: Context,
        recipes: List<Recipe>,
        bundleName: String,
        brand: BrandSkin,
        meals: List<Meal> = emptyList(),
        includeNotes: Boolean = false,
        redactPrivateNotes: Boolean = true
    ): Result<Pair<Uri, String>> = runCatching {
        require(recipes.isNotEmpty() || meals.isNotEmpty()) { "Nothing selected to export." }
        val ext = if (recipes.size == 1 && meals.isEmpty()) brand.fileExtension else brand.bookExtension
        createExportFileUri(
            context = context,
            content = formatAsJson(recipes, bundleName, meals, includeNotes, redactPrivateNotes),
            baseName = buildStandardFileName(brand, bundleName, "").trimEnd('.'),
            extension = ext
        ).getOrThrow()
    }

    fun createMealBundleUri(
        context: Context,
        meal: Meal,
        allRecipes: List<Recipe>,
        brand: BrandSkin,
        includeNotes: Boolean = false,
        redactPrivateNotes: Boolean = true
    ): Result<Pair<Uri, String>> = runCatching {
        val linkedIds = meal.slots.map { it.recipeId }.toSet()
        val linkedRecipes = allRecipes.filter { it.id in linkedIds }
        createExportFileUri(
            context = context,
            content = formatAsJson(linkedRecipes, "meal_${meal.name}", listOf(meal), includeNotes, redactPrivateNotes),
            baseName = buildStandardFileName(brand, "meal-${meal.name}", "").trimEnd('.'),
            extension = brand.bookExtension
        ).getOrThrow()
    }

    fun createAppApkUri(context: Context, brand: BrandSkin): Result<Pair<Uri, String>> = runCatching {
        val sourcePath = context.applicationInfo.sourceDir
        require(!sourcePath.isNullOrBlank()) { "Installed APK path is unavailable." }
        val sourceApk = File(sourcePath)
        require(sourceApk.exists()) { "Installed APK package could not be located." }
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeAppSlug = brand.fullDisplayName.replace(Regex("[^a-zA-Z0-9]+"), "_").trim('_').ifBlank { "ouRecipes" }
        val fileName = "$safeAppSlug.apk"
        val destApk = File(exportDir, fileName)
        sourceApk.inputStream().use { input -> destApk.outputStream().use { output -> input.copyTo(output) } }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", destApk)
        uri to fileName
    }

    fun importBundleFromUri(context: Context, uri: Uri): Result<RecipeTransferBundle> = runCatching {
        val raw = context.contentResolver.openInputStream(uri)?.use { stream ->
            val bytes = stream.readBytes()
            when (RecipeIntakePipeline.sniffBytes(bytes)) {
                IntakeKind.EMPTY -> error("Selected file is empty.")
                IntakeKind.ZIP_ARCHIVE -> {
                    ZipInputStream(bytes.inputStream()).use { zis ->
                        var jsonPayload: String? = null
                        var entry = zis.nextEntry
                        while (entry != null) {
                            if (!entry.isDirectory && entry.name.endsWith(".json", ignoreCase = true)) {
                                jsonPayload = RecipeIntakePipeline.stripBom(
                                    zis.bufferedReader(Charsets.UTF_8).readText()
                                )
                                break
                            }
                            entry = zis.nextEntry
                        }
                        jsonPayload ?: error("No JSON recipe data found inside archive.")
                    }
                }
                IntakeKind.JSON_PAYLOAD -> RecipeIntakePipeline.stripBom(bytes.toString(Charsets.UTF_8))
                IntakeKind.XML_PAYLOAD -> error("XML recipe import is not supported by bundle importer yet.")
                IntakeKind.PLAIN_TEXT_FALLBACK -> error("Selected file does not contain JSON recipe data.")
            }
        }?.trim() ?: error("Could not read selected file.")

        require(raw.isNotEmpty()) { "Selected file is empty." }

        val parsedBundle: RecipeTransferBundle = when {
            raw.contains("\"recipes\"") || raw.contains("\"meals\"") -> json.decodeFromString<RecipeTransferBundle>(raw)
            raw.startsWith("[") -> RecipeTransferBundle(
                bundleTitle = "Imported Recipes",
                recipes = json.decodeFromString<List<Recipe>>(raw),
                meals = emptyList()
            )
            else -> RecipeTransferBundle(
                bundleTitle = "Imported Recipe",
                recipes = listOf(json.decodeFromString<Recipe>(raw)),
                meals = emptyList()
            )
        }

        require(parsedBundle.recipes.isNotEmpty() || parsedBundle.meals.isNotEmpty()) {
            "No recipes or meals found inside file."
        }

        val now = System.currentTimeMillis()
        val idRemap = mutableMapOf<String, String>()

        // Legacy normalization & ID remapping at intake boundary
        val remappedRecipes = parsedBundle.recipes.mapIndexed { idx, rec ->
            val newId = "rec_${now}_$idx"
            idRemap[rec.id] = newId
            val normalizedNotes = rec.notes
                .filter { it.text.isNotBlank() }
                .mapIndexed { nIdx, note ->
                    note.copy(
                        id = note.id.ifBlank { "note_${now}_${idx}_$nIdx" },
                        type = note.type.trim().lowercase().ifBlank { "note" },
                        date = note.date.ifBlank { LocalDate.now().toString() }
                    )
                }
            rec.copy(
                id = newId,
                title = rec.title.ifBlank { "Imported Recipe ${idx + 1}" },
                bookTitle = rec.bookTitle.ifBlank { "Shared Recipes" },
                notes = normalizedNotes
            )
        }

        val remappedMeals = parsedBundle.meals.mapIndexed { idx, meal ->
            meal.copy(
                id = "meal_${now}_$idx",
                name = meal.name.ifBlank { "Imported Meal ${idx + 1}" },
                slots = meal.slots.map { slot ->
                    slot.copy(recipeId = idRemap[slot.recipeId] ?: slot.recipeId)
                }
            )
        }

        parsedBundle.copy(recipes = remappedRecipes, meals = remappedMeals)
    }

    fun importRecipesFromUri(context: Context, uri: Uri): Result<List<Recipe>> =
        importBundleFromUri(context, uri).map { it.recipes }

    fun launchTextShare(context: Context, title: String, text: String) {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, text)
        }
        context.startActivity(Intent.createChooser(sendIntent, "Share $title"))
    }

    fun launchFileShare(context: Context, uri: Uri, mimeType: String, chooserTitle: String, extraText: String? = null) {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            if (!extraText.isNullOrBlank()) putExtra(Intent.EXTRA_TEXT, extraText)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(sendIntent, chooserTitle))
    }

    fun launchAppWithRecipesShare(context: Context, apkUri: Uri, bundleUri: Uri, brand: BrandSkin, recipeCount: Int) {
        val sendIntent = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
            type = "*/*"
            putParcelableArrayListExtra(Intent.EXTRA_STREAM, arrayListOf(apkUri, bundleUri))
            putExtra(Intent.EXTRA_SUBJECT, "${brand.fullDisplayName} App + $recipeCount Recipes")
            putExtra(Intent.EXTRA_TEXT, "1. Install ${brand.fullDisplayName}.apk\n2. Tap the attached ${brand.bookExtension} file to load $recipeCount recipes straight into the app!")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(sendIntent, "Send ${brand.fullDisplayName} + Recipes"))
    }

    private fun escapeXml(input: String?): String = input.orEmpty()
        .replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
        .replace("\"", "&quot;").replace("'", "&apos;")

    private fun escapeCsv(input: String?): String {
        val safe = input.orEmpty()
        val needsQuotes = safe.contains(',') || safe.contains('"') || safe.contains('\n') || safe.contains('\r')
        val escaped = safe.replace("\"", "\"\"")
        return if (needsQuotes) "\"$escaped\"" else escaped
    }
}