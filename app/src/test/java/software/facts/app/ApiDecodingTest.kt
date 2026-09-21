package software.facts.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import software.facts.app.core.AgendaEvent
import software.facts.app.core.AgendaResponse
import software.facts.app.core.ApiClient
import software.facts.app.core.Daily
import software.facts.app.core.Dashboard
import software.facts.app.core.Envelope
import software.facts.app.core.Home
import software.facts.app.core.LoginResponse
import software.facts.app.core.PaymentMethod
import software.facts.app.core.Role
import software.facts.app.core.Trail
import software.facts.app.core.User

/**
 * Payloads copied from the Laravel API (tests/Feature/MobileApiTest.php) and shared with
 * colportores-ios/FactsTests/APIDecodingTests.swift. If one side changes shape, a suite fails.
 */
class ApiDecodingTest {
    private inline fun <reified T> decode(json: String): T = ApiClient.json.decodeFromString(json)

    @Test
    fun loginResponse() {
        val login: LoginResponse = decode(
            """
            {"token":"1|abc","user":{"id":7,"name":"Ana","lastname":null,"full_name":"Ana","email":"a@b.c","phone":null,"address":null,
             "role":"student","conference_id":1,"location_sharing":false,"completed_profile":false,
             "current_program":{"id":56,"name":"Summer","cycle":"11","year":2025,"status":"active","first_day":"2025-12-14","duration":33}}}
            """
        )
        assertEquals(Role.STUDENT, login.user.role)
        assertEquals("Summer · 2025", login.user.currentProgram?.title(unnamed = "Program"))
    }

    @Test
    fun dailyKeepsSnakeCaseMethodKeys() {
        val daily: Envelope<Daily> = decode(
            """
            {"data":{"id":1,"date":"2026-09-18","status":"pending","total":120.5,
             "methods":{"cash":100.5,"check":0,"paypal":0,"postdated_checks":0,"online":0,"cash_app":20,"venmo":0,"zelle":0,"credit_cards":0},
             "leader":{"id":2,"name":"Leader One"},"student":null}}
            """
        )
        assertEquals(20.0, daily.data.amount(PaymentMethod.CASH_APP), 0.0)
        assertEquals(daily.data.total, PaymentMethod.entries.sumOf { daily.data.amount(it) }, 0.0)
        assertNull(daily.data.student)
    }

    @Test
    fun homeWithoutProgram() {
        val home: Home = decode("""{"today":"2026-09-19","program":null,"leaders":[],"books":[],"mine":null,"events":[]}""")
        assertNull(home.mine)
    }

    @Test
    fun dashboard() {
        val dashboard: Dashboard = decode(
            """
            {"program":{"id":56,"name":null,"cycle":"11","year":2025,"status":"finished","first_day":"2025-12-14","duration":33},
             "members":23,"total":41987.43,"today_total":0,"today_delta_pct":null,"reports_today":0,"pending_reports":113,"active_days":16,
             "avg_per_day":2624.21,"projected":86599.07,"daily_series":[{"date":"2026-01-07","value":10}],
             "method_mix":[{"method":"cash_app","value":5}],"top_leaders":[{"name":"No leader assigned","value":3}]}
            """
        )
        assertTrue(dashboard.program.isFinished)
        assertEquals(R.string.cash_app, PaymentMethod.labelRes(dashboard.methodMix.first().method))
        assertNull("an unknown method is shown as the server sent it", PaymentMethod.labelRes("crypto"))
    }

    @Test
    fun trailPointsAreTuples() {
        val trail: Trail = decode("""{"points":[[40.7,-74.0,"2026-09-19T14:00:00+00:00"]]}""")
        assertEquals(-74.0, trail.points.first().lng, 0.0)
    }

    @Test
    fun laravelValidationErrorSurfacesFirstFieldMessage() {
        val body = """{"message":"The given data was invalid.","errors":{"email":["These credentials do not match our records."]}}"""
        assertEquals("These credentials do not match our records.", ApiClient.message(body))
        assertNull("no message in the body: the app falls back to its own, localized one", ApiClient.message("<html>502</html>"))
    }

    // Student batch

    @Test
    fun userProfileAndOlderPayloadsWithoutIt() {
        val me: Envelope<User> = decode(
            """
            {"data":{"id":7,"name":"Ana","lastname":"Ruiz","full_name":"Ana Ruiz","email":"a@b.c","phone":null,"address":null,"role":"student",
                     "current_program":{"id":1,"name":"S","cycle":"1","year":2026,"status":"active","first_day":"2026-06-01","duration":60,"scholarships_visible":true},
                     "avatar_url":"/storage/users/7/abc_medium.jpg",
                     "profile":{"birthdate":"2004-05-06","gender":"f","us_resident":false,"insurance":"yes_us","university":null,"banking_information":null,
                                "delivery_place_type":"home","delivery_place":null,"delivery_address":null,"delivery_notes":null,"holder_name":null,
                                "holder_address":null,"holder_bank":"Chase","holder_account":null,"holder_routing":null,"holder_notes":null}}}
            """
        )
        assertEquals(false, me.data.profile?.usResident)
        assertEquals("Chase", me.data.profile?.holderBank)
        assertEquals(true, me.data.currentProgram?.scholarshipsVisible)

        // A server that has not deployed this batch yet omits the new keys: the app must still sign in.
        val old: Envelope<User> = decode(
            """{"data":{"id":7,"name":"Ana","lastname":null,"full_name":"Ana","email":"a@b.c","phone":null,"address":null,"role":"leader","current_program":null}}"""
        )
        assertNull(old.data.profile)
        assertNull(old.data.avatarUrl)
    }

    @Test
    fun agendaEventDates() {
        val agenda: AgendaResponse =
            decode("""{"events":[{"id":1,"title":"Team meeting","start":"2026-09-21T09:00","end":"2026-09-21T10:30","mine":false}]}""")
        val event = agenda.events.first()
        assertEquals(90, java.time.Duration.between(event.startsAt, event.endsAt).toMinutes())
        assertEquals("2026-09-21T09:00", AgendaEvent.apiString(event.startsAt!!))
    }

    @Test
    fun imageUrlsReachTheServerFromADevice() {
        val api = "http://10.0.2.2:8000"
        assertEquals("$api/storage/users/7/a.jpg", ApiClient.resolveImageUrl("/storage/users/7/a.jpg", api))
        assertEquals("$api/storage/users/7/a.jpg", ApiClient.resolveImageUrl("http://localhost:8000/storage/users/7/a.jpg", api))
        assertEquals("https://facts.software/storage/a.jpg", ApiClient.resolveImageUrl("https://facts.software/storage/a.jpg", api))
    }
}
