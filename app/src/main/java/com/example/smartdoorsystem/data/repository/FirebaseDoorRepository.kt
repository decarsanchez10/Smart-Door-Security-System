package com.example.smartdoorsystem.data.repository

import android.util.Log
import com.example.smartdoorsystem.data.models.AccessLog
import com.example.smartdoorsystem.data.models.EnrollmentState
import com.example.smartdoorsystem.data.models.Heartbeat
import com.example.smartdoorsystem.data.models.SecurityAlert
import com.example.smartdoorsystem.data.models.User
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

class FirebaseDoorRepository(
    private val database: FirebaseDatabase = try {
        FirebaseDatabase.getInstance("https://smart-door-project-f2fad-default-rtdb.firebaseio.com")
    } catch (e: Exception) {
        FirebaseDatabase.getInstance()
    }
) : DoorRepository {

    override fun getUsersFlow(): Flow<List<User>> = callbackFlow {
        val ref = database.getReference("door/users")
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                try {
                    val userList = mutableListOf<User>()
                    for (child in snapshot.children) {
                        val id = child.key ?: continue
                        
                        val fingerSlot = child.child("fingerSlot").getAsInt()
                            ?: child.child("slot").getAsInt()
                            ?: id.toIntOrNull()
                            ?: id.replace(Regex("[^0-9]"), "").toIntOrNull()

                        val name = child.child("name").getAsString()
                            ?.takeIf { it.isNotBlank() }
                            ?: child.child("userName").getAsString()
                            ?.takeIf { it.isNotBlank() }
                            ?: "Fingerprint User #${fingerSlot ?: id}"

                        val role = child.child("role").getAsString() ?: "User"
                        val enrolledAt = child.child("enrolledAt").getAsLong()
                            ?: child.child("updatedAt").getAsLong()
                            ?: System.currentTimeMillis()

                        userList.add(
                            User(
                                id = id,
                                name = name,
                                role = role,
                                fingerSlot = fingerSlot,
                                enrolledAt = enrolledAt
                            )
                        )
                    }
                    trySend(userList)
                } catch (e: Exception) {
                    Log.e("FirebaseDoorRepo", "Error parsing users flow: ${e.message}", e)
                }
            }

            override fun onCancelled(error: DatabaseError) {
                Log.e("FirebaseDoorRepo", "getUsersFlow cancelled: ${error.message}")
            }
        }
        ref.addValueEventListener(listener)
        awaitClose { ref.removeEventListener(listener) }
    }

    override fun getEnrollmentFlow(): Flow<EnrollmentState> = callbackFlow {
        val ref = database.getReference("door/enrollment")
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                try {
                    val state = snapshot.child("state").getAsString() ?: "idle"
                    val userId = snapshot.child("userId").getAsString()
                    val message = snapshot.child("message").getAsString()
                    val updatedAt = snapshot.child("updatedAt").getAsLong()
                    trySend(
                        EnrollmentState(
                            state = state,
                            userId = userId,
                            message = message,
                            updatedAt = updatedAt
                        )
                    )
                } catch (e: Exception) {
                    Log.e("FirebaseDoorRepo", "Error parsing enrollment flow: ${e.message}", e)
                }
            }

            override fun onCancelled(error: DatabaseError) {
                Log.e("FirebaseDoorRepo", "getEnrollmentFlow cancelled: ${error.message}")
            }
        }
        ref.addValueEventListener(listener)
        awaitClose { ref.removeEventListener(listener) }
    }

    override fun getHeartbeatFlow(): Flow<Heartbeat> = callbackFlow {
        val ref = database.getReference("door/heartbeat")
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                try {
                    val timestamp = snapshot.child("timestamp").getAsLong()
                        ?: snapshot.getAsLong()
                        ?: 0L
                    val status = snapshot.child("status").getAsString() ?: "online"
                    trySend(Heartbeat(timestamp = timestamp, status = status))
                } catch (e: Exception) {
                    Log.e("FirebaseDoorRepo", "Error parsing heartbeat flow: ${e.message}", e)
                }
            }

            override fun onCancelled(error: DatabaseError) {
                Log.e("FirebaseDoorRepo", "getHeartbeatFlow cancelled: ${error.message}")
            }
        }
        ref.addValueEventListener(listener)
        awaitClose { ref.removeEventListener(listener) }
    }

    override fun getAccessLogsFlow(): Flow<List<AccessLog>> = callbackFlow {
        val ref = database.getReference("door/logs")
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                try {
                    val logs = mutableListOf<AccessLog>()
                    for (child in snapshot.children) {
                        val id = child.key ?: continue
                        val userId = child.child("userId").getAsString()
                            ?: child.child("user_id").getAsString()
                            ?: child.child("id").getAsString()
                            ?: ""

                        val userName = child.child("userName").getAsString()
                            ?: child.child("name").getAsString()
                            ?: child.child("user").getAsString()
                            ?: child.child("user_name").getAsString()
                            ?: ""

                        val slot = child.child("fingerSlot").getAsInt()
                            ?: child.child("slot").getAsInt()
                            ?: child.child("finger_slot").getAsInt()
                            ?: userId.toIntOrNull()

                        val timestamp = child.child("timestamp").getAsLong()
                            ?: child.child("time").getAsLong()
                            ?: System.currentTimeMillis()

                        val accessGranted = child.child("accessGranted").getAsBoolean()
                            ?: child.child("granted").getAsBoolean()
                            ?: true

                        val method = child.child("method").getAsString()
                            ?: child.child("type").getAsString()
                            ?: if (slot != null) "Fingerprint" else "Keypad PIN"

                        logs.add(
                            AccessLog(
                                id = id,
                                userId = userId,
                                userName = userName,
                                slot = slot,
                                timestamp = timestamp,
                                accessGranted = accessGranted,
                                method = method
                            )
                        )
                    }
                    trySend(logs.reversed())
                } catch (e: Exception) {
                    Log.e("FirebaseDoorRepo", "Error parsing access logs flow: ${e.message}", e)
                }
            }

            override fun onCancelled(error: DatabaseError) {
                Log.e("FirebaseDoorRepo", "getAccessLogsFlow cancelled: ${error.message}")
            }
        }
        ref.addValueEventListener(listener)
        awaitClose { ref.removeEventListener(listener) }
    }

    override fun getSecurityAlertFlow(): Flow<SecurityAlert> = callbackFlow {
        val ref = database.getReference("door/securityAlert")
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                try {
                    val active = snapshot.child("active").getAsBoolean() ?: false
                    val attempts = snapshot.child("attempts").getAsInt() ?: 0
                    val message = snapshot.child("message").getAsString() ?: "Repeated wrong PIN attempts detected at door!"
                    val timestamp = snapshot.child("timestamp").getAsLong() ?: System.currentTimeMillis()
                    val alertType = snapshot.child("alertType").getAsString() ?: "WRONG_PIN"
                    trySend(
                        SecurityAlert(
                            active = active,
                            attempts = attempts,
                            message = message,
                            timestamp = timestamp,
                            alertType = alertType
                        )
                    )
                } catch (e: Exception) {
                    Log.e("FirebaseDoorRepo", "Error parsing security alert flow: ${e.message}", e)
                }
            }

            override fun onCancelled(error: DatabaseError) {
                Log.e("FirebaseDoorRepo", "getSecurityAlertFlow cancelled: ${error.message}")
            }
        }
        ref.addValueEventListener(listener)
        awaitClose { ref.removeEventListener(listener) }
    }

    override fun getDoorStatusFlow(): Flow<String> = callbackFlow {
        val ref = database.getReference("door/status")
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                try {
                    val state = snapshot.child("state").getAsString()
                        ?: snapshot.getAsString()
                        ?: "locked"
                    trySend(state)
                } catch (e: Exception) {
                    Log.e("FirebaseDoorRepo", "Error parsing door status flow: ${e.message}", e)
                }
            }

            override fun onCancelled(error: DatabaseError) {
                Log.e("FirebaseDoorRepo", "getDoorStatusFlow cancelled: ${error.message}")
            }
        }
        ref.addValueEventListener(listener)
        awaitClose { ref.removeEventListener(listener) }
    }

    override suspend fun createUser(name: String, role: String): String {
        val ref = database.getReference("door/users").push()
        val userId = ref.key ?: System.currentTimeMillis().toString()
        val userMap = mapOf(
            "name" to name,
            "role" to role,
            "fingerSlot" to null,
            "enrolledAt" to null
        )
        ref.setValue(userMap)
        return userId
    }

    override suspend fun startEnrollment(userId: String) {
        val ref = database.getReference("door/enrollment")
        val map = mapOf(
            "state" to "waiting",
            "userId" to userId,
            "message" to "Waiting for admin at door...",
            "updatedAt" to System.currentTimeMillis()
        )
        ref.setValue(map)
    }

    override suspend fun resetEnrollment() {
        val ref = database.getReference("door/enrollment")
        val map = mapOf(
            "state" to "idle",
            "userId" to null,
            "message" to null,
            "updatedAt" to System.currentTimeMillis()
        )
        ref.setValue(map)
    }

    override suspend fun completeEnrollment(userId: String, slot: Int) {
        val now = System.currentTimeMillis()
        database.getReference("door/users/$userId/fingerSlot").setValue(slot)
        database.getReference("door/users/$userId/enrolledAt").setValue(now)
        database.getReference("door/enrollment").setValue(
            mapOf(
                "state" to "success",
                "userId" to userId,
                "message" to "Fingerprint enrolled in slot #$slot",
                "updatedAt" to now
            )
        )
    }

    override suspend fun setEnrollmentFailed(userId: String, reason: String) {
        val ref = database.getReference("door/enrollment")
        ref.setValue(
            mapOf(
                "state" to "failed",
                "userId" to userId,
                "message" to reason,
                "updatedAt" to System.currentTimeMillis()
            )
        )
    }

    override suspend fun dismissSecurityAlert() {
        database.getReference("door/securityAlert/active").setValue(false)
    }

    override suspend fun triggerWrongPinAlert(attempts: Int, message: String) {
        val map = mapOf(
            "active" to true,
            "attempts" to attempts,
            "message" to message,
            "timestamp" to System.currentTimeMillis(),
            "alertType" to "WRONG_PIN"
        )
        database.getReference("door/securityAlert").setValue(map)
    }
}

private fun DataSnapshot.getAsString(): String? {
    val v = value ?: return null
    return when (v) {
        is String -> v
        else -> v.toString()
    }
}

private fun DataSnapshot.getAsLong(): Long? {
    val v = value ?: return null
    return when (v) {
        is Long -> v
        is Int -> v.toLong()
        is Double -> v.toLong()
        is Float -> v.toLong()
        is Number -> v.toLong()
        is String -> v.toLongOrNull()
        else -> null
    }
}

private fun DataSnapshot.getAsInt(): Int? {
    val v = value ?: return null
    return when (v) {
        is Int -> v
        is Long -> v.toInt()
        is Double -> v.toInt()
        is Float -> v.toInt()
        is Number -> v.toInt()
        is String -> v.toIntOrNull()
        else -> null
    }
}

private fun DataSnapshot.getAsBoolean(): Boolean? {
    val v = value ?: return null
    return when (v) {
        is Boolean -> v
        is String -> v.toBooleanStrictOrNull() ?: if (v.equals("true", ignoreCase = true)) true else if (v.equals("false", ignoreCase = true)) false else null
        is Number -> v.toInt() != 0
        else -> null
    }
}
