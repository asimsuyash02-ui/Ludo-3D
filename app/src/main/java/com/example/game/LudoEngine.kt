package com.example.game

import kotlin.math.abs
import kotlin.random.Random

/**
 * Pure Kotlin Ludo rules engine and 15x15 geometric coordinate mapper.
 * Token step encoding per player:
 *  -1     : Waiting inside home yard
 *  0..50  : On the shared 52-square outer ring (relative to player's start index)
 *  51..55 : Inside player's private 5-square home stretch
 *  56     : Finished inside center goal triangle
 */
object LudoEngine {

    const val YARD = -1
    const val MAX_RING_STEP = 50
    const val GOAL_STEP = 56
    const val TOKENS_PER_PLAYER = 4
    const val BOARD_CELLS = 15

    val START_OFFSETS = listOf(0, 13, 26, 39)
    val SAFE_RING_INDICES = setOf(0, 8, 13, 21, 26, 34, 39, 47)

    // Clockwise 52-square outer ring starting at Red's start tile (6, 13)
    val RING_COORDS: List<GridPoint> = listOf(
        // Red arm heading UP (0..4)
        GridPoint(6f, 13f), GridPoint(6f, 12f), GridPoint(6f, 11f), GridPoint(6f, 10f), GridPoint(6f, 9f),
        // Bottom-left arm heading LEFT (5..10)
        GridPoint(5f, 8f), GridPoint(4f, 8f), GridPoint(3f, 8f), GridPoint(2f, 8f), GridPoint(1f, 8f), GridPoint(0f, 8f),
        // Left turn (11..12)
        GridPoint(0f, 7f), GridPoint(0f, 6f),
        // Green start & top-left arm heading RIGHT (13..17)
        GridPoint(1f, 6f), GridPoint(2f, 6f), GridPoint(3f, 6f), GridPoint(4f, 6f), GridPoint(5f, 6f),
        // Green arm heading UP (18..23)
        GridPoint(6f, 5f), GridPoint(6f, 4f), GridPoint(6f, 3f), GridPoint(6f, 2f), GridPoint(6f, 1f), GridPoint(6f, 0f),
        // Top turn (24..25)
        GridPoint(7f, 0f), GridPoint(8f, 0f),
        // Yellow start & arm heading DOWN (26..30)
        GridPoint(8f, 1f), GridPoint(8f, 2f), GridPoint(8f, 3f), GridPoint(8f, 4f), GridPoint(8f, 5f),
        // Top-right arm heading RIGHT (31..36)
        GridPoint(9f, 6f), GridPoint(10f, 6f), GridPoint(11f, 6f), GridPoint(12f, 6f), GridPoint(13f, 6f), GridPoint(14f, 6f),
        // Right turn (37..38)
        GridPoint(14f, 7f), GridPoint(14f, 8f),
        // Blue start & bottom-right arm heading LEFT (39..43)
        GridPoint(13f, 8f), GridPoint(12f, 8f), GridPoint(11f, 8f), GridPoint(10f, 8f), GridPoint(9f, 8f),
        // Bottom arm heading DOWN (44..49)
        GridPoint(8f, 9f), GridPoint(8f, 10f), GridPoint(8f, 11f), GridPoint(8f, 12f), GridPoint(8f, 13f), GridPoint(8f, 14f),
        // Bottom turn (50..51)
        GridPoint(7f, 14f), GridPoint(6f, 14f),
    )

    // Private 5-square home stretches (step 51..55) per colorIndex (0=Red, 1=Green, 2=Yellow, 3=Blue)
    val HOME_LANES: List<List<GridPoint>> = listOf(
        listOf(GridPoint(7f, 13f), GridPoint(7f, 12f), GridPoint(7f, 11f), GridPoint(7f, 10f), GridPoint(7f, 9f)),
        listOf(GridPoint(1f, 7f), GridPoint(2f, 7f), GridPoint(3f, 7f), GridPoint(4f, 7f), GridPoint(5f, 7f)),
        listOf(GridPoint(7f, 1f), GridPoint(7f, 2f), GridPoint(7f, 3f), GridPoint(7f, 4f), GridPoint(7f, 5f)),
        listOf(GridPoint(13f, 7f), GridPoint(12f, 7f), GridPoint(11f, 7f), GridPoint(10f, 7f), GridPoint(9f, 7f)),
    )

    // 4 yard pedestal coordinates inside each 6x6 corner quadrant (center of cell coords)
    val YARD_COORDS: List<List<GridPoint>> = listOf(
        // Red (bottom-left: cols 0..5, rows 9..14)
        listOf(GridPoint(1.65f, 10.65f), GridPoint(3.35f, 10.65f), GridPoint(1.65f, 12.35f), GridPoint(3.35f, 12.35f)),
        // Green (top-left: cols 0..5, rows 0..5)
        listOf(GridPoint(1.65f, 1.65f), GridPoint(3.35f, 1.65f), GridPoint(1.65f, 3.35f), GridPoint(3.35f, 3.35f)),
        // Yellow (top-right: cols 9..14, rows 0..5)
        listOf(GridPoint(10.65f, 1.65f), GridPoint(12.35f, 1.65f), GridPoint(10.65f, 3.35f), GridPoint(12.35f, 3.35f)),
        // Blue (bottom-right: cols 9..14, rows 9..14)
        listOf(GridPoint(10.65f, 10.65f), GridPoint(12.35f, 10.65f), GridPoint(10.65f, 12.35f), GridPoint(12.35f, 12.35f)),
    )

    // Center goal triangle positions per colorIndex
    val GOAL_COORDS: List<GridPoint> = listOf(
        GridPoint(7f, 7.72f),
        GridPoint(6.28f, 7f),
        GridPoint(7f, 6.28f),
        GridPoint(7.72f, 7f),
    )

    /** Active color indices for balanced 2, 3, or 4 player setups. */
    fun activeColorIndices(playerCount: Int): List<Int> = when (playerCount) {
        2 -> listOf(0, 2)       // Opposite corners: Red vs Yellow
        3 -> listOf(0, 1, 2)    // Red, Green, Yellow
        else -> listOf(0, 1, 2, 3)
    }

    fun initialFlatPositions(): List<Int> = List(4 * TOKENS_PER_PLAYER) { YARD }

    fun ringIndexFor(colorIndex: Int, step: Int): Int? {
        if (step !in 0..MAX_RING_STEP) return null
        return (START_OFFSETS[colorIndex] + step) % RING_COORDS.size
    }

    fun coordinateFor(colorIndex: Int, tokenIndex: Int, step: Int): GridPoint {
        return when {
            step == YARD -> YARD_COORDS[colorIndex][tokenIndex]
            step in 0..MAX_RING_STEP -> RING_COORDS[ringIndexFor(colorIndex, step)!!]
            step in 51..55 -> HOME_LANES[colorIndex][step - 51]
            else -> GOAL_COORDS[colorIndex]
        }
    }

    fun isSafeStep(colorIndex: Int, step: Int): Boolean {
        if (step >= 51 || step == YARD) return true
        val ring = ringIndexFor(colorIndex, step) ?: return false
        return ring in SAFE_RING_INDICES
    }

    fun canMoveToken(currentStep: Int, dice: Int): Boolean {
        if (dice !in 1..6) return false
        if (currentStep == GOAL_STEP) return false
        if (currentStep == YARD) return dice == 6
        return currentStep + dice <= GOAL_STEP
    }

    fun movableTokenIndices(positions: List<Int>, colorIndex: Int, dice: Int): List<Int> {
        val base = colorIndex * TOKENS_PER_PLAYER
        return (0 until TOKENS_PER_PLAYER).filter { t ->
            canMoveToken(positions[base + t], dice)
        }
    }

    fun hasPlayerWon(positions: List<Int>, colorIndex: Int): Boolean {
        val base = colorIndex * TOKENS_PER_PLAYER
        return (0 until TOKENS_PER_PLAYER).all { positions[base + it] == GOAL_STEP }
    }

    data class MoveOutcome(
        val newPositions: List<Int>,
        val capturedTokens: List<Pair<Int, Int>>, // (colorIndex, tokenIndex)
        val reachedGoal: Boolean,
        val leftYard: Boolean,
        val playerWon: Boolean,
        val extraTurn: Boolean,
        val pathSteps: List<Int>, // Intermediate step values for smooth hopping animation
    )

    fun applyMove(
        positions: List<Int>,
        activeColors: List<Int>,
        colorIndex: Int,
        tokenIndex: Int,
        dice: Int,
    ): MoveOutcome {
        val mutable = positions.toMutableList()
        val base = colorIndex * TOKENS_PER_PLAYER
        val oldStep = mutable[base + tokenIndex]
        require(canMoveToken(oldStep, dice)) { "Invalid Ludo move: step=$oldStep dice=$dice" }

        val newStep = if (oldStep == YARD) 0 else oldStep + dice
        val path = if (oldStep == YARD) listOf(0) else ((oldStep + 1)..newStep).toList()
        mutable[base + tokenIndex] = newStep

        val captured = mutableListOf<Pair<Int, Int>>()
        val targetRing = ringIndexFor(colorIndex, newStep)
        if (targetRing != null && targetRing !in SAFE_RING_INDICES) {
            for (otherColor in activeColors) {
                if (otherColor == colorIndex) continue
                val otherBase = otherColor * TOKENS_PER_PLAYER
                for (t in 0 until TOKENS_PER_PLAYER) {
                    val otherStep = mutable[otherBase + t]
                    val otherRing = ringIndexFor(otherColor, otherStep)
                    if (otherRing == targetRing) {
                        mutable[otherBase + t] = YARD
                        captured.add(otherColor to t)
                    }
                }
            }
        }

        val reachedGoal = newStep == GOAL_STEP
        val won = hasPlayerWon(mutable, colorIndex)
        val extraTurn = !won && (dice == 6 || captured.isNotEmpty() || reachedGoal)

        return MoveOutcome(
            newPositions = mutable,
            capturedTokens = captured,
            reachedGoal = reachedGoal,
            leftYard = oldStep == YARD,
            playerWon = won,
            extraTurn = extraTurn,
            pathSteps = path,
        )
    }

    /** Smart heuristic bot AI supporting Casual, Clever, and Sharp difficulties. */
    fun chooseBotToken(
        positions: List<Int>,
        activeColors: List<Int>,
        botColor: Int,
        dice: Int,
        difficulty: BotDifficulty,
    ): Int? {
        val movable = movableTokenIndices(positions, botColor, dice)
        if (movable.isEmpty()) return null
        if (movable.size == 1) return movable.first()
        if (difficulty == BotDifficulty.EASY && Random.nextFloat() < 0.45f) {
            return movable.random()
        }

        val base = botColor * TOKENS_PER_PLAYER
        return movable.maxByOrNull { tokenIdx ->
            val current = positions[base + tokenIdx]
            val target = if (current == YARD) 0 else current + dice
            var score = 0

            // Top priority: reach the goal
            if (target == GOAL_STEP) score += 1200

            // Capture an opponent token
            val targetRing = ringIndexFor(botColor, target)
            if (targetRing != null && targetRing !in SAFE_RING_INDICES) {
                val canCapture = activeColors.any { other ->
                    other != botColor && (0 until TOKENS_PER_PLAYER).any { t ->
                        ringIndexFor(other, positions[other * TOKENS_PER_PLAYER + t]) == targetRing
                    }
                }
                if (canCapture) score += if (difficulty == BotDifficulty.MASTER) 950 else 700
            }

            // Enter the safe home lane
            if (current <= MAX_RING_STEP && target in 51..55) score += 450

            // Bring a new token out of yard on 6
            if (current == YARD) score += 380

            // Land on a safe star square
            if (targetRing != null && targetRing in SAFE_RING_INDICES) score += 260

            // Escape danger if currently vulnerable
            if (difficulty != BotDifficulty.EASY && current in 0..MAX_RING_STEP && !isSafeStep(botColor, current)) {
                val myRing = ringIndexFor(botColor, current)
                if (myRing != null && isRingThreatened(positions, activeColors, botColor, myRing)) {
                    score += 320
                }
            }

            // Avoid stepping right in front of an enemy on Sharp difficulty
            if (difficulty == BotDifficulty.MASTER && targetRing != null && targetRing !in SAFE_RING_INDICES) {
                if (isRingThreatened(positions, activeColors, botColor, targetRing)) {
                    score -= 220
                }
            }

            // Slight preference for advancing the furthest token
            score += target * 2
            score
        }
    }

    private fun isRingThreatened(
        positions: List<Int>,
        activeColors: List<Int>,
        myColor: Int,
        ringIndex: Int,
    ): Boolean {
        for (other in activeColors) {
            if (other == myColor) continue
            for (t in 0 until TOKENS_PER_PLAYER) {
                val step = positions[other * TOKENS_PER_PLAYER + t]
                val otherRing = ringIndexFor(other, step) ?: continue
                val dist = (ringIndex - otherRing + RING_COORDS.size) % RING_COORDS.size
                if (dist in 1..6) return true
            }
        }
        return false
    }

    /** Returns color-coded offset vectors when multiple tokens share the same square. */
    fun stackOffsetFor(indexInStack: Int, stackSize: Int): Pair<Float, Float> {
        if (stackSize <= 1) return 0f to 0f
        val d = 0.22f
        return when (stackSize) {
            2 -> if (indexInStack == 0) -d to 0f else d to 0f
            3 -> when (indexInStack) {
                0 -> 0f to -d
                1 -> -d to d * 0.8f
                else -> d to d * 0.8f
            }
            else -> when (indexInStack % 4) {
                0 -> -d to -d
                1 -> d to -d
                2 -> -d to d
                else -> d to d
            }
        }
    }

    fun isSameGridCell(a: GridPoint, b: GridPoint): Boolean =
        abs(a.col - b.col) < 0.05f && abs(a.row - b.row) < 0.05f
}
