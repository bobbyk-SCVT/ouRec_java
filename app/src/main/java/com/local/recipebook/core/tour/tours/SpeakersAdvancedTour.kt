package com.local.recipebook.core.tour.tours

import com.local.recipebook.core.modal.TourTargetId
import com.local.recipebook.core.tour.TourGesture
import com.local.recipebook.core.tour.TourKind
import com.local.recipebook.core.tour.TourManifest
import com.local.recipebook.core.tour.TourRegistry
import com.local.recipebook.core.tour.TourStep

val speakersAdvancedTour = TourManifest(
    id = TourRegistry.SPEAKERS_ADVANCED_TOUR_ID,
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
