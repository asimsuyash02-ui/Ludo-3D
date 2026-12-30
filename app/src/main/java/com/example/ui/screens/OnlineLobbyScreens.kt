package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import com.example.data.ChatMessage
import com.example.data.FriendRecord
import com.example.data.GameRoom
import com.example.data.RoomInvite
import com.example.data.onGoogleSignInClicked
import com.example.game.GameType
import com.example.game.LudoEngine
import com.example.ui.UiState
import com.example.ui.components.QUICK_GAME_EMOJIS
import com.example.ui.theme.boardPaletteFor
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Check

private enum class FriendsAction { NONE, CREATE, JOIN }

private fun roomInviteLink(roomCode: String): String = "https://ludoladders.app/join/$roomCode"

private fun extractDisplayCode(raw: String): String {
    val cleaned = raw.trim().uppercase()
    val match = Regex("([A-Z0-9]{6})$").find(cleaned)
    return match?.value ?: cleaned.filter { it.isLetterOrDigit() }.take(6)
}

/**
 * Play With Friends hub for both Google-signed-in and Guest users.
 * Creating a room NEVER opens a full-screen waiting popup; it scrolls smoothly
 * down to "Your Rooms" where the host sees every seat with per-seat +Bot / Remove
 * buttons, invite code & link, inline chat, and Start Match right inside the card.
 */
@Composable
fun OnlineHubScreen(
    currentUserId: String,
    isGuest: Boolean,
    roomsState: UiState<List<GameRoom>>,
    expandedRoomCode: String?,
    expandedRoomMessages: List<ChatMessage>,
    busy: Boolean,
    statusMessage: String?,
    darkMode: Boolean,
    initialGameType: GameType = GameType.LUDO,
    onBack: (() -> Unit)? = null,
    onAuthSuccess: () -> Unit = {},
    onCreateRoom: (GameType, Int) -> Unit,
    onJoinRoom: (String) -> Unit,
    onSelectExpandedRoom: (String?) -> Unit,
    onAddBot: (String) -> Unit,
    onRemoveBot: (String) -> Unit,
    onSendMessage: (roomCode: String, text: String, memberUids: List<String>) -> Unit,
    onStartRoom: (String) -> Unit,
    onPlayActiveRoom: (GameRoom) -> Unit,
    onLeaveOrDeleteRoom: (String) -> Unit,
    onDismissMessage: () -> Unit,
    myFriendCode: String = "",
    friends: List<FriendRecord> = emptyList(),
    onlineUserIds: Set<String> = emptySet(),
    incomingInvites: List<RoomInvite> = emptyList(),
    onAddFriendByCode: (String) -> Unit = {},
    onRemoveFriend: (String) -> Unit = {},
    onInviteFriendToRoom: (friendUid: String, roomCode: String, gameType: GameType) -> Unit = { _, _, _ -> },
    onAcceptInvite: (RoomInvite) -> Unit = {},
    onDeclineInvite: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val scrollState = rememberScrollState()

    var activeAction by remember { mutableStateOf(FriendsAction.NONE) }
    var selectedGame by remember(initialGameType) { mutableStateOf(initialGameType) }
    var maxPlayers by remember { mutableIntStateOf(4) }
    var joinInput by remember { mutableStateOf("") }
    var yourRoomsY by remember { mutableIntStateOf(0) }
    var scrollTrigger by remember { mutableIntStateOf(0) }
    var signInLoading by remember { mutableStateOf(false) }
    var signInError by remember { mutableStateOf<String?>(null) }

    val palette = boardPaletteFor(darkMode)
    val cardBorder = if (darkMode) Color(0xFF3E3E48) else MaterialTheme.colorScheme.outlineVariant

    LaunchedEffect(scrollTrigger) {
        if (scrollTrigger > 0 && yourRoomsY > 0) {
            scrollState.animateScrollTo(yourRoomsY.coerceAtMost(scrollState.maxValue))
        }
    }

    BackHandler(enabled = activeAction != FriendsAction.NONE || onBack != null) {
        if (activeAction != FriendsAction.NONE) activeAction = FriendsAction.NONE
        else onBack?.invoke()
    }

    fun launchGoogleSignIn() {
        signInLoading = true
        signInError = null
        onGoogleSignInClicked(
            context = context,
            credentialManager = credentialManager,
            scope = scope,
            onAuthSuccess = {
                signInLoading = false
                onAuthSuccess()
            },
            onAuthError = { msg ->
                signInLoading = false
                signInError = msg
            },
            onAuthCancelled = { signInLoading = false },
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(horizontal = 18.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(modifier = Modifier.widthIn(max = 600.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (onBack != null || activeAction != FriendsAction.NONE) {
                    IconButton(
                        onClick = {
                            if (activeAction != FriendsAction.NONE) activeAction = FriendsAction.NONE
                            else onBack?.invoke()
                        },
                        modifier = Modifier.testTag("friends_back_button"),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                }
                Text(
                    text = "Play With Friends",
                    style = MaterialTheme.typography.displayMedium,
                    modifier = Modifier.weight(1f),
                )
            }
            Text(
                text = if (isGuest) {
                    "Guest Mode: Create a room & add bots right below, or sign in with Google Play for cross-device friends."
                } else {
                    "Create a room, add bots per seat, chat below, and start when ready."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            statusMessage?.let { msg ->
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onDismissMessage),
                ) {
                    Text(
                        text = "$msg  (Tap to dismiss)",
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Incoming room invites banner
            if (!isGuest && incomingInvites.isNotEmpty()) {
                incomingInvites.forEach { invite ->
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(12.dp),
                        ) {
                            Icon(Icons.Rounded.Casino, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(26.dp))
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${invite.fromName} invited you!",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                                Text(
                                    text = "${GameType.fromRaw(invite.gameType).label} • Room ${invite.roomCode}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                                )
                            }
                            TextButtonOrDecline(onClick = { onDeclineInvite(invite.id) })
                            Spacer(modifier = Modifier.width(4.dp))
                            Button(
                                onClick = { onAcceptInvite(invite) },
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = ButtonDefaults.TextButtonContentPadding,
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("accept_invite_${invite.roomCode}"),
                            ) {
                                Text("Join")
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            // Primary 2-option choice: CREATE ROOM & JOIN ROOM
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                val createSelected = activeAction == FriendsAction.CREATE
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = if (createSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(if (createSelected) 0.dp else 1.5.dp, cardBorder),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("pick_create_room_card")
                        .clickable { activeAction = FriendsAction.CREATE },
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(vertical = 18.dp, horizontal = 12.dp),
                    ) {
                        Icon(
                            Icons.Rounded.Add,
                            null,
                            tint = if (createSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(30.dp),
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "CREATE ROOM",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (createSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = if (isGuest) "Local Room + Bots" else "Host & invite",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (createSelected) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                val joinSelected = activeAction == FriendsAction.JOIN
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = if (joinSelected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(if (joinSelected) 0.dp else 1.5.dp, cardBorder),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("pick_join_room_card")
                        .clickable { activeAction = FriendsAction.JOIN },
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(vertical = 18.dp, horizontal = 12.dp),
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.Login,
                            null,
                            tint = if (joinSelected) MaterialTheme.colorScheme.onSecondary else MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(30.dp),
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "JOIN ROOM",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (joinSelected) MaterialTheme.colorScheme.onSecondary else MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "Enter code / link",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (joinSelected) MaterialTheme.colorScheme.onSecondary.copy(alpha = 0.85f)
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            if (activeAction == FriendsAction.CREATE) {
                Spacer(modifier = Modifier.height(14.dp))
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.5.dp, cardBorder),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Game & Seats", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = selectedGame == GameType.LUDO,
                                onClick = { selectedGame = GameType.LUDO },
                                label = { Text("Ludo") },
                                modifier = Modifier.testTag("online_pick_ludo"),
                            )
                            FilterChip(
                                selected = selectedGame == GameType.SNAKES_LADDERS,
                                onClick = { selectedGame = GameType.SNAKES_LADDERS },
                                label = { Text("Snakes & Ladders") },
                                modifier = Modifier.testTag("online_pick_snakes"),
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(2, 3, 4).forEach { count ->
                                FilterChip(
                                    selected = maxPlayers == count,
                                    onClick = { maxPlayers = count },
                                    label = { Text("$count Players") },
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(
                            onClick = {
                                onCreateRoom(selectedGame, maxPlayers)
                                activeAction = FriendsAction.NONE
                                scrollTrigger++
                            },
                            enabled = !busy,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("create_room_button"),
                        ) {
                            if (busy) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    strokeWidth = 2.dp,
                                )
                            } else {
                                Icon(Icons.Rounded.Casino, null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Create Room Below")
                            }
                        }
                    }
                }
            }

            if (activeAction == FriendsAction.JOIN) {
                val parsed = extractDisplayCode(joinInput)
                Spacer(modifier = Modifier.height(14.dp))
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.5.dp, cardBorder),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Join With Code or Link", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedTextField(
                            value = joinInput,
                            onValueChange = { joinInput = it.take(80) },
                            label = { Text("Room Code or Invite Link") },
                            placeholder = { Text("ABC234") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("join_room_code_input"),
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        if (isGuest) {
                            Button(
                                onClick = {
                                    // Try joining local guest room first; otherwise prompt Google Sign-In
                                    onJoinRoom(joinInput)
                                    scrollTrigger++
                                },
                                enabled = !busy && parsed.length == 6,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("join_room_button"),
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.Login, null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(if (parsed.length == 6) "Find Room $parsed" else "Enter 6-char Code")
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            OutlinedButton(
                                onClick = { launchGoogleSignIn() },
                                enabled = !signInLoading,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("online_google_sign_in_button"),
                            ) {
                                Icon(Icons.Rounded.AccountCircle, null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(if (signInLoading) "Signing in…" else "Sign in with Google Play for Online Rooms")
                            }
                            signInError?.let { err ->
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(err, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                            }
                        } else {
                            Button(
                                onClick = {
                                    onJoinRoom(joinInput)
                                    activeAction = FriendsAction.NONE
                                    scrollTrigger++
                                },
                                enabled = !busy && parsed.length == 6,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("join_room_button"),
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.Login, null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(if (parsed.length == 6) "Join Room $parsed" else "Join Room")
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            // YOUR ROOMS section (with inline waiting room cards!)
            Text(
                text = "Your Rooms",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.onGloballyPositioned { coords ->
                    yourRoomsY = coords.positionInParent().y.toInt()
                },
            )
            Spacer(modifier = Modifier.height(10.dp))

            when (roomsState) {
                UiState.Loading -> Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator()
                }
                is UiState.Error -> Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = roomsState.message,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(14.dp),
                    )
                }
                is UiState.Success -> {
                    if (roomsState.data.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.2.dp, cardBorder),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.padding(24.dp),
                            ) {
                                Icon(
                                    Icons.Rounded.Groups,
                                    null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(34.dp),
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text("No active rooms yet", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "Tap Create Room above — your waiting room will appear right here with seats and + Bot buttons.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    } else {
                        roomsState.data.forEach { room ->
                            val isWaiting = room.status == "WAITING"
                            val isExpanded = isWaiting && (expandedRoomCode == null || expandedRoomCode == room.roomCode)
                            InlineRoomCard(
                                room = room,
                                isExpanded = isExpanded,
                                isGuest = isGuest,
                                messages = if (expandedRoomCode == room.roomCode) expandedRoomMessages else emptyList(),
                                currentUserId = currentUserId,
                                darkMode = darkMode,
                                borderColor = cardBorder,
                                busy = busy,
                                palette = palette,
                                onToggleExpand = {
                                    if (isWaiting) {
                                        onSelectExpandedRoom(if (isExpanded) null else room.roomCode)
                                    } else {
                                        onPlayActiveRoom(room)
                                    }
                                },
                                onAddBot = { onAddBot(room.roomCode) },
                                onRemoveBot = { onRemoveBot(room.roomCode) },
                                onSendMessage = { text -> onSendMessage(room.roomCode, text, room.memberUids) },
                                onStartGame = {
                                    if (isGuest) onPlayActiveRoom(room)
                                    else onStartRoom(room.roomCode)
                                },
                                onPlayActive = { onPlayActiveRoom(room) },
                                onLeaveOrDelete = { onLeaveOrDeleteRoom(room.roomCode) },
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                        }
                    }
                }
            }
            if (!isGuest) {
                Spacer(modifier = Modifier.height(20.dp))
                FriendsDirectoryCard(
                    myFriendCode = myFriendCode,
                    friends = friends,
                    onlineUserIds = onlineUserIds,
                    targetRoom = (roomsState as? UiState.Success)?.data?.firstOrNull {
                        it.roomCode == expandedRoomCode && it.status != "FINISHED"
                    } ?: (roomsState as? UiState.Success)?.data?.firstOrNull { it.status != "FINISHED" },
                    borderColor = cardBorder,
                    onAddFriendByCode = onAddFriendByCode,
                    onRemoveFriend = onRemoveFriend,
                    onInviteFriend = { fUid, room ->
                        onInviteFriendToRoom(fUid, room.roomCode, GameType.fromRaw(room.gameType))
                    },
                )
            }
            Spacer(modifier = Modifier.height(18.dp))
        }
    }
}

@Composable
private fun TextButtonOrDecline(onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.size(48.dp)) {
        Icon(Icons.Rounded.Close, contentDescription = "Decline invite")
    }
}

@Composable
private fun FriendsDirectoryCard(
    myFriendCode: String,
    friends: List<FriendRecord>,
    onlineUserIds: Set<String>,
    targetRoom: GameRoom?,
    borderColor: Color,
    onAddFriendByCode: (String) -> Unit,
    onRemoveFriend: (String) -> Unit,
    onInviteFriend: (friendUid: String, room: GameRoom) -> Unit,
) {
    val context = LocalContext.current
    var codeInput by remember { mutableStateOf("") }
    var invitedIds by remember(targetRoom?.roomCode) { mutableStateOf(setOf<String>()) }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.3.dp, borderColor),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.PersonAdd, null, tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Friends & Online", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                if (myFriendCode.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.clickable {
                            val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cb.setPrimaryClip(ClipData.newPlainText("Friend Code", myFriendCode))
                            Toast.makeText(context, "Copied Friend Code $myFriendCode", Toast.LENGTH_SHORT).show()
                        },
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                        ) {
                            Icon(Icons.Rounded.ContentCopy, null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = myFriendCode,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                letterSpacing = 1.sp,
                            )
                        }
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                OutlinedTextField(
                    value = codeInput,
                    onValueChange = { codeInput = it.uppercase().filter { ch -> ch.isLetterOrDigit() }.take(6) },
                    placeholder = { Text("Enter Friend Code (6 chars)") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("lobby_add_friend_input"),
                )
                Button(
                    onClick = {
                        if (codeInput.length == 6) {
                            onAddFriendByCode(codeInput)
                            codeInput = ""
                        }
                    },
                    enabled = codeInput.length == 6,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .height(52.dp)
                        .testTag("lobby_add_friend_button"),
                ) {
                    Text("Add")
                }
            }

            if (friends.isEmpty()) {
                Text(
                    text = "Share your Friend Code above or enter a friend's code to invite them straight into games.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                friends.sortedByDescending { it.friendUid in onlineUserIds }.forEach { friend ->
                    val isOnline = friend.friendUid in onlineUserIds
                    val sent = friend.friendUid in invitedIds
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .border(1.dp, borderColor.copy(alpha = 0.7f), RoundedCornerShape(12.dp))
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(if (isOnline) Color(0xFF00C853) else Color(0xFF9E9E9E)),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(friend.displayName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                text = if (isOnline) "Online • ${friend.friendCode}" else "Offline • ${friend.friendCode}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isOnline) Color(0xFF00A142) else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (targetRoom != null) {
                            Button(
                                onClick = {
                                    onInviteFriend(friend.friendUid, targetRoom)
                                    invitedIds = invitedIds + friend.friendUid
                                },
                                enabled = !sent,
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = ButtonDefaults.TextButtonContentPadding,
                                modifier = Modifier.height(48.dp),
                            ) {
                                if (sent) {
                                    Icon(Icons.Rounded.Check, null, Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Sent", fontSize = 12.sp)
                                } else {
                                    Text("Invite", fontSize = 12.sp)
                                }
                            }
                            Spacer(modifier = Modifier.width(4.dp))
                        }
                        IconButton(onClick = { onRemoveFriend(friend.friendUid) }, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove friend", modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InlineRoomCard(
    room: GameRoom,
    isExpanded: Boolean,
    isGuest: Boolean,
    messages: List<ChatMessage>,
    currentUserId: String,
    darkMode: Boolean,
    borderColor: Color,
    busy: Boolean,
    palette: com.example.ui.theme.BoardPalette,
    onToggleExpand: () -> Unit,
    onAddBot: () -> Unit,
    onRemoveBot: () -> Unit,
    onSendMessage: (String) -> Unit,
    onStartGame: () -> Unit,
    onPlayActive: () -> Unit,
    onLeaveOrDelete: () -> Unit,
) {
    val context = LocalContext.current
    val isHost = room.hostUid == currentUserId
    val gameType = GameType.fromRaw(room.gameType)
    val inviteLink = remember(room.roomCode) { roomInviteLink(room.roomCode) }
    val humanCount = room.memberUids.size
    val botCount = room.botCount.toInt()
    val totalSeated = humanCount + botCount
    val maxSeats = room.maxPlayers.toInt()
    val colorOrder = remember(maxSeats) {
        if (gameType == GameType.LUDO) LudoEngine.activeColorIndices(maxSeats)
        else listOf(0, 1, 2, 3)
    }

    var chatInput by remember(room.roomCode) { mutableStateOf("") }

    fun copyToClipboard(label: String, text: String) {
        val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cb.setPrimaryClip(ClipData.newPlainText(label, text))
        Toast.makeText(context, "Copied $label", Toast.LENGTH_SHORT).show()
    }

    fun shareInvite() {
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(
                Intent.EXTRA_TEXT,
                "Join my ${gameType.label} room in Ludo & Ladders!\nRoom Code: ${room.roomCode}\nLink: $inviteLink",
            )
        }
        runCatching { context.startActivity(Intent.createChooser(shareIntent, "Share Room Invite")) }
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (isExpanded) 1.8.dp else 1.2.dp,
            color = if (isExpanded) MaterialTheme.colorScheme.primary.copy(alpha = if (darkMode) 0.85f else 0.65f) else borderColor,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            // Card Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleExpand),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            if (gameType == GameType.LUDO) palette.playerColors[0]
                            else palette.playerColors[1]
                        ),
                ) {
                    Icon(Icons.Rounded.Casino, null, tint = Color.White)
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${gameType.label} • ${room.roomCode}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    val scopeLabel = if (isGuest) "Local" else room.status.lowercase().replaceFirstChar { it.uppercase() }
                    Text(
                        text = "$totalSeated/$maxSeats seats • $scopeLabel",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (room.status == "PLAYING") {
                    Button(onClick = onPlayActive, shape = RoundedCornerShape(12.dp)) {
                        Text("Play")
                    }
                } else {
                    IconButton(onClick = onLeaveOrDelete, modifier = Modifier.testTag("delete_room_${room.roomCode}")) {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            contentDescription = if (isHost) "Close room" else "Leave room",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            if (isExpanded && room.status == "WAITING") {
                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider(color = borderColor.copy(alpha = 0.6f))
                Spacer(modifier = Modifier.height(12.dp))

                // Code & Share strip
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier
                            .weight(1f)
                            .clickable { copyToClipboard("room code", room.roomCode) },
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        ) {
                            Icon(Icons.Rounded.ContentCopy, null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = room.roomCode,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                letterSpacing = 2.sp,
                            )
                        }
                    }
                    if (!isGuest) {
                        OutlinedButton(
                            onClick = { copyToClipboard("room link", inviteLink) },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.testTag("copy_room_link_button"),
                        ) {
                            Icon(Icons.Rounded.Link, null, Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Link")
                        }
                        OutlinedButton(
                            onClick = { shareInvite() },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.testTag("share_room_button"),
                        ) {
                            Icon(Icons.Rounded.Share, null, Modifier.size(16.dp))
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                Text("Players & Bots", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(6.dp))

                // Per-seat player slots with direct +Bot / Remove button for the host!
                for (slot in 0 until maxSeats) {
                    val isHuman = slot < humanCount
                    val isBot = !isHuman && slot < totalSeated
                    val cIdx = colorOrder.getOrElse(slot) { slot % 4 }
                    val slotColor = palette.playerColors[cIdx]
                    val name = when {
                        isHuman -> room.playerNames.getOrElse(slot) { "Player" }
                        isBot -> room.botNames.getOrElse(slot - humanCount) { "Bot" }
                        else -> "Open seat"
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .border(
                                width = 1.dp,
                                color = if (isHuman || isBot) slotColor.copy(alpha = 0.7f) else borderColor,
                                shape = RoundedCornerShape(12.dp),
                            )
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(if (isHuman || isBot) slotColor else MaterialTheme.colorScheme.surfaceVariant),
                        ) {
                            if (isBot) {
                                Icon(Icons.Rounded.SmartToy, null, tint = Color.White, modifier = Modifier.size(16.dp))
                            } else {
                                Text(
                                    text = if (isHuman) name.take(1).uppercase() else "+",
                                    color = if (isHuman) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = name,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (isHuman || isBot) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (isHuman || isBot) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        when {
                            isHuman && room.memberUids[slot] == room.hostUid -> {
                                Surface(
                                    shape = RoundedCornerShape(50.dp),
                                    color = MaterialTheme.colorScheme.tertiaryContainer,
                                ) {
                                    Text(
                                        text = "Host",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    )
                                }
                            }
                            isBot && isHost -> {
                                OutlinedButton(
                                    onClick = onRemoveBot,
                                    enabled = !busy,
                                    shape = RoundedCornerShape(50.dp),
                                    contentPadding = ButtonDefaults.TextButtonContentPadding,
                                    modifier = Modifier.height(36.dp),
                                ) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Remove bot", modifier = Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Bot", fontSize = 11.sp)
                                }
                            }
                            !isHuman && !isBot && isHost -> {
                                Button(
                                    onClick = onAddBot,
                                    enabled = !busy && totalSeated < maxSeats,
                                    shape = RoundedCornerShape(50.dp),
                                    contentPadding = ButtonDefaults.TextButtonContentPadding,
                                    modifier = Modifier
                                        .height(36.dp)
                                        .testTag("add_bot_slot_$slot"),
                                ) {
                                    Icon(Icons.Rounded.SmartToy, null, modifier = Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("+ Bot", fontSize = 11.sp)
                                }
                            }
                        }
                    }
                }

                // Inline Room Chat (live for Google-signed-in cloud rooms)
                if (!isGuest) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.ChatBubbleOutline, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Room Chat", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp, max = 120.dp)
                            .verticalScroll(rememberScrollState()),
                    ) {
                        if (messages.isEmpty()) {
                            Text(
                                text = "Say hi while players join!",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            messages.forEach { msg ->
                                val mine = msg.senderUid == currentUserId
                                Row(
                                    horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (mine) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                                    ) {
                                        Text(
                                            text = if (mine) msg.text else "${msg.senderName}: ${msg.text}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (mine) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                    ) {
                        QUICK_GAME_EMOJIS.take(10).forEach { emoji ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier
                                    .size(40.dp)
                                    .clickable { onSendMessage(emoji) },
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(emoji, fontSize = 18.sp)
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        OutlinedTextField(
                            value = chatInput,
                            onValueChange = { chatInput = it.take(240) },
                            placeholder = { Text("Message…", fontSize = 13.sp) },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("room_chat_input"),
                        )
                        IconButton(
                            onClick = {
                                val t = chatInput.trim()
                                if (t.isNotEmpty()) {
                                    onSendMessage(t)
                                    chatInput = ""
                                }
                            },
                            enabled = chatInput.isNotBlank(),
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(
                                    if (chatInput.isNotBlank()) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.surfaceVariant
                                )
                                .testTag("room_chat_send_button"),
                        ) {
                            Icon(
                                Icons.AutoMirrored.Rounded.Send,
                                contentDescription = "Send message",
                                tint = if (chatInput.isNotBlank()) MaterialTheme.colorScheme.onPrimary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                if (isHost) {
                    Button(
                        onClick = onStartGame,
                        enabled = !busy && totalSeated >= 2,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("start_online_game_button"),
                    ) {
                        Icon(Icons.Rounded.PlayArrow, null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (totalSeated >= 2) "Start Match ($totalSeated Players)" else "Add at least 1 Bot or wait for a friend",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "Waiting for the host to start…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                }
            }
        }
    }
}
