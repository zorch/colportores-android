package software.facts.app.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class NiceCeilingTest {
    @Test
    fun roundsUpToReadableAxisMaximum() {
        assertEquals(4000.0, niceCeiling(3266.0), 0.0)
        assertEquals(2500.0, niceCeiling(2457.0), 0.0)
        assertEquals(150.0, niceCeiling(120.5), 0.0)
        assertEquals(10.0, niceCeiling(10.0), 0.0)
        assertEquals(1.0, niceCeiling(0.0), 0.0)
    }
}
