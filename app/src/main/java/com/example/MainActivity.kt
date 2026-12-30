package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.GamePreferences
import com.example.data.GameRepository
import com.example.data.GameRoom
import com.example.data.LocalGamePrefs
import com.example.data.attemptAutoSignIn
import com.example.data.signOutUser
import com.example.game.FeedbackManager
import com.example.game.GameMode
import com.example.game.GameType
import com.example.game.MatchSetup
import com.example.ui.OnlineViewModel
import com.example.ui.UiState
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.GameModeSelectScreen
import com.example.ui.screens.HomePlayScreen
import com.example.ui.screens.LudoGameScreen
import com.example.ui.screens.OnlineHubScreen
import com.example.ui.screens.PlayOnlineComingSoonScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.SnakesGameScreen
import com.example.ui.theme.LudoLaddersTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch
import kotlin.random.Random

private enum class AppTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String,
) {
    PLAY("Play", Icons.Rounded.SportsEsports, Icons.Outlined.SportsEsports, "nav_play"),
    FRIENDS("Friends", Icons.Rounded.Groups, Icons.Outlined.Groups, "nav_friends"),
    PROFILE("Profile", Icons.Rounded.Person, Icons.Outlined.Person, "nav_profile"),
}

private sealed interface PlayFlow {
    data object Home : PlayFlow
    data class SelectMode(val gameType: GameType) : PlayFlow
    data class ComingSoon(val gameType: GameType) : PlayFlow
    data class FriendsLobby(val gameType: GameType) : PlayFlow
}

private val GUEST_BOT_NAMES = listOf("Nova Bot", "Atlas Bot", "Ziggy Bot")

private fun generateLocalRoomCode(): String {
    val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    return (1..6).map { chars[Random.nextInt(chars.length)] }.joinToString("")
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            LudoLaddersRoot()
        }
    }
}

@Composable
private fun LudoLaddersRoot() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefsStore = remember(context) { GamePreferences(context) }
    val localPrefs by prefsStore.prefsFlow.collectAsStateWithLifecycle(initialValue = LocalGamePrefs())
    val feedback = remember(context) { FeedbackManager(context) }
    val credentialManager = remember(context) { CredentialManager.create(context) }

    DisposableEffect(feedback) { onDispose { feedback.release() } }
    LaunchedEffect(localPrefs.soundEnabled, localPrefs.vibrationLevel) {
        feedback.soundEnabled = localPrefs.soundEnabled
        feedback.vibrationLevel = localPrefs.vibrationLevel
    }

    var currentUser by remember { mutableStateOf<FirebaseUser?>(Firebase.auth.currentUser) }
    var forceEntryScreen by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth -> currentUser = auth.currentUser }
        Firebase.auth.addAuthStateListener(listener)
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = {
                forceEntryScreen = false
                currentUser = Firebase.auth.currentUser
            },
            onUnauthenticated = {},
            scope = scope,
        )
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    LudoLaddersTheme(darkTheme = localPrefs.darkMode) {
        val user = currentUser
        when {
            user != null && !forceEntryScreen -> {
                key(user.uid) {
                    AuthenticatedAppShell(
                        currentUser = user,
                        localPrefs = localPrefs,
                        prefsStore = prefsStore,
                        feedback = feedback,
                        onSignOut = {
                            signOutUser(credentialManager, scope) {
                                scope.launch { prefsStore.clearGuestProfile() }
                                forceEntryScreen = true
                            }
                        },
                    )
                }
            }
            localPrefs.guestEnabled && !forceEntryScreen -> {
                OfflineAppShell(
                    localPrefs = localPrefs,
                    prefsStore = prefsStore,
                    feedback = feedback,
                    onRequestAuth = { forceEntryScreen = true },
                )
            }
            else -> {
                AuthScreen(
                    onAuthSuccess = {
                        forceEntryScreen = false
                        currentUser = Firebase.auth.currentUser
                    },
                    onGuestContinue = { name, dob, gender ->
                        scope.launch {
                            prefsStore.saveGuestProfile(name, dob, gender)
                            forceEntryScreen = false
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun AuthenticatedAppShell(
    currentUser: FirebaseUser,
    localPrefs: LocalGamePrefs,
    prefsStore: GamePreferences,
    feedback: FeedbackManager,
    onSignOut: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val onlineVm: OnlineViewModel = viewModel(
        key = currentUser.uid,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                OnlineViewModel(
                    repository = GameRepository(db),
                    currentUserId = currentUser.uid,
                    initialDisplayName = currentUser.displayName ?: currentUser.email?.substringBefore("@") ?: "Player",
                )
            }
        },
    )

    LaunchedEffect(currentUser.uid) {
        onlineVm.ensureProfile(localPrefs.darkMode, localPrefs.soundEnabled, localPrefs.hapticsEnabled)
    }

    val profileState by onlineVm.profileState.collectAsStateWithLifecycle()
    val roomsState by onlineVm.myRoomsState.collectAsStateWithLifecycle()
    val activeRoomState by onlineVm.activeRoomState.collectAsStateWithLifecycle()
    val activeRoomCode by onlineVm.activeRoomCode.collectAsStateWithLifecycle()
    val activeMessages by onlineVm.activeRoomMessages.collectAsStateWithLifecycle()
    val friends by onlineVm.friendsState.collectAsStateWithLifecycle()
    val onlinePresence by onlineVm.onlinePresenceState.collectAsStateWithLifecycle()
    val incomingInvites by onlineVm.incomingInvitesState.collectAsStateWithLifecycle()
    val onlineUserIds = remember(onlinePresence) { onlinePresence.map { it.userId }.toSet() }
    val busy by onlineVm.busy.collectAsStateWithLifecycle()
    val statusMessage by onlineVm.statusMessage.collectAsStateWithLifecycle()

    val cloudProfile = (profileState as? UiState.Success)?.data
    val activeRoom = (activeRoomState as? UiState.Success)?.data
    val displayName = cloudProfile?.displayName?.takeIf { it.isNotBlank() }
        ?: currentUser.displayName
        ?: "Player"
    val darkMode = localPrefs.darkMode

    DisposableEffect(currentUser.uid) {
        onDispose {
            onlineVm.setPresenceOnline(displayName, online = false)
        }
    }

    val toggleDarkMode: (Boolean) -> Unit = { enabled ->
        scope.launch { prefsStore.setDarkMode(enabled) }
        onlineVm.syncPreferences(darkMode = enabled)
    }
    val toggleSound: (Boolean) -> Unit = { enabled ->
        scope.launch { prefsStore.setSoundEnabled(enabled) }
        onlineVm.syncPreferences(soundEnabled = enabled)
    }
    val selectVibration: (com.example.game.VibrationLevel) -> Unit = { level ->
        scope.launch { prefsStore.setVibrationLevel(level) }
        onlineVm.syncPreferences(hapticsEnabled = level != com.example.game.VibrationLevel.OFF)
    }

    var currentTab by remember { mutableStateOf(AppTab.PLAY) }
    var playFlow by remember { mutableStateOf<PlayFlow>(PlayFlow.Home) }
    var activeOfflineMatch by remember { mutableStateOf<MatchSetup?>(null) }
    var enteredPlayingRoomCode by remember { mutableStateOf<String?>(null) }
    var watchingWaitingRoomCode by remember { mutableStateOf<String?>(null) }

    // 1. Active Offline Match
    activeOfflineMatch?.let { match ->
        if (match.gameType == GameType.LUDO) {
            LudoGameScreen(
                setup = match,
                darkMode = darkMode,
                feedback = feedback,
                currentUserId = currentUser.uid,
                onlineRoom = null,
                soundEnabled = localPrefs.soundEnabled,
                vibrationLevel = localPrefs.vibrationLevel,
                isOnlineAccount = true,
                myFriendCode = onlineVm.myFriendCode,
                friends = friends,
                onlineUserIds = onlineUserIds,
                onToggleSound = toggleSound,
                onSelectVibration = selectVibration,
                onAddFriendByCode = { onlineVm.addFriendByCode(it) },
                onAddPlayerAsFriend = { uid, name -> onlineVm.addFriendDirect(uid, name) },
                onToggleDarkMode = toggleDarkMode,
                onMatchFinished = { won ->
                    scope.launch { prefsStore.recordOfflineResult(isLudo = true, won = won) }
                    onlineVm.recordMatchResult(GameType.LUDO, won)
                },
                onSubmitOnlineTurn = { _, _, _, _, _, _, _, _, _ -> },
                onExit = { activeOfflineMatch = null },
            )
        } else {
            SnakesGameScreen(
                setup = match,
                darkMode = darkMode,
                feedback = feedback,
                currentUserId = currentUser.uid,
                onlineRoom = null,
                soundEnabled = localPrefs.soundEnabled,
                vibrationLevel = localPrefs.vibrationLevel,
                isOnlineAccount = true,
                myFriendCode = onlineVm.myFriendCode,
                friends = friends,
                onlineUserIds = onlineUserIds,
                onToggleSound = toggleSound,
                onSelectVibration = selectVibration,
                onAddFriendByCode = { onlineVm.addFriendByCode(it) },
                onAddPlayerAsFriend = { uid, name -> onlineVm.addFriendDirect(uid, name) },
                onToggleDarkMode = toggleDarkMode,
                onMatchFinished = { won ->
                    scope.launch { prefsStore.recordOfflineResult(isLudo = false, won = won) }
                    onlineVm.recordMatchResult(GameType.SNAKES_LADDERS, won)
                },
                onSubmitOnlineTurn = { _, _, _, _, _, _, _, _, _ -> },
                onExit = { activeOfflineMatch = null },
            )
        }
        return
    }

    // 2. Active Online Match (only launches full-screen when user explicitly plays or a watched WAITING room starts)
    val playingRoom = activeRoom?.takeIf {
        it.status != "WAITING" && enteredPlayingRoomCode == it.roomCode
    }
    if (playingRoom != null) {
        val gameType = GameType.fromRaw(playingRoom.gameType)
        val totalSeats = (playingRoom.memberUids.size + playingRoom.botCount.toInt()).coerceIn(2, 4)
        val onlineSetup = MatchSetup(
            gameType = gameType,
            mode = GameMode.ONLINE_MULTIPLAYER,
            playerCount = totalSeats,
            humanName = displayName,
            onlineRoomId = playingRoom.roomCode,
        )
        val leavePlayingRoom = {
            enteredPlayingRoomCode = null
            watchingWaitingRoomCode = null
            // Automatically close & delete solo-human + bots room on exit!
            onlineVm.leavePlayingRoom(playingRoom) {}
        }
        if (gameType == GameType.LUDO) {
            LudoGameScreen(
                setup = onlineSetup,
                darkMode = darkMode,
                feedback = feedback,
                currentUserId = currentUser.uid,
                onlineRoom = playingRoom,
                soundEnabled = localPrefs.soundEnabled,
                vibrationLevel = localPrefs.vibrationLevel,
                isOnlineAccount = true,
                myFriendCode = onlineVm.myFriendCode,
                friends = friends,
                onlineUserIds = onlineUserIds,
                chatMessages = activeMessages,
                onToggleSound = toggleSound,
                onSelectVibration = selectVibration,
                onAddFriendByCode = { onlineVm.addFriendByCode(it) },
                onAddPlayerAsFriend = { uid, name -> onlineVm.addFriendDirect(uid, name) },
                onInviteFriend = { fUid ->
                    onlineVm.sendRoomInvite(fUid, displayName, playingRoom.roomCode, gameType)
                },
                onSendChatMessage = { text ->
                    onlineVm.sendMessage(playingRoom.roomCode, displayName, text, playingRoom.memberUids)
                },
                onToggleDarkMode = toggleDarkMode,
                onMatchFinished = { won -> onlineVm.recordMatchResult(GameType.LUDO, won) },
                onSubmitOnlineTurn = { turnIdx, dice, rolled, sixes, ludoPos, status, winnerUid, text, ver ->
                    onlineVm.submitTurnState(
                        roomCode = playingRoom.roomCode,
                        currentTurnIndex = turnIdx,
                        diceValue = dice,
                        rolled = rolled,
                        consecutiveSixes = sixes,
                        ludoPositions = ludoPos,
                        snakesPositions = playingRoom.snakesPositions.map { it.toInt() },
                        status = status,
                        winnerUid = winnerUid,
                        lastActionText = text,
                        expectedTurnVersion = ver,
                    )
                },
                onExit = leavePlayingRoom,
            )
        } else {
            SnakesGameScreen(
                setup = onlineSetup,
                darkMode = darkMode,
                feedback = feedback,
                currentUserId = currentUser.uid,
                onlineRoom = playingRoom,
                soundEnabled = localPrefs.soundEnabled,
                vibrationLevel = localPrefs.vibrationLevel,
                isOnlineAccount = true,
                myFriendCode = onlineVm.myFriendCode,
                friends = friends,
                onlineUserIds = onlineUserIds,
                chatMessages = activeMessages,
                onToggleSound = toggleSound,
                onSelectVibration = selectVibration,
                onAddFriendByCode = { onlineVm.addFriendByCode(it) },
                onAddPlayerAsFriend = { uid, name -> onlineVm.addFriendDirect(uid, name) },
                onInviteFriend = { fUid ->
                    onlineVm.sendRoomInvite(fUid, displayName, playingRoom.roomCode, gameType)
                },
                onSendChatMessage = { text ->
                    onlineVm.sendMessage(playingRoom.roomCode, displayName, text, playingRoom.memberUids)
                },
                onToggleDarkMode = toggleDarkMode,
                onMatchFinished = { won -> onlineVm.recordMatchResult(GameType.SNAKES_LADDERS, won) },
                onSubmitOnlineTurn = { turnIdx, dice, rolled, sixes, snakesPos, status, winnerUid, text, ver ->
                    onlineVm.submitTurnState(
                        roomCode = playingRoom.roomCode,
                        currentTurnIndex = turnIdx,
                        diceValue = dice,
                        rolled = rolled,
                        consecutiveSixes = sixes,
                        ludoPositions = playingRoom.ludoPositions.map { it.toInt() },
                        snakesPositions = snakesPos,
                        status = status,
                        winnerUid = winnerUid,
                        lastActionText = text,
                        expectedTurnVersion = ver,
                    )
                },
                onExit = leavePlayingRoom,
            )
        }
        return
    }

    // Only auto-enter once when a room transitions WAITING -> PLAYING (never traps user after leaving/rejoining!)
    LaunchedEffect(activeRoom?.roomCode, activeRoom?.status) {
        val room = activeRoom
        if (room != null && room.status == "WAITING") {
            watchingWaitingRoomCode = room.roomCode
        } else if (room != null && room.status == "PLAYING" && watchingWaitingRoomCode == room.roomCode) {
            watchingWaitingRoomCode = null
            enteredPlayingRoomCode = room.roomCode
        }
    }

    val totalWins = ((cloudProfile?.ludoWins ?: 0L) + (cloudProfile?.snakesWins ?: 0L)).toInt()
    val totalPlayed = ((cloudProfile?.ludoPlayed ?: 0L) + (cloudProfile?.snakesPlayed ?: 0L)).toInt()

    // 3. Main Adaptive Navigation Shell (Play, Friends, Profile)
    AdaptiveTabScaffold(
        currentTab = currentTab,
        onSelectTab = { tab ->
            currentTab = tab
            if (tab != AppTab.PLAY) playFlow = PlayFlow.Home
        },
    ) { modifier ->
        when (currentTab) {
            AppTab.PLAY -> when (val step = playFlow) {
                PlayFlow.Home -> HomePlayScreen(
                    displayName = displayName,
                    darkMode = darkMode,
                    totalWins = totalWins,
                    totalPlayed = totalPlayed,
                    onToggleDarkMode = toggleDarkMode,
                    onSelectGame = { playFlow = PlayFlow.SelectMode(it) },
                    onQuickPlay = { activeOfflineMatch = it },
                    onOpenFriends = { currentTab = AppTab.FRIENDS },
                    modifier = modifier,
                )
                is PlayFlow.SelectMode -> GameModeSelectScreen(
                    gameType = step.gameType,
                    displayName = displayName,
                    onPlayOnlineComingSoon = { playFlow = PlayFlow.ComingSoon(step.gameType) },
                    onPlayWithFriends = { playFlow = PlayFlow.FriendsLobby(step.gameType) },
                    onStartLocalMatch = { activeOfflineMatch = it },
                    onBack = { playFlow = PlayFlow.Home },
                    modifier = modifier,
                )
                is PlayFlow.ComingSoon -> PlayOnlineComingSoonScreen(
                    gameType = step.gameType,
                    onGoToFriends = { playFlow = PlayFlow.FriendsLobby(step.gameType) },
                    onBack = { playFlow = PlayFlow.SelectMode(step.gameType) },
                    modifier = modifier,
                )
                is PlayFlow.FriendsLobby -> OnlineHubScreen(
                    currentUserId = currentUser.uid,
                    isGuest = false,
                    roomsState = roomsState,
                    expandedRoomCode = activeRoomCode,
                    expandedRoomMessages = activeMessages,
                    busy = busy,
                    statusMessage = statusMessage,
                    darkMode = darkMode,
                    initialGameType = step.gameType,
                    onBack = { playFlow = PlayFlow.SelectMode(step.gameType) },
                    onCreateRoom = { gameType, maxPlayers ->
                        onlineVm.createRoom(gameType, maxPlayers, displayName) { code ->
                            onlineVm.selectRoom(code)
                        }
                    },
                    onJoinRoom = { codeOrLink ->
                        onlineVm.joinRoom(codeOrLink, displayName) { code ->
                            onlineVm.selectRoom(code)
                        }
                    },
                    onSelectExpandedRoom = { onlineVm.selectRoom(it) },
                    onAddBot = { onlineVm.addBot(it) },
                    onRemoveBot = { onlineVm.removeBot(it) },
                    onSendMessage = { code, text, members ->
                        onlineVm.sendMessage(code, displayName, text, members)
                    },
                    onStartRoom = { code ->
                        onlineVm.selectRoom(code)
                        enteredPlayingRoomCode = code
                        onlineVm.startRoom(code)
                    },
                    onPlayActiveRoom = { room ->
                        onlineVm.selectRoom(room.roomCode)
                        enteredPlayingRoomCode = room.roomCode
                    },
                    onLeaveOrDeleteRoom = { code ->
                        val room = (roomsState as? UiState.Success)?.data?.firstOrNull { it.roomCode == code }
                        if (room?.hostUid == currentUser.uid) onlineVm.deleteRoom(code)
                        else onlineVm.leaveRoom(code) {}
                    },
                    onDismissMessage = { onlineVm.clearMessage() },
                    myFriendCode = onlineVm.myFriendCode,
                    friends = friends,
                    onlineUserIds = onlineUserIds,
                    incomingInvites = incomingInvites,
                    onAddFriendByCode = { onlineVm.addFriendByCode(it) },
                    onRemoveFriend = { onlineVm.removeFriend(it) },
                    onInviteFriendToRoom = { fUid, rCode, gType ->
                        onlineVm.sendRoomInvite(fUid, displayName, rCode, gType)
                    },
                    onAcceptInvite = { invite ->
                        onlineVm.acceptInvite(invite, displayName) { code -> onlineVm.selectRoom(code) }
                    },
                    onDeclineInvite = { onlineVm.declineInvite(it) },
                    modifier = modifier,
                )
            }
            AppTab.FRIENDS -> OnlineHubScreen(
                currentUserId = currentUser.uid,
                isGuest = false,
                roomsState = roomsState,
                expandedRoomCode = activeRoomCode,
                expandedRoomMessages = activeMessages,
                busy = busy,
                statusMessage = statusMessage,
                darkMode = darkMode,
                onCreateRoom = { gameType, maxPlayers ->
                    onlineVm.createRoom(gameType, maxPlayers, displayName) { code ->
                        onlineVm.selectRoom(code)
                    }
                },
                onJoinRoom = { codeOrLink ->
                    onlineVm.joinRoom(codeOrLink, displayName) { code ->
                        onlineVm.selectRoom(code)
                    }
                },
                onSelectExpandedRoom = { onlineVm.selectRoom(it) },
                onAddBot = { onlineVm.addBot(it) },
                onRemoveBot = { onlineVm.removeBot(it) },
                onSendMessage = { code, text, members ->
                    onlineVm.sendMessage(code, displayName, text, members)
                },
                onStartRoom = { code ->
                    onlineVm.selectRoom(code)
                    enteredPlayingRoomCode = code
                    onlineVm.startRoom(code)
                },
                onPlayActiveRoom = { room ->
                    onlineVm.selectRoom(room.roomCode)
                    enteredPlayingRoomCode = room.roomCode
                },
                onLeaveOrDeleteRoom = { code ->
                    val room = (roomsState as? UiState.Success)?.data?.firstOrNull { it.roomCode == code }
                    if (room?.hostUid == currentUser.uid) onlineVm.deleteRoom(code)
                    else onlineVm.leaveRoom(code) {}
                },
                onDismissMessage = { onlineVm.clearMessage() },
                myFriendCode = onlineVm.myFriendCode,
                friends = friends,
                onlineUserIds = onlineUserIds,
                incomingInvites = incomingInvites,
                onAddFriendByCode = { onlineVm.addFriendByCode(it) },
                onRemoveFriend = { onlineVm.removeFriend(it) },
                onInviteFriendToRoom = { fUid, rCode, gType ->
                    onlineVm.sendRoomInvite(fUid, displayName, rCode, gType)
                },
                onAcceptInvite = { invite ->
                    onlineVm.acceptInvite(invite, displayName) { code -> onlineVm.selectRoom(code) }
                },
                onDeclineInvite = { onlineVm.declineInvite(it) },
                modifier = modifier,
            )
            AppTab.PROFILE -> ProfileScreen(
                displayName = displayName,
                isSignedIn = true,
                email = currentUser.email,
                darkMode = darkMode,
                soundEnabled = cloudProfile?.soundEnabled ?: localPrefs.soundEnabled,
                vibrationLevel = localPrefs.vibrationLevel,
                ludoWins = (cloudProfile?.ludoWins ?: localPrefs.localLudoWins.toLong()).toInt(),
                ludoPlayed = (cloudProfile?.ludoPlayed ?: localPrefs.localLudoPlayed.toLong()).toInt(),
                snakesWins = (cloudProfile?.snakesWins ?: localPrefs.localSnakesWins.toLong()).toInt(),
                snakesPlayed = (cloudProfile?.snakesPlayed ?: localPrefs.localSnakesPlayed.toLong()).toInt(),
                onSaveDisplayName = { onlineVm.syncPreferences(displayName = it) },
                onToggleDarkMode = toggleDarkMode,
                onToggleSound = toggleSound,
                onSelectVibration = { level ->
                    selectVibration(level)
                    feedback.previewVibration(level)
                },
                onSignInRequested = {},
                onSignOutRequested = onSignOut,
                modifier = modifier,
            )
        }
    }
}

@Composable
private fun OfflineAppShell(
    localPrefs: LocalGamePrefs,
    prefsStore: GamePreferences,
    feedback: FeedbackManager,
    onRequestAuth: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val guestUid = "guest_local"
    val guestDisplayName = localPrefs.guestName.ifBlank { "Guest" }
    val darkMode = localPrefs.darkMode
    val toggleDarkMode: (Boolean) -> Unit = { enabled ->
        scope.launch { prefsStore.setDarkMode(enabled) }
    }

    var currentTab by remember { mutableStateOf(AppTab.PLAY) }
    var playFlow by remember { mutableStateOf<PlayFlow>(PlayFlow.Home) }
    var activeOfflineMatch by remember { mutableStateOf<MatchSetup?>(null) }

    // Guest-created local rooms with room code, seats, and per-seat bots right inside Your Rooms
    var guestRooms by remember { mutableStateOf<List<GameRoom>>(emptyList()) }
    var expandedGuestRoomCode by remember { mutableStateOf<String?>(null) }
    var guestStatusMessage by remember { mutableStateOf<String?>(null) }

    fun createGuestRoom(gameType: GameType, maxPlayers: Int) {
        val code = generateLocalRoomCode()
        val room = GameRoom(
            id = code,
            roomCode = code,
            hostUid = guestUid,
            gameType = gameType.name,
            status = "WAITING",
            maxPlayers = maxPlayers.toLong(),
            memberUids = listOf(guestUid),
            playerNames = listOf(guestDisplayName),
            botCount = 0L,
            botNames = emptyList(),
        )
        guestRooms = listOf(room) + guestRooms
        expandedGuestRoomCode = code
        guestStatusMessage = null
    }

    fun joinGuestRoom(codeOrLink: String) {
        val clean = Regex("([A-Z0-9]{6})$").find(codeOrLink.trim().uppercase())?.value
            ?: codeOrLink.trim().uppercase()
        val match = guestRooms.firstOrNull { it.roomCode == clean }
        if (match != null) {
            expandedGuestRoomCode = match.roomCode
            guestStatusMessage = null
        } else {
            guestStatusMessage = "No local room found for $clean. Sign in with Google Play below to join online rooms across devices."
        }
    }

    fun addGuestBot(code: String) {
        guestRooms = guestRooms.map { room ->
            if (room.roomCode == code && (room.memberUids.size + room.botCount.toInt()) < room.maxPlayers.toInt()) {
                val nextBot = GUEST_BOT_NAMES.getOrElse(room.botCount.toInt()) { "Bot ${room.botCount + 1}" }
                room.copy(botCount = room.botCount + 1, botNames = room.botNames + nextBot)
            } else room
        }
    }

    fun removeGuestBot(code: String) {
        guestRooms = guestRooms.map { room ->
            if (room.roomCode == code && room.botCount > 0) {
                room.copy(botCount = room.botCount - 1, botNames = room.botNames.dropLast(1))
            } else room
        }
    }

    var activeGuestRoomCode by remember { mutableStateOf<String?>(null) }

    fun startGuestRoom(room: GameRoom) {
        val seats = (room.memberUids.size + room.botCount.toInt()).coerceIn(2, 4)
        activeGuestRoomCode = room.roomCode
        activeOfflineMatch = MatchSetup(
            gameType = GameType.fromRaw(room.gameType),
            mode = GameMode.OFFLINE_BOTS,
            playerCount = seats,
            humanName = guestDisplayName,
            onlineRoomId = room.roomCode,
        )
    }

    val exitGuestMatch = {
        val roomCode = activeGuestRoomCode
        if (roomCode != null) {
            val room = guestRooms.firstOrNull { it.roomCode == roomCode }
            // Automatically close solo human + bots guest room when leaving!
            if (room != null && room.memberUids.size == 1 && room.botCount >= 1L) {
                guestRooms = guestRooms.filterNot { it.roomCode == roomCode }
                if (expandedGuestRoomCode == roomCode) expandedGuestRoomCode = null
                guestStatusMessage = "Room $roomCode closed because you left a solo bot match. Create a new room to play again."
            }
            activeGuestRoomCode = null
        }
        activeOfflineMatch = null
    }

    activeOfflineMatch?.let { match ->
        if (match.gameType == GameType.LUDO) {
            LudoGameScreen(
                setup = match,
                darkMode = darkMode,
                feedback = feedback,
                currentUserId = null,
                onlineRoom = null,
                soundEnabled = localPrefs.soundEnabled,
                vibrationLevel = localPrefs.vibrationLevel,
                isOnlineAccount = false,
                onToggleSound = { enabled -> scope.launch { prefsStore.setSoundEnabled(enabled) } },
                onSelectVibration = { level ->
                    scope.launch { prefsStore.setVibrationLevel(level) }
                    feedback.previewVibration(level)
                },
                onToggleDarkMode = toggleDarkMode,
                onMatchFinished = { won -> scope.launch { prefsStore.recordOfflineResult(true, won) } },
                onSubmitOnlineTurn = { _, _, _, _, _, _, _, _, _ -> },
                onExit = exitGuestMatch,
            )
        } else {
            SnakesGameScreen(
                setup = match,
                darkMode = darkMode,
                feedback = feedback,
                currentUserId = null,
                onlineRoom = null,
                soundEnabled = localPrefs.soundEnabled,
                vibrationLevel = localPrefs.vibrationLevel,
                isOnlineAccount = false,
                onToggleSound = { enabled -> scope.launch { prefsStore.setSoundEnabled(enabled) } },
                onSelectVibration = { level ->
                    scope.launch { prefsStore.setVibrationLevel(level) }
                    feedback.previewVibration(level)
                },
                onToggleDarkMode = toggleDarkMode,
                onMatchFinished = { won -> scope.launch { prefsStore.recordOfflineResult(false, won) } },
                onSubmitOnlineTurn = { _, _, _, _, _, _, _, _, _ -> },
                onExit = exitGuestMatch,
            )
        }
        return
    }

    val totalWins = localPrefs.localLudoWins + localPrefs.localSnakesWins
    val totalPlayed = localPrefs.localLudoPlayed + localPrefs.localSnakesPlayed

    AdaptiveTabScaffold(
        currentTab = currentTab,
        onSelectTab = { tab ->
            currentTab = tab
            if (tab != AppTab.PLAY) playFlow = PlayFlow.Home
        },
    ) { modifier ->
        when (currentTab) {
            AppTab.PLAY -> when (val step = playFlow) {
                PlayFlow.Home -> HomePlayScreen(
                    displayName = guestDisplayName,
                    darkMode = darkMode,
                    totalWins = totalWins,
                    totalPlayed = totalPlayed,
                    onToggleDarkMode = toggleDarkMode,
                    onSelectGame = { playFlow = PlayFlow.SelectMode(it) },
                    onQuickPlay = { activeOfflineMatch = it },
                    onOpenFriends = { currentTab = AppTab.FRIENDS },
                    modifier = modifier,
                )
                is PlayFlow.SelectMode -> GameModeSelectScreen(
                    gameType = step.gameType,
                    displayName = guestDisplayName,
                    onPlayOnlineComingSoon = { playFlow = PlayFlow.ComingSoon(step.gameType) },
                    onPlayWithFriends = { playFlow = PlayFlow.FriendsLobby(step.gameType) },
                    onStartLocalMatch = { activeOfflineMatch = it },
                    onBack = { playFlow = PlayFlow.Home },
                    modifier = modifier,
                )
                is PlayFlow.ComingSoon -> PlayOnlineComingSoonScreen(
                    gameType = step.gameType,
                    onGoToFriends = { playFlow = PlayFlow.FriendsLobby(step.gameType) },
                    onBack = { playFlow = PlayFlow.SelectMode(step.gameType) },
                    modifier = modifier,
                )
                is PlayFlow.FriendsLobby -> OnlineHubScreen(
                    currentUserId = guestUid,
                    isGuest = true,
                    roomsState = UiState.Success(guestRooms),
                    expandedRoomCode = expandedGuestRoomCode,
                    expandedRoomMessages = emptyList(),
                    busy = false,
                    statusMessage = guestStatusMessage,
                    darkMode = darkMode,
                    initialGameType = step.gameType,
                    onBack = { playFlow = PlayFlow.SelectMode(step.gameType) },
                    onCreateRoom = { gt, max -> createGuestRoom(gt, max) },
                    onJoinRoom = { code -> joinGuestRoom(code) },
                    onSelectExpandedRoom = { expandedGuestRoomCode = it },
                    onAddBot = { addGuestBot(it) },
                    onRemoveBot = { removeGuestBot(it) },
                    onSendMessage = { _, _, _ -> },
                    onStartRoom = { code -> guestRooms.firstOrNull { it.roomCode == code }?.let(::startGuestRoom) },
                    onPlayActiveRoom = { room -> startGuestRoom(room) },
                    onLeaveOrDeleteRoom = { code ->
                        guestRooms = guestRooms.filterNot { it.roomCode == code }
                        if (expandedGuestRoomCode == code) expandedGuestRoomCode = null
                    },
                    onDismissMessage = { guestStatusMessage = null },
                    modifier = modifier,
                )
            }
            AppTab.FRIENDS -> OnlineHubScreen(
                currentUserId = guestUid,
                isGuest = true,
                roomsState = UiState.Success(guestRooms),
                expandedRoomCode = expandedGuestRoomCode,
                expandedRoomMessages = emptyList(),
                busy = false,
                statusMessage = guestStatusMessage,
                darkMode = darkMode,
                onCreateRoom = { gt, max -> createGuestRoom(gt, max) },
                onJoinRoom = { code -> joinGuestRoom(code) },
                onSelectExpandedRoom = { expandedGuestRoomCode = it },
                onAddBot = { addGuestBot(it) },
                onRemoveBot = { removeGuestBot(it) },
                onSendMessage = { _, _, _ -> },
                onStartRoom = { code -> guestRooms.firstOrNull { it.roomCode == code }?.let(::startGuestRoom) },
                onPlayActiveRoom = { room -> startGuestRoom(room) },
                onLeaveOrDeleteRoom = { code ->
                    guestRooms = guestRooms.filterNot { it.roomCode == code }
                    if (expandedGuestRoomCode == code) expandedGuestRoomCode = null
                },
                onDismissMessage = { guestStatusMessage = null },
                modifier = modifier,
            )
            AppTab.PROFILE -> ProfileScreen(
                displayName = guestDisplayName,
                isSignedIn = false,
                email = null,
                guestDob = localPrefs.guestDob,
                guestGender = localPrefs.guestGender,
                darkMode = darkMode,
                soundEnabled = localPrefs.soundEnabled,
                vibrationLevel = localPrefs.vibrationLevel,
                ludoWins = localPrefs.localLudoWins,
                ludoPlayed = localPrefs.localLudoPlayed,
                snakesWins = localPrefs.localSnakesWins,
                snakesPlayed = localPrefs.localSnakesPlayed,
                onSaveDisplayName = {},
                onToggleDarkMode = toggleDarkMode,
                onToggleSound = { enabled -> scope.launch { prefsStore.setSoundEnabled(enabled) } },
                onSelectVibration = { level ->
                    scope.launch { prefsStore.setVibrationLevel(level) }
                    feedback.previewVibration(level)
                },
                onSignInRequested = onRequestAuth,
                onSignOutRequested = {},
                modifier = modifier,
            )
        }
    }
}

@Composable
private fun AdaptiveTabScaffold(
    currentTab: AppTab,
    onSelectTab: (AppTab) -> Unit,
    content: @Composable (Modifier) -> Unit,
) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp
        if (useRail) {
            Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    NavigationRail {
                        AppTab.entries.forEach { tab ->
                            val selected = tab == currentTab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { onSelectTab(tab) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label,
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag(tab.tag),
                            )
                        }
                    }
                    content(Modifier.weight(1f).fillMaxSize())
                }
            }
        } else {
            Scaffold(
                modifier = Modifier.fillMaxSize(),
                bottomBar = {
                    NavigationBar {
                        AppTab.entries.forEach { tab ->
                            val selected = tab == currentTab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { onSelectTab(tab) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label,
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag(tab.tag),
                            )
                        }
                    }
                },
            ) { innerPadding ->
                content(Modifier.fillMaxSize().padding(innerPadding))
            }
        }
    }
}
