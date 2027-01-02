package com.local.recipebook.core.tour.tours

import com.local.recipebook.core.modal.TourTargetId
import com.local.recipebook.core.tour.TourGesture
import com.local.recipebook.core.tour.TourKind
import com.local.recipebook.core.tour.TourManifest
import com.local.recipebook.core.tour.TourRegistry
import com.local.recipebook.core.tour.TourStep

val sideRailTour = TourManifest(
    id = TourRegistry.SIDE_RAIL_TOUR_ID,
    version = 4,
    kind = TourKind.ONBOARDING,
    title = "The Side Rail & Layers",
    summary = "A guided look at every tool tucked into the floating right-edge rail.",
    category = "Getting Started",
    difficulty = "Basic",
    keywords = listOf("rail", "side rail", "chevron", "floating", "layers", "utility drawer", "settings", "sound", "calendar", "cart", "import", "add", "menu", "tools"),
    steps = listOf(
        TourStep(
            id = "rail_intro",
            targetId = null,
            title = "Your floating kitchen rail",
            body = "The narrow tab on the right edge stays out of your way while you browse. The + button stays right on top for quick recipe adds, and the chevron opens your full toolkit.",
            gesture = TourGesture.OBSERVE
        ),
        TourStep(
            id = "rail_open",
            targetId = TourTargetId.PULLOUT_ACTION_TAB,
            title = "Open the rail",
            body = "Tap the chevron tab right here to slide the rail open and keep it in view while we walk through each icon.",
            gesture = TourGesture.TAP,
            requiredRepetitions = 1
        ),
        TourStep(
            id = "rail_layers",
            targetId = TourTargetId.RAIL_LAYERS_ICON,
            title = "Layers",
            body = "Layers let you turn major workspace features on or off—like Nutrition & Macros, the Weekly Meal Planner, Connected Timers, or Star Ratings—so the app stays as simple or as rich as you want.",
            gesture = TourGesture.OBSERVE
        ),
        TourStep(
            id = "rail_settings",
            targetId = TourTargetId.RAIL_SETTINGS_ICON,
            title = "Settings & Guided Tours",
            body = "Customize your color theme, brand logo, wispy surface style, cover art, Storage, backup & profile, app updates, and replay any Guided Tour right here.",
            gesture = TourGesture.OBSERVE
        ),
        TourStep(
            id = "rail_sound",
            targetId = TourTargetId.RAIL_SOUND_ICON,
            title = "Kitchen Sound & Timers",
            body = "Jump straight to your active timers, household kitchen timers, alert routing, chime volume, and connected speakers when you have something on the stove.",
            gesture = TourGesture.OBSERVE
        ),
        TourStep(
            id = "rail_utility",
            targetId = TourTargetId.RAIL_UTILITY_ICON,
            title = "Utility Drawer",
            body = "Quick conversions, ingredient substitutions, and handy kitchen math without ever leaving the recipe you're looking at.",
            gesture = TourGesture.OBSERVE
        ),
        TourStep(
            id = "rail_calendar",
            targetId = TourTargetId.RAIL_CALENDAR_ICON,
            title = "Meal Planner",
            body = "Schedule recipes and full multi-course meals onto your week so you always know what's coming up.",
            gesture = TourGesture.OBSERVE
        ),
        TourStep(
            id = "rail_cart",
            targetId = TourTargetId.RAIL_CART_ICON,
            title = "Grocery List",
            body = "Auto-generated from your planned meals and grouped by aisle so shopping takes less time. Tapping this cart icon also brings you straight to the dialog to add an item to your running grocery list.",
            gesture = TourGesture.OBSERVE
        ),
        TourStep(
            id = "rail_import",
            targetId = TourTargetId.RAIL_IMPORT_ICON,
            title = "Add & Import (+)",
            body = "Always visible right above the chevron—tap + anytime to start a blank recipe, paste a web link, scan a cookbook page, or bring in a shared bundle.",
            gesture = TourGesture.OBSERVE
        ),
        TourStep(
            id = "rail_done",
            targetId = null,
            title = "You know the rail",
            body = "Tap anywhere outside the rail to tuck it away. You can revisit this tour anytime from Settings → Guided Tours.",
            gesture = TourGesture.OBSERVE
        )
    )
)
