package software.facts.app.feature.account

import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import software.facts.app.core.UserProfile
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.Locale

class AccountLogicTest {
    @Test
    fun clearedChoicesTravelAsNullAndClearedTextsAsEmpty() {
        val body = profilePayload("Ana ", "Ruiz", "", "", birthdate = null, profile = UserProfile(holderBank = " Chase "))
        assertEquals(JsonPrimitive("Ana"), body["name"])
        assertEquals(JsonNull, body["birthdate"])
        assertEquals(JsonNull, body["gender"])
        assertEquals(JsonPrimitive(""), body["delivery_notes"])
        assertEquals(JsonPrimitive("Chase"), body["holder_bank"])
        assertFalse("unanswered immigration status is not sent", "us_resident" in body)
    }

    @Test
    fun answeredFieldsAreSent() {
        val body = profilePayload("Ana", "Ruiz", "", "", LocalDate.of(2004, 5, 6), UserProfile(usResident = false, gender = "f"))
        assertEquals(JsonPrimitive("2004-05-06"), body["birthdate"])
        assertEquals(JsonPrimitive(false), body["us_resident"])
    }

    @Test
    fun timeRangeShowsTheEndDateOnlyAcrossDays() {
        Locale.setDefault(Locale.US) // times and dates follow the phone's language
        val start = LocalDateTime.of(2026, 9, 21, 9, 0)
        assertEquals("9:00 AM – 10:30 AM", timeRange(start, start.plusMinutes(90)))
        assertEquals("9:00 AM – Sep 22, 8:00 AM", timeRange(start, start.plusHours(23)))
    }
}
