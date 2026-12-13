package com.example.smartdoorsystem.data.models

data class EnrollmentState(
    val state: String = "idle", // "idle", "waiting", "scan1", "scan2", "success", "failed", "timeout"
    val userId: String? = null,
    val message: String? = null,
    val updatedAt: Long? = null
)
