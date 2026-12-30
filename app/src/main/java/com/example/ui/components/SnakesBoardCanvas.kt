package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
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
import com.example.game.SnakesLaddersEngine
import com.example.ui.theme.BoardPalette
import com.example.ui.theme.PlusJakartaSansFontFamily
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

data class VisualSnakeToken(
    val colorIndex: Int,
    val gridPoint: GridPoint,
    val hopHeight: Float = 0f,
    val isActive: Boolean = false,
)

// Vivid classic Ludo King-style alternating checkerboard colors (always bright!)
private val SnakeCellPalette = listOf(
    Color(0xFFFFFDF7), // Soft ivory
    Color(0xFFD6F5E3), // Fresh mint
    Color(0xFFD0EBFF), // Clear sky
    Color(0xFFFFE5D6), // Warm peach
    Color(0xFFFFF3BF), // Sunny cream
)

private data class SnakeSkin(val body: Color, val belly: Color, val spot: Color)

private val SnakeSkins = listOf(
    SnakeSkin(Color(0xFF1B8A5A), Color(0xFF7BE0AD), Color(0xFF0E4F32)), // Emerald Viper
    SnakeSkin(Color(0xFFD93B3B), Color(0xFFFFB4A2), Color(0xFF7A1414)), // Coral Cobra
    SnakeSkin(Color(0xFF7048E8), Color(0xFFD0BFFF), Color(0xFF3E208E)), // Violet Python
    SnakeSkin(Color(0xFFE8590C), Color(0xFFFFD8A8), Color(0xFF8A2E00)), // Sunset Serpent
    SnakeSkin(Color(0xFF0C8599), Color(0xFF99E9F2), Color(0xFF064854)), // Teal Boa
)

/**
 * Edge-to-edge Ludo King-inspired 10x10 Snakes & Ladders board.
 * Zero outer border, vivid pastel checkerboard unaffected by Dark Mode,
 * rich 3D wooden ladders, and tapered organic illustrated snakes.
 */
@Composable
fun SnakesBoardCanvas(
    palette: BoardPalette,
    tokens: List<VisualSnakeToken>,
    playerNames: List<String>,
    activeColorIndex: Int,
    modifier: Modifier = Modifier,
) {
    val textMeasurer: TextMeasurer = rememberTextMeasurer()

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1f / 1.07f)
            .testTag("snakes_board_canvas")
            .semantics { contentDescription = "Snakes and Ladders game board" },
    ) {
        val boardSide = size.width
        val cell = boardSide / SnakesLaddersEngine.BOARD_SIZE

        // 1. Vibrant 10x10 checkered board (edge-to-edge, zero outer border!)
        for (row in 0 until SnakesLaddersEngine.BOARD_SIZE) {
            for (col in 0 until SnakesLaddersEngine.BOARD_SIZE) {
                val squareNum = SnakesLaddersEngine.gridToSquare(col, row)
                val isGoal = squareNum == 100
                val isStart = squareNum == 1
                val fill = when {
                    isGoal -> Color(0xFFFFCA28)
                    isStart -> Color(0xFFA5D6A7)
                    else -> SnakeCellPalette[(row * 3 + col) % SnakeCellPalette.size]
                }
                val tl = Offset(col * cell, row * cell)
                drawRect(color = fill, topLeft = tl, size = Size(cell, cell))
                drawRect(
                    color = Color(0xFFB5C0CA),
                    topLeft = tl,
                    size = Size(cell, cell),
                    style = Stroke(width = 1.2f),
                )

                // Bold square numbers in top-left corner
                val numText = when {
                    isGoal -> "100"
                    else -> squareNum.toString()
                }
                val numColor = when {
                    isGoal -> Color(0xFF4E2A00)
                    isStart -> Color(0xFF1B5E20)
                    else -> Color(0xFF2B3540)
                }
                val textResult = textMeasurer.measure(
                    text = numText,
                    style = TextStyle(
                        fontFamily = PlusJakartaSansFontFamily,
                        fontSize = if (isGoal) 9.sp else 9.5.sp,
                        fontWeight = if (isGoal || isStart || squareNum % 10 == 0) FontWeight.ExtraBold else FontWeight.Bold,
                        color = numColor,
                    ),
                )
                drawText(
                    textLayoutResult = textResult,
                    topLeft = Offset(tl.x + cell * 0.08f, tl.y + cell * 0.06f),
                )

                if (isGoal) {
                    drawMiniCrown(
                        center = Offset(tl.x + cell * 0.52f, tl.y + cell * 0.62f),
                        size = cell * 0.28f,
                    )
                } else if (isStart) {
                    val arrowCenter = Offset(tl.x + cell * 0.55f, tl.y + cell * 0.64f)
                    val path = Path().apply {
                        moveTo(arrowCenter.x + cell * 0.18f, arrowCenter.y)
                        lineTo(arrowCenter.x - cell * 0.12f, arrowCenter.y - cell * 0.16f)
                        lineTo(arrowCenter.x - cell * 0.12f, arrowCenter.y + cell * 0.16f)
                        close()
                    }
                    drawPath(path, Color(0xFF1B5E20))
                }
            }
        }

        // 2. Shaded 3D wooden ladders
        SnakesLaddersEngine.LADDERS.forEach { (startSq, endSq) ->
            drawRichWoodenLadder(
                start = squareCenter(cell, startSq),
                end = squareCenter(cell, endSq),
                cell = cell,
                woodMain = palette.ladderWood,
                woodDark = palette.ladderWoodDark,
                rungColor = palette.ladderRung,
            )
        }

        // 3. Illustrated tapered curved snakes with distinct skins
        SnakesLaddersEngine.SNAKES.entries.forEachIndexed { idx, (headSq, tailSq) ->
            val skin = SnakeSkins[idx % SnakeSkins.size]
            drawIllustratedSnake(
                headSq = headSq,
                tailSq = tailSq,
                cell = cell,
                skin = skin,
            )
        }

        // 4. Slim integrated bottom player base strip directly beneath row 1..10
        val stripTop = boardSide
        val stripHeight = size.height - stripTop
        val count = playerNames.size.coerceAtLeast(1)
        val segW = boardSide / count
        playerNames.forEachIndexed { idx, name ->
            val sx = idx * segW
            val color = palette.playerColors[idx % 4]
            val active = idx == activeColorIndex
            drawRect(
                color = if (active) color else color.copy(alpha = 0.78f),
                topLeft = Offset(sx, stripTop),
                size = Size(segW, stripHeight),
            )
            if (active) {
                drawRect(
                    color = Color.White,
                    topLeft = Offset(sx + 1.5f, stripTop + 1.5f),
                    size = Size(segW - 3f, stripHeight - 3f),
                    style = Stroke(width = 3.2f),
                )
            }
            val measured = textMeasurer.measure(
                text = name,
                style = TextStyle(
                    fontFamily = PlusJakartaSansFontFamily,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (idx == 2) Color(0xFF2B2100) else Color.White,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                constraints = Constraints(maxWidth = (segW - 10f).toInt().coerceAtLeast(1)),
            )
            drawText(
                measured,
                topLeft = Offset(
                    x = sx + (segW - measured.size.width) / 2f,
                    y = stripTop + (stripHeight - measured.size.height) / 2f,
                ),
            )
        }

        // 5. Glossy 3D pawn tokens
        val grouped = tokens.groupBy {
            "${(it.gridPoint.col * 10).toInt()}_${(it.gridPoint.row * 10).toInt()}"
        }
        val positioned = mutableListOf<Triple<VisualSnakeToken, Float, Float>>()
        grouped.values.forEach { stack ->
            stack.forEachIndexed { idx, token ->
                val (ox, oy) = LudoEngine.stackOffsetFor(idx, stack.size)
                positioned.add(Triple(token, ox, oy))
            }
        }
        positioned.sortBy { if (it.first.isActive) 1 else 0 }

        positioned.forEach { (token, ox, oy) ->
            val baseX = ((token.gridPoint.col + 0.5f + ox) * cell).coerceIn(cell * 0.25f, boardSide - cell * 0.25f)
            val baseY = ((token.gridPoint.row + 0.5f + oy) * cell).coerceIn(cell * 0.25f, boardSide - cell * 0.25f)
            val liftY = token.hopHeight * cell * 0.72f
            val center = Offset(baseX, baseY - liftY)
            val r = cell * if (token.isActive) 0.36f else 0.30f
            val color = palette.playerColors[token.colorIndex]
            val dark = palette.playerDarkColors[token.colorIndex]

            if (token.isActive) {
                drawCircle(color = Color.White.copy(alpha = 0.85f), radius = r * 1.32f, center = center)
                drawCircle(color = color.copy(alpha = 0.6f), radius = r * 1.48f, center = center, style = Stroke(cell * 0.07f))
            }
            drawCircle(
                color = Color.Black.copy(alpha = 0.30f),
                radius = r * (1f - token.hopHeight * 0.22f),
                center = Offset(baseX, baseY + cell * 0.08f),
            )
            drawCircle(color = Color.White, radius = r * 1.07f, center = center)
            drawCircle(color = dark, radius = r * 0.94f, center = center)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(color.lightenSnake(0.30f), color, dark),
                    center = Offset(center.x - r * 0.24f, center.y - r * 0.24f),
                    radius = r * 1.35f,
                ),
                radius = r * 0.84f,
                center = center,
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.72f),
                radius = r * 0.36f,
                center = center,
                style = Stroke(cell * 0.055f),
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.85f),
                radius = r * 0.16f,
                center = Offset(center.x - r * 0.26f, center.y - r * 0.26f),
            )
        }
    }
}

private fun Color.lightenSnake(amount: Float): Color = Color(
    red = (red + (1f - red) * amount).coerceIn(0f, 1f),
    green = (green + (1f - green) * amount).coerceIn(0f, 1f),
    blue = (blue + (1f - blue) * amount).coerceIn(0f, 1f),
    alpha = 1f,
)

private fun squareCenter(cell: Float, square: Int): Offset {
    val g = SnakesLaddersEngine.squareToGrid(square)
    return Offset((g.col + 0.5f) * cell, (g.row + 0.5f) * cell)
}

private fun DrawScope.drawMiniCrown(center: Offset, size: Float) {
    val path = Path().apply {
        moveTo(center.x - size, center.y + size * 0.55f)
        lineTo(center.x - size * 1.05f, center.y - size * 0.35f)
        lineTo(center.x - size * 0.4f, center.y + size * 0.05f)
        lineTo(center.x, center.y - size * 0.75f)
        lineTo(center.x + size * 0.4f, center.y + size * 0.05f)
        lineTo(center.x + size * 1.05f, center.y - size * 0.35f)
        lineTo(center.x + size, center.y + size * 0.55f)
        close()
    }
    drawPath(path, Color(0xFFB71C1C))
    drawPath(path, Color(0xFF4E2A00), style = Stroke(width = 1.6f))
}

private fun DrawScope.drawRichWoodenLadder(
    start: Offset,
    end: Offset,
    cell: Float,
    woodMain: Color,
    woodDark: Color,
    rungColor: Color,
) {
    val dx = end.x - start.x
    val dy = end.y - start.y
    val len = hypot(dx, dy).coerceAtLeast(1f)
    val nx = -dy / len
    val ny = dx / len
    val halfWidth = cell * 0.24f

    val l1 = Offset(start.x + nx * halfWidth, start.y + ny * halfWidth)
    val l2 = Offset(end.x + nx * halfWidth, end.y + ny * halfWidth)
    val r1 = Offset(start.x - nx * halfWidth, start.y - ny * halfWidth)
    val r2 = Offset(end.x - nx * halfWidth, end.y - ny * halfWidth)

    val shadow = Offset(cell * 0.06f, cell * 0.08f)
    drawLine(Color.Black.copy(alpha = 0.22f), l1 + shadow, l2 + shadow, strokeWidth = cell * 0.14f, cap = StrokeCap.Round)
    drawLine(Color.Black.copy(alpha = 0.22f), r1 + shadow, r2 + shadow, strokeWidth = cell * 0.14f, cap = StrokeCap.Round)

    val rungs = (len / (cell * 0.44f)).toInt().coerceIn(3, 15)
    for (i in 1 until rungs) {
        val t = i.toFloat() / rungs
        val rl = Offset(l1.x + (l2.x - l1.x) * t, l1.y + (l2.y - l1.y) * t)
        val rr = Offset(r1.x + (r2.x - r1.x) * t, r1.y + (r2.y - r1.y) * t)
        drawLine(Color.Black.copy(alpha = 0.18f), rl + shadow * 0.6f, rr + shadow * 0.6f, strokeWidth = cell * 0.10f, cap = StrokeCap.Round)
        drawLine(woodDark, rl, rr, strokeWidth = cell * 0.125f, cap = StrokeCap.Round)
        drawLine(rungColor, rl, rr, strokeWidth = cell * 0.085f, cap = StrokeCap.Round)
    }

    // Left rail with dark bevel & warm highlight
    drawLine(woodDark, l1, l2, strokeWidth = cell * 0.145f, cap = StrokeCap.Round)
    drawLine(woodMain, l1, l2, strokeWidth = cell * 0.10f, cap = StrokeCap.Round)
    drawLine(rungColor.copy(alpha = 0.7f), l1, l2, strokeWidth = cell * 0.032f, cap = StrokeCap.Round)

    // Right rail with dark bevel & warm highlight
    drawLine(woodDark, r1, r2, strokeWidth = cell * 0.145f, cap = StrokeCap.Round)
    drawLine(woodMain, r1, r2, strokeWidth = cell * 0.10f, cap = StrokeCap.Round)
    drawLine(rungColor.copy(alpha = 0.7f), r1, r2, strokeWidth = cell * 0.032f, cap = StrokeCap.Round)
}

private fun DrawScope.drawIllustratedSnake(
    headSq: Int,
    tailSq: Int,
    cell: Float,
    skin: SnakeSkin,
) {
    val samples = 46
    val points = (0..samples).map { i ->
        val t = i.toFloat() / samples
        val gp = SnakesLaddersEngine.sampleSnakeGridPoint(headSq, tailSq, t)
        Offset((gp.col + 0.5f) * cell, (gp.row + 0.5f) * cell)
    }

    // 1. Soft ground shadow beneath snake body
    for (i in 0 until samples) {
        val t = i.toFloat() / samples
        val r = cell * (0.165f * (1f - t * 0.72f) + 0.02f)
        drawCircle(
            color = Color.Black.copy(alpha = 0.16f),
            radius = r,
            center = points[i] + Offset(cell * 0.05f, cell * 0.07f),
        )
    }

    // 2. Dark body outline for crisp cartoon depth
    for (i in samples downTo 0) {
        val t = i.toFloat() / samples
        val r = cell * (0.165f * (1f - t * 0.74f) + 0.028f)
        drawCircle(color = skin.spot, radius = r, center = points[i])
    }

    // 3. Tapered main body fill + dorsal spots & belly sheen
    for (i in samples downTo 0) {
        val t = i.toFloat() / samples
        val r = cell * (0.145f * (1f - t * 0.76f) + 0.018f)
        drawCircle(color = skin.body, radius = r, center = points[i])
        if (i in 4 until samples - 4 && i % 4 == 0) {
            drawCircle(
                color = skin.belly.copy(alpha = 0.85f),
                radius = r * 0.56f,
                center = points[i],
            )
            drawCircle(
                color = skin.spot.copy(alpha = 0.65f),
                radius = r * 0.25f,
                center = points[i],
            )
        }
    }

    // 4. Flared triangular snake head oriented along exact neck tangent
    val head = points[0]
    val neck = points[2]
    val angle = atan2(head.y - neck.y, head.x - neck.x)
    val perp = angle + (PI / 2.0).toFloat()
    val fx = cos(angle)
    val fy = sin(angle)
    val px = cos(perp)
    val py = sin(perp)

    // Forked crimson tongue
    val tongueBase = Offset(head.x + fx * cell * 0.20f, head.y + fy * cell * 0.20f)
    val tongueMid = Offset(head.x + fx * cell * 0.36f, head.y + fy * cell * 0.36f)
    val forkL = Offset(tongueMid.x + fx * cell * 0.12f + px * cell * 0.07f, tongueMid.y + fy * cell * 0.12f + py * cell * 0.07f)
    val forkR = Offset(tongueMid.x + fx * cell * 0.12f - px * cell * 0.07f, tongueMid.y + fy * cell * 0.12f - py * cell * 0.07f)
    drawLine(Color(0xFFE53935), tongueBase, tongueMid, strokeWidth = cell * 0.045f, cap = StrokeCap.Round)
    drawLine(Color(0xFFE53935), tongueMid, forkL, strokeWidth = cell * 0.036f, cap = StrokeCap.Round)
    drawLine(Color(0xFFE53935), tongueMid, forkR, strokeWidth = cell * 0.036f, cap = StrokeCap.Round)

    // Head silhouette
    val headOutline = cell * 0.26f
    drawCircle(color = skin.spot, radius = headOutline, center = head)
    drawCircle(color = skin.body, radius = headOutline * 0.88f, center = head)
    // Snout
    val snout = Offset(head.x + fx * cell * 0.13f, head.y + fy * cell * 0.13f)
    drawCircle(color = skin.spot, radius = cell * 0.16f, center = snout)
    drawCircle(color = skin.body, radius = cell * 0.135f, center = snout)

    // Expressive glossy eyes with slit pupils
    val eyeSide = cell * 0.115f
    val eyeFwd = cell * 0.06f
    val e1 = Offset(head.x + px * eyeSide + fx * eyeFwd, head.y + py * eyeSide + fy * eyeFwd)
    val e2 = Offset(head.x - px * eyeSide + fx * eyeFwd, head.y - py * eyeSide + fy * eyeFwd)
    drawCircle(Color(0xFFFFF176), radius = cell * 0.072f, center = e1)
    drawCircle(Color(0xFFFFF176), radius = cell * 0.072f, center = e2)
    drawCircle(Color(0xFF1A1A1A), radius = cell * 0.036f, center = e1 + Offset(fx * cell * 0.015f, fy * cell * 0.015f))
    drawCircle(Color(0xFF1A1A1A), radius = cell * 0.036f, center = e2 + Offset(fx * cell * 0.015f, fy * cell * 0.015f))
    drawCircle(Color.White, radius = cell * 0.018f, center = e1 - Offset(px * cell * 0.015f, py * cell * 0.015f))
    drawCircle(Color.White, radius = cell * 0.018f, center = e2 - Offset(px * cell * 0.015f, py * cell * 0.015f))
}
