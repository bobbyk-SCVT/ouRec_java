/*
 * FILE MAP
 * - TourTargetId: semantic spotlight anchors (no hardcoded pixel math)
 * - ReturnTarget: explicit post-handoff/dismissal destination
 * - ModalEntry & ModalOwnerState: single fixed-dialog owner + rotation/recall hooks
 */
package com.local.recipebook.core.modal

import kotlinx.serialization.Serializable

@Serializable
enum class TourTargetId {
    PULLOUT_ACTION_TAB,
    EXPORT_PROFILE_SHEET,
    QR_SHARE_ACTION,
    INCLUDE_NOTES_TOGGLE,
    STAGING_CONFLICT_BAR,
    COURSE_PEEK_HEADER,
    SOURCE_SWITCHER_BADGE
}

@Serializable
sealed interface ReturnTarget {
    @Serializable
    data object Library : ReturnTarget

    @Serializable
    data object MealPlanner : ReturnTarget

    @Serializable
    data class RecipeCooking(val recipeId: String) : ReturnTarget

    @Serializable
    data class MealCooking(val mealId: String) : ReturnTarget

    @Serializable
    data class Modal(val key: String) : ReturnTarget
}

@Serializable
data class ModalEntry(
    val key: String,
    val returnTarget: ReturnTarget = ReturnTarget.Library,
    val hasUnsavedDraft: Boolean = false,
    val sandboxPreviewOnly: Boolean = false
)

@Serializable
data class ModalOwnerState(
    val activeModal: ModalEntry? = null,
    val pendingDiscardFor: ModalEntry? = null,
    val tourStepTarget: TourTargetId? = null,
    val anchorFractionY: Float = 0.33f // 1/3 viewport focal-band default
)