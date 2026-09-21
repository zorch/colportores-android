package software.facts.app.core

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

// Management side of the API contract (directors and leaders). See MOBILE_API.md › Gestión.
// Lists come under a named key (`members`, `books`, `vans`…), not under `data`.

/** List rows omit address / total / reports / last_seen_at depending on the endpoint. */
@Serializable
data class Member(
    val id: Int,
    val name: String,
    val email: String,
    val phone: String? = null,
    val role: String? = null,
    val sharing: Boolean = false,
    val total: Double? = null,
    val reports: Int? = null,
    val address: String? = null,
    @SerialName("last_seen_at") val lastSeenAt: String? = null,
) {
    val isStudent: Boolean get() = role == "student"
    val roleLabel: String get() = role?.replaceFirstChar { it.uppercase() } ?: "—"
}

@Serializable
data class MembersResponse(val members: List<Member>)

@Serializable
data class CandidatesResponse(val people: List<Member>)

@Serializable
data class MemberDetail(val member: Member, val scholarship: ScholarshipRow? = null, val dailies: List<Daily>)

@Serializable
data class Invitation(val id: Int, val name: String, val email: String, val role: String)

@Serializable
data class InvitationsResponse(val invitations: List<Invitation>)

/**
 * One person's pay, same columns as the web Scholarships table. Computed by the server's
 * ScholarshipCalculator: the app only displays these numbers, it never recalculates them.
 */
@Serializable
data class ScholarshipRow(
    @SerialName("student_id") val studentId: Int,
    val name: String,
    val role: String,
    /** null where the web prints "ND". */
    @SerialName("worked_hours") val workedHours: Double? = null,
    @SerialName("worked_pay") val workedPay: Double,
    @SerialName("donations_half") val donationsHalf: Double,
    val leadership: Double,
    @SerialName("leadership_bonus") val leadershipBonus: Double,
    @SerialName("month_bonus") val monthBonus: Double,
    @SerialName("gross_pay") val grossPay: Double,
    val flight: Double,
    @SerialName("theme_park") val themePark: Double,
    val advances: Double,
    val deductions: Double,
    /** Can be negative. */
    @SerialName("net_pay") val netPay: Double,
)

@Serializable
data class ScholarshipReport(
    @SerialName("hourly_rate") val hourlyRate: Double,
    val totals: Totals,
    val rows: List<ScholarshipRow>,
) {
    @Serializable
    data class Totals(
        @SerialName("gross_pay") val grossPay: Double,
        val deductions: Double,
        @SerialName("net_pay") val netPay: Double,
    )
}

/** A book with its stock at both levels: conference warehouse and current program. available = assigned - delivered. */
@Serializable
data class StockBook(
    val id: Int,
    val title: String,
    val code: String,
    val price: Double,
    val warehouse: Int,
    val assigned: Int,
    val delivered: Int,
    val available: Int,
)

@Serializable
data class StockResponse(val books: List<StockBook>)

/** Optional texts arrive as "" (not null), and are sent back the same way. */
@Serializable
data class Van(
    val id: Int,
    val name: String,
    val description: String = "",
    val location: String = "",
    val plate: String = "",
    @SerialName("sun_pass") val sunPass: String = "",
    val vin: String = "",
    val mileage: String = "",
    val value: Double = 0.0,
)

@Serializable
data class VansResponse(val vans: List<Van>)

@Serializable
data class Analytics(
    val year: Int,
    val programs: List<Slice>,
    @SerialName("top_students") val topStudents: List<Slice>,
    /** `label` is the first day of the week (YYYY-MM-DD). */
    val weekly: List<Slice>,
    @SerialName("books_delivered") val booksDelivered: List<Slice>,
    val spending: List<Slice>,
) {
    @Serializable
    data class Slice(val label: String, val value: Double)
}
