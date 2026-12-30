package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ChatMessage
import com.example.data.FriendCodeEntry
import com.example.data.FriendRecord
import com.example.data.GameRepository
import com.example.data.GameRoom
import com.example.data.RoomInvite
import com.example.data.UserProfile
import com.example.game.GameType
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

class OnlineViewModel(
    private val repository: GameRepository,
    val currentUserId: String,
    private val initialDisplayName: String?,
) : ViewModel() {

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    private val _activeRoomCode = MutableStateFlow<String?>(null)
    val activeRoomCode: StateFlow<String?> = _activeRoomCode.asStateFlow()

    val profileState: StateFlow<UiState<UserProfile?>> = repository.observeUserProfile(currentUserId)
        .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
        .catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            val root = fsError ?: error
            Log.w(TAG, "Profile observe error", root)
            emit(UiState.Error(root.message ?: "Failed to load profile"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val myRoomsState: StateFlow<UiState<List<GameRoom>>> = repository.observeMyRooms(currentUserId)
        .map<List<GameRoom>, UiState<List<GameRoom>>> { UiState.Success(it) }
        .catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            val root = fsError ?: error
            Log.w(TAG, "Rooms observe error", root)
            emit(UiState.Error(root.message ?: "Failed to load rooms"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    @OptIn(ExperimentalCoroutinesApi::class)
    val activeRoomState: StateFlow<UiState<GameRoom?>> = _activeRoomCode
        .flatMapLatest { code ->
            if (code.isNullOrBlank()) {
                flowOf<UiState<GameRoom?>>(UiState.Success(null))
            } else {
                repository.observeRoom(code)
                    .map<GameRoom?, UiState<GameRoom?>> { UiState.Success(it) }
                    .catch { error ->
                        val fsError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (fsError == null && error is CancellationException) throw error
                        val root = fsError ?: error
                        Log.w(TAG, "Active room observe error", root)
                        emit(UiState.Error(root.message ?: "Connection lost"))
                    }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Success(null))

    @OptIn(ExperimentalCoroutinesApi::class)
    val activeRoomMessages: StateFlow<List<ChatMessage>> = _activeRoomCode
        .flatMapLatest { code ->
            if (code.isNullOrBlank()) {
                flowOf(emptyList())
            } else {
                repository.observeRoomMessages(code, currentUserId)
                    .catch { error ->
                        val fsError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (fsError == null && error is CancellationException) throw error
                        emit(emptyList())
                    }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val myFriendCode: String = GameRepository.friendCodeForUid(currentUserId)

    val friendsState: StateFlow<List<FriendRecord>> = repository.observeFriends(currentUserId)
        .catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val onlinePresenceState: StateFlow<List<FriendCodeEntry>> = repository.observeOnlinePresence()
        .catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val incomingInvitesState: StateFlow<List<RoomInvite>> = repository.observeIncomingInvites(currentUserId)
        .catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    fun ensureProfile(darkMode: Boolean, soundEnabled: Boolean, hapticsEnabled: Boolean) {
        viewModelScope.launch {
            repository.ensureUserProfile(initialDisplayName, darkMode, soundEnabled, hapticsEnabled)
            repository.syncFriendPresence(initialDisplayName, online = true)
        }
    }

    fun setPresenceOnline(displayName: String?, online: Boolean) {
        viewModelScope.launch {
            repository.syncFriendPresence(displayName, online)
        }
    }

    fun selectRoom(code: String?) {
        _activeRoomCode.value = code?.trim()?.uppercase()?.takeIf { it.isNotBlank() }
    }

    fun clearMessage() {
        _statusMessage.value = null
    }

    fun createRoom(gameType: GameType, maxPlayers: Int, hostName: String, onCreated: (String) -> Unit) {
        viewModelScope.launch {
            _busy.value = true
            val result = repository.createRoom(gameType, maxPlayers, hostName)
            _busy.value = false
            result.onSuccess { code ->
                _activeRoomCode.value = code
                onCreated(code)
            }.onFailure { err ->
                _statusMessage.value = err.message ?: "Could not create room."
            }
        }
    }

    fun joinRoom(codeOrLink: String, playerName: String, onJoined: (String) -> Unit) {
        viewModelScope.launch {
            _busy.value = true
            val result = repository.joinRoom(codeOrLink, playerName)
            _busy.value = false
            result.onSuccess { joinedCode ->
                _activeRoomCode.value = joinedCode
                onJoined(joinedCode)
            }.onFailure { err ->
                _statusMessage.value = err.message ?: "Could not join room."
            }
        }
    }

    fun addBot(code: String) {
        viewModelScope.launch {
            repository.addBotToRoom(code).onFailure {
                _statusMessage.value = it.message ?: "Could not add bot."
            }
        }
    }

    fun removeBot(code: String) {
        viewModelScope.launch {
            repository.removeBotFromRoom(code).onFailure {
                _statusMessage.value = it.message ?: "Could not remove bot."
            }
        }
    }

    fun sendMessage(code: String, senderName: String, text: String, memberUids: List<String>) {
        viewModelScope.launch {
            repository.sendRoomMessage(code, senderName, text, memberUids).onFailure {
                _statusMessage.value = it.message ?: "Message failed to send."
            }
        }
    }

    fun startRoom(code: String) {
        viewModelScope.launch {
            _busy.value = true
            val result = repository.startRoom(code)
            _busy.value = false
            result.onFailure { err ->
                _statusMessage.value = err.message ?: "Could not start game."
            }
        }
    }

    fun leaveRoom(code: String, onLeft: () -> Unit) {
        viewModelScope.launch {
            _busy.value = true
            repository.leaveWaitingRoom(code)
            _activeRoomCode.value = null
            _busy.value = false
            onLeft()
        }
    }

    fun submitTurnState(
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
    ) {
        viewModelScope.launch {
            repository.submitTurnState(
                roomCode = roomCode,
                currentTurnIndex = currentTurnIndex,
                diceValue = diceValue,
                rolled = rolled,
                consecutiveSixes = consecutiveSixes,
                ludoPositions = ludoPositions,
                snakesPositions = snakesPositions,
                status = status,
                winnerUid = winnerUid,
                lastActionText = lastActionText,
                expectedTurnVersion = expectedTurnVersion,
            ).onFailure { err ->
                _statusMessage.value = err.message ?: "Turn sync failed."
            }
        }
    }

    fun deleteRoom(code: String) {
        viewModelScope.launch {
            repository.deleteRoom(code).onSuccess {
                if (_activeRoomCode.value == code) _activeRoomCode.value = null
            }.onFailure { err ->
                _statusMessage.value = err.message ?: "Could not delete room."
            }
        }
    }

    fun leavePlayingRoom(room: GameRoom, onDone: (closedRoom: Boolean) -> Unit) {
        viewModelScope.launch {
            val closed = repository.closeRoomOnSoloLeave(room).getOrDefault(false)
            _activeRoomCode.value = null
            if (closed) {
                _statusMessage.value = "Room ${room.roomCode} closed because you left a solo bot match. Create a new room to play again."
            }
            onDone(closed)
        }
    }

    fun addFriendByCode(code: String, onResult: (String) -> Unit = {}) {
        viewModelScope.launch {
            repository.addFriendByCode(code)
                .onSuccess { friend ->
                    val msg = "Added ${friend.displayName} as a friend!"
                    _statusMessage.value = msg
                    onResult(msg)
                }
                .onFailure { err ->
                    val msg = err.message ?: "Could not add friend."
                    _statusMessage.value = msg
                    onResult(msg)
                }
        }
    }

    fun addFriendDirect(friendUid: String, displayName: String, onResult: (String) -> Unit = {}) {
        viewModelScope.launch {
            repository.addFriendDirect(friendUid, displayName)
                .onSuccess {
                    val msg = "Added $displayName as a friend!"
                    _statusMessage.value = msg
                    onResult(msg)
                }
                .onFailure { err ->
                    val msg = err.message ?: "Could not add friend."
                    _statusMessage.value = msg
                    onResult(msg)
                }
        }
    }

    fun removeFriend(friendUid: String) {
        viewModelScope.launch {
            repository.removeFriend(friendUid).onFailure {
                _statusMessage.value = it.message ?: "Could not remove friend."
            }
        }
    }

    fun sendRoomInvite(toUid: String, fromName: String, roomCode: String, gameType: GameType, onResult: (String) -> Unit = {}) {
        viewModelScope.launch {
            repository.sendRoomInvite(toUid, fromName, roomCode, gameType)
                .onSuccess {
                    val msg = "Invite sent for room $roomCode!"
                    _statusMessage.value = msg
                    onResult(msg)
                }
                .onFailure { err ->
                    val msg = err.message ?: "Could not send invite."
                    _statusMessage.value = msg
                    onResult(msg)
                }
        }
    }

    fun acceptInvite(invite: RoomInvite, playerName: String, onJoined: (String) -> Unit) {
        viewModelScope.launch {
            _busy.value = true
            repository.respondToInvite(invite.id, accept = true)
            val result = repository.joinRoom(invite.roomCode, playerName)
            _busy.value = false
            result.onSuccess { code ->
                _activeRoomCode.value = code
                onJoined(code)
            }.onFailure { err ->
                _statusMessage.value = err.message ?: "Room is no longer available."
            }
        }
    }

    fun declineInvite(inviteId: String) {
        viewModelScope.launch {
            repository.respondToInvite(inviteId, accept = false)
        }
    }

    fun syncPreferences(
        darkMode: Boolean? = null,
        soundEnabled: Boolean? = null,
        hapticsEnabled: Boolean? = null,
        displayName: String? = null,
    ) {
        viewModelScope.launch {
            repository.updateUserPreferences(darkMode, soundEnabled, hapticsEnabled, displayName)
            if (displayName != null) {
                repository.syncFriendPresence(displayName, online = true)
            }
        }
    }

    fun recordMatchResult(gameType: GameType, won: Boolean) {
        viewModelScope.launch {
            repository.recordMatchStats(gameType, won)
        }
    }

    companion object {
        private const val TAG = "OnlineViewModel"
    }
}
