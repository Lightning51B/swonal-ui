package com.swonal.kiosk.ui

import com.swonal.kiosk.ui.dialogs.programInitialOf
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class ProgramIndexTest {
    @Test
    fun indexGroupsTitlesWithoutDependingOnCaseOrLeadingSpaces() {
        val names = listOf("12 Weeks to Jacked", "  built for the Mound", "Balance", "Élan", "!Go", " ")
        val groups = names.groupBy(::programInitialOf)
        assertEquals(listOf(names[0], names[4], names[5]), groups["#"])
        assertEquals(names.slice(1..2), groups["B"])
        assertEquals(listOf("Élan"), groups["É"])
    }
}
