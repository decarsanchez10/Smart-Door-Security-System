package com.example.smartdoorsystem.data.models

data class SecurityAlert(
    val active: Boolean = false,
    val attempts: Int = 0,
    val message: String = "",
    val timestamp: Long = 0L,
    val alertType: String = "WRONG_PIN"
)
