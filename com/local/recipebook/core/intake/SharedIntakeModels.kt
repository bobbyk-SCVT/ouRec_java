package com.local.recipebook.core.intake

import android.net.Uri
import com.local.recipebook.domain.grocery.GroceryAisle

enum class IntakeBucket(val label: String) {
    GROCERY("Grocery"),
    RECIPES("Recipes"),
    PLANNING("Planning"),
    BRAIN_DATA("Brain Data")
}

enum class IntakeBypassAction {
    NONE,
    BUNDLE_IMPORT,
    DIRECT_GROCERY,
    DIRECT_RECIPE
}

sealed interface SharedIntakePayload {
    val label: String

    data class Text(
        val text: String,
        val sourceHint: String = "Shared text",
        override val label: String = sourceHint
    ) : SharedIntakePayload

    data class Images(
        val uris: List<Uri>,
        val sourceHint: String = if (uris.size > 1) "${uris.size} shared photos" else "Shared photo",
        override val label: String = sourceHint
    ) : SharedIntakePayload

    data class Bundle(
        val uri: Uri,
        val fileName: String = uri.lastPathSegment.orEmpty(),
        override val label: String = fileName.ifBlank { "Recipe pack" }
    ) : SharedIntakePayload
}

data class ParsedGroceryCandidate(
    val id: String,
    val rawLine: String,
    val cleanName: String,
    val aisle: GroceryAisle,
    val checked: Boolean = true
)

data class IntakeClassification(
    val bucket: IntakeBucket,
    val bypass: IntakeBypassAction = IntakeBypassAction.NONE,
    val reason: String = "",
    val confidence: Float = 0.5f,
    val isUrl: Boolean = false,
    val groceryCandidates: List<ParsedGroceryCandidate> = emptyList(),
    val detectedDayHint: String? = null,
    val suggestedTitle: String = "",
    val suggestedSub: Pair<String, String>? = null
)
