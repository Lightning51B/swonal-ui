package com.swonal.kiosk.ui.dialogs

import com.swonal.kiosk.db.TrainingProgram
import com.swonal.kiosk.db.localDay
import com.swonal.kiosk.model.Exercise
import com.swonal.kiosk.model.User
import com.swonal.kiosk.net.KioskUiState
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class TrainingHomeTest {
    @Test fun onlyMovementChangesWithinTheSameSessionRequestSetup() {
        val first = StageKey("a","s",0,"row","HANDLES")
        assertFalse(first.copy(step = 1).newMovement(first))
        assertTrue(first.copy(step = 1, accessory = "BAR").newMovement(first))
        assertTrue(first.copy(step = 1, exercise = "curl").newMovement(first))
        assertFalse(first.copy(step = 1, owner = "b", exercise = "curl").newMovement(first))
        assertFalse(first.copy(step = 1, session = "replacement", exercise = "curl").newMovement(first))
    }

    @Test fun restWaitsForPresentationAndFollowsTheActualNextStep() {
        val page = RestPresentation()
        val first = StageKey("a","s",0,"row","HANDLES")
        assertTrue(page.pending(first, true))
        assertTrue(page.pending(first, true)) // still blocked by telemetry or another dialog
        page.presented(first)
        assertFalse(page.pending(first, true)) // Back, pause or extend
        val second = first.copy(step = 1)
        assertTrue(page.pending(second, true))
        page.presented(second)
        assertFalse(page.pending(second.copy(session = null), true))
        assertFalse(page.pending(second, false))
        assertTrue(page.pending(second, true))
    }

    private val ui = KioskUiState(users = listOf(User("a", "Alex")))
    private fun route(state: KioskUiState) = TrainingHome.forLifter(state, "a", false)

    @Test fun preserveActiveTrainingAndRejectStaleOwner() {
        assertEquals(TrainingHome.CHOOSE_EXERCISE, route(ui))
        assertEquals(TrainingHome.FREE_LIFT, route(ui.copy(exercises = listOf(Exercise("x","Row","Back")), activeExerciseId = "x")))
        assertEquals(TrainingHome.RESUME, route(ui.copy(sessionState = ui.sessionState.copy(activeSessionId = "session"))))
        assertEquals(TrainingHome.RESUME, route(ui.copy(sessionState = ui.sessionState.copy(partnerModeEnabled = true))))
        assertEquals(TrainingHome.CLOSED, route(ui.copy(authRequired = true)))
        assertEquals(TrainingHome.CLOSED, route(ui.copy(authChecking = true)))
        assertEquals(TrainingHome.CLOSED, TrainingHome.forLifter(ui, "b", false))
        assertEquals(TrainingHome.CLOSED, TrainingHome.forLifter(ui, "a", true))
    }

    @Test fun nextOccurrenceUsesCurrentLifterAndCompletionIndex() {
        val now = 1_798_000_000_000L
        val plan = TrainingProgram("a", "Plan", listOf(listOf("x","x")), createdAtMs = now, completed = 1)
        val today = localDay(now)
        val others = listOf(plan.copy(userId = "b"), plan.copy(completed = 2))
        assertNull(HomeProgram.next(others, "a", today))
        val result = requireNotNull(HomeProgram.next(others + plan, "a", today))
        assertEquals(plan, result.plan)
        assertEquals(today + 3, result.nextDay)
    }
}
