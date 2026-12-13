package com.example.smartdoorsystem.data.models

data class User(
    val id: String = "",
    val name: String = "",
    val role: String = "User", // "Administrator" or "User"
    val fingerSlot: Int? = null,
    val enrolledAt: Long? = null
)
