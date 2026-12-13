package com.example.smartdoorsystem.data.repository

import com.example.smartdoorsystem.data.models.AccessLog
import com.example.smartdoorsystem.data.models.EnrollmentState
import com.example.smartdoorsystem.data.models.Heartbeat
import com.example.smartdoorsystem.data.models.User
import com.example.smartdoorsystem.data.models.SecurityAlert
import kotlinx.coroutines.flow.Flow

interface DoorRepository {
    fun getUsersFlow(): Flow<List<User>>
    fun getEnrollmentFlow(): Flow<EnrollmentState>
    fun getHeartbeatFlow(): Flow<Heartbeat>
    fun getAccessLogsFlow(): Flow<List<AccessLog>>
    fun getSecurityAlertFlow(): Flow<SecurityAlert>
    fun getDoorStatusFlow(): Flow<String>

    suspend fun createUser(name: String, role: String): String
    suspend fun startEnrollment(userId: String)
    suspend fun resetEnrollment()
    suspend fun completeEnrollment(userId: String, slot: Int)
    suspend fun setEnrollmentFailed(userId: String, reason: String)
    suspend fun dismissSecurityAlert()
    suspend fun triggerWrongPinAlert(attempts: Int = 3, message: String = "Repeated wrong PIN attempts detected at door!")
}
