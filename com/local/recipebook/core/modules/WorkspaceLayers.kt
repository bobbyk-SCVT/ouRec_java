/*
 * ARCH CONTRACT — WorkspaceLayers
 * Role: Foundational feature-gating contract letting users completely hide optional app pillars without deleting data.
 * Owns: Serializable layer toggle flags and safe default values for all optional subsystems.
 * Does NOT own: Persistence (LocalRecipeStore) or UI rendering (AppNavigation / individual screens).
 * Depends on: kotlinx.serialization.Serializable
 * Invariant: All new flags MUST be additive with default `true` (Rule 3D) so upgrades never hide existing features.
 */
package com.local.recipebook.core.modules

import kotlinx.serialization.Serializable

@Serializable
data class WorkspaceLayers(
    val nutritionEnabled: Boolean = true,
    val mealPlannerEnabled: Boolean = true,
    val utilityDrawerEnabled: Boolean = true,
    val connectedKitchenEnabled: Boolean = true,
    val ratingsEnabled: Boolean = true,
    val householdEnabled: Boolean = true,
    val multiCookEnabled: Boolean = true
) {
    companion object {
        /**
         * Returns a copy with all layers enabled — used temporarily inside Guided Tour sandboxes
         * so walkthroughs never point at missing rail icons or hidden controls.
         */
        fun allEnabled(): WorkspaceLayers = WorkspaceLayers(
            nutritionEnabled = true,
            mealPlannerEnabled = true,
            utilityDrawerEnabled = true,
            connectedKitchenEnabled = true,
            ratingsEnabled = true,
            householdEnabled = true,
            multiCookEnabled = true
        )
    }
}
