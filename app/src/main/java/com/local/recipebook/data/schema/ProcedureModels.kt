package com.local.recipebook.data.schema

import kotlinx.serialization.Serializable

@Serializable
data class StepTimer(
    val id: String,
    val label: String,
    val durationSeconds: Int,
    val method: String
)

@Serializable
data class DeviceIntent(
    val targetRole: String, // e.g., "oven", "probe_1"
    val action: String,     // e.g., "set_preheat"
    val summary: String     // e.g., "Convection Bake • 425°F"
)

@Serializable
data class ProcedureStep(
    val stepNumber: Int,
    val title: String,
    val summary: String,          // Shown when card is collapsed (out of focus)
    val instruction: String,      // Shown in large text when card is expanded (in focus)
    val ingredientIds: List<String> = emptyList(),
    val timer: StepTimer? = null,
    val lookAheadBadge: String? = null, // e.g., "Oven 425°F", "Rest 10m"
    val deviceIntent: DeviceIntent? = null,
    val prepMinutes: Int = 0,     // Active hands-on time for this step
    val cookMinutes: Int = 0      // Passive / cooking / baking time for this step
)