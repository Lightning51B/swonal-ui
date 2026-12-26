package com.swonal.kiosk.ui

import com.swonal.kiosk.model.SetLog
import com.swonal.kiosk.model.SharedSessionState
import com.swonal.kiosk.model.User
import com.swonal.kiosk.model.WorkoutSession
import com.swonal.kiosk.net.KioskUiState
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class WorkoutSessionLabelTest {
    private val state = KioskUiState(
        users = listOf(User("a", "Alex"), User("b", "Taylor")),
        sessionState = SharedSessionState(activeUserId = "a", activeSessionId = "live"),
        recentSessions = listOf(
            WorkoutSession("old", "a", setLogs = listOf(SetLog())),
            WorkoutSession("live", "a", setLogs = listOf(SetLog(), SetLog(userId = "b"), SetLog(userId = "a")))
        )
    )

    @Test
    fun `count belongs to the lifter and current session including legacy rows`() {
        assertEquals("2 logged sets", state.loggedSetLabel())
        val rotated = state.copy(sessionState = state.sessionState.copy(activeUserId = "b"))
        assertEquals("1 logged set", rotated.loggedSetLabel())
        assertEquals("b", rotated.currentSetLogs()?.single()?.userId)
    }

    @Test
    fun `do not claim zero sets while the current session is still loading`() {
        assertEquals("Current session", state.copy(recentSessions = emptyList()).loggedSetLabel())
        assertEquals("0 logged sets", state.copy(sessionState = state.sessionState.copy(activeSessionId = null)).loggedSetLabel())
    }
}
