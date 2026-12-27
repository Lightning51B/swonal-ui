package com.swonal.kiosk.ui.views

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class RestProgressTest {
    @Test fun countdownKeepsElapsedTimeOnPauseAndExtension() {
        val clock = RestProgress()
        assertEquals(1f, clock.update(60))
        assertEquals(.5f, clock.update(30))
        assertEquals(.5f, clock.update(30))
        assertEquals(.6f, clock.update(45))
        assertEquals(0f, clock.update(0))
        assertEquals(1f, RestProgress().update(15))
    }
}
