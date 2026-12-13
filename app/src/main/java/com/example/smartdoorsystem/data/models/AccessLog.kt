package com.example.smartdoorsystem.data.models

data class AccessLog(
    val id: String = "",
    val userId: String = "",
    val userName: String = "",
    val slot: Int? = null,
    val timestamp: Long = System.currentTimeMillis(),
    val accessGranted: Boolean = true,
    val method: String = "Fingerprint"
)
