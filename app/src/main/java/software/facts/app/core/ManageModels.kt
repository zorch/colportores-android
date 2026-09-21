package software.facts.app.core

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull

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

// Operations: program settings, donations, advances, applications, conference users.

@Serializable
data class ProgramSettings(
    val id: Int,
    val name: String? = null,
    val cycle: String? = null,
    val city: String? = null,
    val year: Int,
    @SerialName("first_day") val firstDay: String? = null,
    val duration: Int,
    val status: String,
    val stamp: Boolean,
    @SerialName("show_student_scholarships") val showStudentScholarships: Boolean,
    @SerialName("student_hourly_rate") val studentHourlyRate: Double? = null,
    val members: Int,
) {
    val isFinished: Boolean get() = status == "finished"
}

@Serializable
data class ProgramResponse(val program: ProgramSettings)

@Serializable
data class ProgramOptions(val cycles: List<Option>, val cities: List<Option>) {
    @Serializable
    data class Option(val id: Int, val name: String)
}

@Serializable
data class Advance(
    val id: Int,
    val student: String,
    val description: String,
    val total: Double,
    val date: String,
    val status: String,
) {
    val isPending: Boolean get() = status == "pending"
}

@Serializable
data class AdvancesResponse(val total: Double, val pending: Int, val advances: List<Advance>)

@Serializable
data class Application(
    val id: Int,
    val name: String,
    val email: String,
    val phone: String? = null,
    val program: String? = null,
    val status: String,
    @SerialName("applied_at") val appliedAt: String? = null,
)

@Serializable
data class ApplicationsResponse(val applications: List<Application>, val total: Int)

/** The long public form. Answers arrive as strings, booleans, numbers or null depending on the question. */
@Serializable
data class ApplicationDetail(val application: Map<String, JsonElement>) {
    /** What a reviewer reads: booleans as Yes / No, blanks and nulls hidden. */
    fun text(key: String): String? {
        val value = application[key] as? JsonPrimitive ?: return null
        if (value is JsonNull) return null
        value.booleanOrNull?.takeIf { !value.isString }?.let { return if (it) "Yes" else "No" }
        return value.content.takeIf { it.isNotBlank() }
    }
}

@Serializable
data class UsersResponse(val users: List<Member>)

@Serializable
data class Donations(
    val total: Double,
    val methods: Map<String, Double>,
    @SerialName("by_leader") val byLeader: List<LeaderTotal>,
    val dailies: List<Daily>,
    @SerialName("has_more") val hasMore: Boolean = false,
) {
    @Serializable
    data class LeaderTotal(val name: String, val total: Double, val reports: Int)
}

// Logistics & finance

@Serializable
data class Flight(
    val id: Int,
    val status: String,
    @SerialName("student_id") val studentId: Int? = null,
    val student: String? = null,
    val airline: String,
    val airport: String,
    @SerialName("flight_number") val flightNumber: String? = null,
    @SerialName("flight_type") val flightType: String? = null,
    val amount: Double = 0.0,
    // `YYYY-MM-DDTHH:mm`, program local time, or null
    @SerialName("departure_home") val departureHome: String? = null,
    @SerialName("arrival_conference") val arrivalConference: String? = null,
    @SerialName("departure_conference") val departureConference: String? = null,
    @SerialName("arrival_home") val arrivalHome: String? = null,
) {
    val isDone: Boolean get() = status == "done"
}

@Serializable
data class FlightsResponse(val flights: List<Flight>)

@Serializable
data class Rental(
    val id: Int,
    @SerialName("van_id") val vanId: Int? = null,
    val van: String? = null,
    val customer: String,
    val location: String,
    val department: String? = null,
    val fuel: String? = null,
    val notes: String? = null,
    @SerialName("from_date") val fromDate: String,
    @SerialName("to_date") val toDate: String,
    val amount: Double = 0.0,
)

@Serializable
data class RentalsResponse(val rentals: List<Rental>)

@Serializable
data class OnlineOrder(
    val id: Int,
    val customer: String,
    val address: String,
    val books: String,
    val amount: Double = 0.0,
    val date: String,
    @SerialName("tracking_number") val trackingNumber: String? = null,
)

@Serializable
data class OrdersResponse(val orders: List<OnlineOrder>)

@Serializable
data class BankLedger(
    val total: Double,
    val methods: Map<String, Double>,
    val accounts: List<ProgramOptions.Option>,
    val entries: List<Entry>,
) {
    @Serializable
    data class Entry(val id: Int, val account: String? = null, val method: String? = null, val amount: Double, val date: String)
}

/** Read-only in the app. `remaining` can be negative. */
@Serializable
data class BudgetSummary(
    val budgeted: Double,
    val spent: Double,
    val remaining: Double,
    val items: List<Item>,
    val transactions: List<Transaction>,
) {
    @Serializable
    data class Item(val name: String, val budgeted: Double, val spent: Double, val remaining: Double)

    @Serializable
    data class Transaction(val id: Int, val place: String? = null, val amount: Double, val date: String, val categories: List<String> = emptyList())
}

/** Read-only in the app: charges and payments posted to students' accounts on the web. */
@Serializable
data class StudentAccounts(val charges: Double, val payments: Double, val entries: List<Entry>) {
    @Serializable
    data class Entry(
        val id: Int,
        val student: String,
        val account: String? = null,
        val category: String? = null,
        val amount: Double,
        val date: String,
    ) {
        val isCharge: Boolean get() = category == "charge"
    }
}

@Serializable
data class ProgramAdvances(val total: Double, val advances: List<Advance>) {
    @Serializable
    data class Advance(val id: Int, val description: String, val total: Double, val date: String)
}
