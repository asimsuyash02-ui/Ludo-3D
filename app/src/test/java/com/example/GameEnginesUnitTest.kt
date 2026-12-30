package com.example

import com.example.game.BotDifficulty
import com.example.game.LudoEngine
import com.example.game.SnakesLaddersEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GameEnginesUnitTest {

    @Test
    fun ludoRingHas52UniqueCoordinates() {
        assertEquals(52, LudoEngine.RING_COORDS.size)
        assertEquals(52, LudoEngine.RING_COORDS.distinct().size)
    }

    @Test
    fun ludoHomeLanesEndAdjacentToCenter() {
        // Every home lane has 5 cells leading strictly toward (7,7)
        LudoEngine.HOME_LANES.forEach { lane ->
            assertEquals(5, lane.size)
        }
        assertEquals(7f, LudoEngine.HOME_LANES[0].last().col)
        assertEquals(9f, LudoEngine.HOME_LANES[0].last().row)
        assertEquals(5f, LudoEngine.HOME_LANES[1].last().col)
        assertEquals(7f, LudoEngine.HOME_LANES[1].last().row)
        assertEquals(7f, LudoEngine.HOME_LANES[2].last().col)
        assertEquals(5f, LudoEngine.HOME_LANES[2].last().row)
        assertEquals(9f, LudoEngine.HOME_LANES[3].last().col)
        assertEquals(7f, LudoEngine.HOME_LANES[3].last().row)
    }

    @Test
    fun ludoNeedsSixToLeaveYardAndExactRollToGoal() {
        assertFalse(LudoEngine.canMoveToken(LudoEngine.YARD, 5))
        assertTrue(LudoEngine.canMoveToken(LudoEngine.YARD, 6))
        assertFalse(LudoEngine.canMoveToken(54, 3))
        assertTrue(LudoEngine.canMoveToken(54, 2))
    }

    @Test
    fun ludoCaptureSendsOpponentToYardAndGrantsExtraTurn() {
        val pos = LudoEngine.initialFlatPositions().toMutableList()
        // Red token 0 at step 1 (ring index 1)
        pos[0] = 1
        // Yellow token 0 at ring index 4 -> relative step for Yellow (offset 26): (4 - 26 + 52) % 52 = 30
        pos[2 * 4] = 30
        val outcome = LudoEngine.applyMove(pos, listOf(0, 2), colorIndex = 0, tokenIndex = 0, dice = 3)
        assertEquals(1, outcome.capturedTokens.size)
        assertEquals(LudoEngine.YARD, outcome.newPositions[2 * 4])
        assertTrue(outcome.extraTurn)
    }

    @Test
    fun ludoBotChoosesCapturingOrWinningMove() {
        val pos = LudoEngine.initialFlatPositions().toMutableList()
        pos[0] = 55 // Token 0 is 1 away from goal!
        pos[1] = 10 // Token 1 is mid-board
        val chosen = LudoEngine.chooseBotToken(pos, listOf(0, 2), 0, 1, BotDifficulty.SMART)
        assertEquals(0, chosen)
    }

    @Test
    fun snakesAndLaddersEndpointsAreDisjointAndBalanced() {
        val ladderStarts = SnakesLaddersEngine.LADDERS.keys
        val ladderEnds = SnakesLaddersEngine.LADDERS.values
        val snakeHeads = SnakesLaddersEngine.SNAKES.keys
        val snakeTails = SnakesLaddersEngine.SNAKES.values
        assertTrue(ladderStarts.all { it < SnakesLaddersEngine.LADDERS[it]!! })
        assertTrue(snakeHeads.all { it > SnakesLaddersEngine.SNAKES[it]!! })
        val all = ladderStarts + ladderEnds + snakeHeads + snakeTails
        assertEquals(all.size, all.toSet().size)
    }

    @Test
    fun snakesSerpentineCoordinatesRoundTrip() {
        for (sq in 1..100) {
            val g = SnakesLaddersEngine.squareToGrid(sq)
            assertEquals(sq, SnakesLaddersEngine.gridToSquare(g.col.toInt(), g.row.toInt()))
        }
        assertNotNull(SnakesLaddersEngine.computeMove(2, 1).slideKind)
        assertEquals(22, SnakesLaddersEngine.computeMove(2, 1).finalSquare)
        assertEquals(78, SnakesLaddersEngine.computeMove(96, 2).finalSquare)
        assertTrue(SnakesLaddersEngine.computeMove(98, 5).bounceOvershoot)
        assertTrue(SnakesLaddersEngine.computeMove(97, 3).playerWon)
    }
}
