package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.game.BotDifficulty
import com.example.game.GameMode
import com.example.game.GameType
import com.example.game.MatchSetup
import com.example.ui.theme.boardPaletteFor

@Composable
fun HomePlayScreen(
    displayName: String,
    darkMode: Boolean,
    totalWins: Int,
    totalPlayed: Int,
    onToggleDarkMode: (Boolean) -> Unit,
    onSelectGame: (GameType) -> Unit,
    onQuickPlay: (MatchSetup) -> Unit,
    onOpenFriends: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = boardPaletteFor(darkMode)
    val winRate = if (totalPlayed > 0) ((totalWins * 100) / totalPlayed) else 0
    val cardBorder = if (darkMode) Color(0xFF3E3E48) else Color(0xFFD0D7E2)

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(modifier = Modifier.widthIn(max = 600.dp)) {
            // Top Greeting Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Welcome, $displayName",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = "Choose a Game",
                        style = MaterialTheme.typography.displayMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                }
                IconButton(
                    onClick = { onToggleDarkMode(!darkMode) },
                    modifier = Modifier.testTag("home_theme_toggle"),
                ) {
                    Icon(
                        imageVector = if (darkMode) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                        contentDescription = if (darkMode) "Switch to Light Mode" else "Switch to AMOLED Dark Mode",
                        tint = MaterialTheme.colorScheme.onBackground,
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Primary Game Cards with crisp high-contrast borders visible in AMOLED Dark Mode
            GameHeroCard(
                title = "Ludo",
                subtitle = "Classic 4-color race • 15s turn timer",
                description = "Roll a 6 to bring pawns out of base, jump across safe stars to reach the center home, and capture rivals for bonus rolls.",
                badge = "2–4 Players",
                drawableRes = R.drawable.img_ludo_card_1798608881043,
                accentColor = palette.playerColors[0],
                borderColor = if (darkMode) palette.playerColors[0].copy(alpha = 0.65f) else cardBorder,
                darkMode = darkMode,
                tag = "ludo_game_card",
                onClick = { onSelectGame(GameType.LUDO) },
            )

            Spacer(modifier = Modifier.height(14.dp))

            GameHeroCard(
                title = "Snakes & Ladders",
                subtitle = "Race to square 100 • 15s turn timer",
                description = "Climb shaded wooden ladders to leap ahead, watch out for curved snakes that slide you down, and land an exact roll on 100 to win.",
                badge = "2–4 Players",
                drawableRes = R.drawable.img_snakes_card_1798608885343,
                accentColor = palette.playerColors[1],
                borderColor = if (darkMode) palette.playerColors[1].copy(alpha = 0.65f) else cardBorder,
                darkMode = darkMode,
                tag = "snakes_game_card",
                onClick = { onSelectGame(GameType.SNAKES_LADDERS) },
            )

            Spacer(modifier = Modifier.height(18.dp))

            // Player Stats Strip (fills the lower viewport naturally with real data)
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                MiniStatTile(
                    icon = Icons.Rounded.EmojiEvents,
                    value = "$totalWins",
                    label = "Wins",
                    accent = Color(0xFFFFB300),
                    borderColor = cardBorder,
                    modifier = Modifier.weight(1f),
                )
                MiniStatTile(
                    icon = Icons.Rounded.SportsEsports,
                    value = "$totalPlayed",
                    label = "Played",
                    accent = palette.playerColors[3],
                    borderColor = cardBorder,
                    modifier = Modifier.weight(1f),
                )
                MiniStatTile(
                    icon = Icons.Rounded.TrendingUp,
                    value = "$winRate%",
                    label = "Win Rate",
                    accent = palette.playerColors[1],
                    borderColor = cardBorder,
                    modifier = Modifier.weight(1f),
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Feature Highlights / House Rules card so bottom feels full and balanced
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.2.dp, cardBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "Classic Rules & Highlights",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    RuleRow(
                        icon = Icons.Rounded.Casino,
                        accent = palette.playerColors[0],
                        text = "Roll a 6 to leave base, capture opponents, or earn a bonus roll.",
                    )
                    RuleRow(
                        icon = Icons.Rounded.Timer,
                        accent = palette.playerColors[2],
                        text = "15-second turn clock keeps every match fast and auto-plays on timeout.",
                    )
                    RuleRow(
                        icon = Icons.Rounded.PlayArrow,
                        accent = palette.playerColors[3],
                        text = "Only one movable pawn? It moves automatically after your roll!",
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun MiniStatTile(
    icon: ImageVector,
    value: String,
    label: String,
    accent: Color,
    borderColor: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.2.dp, borderColor),
        modifier = modifier,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp),
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun RuleRow(
    icon: ImageVector,
    accent: Color,
    text: String,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(30.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(accent.copy(alpha = 0.16f)),
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
        }
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GameModeSelectScreen(
    gameType: GameType,
    displayName: String,
    onPlayOnlineComingSoon: () -> Unit,
    onPlayWithFriends: () -> Unit,
    onStartLocalMatch: (MatchSetup) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler { onBack() }

    var pendingLocalMode by remember { mutableStateOf<GameMode?>(null) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(modifier = Modifier.widthIn(max = 580.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("mode_select_back")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
                Text(text = gameType.label, style = MaterialTheme.typography.displayMedium)
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Pick how you want to play",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 12.dp),
            )
            Spacer(modifier = Modifier.height(20.dp))

            ModeTile(
                icon = Icons.Rounded.Public,
                title = "Play Online",
                subtitle = "Match with players worldwide",
                badge = "Soon",
                accent = Color(0xFF1E88E5),
                tag = "mode_play_online",
                onClick = onPlayOnlineComingSoon,
            )
            Spacer(modifier = Modifier.height(12.dp))

            ModeTile(
                icon = Icons.Rounded.Groups,
                title = "Play With Friends",
                subtitle = "Create or join a room, add bots & chat",
                badge = null,
                accent = Color(0xFF00A859),
                tag = "mode_play_friends",
                onClick = onPlayWithFriends,
            )
            Spacer(modifier = Modifier.height(12.dp))

            ModeTile(
                icon = Icons.Rounded.People,
                title = "Pass n Play",
                subtitle = "2–4 players sharing one phone",
                badge = null,
                accent = Color(0xFFFFB300),
                tag = "mode_pass_play",
                onClick = { pendingLocalMode = GameMode.PASS_AND_PLAY },
            )
            Spacer(modifier = Modifier.height(12.dp))

            ModeTile(
                icon = Icons.Rounded.SmartToy,
                title = "Play with Bots",
                subtitle = "Challenge smart AI opponents offline",
                badge = null,
                accent = Color(0xFFE53935),
                tag = "mode_play_bots",
                onClick = { pendingLocalMode = GameMode.OFFLINE_BOTS },
            )
        }
    }

    pendingLocalMode?.let { mode ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        var playerCount by remember { mutableIntStateOf(4) }
        var difficulty by remember { mutableStateOf(BotDifficulty.SMART) }

        ModalBottomSheet(
            onDismissRequest = { pendingLocalMode = null },
            sheetState = sheetState,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 28.dp),
            ) {
                Text(
                    text = if (mode == GameMode.OFFLINE_BOTS) "Play with Bots" else "Pass n Play",
                    style = MaterialTheme.typography.headlineMedium,
                )
                Spacer(modifier = Modifier.height(16.dp))
                Text("Players", style = MaterialTheme.typography.labelLarge)
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    listOf(2, 3, 4).forEach { count ->
                        FilterChip(
                            selected = playerCount == count,
                            onClick = { playerCount = count },
                            label = { Text("$count Players") },
                        )
                    }
                }
                if (mode == GameMode.OFFLINE_BOTS) {
                    Spacer(modifier = Modifier.height(14.dp))
                    Text("Bot Difficulty", style = MaterialTheme.typography.labelLarge)
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        BotDifficulty.entries.forEach { diff ->
                            FilterChip(
                                selected = difficulty == diff,
                                onClick = { difficulty = diff },
                                label = { Text(diff.label) },
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(22.dp))
                Button(
                    onClick = {
                        pendingLocalMode = null
                        onStartLocalMatch(
                            MatchSetup(
                                gameType = gameType,
                                mode = mode,
                                playerCount = playerCount,
                                difficulty = difficulty,
                                humanName = displayName.ifBlank { "You" },
                            )
                        )
                    },
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("start_local_match_button"),
                ) {
                    Icon(Icons.Rounded.PlayArrow, null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Start ${gameType.label}", style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
}

@Composable
fun PlayOnlineComingSoonScreen(
    gameType: GameType,
    onGoToFriends: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler { onBack() }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(88.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
        ) {
            Icon(
                imageVector = Icons.Rounded.RocketLaunch,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(44.dp),
            )
        }
        Spacer(modifier = Modifier.height(22.dp))
        Text(
            text = "Coming Soon!",
            style = MaterialTheme.typography.displayMedium,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "Global online matchmaking for ${gameType.label} is being crafted right now. Soon you'll be able to jump into instant matches with players around the world and climb the leaderboards!",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(28.dp))
        Button(
            onClick = onGoToFriends,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .widthIn(max = 320.dp)
                .fillMaxWidth()
                .height(54.dp),
        ) {
            Icon(Icons.Rounded.Groups, null)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Play With Friends Instead")
        }
        Spacer(modifier = Modifier.height(10.dp))
        IconButton(onClick = onBack, modifier = Modifier.widthIn(min = 120.dp)) {
            Text("Back", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
private fun ModeTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    badge: String?,
    accent: Color,
    tag: String,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.outlineVariant),
        tonalElevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(tag)
            .clickable(onClick = onClick),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(18.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(50.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(accent.copy(alpha = 0.16f)),
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(28.dp))
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(title, style = MaterialTheme.typography.titleLarge)
                    if (badge != null) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            color = accent.copy(alpha = 0.18f),
                            shape = RoundedCornerShape(50.dp),
                        ) {
                            Text(
                                text = badge,
                                style = MaterialTheme.typography.labelSmall,
                                color = accent,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.Rounded.PlayArrow, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun GameHeroCard(
    title: String,
    subtitle: String,
    description: String,
    badge: String,
    drawableRes: Int,
    accentColor: Color,
    borderColor: Color,
    darkMode: Boolean,
    tag: String,
    onClick: () -> Unit,
) {
    val previewPainter = if (LocalInspectionMode.current) painterResource(drawableRes) else null

    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = if (darkMode) Color(0xFF101014) else MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.8.dp, borderColor),
        elevation = CardDefaults.cardElevation(defaultElevation = if (darkMode) 0.dp else 3.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(tag)
            .clickable(onClick = onClick),
    ) {
        Column {
            Box(modifier = Modifier.fillMaxWidth()) {
                AsyncImage(
                    model = drawableRes,
                    contentDescription = title,
                    placeholder = previewPainter,
                    error = previewPainter,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 7.8f),
                )
                Surface(
                    color = accentColor,
                    shape = RoundedCornerShape(50.dp),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp),
                ) {
                    Text(
                        text = badge,
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(title, style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onSurface)
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = accentColor, fontWeight = FontWeight.SemiBold)
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(accentColor),
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = "Play $title", tint = Color.White, modifier = Modifier.size(28.dp))
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
