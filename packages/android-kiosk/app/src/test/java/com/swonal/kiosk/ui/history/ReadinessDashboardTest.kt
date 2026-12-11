package com.swonal.kiosk.ui.history

import com.swonal.kiosk.history.MuscleReadiness
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class ReadinessDashboardTest {
    @Test
    fun `exposure thresholds match Companion`() {
        assertEquals(ReadinessLoad.NONE, ReadinessLoad.from(0.0))
        assertEquals(ReadinessLoad.LOWER, ReadinessLoad.from(0.99))
        assertEquals(ReadinessLoad.MODERATE, ReadinessLoad.from(1.0))
        assertEquals(ReadinessLoad.MODERATE, ReadinessLoad.from(2.99))
        assertEquals(ReadinessLoad.HIGHER, ReadinessLoad.from(3.0))
    }

    @Test
    fun `expired muscle stays inspectable but its sets disappear from recent load`() {
        val hour = 3_600_000L
        val now = 200 * hour
        val data = ReadinessDashboard(MuscleReadiness.estimate(listOf(
            MuscleReadiness.TrainingSet(now - 73 * hour, listOf("Lats"), false, 100.0),
            MuscleReadiness.TrainingSet(now - 5 * hour, listOf("Pecs", "Triceps"), false, 200.0),
            MuscleReadiness.TrainingSet(now - hour, listOf("Custom"), true, 30.0)
        ), now))

        assertEquals(listOf("Custom", "Pecs", "Triceps"), data.recent.map { it.group })
        assertEquals(2.5 + 1.0, data.weightedSets)
        assertEquals(330.0, data.estimate.volumeLb)
        assertEquals(now - 73 * hour, data.byGroup.getValue("Lats").lastTrainedMs)
        assertEquals(0.0, data.byGroup.getValue("Lats").recentWeightedSets)
        assertEquals(ReadinessLoad.LOWER, data.loads.getValue("Pecs"))
        assertEquals("Pecs", data.lighter?.group)
    }
}
