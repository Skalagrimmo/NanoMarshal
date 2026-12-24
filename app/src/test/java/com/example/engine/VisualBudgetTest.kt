package com.example.engine

import org.junit.Assert.*
import org.junit.Test

class VisualBudgetTest {
    @Test
    fun burstTrimmingKeepsNewestVisualsAndDoesNotTouchSmallQueues() {
        val visuals = (0 until 600).toMutableList()
        trimOldestVisuals(visuals, MAX_VISUAL_PARTICLES)
        assertEquals(MAX_VISUAL_PARTICLES, visuals.size)
        assertEquals((600 - MAX_VISUAL_PARTICLES), visuals.first())
        assertEquals(599, visuals.last())
        val small = mutableListOf(1, 2, 3)
        trimOldestVisuals(small, MAX_TRANSIENT_LIGHTS)
        assertEquals(listOf(1, 2, 3), small)
    }
}
