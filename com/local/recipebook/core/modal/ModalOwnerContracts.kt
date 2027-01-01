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
    SOURCE_SWITCHER_BADGE,
    ADD_SHELF_BUTTON,
    SHELF_TITLE_INPUT,
    SHELF_INCLUDE_INPUT,
    SHELF_SAVE_BUTTON,
    NEW_SHELF_ROW,
    SHELF_PINNED_SECTION,
    SHELF_EXCLUDE_INPUT,
    SHELF_SORT_ORDER,
    SHELF_FAVORITES_TOGGLE,
    NEW_SHELF_GEAR_BUTTON,
    RAIL_LAYERS_ICON,
    RAIL_SETTINGS_ICON,
    RAIL_SOUND_ICON,
    RAIL_UTILITY_ICON,
    RAIL_EXPORT_ICON,
    RAIL_CALENDAR_ICON,
    RAIL_CART_ICON,
    RAIL_IMPORT_ICON,
    SEARCH_ICON_BUTTON,
    SEARCH_INPUT_FIELD,
    PLANNER_TAB_PLAN,
    PLANNER_TAB_GROCERIES,
    PLANNER_TAB_SURPRISE,
    PLANNER_DATE_STRIP,
    DEVICES_SPOKEN_ALERTS,
    DEVICES_HANDS_FREE,
    DEVICES_CHIME_TEST,
    DEVICES_BLUETOOTH_PAIR,
    DEVICES_DIAGNOSTICS,
    DEVICES_PAIR_BUTTONS,
    DEVICES_AI_VOICE,
    DEVICES_WEBHOOK,
    DEVICES_TIMER_ALARM_SOUND,
    DEVICES_VOICE_PICKER,
    BULK_BAR_CONTAINER,
    BULK_BAR_ORGANIZE,
    BULK_BAR_FAVORITE,
    BULK_BAR_SHARE_GUESTS,
    BULK_BAR_RATE,
    BULK_BAR_EXPORT,
    BULK_BAR_DELETE,
    BULK_BAR_CLEAR,
    IMPORT_SET_AI_KEY,
    SETTINGS_STORAGE_CARD,
    SETTINGS_BACKUP_FOLDER_BTN,
    SETTINGS_GUEST_LOCATIONS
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
