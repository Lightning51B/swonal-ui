package com.swonal.kiosk.ui.dialogs

import com.swonal.kiosk.db.LibraryWorkout
import com.swonal.kiosk.ui.views.WorkoutCard
import com.swonal.kiosk.db.TrainingProgram
import com.swonal.kiosk.db.localDay
import com.swonal.kiosk.model.Exercise
import com.swonal.kiosk.model.User
import com.swonal.kiosk.model.RoutineStep
import com.swonal.kiosk.net.SyncMode
import com.swonal.kiosk.net.KioskUiState
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class TrainingHomeTest {
    private val bench = Exercise("bench", "Bench Press", "Chest", "BAR")
    private val step = RoutineStep(0, "STRAIGHT_SET", 0, bench.id, 1, 2, 10, 40.0, "standard", 0, 60)

    @Test fun setupAndPreviewFollowTheActiveAttachmentAndRejectStaleSelections() {
        val handles = ui.copy(exercises = listOf(bench), preferredAccessories = mapOf("a" to "HANDLES"))
        val setup = PreviewAttachment(handles, bench)
        val workout = PreviewAttachment(handles, bench, step)
        assertEquals("HANDLES", setup.label)
        assertEquals("HANDLES", workout.label)
        assertTrue(setup.matches(handles))
        val remembered = handles.copy(rememberedAccessories = mapOf("a|bench" to "BAR"))
        assertFalse(setup.matches(remembered))
        assertFalse(workout.matches(remembered))
        assertEquals("BAR", PreviewAttachment(remembered, bench).label)
        val explicit = PreviewAttachment(handles, bench, step.copy(accessory = "ROPE"))
        assertEquals("ROPE", explicit.label)
        assertTrue(explicit.matches(remembered))
        assertFalse(explicit.matches(handles.copy(users = listOf(User("b", "Sam")))))
        assertFalse(setup.matches(handles.copy(exercises = emptyList())))
    }

    @Test fun householdRoutineUsesTheExecutionLifterThroughInspectionAndStart() {
        val household = ui.copy(
            users = listOf(User("a", "Alex"), User("b", "Sam")),
            exercises = listOf(bench),
            preferredAccessories = mapOf("a" to "BAR", "b" to "HANDLES")
        )
        assertEquals("BAR", PreviewAttachment(household, bench).label)
        val preview = PreviewAttachment(household, bench, step, "b")
        assertEquals("HANDLES", preview.label)
        assertTrue(preview.matches(household))
        assertTrue(preview.matchesStart(household, "b", "HANDLES"))
        assertFalse(preview.matchesStart(household, "a", "BAR"))
        assertFalse(preview.matchesStart(household, "b", "BAR")) // changed on disk before refresh
        assertFalse(preview.matches(household.copy(users = listOf(User("a", "Alex")))))
        assertFalse(preview.matches(household.copy(sessionState = household.sessionState.copy(activeUserId = "b"))))
        val changed = household.copy(rememberedAccessories = mapOf("b|bench" to "BAR"))
        assertFalse(preview.matches(changed))
        assertFalse(preview.matchesStart(changed, "b", "HANDLES"))
        assertEquals("BAR", PreviewAttachment(changed, bench, step, "b").label)
        val explicit = PreviewAttachment(changed, bench, step.copy(accessory = "ROPE"), "b")
        assertEquals("ROPE", explicit.label)
        assertTrue(explicit.matchesStart(changed, "b", "HANDLES"))
        assertTrue(PreviewAttachment(household, bench, step, "").matchesStart(household, "a", "BAR"))
    }

    @Test fun serverCarryCannotBeSubmittedEvenIfTheControlLinkChangesWhileEditing() {
        val local = ui.copy(routineSteps = listOf(step, step.copy(setNumber = 2)))
        val sync = local.copy(syncMode = SyncMode.SERVER_SYNC, syncConnected = true)
        val server = sync.copy(wsConnected = true, daemonConnected = true)
        assertTrue(local.canEditRoutineWeight(true))
        assertTrue(sync.canEditRoutineWeight(true))
        assertFalse(server.canEditRoutineWeight(true))
        assertFalse(server.copy(currentStepIdx = 1).canEditRoutineWeight(true))
        assertTrue(server.canEditRoutineWeight(false))
        assertTrue(server.copy(routineSteps = emptyList()).canEditRoutineWeight(true))
        assertTrue(server.copy(routineSteps = listOf(step.copy(programLoadPct = 75.0))).canEditRoutineWeight(true))
    }

    @Test fun catalogBackFollowsTheEntryPage() {
        assertEquals(CatalogParent.HOME, CatalogParent.forEntry(HomeLibrary.PROGRAMS.name, null))
        assertEquals(CatalogParent.MY_PROGRAMS, CatalogParent.forEntry(HomeLibrary.PROGRAMS.name, "plan"))
        assertEquals(CatalogParent.MY_PROGRAMS, CatalogParent.forEntry(null, null))
    }

    @Test fun catalogNamesAndTimeChoicesPreserveTheOriginalWorkout() {
        val original = LibraryWorkout("id","SL: Twelve Weeks to Jacked (Joe) - Part 1/Weeks1-4 - WO10(W3D2)",
            2760,"ADVANCED","UPPER BODY","12 Weeks to Jacked")
        val card = WorkoutCard(original)
        assertEquals("Workout 14",WorkoutCard(original.copy(title="WO14 (W4D2")).name)
        assertSame(original,card.workout)
        assertEquals("Workout 10",card.name)
        assertEquals("WO10 (W3D2)",card.sub)
        assertEquals("Twelve Weeks to Jacked (Joe)",card.source)
        assertEquals("Upper body",card.area)
        assertEquals("Advanced",card.level)
        assertTrue(card.search.contains("12 weeks"))
        listOf(29 to 1,30 to 2,44 to 2,45 to 3).forEach { (minutes,choice) ->
            val item = WorkoutCard(original.copy(seconds=minutes*60))
            assertEquals(listOf(choice),(1..3).filter(item::matchesTime))
        }
        val plain = WorkoutCard(original.copy(title="Custom",programs="Add On, Burn Out",seconds=null))
        assertEquals("Add On, Burn Out",plain.source)
        assertFalse((1..3).any(plain::matchesTime))
    }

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
