/*
 * ARCH CONTRACT — GeminiVisionImporter
 * Role: Opt-in Gemini Vision extraction that transcribes single or multi-page recipe photos into structured Recipe models.
 * Owns: Image scaling/base64 encoding, structured prompt construction, retry backoff, and DTO->Recipe mapping.
 * Does NOT own: User consent UI, API key storage, or offline OCR fallback.
 * Depends on: android.content.Context, domain.math.EquipmentConverter, domain.nutrition.NutritionEstimator, kotlinx.serialization.json.Json
 * Invariant: Runs ONLY after explicit user confirmation with a user-provided API key; never called silently.
 */
package com.local.recipebook.domain.ingest

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import com.local.recipebook.data.schema.EquipmentItem
import com.local.recipebook.data.schema.IngredientItem
import com.local.recipebook.data.schema.NutritionEstimate
import com.local.recipebook.data.schema.ProcedureStep
import com.local.recipebook.data.schema.Recipe
import com.local.recipebook.data.schema.StepTimer
import com.local.recipebook.domain.math.EquipmentConverter
import com.local.recipebook.domain.nutrition.NutritionEstimator
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.json.JSONArray
import org.json.JSONObject

object GeminiVisionImporter {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    @Serializable
    private data class VisionRecipeDto(
        val title: String? = "Handwritten Recipe",
        val subtitle: String? = "",
        val servings: Int? = 4,
        val prepMinutes: Int? = 10,
        val cookMinutes: Int? = 20,
        val tags: List<String> = emptyList(),
        val equipment: List<VisionEquipmentDto> = emptyList(),
        val ingredients: List<VisionIngredientDto> = emptyList(),
        val steps: List<VisionStepDto> = emptyList(),
        val caloriesPerServing: Int? = null,
        val proteinGrams: Int? = null,
        val carbsGrams: Int? = null,
        val fatGrams: Int? = null
    )

    @Serializable
    private data class VisionEquipmentDto(
        val name: String? = "",
        val specNote: String? = "",
        val pairableRole: String? = ""
    )

    @Serializable
    private data class VisionIngredientDto(
        val qty: Double? = 1.0,
        val unit: String? = "",
        val name: String? = "",
        val prepNote: String? = ""
    )

    @Serializable
    private data class VisionStepDto(
        val title: String? = "",
        val instruction: String? = "",
        val timerMinutes: Int? = 0,
        val prepMinutes: Int? = 0,
        val cookMinutes: Int? = 0
    )

    suspend fun importHandwritingFromUri(
        context: Context,
        imageUri: Uri,
        apiKey: String,
        availableLibraryTags: List<String> = emptyList(),
        onRetryStatus: ((String) -> Unit)? = null
    ): Result<Recipe> = importHandwritingFromUris(
        context = context,
        imageUris = listOf(imageUri),
        apiKey = apiKey,
        availableLibraryTags = availableLibraryTags,
        onRetryStatus = onRetryStatus
    )

    suspend fun importHandwritingFromUris(
        context: Context,
        imageUris: List<Uri>,
        apiKey: String,
        availableLibraryTags: List<String> = emptyList(),
        onRetryStatus: ((String) -> Unit)? = null
    ): Result<Recipe> = withContext(Dispatchers.IO) {
        runCatching {
            require(apiKey.isNotBlank()) { "Add your Gemini API key first." }
            require(imageUris.isNotEmpty()) { "Select or snap at least one recipe page." }

            val maxDim = if (imageUris.size > 1) 1350 else 1600
            val base64Pages = imageUris.map { uri ->
                encodeUriToScaledBase64(context, uri, maxDimension = maxDim)
            }

            val pageContextNote = if (base64Pages.size > 1) {
                "These ${base64Pages.size} images are sequential pages of the SAME single recipe (for example front and back of a recipe card, or consecutive cookbook pages). Combine all ingredients and steps in order into one unified recipe."
            } else {
                "Transcribe this handwritten or printed recipe image accurately into JSON."
            }

            val normalizedLibraryTags = availableLibraryTags
                .map { it.trim().removePrefix("#").lowercase() }
                .filter { it.isNotEmpty() && it != "scanned" }
                .distinct()
                .take(40)

            val tagGuidance = if (normalizedLibraryTags.isNotEmpty()) {
                """
                - From this existing library tag list: ${normalizedLibraryTags.joinToString(", ")}, include up to 4-6 tags in "tags" that genuinely apply to this recipe (lowercase, no #). Only add 1-2 new tags if clearly needed.
                - Do NOT use individual ingredient names as tags (e.g. skip garlic, flour, chicken, onion); focus on meal type, cuisine, cooking method, or dietary attributes.
                """.trimIndent()
            } else {
                """
                - Suggest 2-5 concise, lowercase category tags in "tags" (no #, e.g. dinner, pasta, baking, sauce, weeknight) that fit this recipe.
                - Do NOT use individual ingredient names as tags (e.g. skip garlic, flour, chicken, onion); focus on meal type, cuisine, cooking method, or dietary attributes.
                """.trimIndent()
            }

            val prompt = """
                $pageContextNote
                Convert fractions like 1/2 or ½ to decimal numbers for qty (e.g. 0.5).
                Identify the primary cooking equipment and exact temperature or heat setting from the recipe text.
                - For pairableRole, use one of: "oven", "airfryer", "convection", "dutch_oven_roast", "dutch_oven_braise", "slowcooker", "pressure", or "cooktop".
                - In specNote, include the exact temperature (e.g. "425°F" or "200°C") or setting (e.g. "Medium heat", "High pressure", "Low") stated in the recipe. Do not guess 350°F unless the recipe actually says 350°F.
                - Keep any preheat instruction as a clear step with its exact temperature, and set timerMinutes accurately for each timed step.
                - For each step, estimate prepMinutes (active hands-on work like chopping, mixing, rolling) and cookMinutes (passive cooking, baking, simmering, or resting time).
                $tagGuidance
                Return ONLY valid JSON matching this exact schema:
                {
                  "title": "Recipe Title",
                  "subtitle": "Short description",
                  "servings": 4,
                  "prepMinutes": 10,
                  "cookMinutes": 20,
                  "tags": ["dinner", "baking"],
                  "equipment": [
                    {"name": "Oven", "specNote": "425°F", "pairableRole": "oven"}
                  ],
                  "ingredients": [
                    {"qty": 1.5, "unit": "cups", "name": "flour", "prepNote": "sifted"}
                  ],
                  "steps": [
                    {"title": "Preheat Oven", "instruction": "Preheat the oven to 425°F.", "timerMinutes": 0, "prepMinutes": 0, "cookMinutes": 10}
                  ]
                }
            """.trimIndent()

            val partsArray = JSONArray().apply {
                put(JSONObject().put("text", prompt))
                base64Pages.forEach { b64 ->
                    put(JSONObject().put("inline_data", JSONObject().apply {
                        put("mime_type", "image/jpeg")
                        put("data", b64)
                    }))
                }
            }

            val requestBody = JSONObject().apply {
                put("contents", JSONArray().put(JSONObject().apply {
                    put("parts", partsArray)
                }))
                put("generationConfig", JSONObject().apply {
                    put("responseMimeType", "application/json")
                    put("temperature", 0.1)
                })
            }

            val responseText = postGeminiWithRetry(
                apiKey = apiKey.trim(),
                payload = requestBody.toString(),
                onRetryStatus = onRetryStatus
            )

            val root = JSONObject(responseText)
            val candidateText = root.getJSONArray("candidates")
                .getJSONObject(0)
                .getJSONObject("content")
                .getJSONArray("parts")
                .getJSONObject(0)
                .getString("text")

            val dto = json.decodeFromString<VisionRecipeDto>(candidateText)
            val baseServings = (dto.servings ?: 4).coerceAtLeast(1)

            val mappedIngredients = dto.ingredients
                .filter { !it.name.isNullOrBlank() }
                .mapIndexed { idx, ing ->
                    val q = ing.qty ?: 1.0
                    IngredientItem(
                        id = "ing_ai_${idx + 1}_${System.currentTimeMillis() % 10000}",
                        qty = if (q > 0.0) q else 1.0,
                        unit = ing.unit.orEmpty().trim().removePrefix("whole"),
                        name = ing.name.orEmpty().trim(),
                        prepNote = ing.prepNote.orEmpty().trim()
                    )
                }

            val mappedSteps = dto.steps
                .filter { !it.instruction.isNullOrBlank() }
                .mapIndexed { idx, st ->
                    val instr = st.instruction.orEmpty().trim()
                    val stepTitle = st.title.orEmpty().trim()
                    val tMins = st.timerMinutes ?: 0
                    val stepPrep = (st.prepMinutes ?: 0).coerceAtLeast(0)
                    val stepCook = (st.cookMinutes ?: 0).coerceAtLeast(0)
                    val matchedIngIds = mappedIngredients.filter { ing ->
                        val keyword = ing.name.lowercase().split(" ").lastOrNull().orEmpty()
                        keyword.length >= 3 && instr.lowercase().contains(keyword)
                    }.map { it.id }

                    val timer = if (tMins > 0) {
                        StepTimer(
                            "t_ai_${idx + 1}",
                            stepTitle.ifBlank { "Step ${idx + 1}" },
                            tMins * 60,
                            "Timer"
                        )
                    } else null

                    ProcedureStep(
                        stepNumber = idx + 1,
                        title = stepTitle.ifBlank { "Step ${idx + 1}" },
                        summary = instr.take(55).let { if (instr.length > 55) "$it..." else it },
                        instruction = instr,
                        ingredientIds = matchedIngIds,
                        timer = timer,
                        prepMinutes = stepPrep,
                        cookMinutes = stepCook
                    )
                }.ifEmpty {
                    listOf(ProcedureStep(1, "Step 1", "", ""))
                }

            val cal = dto.caloriesPerServing ?: 0
            val pro = dto.proteinGrams ?: 0
            val carb = dto.carbsGrams ?: 0
            val fat = dto.fatGrams ?: 0
            val resolvedNutrition = if (cal > 0 || pro > 0 || carb > 0 || fat > 0) {
                NutritionEstimate(cal, pro, carb, fat)
            } else {
                NutritionEstimator.estimate(mappedIngredients, baseServings)
            }

            val resolvedTitle = dto.title.orEmpty().ifBlank { "Handwritten Recipe" }
            val draftForTempScan = Recipe(
                id = "temp",
                bookTitle = "",
                title = resolvedTitle,
                subtitle = "",
                baseServings = baseServings,
                prepMinutes = 0,
                cookMinutes = 0,
                difficulty = "Medium",
                tags = emptyList(),
                ingredients = mappedIngredients,
                equipment = emptyList(),
                steps = mappedSteps
            )
            val detectedStepTemp = EquipmentConverter.detectRecipeTemperature(draftForTempScan)
            val resolvedEquipment = buildEquipmentList(
                dtoEquipment = dto.equipment,
                title = resolvedTitle,
                steps = mappedSteps,
                detectedStepTemp = detectedStepTemp
            )

            // Guardrail: drop any suggested tag that exactly matches an ingredient name
            val ingredientNamesLower = mappedIngredients
                .map { it.name.trim().lowercase() }
                .filter { it.isNotEmpty() }
                .toSet()

            val suggestedTags = dto.tags
                .map { it.trim().removePrefix("#").lowercase() }
                .filter { it.isNotEmpty() && it !in ingredientNamesLower }
            val resolvedTags = (suggestedTags + listOf("scanned")).distinct()

            // Derive recipe-level totals from step timings when present
            val sumStepPrep = mappedSteps.sumOf { it.prepMinutes }
            val sumStepCook = mappedSteps.sumOf { it.cookMinutes }
            val resolvedPrep = if (sumStepPrep > 0) sumStepPrep else (dto.prepMinutes ?: 10).coerceAtLeast(0)
            val resolvedCook = if (sumStepCook > 0) sumStepCook else (dto.cookMinutes ?: 20).coerceAtLeast(0)

            Recipe(
                id = "rec_${System.currentTimeMillis()}",
                bookTitle = "Handwritten & Scanned",
                title = resolvedTitle,
                subtitle = dto.subtitle.orEmpty().ifBlank {
                    val pageNote = if (base64Pages.size > 1) "${base64Pages.size} pages • " else ""
                    "AI Transcribed • $pageNote${mappedIngredients.size} ingredients"
                },
                baseServings = baseServings,
                prepMinutes = resolvedPrep,
                cookMinutes = resolvedCook,
                difficulty = "Medium",
                tags = resolvedTags,
                ingredients = mappedIngredients,
                equipment = resolvedEquipment,
                steps = mappedSteps,
                nutrition = resolvedNutrition
            )
        }
    }

    private val allowedRoles = setOf(
        "oven", "airfryer", "convection",
        "dutch_oven_roast", "dutch_oven_braise",
        "slowcooker", "pressure", "cooktop"
    )

    private fun buildEquipmentList(
        dtoEquipment: List<VisionEquipmentDto>,
        title: String,
        steps: List<ProcedureStep>,
        detectedStepTemp: String?
    ): List<EquipmentItem> {
        val validFromAi = dtoEquipment
            .filter { !it.name.isNullOrBlank() }
            .mapIndexed { idx, eq ->
                val rawRole = eq.pairableRole.orEmpty().trim().lowercase()
                val normalizedRole = rawRole.takeIf { it in allowedRoles }
                val rawNote = eq.specNote.orEmpty().trim()
                val smartNote = when {
                    rawNote.isNotBlank() && !(rawNote.equals("350°F", ignoreCase = true) && detectedStepTemp != null && !detectedStepTemp.equals("350°F", ignoreCase = true)) -> rawNote
                    detectedStepTemp != null && normalizedRole in EquipmentConverter.dryHeatRoles -> detectedStepTemp
                    rawNote.isNotBlank() -> rawNote
                    else -> ""
                }
                EquipmentItem(
                    id = "eq_ai_${idx + 1}",
                    name = eq.name.orEmpty().trim(),
                    specNote = smartNote,
                    pairableRole = normalizedRole,
                    isDefaultAssumed = false
                )
            }

        return validFromAi.ifEmpty {
            listOf(inferDefaultEquipment(title, steps, detectedStepTemp))
        }
    }

    private fun inferDefaultEquipment(
        title: String,
        steps: List<ProcedureStep>,
        detectedTemp: String?
    ): EquipmentItem {
        val combined = buildString {
            append(title).append(' ')
            steps.forEach { append(it.title).append(' ').append(it.instruction).append(' ') }
        }.lowercase()

        val hasOvenCue = Regex(
            "\\b(oven|bake|baking|baked|baking sheet|cookie sheet|cookie|cookies|roast|broil|preheat|parchment|muffin tin|cake pan|sheet pan|casserole)\\b"
        ).containsMatchIn(combined)

        return when {
            "air fryer" in combined || "airfryer" in combined -> EquipmentItem(
                id = "eq_ai_1",
                name = "Air Fryer",
                specNote = detectedTemp ?: "350°F",
                pairableRole = "airfryer",
                isDefaultAssumed = true
            )
            "instant pot" in combined || "pressure cooker" in combined -> EquipmentItem(
                id = "eq_ai_1",
                name = "Pressure Cooker / Instant Pot",
                specNote = "High pressure",
                pairableRole = "pressure",
                isDefaultAssumed = true
            )
            "slow cooker" in combined || "crock pot" in combined || "crockpot" in combined -> EquipmentItem(
                id = "eq_ai_1",
                name = "Slow Cooker",
                specNote = "Low",
                pairableRole = "slowcooker",
                isDefaultAssumed = true
            )
            "dutch oven" in combined -> {
                val isRoast = hasOvenCue && "braise" !in combined && "stew" !in combined
                EquipmentItem(
                    id = "eq_ai_1",
                    name = if (isRoast) "Dutch Oven (Roast / Uncovered)" else "Dutch Oven (Braise / Covered)",
                    specNote = detectedTemp ?: if (isRoast) "350°F" else "325°F",
                    pairableRole = if (isRoast) "dutch_oven_roast" else "dutch_oven_braise",
                    isDefaultAssumed = true
                )
            }
            hasOvenCue || detectedTemp != null -> EquipmentItem(
                id = "eq_ai_1",
                name = "Oven",
                specNote = detectedTemp ?: "350°F",
                pairableRole = "oven",
                isDefaultAssumed = true
            )
            else -> EquipmentItem(
                id = "eq_ai_1",
                name = "Standard Stovetop",
                specNote = "Medium heat",
                pairableRole = "cooktop",
                isDefaultAssumed = true
            )
        }
    }

    private class RetryableGeminiException(val code: Int, detail: String) :
        IOException("AI service busy ($code):$detail")

    private suspend fun postGeminiWithRetry(
        apiKey: String,
        payload: String,
        maxAttempts: Int = 4,
        initialDelayMs: Long = 1_500L,
        onRetryStatus: ((String) -> Unit)? = null
    ): String {
        var currentDelay = initialDelayMs
        var lastError: Throwable? = null

        for (attempt in 1..maxAttempts) {
            try {
                return postGeminiOnce(apiKey, payload)
            } catch (e: RetryableGeminiException) {
                lastError = e
                if (attempt == maxAttempts) break
                onRetryStatus?.invoke("High AI demand, retrying (${attempt + 1}/$maxAttempts)...")
                delay(currentDelay)
                currentDelay *= 2
            } catch (e: IOException) {
                lastError = e
                if (attempt == maxAttempts) break
                onRetryStatus?.invoke("Connection slow, retrying (${attempt + 1}/$maxAttempts)...")
                delay(currentDelay)
                currentDelay *= 2
            }
        }
        throw lastError ?: IllegalStateException("AI service is busy right now. Please try again in a moment.")
    }

    private fun postGeminiOnce(apiKey: String, payload: String): String {
        val endpoint = URL(
            "https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash-lite:generateContent?key=$apiKey"
        )
        val conn = (endpoint.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            setRequestProperty("Content-Type", "application/json")
            connectTimeout = 25_000
            readTimeout = 60_000
            doOutput = true
        }

        conn.outputStream.use { os ->
            os.write(payload.toByteArray(Charsets.UTF_8))
        }

        val code = conn.responseCode
        val responseText = (if (code in 200..299) conn.inputStream else conn.errorStream)
            ?.bufferedReader()?.use { it.readText() }.orEmpty()

        if (code == 429 || code in 500..599 || responseText.contains("high demand", ignoreCase = true)) {
            val cleanMsg = extractGeminiErrorMessage(responseText).ifBlank { "High demand spike (HTTP $code)" }
            throw RetryableGeminiException(code, cleanMsg)
        }

        if (code !in 200..299) {
            val cleanMsg = extractGeminiErrorMessage(responseText).ifBlank { responseText.take(180) }
            error("Gemini API error ($code):$cleanMsg")
        }

        return responseText
    }

    private fun extractGeminiErrorMessage(rawJson: String): String {
        return runCatching {
            JSONObject(rawJson).optJSONObject("error")?.optString("message").orEmpty()
        }.getOrDefault("")
    }

    private fun encodeUriToScaledBase64(context: Context, uri: Uri, maxDimension: Int): String {
        val original = context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream)
        } ?: error("Unable to open selected image.")

        val maxSide = maxOf(original.width, original.height)
        val scaled = if (maxSide > maxDimension) {
            val scale = maxDimension.toFloat() / maxSide
            Bitmap.createScaledBitmap(
                original,
                (original.width * scale).toInt(),
                (original.height * scale).toInt(),
                true
            )
        } else {
            original
        }

        val out = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, 85, out)
        if (scaled !== original) scaled.recycle()
        original.recycle()
        return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }
}
