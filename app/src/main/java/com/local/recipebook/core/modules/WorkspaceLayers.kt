package com.local.recipebook.core.modules

import kotlinx.serialization.Serializable

@Serializable
data class WorkspaceLayers(
    val nutritionEnabled: Boolean = true,
    val mealPlannerEnabled: Boolean = true,
    val utilityDrawerEnabled: Boolean = true,
    val connectedKitchenEnabled: Boolean = true,
    val ratingsEnabled: Boolean = true
)