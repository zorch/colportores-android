package software.facts.app.location

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import software.facts.app.location.LocationTracker.Companion.acceptable

class AcceptableFixTest {
    @Test
    fun keepsAccurateFixesSpacedLikeTheServerStoresThem() {
        assertTrue(acceptable(hasAccuracy = true, accuracy = 12f, timeMillis = 20_000, lastQueuedMillis = 0))
    }

    @Test
    fun dropsFixesCloserThanTwentySeconds() {
        assertFalse(acceptable(hasAccuracy = true, accuracy = 12f, timeMillis = 19_999, lastQueuedMillis = 0))
    }

    @Test
    fun dropsInaccurateFixes() {
        assertFalse(acceptable(hasAccuracy = true, accuracy = 100.5f, timeMillis = 60_000, lastQueuedMillis = 0))
        assertFalse(acceptable(hasAccuracy = false, accuracy = 0f, timeMillis = 60_000, lastQueuedMillis = 0))
    }
}
