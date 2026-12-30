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
import com.example.game.LudoEngine
import com.example.game.MatchSetup
import com.example.game.PlayerSlot
import com.example.game.VibrationLevel
import com.example.ui.components.ConfettiOverlay
import com.example.ui.components.InGameChatSheet
import com.example.ui.components.InGameControlsSheet
import com.example.ui.components.InGameFriendsInviteSheet
import com.example.ui.components.LudoBoardCanvas
import com.example.ui.components.TurnDiceSection
import com.example.ui.components.VisualToken
import com.example.ui.theme.boardPaletteFor
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.sin
import kotlin.random.Random

private const val TURN_DURATION_MS = 15_000L

@Composable
fun LudoGameScreen(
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
        ludoPositions: List<Int>, status: String, winnerUid: String,
        actionText: String, expectedTurnVersion: Long,
    ) -> Unit,
    onExit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isOnline = setup.mode == GameMode.ONLINE_MULTIPLAYER && onlineRoom != null
    val palette = boardPaletteFor(darkMode)
    val scope = rememberCoroutineScope()

    val totalSeats = if (isOnline) (onlineRoom!!.memberUids.size + onlineRoom.botCount.toInt()).coerceIn(2, 4) else setup.playerCount.coerceIn(2, 4)
    val activeColors = remember(totalSeats) { LudoEngine.activeColorIndices(totalSeats) }
    val isHost = isOnline && onlineRoom!!.hostUid == currentUserId

    var players by remember(isOnline, onlineRoom?.memberUids, onlineRoom?.botCount, setup) {
        val list = activeColors.mapIndexed { idx, colorIdx ->
            if (isOnline) {
                val humanCount = onlineRoom!!.memberUids.size
                if (idx < humanCount) {
                    PlayerSlot(
                        colorIndex = colorIdx,
                        name = onlineRoom.playerNames.getOrElse(idx) { palette.playerNamesDefault[colorIdx] },
                        isBot = false,
                        uid = onlineRoom.memberUids[idx],
                    )
                } else {
                    val botIdx = idx - humanCount
                    PlayerSlot(
                        colorIndex = colorIdx,
                        name = onlineRoom.botNames.getOrElse(botIdx) { "Bot ${botIdx + 1}" },
                        isBot = true,
                        uid = "",
                    )
                }
            } else {
                val isBot = setup.mode == GameMode.OFFLINE_BOTS && idx > 0
                val name = when {
                    idx == 0 && setup.mode == GameMode.OFFLINE_BOTS -> setup.humanName.ifBlank { "You" }
                    isBot -> "${palette.playerNamesDefault[colorIdx]} Bot"
                    else -> palette.playerNamesDefault[colorIdx]
                }
                PlayerSlot(colorIndex = colorIdx, name = name, isBot = isBot)
            }
        }
        mutableStateOf(list)
    }

    val baseNames = remember(players) { players.associate { it.colorIndex to it.name } }

    var positions by remember {
        mutableStateOf(
            if (isOnline) onlineRoom!!.ludoPositions.map { it.toInt() }.takeIf { it.size == 16 } ?: LudoEngine.initialFlatPositions()
            else LudoEngine.initialFlatPositions()
        )
    }
    var currentTurnIdx by remember { mutableIntStateOf(if (isOnline) onlineRoom!!.currentTurnIndex.toInt().coerceIn(0, totalSeats - 1) else 0) }
    var diceValue by remember { mutableIntStateOf(if (isOnline && onlineRoom!!.diceValue > 0) onlineRoom.diceValue.toInt() else 6) }
    var hasRolled by remember { mutableStateOf(if (isOnline) onlineRoom!!.rolled else false) }
    var consecutiveSixes by remember { mutableIntStateOf(if (isOnline) onlineRoom!!.consecutiveSixes.toInt() else 0) }
    var isRolling by remember { mutableStateOf(false) }
    var isAnimating by remember { mutableStateOf(false) }
    var statusText by remember { mutableStateOf(if (isOnline) onlineRoom!!.lastActionText.ifBlank { "Tap dice to roll" } else "Tap dice to roll") }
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
    var turnRemainingSec by remember { mutableIntStateOf((TURN_DURATION_MS / 1000L).toInt()) }

    val animCoords = remember { mutableStateMapOf<Pair<Int, Int>, Pair<GridPoint, Float>>() }

    LaunchedEffect(onlineRoom?.turnVersion, onlineRoom?.status) {
        if (!isOnline || onlineRoom == null) return@LaunchedEffect
        positions = onlineRoom.ludoPositions.map { it.toInt() }.takeIf { it.size == 16 } ?: LudoEngine.initialFlatPositions()
        currentTurnIdx = onlineRoom.currentTurnIndex.toInt().coerceIn(0, totalSeats - 1)
        if (onlineRoom.diceValue > 0) diceValue = onlineRoom.diceValue.toInt()
        hasRolled = onlineRoom.rolled
        consecutiveSixes = onlineRoom.consecutiveSixes.toInt()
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

    val movableTokens = remember(positions, activePlayer.colorIndex, diceValue, hasRolled, isAnimating, isRolling, winnerSlot) {
        if (hasRolled && !isAnimating && !isRolling && winnerSlot == null) {
            LudoEngine.movableTokenIndices(positions, activePlayer.colorIndex, diceValue)
        } else emptyList()
    }

    fun executeMove(colorIdx: Int, tokenIdx: Int, rolledValue: Int = diceValue) {
        if (isAnimating || winnerSlot != null) return
        val currentPositions = positions
        val base = colorIdx * LudoEngine.TOKENS_PER_PLAYER
        if (tokenIdx !in 0 until LudoEngine.TOKENS_PER_PLAYER) return
        if (!LudoEngine.canMoveToken(currentPositions[base + tokenIdx], rolledValue)) return

        scope.launch {
            isAnimating = true
            val oldPositions = currentPositions
            val outcome = LudoEngine.applyMove(oldPositions, activeColors, colorIdx, tokenIdx, rolledValue)

            if (outcome.leftYard) feedback.playLeaveBase()

            val key = colorIdx to tokenIdx
            val startStep = oldPositions[base + tokenIdx]
            var prevPoint = LudoEngine.coordinateFor(colorIdx, tokenIdx, startStep)

            for (step in outcome.pathSteps) {
                val targetPoint = LudoEngine.coordinateFor(colorIdx, tokenIdx, step)
                val frames = if (outcome.leftYard) 14 else 9
                for (f in 1..frames) {
                    val t = f.toFloat() / frames
                    val eased = t * t * (3f - 2f * t)
                    val x = prevPoint.col + (targetPoint.col - prevPoint.col) * eased
                    val y = prevPoint.row + (targetPoint.row - prevPoint.row) * eased
                    val hop = sin(t * PI).toFloat()
                    animCoords[key] = GridPoint(x, y) to hop
                    delay(16L)
                }
                if (!outcome.leftYard) feedback.playStep()
                prevPoint = targetPoint
            }
            animCoords.remove(key)

            positions = outcome.newPositions

            val nextTurnIdx: Int
            val nextSixes: Int
            val actionMsg: String
            when {
                outcome.playerWon -> {
                    nextTurnIdx = currentTurnIdx
                    nextSixes = 0
                    actionMsg = "${activePlayer.name} wins!"
                    winnerSlot = activePlayer
                    feedback.playVictory()
                    if (!recordedResult) {
                        recordedResult = true
                        onMatchFinished(if (isOnline) activePlayer.uid == currentUserId else !activePlayer.isBot)
                    }
                }
                outcome.capturedTokens.isNotEmpty() -> {
                    feedback.playCapture()
                    nextTurnIdx = currentTurnIdx
                    nextSixes = if (rolledValue == 6) consecutiveSixes else 0
                    actionMsg = "Captured! Roll again"
                }
                outcome.reachedGoal -> {
                    feedback.playLadderClimb()
                    nextTurnIdx = currentTurnIdx
                    nextSixes = if (rolledValue == 6) consecutiveSixes else 0
                    actionMsg = "Reached home! Roll again"
                }
                outcome.extraTurn -> {
                    nextTurnIdx = currentTurnIdx
                    nextSixes = consecutiveSixes
                    actionMsg = "Rolled 6! Roll again"
                }
                else -> {
                    nextTurnIdx = (currentTurnIdx + 1) % players.size
                    nextSixes = 0
                    actionMsg = "Tap dice to roll"
                }
            }

            currentTurnIdx = nextTurnIdx
            hasRolled = false
            consecutiveSixes = nextSixes
            statusText = actionMsg
            isAnimating = false

            if (isOnline && onlineRoom != null) {
                onSubmitOnlineTurn(
                    nextTurnIdx,
                    rolledValue,
                    false,
                    nextSixes,
                    outcome.newPositions,
                    if (outcome.playerWon) "FINISHED" else "PLAYING",
                    if (outcome.playerWon) activePlayer.uid else "",
                    actionMsg,
                    onlineRoom.turnVersion,
                )
            }
        }
    }

    fun rollDice() {
        if (isRolling || isAnimating || hasRolled || winnerSlot != null) return
        val rollingPositions = positions
        val rollingPlayer = activePlayer
        val rollingTurnIdx = currentTurnIdx
        val rollingSixes = consecutiveSixes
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

            val nextSixes = if (rolled == 6) rollingSixes + 1 else 0
            if (nextSixes >= 3) {
                val nextIdx = (rollingTurnIdx + 1) % players.size
                val msg = "Three 6s! Turn skipped"
                consecutiveSixes = 0
                hasRolled = false
                currentTurnIdx = nextIdx
                statusText = msg
                if (isOnline && onlineRoom != null) {
                    onSubmitOnlineTurn(nextIdx, rolled, false, 0, rollingPositions, "PLAYING", "", msg, onlineRoom.turnVersion)
                }
                return@launch
            }

            consecutiveSixes = nextSixes
            hasRolled = true
            val movable = LudoEngine.movableTokenIndices(rollingPositions, rollingPlayer.colorIndex, rolled)
            if (movable.isEmpty()) {
                statusText = if (rolled == 6) "No legal move for 6 — next player" else "No move for $rolled"
                delay(520L)
                val nextIdx = (rollingTurnIdx + 1) % players.size
                val msg = "Tap dice to roll"
                consecutiveSixes = 0
                currentTurnIdx = nextIdx
                hasRolled = false
                statusText = msg
                if (isOnline && onlineRoom != null) {
                    onSubmitOnlineTurn(nextIdx, rolled, false, 0, rollingPositions, "PLAYING", "", msg, onlineRoom.turnVersion)
                }
            } else if (movable.size == 1 && !rollingPlayer.isBot) {
                // Only one legal pawn -> auto-move immediately using fresh rolled value!
                statusText = "Moving pawn…"
                delay(180L)
                executeMove(rollingPlayer.colorIndex, movable.first(), rolledValue = rolled)
            } else {
                val msg = "Tap a glowing pawn"
                statusText = msg
                if (isOnline && onlineRoom != null) {
                    onSubmitOnlineTurn(rollingTurnIdx, rolled, true, nextSixes, rollingPositions, "PLAYING", "", msg, onlineRoom.turnVersion)
                }
            }
        }
    }

    // 15-second turn timer with auto-roll and auto-move on timeout
    val timerActive = isMyHumanTurn && !isRolling && !isAnimating && winnerSlot == null && !showExitConfirm
    LaunchedEffect(currentTurnIdx, hasRolled, isRolling, isAnimating, winnerSlot, showExitConfirm, isMyHumanTurn) {
        if (!timerActive) {
            turnTimerProgress = 1f
            turnRemainingSec = (TURN_DURATION_MS / 1000L).toInt()
            return@LaunchedEffect
        }
        val tickMs = 50L
        var elapsed = 0L
        while (elapsed < TURN_DURATION_MS) {
            val remaining = (TURN_DURATION_MS - elapsed).coerceAtLeast(0L)
            turnTimerProgress = remaining.toFloat() / TURN_DURATION_MS.toFloat()
            turnRemainingSec = ceil(remaining / 1000f).toInt()
            delay(tickMs)
            elapsed += tickMs
        }
        turnTimerProgress = 0f
        turnRemainingSec = 0
        if (!hasRolled) {
            statusText = "Time up! Auto-rolling…"
            rollDice()
        } else {
            val pick = LudoEngine.chooseBotToken(positions, activeColors, activePlayer.colorIndex, diceValue, BotDifficulty.SMART)
            if (pick != null) {
                statusText = "Time up! Auto-moving…"
                executeMove(activePlayer.colorIndex, pick)
            }
        }
    }

    // Autonomous Bot loop (offline OR Host-run bots in online Friends rooms)
    LaunchedEffect(currentTurnIdx, hasRolled, isRolling, isAnimating, winnerSlot, isOnline, isHost) {
        if (winnerSlot != null || isRolling || isAnimating) return@LaunchedEffect
        val p = players.getOrNull(currentTurnIdx) ?: return@LaunchedEffect
        if (!p.isBot) return@LaunchedEffect
        if (isOnline && !isHost) return@LaunchedEffect

        delay(if (isOnline) BotDifficulty.SMART.thinkDelayMs else setup.difficulty.thinkDelayMs)
        if (!hasRolled) {
            rollDice()
        } else {
            val chosen = LudoEngine.chooseBotToken(positions, activeColors, p.colorIndex, diceValue, setup.difficulty)
            if (chosen != null) executeMove(p.colorIndex, chosen)
        }
    }

    val visualTokens = remember(positions, animCoords.toMap(), movableTokens, activePlayer.colorIndex) {
        buildList {
            for (cIdx in activeColors) {
                val base = cIdx * LudoEngine.TOKENS_PER_PLAYER
                for (t in 0 until LudoEngine.TOKENS_PER_PLAYER) {
                    val override = animCoords[cIdx to t]
                    val pt = override?.first ?: LudoEngine.coordinateFor(cIdx, t, positions[base + t])
                    val hop = override?.second ?: 0f
                    add(
                        VisualToken(
                            colorIndex = cIdx,
                            tokenIndex = t,
                            gridPoint = pt,
                            hopHeight = hop,
                            selectable = (cIdx == activePlayer.colorIndex && t in movableTokens && isMyHumanTurn),
                        )
                    )
                }
            }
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
            // Slim Top Bar with quick Mute, Emoji Chat, Add Friend/Invite & Controls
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
                    text = if (isOnline) "Ludo • ${onlineRoom!!.roomCode}" else "Ludo",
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

            // Edge-to-edge maximized board + compact Turn/Dice section right beneath it!
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                LudoBoardCanvas(
                    palette = palette,
                    visualTokens = visualTokens,
                    activeColorIndex = activePlayer.colorIndex,
                    baseNames = baseNames,
                    onTokenTapped = { cIdx, tIdx ->
                        if (isMyHumanTurn) executeMove(cIdx, tIdx)
                    },
                    modifier = Modifier.fillMaxWidth(),
                )

                Spacer(modifier = Modifier.height(14.dp))

                TurnDiceSection(
                    playerName = activePlayer.name,
                    accentColor = palette.playerColors[activePlayer.colorIndex],
                    statusText = statusText,
                    diceValue = diceValue,
                    rolling = isRolling,
                    canRoll = isMyHumanTurn && !hasRolled && !isAnimating && winnerSlot == null,
                    timerActive = timerActive,
                    timerProgress = turnTimerProgress,
                    remainingSeconds = turnRemainingSec,
                    palette = palette,
                    onRoll = { rollDice() },
                    modifier = Modifier.padding(horizontal = 12.dp),
                )
            }
        }

        winnerSlot?.let { winner ->
            ConfettiOverlay(colors = palette.playerColors + listOf(Color(0xFFFFD43B), Color.White))
            AlertDialog(
                onDismissRequest = {},
                icon = {
                    Icon(Icons.Rounded.EmojiEvents, contentDescription = null, tint = Color(0xFFE6A124), modifier = Modifier.size(44.dp))
                },
                title = {
                    Text("${winner.name} Wins!", style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
                },
                text = { Text("All 4 pawns reached home!", textAlign = TextAlign.Center) },
                confirmButton = {
                    if (!isOnline) {
                        Button(onClick = {
                            positions = LudoEngine.initialFlatPositions()
                            currentTurnIdx = 0
                            hasRolled = false
                            consecutiveSixes = 0
                            winnerSlot = null
                            recordedResult = false
                            statusText = "Rematch! Roll to begin"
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
                    // Playful quick emoji reaction from a bot in offline/guest bot games
                    if (setup.mode == GameMode.OFFLINE_BOTS && players.any { it.isBot } && Random.nextFloat() < 0.55f) {
                        val bot = players.filter { it.isBot }.random()
                        val replies = listOf("🎲", "🔥", "😎", "👏", "😄", "Good luck!")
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
                positions = LudoEngine.initialFlatPositions()
                currentTurnIdx = 0
                hasRolled = false
                consecutiveSixes = 0
                winnerSlot = null
                recordedResult = false
                statusText = "Tap dice to roll"
            },
            onDismiss = { showControlsSheet = false },
        )
    }
}
