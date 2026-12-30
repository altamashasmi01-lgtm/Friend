package com.example.data

import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.math.roundToInt
import kotlin.random.Random

sealed class JoinRoomFailure(message: String) : Exception(message) {
    data object NotFound : JoinRoomFailure("Room not found")
    data object Full : JoinRoomFailure("Room is full")
    data object AlreadyStarted : JoinRoomFailure("Game already started")
}

class QuizRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun generateRoomCode(): String {
        val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return buildString(6) {
            repeat(6) { append(alphabet[Random.nextInt(alphabet.length)]) }
        }
    }

    suspend fun loadUserProfile(userId: String): Result<UserProfile?> = try {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        val snap = db.collection("users").document(uid).get().await()
        Result.success(
            if (snap.exists()) {
                snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            } else null
        )
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.GET, "users/$userId")
        Result.failure(e)
    }

    suspend fun saveUserProfile(
        displayName: String,
        avatarId: String,
        preferredLang: AppLanguage
    ): Result<Unit> {
        val uid = auth.currentUser?.uid
        val path = "users/${uid ?: "unauthenticated"}"
        return try {
            val activeUid = requireUserId()
            val cleanName = displayName.trim().take(24)
            require(cleanName.isNotEmpty()) { "Display name required" }
            val ref = db.collection("users").document(activeUid)
            val snap = ref.get().await()
            if (snap.exists()) {
                ref.update(
                    mapOf(
                        "displayName" to cleanName,
                        "avatarId" to avatarId,
                        "preferredLang" to preferredLang.code,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.set(
                    mapOf(
                        "userId" to activeUid,
                        "displayName" to cleanName,
                        "avatarId" to avatarId,
                        "preferredLang" to preferredLang.code,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeRecentRooms(userId: String): Flow<List<Room>> =
        db.collection("rooms")
            .whereArrayContains("memberUids", userId)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(Room::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.updatedAt?.seconds ?: 0L }
                    .take(5)
            }
            .catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == userId) {
                    handleFirestoreError(fsError ?: error, OperationType.LIST, "rooms")
                }
                throw error
            }

    fun observeRoom(roomCode: String, userId: String): Flow<Room?> =
        db.collection("rooms").document(roomCode)
            .snapshots()
            .map { snap ->
                if (snap.exists()) {
                    snap.toObject(Room::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                } else null
            }
            .catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == userId) {
                    handleFirestoreError(fsError ?: error, OperationType.GET, "rooms/$roomCode")
                }
                throw error
            }

    fun observePlayers(roomCode: String, userId: String): Flow<List<RoomPlayer>> =
        db.collection("rooms").document(roomCode).collection("players")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(RoomPlayer::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedWith(
                        compareByDescending<RoomPlayer> { it.score }
                            .thenByDescending { it.correctCount }
                            .thenBy { if (it.answeredCount == 0) Long.MAX_VALUE else it.totalResponseMs }
                            .thenBy { it.displayName.lowercase() }
                    )
            }
            .catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == userId) {
                    handleFirestoreError(fsError ?: error, OperationType.LIST, "rooms/$roomCode/players")
                }
                throw error
            }

    fun observeMessages(roomCode: String, userId: String): Flow<List<ChatMessage>> =
        db.collection("rooms").document(roomCode).collection("messages")
            .orderBy("createdAt", Query.Direction.ASCENDING)
            .limitToLast(60)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == userId) {
                    handleFirestoreError(fsError ?: error, OperationType.LIST, "rooms/$roomCode/messages")
                }
                throw error
            }

    fun observeRoomQuestions(roomCode: String, userId: String): Flow<Map<String, QuizQuestion>> =
        db.collection("rooms").document(roomCode).collection("questions")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(RoomQuestionDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .map { it.toQuizQuestion() }
                    .associateBy { it.id }
            }
            .catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == userId) {
                    handleFirestoreError(fsError ?: error, OperationType.LIST, "rooms/$roomCode/questions")
                }
                throw error
            }

    suspend fun saveRoomQuestions(
        roomCode: String,
        questions: List<QuizQuestion>
    ): Result<Unit> = try {
        requireUserId()
        val roomRef = db.collection("rooms").document(roomCode)
        val batch = db.batch()
        questions.forEach { q ->
            batch.set(
                roomRef.collection("questions").document(q.id),
                mapOf(
                    "roomCode" to roomCode,
                    "questionId" to q.id,
                    "category" to q.category.id,
                    "questionEn" to q.questionEn.take(320),
                    "questionHi" to q.questionHi.take(320),
                    "optionsEn" to q.optionsEn.take(4),
                    "optionsHi" to q.optionsHi.take(4),
                    "correctIndex" to q.correctIndex.coerceIn(0, 3),
                    "explanationEn" to q.explanationEn.take(260),
                    "explanationHi" to q.explanationHi.take(260),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
        }
        batch.commit().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "rooms/$roomCode/questions")
        Result.failure(e)
    }

    suspend fun createRoom(
        displayName: String,
        avatarId: String,
        category: QuizCategory,
        questionIds: List<String>,
        questionCount: Int = 10,
        secondsPerQuestion: Int = 30
    ): Result<String> {
        var roomPath = "rooms"
        return try {
            val uid = requireUserId()
            val cleanName = displayName.trim().take(24)
            require(cleanName.isNotEmpty()) { "Display name required" }
            require(questionIds.isNotEmpty()) { "Questions required" }

            var code = generateRoomCode()
            repeat(4) {
                val existing = db.collection("rooms").document(code).get().await()
                if (!existing.exists()) return@repeat
                code = generateRoomCode()
            }

            roomPath = "rooms/$code"
            val roomRef = db.collection("rooms").document(code)
            val playerRef = roomRef.collection("players").document(uid)

            val roomPayload = mapOf(
                "roomCode" to code,
                "hostUid" to uid,
                "hostName" to cleanName,
                "category" to category.id,
                "questionCount" to questionCount,
                "secondsPerQuestion" to secondsPerQuestion,
                "questionIds" to questionIds,
                "status" to RoomStatus.LOBBY.name,
                "currentQuestionIndex" to 0,
                "questionStartedAtMs" to 0L,
                "roundNumber" to 1,
                "memberUids" to listOf(uid),
                "maxPlayers" to 6,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            val playerPayload = mapOf(
                "roomCode" to code,
                "uid" to uid,
                "displayName" to cleanName,
                "avatarId" to avatarId,
                "role" to "HOST",
                "score" to 0,
                "correctCount" to 0,
                "answeredCount" to 0,
                "totalResponseMs" to 0L,
                "streak" to 0,
                "lastQuestionIndex" to -1,
                "lastAnswerIndex" to -1,
                "lastAnswerCorrect" to false,
                "lastPointsEarned" to 0,
                "lastReactionEmoji" to "",
                "lastReactionNonce" to 0,
                "lastReactionAtMs" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            val batch = db.batch()
            batch.set(roomRef, roomPayload)
            batch.set(playerRef, playerPayload)
            batch.commit().await()
            Result.success(code)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, roomPath)
            Result.failure(e)
        }
    }

    suspend fun joinRoom(
        rawCode: String,
        displayName: String,
        avatarId: String
    ): Result<String> {
        val code = rawCode.trim().uppercase()
        val roomPath = "rooms/$code"
        return try {
            val uid = requireUserId()
            val cleanName = displayName.trim().take(24)
            require(cleanName.isNotEmpty()) { "Display name required" }
            require(code.length == 6 && code.all { it.isLetterOrDigit() }) { "Invalid room code" }

            val roomRef = db.collection("rooms").document(code)
            val snap = roomRef.get().await()
            if (!snap.exists()) {
                return Result.failure(JoinRoomFailure.NotFound)
            }
            val room = snap.toObject(Room::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: return Result.failure(JoinRoomFailure.NotFound)

            val playerRef = roomRef.collection("players").document(uid)
            if (uid in room.memberUids) {
                // Re-joining existing room — refresh display name / avatar if needed
                playerRef.update(
                    mapOf(
                        "displayName" to cleanName,
                        "avatarId" to avatarId,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                return Result.success(code)
            }

            if (room.statusEnum() != RoomStatus.LOBBY) {
                return Result.failure(JoinRoomFailure.AlreadyStarted)
            }
            if (room.memberUids.size >= room.maxPlayers) {
                return Result.failure(JoinRoomFailure.Full)
            }

            val updatedMembers = room.memberUids + uid
            val playerPayload = mapOf(
                "roomCode" to code,
                "uid" to uid,
                "displayName" to cleanName,
                "avatarId" to avatarId,
                "role" to "PLAYER",
                "score" to 0,
                "correctCount" to 0,
                "answeredCount" to 0,
                "totalResponseMs" to 0L,
                "streak" to 0,
                "lastQuestionIndex" to -1,
                "lastAnswerIndex" to -1,
                "lastAnswerCorrect" to false,
                "lastPointsEarned" to 0,
                "lastReactionEmoji" to "",
                "lastReactionNonce" to 0,
                "lastReactionAtMs" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            val batch = db.batch()
            batch.update(
                roomRef,
                mapOf(
                    "memberUids" to updatedMembers,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(playerRef, playerPayload)
            batch.commit().await()
            Result.success(code)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, roomPath)
            Result.failure(e)
        }
    }

    suspend fun updateRoomCategory(
        roomCode: String,
        category: QuizCategory,
        newQuestionIds: List<String>
    ): Result<Unit> = try {
        requireUserId()
        db.collection("rooms").document(roomCode).update(
            mapOf(
                "category" to category.id,
                "questionIds" to newQuestionIds,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "rooms/$roomCode")
        Result.failure(e)
    }

    suspend fun startGame(roomCode: String, questionIds: List<String>): Result<Unit> = try {
        requireUserId()
        db.collection("rooms").document(roomCode).update(
            mapOf(
                "questionIds" to questionIds,
                "status" to RoomStatus.PLAYING.name,
                "currentQuestionIndex" to 0,
                "questionStartedAtMs" to System.currentTimeMillis(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "rooms/$roomCode")
        Result.failure(e)
    }

    suspend fun revealQuestion(roomCode: String): Result<Unit> = try {
        requireUserId()
        db.collection("rooms").document(roomCode).update(
            mapOf(
                "status" to RoomStatus.REVEAL.name,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "rooms/$roomCode")
        Result.failure(e)
    }

    suspend fun advanceQuestion(
        roomCode: String,
        nextIndex: Int,
        totalQuestions: Int
    ): Result<Unit> = try {
        requireUserId()
        val payload = if (nextIndex >= totalQuestions) {
            mapOf(
                "status" to RoomStatus.FINISHED.name,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        } else {
            mapOf(
                "status" to RoomStatus.PLAYING.name,
                "currentQuestionIndex" to nextIndex,
                "questionStartedAtMs" to System.currentTimeMillis(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        }
        db.collection("rooms").document(roomCode).update(payload).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "rooms/$roomCode")
        Result.failure(e)
    }

    suspend fun submitAnswer(
        roomCode: String,
        currentPlayer: RoomPlayer,
        questionIndex: Int,
        selectedIndex: Int,
        isCorrect: Boolean,
        responseMs: Long,
        secondsPerQuestion: Int
    ): Result<Int> {
        val uid = auth.currentUser?.uid
        val path = "rooms/$roomCode/players/${uid ?: "unauthenticated"}"
        return try {
            val activeUid = requireUserId()
            check(activeUid == currentPlayer.uid)
            val clampedResponse = responseMs.coerceIn(0L, secondsPerQuestion * 1000L)
            val remainingSec = ((secondsPerQuestion * 1000L - clampedResponse).coerceAtLeast(0L)) / 1000f
            val pointsEarned = if (isCorrect) {
                val base = 1000
                val ratio = (remainingSec / secondsPerQuestion.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
                val speedBonus = (ratio * 525f).roundToInt().coerceIn(0, 525)
                base + speedBonus
            } else 0
            val newStreak = if (isCorrect) currentPlayer.streak + 1 else 0

            db.collection("rooms").document(roomCode).collection("players").document(activeUid)
                .update(
                    mapOf(
                        "score" to (currentPlayer.score + pointsEarned).coerceAtMost(100000),
                        "correctCount" to (currentPlayer.correctCount + if (isCorrect) 1 else 0).coerceAtMost(100),
                        "answeredCount" to (currentPlayer.answeredCount + 1).coerceAtMost(100),
                        "totalResponseMs" to (currentPlayer.totalResponseMs + clampedResponse).coerceAtMost(10000000L),
                        "streak" to newStreak.coerceAtMost(100),
                        "lastQuestionIndex" to questionIndex,
                        "lastAnswerIndex" to selectedIndex.coerceIn(0, 3),
                        "lastAnswerCorrect" to isCorrect,
                        "lastPointsEarned" to pointsEarned.coerceIn(0, 2000),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(pointsEarned)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun sendReaction(
        roomCode: String,
        currentPlayer: RoomPlayer,
        emoji: String
    ): Result<Unit> = try {
        val uid = requireUserId()
        db.collection("rooms").document(roomCode).collection("players").document(uid)
            .update(
                mapOf(
                    "lastReactionEmoji" to emoji.take(16),
                    "lastReactionNonce" to (currentPlayer.lastReactionNonce + 1),
                    "lastReactionAtMs" to System.currentTimeMillis(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "rooms/$roomCode/players")
        Result.failure(e)
    }

    suspend fun sendMessage(
        roomCode: String,
        displayName: String,
        avatarId: String,
        text: String
    ): Result<Unit> {
        val msgRef = db.collection("rooms").document(roomCode).collection("messages").document()
        return try {
            val uid = requireUserId()
            val cleanText = text.trim().take(240)
            require(cleanText.isNotEmpty()) { "Message cannot be empty" }
            msgRef.set(
                mapOf(
                    "roomCode" to roomCode,
                    "senderUid" to uid,
                    "senderName" to displayName.trim().take(24).ifEmpty { "Player" },
                    "senderAvatarId" to avatarId,
                    "text" to cleanText,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, msgRef.path)
            Result.failure(e)
        }
    }

    suspend fun playAgain(
        room: Room,
        players: List<RoomPlayer>,
        newQuestionIds: List<String>
    ): Result<Unit> = try {
        requireUserId()
        val roomRef = db.collection("rooms").document(room.roomCode)
        val batch = db.batch()
        batch.update(
            roomRef,
            mapOf(
                "status" to RoomStatus.LOBBY.name,
                "currentQuestionIndex" to 0,
                "questionStartedAtMs" to 0L,
                "roundNumber" to (room.roundNumber + 1).coerceAtMost(1000),
                "questionIds" to newQuestionIds,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        players.forEach { p ->
            batch.update(
                roomRef.collection("players").document(p.uid),
                mapOf(
                    "score" to 0,
                    "correctCount" to 0,
                    "answeredCount" to 0,
                    "totalResponseMs" to 0L,
                    "streak" to 0,
                    "lastQuestionIndex" to -1,
                    "lastAnswerIndex" to -1,
                    "lastAnswerCorrect" to false,
                    "lastPointsEarned" to 0,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        }
        batch.commit().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "rooms/${room.roomCode}")
        Result.failure(e)
    }

    suspend fun leaveRoom(room: Room): Result<Unit> = try {
        val uid = requireUserId()
        val roomRef = db.collection("rooms").document(room.roomCode)
        if (room.hostUid != uid && uid in room.memberUids) {
            val batch = db.batch()
            batch.update(
                roomRef,
                mapOf(
                    "memberUids" to room.memberUids.filterNot { it == uid },
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.delete(roomRef.collection("players").document(uid))
            batch.commit().await()
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "rooms/${room.roomCode}")
        Result.failure(e)
    }

    suspend fun deleteRoom(room: Room): Result<Unit> = try {
        val uid = requireUserId()
        check(room.hostUid == uid) { "Only the room host can delete this room." }
        val roomRef = db.collection("rooms").document(room.roomCode)

        // Delete subcollections BEFORE the room document so isRoomHost() rule checks succeed
        for (subName in listOf("players", "messages", "questions")) {
            val snap = roomRef.collection(subName).get().await()
            if (!snap.isEmpty) {
                snap.documents.chunked(400).forEach { chunk ->
                    val batch = db.batch()
                    chunk.forEach { doc -> batch.delete(doc.reference) }
                    batch.commit().await()
                }
            }
        }
        roomRef.delete().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "rooms/${room.roomCode}")
        Result.failure(e)
    }
}
