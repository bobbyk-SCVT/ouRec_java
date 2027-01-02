package com.local.recipebook.core.tour.tours

import com.local.recipebook.core.modal.TourTargetId
import com.local.recipebook.core.tour.TourGesture
import com.local.recipebook.core.tour.TourKind
import com.local.recipebook.core.tour.TourManifest
import com.local.recipebook.core.tour.TourRegistry
import com.local.recipebook.core.tour.TourStep

val soundBasicTour = TourManifest(
    id = TourRegistry.SOUND_BASIC_TOUR_ID,
    version = 4,
    kind = TourKind.ONBOARDING,
    title = "First-Run Voice & Sound Setup",
    summary = "Pick a natural voice from the All carousel and customize your timer alerts before starting the other guided tours.",
    category = "Getting Started",
    difficulty = "Basic",
    keywords = listOf("voice", "tts", "sound", "network", "timer", "timers", "alarm", "chime", "spoken", "alerts", "setup", "first run", "hands free", "mic", "privacy"),
    steps = listOf(
        TourStep(
            id = "snd_open_rail",
            targetId = TourTargetId.PULLOUT_ACTION_TAB,
            title = "Step 1: Let's set your voice first",
            body = "Before we explore the app, let's pick a voice you'll enjoy hearing across every tour and cooking timer. Tap this chevron tab on the right edge to open your quick-action rail.",
            gesture = TourGesture.TAP,
            requiredRepetitions = 1
        ),
        TourStep(
            id = "snd_tap_icon",
            targetId = TourTargetId.RAIL_SOUND_ICON,
            title = "Step 2: Open Voice & Sound",
            body = "Tap the speaker icon to jump straight to your voice picker and kitchen alert settings.",
            gesture = TourGesture.TAP,
            requiredRepetitions = 1
        ),
        TourStep(
            id = "snd_spoken_alerts",
            targetId = TourTargetId.DEVICES_SPOKEN_ALERTS,
            title = "Spoken Kitchen Alerts",
            body = "When enabled, ouRecipes reads timer completions and step prompts aloud so you don't have to touch your phone with messy hands. Use Alert routing (This device, Lead device only, or All devices) and the dimmed Kitchen timers (household) strip to decide which timers ring here.",
            gesture = TourGesture.OBSERVE
        ),
        TourStep(
            id = "snd_voice_picker",
            targetId = TourTargetId.DEVICES_VOICE_PICKER,
            title = "Pick your tour & kitchen voice",
            body = "Swipe through the All voice carousel and tap any card to hear it right away. You can filter by Expressive, Offline, or Classic anytime, and use the mute button to stop speech. Take your time—tap Next when you've found your favorite.",
            gesture = TourGesture.OBSERVE
        ),
        TourStep(
            id = "snd_alarm_sound",
            targetId = TourTargetId.DEVICES_TIMER_ALARM_SOUND,
            title = "Timer Alarm Sound & Spoken ID",
            body = "Choose how timers announce themselves—Double Chime or Urgent Ring—paired with the spoken timer name. Toggle Repeat spoken timer name twice if your kitchen is noisy.",
            gesture = TourGesture.OBSERVE
        ),
        TourStep(
            id = "snd_hands_free",
            targetId = TourTargetId.DEVICES_HANDS_FREE,
            title = "Hands-Free Mode & Mic Privacy",
            body = "Hands-Free Mode listens using an on-device offline speech model right inside ouRecipes—so your voice commands are processed locally on your phone instead of being streamed to a cloud server. Audio is never recorded or saved.",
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
            title = "Voice locked in!",
            body = "Your voice is configured for the rest of the guided tours. Jump into the Welcome tour next to explore smart shelves, the side rail, and private sharing.",
            gesture = TourGesture.OBSERVE,
            linkedTourId = TourRegistry.ONBOARDING_ID,
            linkedTourLabel = "Start Welcome Tour →"
        )
    )
)
