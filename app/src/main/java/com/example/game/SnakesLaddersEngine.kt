package com.example.game

/**
 * Pure Kotlin Snakes & Ladders 10x10 serpentine board engine.
 * Positions are 0 (off board, ready to enter) through 100 (victory!).
 */
object SnakesLaddersEngine {

    const val BOARD_SIZE = 10
    const val START_POSITION = 0
    const val GOAL_POSITION = 100

    // Balanced ladders (bottom -> top)
    val LADDERS: Map<Int, Int> = mapOf(
        3 to 22,
        8 to 30,
        17 to 46,
        28 to 84,
        39 to 61,
        51 to 67,
        63 to 81,
        74 to 93,
    )

    // Playful snakes (head -> tail)
    val SNAKES: Map<Int, Int> = mapOf(
        98 to 78,
        95 to 56,
        87 to 36,
        73 to 49,
        62 to 19,
        54 to 34,
        47 to 26,
        32 to 10,
    )

    /** Maps square number 1..100 to cell grid coordinates (0..9, 0..9). */
    fun squareToGrid(square: Int): GridPoint {
        if (square <= 0) return GridPoint(-0.4f, 9f)
        val clamped = square.coerceIn(1, GOAL_POSITION)
        val zeroBased = clamped - 1
        val rowFromBottom = zeroBased / BOARD_SIZE
        val colInRow = zeroBased % BOARD_SIZE
        val col = if (rowFromBottom % 2 == 0) colInRow else (BOARD_SIZE - 1 - colInRow)
        val row = (BOARD_SIZE - 1) - rowFromBottom
        return GridPoint(col.toFloat(), row.toFloat())
    }

    /** Maps cell grid row (0..9) and col (0..9) to board square number 1..100. */
    fun gridToSquare(col: Int, row: Int): Int {
        val rowFromBottom = (BOARD_SIZE - 1) - row
        val colInRow = if (rowFromBottom % 2 == 0) col else (BOARD_SIZE - 1 - col)
        return rowFromBottom * BOARD_SIZE + colInRow + 1
    }

    enum class SlideKind { NONE, LADDER, SNAKE }

    data class SnakesMoveOutcome(
        val hopSquares: List<Int>,
        val preSlideSquare: Int,
        val finalSquare: Int,
        val slideKind: SlideKind,
        val bounceOvershoot: Boolean,
        val playerWon: Boolean,
        val extraTurn: Boolean,
    )

    fun computeMove(currentPosition: Int, dice: Int): SnakesMoveOutcome {
        require(dice in 1..6) { "Dice must be 1..6, got $dice" }
        val target = currentPosition + dice
        val hopSquares: List<Int>
        val landed: Int
        val overshot: Boolean

        if (target > GOAL_POSITION) {
            // Exact roll required: gently stay put and bounce visually to 100 and back?
            // Keeping player in place with a brief feedback bounce is clearest & fairest.
            overshot = true
            landed = currentPosition
            hopSquares = emptyList()
        } else {
            overshot = false
            landed = target
            hopSquares = ((currentPosition + 1)..target).toList()
        }

        val ladderTop = LADDERS[landed]
        val snakeTail = SNAKES[landed]
        val (finalSq, slideKind) = when {
            ladderTop != null -> ladderTop to SlideKind.LADDER
            snakeTail != null -> snakeTail to SlideKind.SNAKE
            else -> landed to SlideKind.NONE
        }

        val won = finalSq == GOAL_POSITION
        val extraTurn = !won && dice == 6
        return SnakesMoveOutcome(
            hopSquares = hopSquares,
            preSlideSquare = landed,
            finalSquare = finalSq,
            slideKind = slideKind,
            bounceOvershoot = overshot,
            playerWon = won,
            extraTurn = extraTurn,
        )
    }

    fun initialFlatPositions(): List<Int> = List(4) { START_POSITION }

    /**
     * Evaluates a point along the exact cubic Bezier curve of a snake (t = 0 head -> t = 1 tail)
     * in grid-coordinate space (0..10), so drawing and pawn slide animations match perfectly.
     */
    fun snakeControlPointsGrid(headSq: Int, tailSq: Int): Triple<GridPoint, GridPoint, GridPoint> {
        val h = squareToGrid(headSq)
        val e = squareToGrid(tailSq)
        val dx = e.col - h.col
        val dy = e.row - h.row
        val len = kotlin.math.hypot(dx, dy).coerceAtLeast(0.5f)
        val nx = -dy / len
        val ny = dx / len
        val waveDir = if (headSq % 2 == 0) 1f else -1f
        val amp = (len * 0.24f).coerceIn(0.65f, 1.35f) * waveDir
        val cp1 = GridPoint(h.col + dx * 0.30f + nx * amp, h.row + dy * 0.30f + ny * amp)
        val cp2 = GridPoint(h.col + dx * 0.70f - nx * amp * 0.95f, h.row + dy * 0.70f - ny * amp * 0.95f)
        return Triple(cp1, cp2, e)
    }

    fun sampleSnakeGridPoint(headSq: Int, tailSq: Int, t: Float): GridPoint {
        val u = t.coerceIn(0f, 1f)
        val inv = 1f - u
        val h = squareToGrid(headSq)
        val (cp1, cp2, e) = snakeControlPointsGrid(headSq, tailSq)
        val col = inv * inv * inv * h.col +
            3f * inv * inv * u * cp1.col +
            3f * inv * u * u * cp2.col +
            u * u * u * e.col
        val row = inv * inv * inv * h.row +
            3f * inv * inv * u * cp1.row +
            3f * inv * u * u * cp2.row +
            u * u * u * e.row
        return GridPoint(col, row)
    }
}
