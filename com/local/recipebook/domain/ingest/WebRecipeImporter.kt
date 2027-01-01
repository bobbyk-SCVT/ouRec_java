/*
 * ARCH CONTRACT — WebRecipeImporter
 * Role: Fetches and extracts JSON-LD schema.org or fallback HTML recipes from HTTP/HTTPS URLs.
 * Owns: Redirect-safe HTTP fetching, HTTP 403 WebView fallback, schema.org Recipe mapping, and ISO duration parsing.
 * Does NOT own: Library persistence, triage routing, or editor UI.
 * Depends on: android.webkit.WebView, domain.ingest.IngredientLineParser, domain.ingest.RecipeTextParser, domain.nutrition.NutritionEstimator
 * Invariant: Always sanitize HTML/text output and run network I/O on Dispatchers.IO with timeouts.
 */
package com.local.recipebook.domain.ingest

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.text.Html
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import com.local.recipebook.data.schema.EquipmentItem
import com.local.recipebook.data.schema.NutritionEstimate
import com.local.recipebook.data.schema.ProcedureStep
import com.local.recipebook.data.schema.Recipe
import com.local.recipebook.data.schema.StepTimer
import com.local.recipebook.domain.nutrition.NutritionEstimator
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject

object WebRecipeImporter {
    private val urlRegex = Regex("https?://\\S+", RegexOption.IGNORE_CASE)

    fun extractFirstUrl(text: String): String? {
        return urlRegex.find(text.trim())?.value?.trimEnd('.', ',', ')', ']', '"', '\'')
    }

    suspend fun importFromUrl(
        rawInput: String,
        context: Context? = null,
        onRetryStatus: ((String) -> Unit)? = null
    ): Result<Recipe> = withContext(Dispatchers.IO) {
        runCatching {
            val targetUrl = extractFirstUrl(rawInput)
                ?: error("Please enter or share a valid http:// or https:// recipe link.")

            val html = try {
                fetchHtmlWithRetry(targetUrl, onRetryStatus = onRetryStatus)
            } catch (e: ForbiddenHttpException) {
                if (context != null) {
                    onRetryStatus?.invoke("Site blocked direct fetch, loading via browser engine...")
                    fetchHtmlWithWebView(context, targetUrl)
                } else {
                    error("This website blocked automated imports (HTTP 403). Open it in your browser, select all & copy the recipe text, and use 'Paste Text' instead.")
                }
            }

            val recipeJson = extractSchemaRecipeObject(html)

            if (recipeJson != null) {
                mapSchemaToRecipe(recipeJson, targetUrl)
            } else {
                fallbackParsePlainHtml(html, targetUrl)
            }
        }
    }

    private suspend fun fetchHtmlWithRetry(
        urlString: String,
        maxAttempts: Int = 3,
        initialDelayMs: Long = 1_000L,
        onRetryStatus: ((String) -> Unit)? = null
    ): String {
        var currentDelay = initialDelayMs
        var lastError: Throwable? = null

        for (attempt in 1..maxAttempts) {
            try {
                return fetchHtmlOnce(urlString)
            } catch (e: ForbiddenHttpException) {
                // 403 won't clear via simple HTTP retry; escalate immediately to WebView fallback
                throw e
            } catch (e: RetryableHttpException) {
                lastError = e
                if (attempt == maxAttempts) break
                onRetryStatus?.invoke("Site busy (HTTP ${e.code}), retrying (${attempt + 1}/$maxAttempts)...")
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
        throw lastError ?: IllegalStateException("Could not load webpage after $maxAttempts attempts.")
    }

    private class RetryableHttpException(val code: Int) :
        IOException("Server temporarily busy (HTTP $code). Please try again.")

    private class ForbiddenHttpException :
        IOException("Website blocked direct access (HTTP 403).")

    private fun fetchHtmlOnce(urlString: String): String {
        var currentUrl = urlString
        var redirects = 0
        while (redirects < 6) {
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                instanceFollowRedirects = false
                connectTimeout = 15_000
                readTimeout = 20_000
                setRequestProperty(
                    "User-Agent",
                    "Mozilla/5.0 (Linux; Android 15; Pixel 9 Pro) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/135.0.0.0 Mobile Safari/537.36"
                )
                setRequestProperty(
                    "Accept",
                    "text/html,application/xhtml+xml,application/xml;q=0.9,image/avif,image/webp,*/*;q=0.8"
                )
                setRequestProperty("Accept-Language", "en-US,en;q=0.9")
                setRequestProperty("Referer", "https://www.google.com/")
                setRequestProperty("Upgrade-Insecure-Requests", "1")
                setRequestProperty("Sec-Fetch-Dest", "document")
                setRequestProperty("Sec-Fetch-Mode", "navigate")
                setRequestProperty("Sec-Fetch-Site", "cross-site")
                setRequestProperty("Sec-Fetch-User", "?1")
                setRequestProperty("Cache-Control", "max-age=0")
            }

            val code = conn.responseCode
            if (code in 300..399) {
                val location = conn.getHeaderField("Location") ?: error("Redirect missing Location header.")
                currentUrl = URI(currentUrl).resolve(location).toString()
                redirects++
                continue
            }
            if (code == 403) {
                throw ForbiddenHttpException()
            }
            if (code == 429 || code in 500..599) {
                throw RetryableHttpException(code)
            }
            if (code !in 200..299) {
                error("Could not load webpage (HTTP $code).")
            }
            return conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        }
        error("Too many redirects while loading webpage.")
    }

    private suspend fun fetchHtmlWithWebView(context: Context, urlString: String): String {
        val result = withTimeoutOrNull(18_000L) {
            withContext(Dispatchers.Main) {
                suspendCancellableCoroutine<String> { cont ->
                    val webView = WebView(context.applicationContext).apply {
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.loadsImagesAutomatically = false
                        settings.blockNetworkImage = true
                    }

                    fun cleanup() {
                        runCatching {
                            webView.stopLoading()
                            webView.destroy()
                        }
                    }

                    cont.invokeOnCancellation {
                        Handler(Looper.getMainLooper()).post { cleanup() }
                    }

                    webView.webViewClient = object : WebViewClient() {
                        override fun onPageFinished(view: WebView?, url: String?) {
                            // Brief delay lets Cloudflare/JS schema injection finish rendering
                            Handler(Looper.getMainLooper()).postDelayed({
                                if (!cont.isActive) return@postDelayed
                                webView.evaluateJavascript("document.documentElement.outerHTML") { rawJs ->
                                    val unescaped = unescapeJsString(rawJs)
                                    cleanup()
                                    if (cont.isActive) {
                                        if (unescaped.isNotBlank()) {
                                            cont.resume(unescaped)
                                        } else {
                                            cont.resumeWithException(
                                                IllegalStateException("Page loaded blank. Try copying the recipe text instead.")
                                            )
                                        }
                                    }
                                }
                            }, 1_500L)
                        }

                        override fun onReceivedError(
                            view: WebView?,
                            request: WebResourceRequest?,
                            error: WebResourceError?
                        ) {
                            if (request?.isForMainFrame == true && cont.isActive) {
                                cleanup()
                                cont.resumeWithException(
                                    IllegalStateException("Could not load webpage in browser view. Try copying the recipe text instead.")
                                )
                            }
                        }
                    }

                    webView.loadUrl(urlString)
                }
            }
        }
        return result ?: error("Timed out waiting for website security check. Try copying the recipe text instead.")
    }

    private fun unescapeJsString(jsLiteral: String?): String {
        if (jsLiteral.isNullOrBlank() || jsLiteral == "null") return ""
        return runCatching {
            JSONArray("[$jsLiteral]").getString(0)
        }.getOrDefault("")
    }

    private fun extractSchemaRecipeObject(html: String): JSONObject? {
        val scriptRegex = Regex(
            "<script[^>]*application/ld\\+json[^>]*>(.*?)</script>",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
        )

        for (match in scriptRegex.findAll(html)) {
            val rawJson = match.groupValues[1]
                .replace("<!--", "")
                .replace("-->", "")
                .trim()
            if (rawJson.isEmpty()) continue
            val found = runCatching {
                when {
                    rawJson.startsWith("{") -> findRecipeInNode(JSONObject(rawJson))
                    rawJson.startsWith("[") -> findRecipeInArray(JSONArray(rawJson))
                    else -> null
                }
            }.getOrNull()
            if (found != null) return found
        }
        return null
    }

    private fun findRecipeInNode(obj: JSONObject): JSONObject? {
        if (hasRecipeType(obj.opt("@type"))) return obj
        val graph = obj.optJSONArray("@graph")
        if (graph != null) {
            findRecipeInArray(graph)?.let { return it }
        }
        val mainEntity = obj.opt("mainEntity")
        when (mainEntity) {
            is JSONObject -> findRecipeInNode(mainEntity)?.let { return it }
            is JSONArray -> findRecipeInArray(mainEntity)?.let { return it }
        }
        return null
    }

    private fun findRecipeInArray(arr: JSONArray): JSONObject? {
        for (i in 0 until arr.length()) {
            val item = arr.optJSONObject(i) ?: continue
            findRecipeInNode(item)?.let { return it }
        }
        return null
    }

    private fun hasRecipeType(typeField: Any?): Boolean {
        return when (typeField) {
            is String -> typeField.equals("Recipe", ignoreCase = true) || typeField.endsWith("/Recipe", ignoreCase = true)
            is JSONArray -> (0 until typeField.length()).any { hasRecipeType(typeField.opt(it)) }
            else -> false
        }
    }

    private fun fallbackParsePlainHtml(html: String, sourceUrl: String): Recipe {
        val stripped = html
            .replace(Regex("<script[^>]*>.*?</script>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)), "\n")
            .replace(Regex("<style[^>]*>.*?</style>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)), "\n")
            .replace(Regex("<(br|p|div|li|h[1-6]|tr)[^>]*>", RegexOption.IGNORE_CASE), "\n")
            .replace(Regex("<[^>]+>"), " ")

        val decodedLines = Html.fromHtml(stripped, Html.FROM_HTML_MODE_LEGACY)
            .toString()
            .lines()
            .map { it.replace(Regex("\\s+"), " ").trim() }
            .filter { it.isNotBlank() }
            .joinToString("\n")

        require(decodedLines.length >= 40) {
            "No readable recipe content found on this page. Try copying the recipe text instead."
        }

        val hostTag = runCatching {
            URI(sourceUrl).host?.removePrefix("www.")?.substringBefore(".")?.lowercase().orEmpty()
        }.getOrDefault("")

        val parsed = RecipeTextParser.parseRawText(decodedLines, defaultBook = "Web Imports")
        require(parsed.ingredients.isNotEmpty() || parsed.steps.size > 1) {
            "No structured recipe found on this page. Try copying the recipe text instead."
        }

        val tags = buildList {
            add("web")
            if (hostTag.length in 2..20) add(hostTag)
        }.distinct()

        return parsed.copy(tags = tags)
    }

    private fun mapSchemaToRecipe(obj: JSONObject, sourceUrl: String): Recipe {
        val title = cleanHtmlText(obj.optString("name")).ifBlank { "Web Recipe" }
        val description = cleanHtmlText(obj.optString("description"))
        val hostTag = runCatching {
            URI(sourceUrl).host?.removePrefix("www.")?.substringBefore(".")?.lowercase().orEmpty()
        }.getOrDefault("")

        val servings = parseYield(obj.opt("recipeYield"))
        val prepMins = parseIsoDurationMinutes(obj.optString("prepTime")).takeIf { it > 0 } ?: 15
        val cookMins = parseIsoDurationMinutes(obj.optString("cookTime")).takeIf { it > 0 }
            ?: (parseIsoDurationMinutes(obj.optString("totalTime")) - prepMins).coerceAtLeast(15)

        val rawIngredients = mutableListOf<String>()
        val ingArray = obj.optJSONArray("recipeIngredient") ?: obj.optJSONArray("ingredients")
        if (ingArray != null) {
            for (i in 0 until ingArray.length()) {
                val line = cleanHtmlText(ingArray.optString(i))
                if (line.isNotBlank()) rawIngredients.add(line)
            }
        }

        val parsedIngredients = rawIngredients.mapIndexed { idx, line ->
            IngredientLineParser.parse(line, idx + 1)
        }

        val rawSteps = extractInstructionLines(obj.opt("recipeInstructions"))
        val parsedSteps = rawSteps.mapIndexed { idx, stepText ->
            val matchedIngIds = parsedIngredients.filter { ing ->
                val keyword = ing.name.lowercase().split(" ").lastOrNull().orEmpty()
                keyword.length >= 3 && stepText.lowercase().contains(keyword)
            }.map { it.id }

            val headline = stepText.split(Regex("[.,;]")).firstOrNull()?.take(36)?.trim()
                ?.takeIf { it.length in 4..36 } ?: "Step ${idx + 1}"

            ProcedureStep(
                stepNumber = idx + 1,
                title = headline,
                summary = stepText.take(55).let { if (stepText.length > 55) "$it..." else it },
                instruction = stepText,
                ingredientIds = matchedIngIds,
                timer = extractTimer(stepText, idx + 1)
            )
        }.ifEmpty {
            listOf(ProcedureStep(1, "Step 1", "", ""))
        }

        val tags = buildList {
            add("web")
            if (hostTag.length in 2..20) add(hostTag)
            if (prepMins + cookMins <= 30) add("quick")
        }.distinct()

        val resolvedNutrition = parseNutrition(obj.optJSONObject("nutrition"))
            ?: NutritionEstimator.estimate(parsedIngredients, servings)

        return Recipe(
            id = "rec_${System.currentTimeMillis()}",
            bookTitle = "Web Imports",
            title = title,
            subtitle = description.take(90).ifBlank {
                "${parsedIngredients.size} ingredients • ${parsedSteps.size} steps"
            },
            baseServings = servings,
            prepMinutes = prepMins,
            cookMinutes = cookMins,
            difficulty = "Medium",
            tags = tags,
            ingredients = parsedIngredients,
            equipment = listOf(
                EquipmentItem(
                    id = "eq_web_1",
                    name = "Standard Stovetop",
                    specNote = "Medium heat",
                    pairableRole = "cooktop",
                    isDefaultAssumed = true
                )
            ),
            steps = parsedSteps,
            nutrition = resolvedNutrition
        )
    }

    private fun parseNutrition(nutritionNode: JSONObject?): NutritionEstimate? {
        if (nutritionNode == null) return null
        fun extractInt(key: String): Int {
            val raw = nutritionNode.optString(key)
            return Regex("(\\d+)").find(raw)?.groupValues?.get(1)?.toIntOrNull() ?: 0
        }
        val cal = extractInt("calories")
        val pro = extractInt("proteinContent")
        val carb = extractInt("carbohydrateContent")
        val fat = extractInt("fatContent")
        if (cal == 0 && pro == 0 && carb == 0 && fat == 0) return null
        return NutritionEstimate(
            caloriesPerServing = cal,
            proteinGrams = pro,
            carbsGrams = carb,
            fatGrams = fat
        )
    }

    private fun extractInstructionLines(node: Any?): List<String> {
        val results = mutableListOf<String>()
        fun walk(current: Any?) {
            when (current) {
                is String -> {
                    current.lines().map { cleanHtmlText(it) }
                        .filter { it.isNotBlank() }
                        .forEach { results.add(it) }
                }
                is JSONArray -> {
                    for (i in 0 until current.length()) walk(current.opt(i))
                }
                is JSONObject -> {
                    val subItems = current.opt("itemListElement")
                    if (subItems != null) {
                        walk(subItems)
                    } else {
                        val text = cleanHtmlText(current.optString("text").ifBlank { current.optString("description") })
                        if (text.isNotBlank()) results.add(text)
                    }
                }
            }
        }
        walk(node)
        return results
    }

    private fun parseYield(yieldNode: Any?): Int {
        val raw = when (yieldNode) {
            is Number -> return yieldNode.toInt().coerceAtLeast(1)
            is String -> yieldNode
            is JSONArray -> (0 until yieldNode.length()).mapNotNull { yieldNode.optString(it).takeIf { s -> s.isNotBlank() } }.firstOrNull().orEmpty()
            else -> ""
        }
        return Regex("(\\d+)").find(raw)?.groupValues?.get(1)?.toIntOrNull()?.coerceAtLeast(1) ?: 4
    }

    private fun parseIsoDurationMinutes(iso: String): Int {
        if (iso.isBlank()) return 0
        val hours = Regex("(\\d+)H", RegexOption.IGNORE_CASE).find(iso)?.groupValues?.get(1)?.toIntOrNull() ?: 0
        val mins = Regex("(\\d+)M", RegexOption.IGNORE_CASE).find(iso)?.groupValues?.get(1)?.toIntOrNull() ?: 0
        return hours * 60 + mins
    }

    private fun extractTimer(text: String, stepNum: Int): StepTimer? {
        val match = Regex("(\\d+)\\s*(?:-\\s*\\d+\\s*)?(minute|minutes|min|mins|hour|hours|hr|hrs)\\b", RegexOption.IGNORE_CASE)
            .find(text) ?: return null
        val amount = match.groupValues[1].toIntOrNull() ?: return null
        val unit = match.groupValues[2].lowercase()
        val seconds = if (unit.startsWith("h")) amount * 3600 else amount * 60
        return StepTimer("t_web_$stepNum", "Step $stepNum Timer", seconds, "Timer")
    }

    private fun cleanHtmlText(raw: String): String {
        if (raw.isBlank()) return ""
        val decoded = Html.fromHtml(raw, Html.FROM_HTML_MODE_LEGACY).toString()
        return decoded
            .replace(Regex("^(?:step\\s*)?\\d+[.):]\\s*", RegexOption.IGNORE_CASE), "")
            .replace(Regex("\\s+"), " ")
            .trim()
    }
}
