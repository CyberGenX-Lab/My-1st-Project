package com.example.data

import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class GameRepository(private val db: FirebaseFirestore) {

    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun sanitizeCallsign(raw: String): String {
        val trimmed = raw.trim().replace(Regex("\\s+"), " ")
        return if (trimmed.isEmpty()) "Driver" else trimmed.take(24)
    }

    fun observeProfile(userId: String): Flow<UserProfileDoc?> = flow {
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(UserProfileDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(fsErr ?: error, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeMissions(userId: String): Flow<List<MissionRecordDoc>> = flow {
        val path = "users/$userId/missions"
        emitAll(
            db.collection("users").document(userId).collection("missions")
                .snapshots()
                .map { snap ->
                    snap.toObjects(MissionRecordDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeRoomRacers(roomId: String): Flow<List<MultiplayerRacerDoc>> = flow {
        val uid = requireUserId()
        val path = "rooms/$roomId/racers"
        emitAll(
            db.collection("rooms").document(roomId).collection("racers")
                .whereEqualTo("roomId", roomId)
                .whereEqualTo("publicLobby", true)
                .snapshots()
                .map { snap ->
                    snap.toObjects(MultiplayerRacerDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .filter { it.userId != uid }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensureProfileExists(
        defaultCallsign: String,
        defaultLanguage: String = "en",
    ): Result<Unit> {
        var docPath = "users/unauthenticated"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid)
            docPath = ref.path
            val snap = ref.get().await()
            if (!snap.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "callsign" to sanitizeCallsign(defaultCallsign),
                    "cash" to 5000L,
                    "xp" to 0L,
                    "completedCount" to 0L,
                    "selectedVehicleId" to "rickshaw",
                    "selectedCityId" to "karachi",
                    "languageCode" to defaultLanguage.take(4),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                ref.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateProfilePreferences(
        callsign: String? = null,
        selectedVehicleId: String? = null,
        selectedCityId: String? = null,
        languageCode: String? = null,
        cash: Long? = null,
        xp: Long? = null,
        completedCount: Long? = null,
    ): Result<Unit> {
        var docPath = "users/unauthenticated"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid)
            docPath = ref.path
            val updates = mutableMapOf<String, Any>("updatedAt" to FieldValue.serverTimestamp())
            if (callsign != null) updates["callsign"] = sanitizeCallsign(callsign)
            if (selectedVehicleId != null) updates["selectedVehicleId"] = selectedVehicleId
            if (selectedCityId != null) updates["selectedCityId"] = selectedCityId
            if (languageCode != null) updates["languageCode"] = languageCode
            if (cash != null) updates["cash"] = cash.coerceIn(0L, 100_000_000L)
            if (xp != null) updates["xp"] = xp.coerceIn(0L, 100_000_000L)
            if (completedCount != null) updates["completedCount"] = completedCount.coerceIn(0L, 100_000L)
            ref.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun recordMissionCompletion(
        missionKey: String,
        cityId: String,
        timeSec: Int,
        reward: Int,
    ): Result<Unit> {
        var docPath = "users/unauthenticated/missions/$missionKey"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("missions").document(missionKey)
            docPath = ref.path
            val existing = ref.get().await()
            val safeTime = timeSec.coerceIn(1, 36000).toLong()
            val safeReward = reward.coerceIn(0, 1_000_000).toLong()
            if (!existing.exists()) {
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "missionKey" to missionKey.take(64),
                        "cityId" to cityId,
                        "bestTimeSec" to safeTime,
                        "bestReward" to safeReward,
                        "playsCount" to 1L,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                val prevBest = existing.getLong("bestTimeSec") ?: safeTime
                val prevReward = existing.getLong("bestReward") ?: safeReward
                val prevPlays = existing.getLong("playsCount") ?: 0L
                ref.update(
                    mapOf(
                        "bestTimeSec" to minOf(prevBest, safeTime),
                        "bestReward" to maxOf(prevReward, safeReward),
                        "playsCount" to (prevPlays + 1L).coerceAtMost(100_000L),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun publishRacerTelemetry(
        roomId: String,
        callsign: String,
        vehicleId: String,
        cityId: String,
        x: Float,
        z: Float,
        headingDeg: Float,
        speedKmh: Float,
        hasCreatedInRoom: Boolean,
    ): Result<Boolean> {
        var docPath = "rooms/$roomId/racers/unauthenticated"
        return try {
            val uid = requireUserId()
            val ref = db.collection("rooms").document(roomId).collection("racers").document(uid)
            docPath = ref.path
            val safeX = x.toDouble().coerceIn(-999.0, 999.0)
            val safeZ = z.toDouble().coerceIn(-999.0, 999.0)
            val safeHeading = (((headingDeg % 360f) + 360f) % 360f).toDouble().coerceIn(-720.0, 720.0)
            val safeSpeed = speedKmh.toDouble().coerceIn(-200.0, 300.0)
            val safeCallsign = sanitizeCallsign(callsign)

            if (!hasCreatedInRoom) {
                val existing = ref.get().await()
                if (!existing.exists()) {
                    ref.set(
                        mapOf(
                            "userId" to uid,
                            "roomId" to roomId,
                            "callsign" to safeCallsign,
                            "vehicleId" to vehicleId,
                            "cityId" to cityId,
                            "x" to safeX,
                            "z" to safeZ,
                            "heading" to safeHeading,
                            "speed" to safeSpeed,
                            "publicLobby" to true,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    ).await()
                    return Result.success(true)
                }
            }

            ref.update(
                mapOf(
                    "callsign" to safeCallsign,
                    "vehicleId" to vehicleId,
                    "cityId" to cityId,
                    "x" to safeX,
                    "z" to safeZ,
                    "heading" to safeHeading,
                    "speed" to safeSpeed,
                    "publicLobby" to true,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(true)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun removeRacerFromRoom(roomId: String): Result<Unit> {
        var docPath = "rooms/$roomId/racers/unauthenticated"
        return try {
            val uid = auth.currentUser?.uid ?: return Result.success(Unit)
            val ref = db.collection("rooms").document(roomId).collection("racers").document(uid)
            docPath = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }
}
