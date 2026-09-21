package software.facts.app.push

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import software.facts.app.core.Role

/** The `screen` values of MOBILE_PUSH_SETUP.md › "Qué se notifica". */
class DeepLinkTest {
    @Test
    fun directorsLandOnTheReviewQueueAndAdvances() {
        assertEquals("daily-report/pending", DeepLink.route("pending", Role.DIRECTOR))
        assertEquals("manage/advances", DeepLink.route("advances", Role.DIRECTOR))
        assertEquals("daily-report", DeepLink.tab("daily-report/pending"))
    }

    @Test
    fun studentsLandOnTheirReportsScholarshipAndCalendar() {
        assertEquals("my-reports", DeepLink.route("my-reports", Role.STUDENT))
        assertEquals("account/scholarship", DeepLink.route("scholarship", Role.STUDENT))
        assertEquals("account/calendar", DeepLink.route("calendar", Role.LEADER))
        assertEquals("account", DeepLink.tab("account/calendar"))
    }

    @Test
    fun aPushForAnotherRoleOrAnUnknownScreenOpensNothing() {
        assertNull(DeepLink.route("pending", Role.STUDENT))
        assertNull(DeepLink.route("my-reports", Role.DIRECTOR))
        assertNull(DeepLink.route("something-new", Role.DIRECTOR))
        assertNull(DeepLink.route(null, Role.STUDENT))
    }
}
