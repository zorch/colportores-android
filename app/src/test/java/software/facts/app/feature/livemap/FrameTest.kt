package software.facts.app.feature.livemap

import com.google.android.gms.maps.model.LatLng
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FrameTest {
    @Test
    fun nobodyOnTheMapLeavesTheCameraAlone() = assertNull(LiveMapViewModel.frame(emptyList()))

    @Test
    fun onePersonStillGetsTheMinimumSpan() {
        val bounds = LiveMapViewModel.frame(listOf(LatLng(40.7, -74.0)))!!
        assertEquals(0.015, bounds.northeast.latitude - bounds.southwest.latitude, 1e-9)
        assertEquals(40.7, bounds.center.latitude, 1e-9)
    }

    @Test
    fun aSpreadOutTeamGetsBreathingRoom() {
        val bounds = LiveMapViewModel.frame(listOf(LatLng(40.0, -74.0), LatLng(41.0, -73.0)))!!
        assertEquals(1.4, bounds.northeast.longitude - bounds.southwest.longitude, 1e-9)
    }
}
