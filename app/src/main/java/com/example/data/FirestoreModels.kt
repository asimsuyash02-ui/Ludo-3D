package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Player",
    val darkMode: Boolean = false,
    val soundEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val ludoWins: Long = 0L,
    val ludoPlayed: Long = 0L,
    val snakesWins: Long = 0L,
    val snakesPlayed: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class GameRoom(
    @DocumentId val id: String = "",
    val roomCode: String = "",
    val hostUid: String = "",
    val gameType: String = "LUDO",
    val status: String = "WAITING",
    val maxPlayers: Long = 4L,
    val memberUids: List<String> = emptyList(),
    val playerNames: List<String> = emptyList(),
    val botCount: Long = 0L,
    val botNames: List<String> = emptyList(),
    val currentTurnIndex: Long = 0L,
    val diceValue: Long = 0L,
    val rolled: Boolean = false,
    val consecutiveSixes: Long = 0L,
    val ludoPositions: List<Long> = List(16) { -1L },
    val snakesPositions: List<Long> = List(4) { 0L },
    val winnerUid: String = "",
    val lastActionText: String = "",
    val turnVersion: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val senderUid: String = "",
    val senderName: String = "",
    val text: String = "",
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class FriendCodeEntry(
    @DocumentId val id: String = "",
    val friendCode: String = "",
    val userId: String = "",
    val displayName: String = "Player",
    val online: Boolean = false,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class FriendRecord(
    @DocumentId val id: String = "",
    val friendUid: String = "",
    val displayName: String = "Friend",
    val friendCode: String = "",
    @ServerTimestamp val addedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class RoomInvite(
    @DocumentId val id: String = "",
    val fromUid: String = "",
    val fromName: String = "Friend",
    val toUid: String = "",
    val roomCode: String = "",
    val gameType: String = "LUDO",
    val status: String = "PENDING",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)
