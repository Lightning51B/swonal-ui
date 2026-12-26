package com.swonal.kiosk.ui.views

import java.io.File
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class CableMotionTest {
    @Test fun bundledDiagramsMoveBothGripsAndKeepTheLabels() {
        val files = File("src/main/assets/media").listFiles().orEmpty().filter { it.extension == "svg" }
        assertTrue(files.isNotEmpty())
        for (file in files) {
            val motion = requireNotNull(CableMotion.parse(file.readText())) { file.name }
            assertEquals(2, motion.grips.size)
            assertTrue(motion.grips.all { it.dx != 0f || it.dy != 0f })
            assertEquals(0f, motion.fraction(0))
            assertEquals(1f, motion.fraction(motion.periodMs / 2))
            assertEquals(0f, motion.fraction(motion.periodMs))
            val art = motion.background.decodeToString()
            assertFalse(art.contains("<animate"))
            assertTrue(art.contains("<text"))
        }
        assertNull(CableMotion.parse("<svg/>"))
    }
}
