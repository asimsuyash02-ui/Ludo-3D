package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.sp
import com.example.game.GridPoint
import com.example.game.LudoEngine
import com.example.ui.theme.BoardPalette
import com.example.ui.theme.PlusJakartaSansFontFamily
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

data class VisualToken(
    val colorIndex: Int,
    val tokenIndex: Int,
    val gridPoint: GridPoint,
    val hopHeight: Float = 0f,
    val selectable: Boolean = false,
)

/**
 * Edge-to-edge Ludo King-inspired 15x15 board canvas.
 * Zero outer border, always vivid bright tabletop colors even in AMOLED Dark Mode.
 */
@Composable
fun LudoBoardCanvas(
    palette: BoardPalette,
    visualTokens: List<VisualToken>,
    activeColorIndex: Int,
    baseNames: Map<Int, String>,
    onTokenTapped: (colorIndex: Int, tokenIndex: Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val textMeasurer = rememberTextMeasurer()
    val infiniteTransition = rememberInfiniteTransition(label = "token_glow")
    val glowPulse by infiniteTransition.animateFloat(
        initialValue = 0.82f,
        targetValue = 1.24f,
        animationSpec = infiniteRepeatable(
            animation = tween(560, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "glow_pulse",
    )

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .testTag("ludo_board_canvas")
            .semantics { contentDescription = "Ludo game board" }
            .pointerInput(visualTokens, activeColorIndex) {
                detectTapGestures { tapOffset ->
                    val cell = size.width / LudoEngine.BOARD_CELLS
                    val hitRadius = cell * 1.15f

                    val best = visualTokens
                        .filter { it.selectable && it.colorIndex == activeColorIndex }
                        .map { token ->
                            val cx = (token.gridPoint.col + 0.5f) * cell
                            val cy = (token.gridPoint.row + 0.5f) * cell
                            token to hypot(tapOffset.x - cx, tapOffset.y - cy)
                        }
                        .filter { it.second <= hitRadius }
                        .minByOrNull { it.second }

                    best?.first?.let { onTokenTapped(it.colorIndex, it.tokenIndex) }
                }
            },
    ) {
        val boardSide = size.width
        val cell = boardSide / LudoEngine.BOARD_CELLS

        // 1. Clean bright board background (edge-to-edge, zero outer border!)
        drawRect(color = palette.boardSurface, topLeft = Offset.Zero, size = size)

        // 2. Home lanes, start squares & colored entry arrows
        for (colorIdx in 0..3) {
            val c = palette.playerColors[colorIdx]
            LudoEngine.HOME_LANES[colorIdx].forEach { pt ->
                drawCellRect(cell, pt.col.toInt(), pt.row.toInt(), c, palette.gridLine)
            }
            val startPt = LudoEngine.RING_COORDS[LudoEngine.START_OFFSETS[colorIdx]]
            drawCellRect(cell, startPt.col.toInt(), startPt.row.toInt(), c, palette.gridLine)
            drawStarMarker(
                center = cellCenter(cell, startPt.col, startPt.row),
                radius = cell * 0.30f,
                color = Color.White,
            )
        }

        // 3. Neutral ring cells + bold Ludo King safe stars
        LudoEngine.RING_COORDS.forEachIndexed { idx, pt ->
            if (idx !in LudoEngine.START_OFFSETS) {
                val isSafe = idx in LudoEngine.SAFE_RING_INDICES
                val fill = if (isSafe) palette.safeStarBg else palette.boardSurface
                drawCellRect(cell, pt.col.toInt(), pt.row.toInt(), fill, palette.gridLine)
                if (isSafe) {
                    drawStarMarker(
                        center = cellCenter(cell, pt.col, pt.row),
                        radius = cell * 0.31f,
                        color = palette.safeStarColor,
                    )
                }
            }
        }

        // Directional entry arrows pointing into each home lane
        drawEntryArrow(cell, 7f, 14f, -90f, palette.playerColors[0])  // Red UP
        drawEntryArrow(cell, 0f, 7f, 0f, palette.playerColors[1])     // Green RIGHT
        drawEntryArrow(cell, 7f, 0f, 90f, palette.playerColors[2])    // Yellow DOWN
        drawEntryArrow(cell, 14f, 7f, 180f, palette.playerColors[3])  // Blue LEFT

        // 4. Four 6x6 corner yards with vivid colors & player names printed on each base
        drawHomeYard(cell, 0, 9, 0, activeColorIndex == 0, glowPulse, baseNames[0], palette, textMeasurer)
        drawHomeYard(cell, 0, 0, 1, activeColorIndex == 1, glowPulse, baseNames[1], palette, textMeasurer)
        drawHomeYard(cell, 9, 0, 2, activeColorIndex == 2, glowPulse, baseNames[2], palette, textMeasurer)
        drawHomeYard(cell, 9, 9, 3, activeColorIndex == 3, glowPulse, baseNames[3], palette, textMeasurer)

        // 5. Center 3x3 glossy home triangles
        val cx0 = 6f * cell
        val cy0 = 6f * cell
        val center = Offset(cx0 + 1.5f * cell, cy0 + 1.5f * cell)
        val tl = Offset(cx0, cy0)
        val tr = Offset(cx0 + 3f * cell, cy0)
        val bl = Offset(cx0, cy0 + 3f * cell)
        val br = Offset(cx0 + 3f * cell, cy0 + 3f * cell)

        drawTriangle(bl, br, center, palette.playerColors[0], Color.White)
        drawTriangle(tl, bl, center, palette.playerColors[1], Color.White)
        drawTriangle(tl, tr, center, palette.playerColors[2], Color.White)
        drawTriangle(tr, br, center, palette.playerColors[3], Color.White)

        // Center golden crown disc
        drawCircle(color = Color.White, radius = cell * 0.42f, center = center)
        drawCircle(
            brush = Brush.radialGradient(
                listOf(Color(0xFFFFEA61), Color(0xFFFFA000)),
                center = center,
                radius = cell * 0.36f,
            ),
            radius = cell * 0.34f,
            center = center,
        )
        drawStarMarker(center = center, radius = cell * 0.21f, color = Color.White)

        // 6. Glossy 3D Ludo King pin tokens with stack offsets
        val grouped = visualTokens.groupBy {
            "${(it.gridPoint.col * 10).toInt()}_${(it.gridPoint.row * 10).toInt()}"
        }
        val drawList = mutableListOf<Triple<VisualToken, Float, Float>>()
        grouped.values.forEach { stack ->
            stack.forEachIndexed { idx, token ->
                val (ox, oy) = LudoEngine.stackOffsetFor(idx, stack.size)
                drawList.add(Triple(token, ox, oy))
            }
        }
        drawList.sortBy { if (it.first.selectable) 1 else 0 }

        drawList.forEach { (token, ox, oy) ->
            val baseCenter = Offset(
                x = (token.gridPoint.col + 0.5f + ox) * cell,
                y = (token.gridPoint.row + 0.5f + oy) * cell,
            )
            val liftY = token.hopHeight * cell * 0.80f
            val pawnCenter = Offset(baseCenter.x, baseCenter.y - liftY)
            val radius = cell * (if (token.selectable) 0.41f else 0.35f)
            val mainColor = palette.playerColors[token.colorIndex]
            val darkColor = palette.playerDarkColors[token.colorIndex]

            if (token.selectable) {
                drawCircle(
                    color = Color.White.copy(alpha = 0.85f),
                    radius = radius * (1.28f * glowPulse),
                    center = pawnCenter,
                )
                drawCircle(
                    color = mainColor.copy(alpha = 0.72f),
                    radius = radius * (1.50f * glowPulse),
                    center = pawnCenter,
                    style = Stroke(width = cell * 0.09f),
                )
            }

            // Ground shadow
            drawCircle(
                color = Color.Black.copy(alpha = if (token.hopHeight > 0.1f) 0.18f else 0.34f),
                radius = radius * (1f - token.hopHeight * 0.25f),
                center = Offset(baseCenter.x, baseCenter.y + cell * 0.08f),
            )
            // Outer white collar
            drawCircle(color = Color.White, radius = radius * 1.07f, center = pawnCenter)
            // Dark outer bevel
            drawCircle(color = darkColor, radius = radius * 0.94f, center = pawnCenter)
            // Glossy sphere body
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(mainColor.copy(alpha = 0.92f).lighten(0.28f), mainColor, darkColor),
                    center = Offset(pawnCenter.x - radius * 0.28f, pawnCenter.y - radius * 0.28f),
                    radius = radius * 1.45f,
                ),
                radius = radius * 0.84f,
                center = pawnCenter,
            )
            // Ludo King inner white pin ring
            drawCircle(
                color = Color.White.copy(alpha = 0.70f),
                radius = radius * 0.38f,
                center = Offset(pawnCenter.x, pawnCenter.y - radius * 0.02f),
                style = Stroke(width = cell * 0.06f),
            )
            // Specular highlight dot
            drawCircle(
                color = Color.White.copy(alpha = 0.85f),
                radius = radius * 0.17f,
                center = Offset(pawnCenter.x - radius * 0.28f, pawnCenter.y - radius * 0.28f),
            )
        }
    }
}

private fun Color.lighten(amount: Float): Color = Color(
    red = (red + (1f - red) * amount).coerceIn(0f, 1f),
    green = (green + (1f - green) * amount).coerceIn(0f, 1f),
    blue = (blue + (1f - blue) * amount).coerceIn(0f, 1f),
    alpha = 1f,
)

private fun DrawScope.cellCenter(cell: Float, col: Float, row: Float): Offset =
    Offset((col + 0.5f) * cell, (row + 0.5f) * cell)

private fun DrawScope.drawCellRect(
    cell: Float,
    col: Int,
    row: Int,
    fill: Color,
    stroke: Color,
) {
    val tl = Offset(col * cell, row * cell)
    val sz = Size(cell, cell)
    drawRect(color = fill, topLeft = tl, size = sz)
    drawRect(color = stroke, topLeft = tl, size = sz, style = Stroke(width = 1.4f))
}

private fun DrawScope.drawEntryArrow(cell: Float, col: Float, row: Float, angleDeg: Float, color: Color) {
    val c = cellCenter(cell, col, row)
    val rad = Math.toRadians(angleDeg.toDouble())
    val fwdX = cos(rad).toFloat()
    val fwdY = sin(rad).toFloat()
    val perpX = -fwdY
    val perpY = fwdX
    val r = cell * 0.26f
    val tip = Offset(c.x + fwdX * r, c.y + fwdY * r)
    val left = Offset(c.x - fwdX * r * 0.6f + perpX * r * 0.72f, c.y - fwdY * r * 0.6f + perpY * r * 0.72f)
    val right = Offset(c.x - fwdX * r * 0.6f - perpX * r * 0.72f, c.y - fwdY * r * 0.6f - perpY * r * 0.72f)
    val path = Path().apply {
        moveTo(tip.x, tip.y)
        lineTo(left.x, left.y)
        lineTo(right.x, right.y)
        close()
    }
    drawPath(path, color = color)
}

private fun DrawScope.drawHomeYard(
    cell: Float,
    startCol: Int,
    startRow: Int,
    colorIdx: Int,
    active: Boolean,
    glowPulse: Float,
    playerName: String?,
    palette: BoardPalette,
    textMeasurer: TextMeasurer,
) {
    val tl = Offset(startCol * cell, startRow * cell)
    val side = 6f * cell
    val main = palette.playerColors[colorIdx]
    val dark = palette.playerDarkColors[colorIdx]

    drawRect(color = main, topLeft = tl, size = Size(side, side))

    // Active yard inner glow ring
    if (active) {
        drawRect(
            color = Color.White.copy(alpha = (0.5f + 0.35f * (glowPulse - 0.82f)).coerceIn(0.4f, 0.92f)),
            topLeft = Offset(tl.x + cell * 0.08f, tl.y + cell * 0.08f),
            size = Size(side - cell * 0.16f, side - cell * 0.16f),
            style = Stroke(width = cell * 0.18f),
        )
    }

    // Crisp white inner square (classic Ludo King style)
    val inset = cell * 0.88f
    drawRoundRect(
        color = palette.yardInnerBg,
        topLeft = Offset(tl.x + inset, tl.y + inset),
        size = Size(side - inset * 2f, side - inset * 2f),
        cornerRadius = CornerRadius(cell * 0.50f, cell * 0.50f),
    )
    drawRoundRect(
        color = dark.copy(alpha = 0.28f),
        topLeft = Offset(tl.x + inset, tl.y + inset),
        size = Size(side - inset * 2f, side - inset * 2f),
        cornerRadius = CornerRadius(cell * 0.50f, cell * 0.50f),
        style = Stroke(width = 2.2f),
    )

    // 4 recessed circular token bases matching the player's color
    LudoEngine.YARD_COORDS[colorIdx].forEach { pt ->
        val c = cellCenter(cell, pt.col, pt.row)
        drawCircle(color = main, radius = cell * 0.52f, center = c)
        drawCircle(color = Color.White, radius = cell * 0.42f, center = c)
        drawCircle(color = main.copy(alpha = 0.18f), radius = cell * 0.42f, center = c)
    }

    // Player name written neatly directly on the colored base strip
    if (!playerName.isNullOrBlank()) {
        val labelY = if (startRow == 0) tl.y + side - inset * 0.92f else tl.y + inset * 0.08f
        val measured = textMeasurer.measure(
            text = playerName,
            style = TextStyle(
                fontFamily = PlusJakartaSansFontFamily,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.ExtraBold,
                color = if (colorIdx == 2) Color(0xFF2B2100) else Color.White,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            constraints = Constraints(maxWidth = (side - cell * 0.7f).toInt().coerceAtLeast(1)),
        )
        val textX = tl.x + (side - measured.size.width) / 2f
        val textY = labelY + (inset * 0.84f - measured.size.height) / 2f
        drawText(measured, topLeft = Offset(textX, textY))
    }
}

private fun DrawScope.drawTriangle(p1: Offset, p2: Offset, p3: Offset, fill: Color, stroke: Color) {
    val path = Path().apply {
        moveTo(p1.x, p1.y)
        lineTo(p2.x, p2.y)
        lineTo(p3.x, p3.y)
        close()
    }
    drawPath(path = path, color = fill)
    drawPath(path = path, color = stroke, style = Stroke(width = 2.6f))
}

private fun DrawScope.drawStarMarker(center: Offset, radius: Float, color: Color) {
    val path = Path()
    val inner = radius * 0.44f
    for (i in 0 until 10) {
        val angle = -PI / 2.0 + i * PI / 5.0
        val r = if (i % 2 == 0) radius else inner
        val x = center.x + (cos(angle) * r).toFloat()
        val y = center.y + (sin(angle) * r).toFloat()
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    drawPath(path = path, color = color)
}
