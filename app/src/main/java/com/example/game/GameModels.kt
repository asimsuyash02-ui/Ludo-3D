package com.example.game

enum class GameType(val label: String) {
    LUDO("Ludo"),
    SNAKES_LADDERS("Snakes & Ladders");

    companion object {
        fun fromRaw(raw: String?): GameType =
            entries.firstOrNull { it.name == raw } ?: LUDO
    }
}

enum class GameMode {
    OFFLINE_BOTS,
    PASS_AND_PLAY,
    ONLINE_MULTIPLAYER,
}

enum class BotDifficulty(val label: String, val thinkDelayMs: Long) {
    EASY("Casual", 620L),
    SMART("Clever", 700L),
    MASTER("Sharp", 580L),
}

data class PlayerSlot(
    val colorIndex: Int, // 0=Red, 1=Green, 2=Yellow, 3=Blue
    val name: String,
    val isBot: Boolean = false,
    val uid: String = "",
    val finishRank: Int = 0, // 0 = still playing, 1..4 = rank
)

data class GridPoint(val col: Float, val row: Float)

data class MatchSetup(
    val gameType: GameType,
    val mode: GameMode,
    val playerCount: Int,
    val difficulty: BotDifficulty = BotDifficulty.SMART,
    val humanName: String = "You",
    val onlineRoomId: String? = null,
)
