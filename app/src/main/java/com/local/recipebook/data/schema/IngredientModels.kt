package com.local.recipebook.data.schema

import kotlinx.serialization.Serializable

@Serializable
data class IngredientItem(
    val id: String,
    val qty: Double,
    val unit: String,
    val name: String,
    val prepNote: String = "",
    val category: String = "Pantry"
)

@Serializable
data class EquipmentItem(
    val id: String,
    val name: String,
    val specNote: String = "",
    val pairableRole: String? = null,      // e.g., "oven", "cooktop", "probe_1", "dutch_oven"
    val isDefaultAssumed: Boolean = false  // true if inferred (e.g., Standard Stovetop)
)