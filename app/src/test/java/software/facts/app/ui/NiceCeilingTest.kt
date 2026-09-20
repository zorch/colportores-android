package software.facts.app.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class NiceCeilingTest {
    @Test
    fun roundsUpToReadableAxisMaximum() {
        assertEquals(5000.0, niceCeiling(3266.0), 0.0)
        assertEquals(200.0, niceCeiling(120.5), 0.0)
        assertEquals(10.0, niceCeiling(10.0), 0.0)
        assertEquals(1.0, niceCeiling(0.0), 0.0)
    }
}
