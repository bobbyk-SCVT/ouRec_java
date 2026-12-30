package com.local.recipebook.data.schema

import kotlinx.serialization.Serializable

@Serializable
data class ActiveCookingSession(
    val id: String,              // recipeId or mealId
    val title: String,           // e.g. "Garlic Bread" or "@SundayDinner"
    val isMeal: Boolean,
    val currentStepIndex: Int = 0,
    val totalSteps: Int = 0,
    val startedAtEpochMs: Long = System.currentTimeMillis(),
    val lastTouchedEpochMs: Long = System.currentTimeMillis(),
    val runningTimerCount: Int = 0,
    val completedStepIds: Set<String> = emptySet()
)