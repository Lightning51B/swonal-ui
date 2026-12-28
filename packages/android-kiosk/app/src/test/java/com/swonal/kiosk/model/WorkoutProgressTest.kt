package com.swonal.kiosk.model

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class WorkoutProgressTest {
    private fun step(id: String, block: Int, item: Int, set: Int, source: String? = null) =
        RoutineStep(block, if (source == null) "SUPERSET" else "STRAIGHT_SET", item, id, set, 3, 10,
            20.0, "standard", 0, 0, sourceSet = source)

    @Test
    fun `only matching logged occurrences count when skipping or revisiting`() {
        val steps = (1..3).flatMap { round -> (0..3).map { step("curl", 1, it, round) } }
        val logs = listOf(SetLog(exerciseId = "curl", stepIndex = 2), SetLog(exerciseId = "row", stepIndex = 3))
        val value = WorkoutProgress.build(steps, 7, logs + logs)!!
        assertEquals(2, value.round)
        assertEquals(3, value.rounds)
        assertEquals(listOf(ProgressSegment(12, 8)), value.segments)
        assertEquals(listOf(false, false, true), value.moves.map { it.active })
        assertEquals(listOf(true, false, false), value.moves[1].sets)
        assertEquals(listOf(false, false, false), value.moves[2].sets)
        assertNull(WorkoutProgress.build(emptyList(), 0, logs))
    }

    @Test
    fun `split program rounds retain the source block and timed prescription`() {
        val steps = listOf(step("warm", 0, 0, 1)) + (1..3).flatMap { round ->
            listOf("press", "row", "raise").mapIndexed { i, id ->
                step(id, 3*round+i, 0, 1, "Block 2 · Round $round · Set $round/3")
            }
        }
        val timed = steps.dropLast(1) + steps.last().copy(targetSeconds = 35, targetReps = 1)
        val value = WorkoutProgress.build(timed, 9, emptyList())!!
        assertEquals(listOf(ProgressSegment(1, 0), ProgressSegment(9, 9)), value.segments)
        assertEquals("SUPERSET", value.type)
        assertEquals(3, value.round)
        assertEquals(3, value.moves.last().sets.size)
        assertEquals("35s", value.moves.last().target)
    }
}
