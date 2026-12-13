package com.example.smartdoorsystem.data.repository

import com.example.smartdoorsystem.data.models.AccessLog
import com.example.smartdoorsystem.data.models.EnrollmentState
import com.example.smartdoorsystem.data.models.Heartbeat
import com.example.smartdoorsystem.data.models.User
import com.example.smartdoorsystem.data.models.SecurityAlert
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

class FakeDoorRepository(
    initialUsers: List<User> = emptyList(),
    initialHeartbeat: Heartbeat = Heartbeat(timestamp = System.currentTimeMillis(), status = "online")
) : DoorRepository {

    private val usersFlow = MutableStateFlow(initialUsers)
    private val enrollmentFlow = MutableStateFlow(EnrollmentState())
    private val heartbeatFlow = MutableStateFlow(initialHeartbeat)
    private val accessLogsFlow = MutableStateFlow<List<AccessLog>>(emptyList())
    private val securityAlertFlow = MutableStateFlow(SecurityAlert())
    private val doorStatusFlow = MutableStateFlow("locked")

    override fun getUsersFlow(): Flow<List<User>> = usersFlow.asStateFlow()
    override fun getEnrollmentFlow(): Flow<EnrollmentState> = enrollmentFlow.asStateFlow()
    override fun getHeartbeatFlow(): Flow<Heartbeat> = heartbeatFlow.asStateFlow()
    override fun getAccessLogsFlow(): Flow<List<AccessLog>> = accessLogsFlow.asStateFlow()
    override fun getSecurityAlertFlow(): Flow<SecurityAlert> = securityAlertFlow.asStateFlow()
    override fun getDoorStatusFlow(): Flow<String> = doorStatusFlow.asStateFlow()

    override suspend fun createUser(name: String, role: String): String {
        val id = UUID.randomUUID().toString()
        val newUser = User(
            id = id,
            name = name,
            role = role,
            fingerSlot = null,
            enrolledAt = null
        )
        val current = usersFlow.value.toMutableList()
        current.add(newUser)
        usersFlow.value = current
        return id
    }

    override suspend fun startEnrollment(userId: String) {
        enrollmentFlow.value = EnrollmentState(
            state = "waiting",
            userId = userId,
            message = "Waiting for admin at door...",
            updatedAt = System.currentTimeMillis()
        )
    }

    override suspend fun resetEnrollment() {
        enrollmentFlow.value = EnrollmentState()
    }

    override suspend fun completeEnrollment(userId: String, slot: Int) {
        val currentTime = System.currentTimeMillis()
        enrollmentFlow.value = EnrollmentState(
            state = "success",
            userId = userId,
            message = "Fingerprint enrolled successfully in slot #$slot!",
            updatedAt = currentTime
        )
        val currentUsers = usersFlow.value.map { user ->
            if (user.id == userId) {
                user.copy(fingerSlot = slot, enrolledAt = currentTime)
            } else {
                user
            }
        }
        usersFlow.value = currentUsers
    }

    override suspend fun setEnrollmentFailed(userId: String, reason: String) {
        enrollmentFlow.value = EnrollmentState(
            state = "failed",
            userId = userId,
            message = reason,
            updatedAt = System.currentTimeMillis()
        )
    }

    override suspend fun dismissSecurityAlert() {
        securityAlertFlow.value = SecurityAlert(active = false)
    }

    override suspend fun triggerWrongPinAlert(attempts: Int, message: String) {
        securityAlertFlow.value = SecurityAlert(
            active = true,
            attempts = attempts,
            message = message,
            timestamp = System.currentTimeMillis(),
            alertType = "WRONG_PIN"
        )
    }

    // Helpers for simulating state transitions during manual or UI tests
    fun updateEnrollmentState(state: EnrollmentState) {
        enrollmentFlow.value = state
    }

    fun setUsers(users: List<User>) {
        usersFlow.value = users
    }

    fun setHeartbeat(heartbeat: Heartbeat) {
        heartbeatFlow.value = heartbeat
    }

    fun setSecurityAlert(alert: SecurityAlert) {
        securityAlertFlow.value = alert
    }

    fun setDoorStatus(status: String) {
        doorStatusFlow.value = status
    }
}
