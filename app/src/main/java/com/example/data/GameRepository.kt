package com.example.data

import android.content.Context
import com.example.R
import com.example.game.GameType
import com.example.game.LudoEngine
import com.example.game.SnakesLaddersEngine
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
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
import kotlin.random.Random

class GameRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google to use Play With Friends rooms.")

    private fun generateRoomCode(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return (1..6).map { chars[Random.nextInt(chars.length)] }.joinToString("")
    }

    private fun extractCode(raw: String): String {
        val cleaned = raw.trim().uppercase()
        // Allow pasting full invite link like https://ludoladders.app/join/ABC234
        val match = Regex("([A-Z0-9]{6})$").find(cleaned)
        return match?.value ?: cleaned
    }

    private fun sanitizedDisplayName(raw: String?): String =
        raw?.trim().orEmpty().ifBlank { "Player" }.take(30)

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    if (fsError != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(fsError, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensureUserProfile(
        displayName: String?,
        darkMode: Boolean,
        soundEnabled: Boolean,
        hapticsEnabled: Boolean,
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid)
            docPath = ref.path
            val existing = ref.get().await()
            if (!existing.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to sanitizedDisplayName(displayName).take(40),
                    "darkMode" to darkMode,
                    "soundEnabled" to soundEnabled,
                    "hapticsEnabled" to hapticsEnabled,
                    "ludoWins" to 0L,
                    "ludoPlayed" to 0L,
                    "snakesWins" to 0L,
                    "snakesPlayed" to 0L,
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

    suspend fun updateUserPreferences(
        darkMode: Boolean? = null,
        soundEnabled: Boolean? = null,
        hapticsEnabled: Boolean? = null,
        displayName: String? = null,
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid)
            docPath = ref.path
            val updates = mutableMapOf<String, Any>("updatedAt" to FieldValue.serverTimestamp())
            darkMode?.let { updates["darkMode"] = it }
            soundEnabled?.let { updates["soundEnabled"] = it }
            hapticsEnabled?.let { updates["hapticsEnabled"] = it }
            displayName?.let { updates["displayName"] = sanitizedDisplayName(it).take(40) }
            ref.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun recordMatchStats(gameType: GameType, won: Boolean): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid)
            docPath = ref.path
            val updates = mutableMapOf<String, Any>("updatedAt" to FieldValue.serverTimestamp())
            if (gameType == GameType.LUDO) {
                updates["ludoPlayed"] = FieldValue.increment(1L)
                if (won) updates["ludoWins"] = FieldValue.increment(1L)
            } else {
                updates["snakesPlayed"] = FieldValue.increment(1L)
                if (won) updates["snakesWins"] = FieldValue.increment(1L)
            }
            ref.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    fun observeMyRooms(userId: String): Flow<List<GameRoom>> = flow {
        val path = "rooms"
        emitAll(
            db.collection("rooms")
                .whereArrayContains("memberUids", userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(GameRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    if (fsError != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(fsError, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeRoom(roomCode: String): Flow<GameRoom?> = flow {
        val code = roomCode.trim().uppercase()
        val path = "rooms/$code"
        emitAll(
            db.collection("rooms").document(code)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObject(GameRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    if (fsError != null && auth.currentUser != null) {
                        handleFirestoreError(fsError, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeRoomMessages(roomCode: String, userId: String): Flow<List<ChatMessage>> = flow {
        val code = roomCode.trim().uppercase()
        val path = "rooms/$code/messages"
        emitAll(
            db.collection("rooms").document(code).collection("messages")
                .whereArrayContains("memberUids", userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt?.toDate()?.time ?: Long.MAX_VALUE }
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    if (fsError != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(fsError, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun sendRoomMessage(
        roomCode: String,
        senderName: String,
        text: String,
        memberUids: List<String>,
    ): Result<Unit> {
        val code = roomCode.trim().uppercase()
        val trimmed = text.trim().take(240)
        if (trimmed.isEmpty()) return Result.success(Unit)
        var docPath = "rooms/$code/messages"
        return try {
            val uid = requireUserId()
            val ref = db.collection("rooms").document(code).collection("messages").document()
            docPath = ref.path
            val payload = mapOf(
                "senderUid" to uid,
                "senderName" to sanitizedDisplayName(senderName),
                "text" to trimmed,
                "memberUids" to memberUids,
                "createdAt" to FieldValue.serverTimestamp(),
            )
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun createRoom(
        gameType: GameType,
        maxPlayers: Int,
        hostName: String?,
    ): Result<String> {
        var docPath = "rooms"
        return try {
            val uid = requireUserId()
            val clampedMax = maxPlayers.coerceIn(2, 4)
            val code = generateRoomCode()
            val ref = db.collection("rooms").document(code)
            docPath = ref.path
            val safeName = sanitizedDisplayName(hostName)
            val payload = mapOf(
                "roomCode" to code,
                "hostUid" to uid,
                "gameType" to gameType.name,
                "status" to "WAITING",
                "maxPlayers" to clampedMax.toLong(),
                "memberUids" to listOf(uid),
                "playerNames" to listOf(safeName),
                "botCount" to 0L,
                "botNames" to emptyList<String>(),
                "currentTurnIndex" to 0L,
                "diceValue" to 0L,
                "rolled" to false,
                "consecutiveSixes" to 0L,
                "ludoPositions" to LudoEngine.initialFlatPositions().map { it.toLong() },
                "snakesPositions" to SnakesLaddersEngine.initialFlatPositions().map { it.toLong() },
                "winnerUid" to "",
                "lastActionText" to "$safeName created the room".take(120),
                "turnVersion" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            ref.set(payload).await()
            Result.success(code)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun joinRoom(rawCodeOrLink: String, playerName: String?): Result<String> {
        val code = extractCode(rawCodeOrLink)
        if (!code.matches(Regex("^[A-Z0-9]{6}$"))) {
            return Result.failure(IllegalArgumentException("Enter a valid 6-character room code."))
        }
        val docPath = "rooms/$code"
        return try {
            val uid = requireUserId()
            val ref = db.collection("rooms").document(code)
            val safeName = sanitizedDisplayName(playerName)
            db.runTransaction { tx ->
                val snap = tx.get(ref)
                if (!snap.exists()) throw IllegalStateException("Room $code not found.")
                val room = snap.toObject(GameRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: throw IllegalStateException("Invalid room data.")
                if (uid in room.memberUids) return@runTransaction code
                if (room.status != "WAITING") throw IllegalStateException("This match has already started.")
                if (room.memberUids.size + room.botCount.toInt() >= room.maxPlayers.toInt()) {
                    throw IllegalStateException("This room is already full.")
                }
                val updatedUids = room.memberUids + uid
                val updatedNames = room.playerNames + safeName
                tx.update(
                    ref,
                    mapOf(
                        "memberUids" to updatedUids,
                        "playerNames" to updatedNames,
                        "lastActionText" to "$safeName joined the lobby".take(120),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
                code
            }.await()
            Result.success(code)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addBotToRoom(roomCode: String): Result<Unit> {
        val code = roomCode.trim().uppercase()
        val docPath = "rooms/$code"
        val defaultBots = listOf("Aria Bot", "Max Bot", "Leo Bot", "Zoe Bot")
        return try {
            requireUserId()
            val ref = db.collection("rooms").document(code)
            db.runTransaction { tx ->
                val snap = tx.get(ref)
                if (!snap.exists()) throw IllegalStateException("Room not found.")
                val room = snap.toObject(GameRoom::class.java) ?: throw IllegalStateException("Invalid room.")
                val total = room.memberUids.size + room.botCount.toInt()
                if (room.status != "WAITING") throw IllegalStateException("Game already started.")
                if (total >= room.maxPlayers.toInt()) throw IllegalStateException("Room is full.")
                val nextBotName = defaultBots.getOrElse(room.botCount.toInt()) { "Bot ${room.botCount + 1}" }
                val updatedBots = room.botNames + nextBotName
                tx.update(
                    ref,
                    mapOf(
                        "botCount" to updatedBots.size.toLong(),
                        "botNames" to updatedBots,
                        "lastActionText" to "$nextBotName added by host".take(120),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun removeBotFromRoom(roomCode: String): Result<Unit> {
        val code = roomCode.trim().uppercase()
        val docPath = "rooms/$code"
        return try {
            requireUserId()
            val ref = db.collection("rooms").document(code)
            db.runTransaction { tx ->
                val snap = tx.get(ref)
                if (!snap.exists()) return@runTransaction
                val room = snap.toObject(GameRoom::class.java) ?: return@runTransaction
                if (room.status != "WAITING" || room.botCount <= 0L) return@runTransaction
                val updatedBots = room.botNames.dropLast(1)
                tx.update(
                    ref,
                    mapOf(
                        "botCount" to updatedBots.size.toLong(),
                        "botNames" to updatedBots,
                        "lastActionText" to "Bot removed by host",
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun leaveWaitingRoom(roomCode: String): Result<Unit> {
        val code = roomCode.trim().uppercase()
        val docPath = "rooms/$code"
        return try {
            val uid = requireUserId()
            val ref = db.collection("rooms").document(code)
            db.runTransaction { tx ->
                val snap = tx.get(ref)
                if (!snap.exists()) return@runTransaction
                val room = snap.toObject(GameRoom::class.java) ?: return@runTransaction
                if (room.status != "WAITING") return@runTransaction
                if (room.hostUid == uid) {
                    tx.delete(ref)
                } else {
                    val idx = room.memberUids.indexOf(uid)
                    if (idx >= 0) {
                        val updatedUids = room.memberUids.toMutableList().apply { removeAt(idx) }
                        val updatedNames = room.playerNames.toMutableList().apply { if (idx < size) removeAt(idx) }
                        tx.update(
                            ref,
                            mapOf(
                                "memberUids" to updatedUids,
                                "playerNames" to updatedNames,
                                "lastActionText" to "A player left the lobby",
                                "updatedAt" to FieldValue.serverTimestamp(),
                            ),
                        )
                    }
                }
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun startRoom(roomCode: String): Result<Unit> {
        val code = roomCode.trim().uppercase()
        val docPath = "rooms/$code"
        return try {
            requireUserId()
            db.collection("rooms").document(code).update(
                mapOf(
                    "status" to "PLAYING",
                    "lastActionText" to "Game started! Good luck!",
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun submitTurnState(
        roomCode: String,
        currentTurnIndex: Int,
        diceValue: Int,
        rolled: Boolean,
        consecutiveSixes: Int,
        ludoPositions: List<Int>,
        snakesPositions: List<Int>,
        status: String,
        winnerUid: String,
        lastActionText: String,
        expectedTurnVersion: Long,
    ): Result<Unit> {
        val code = roomCode.trim().uppercase()
        val docPath = "rooms/$code"
        return try {
            requireUserId()
            db.collection("rooms").document(code).update(
                mapOf(
                    "currentTurnIndex" to currentTurnIndex.toLong(),
                    "diceValue" to diceValue.toLong(),
                    "rolled" to rolled,
                    "consecutiveSixes" to consecutiveSixes.toLong(),
                    "ludoPositions" to ludoPositions.map { it.toLong() },
                    "snakesPositions" to snakesPositions.map { it.toLong() },
                    "status" to status,
                    "winnerUid" to winnerUid.take(128),
                    "lastActionText" to lastActionText.take(120),
                    "turnVersion" to (expectedTurnVersion + 1L),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteRoom(roomCode: String): Result<Unit> {
        val code = roomCode.trim().uppercase()
        val docPath = "rooms/$code"
        return try {
            requireUserId()
            db.collection("rooms").document(code).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    /** Closes and removes a room automatically if only 1 human player remains (e.g. 1 player + 3 bots). */
    suspend fun closeRoomOnSoloLeave(room: GameRoom): Result<Boolean> {
        val code = room.roomCode.trim().uppercase()
        val docPath = "rooms/$code"
        return try {
            val uid = requireUserId()
            if (room.memberUids.size == 1 && room.hostUid == uid) {
                db.collection("rooms").document(code).delete().await()
                Result.success(true)
            } else {
                Result.success(false)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun syncFriendPresence(displayName: String?, online: Boolean): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val code = friendCodeForUid(uid)
        val docPath = "friendCodes/$code"
        return try {
            val payload = mapOf(
                "friendCode" to code,
                "userId" to uid,
                "displayName" to sanitizedDisplayName(displayName).take(40),
                "online" to online,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            db.collection("friendCodes").document(code).set(payload).await()
            Result.success(code)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    fun observeFriends(userId: String): Flow<List<FriendRecord>> = flow {
        val path = "users/$userId/friends"
        emitAll(
            db.collection("users").document(userId).collection("friends")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(FriendRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.displayName.lowercase() }
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    if (fsError != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(fsError, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeOnlinePresence(): Flow<List<FriendCodeEntry>> = flow {
        val path = "friendCodes"
        emitAll(
            db.collection("friendCodes")
                .whereEqualTo("online", true)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(FriendCodeEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    if (fsError != null && auth.currentUser != null) {
                        handleFirestoreError(fsError, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun addFriendByCode(rawCode: String): Result<FriendRecord> {
        val code = rawCode.trim().uppercase().filter { it.isLetterOrDigit() }
        if (!code.matches(Regex("^[A-Z0-9]{6}$"))) {
            return Result.failure(IllegalArgumentException("Enter a valid 6-character Friend Code."))
        }
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        if (code == friendCodeForUid(uid)) {
            return Result.failure(IllegalArgumentException("That's your own Friend Code!"))
        }
        val lookupPath = "friendCodes/$code"
        return try {
            val snap = db.collection("friendCodes").document(code).get().await()
            val entry = snap.toObject(FriendCodeEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: return Result.failure(IllegalStateException("No player found for code $code."))
            if (entry.userId == uid) {
                return Result.failure(IllegalArgumentException("That's your own Friend Code!"))
            }
            val payload = mapOf(
                "friendUid" to entry.userId,
                "displayName" to sanitizedDisplayName(entry.displayName).take(40),
                "friendCode" to entry.friendCode,
                "addedAt" to FieldValue.serverTimestamp(),
            )
            db.collection("users").document(uid).collection("friends").document(entry.userId).set(payload).await()
            Result.success(
                FriendRecord(
                    id = entry.userId,
                    friendUid = entry.userId,
                    displayName = entry.displayName,
                    friendCode = entry.friendCode,
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, lookupPath)
            Result.failure(e)
        }
    }

    suspend fun addFriendDirect(friendUid: String, displayName: String): Result<Unit> {
        val docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/friends/$friendUid"
        return try {
            val uid = requireUserId()
            if (friendUid.isBlank() || friendUid == uid) {
                return Result.failure(IllegalArgumentException("Cannot add yourself as a friend."))
            }
            val friendCode = friendCodeForUid(friendUid)
            val payload = mapOf(
                "friendUid" to friendUid,
                "displayName" to sanitizedDisplayName(displayName).take(40),
                "friendCode" to friendCode,
                "addedAt" to FieldValue.serverTimestamp(),
            )
            db.collection("users").document(uid).collection("friends").document(friendUid).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun removeFriend(friendUid: String): Result<Unit> {
        val docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/friends/$friendUid"
        return try {
            val uid = requireUserId()
            db.collection("users").document(uid).collection("friends").document(friendUid).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    fun observeIncomingInvites(userId: String): Flow<List<RoomInvite>> = flow {
        val path = "roomInvites"
        emitAll(
            db.collection("roomInvites")
                .whereEqualTo("toUid", userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(RoomInvite::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .filter { it.status == "PENDING" }
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    if (fsError != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(fsError, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun sendRoomInvite(
        toUid: String,
        fromName: String?,
        roomCode: String,
        gameType: GameType,
    ): Result<Unit> {
        val docPath = "roomInvites"
        return try {
            val uid = requireUserId()
            if (toUid.isBlank() || toUid == uid) {
                return Result.failure(IllegalArgumentException("Select a valid friend to invite."))
            }
            val code = roomCode.trim().uppercase()
            val ref = db.collection("roomInvites").document()
            val payload = mapOf(
                "fromUid" to uid,
                "fromName" to sanitizedDisplayName(fromName).take(40),
                "toUid" to toUid,
                "roomCode" to code,
                "gameType" to gameType.name,
                "status" to "PENDING",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun respondToInvite(inviteId: String, accept: Boolean): Result<Unit> {
        val docPath = "roomInvites/$inviteId"
        return try {
            requireUserId()
            db.collection("roomInvites").document(inviteId).update(
                mapOf(
                    "status" to if (accept) "ACCEPTED" else "DECLINED",
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    companion object {
        private const val CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"

        fun friendCodeForUid(uid: String): String {
            var hash = 1125899906842597L
            for (ch in uid) {
                hash = hash * 31L + ch.code.toLong()
            }
            var v = if (hash < 0L) -hash else hash
            val chars = CharArray(6)
            for (i in 0 until 6) {
                chars[i] = CODE_ALPHABET[(v % CODE_ALPHABET.length).toInt()]
                v = (v / CODE_ALPHABET.length) + (i * 17L) + 13L
            }
            return String(chars)
        }
    }
}
