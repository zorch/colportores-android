package software.facts.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import software.facts.app.core.AdvancesResponse
import software.facts.app.core.Analytics
import software.facts.app.core.ApiClient
import software.facts.app.core.ApplicationDetail
import software.facts.app.core.CandidatesResponse
import software.facts.app.core.Donations
import software.facts.app.core.MemberDetail
import software.facts.app.core.Ok
import software.facts.app.core.PaymentMethod
import software.facts.app.core.ProgramOptions
import software.facts.app.core.ProgramResponse
import software.facts.app.core.StockResponse
import software.facts.app.core.VansResponse

/** Management payloads, shared with the "Management" tests in colportores-ios/FactsTests/APIDecodingTests.swift. */
class ManageDecodingTest {
    private inline fun <reified T> decode(json: String): T = ApiClient.json.decodeFromString(json)

    @Test
    fun memberDetailWithScholarship() {
        val detail: MemberDetail = decode(
            """
            {"member":{"id":3,"name":"Sam Student","email":"s@demo.test","phone":null,"role":"student","sharing":true,"address":null,
                       "total":200,"reports":1,"last_seen_at":"2026-09-19T14:00:00+00:00"},
             "scholarship":{"student_id":3,"name":"Sam Student","role":"student","worked_hours":null,"worked_pay":0,"donations_half":100,
                            "leadership":0,"leadership_bonus":0,"month_bonus":100,"gross_pay":100,"flight":0,"theme_park":0,"advances":30,
                            "deductions":30,"net_pay":70},
             "dailies":[]}
            """
        )
        assertEquals(70.0, detail.scholarship!!.netPay, 0.0)
        assertNull(detail.scholarship!!.workedHours)
        assertTrue(detail.member.isStudent)
    }

    @Test
    fun memberListRowsOmitDetailFields() {
        val list: CandidatesResponse =
            decode("""{"people":[{"id":5,"name":"Nora","email":"n@demo.test","phone":null,"role":"student","sharing":false}]}""")
        assertNull(list.people.first().total)
    }

    @Test
    fun stockVansAndAnalytics() {
        val stock: StockResponse =
            decode("""{"books":[{"id":1,"title":"GC","code":"GC","price":15,"warehouse":500,"assigned":200,"delivered":12,"available":188}]}""")
        assertEquals(188, stock.books.first().available)

        val vans: VansResponse = decode(
            """
            {"vans":[{"id":1,"name":"Van 1","description":"","location":"NY","plate":"FCT-001","sun_pass":"","vin":"","mileage":"48200",
                      "value":28000,"depreciation":null,"start_date":null,"finish_date":null,"status":"active"}]}
            """
        )
        assertEquals("", vans.vans.first().sunPass)

        val analytics: Analytics = decode(
            """
            {"year":2026,"programs":[{"label":"Demo Summer","value":4665}],"top_students":[{"label":"Sofia","value":2376}],
             "weekly":[{"label":"2026-09-07","value":900}],"books_delivered":[],"spending":[]}
            """
        )
        assertEquals(2376.0, analytics.topStudents.first().value, 0.0)
    }

    @Test
    fun writeResponsesOnlyNeedToBeAnObject() {
        // Manage writes answer {ok}, {data: …} or a resource; the app ignores the body.
        assertTrue(decode<Ok>("""{"data":{"id":9,"name":"Van 2"}}""").ok)
    }

    // Operations

    @Test
    fun programSettingsAndOptions() {
        val response: ProgramResponse = decode(
            """
            {"program":{"id":1,"name":"Demo Summer","cycle":"Summer","city":"New York","year":2026,"first_day":"2026-08-31","duration":60,
                        "status":"finished","stamp":false,"show_student_scholarships":true,"student_hourly_rate":null,"members":4}}
            """
        )
        assertTrue(response.program.isFinished)
        assertNull(response.program.studentHourlyRate)

        val options: ProgramOptions = decode("""{"cycles":[{"id":1,"name":"Summer"}],"cities":[]}""")
        assertEquals("Summer", options.cycles.first().name)
    }

    @Test
    fun advancesAndDonations() {
        val advances: AdvancesResponse = decode(
            """{"total":40,"pending":1,"advances":[{"id":1,"student":"Sam Student","student_id":3,"description":"Groceries","total":40,"date":"2026-09-17","status":"pending"}]}"""
        )
        assertTrue(advances.advances[0].isPending)

        val donations: Donations = decode(
            """{"total":80,"methods":{"cash":60,"zelle":20},"by_leader":[{"name":"Leo Leader","total":80,"reports":2}],"dailies":[],"has_more":false}"""
        )
        assertEquals(20.0, donations.methods[PaymentMethod.ZELLE.key]!!, 0.0)
    }

    @Test
    fun applicationDetailMixesTypes() {
        val detail: ApplicationDetail = decode(
            """
            {"application":{"id":1,"name":"Carla Mendez","email":"c@a.test","phone":null,"status":"pending","baptized":true,
                            "canvassed_before":false,"school":"Andrews University","medication":null,"address":""}}
            """
        )
        assertEquals("Yes", detail.text("baptized"))
        assertEquals("No", detail.text("canvassed_before"))
        assertEquals("Andrews University", detail.text("school"))
        assertNull(detail.text("medication"))
        assertNull("blank answers are hidden", detail.text("address"))
        assertNull(detail.text("not_in_the_payload"))
    }
}
