/*
 * FILE MAP
 * - TourGesture: supported tutorial interactions (TAP, LONG_PRESS, SWIPE_LEFT/RIGHT/UP/DOWN, DRAG, OBSERVE)
 * - TourStep: declarative step definition with requiredAction, repeatCount, optional dryRunToast, and minAppVersion
 * - TourManifest: versioned bundle of steps (ONBOARDING vs WHATS_NEW)
 * - TourBrandingConfig: scrim opacity, spotlight padding/glow, card opacity, gesture hint visibility
 * - TourRegistry: central catalog — append new feature tours here per release
 */
package com.local.recipebook.core.tour

import com.local.recipebook.core.modal.TourTargetId
import kotlinx.serialization.Serializable

@Serializable
enum class TourKind {
    ONBOARDING,
    WHATS_NEW
}

@Serializable
enum class TourGesture(val label: String, val glyph: String) {
    OBSERVE("Watch", ""),
    TAP("Tap", ""),
    LONG_PRESS("Hold", ""),
    SWIPE_LEFT("Swipe left", ""),
    SWIPE_RIGHT("Swipe right", ""),
    SWIPE_UP("Swipe up", ""),
    SWIPE_DOWN("Swipe down", ""),
    DRAG("Drag", "")
}

@Serializable
data class TourBrandingConfig(
    val scrimOpacity: Float = 0.36f,
    val spotlightPaddingDp: Float = 12f,
    val spotlightCornerRadiusDp: Float = 20f,
    val spotlightAccentGlow: Boolean = true,
    val showGestureHintBadge: Boolean = true,
    val cardWatermarkEnabled: Boolean = true
)

@Serializable
data class TourStep(
    val id: String,
    val targetId: TourTargetId? = null,
    val requiredRouteOrModal: String? = null,
    val title: String,
    val body: String,
    val gesture: TourGesture = TourGesture.OBSERVE,
    val requiredRepetitions: Int = 1,
    val allowSkip: Boolean = true,
    val autoAdvanceOnGesture: Boolean = true,
    val dryRunToast: String? = null,
    val minAppVersion: Int = 1,
    val linkedTourId: String? = null,
    val linkedTourLabel: String? = null
)

@Serializable
data class TourManifest(
    val id: String,
    val version: Int,
    val kind: TourKind,
    val title: String,
    val summary: String,
    val category: String = "",
    val difficulty: String = "Basic",
    val keywords: List<String> = emptyList(),
    val steps: List<TourStep>
) {
    /**
     * Multi-token search across title, summary, category, difficulty, curated keywords,
     * and every step's title/body. Every whitespace-separated word must match somewhere.
     */
    fun matchesSearch(rawQuery: String): Boolean {
        val tokens = rawQuery.trim().lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (tokens.isEmpty()) return true
        val haystack = buildString {
            append(title).append(' ')
            append(summary).append(' ')
            append(category).append(' ')
            append(difficulty).append(' ')
            keywords.forEach { append(it).append(' ') }
            steps.forEach {
                append(it.title).append(' ')
                append(it.body).append(' ')
            }
        }.lowercase()
        return tokens.all { token -> haystack.contains(token) }
    }
}

object TourRegistry {
    const val ONBOARDING_ID = "onboarding_core"
    const val CREATE_SHELF_TOUR_ID = "create_custom_shelf"
    const val SIDE_RAIL_TOUR_ID = "side_rail_overview"
    const val SEARCH_TOKENS_TOUR_ID = "search_and_tokens"
    const val PLANNER_PLAN_TOUR_ID = "planner_7day_plan"
    const val PLANNER_GROCERIES_TOUR_ID = "planner_groceries"
    const val PLANNER_SURPRISE_TOUR_ID = "planner_surprise_me"
    const val SOUND_BASIC_TOUR_ID = "sound_alerts_basic"
    const val SPEAKERS_ADVANCED_TOUR_ID = "speakers_advanced"
    const val MULTI_SELECT_TOUR_ID = "multi_select_bulk_actions"
    const val AI_API_SETUP_TOUR_ID = "ai_api_setup"
    const val RETURN_TO_TOURS_HINT = "Revisit any walkthrough anytime from Settings → Guided Tours."

    val createCustomShelfTour = TourManifest(
        id = CREATE_SHELF_TOUR_ID,
        version = 1,
        kind = TourKind.ONBOARDING,
        title = "Custom Shelves",
        summary = "Learn how to create a smart shelf with live rules, pins, and sorting.",
        category = "Organizing",
        difficulty = "Basic",
        keywords = listOf("shelf", "shelves", "smart shelf", "folder", "rules", "pin", "exclude", "sort", "favorites", "filter", "wall", "collection"),
        steps = listOf(
            TourStep(
                id = "shelf_welcome",
                targetId = null,
                title = "Let's build a shelf",
                body = "Instead of locking recipes into rigid folders, shelves act like live windows into your library. A single recipe can appear on as many shelves as it fits—without duplicating anything. Let's make one together.",
                gesture = TourGesture.OBSERVE
            ),
            TourStep(
                id = "shelf_tap_add",
                targetId = TourTargetId.ADD_SHELF_BUTTON,
                title = "Start a new shelf",
                body = "Give this button a tap to open the shelf designer.",
                gesture = TourGesture.TAP,
                requiredRepetitions = 1
            ),
            TourStep(
                id = "shelf_enter_title",
                targetId = TourTargetId.SHELF_TITLE_INPUT,
                title = "Give it a name",
                body = "Let's call it Quick Weeknight so it's easy to spot when dinner rolls around.",
                gesture = TourGesture.OBSERVE
            ),
            TourStep(
                id = "shelf_pinned",
                targetId = TourTargetId.SHELF_PINNED_SECTION,
                title = "Pin favorites directly",
                body = "Want specific collections, meals, or individual recipes to always stay on this shelf regardless of rules? Pin them right here.",
                gesture = TourGesture.OBSERVE
            ),
            TourStep(
                id = "shelf_enter_rules",
                targetId = TourTargetId.SHELF_INCLUDE_INPUT,
                title = "Add a simple rule",
                body = "With #quick and \$chicken here, any recipe tagged quick or using chicken gathers itself automatically—now and for every recipe you add later.",
                gesture = TourGesture.OBSERVE
            ),
            TourStep(
                id = "shelf_exclude",
                targetId = TourTargetId.SHELF_EXCLUDE_INPUT,
                title = "Hide what doesn't fit",
                body = "Filter items out with exclusions—like \$peanuts or %oven—so a shelf stays focused on what you can actually cook tonight.",
                gesture = TourGesture.OBSERVE
            ),
            TourStep(
                id = "shelf_sort_favs",
                targetId = TourTargetId.SHELF_SORT_ORDER,
                title = "Sort & Favorites",
                body = "Pick how cards line up (Title, Top Rated, Fastest, or Newest) and toggle Favorites Only if you want just your proven hits.",
                gesture = TourGesture.OBSERVE
            ),
            TourStep(
                id = "shelf_tap_save",
                targetId = TourTargetId.SHELF_SAVE_BUTTON,
                title = "Tuck it onto your wall",
                body = "Give Create Shelf a tap and your new shelf will settle right onto the bookshelf.",
                gesture = TourGesture.TAP,
                requiredRepetitions = 1
            ),
            TourStep(
                id = "shelf_celebrate",
                targetId = TourTargetId.NEW_SHELF_GEAR_BUTTON,
                title = "There it is!",
                body = "Quick Weeknight is live and filled with matching recipes. Tap this gear anytime to reopen the designer and tweak its rules.",
                gesture = TourGesture.OBSERVE
            ),
            TourStep(
                id = "shelf_fade_out",
                targetId = TourTargetId.PULLOUT_ACTION_TAB,
                title = "Anytime you want a refresher",
                body = "Open this side rail and tap the Settings gear, then expand Guided Tours whenever you'd like to replay this walkthrough.",
                gesture = TourGesture.OBSERVE
            )
        )
    )

    val sideRailTour = TourManifest(
        id = SIDE_RAIL_TOUR_ID,
        version = 1,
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
                body = "The narrow tab on the right edge stays out of your way while you browse, but opens into your main toolkit for customizing the app, planning meals, and importing recipes.",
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
                body = "Customize your color theme, brand logo, wispy surface style, cover art, app updates, and replay any Guided Tour right here.",
                gesture = TourGesture.OBSERVE
            ),
            TourStep(
                id = "rail_sound",
                targetId = TourTargetId.RAIL_SOUND_ICON,
                title = "Kitchen Sound & Timers",
                body = "Jump straight to your active timers, chime volume, and connected kitchen speakers when you have something on the stove.",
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
                body = "Start a blank recipe, paste a web link, scan a cookbook page, or bring in a shared recipe bundle.",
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

    val onboardingCore = TourManifest(
        id = ONBOARDING_ID,
        version = 1,
        kind = TourKind.ONBOARDING,
        title = "Welcome to ouRecipes",
        summary = "An overview of smart shelves, workspace layers, the side rail, and private sharing.",
        category = "Getting Started",
        difficulty = "Basic",
        keywords = listOf("welcome", "intro", "overview", "onboarding", "start", "basics", "local", "privacy", "sharing", "export", "shelves", "rail"),
        steps = listOf(
            TourStep(
                id = "welcome_sandbox",
                targetId = null,
                title = "Welcome to your kitchen",
                body = "ouRecipes is a local-first recipe book built around your pace. Your recipes stay on your device, and you decide how much structure—from simple cards to full meal plans and macros—you want turned on.",
                gesture = TourGesture.OBSERVE
            ),
            TourStep(
                id = "rail_open",
                targetId = TourTargetId.PULLOUT_ACTION_TAB,
                title = "Your floating side rail",
                body = "Tap the chevron tab here to open the rail. Inside, you'll find Layers (to toggle features like Nutrition, Meal Planning, and Timers on or off), Settings (themes, brand style, and Guided Tours), your Grocery Cart, and quick Import.",
                gesture = TourGesture.TAP,
                requiredRepetitions = 1
            ),
            TourStep(
                id = "shelf_peek",
                targetId = TourTargetId.COURSE_PEEK_HEADER,
                title = "Smart shelves instead of folders",
                body = "Each row is a live shelf powered by simple rules—so matching recipes flow in automatically as your library grows. You can also pin favorites directly onto a shelf whenever you like. Go ahead and swipe left or right to peek through cards, or press and hold to select a few at once.",
                gesture = TourGesture.SWIPE_LEFT,
                requiredRepetitions = 1
            ),
            TourStep(
                id = "export_wall",
                targetId = TourTargetId.EXPORT_PROFILE_SHEET,
                title = "Private, local-first sharing",
                body = "When you export a recipe or cookbook PDF, your personal notes stay private unless you choose to include them, and your chosen brand skin comes along for the ride.",
                gesture = TourGesture.TAP,
                dryRunToast = "Preview only: export bundle stayed local."
            ),
            TourStep(
                id = "tour_done",
                targetId = null,
                title = "You're ready to cook",
                body = "Whenever you'd like to explore deeper—including the dedicated Side Rail and Custom Shelves walkthroughs—open the rail, tap Settings, and expand Guided Tours.",
                gesture = TourGesture.OBSERVE
            )
        )
    )


    val searchAndTokensTour = TourManifest(
        id = SEARCH_TOKENS_TOUR_ID,
        version = 1,
        kind = TourKind.ONBOARDING,
        title = "Search & Rule Tokens",
        summary = "Learn the prefix shortcuts (#, $, %, &, @) that power both search and smart shelves.",
        steps = listOf(
            TourStep(
                id = "tok_intro",
                targetId = null,
                title = "One language everywhere",
                body = "The exact same prefix shortcuts work in the top search bar and inside every smart shelf's Live Rules and Exclude fields.",
                gesture = TourGesture.OBSERVE
            ),
            TourStep(
                id = "tok_open_search",
                targetId = TourTargetId.SEARCH_ICON_BUTTON,
                title = "Open the search bar",
                body = "Tap the magnifying glass right here to open live library search.",
                gesture = TourGesture.TAP,
                requiredRepetitions = 1
            ),
            TourStep(
                id = "tok_hash",
                targetId = TourTargetId.SEARCH_INPUT_FIELD,
                title = "# Tags",
                body = "Start with # to filter by tag—like #quick or #weeknight. Try typing #quick right in the bar to watch matching recipes appear live.",
                gesture = TourGesture.OBSERVE
            ),
            TourStep(
                id = "tok_dollar",
                targetId = TourTargetId.SEARCH_INPUT_FIELD,
                title = "$ Ingredients",
                body = "Use $ to search by what's in your fridge or pantry—like \$chicken. Combine it with a tag (#quick, \$chicken) to narrow results fast.",
                gesture = TourGesture.OBSERVE
            ),
            TourStep(
                id = "tok_percent",
                targetId = TourTargetId.SEARCH_INPUT_FIELD,
                title = "% Equipment",
                body = "Use % for cookware or appliances—like %skillet or %oven. It's especially handy in a shelf's Hide (Exclude) field on hot days.",
                gesture = TourGesture.OBSERVE
            ),
            TourStep(
                id = "tok_amp_at",
                targetId = TourTargetId.SEARCH_INPUT_FIELD,
                title = "& Collections & @ Meals",
                body = "Use & to pull in an entire collection or cookbook, and @ to match recipes grouped inside a multi-course meal.",
                gesture = TourGesture.OBSERVE
            ),
            TourStep(
                id = "tok_done",
                targetId = null,
                title = "You're fluent in tokens",
                body = "Every shortcut you just tried works the same way inside Custom Shelves. Revisit this guide anytime from Settings → Guided Tours.",
                gesture = TourGesture.OBSERVE
            )
        )
    )


    val plannerPlanTour = TourManifest(
        id = PLANNER_PLAN_TOUR_ID,
        version = 1,
        kind = TourKind.ONBOARDING,
        title = "Meal Planner: 7-Day Plan",
        summary = "Schedule dinners, adjust servings inline, check daily macros, and export days to your calendar.",
        category = "Meal Planning",
        difficulty = "Basic",
        keywords = listOf("meal plan", "planner", "7 day", "week", "schedule", "dinner", "servings", "scale", "macros", "nutrition", "calendar", "export", "notes", "peek"),
        steps = listOf(
            TourStep(
                id = "pp_open_rail",
                targetId = TourTargetId.PULLOUT_ACTION_TAB,
                title = "Step 1: Open the side rail",
                body = "From the home screen, tap this chevron tab on the right edge to open your quick-action rail.",
                gesture = TourGesture.TAP,
                requiredRepetitions = 1
            ),
            TourStep(
                id = "pp_tap_calendar",
                targetId = TourTargetId.RAIL_CALENDAR_ICON,
                title = "Step 2: Tap the Calendar icon",
                body = "Tap the Calendar icon right here to open your 7-Day Meal Planner.",
                gesture = TourGesture.TAP,
                requiredRepetitions = 1
            ),
            TourStep(
                id = "pp_date_strip",
                targetId = TourTargetId.PLANNER_DATE_STRIP,
                title = "Switch weeks anytime",
                body = "Use the calendar strip at the top to jump between this week and future weeks. It stays visible across all three tabs so you never lose your place.",
                gesture = TourGesture.OBSERVE
            ),
            TourStep(
                id = "pp_tab",
                targetId = TourTargetId.PLANNER_TAB_PLAN,
                title = "The 7-Day Plan tab",
                body = "Each day shows its scheduled meals and recipes, plus a Day Nutrition Strip summarizing calories and macros when the Nutrition layer is enabled.",
                gesture = TourGesture.OBSERVE
            ),
            TourStep(
                id = "pp_servings",
                targetId = TourTargetId.PLANNER_TAB_PLAN,
                title = "Adjust servings inline",
                body = "Inside any course row, tap the servings pill (like 6 srv) to flip it into an inline [- 6 +] stepper. Scaling here automatically updates that day's ingredient amounts in Groceries.",
                gesture = TourGesture.OBSERVE
            ),
            TourStep(
                id = "pp_peek_notes",
                targetId = TourTargetId.PLANNER_TAB_PLAN,
                title = "Quick-peek & notes",
                body = "Tap a recipe title to peek at its procedure right inside the planner, use the open icon to launch full cooking mode, or read always-visible notes without leaving the schedule.",
                gesture = TourGesture.OBSERVE
            ),
            TourStep(
                id = "pp_calendar_export",
                targetId = TourTargetId.PLANNER_TAB_PLAN,
                title = "Send a day to your calendar",
                body = "Each day includes a calendar export icon to add your ready-time and meal details straight to your device calendar—respecting your privacy toggles.",
                gesture = TourGesture.OBSERVE,
                dryRunToast = "Preview only: no calendar event was written."
            ),
            TourStep(
                id = "pp_done",
                targetId = null,
                title = "Plan at your pace",
                body = "Up next, try the Groceries or Surprise Me walkthroughs in Settings → Guided Tours whenever you're ready.",
                gesture = TourGesture.OBSERVE
            )
        )
    )

    val plannerGroceriesTour = TourManifest(
        id = PLANNER_GROCERIES_TOUR_ID,
        version = 1,
        kind = TourKind.ONBOARDING,
        title = "Meal Planner: Groceries & Running List",
        summary = "Filter shopping lists by day, mix in persistent Running List items, and share via Copy, QR, or Share.",
        category = "Meal Planning",
        difficulty = "Basic",
        keywords = listOf("groceries", "grocery", "shopping", "list", "cart", "running list", "store", "aisle", "copy", "qr", "qr code", "share", "days", "filter"),
        steps = listOf(
            TourStep(
                id = "pg_open_rail",
                targetId = TourTargetId.PULLOUT_ACTION_TAB,
                title = "Step 1: Open the side rail",
                body = "From the home screen, tap this chevron tab on the right edge to open your quick-action rail.",
                gesture = TourGesture.TAP,
                requiredRepetitions = 1
            ),
            TourStep(
                id = "pg_tap_cart",
                targetId = TourTargetId.RAIL_CART_ICON,
                title = "Step 2: Tap the Cart icon",
                body = "Tap the Shopping Cart icon to jump straight to your aisle-grouped Groceries & Running List.",
                gesture = TourGesture.TAP,
                requiredRepetitions = 1
            ),
            TourStep(
                id = "pg_tab",
                targetId = TourTargetId.PLANNER_TAB_GROCERIES,
                title = "The Groceries tab",
                body = "The count next to Groceries updates live as you add, remove, or scale meals on your plan.",
                gesture = TourGesture.OBSERVE
            ),
            TourStep(
                id = "pg_scope",
                targetId = TourTargetId.PLANNER_TAB_GROCERIES,
                title = "Filter by specific days",
                body = "At the top of Groceries, tap day chips to shop for just tonight and tomorrow—or leave them unselected to see the full 7-day range.",
                gesture = TourGesture.OBSERVE
            ),
            TourStep(
                id = "pg_running_list",
                targetId = TourTargetId.PLANNER_TAB_GROCERIES,
                title = "Your persistent Running List",
                body = "Need milk, coffee, or paper towels that aren't tied to a recipe? Add them to your Running List. Toggle it on to fold those items straight into your aisle checklist. (The side-rail Cart icon jumps straight here.)",
                gesture = TourGesture.OBSERVE
            ),
            TourStep(
                id = "pg_share",
                targetId = TourTargetId.PLANNER_TAB_GROCERIES,
                title = "Copy, QR Code, or Share",
                body = "Check items off as you shop, or use the action row to Copy plain text, generate a scannable QR code for a partner's phone, or Share via any app.",
                gesture = TourGesture.OBSERVE,
                dryRunToast = "Preview only: grocery list stayed local."
            ),
            TourStep(
                id = "pg_done",
                targetId = null,
                title = "Ready for the store",
                body = "Revisit this walkthrough anytime from Settings → Guided Tours.",
                gesture = TourGesture.OBSERVE
            )
        )
    )

    val plannerSurpriseTour = TourManifest(
        id = PLANNER_SURPRISE_TOUR_ID,
        version = 1,
        kind = TourKind.ONBOARDING,
        title = "Meal Planner: Surprise Me",
        summary = "Break out of dinner ruts with weighted random picks filtered by time, favorites, and ratings.",
        category = "Meal Planning",
        difficulty = "Basic",
        keywords = listOf("surprise", "random", "pick", "decide", "dinner", "mood", "rating", "favorites", "time", "quick", "ideas", "meal plan", "planner"),
        steps = listOf(
            TourStep(
                id = "ps_open_rail",
                targetId = TourTargetId.PULLOUT_ACTION_TAB,
                title = "Step 1: Open the side rail",
                body = "From the home screen, tap this chevron tab on the right edge to open your quick-action rail.",
                gesture = TourGesture.TAP,
                requiredRepetitions = 1
            ),
            TourStep(
                id = "ps_tap_calendar",
                targetId = TourTargetId.RAIL_CALENDAR_ICON,
                title = "Step 2: Open the Meal Planner",
                body = "Tap the Calendar icon to open the planner, then we'll switch over to Surprise Me.",
                gesture = TourGesture.TAP,
                requiredRepetitions = 1
            ),
            TourStep(
                id = "ps_tap_surprise_tab",
                targetId = TourTargetId.PLANNER_TAB_SURPRISE,
                title = "Step 3: Switch to Surprise Me",
                body = "Tap the Surprise Me tab right here to open the weighted meal roulette.",
                gesture = TourGesture.TAP,
                requiredRepetitions = 1
            ),
            TourStep(
                id = "ps_filters",
                targetId = TourTargetId.PLANNER_TAB_SURPRISE,
                title = "Dial in your mood",
                body = "Filter spins by max cooking time, favorites, or star ratings so a Tuesday-night spin stays realistic for a busy evening.",
                gesture = TourGesture.OBSERVE
            ),
            TourStep(
                id = "ps_add_day",
                targetId = TourTargetId.PLANNER_TAB_SURPRISE,
                title = "Drop it right onto a day",
                body = "Like what came up? Tap to assign it directly to any day on your 7-Day Plan—and its ingredients immediately join your Grocery List.",
                gesture = TourGesture.OBSERVE
            ),
            TourStep(
                id = "ps_done",
                targetId = null,
                title = "Dinner decided",
                body = "You can replay any Meal Planner walkthrough from Settings → Guided Tours.",
                gesture = TourGesture.OBSERVE
            )
        )
    )


    val soundBasicTour = TourManifest(
        id = SOUND_BASIC_TOUR_ID,
        version = 1,
        kind = TourKind.ONBOARDING,
        title = "Timers & Voice Alerts (Basic)",
        summary = "Open the sound dialog from the rail, customize timer alarm sounds and voices, toggle spoken alerts, and understand hands-free mic privacy.",
        category = "Voice & Timers",
        difficulty = "Basic",
        keywords = listOf("timer", "timers", "alarm", "chime", "sound", "voice", "tts", "spoken", "alerts", "hands free", "mic", "microphone", "privacy", "stove"),
        steps = listOf(
            TourStep(
                id = "snd_open_rail",
                targetId = TourTargetId.PULLOUT_ACTION_TAB,
                title = "Step 1: Open the side rail",
                body = "From the home screen, tap this chevron tab on the right edge to open your quick-action rail.",
                gesture = TourGesture.TAP,
                requiredRepetitions = 1
            ),
            TourStep(
                id = "snd_tap_icon",
                targetId = TourTargetId.RAIL_SOUND_ICON,
                title = "Step 2: Open Timers & Voice Alerts",
                body = "Tap the speaker icon right here to open your sound, timers, and kitchen alerts dialog.",
                gesture = TourGesture.TAP,
                requiredRepetitions = 1
            ),
            TourStep(
                id = "snd_alarm_sound",
                targetId = TourTargetId.DEVICES_TIMER_ALARM_SOUND,
                title = "Timer Alarm Sound & Spoken ID",
                body = "Choose how timers announce themselves—Double Chime or Urgent Ring—paired with the spoken timer name. Toggle Repeat spoken timer name twice if your kitchen is noisy.",
                gesture = TourGesture.OBSERVE
            ),
            TourStep(
                id = "snd_voice_picker",
                targetId = TourTargetId.DEVICES_VOICE_PICKER,
                title = "Device Voice (Local & Network)",
                body = "Pick which built-in Android voice reads recipes, step instructions, and timer alerts aloud. Tap Test Voice anytime to preview how it sounds before you start cooking.",
                gesture = TourGesture.OBSERVE
            ),
            TourStep(
                id = "snd_spoken_alerts",
                targetId = TourTargetId.DEVICES_SPOKEN_ALERTS,
                title = "Spoken Kitchen Alerts",
                body = "When enabled, ouRecipes reads timer completions and step prompts aloud so you don't have to touch your phone with messy hands.",
                gesture = TourGesture.OBSERVE
            ),
            TourStep(
                id = "snd_hands_free",
                targetId = TourTargetId.DEVICES_HANDS_FREE,
                title = "Hands-Free Mode & Mic Privacy",
                body = "Hands-Free Mode listens using an on-device offline speech model right inside ouRecipes—so your voice commands are processed locally on your phone instead of being streamed to a cloud server. Audio is only used in real time to recognize kitchen commands (like pausing timers or advancing steps) and is never recorded, saved to disk, or attached to your recipes. You can toggle the microphone off right here anytime, and Android will always show its mic indicator while it's active.",
                gesture = TourGesture.OBSERVE
            ),
            TourStep(
                id = "snd_chime",
                targetId = TourTargetId.DEVICES_CHIME_TEST,
                title = "Preview your chime",
                body = "Tap Chime anytime to test how loud and clear your alert sound is before you start cooking.",
                gesture = TourGesture.OBSERVE,
                dryRunToast = "Preview only: test chime stayed muted."
            ),
            TourStep(
                id = "snd_done",
                targetId = null,
                title = "You're set for the stove",
                body = "Ready to pair Bluetooth or smart speakers? Jump straight into the advanced speaker walkthrough below.",
                gesture = TourGesture.OBSERVE,
                linkedTourId = SPEAKERS_ADVANCED_TOUR_ID,
                linkedTourLabel = "Advanced Speakers →"
            )
        )
    )

    val speakersAdvancedTour = TourManifest(
        id = SPEAKERS_ADVANCED_TOUR_ID,
        version = 1,
        kind = TourKind.ONBOARDING,
        title = "Speakers, AI Voice & Webhooks (Advanced)",
        summary = "Pair Wi-Fi or Bluetooth speakers, configure Cloud AI TTS voices, and wire up smart home webhooks.",
        category = "Voice & Timers",
        difficulty = "Advanced",
        keywords = listOf("speaker", "speakers", "bluetooth", "wifi", "wi-fi", "cast", "pairing", "latency", "cloud", "ai voice", "tts", "webhook", "webhooks", "smart home", "home assistant"),
        steps = listOf(
            TourStep(
                id = "spk_open_rail",
                targetId = TourTargetId.PULLOUT_ACTION_TAB,
                title = "Step 1: Open the side rail",
                body = "From the home screen, tap this chevron tab on the right edge to open your quick-action rail.",
                gesture = TourGesture.TAP,
                requiredRepetitions = 1
            ),
            TourStep(
                id = "spk_tap_icon",
                targetId = TourTargetId.RAIL_SOUND_ICON,
                title = "Step 2: Open Timers & Voice Alerts",
                body = "Tap the speaker icon to open your sound, speaker pairing, and automation controls.",
                gesture = TourGesture.TAP,
                requiredRepetitions = 1
            ),
            TourStep(
                id = "spk_routing",
                targetId = TourTargetId.DEVICES_PAIR_BUTTONS,
                title = "Pair Wi-Fi or Bluetooth speakers",
                body = "Use Pair Wi-Fi to cast alerts to smart speakers on your home network, or Pair BT for Bluetooth speakers. Once connected, spoken alerts and timer chimes route straight there.",
                gesture = TourGesture.OBSERVE
            ),
            TourStep(
                id = "spk_chime_test",
                targetId = TourTargetId.DEVICES_CHIME_TEST,
                title = "Verify speaker latency",
                body = "After pairing a speaker, tap Chime to make sure it wakes up quickly and volume levels are balanced before you start cooking.",
                gesture = TourGesture.OBSERVE,
                dryRunToast = "Preview only: no external speaker broadcast sent."
            ),
            TourStep(
                id = "spk_ai_voice",
                targetId = TourTargetId.DEVICES_AI_VOICE,
                title = "Cloud AI TTS (optional)",
                body = "Want a more natural spoken voice? Connect any OpenAI-compatible /v1/audio/speech endpoint (like Kokoro or Bland), pick your model and voice, and tap Test AI Voice. If you're offline, ouRecipes automatically falls back to your phone's built-in voice.",
                gesture = TourGesture.OBSERVE,
                dryRunToast = "Preview only: no cloud TTS request sent."
            ),
            TourStep(
                id = "spk_webhook",
                targetId = TourTargetId.DEVICES_WEBHOOK,
                title = "Smart Home Webhooks",
                body = "Paste a webhook URL from Home Assistant, IFTTT, Zapier, Node-RED, or ntfy.sh to automatically POST a JSON event whenever a timer finishes—great for flashing kitchen lights or sending alerts.",
                gesture = TourGesture.OBSERVE,
                dryRunToast = "Preview only: no webhook request sent."
            ),
            TourStep(
                id = "spk_done",
                targetId = null,
                title = "Speaker setup dialed in",
                body = "You can revisit both Sound & Speaker walkthroughs anytime from Settings → Guided Tours.",
                gesture = TourGesture.OBSERVE
            )
        )
    )


    val multiSelectTour = TourManifest(
        id = MULTI_SELECT_TOUR_ID,
        version = 1,
        kind = TourKind.ONBOARDING,
        title = "Multi-Select & Bulk Editing",
        summary = "Select multiple recipes at once to move them into collections, update tags, add to meals, favorite, rate, or delete in bulk.",
        category = "Organizing",
        difficulty = "Basic",
        keywords = listOf("multi select", "multi-select", "bulk", "batch", "edit", "delete", "favorite", "rate", "stars", "move", "organize", "collections", "tags", "meals", "long press"),
        steps = listOf(
            TourStep(
                id = "ms_intro",
                targetId = TourTargetId.COURSE_PEEK_HEADER,
                title = "Select multiple recipes at once",
                body = "From the home screen, press and hold any recipe card on a shelf (or in List view) to enter Multi-Select mode. While active, tap additional cards to add or remove them from your selection.",
                gesture = TourGesture.LONG_PRESS,
                requiredRepetitions = 1
            ),
            TourStep(
                id = "ms_bar",
                targetId = TourTargetId.BULK_BAR_CONTAINER,
                title = "Your Bulk Selection Bar",
                body = "As soon as one or more recipes or meals are selected, this floating bar appears at the bottom showing your selected count and every bulk action you can run.",
                gesture = TourGesture.OBSERVE
            ),
            TourStep(
                id = "ms_organize",
                targetId = TourTargetId.BULK_BAR_ORGANIZE,
                title = "Organize collections, tags & meals",
                body = "Tap the label icon to add or remove the selected items from Collections (cookbooks), #tags, or multi-course Meals—all in one place. Because smart shelves update automatically from rules, changing tags here refreshes matching shelves immediately.",
                gesture = TourGesture.OBSERVE
            ),
            TourStep(
                id = "ms_favorite",
                targetId = TourTargetId.BULK_BAR_FAVORITE,
                title = "Bulk Favorite",
                body = "Tap the heart icon to mark or unmark all selected items as favorites in a single tap. (Shown whenever the Ratings & Favorites layer is enabled.)",
                gesture = TourGesture.OBSERVE
            ),
            TourStep(
                id = "ms_rate",
                targetId = TourTargetId.BULK_BAR_RATE,
                title = "Bulk Rate (1–5 Stars)",
                body = "Tap the star icon to apply the same star rating across every selected recipe at once—handy after a dinner party or meal-prep weekend.",
                gesture = TourGesture.OBSERVE
            ),
            TourStep(
                id = "ms_delete",
                targetId = TourTargetId.BULK_BAR_DELETE,
                title = "Delete selected items",
                body = "Tap the trash icon to remove selected items from your library. ouRecipes will always ask you to confirm before deleting anything.",
                gesture = TourGesture.OBSERVE,
                dryRunToast = "Preview only: nothing was deleted."
            ),
            TourStep(
                id = "ms_clear",
                targetId = TourTargetId.BULK_BAR_CLEAR,
                title = "Exit Multi-Select anytime",
                body = "Tap the X icon on the left of the bar (or press Android Back) to clear your selection and return to normal browsing.",
                gesture = TourGesture.OBSERVE
            ),
            TourStep(
                id = "ms_done",
                targetId = null,
                title = "Bulk organizing mastered",
                body = "That's everything in Multi-Select mode. Pair it with Custom Shelves and Search Tokens to keep even large libraries effortless.",
                gesture = TourGesture.OBSERVE
            )
        )
    )


    val aiApiSetupTour = TourManifest(
        id = AI_API_SETUP_TOUR_ID,
        version = 1,
        kind = TourKind.ONBOARDING,
        title = "Recipe Scanning & Privacy (API Key)",
        summary = "An honest, plain-English guide to why an optional AI key makes scanning work well, how your privacy is protected, and where to paste your key in.",
        category = "Import & Privacy",
        difficulty = "Basic",
        keywords = listOf("api", "api key", "key", "gemini", "google ai studio", "scan", "scanning", "ocr", "photo", "camera", "import", "add", "privacy", "local", "free tier", "paid", "bill", "paste", "cookbook"),
        steps = listOf(
            TourStep(
                id = "ai_open_rail",
                targetId = TourTargetId.PULLOUT_ACTION_TAB,
                title = "Step 1: Open the side rail",
                body = "From the home screen, tap this chevron tab on the right edge to open your quick-action rail.",
                gesture = TourGesture.TAP,
                requiredRepetitions = 1
            ),
            TourStep(
                id = "ai_tap_add",
                targetId = TourTargetId.RAIL_IMPORT_ICON,
                title = "Step 2: Where Add & Import lives",
                body = "Here is the plus (+) button on your side rail. Whenever you want to scan a recipe card, import a cookbook, or connect your AI key, this is where you start.",
                gesture = TourGesture.TAP
            ),
            TourStep(
                id = "ai_set_key_link",
                targetId = TourTargetId.IMPORT_SET_AI_KEY,
                title = "Step 3: Where to enter your AI key",
                body = "Right here in the top-right corner of Add to ouRecipes is Set AI Key. After this guide ends, this is the exact button you'll tap to paste your key in. Tap Next to read how scanning and privacy work.",
                gesture = TourGesture.TAP
            ),
            TourStep(
                id = "ai_why_needed",
                targetId = null,
                title = "An honest note about scanning",
                body = "Your phone has basic built-in text scanning, and it works okay on crisp, printed pages. On cursive handwriting, faded ink, stained recipe cards, or two-column cookbooks, however, it struggles badly. Connecting an optional AI Vision key is what turns photo scanning from a messy rough draft into something that reads family recipe cards cleanly.",
                gesture = TourGesture.OBSERVE
            ),
            TourStep(
                id = "ai_your_agreement",
                targetId = null,
                title = "Your key, your agreement",
                body = "An optional API key is a direct agreement between you and the AI provider you choose (such as Google Gemini). It is never billed through ouRecipes, never shared with us, and never routed through any server operated by ouRecipes. You're simply connecting your own copy of the app to an account you control.",
                gesture = TourGesture.OBSERVE
            ),
            TourStep(
                id = "ai_privacy_promise",
                targetId = null,
                title = "What happens to your family recipes?",
                body = "When you scan a photo with AI enabled, that image travels directly from your phone to your chosen provider—never to ouRecipes. The app does not keep a copy of the image, does not datamine your recipes, and never sells or brokers your information. The only thing stored is the finished recipe you review and approve, saved privately on your device.",
                gesture = TourGesture.OBSERVE
            ),
            TourStep(
                id = "ai_privacy_dial",
                targetId = null,
                title = "Privacy on your terms",
                body = "If you ever prefer that no images leave your phone—even to your own AI account—simply leave the API key blank. Manual entry, built-in text scanning, search, meal planning, and cooking mode all continue to work offline with no key required.",
                gesture = TourGesture.OBSERVE
            ),
            TourStep(
                id = "ai_how_to_get_key",
                targetId = TourTargetId.IMPORT_SET_AI_KEY,
                title = "How to grab your key (outside the app)",
                body = "Because this walkthrough can't spotlight your web browser, here are the 4 quick steps when you're ready:\n1. Open your browser and visit Google AI Studio (aistudio.google.com).\n2. Sign in with your own Google account.\n3. Tap 'Get API key' and create a new key.\n4. Tap 'Copy' so the key is on your clipboard.",
                gesture = TourGesture.OBSERVE
            ),
            TourStep(
                id = "ai_where_to_paste",
                targetId = TourTargetId.IMPORT_SET_AI_KEY,
                title = "Where to paste it back here",
                body = "Once the key is copied:\n1. Come back to ouRecipes.\n2. Pull open the side rail on the right edge.\n3. Tap the plus (+) Add button.\n4. Tap Set AI Key in the top-right corner and paste it in.\nIt stays stored privately on your device and is only used when you choose to scan a recipe with AI.",
                gesture = TourGesture.OBSERVE
            ),
            TourStep(
                id = "ai_google_controls",
                targetId = null,
                title = "What Google stores & how to control it",
                body = "Because your API key belongs to your own Google account, how your scans are handled depends on your Google AI Studio tier:\n• Free tier: Google may temporarily log prompts and use them to improve its models.\n• Paid billing tier: Prompts are not used to train Google's models.\n\nNote that API scans do not appear in a browsable history list you can click and delete later. Clearing the key in ouRecipes stops future scans immediately, and deleting it in Google AI Studio (aistudio.google.com) revokes access at the source.",
                gesture = TourGesture.OBSERVE
            ),
            TourStep(
                id = "ai_done",
                targetId = TourTargetId.IMPORT_SET_AI_KEY,
                title = "You're in complete control",
                body = "Take your time—there's no rush and no requirement to add a key right away. Whenever you're ready, open the side rail, tap +, and hit Set AI Key.",
                gesture = TourGesture.OBSERVE
            )
        )
    )

    val allManifests: List<TourManifest> = listOf(
        onboardingCore,
        sideRailTour,
        createCustomShelfTour,
        searchAndTokensTour,
        plannerPlanTour,
        plannerGroceriesTour,
        plannerSurpriseTour,
        soundBasicTour,
        speakersAdvancedTour,
        multiSelectTour,
        aiApiSetupTour
    )

    fun findById(id: String): TourManifest? = allManifests.firstOrNull { it.id == id }
}
