package com.example.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * Ludo King-inspired board palette.
 * Board colors stay bright and vivid in BOTH Light Mode and AMOLED Dark Mode;
 * Dark Mode only affects the outer screen background and dice control section.
 */
data class BoardPalette(
    val isDark: Boolean,
    val screenBg: Color,
    val sectionBg: Color,
    val sectionBorder: Color,
    val sectionText: Color,
    val sectionSubtext: Color,
    val boardSurface: Color,
    val cellAlt: Color,
    val gridLine: Color,
    val safeStarBg: Color,
    val safeStarColor: Color,
    val cellNumberColor: Color,
    val centerBg: Color,
    val yardInnerBg: Color,
    val ladderWood: Color,
    val ladderWoodDark: Color,
    val ladderRung: Color,
    val diceBg: Color,
    val dicePip: Color,
    val diceBorder: Color,
    val playerColors: List<Color>,      // [Red/0, Green/1, Yellow/2, Blue/3]
    val playerLightColors: List<Color>, // Soft lane/yard tint
    val playerDarkColors: List<Color>,  // Token shadow/ring
    val playerNamesDefault: List<String>,
)

// Iconic bright Ludo King tabletop colors (always bright even in Dark Mode!)
private val ClassicPlayerColors = listOf(
    Color(0xFFE53935), // Crimson Red
    Color(0xFF00A859), // Emerald Green
    Color(0xFFFFC107), // Sunny Yellow
    Color(0xFF1E88E5), // Royal Blue
)
private val ClassicPlayerLight = listOf(
    Color(0xFFFFEBEE),
    Color(0xFFE6F7EE),
    Color(0xFFFFF8E1),
    Color(0xFFE3F2FD),
)
private val ClassicPlayerDark = listOf(
    Color(0xFFA61C1C),
    Color(0xFF006D39),
    Color(0xFFC48B00),
    Color(0xFF0D5AA6),
)

val LightBoardPalette = BoardPalette(
    isDark = false,
    screenBg = Color(0xFFF3F6FA),
    sectionBg = Color(0xFFFFFFFF),
    sectionBorder = Color(0xFFD5DCE5),
    sectionText = Color(0xFF17202A),
    sectionSubtext = Color(0xFF5A6878),
    boardSurface = Color(0xFFFFFFFF),
    cellAlt = Color(0xFFF4F6F8),
    gridLine = Color(0xFFBDC6D0),
    safeStarBg = Color(0xFFFFF7D6),
    safeStarColor = Color(0xFFD99000),
    cellNumberColor = Color(0xFF28323D),
    centerBg = Color(0xFFFFFFFF),
    yardInnerBg = Color(0xFFFFFFFF),
    ladderWood = Color(0xFFC27A2C),
    ladderWoodDark = Color(0xFF7B4812),
    ladderRung = Color(0xFFF2BC68),
    diceBg = Color(0xFFFFFFFF),
    dicePip = Color(0xFF1D232A),
    diceBorder = Color(0xFFBFC8D2),
    playerColors = ClassicPlayerColors,
    playerLightColors = ClassicPlayerLight,
    playerDarkColors = ClassicPlayerDark,
    playerNamesDefault = listOf("Red", "Green", "Yellow", "Blue"),
)

val AmoledBoardPalette = BoardPalette(
    isDark = true,
    screenBg = Color.Black,              // Pure AMOLED black outside the board
    sectionBg = Color(0xFF0E0E10),       // Sleek dark dice section
    sectionBorder = Color(0xFF33333A),   // Crisp visible border on black
    sectionText = Color(0xFFFFFFFF),
    sectionSubtext = Color(0xFFB4BCC7),
    // Board itself stays vivid classic Ludo King colors!
    boardSurface = Color(0xFFFFFFFF),
    cellAlt = Color(0xFFF4F6F8),
    gridLine = Color(0xFFBDC6D0),
    safeStarBg = Color(0xFFFFF7D6),
    safeStarColor = Color(0xFFD99000),
    cellNumberColor = Color(0xFF28323D),
    centerBg = Color(0xFFFFFFFF),
    yardInnerBg = Color(0xFFFFFFFF),
    ladderWood = Color(0xFFC27A2C),
    ladderWoodDark = Color(0xFF7B4812),
    ladderRung = Color(0xFFF2BC68),
    diceBg = Color(0xFFFAFAFA),
    dicePip = Color(0xFF171A1E),
    diceBorder = Color(0xFFD0D5DC),
    playerColors = ClassicPlayerColors,
    playerLightColors = ClassicPlayerLight,
    playerDarkColors = ClassicPlayerDark,
    playerNamesDefault = listOf("Red", "Green", "Yellow", "Blue"),
)

fun boardPaletteFor(darkMode: Boolean): BoardPalette =
    if (darkMode) AmoledBoardPalette else LightBoardPalette
