/*
 * FILE MAP
 * - ShareSanitizer: applies EgressPolicy (includeNotes + private/cook_log redaction)
 */
package com.local.recipebook.data.io

import com.local.recipebook.core.source.EgressPolicy
import com.local.recipebook.data.schema.Meal
import com.local.recipebook.data.schema.Recipe

object ShareSanitizer {
    fun sanitizeForShare(
        recipe: Recipe,
        includePublicNotes: Boolean = true
    ): Recipe = sanitizeForEgress(
        recipe = recipe,
        policy = EgressPolicy(
            includeNotes = includePublicNotes,
            redactPrivateNotes = true
        )
    )

    fun sanitizeForEgress(recipe: Recipe, policy: EgressPolicy): Recipe {
        val cleanNotes = if (!policy.includeNotes) {
            emptyList()
        } else if (policy.redactPrivateNotes) {
            recipe.notes.filter { !it.isPrivate && it.type != "cook_log" }
        } else {
            recipe.notes
        }
        return recipe.copy(notes = cleanNotes)
    }

    fun sanitizeMealForEgress(meal: Meal, policy: EgressPolicy): Meal =
        if (policy.includeNotes) meal else meal.copy(notes = "")
}