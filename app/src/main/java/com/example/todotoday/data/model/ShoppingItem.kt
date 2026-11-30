package com.example.todotoday.data.model

import kotlinx.serialization.Serializable

@Serializable
data class ShoppingItem(
    val id: Long,
    val label: String,
    val checked: Boolean = false
)
