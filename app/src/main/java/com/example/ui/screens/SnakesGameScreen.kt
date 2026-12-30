package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ChatMessage
import com.example.data.FriendRecord
import com.example.data.GameRoom
import com.example.game.BotDifficulty
import com.example.game.FeedbackManager
import com.example.game.GameMode
import com.example.game.GridPoint
import com.example.game.MatchSetup
import com.example.game.PlayerSlot
import com.example.game.SnakesLaddersEngine
import com.example.game.VibrationLevel
import com.example.ui.components.ConfettiOverlay
import com.example.ui.components.InGameChatSheet
import com.example.ui.components.InGameControlsSheet
import com.example.ui.components.InGameFriendsInviteSheet
import com.example.ui.components.SnakesBoardCanvas
import com.example.ui.components.TurnDiceSection
import com.example.ui.components.VisualSnakeToken
import com.example.ui.theme.boardPaletteFor
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.sin
import kotlin.random.Random

private const val SNAKES_TURN_DURATION_MS = 15_000L

@Composable
fun SnakesGameScreen(
    setup: MatchSetup,
    darkMode: Boolean,
    feedback: FeedbackManager,
    currentUserId: String?,
    onlineRoom: GameRoom?,
    soundEnabled: Boolean = true,
    vibrationLevel: VibrationLevel = VibrationLevel.MODERATE,
    isOnlineAccount: Boolean = false,
    myFriendCode: String = "",
    friends: List<FriendRecord> = emptyList(),
    onlineUserIds: Set<String> = emptySet(),
    chatMessages: List<ChatMessage> = emptyList(),
    onToggleSound: (Boolean) -> Unit = {},
    onSelectVibration: (VibrationLevel) -> Unit = {},
    onAddFriendByCode: (String) -> Unit = {},
    onAddPlayerAsFriend: (uid: String, name: String) -> Unit = { _, _ -> },
    onInviteFriend: (friendUid: String) -> Unit = {},
    onSendChatMessage: (String) -> Unit = {},
    onToggleDarkMode: (Boolean) -> Unit,
    onMatchFinished: (won: Boolean) -> Unit,
    onSubmitOnlineTurn: (
        turnIndex: Int, dice: Int, rolled: Boolean, sixes: Int,
        snakesPositions: List<Int>, status: String, winnerUid: String,
        actionText: String, expectedTurnVersion: Long,
    ) -> Unit,
    onExit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isOnline = setup.mode == GameMode.ONLINE_MULTIPLAYER && onlineRoom != null
    val palette = boardPaletteFor(darkMode)
    val scope = rememberCoroutineScope()

    val playerCount = if (isOnline) (onlineRoom!!.memberUids.size + onlineRoom.botCount.toInt()).coerceIn(2, 4) else setup.playerCount.coerceIn(2, 4)
    val isHost = isOnline && onlineRoom!!.hostUid == currentUserId

    var players by remember(isOnline, onlineRoom?.memberUids, onlineRoom?.botCount, setup) {
        val list = (0 until playerCount).map { idx ->
            if (isOnline) {
                val humanCount = onlineRoom!!.memberUids.size
                if (idx < humanCount) {
                    PlayerSlot(
                        colorIndex = idx,
                        name = onlineRoom.playerNames.getOrElse(idx) { palette.playerNamesDefault[idx] },
                        isBot = false,
                        uid = onlineRoom.memberUids[idx],
                    )
                } else {
                    val botIdx = idx - humanCount
                    PlayerSlot(
                        colorIndex = idx,
                        name = onlineRoom.botNames.getOrElse(botIdx) { "Bot ${botIdx + 1}" },
                        isBot = true,
                        uid = "",
                    )
                }
            } else {
                val isBot = setup.mode == GameMode.OFFLINE_BOTS && idx > 0
                val name = when {
                    idx == 0 && setup.mode == GameMode.OFFLINE_BOTS -> setup.humanName.ifBlank { "You" }
                    isBot -> "${palette.playerNamesDefault[idx]} Bot"
                    else -> palette.playerNamesDefault[idx]
                }
                PlayerSlot(colorIndex = idx, name = name, isBot = isBot)
            }
        }
        mutableStateOf(list)
    }

    var positions by remember {
        mutableStateOf(
            if (isOnline) onlineRoom!!.snakesPositions.map { it.toInt() }.takeIf { it.size == 4 } ?: SnakesLaddersEngine.initialFlatPositions()
            else SnakesLaddersEngine.initialFlatPositions()
        )
    }
    var currentTurnIdx by remember { mutableIntStateOf(if (isOnline) onlineRoom!!.currentTurnIndex.toInt().coerceIn(0, playerCount - 1) else 0) }
    var diceValue by remember { mutableIntStateOf(if (isOnline && onlineRoom!!.diceValue > 0) onlineRoom.diceValue.toInt() else 1) }
    var isRolling by remember { mutableStateOf(false) }
    var isAnimating by remember { mutableStateOf(false) }
    var statusText by remember { mutableStateOf(if (isOnline) onlineRoom!!.lastActionText.ifBlank { "Race to square 100!" } else "Race to square 100!") }
    var winnerSlot by remember { mutableStateOf<PlayerSlot?>(null) }
    var recordedResult by remember { mutableStateOf(false) }
    var showExitConfirm by remember { mutableStateOf(false) }
    var showChatSheet by remember { mutableStateOf(false) }
    var showFriendsSheet by remember { mutableStateOf(false) }
    var showControlsSheet by remember { mutableStateOf(false) }
    var lastSeenMsgCount by remember { mutableIntStateOf(chatMessages.size) }
    val localMessages = remember { mutableStateListOf<ChatMessage>() }
    val displayMessages = if (isOnline) chatMessages else localMessages
    val hasUnreadChat = displayMessages.size > lastSeenMsgCount && !showChatSheet
    LaunchedEffect(showChatSheet, displayMessages.size) {
        if (showChatSheet) lastSeenMsgCount = displayMessages.size
    }

    var turnTimerProgress by remember { mutableFloatStateOf(1f) }
    var turnRemainingSec by remember { mutableIntStateOf((SNAKES_TURN_DURATION_MS / 1000L).toInt()) }

    val animCoords = remember { mutableStateMapOf<Int, Pair<GridPoint, Float>>() }

    LaunchedEffect(onlineRoom?.turnVersion, onlineRoom?.status) {
        if (!isOnline || onlineRoom == null) return@LaunchedEffect
        positions = onlineRoom.snakesPositions.map { it.toInt() }.takeIf { it.size == 4 } ?: SnakesLaddersEngine.initialFlatPositions()
        currentTurnIdx = onlineRoom.currentTurnIndex.toInt().coerceIn(0, playerCount - 1)
        if (onlineRoom.diceValue > 0) diceValue = onlineRoom.diceValue.toInt()
        if (onlineRoom.lastActionText.isNotBlank()) statusText = onlineRoom.lastActionText
        if (onlineRoom.status == "FINISHED" && onlineRoom.winnerUid.isNotBlank()) {
            val winner = players.firstOrNull { it.uid == onlineRoom.winnerUid } ?: players.firstOrNull()
            if (winner != null && winnerSlot == null) {
                winnerSlot = winner
                feedback.playVictory()
                if (!recordedResult) {
                    recordedResult = true
                    onMatchFinished(winner.uid == currentUserId)
                }
            }
        }
    }

    BackHandler {
        if (winnerSlot != null) onExit() else showExitConfirm = true
    }

    val activePlayer = players.getOrElse(currentTurnIdx) { players.first() }
    val isMyHumanTurn = if (isOnline) !activePlayer.isBot && activePlayer.uid == currentUserId else !activePlayer.isBot

    fun rollAndMove() {
        if (isRolling || isAnimating || winnerSlot != null) return
        scope.launch {
            isRolling = true
            feedback.playDiceRoll()
            repeat(8) {
                diceValue = Random.nextInt(1, 7)
                delay(55L)
            }
            val rolled = Random.nextInt(1, 7)
            diceValue = rolled
            isRolling = false
            isAnimating = true

            val startPos = positions[activePlayer.colorIndex]
            val outcome = SnakesLaddersEngine.computeMove(startPos, rolled)

            if (startPos == 0 && outcome.hopSquares.isNotEmpty()) {
                feedback.playLeaveBase()
            }

            // Smoothstep hopping square by square
            var prev = SnakesLaddersEngine.squareToGrid(startPos)
            for (sq in outcome.hopSquares) {
                val target = SnakesLaddersEngine.squareToGrid(sq)
                val frames = 9
                for (f in 1..frames) {
                    val t = f.toFloat() / frames
                    val eased = t * t * (3f - 2f * t)
                    animCoords[activePlayer.colorIndex] = GridPoint(
                        prev.col + (target.col - prev.col) * eased,
                        prev.row + (target.row - prev.row) * eased,
                    ) to sin(t * PI).toFloat()
                    delay(16L)
                }
                if (startPos != 0 || sq > 1) feedback.playStep()
                prev = target
            }

            if (outcome.slideKind != SnakesLaddersEngine.SlideKind.NONE) {
                delay(150L)
                if (outcome.slideKind == SnakesLaddersEngine.SlideKind.LADDER) {
                    feedback.playLadderClimb()
                    statusText = "Ladder! ${outcome.preSlideSquare} → ${outcome.finalSquare}"
                    val endPt = SnakesLaddersEngine.squareToGrid(outcome.finalSquare)
                    val frames = 22
                    for (f in 1..frames) {
                        val t = f.toFloat() / frames
                        val eased = t * t * (3f - 2f * t)
                        animCoords[activePlayer.colorIndex] = GridPoint(
                            prev.col + (endPt.col - prev.col) * eased,
                            prev.row + (endPt.row - prev.row) * eased,
                        ) to (sin(t * PI).toFloat() * 0.35f)
                        delay(18L)
                    }
                } else {
                    feedback.playSnakeSlide()
                    statusText = "Snake! ${outcome.preSlideSquare} → ${outcome.finalSquare}"
                    // Slide smoothly along the EXACT illustrated snake Bezier curve!
                    val frames = 30
                    for (f in 1..frames) {
                        val t = f.toFloat() / frames
                        val eased = t * t * (3f - 2f * t)
                        val pt = SnakesLaddersEngine.sampleSnakeGridPoint(
                            outcome.preSlideSquare,
                            outcome.finalSquare,
                            eased,
                        )
                        animCoords[activePlayer.colorIndex] = pt to 0.12f
                        delay(18L)
                    }
                }
            }
            animCoords.remove(activePlayer.colorIndex)

            val updated = positions.toMutableList().apply { this[activePlayer.colorIndex] = outcome.finalSquare }
            positions = updated

            val nextTurnIdx: Int
            val actionMsg: String
            when {
                outcome.playerWon -> {
                    nextTurnIdx = currentTurnIdx
                    actionMsg = "${activePlayer.name} wins!"
                    winnerSlot = activePlayer
                    feedback.playVictory()
                    if (!recordedResult) {
                        recordedResult = true
                        onMatchFinished(if (isOnline) activePlayer.uid == currentUserId else !activePlayer.isBot)
                    }
                }
                outcome.bounceOvershoot -> {
                    nextTurnIdx = (currentTurnIdx + 1) % players.size
                    actionMsg = "Need exact roll for 100"
                }
                outcome.extraTurn -> {
                    nextTurnIdx = currentTurnIdx
                    actionMsg = "Rolled 6! Bonus roll"
                }
                else -> {
                    nextTurnIdx = (currentTurnIdx + 1) % players.size
                    actionMsg = "Square ${outcome.finalSquare}"
                }
            }

            currentTurnIdx = nextTurnIdx
            statusText = actionMsg
            isAnimating = false

            if (isOnline && onlineRoom != null) {
                onSubmitOnlineTurn(
                    nextTurnIdx,
                    rolled,
                    false,
                    0,
                    updated,
                    if (outcome.playerWon) "FINISHED" else "PLAYING",
                    if (outcome.playerWon) activePlayer.uid else "",
                    actionMsg,
                    onlineRoom.turnVersion,
                )
            }
        }
    }

    // 15-second turn timer with auto-roll on timeout
    val timerActive = isMyHumanTurn && !isRolling && !isAnimating && winnerSlot == null && !showExitConfirm
    LaunchedEffect(currentTurnIdx, isRolling, isAnimating, winnerSlot, showExitConfirm, isMyHumanTurn) {
        if (!timerActive) {
            turnTimerProgress = 1f
            turnRemainingSec = (SNAKES_TURN_DURATION_MS / 1000L).toInt()
            return@LaunchedEffect
        }
        val tickMs = 50L
        var elapsed = 0L
        while (elapsed < SNAKES_TURN_DURATION_MS) {
            val remaining = (SNAKES_TURN_DURATION_MS - elapsed).coerceAtLeast(0L)
            turnTimerProgress = remaining.toFloat() / SNAKES_TURN_DURATION_MS.toFloat()
            turnRemainingSec = ceil(remaining / 1000f).toInt()
            delay(tickMs)
            elapsed += tickMs
        }
        turnTimerProgress = 0f
        turnRemainingSec = 0
        statusText = "Time up! Auto-rolling…"
        rollAndMove()
    }

    // Autonomous Bot loop
    LaunchedEffect(currentTurnIdx, isRolling, isAnimating, winnerSlot, isOnline, isHost) {
        if (winnerSlot != null || isRolling || isAnimating) return@LaunchedEffect
        val p = players.getOrNull(currentTurnIdx) ?: return@LaunchedEffect
        if (!p.isBot) return@LaunchedEffect
        if (isOnline && !isHost) return@LaunchedEffect
        delay(if (isOnline) BotDifficulty.SMART.thinkDelayMs else setup.difficulty.thinkDelayMs)
        rollAndMove()
    }

    val visualTokens = remember(positions, animCoords.toMap(), activePlayer.colorIndex) {
        players.map { slot ->
            val override = animCoords[slot.colorIndex]
            VisualSnakeToken(
                colorIndex = slot.colorIndex,
                gridPoint = override?.first ?: SnakesLaddersEngine.squareToGrid(positions[slot.colorIndex]),
                hopHeight = override?.second ?: 0f,
                isActive = slot.colorIndex == activePlayer.colorIndex,
            )
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.screenBg)
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxSize(),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
            ) {
                IconButton(
                    onClick = { if (winnerSlot != null) onExit() else showExitConfirm = true },
                    modifier = Modifier.testTag("game_back_button"),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = MaterialTheme.colorScheme.onBackground)
                }
                Text(
                    text = if (isOnline) "Snakes • ${onlineRoom!!.roomCode}" else "Snakes",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                IconButton(
                    onClick = { onToggleSound(!soundEnabled) },
                    modifier = Modifier.testTag("game_mute_button"),
                ) {
                    Icon(
                        if (soundEnabled) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                        contentDescription = if (soundEnabled) "Mute sound" else "Unmute sound",
                        tint = if (soundEnabled) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.error,
                    )
                }
                IconButton(
                    onClick = { showChatSheet = true },
                    modifier = Modifier.testTag("game_chat_button"),
                ) {
                    Box {
                        Icon(
                            Icons.Rounded.ChatBubbleOutline,
                            contentDescription = "Open in-game chat",
                            tint = MaterialTheme.colorScheme.onBackground,
                        )
                        if (hasUnreadChat) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFFFF3D00)),
                            )
                        }
                    }
                }
                IconButton(
                    onClick = { showFriendsSheet = true },
                    modifier = Modifier.testTag("game_friends_button"),
                ) {
                    Icon(
                        Icons.Rounded.PersonAdd,
                        contentDescription = "Add or invite friend",
                        tint = MaterialTheme.colorScheme.onBackground,
                    )
                }
                IconButton(
                    onClick = { showControlsSheet = true },
                    modifier = Modifier.testTag("game_controls_button"),
                ) {
                    Icon(
                        Icons.Rounded.Tune,
                        contentDescription = "Game controls and vibration",
                        tint = MaterialTheme.colorScheme.onBackground,
                    )
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                SnakesBoardCanvas(
                    palette = palette,
                    tokens = visualTokens,
                    playerNames = players.map { it.name },
                    activeColorIndex = activePlayer.colorIndex,
                    modifier = Modifier.fillMaxWidth(),
                )

                Spacer(modifier = Modifier.height(14.dp))

                TurnDiceSection(
                    playerName = activePlayer.name,
                    accentColor = palette.playerColors[activePlayer.colorIndex],
                    statusText = statusText,
                    diceValue = diceValue,
                    rolling = isRolling,
                    canRoll = isMyHumanTurn && !isAnimating && winnerSlot == null,
                    timerActive = timerActive,
                    timerProgress = turnTimerProgress,
                    remainingSeconds = turnRemainingSec,
                    palette = palette,
                    onRoll = { rollAndMove() },
                    modifier = Modifier.padding(horizontal = 12.dp),
                )
            }
        }

        winnerSlot?.let { winner ->
            ConfettiOverlay(colors = palette.playerColors + listOf(Color(0xFFFFD43B), Color.White))
            AlertDialog(
                onDismissRequest = {},
                icon = { Icon(Icons.Rounded.EmojiEvents, null, tint = Color(0xFFE6A124), modifier = Modifier.size(44.dp)) },
                title = { Text("${winner.name} Wins!", style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center) },
                text = { Text("Reached square 100 first!", textAlign = TextAlign.Center) },
                confirmButton = {
                    if (!isOnline) {
                        Button(onClick = {
                            positions = SnakesLaddersEngine.initialFlatPositions()
                            currentTurnIdx = 0
                            winnerSlot = null
                            recordedResult = false
                            statusText = "Rematch! Roll to climb"
                        }) { Text("Play Again") }
                    } else {
                        Button(onClick = onExit) { Text("Back to Lobby") }
                    }
                },
                dismissButton = { TextButton(onClick = onExit) { Text("Home") } },
            )
        }
    }

    val isSoloBotRoom = isOnline && onlineRoom!!.memberUids.size == 1 && onlineRoom.botCount >= 1L
    if (showExitConfirm) {
        AlertDialog(
            onDismissRequest = { showExitConfirm = false },
            title = { Text("Leave current match?") },
            text = {
                Text(
                    when {
                        isSoloBotRoom -> "This game only has you and bots. Leaving will automatically close this room, and you'll need to create a new room to play."
                        isOnline -> "You can rejoin anytime from Play With Friends."
                        else -> "Your current game progress will reset."
                    }
                )
            },
            confirmButton = { Button(onClick = { showExitConfirm = false; onExit() }) { Text("Leave") } },
            dismissButton = { OutlinedButton(onClick = { showExitConfirm = false }) { Text("Stay") } },
        )
    }

    if (showChatSheet) {
        InGameChatSheet(
            messages = displayMessages,
            currentUserId = currentUserId ?: "local_me",
            onSendMessage = { text ->
                feedback.playChatPop()
                if (isOnline) {
                    onSendChatMessage(text)
                } else {
                    localMessages.add(
                        ChatMessage(
                            id = "local_${System.currentTimeMillis()}",
                            senderUid = currentUserId ?: "local_me",
                            senderName = setup.humanName.ifBlank { "You" },
                            text = text,
                        )
                    )
                    if (setup.mode == GameMode.OFFLINE_BOTS && players.any { it.isBot } && Random.nextFloat() < 0.55f) {
                        val bot = players.filter { it.isBot }.random()
                        val replies = listOf("🐍", "🪜", "🎲", "🔥", "😄", "Race on!")
                        localMessages.add(
                            ChatMessage(
                                id = "bot_${System.currentTimeMillis()}",
                                senderUid = "bot_${bot.colorIndex}",
                                senderName = bot.name,
                                text = replies.random(),
                            )
                        )
                    }
                }
            },
            onDismiss = { showChatSheet = false },
        )
    }

    if (showFriendsSheet) {
        InGameFriendsInviteSheet(
            isOnlineAccount = isOnlineAccount,
            myFriendCode = myFriendCode,
            currentUserId = currentUserId,
            roomCode = onlineRoom?.roomCode ?: setup.onlineRoomId,
            roomPlayers = players,
            friends = friends,
            onlineUserIds = onlineUserIds,
            onAddFriendByCode = onAddFriendByCode,
            onAddPlayerAsFriend = onAddPlayerAsFriend,
            onInviteFriend = onInviteFriend,
            onDismiss = { showFriendsSheet = false },
        )
    }

    if (showControlsSheet) {
        InGameControlsSheet(
            soundEnabled = soundEnabled,
            vibrationLevel = vibrationLevel,
            darkMode = darkMode,
            canRestart = !isOnline,
            onToggleSound = onToggleSound,
            onSelectVibration = { level ->
                onSelectVibration(level)
                feedback.previewVibration(level)
            },
            onToggleDarkMode = onToggleDarkMode,
            onOpenFriendsInvite = { showFriendsSheet = true },
            onOpenChat = { showChatSheet = true },
            onRestart = {
                positions = SnakesLaddersEngine.initialFlatPositions()
                currentTurnIdx = 0
                winnerSlot = null
                recordedResult = false
                statusText = "Race to square 100!"
            },
            onDismiss = { showControlsSheet = false },
        )
    }
}
