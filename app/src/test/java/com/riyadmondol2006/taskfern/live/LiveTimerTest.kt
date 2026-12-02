package com.riyadmondol2006.taskfern.live

import org.junit.Assert.assertEquals
import org.junit.Test

class LiveTimerTest {
    @Test fun progressIsClampedAndUsesTheCurrentEnd() {
        assertEquals(0, progressAt(100, 200, 50))
        assertEquals(50, progressAt(100, 200, 150))
        assertEquals(25, progressAt(100, 300, 150))
        assertEquals(100, progressAt(100, 200, 250))
        assertEquals(100, progressAt(100, 100, 100))
    }

    @Test fun remainingStopsAtEnd() {
        assertEquals(60L, remainingAt(100, 40))
        assertEquals(0L, remainingAt(100, 100))
        assertEquals(0L, remainingAt(100, 120))
    }
}
