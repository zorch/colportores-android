package software.facts.app.core

import androidx.annotation.StringRes
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.buildClassSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import software.facts.app.R
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

// The API contract (../colportores/docs/MOBILE_API.md). Unknown keys are ignored, so only
// what the app reads is declared here.

/** Laravel API resources wrap single objects and lists in `data`. */
@Serializable
data class Envelope<T>(val data: T)

@Serializable
enum class Role {
    @SerialName("director") DIRECTOR,
    @SerialName("leader") LEADER,
    @SerialName("student") STUDENT;

    val managesProgram: Boolean get() = this != STUDENT

    val labelRes: Int
        @StringRes get() = when (this) {
            DIRECTOR -> R.string.director
            LEADER -> R.string.leader
            STUDENT -> R.string.student
        }

    companion object {
        /** For the role strings that arrive inside other payloads (members, invitations). Null when unknown. */
        @StringRes
        fun labelRes(raw: String?): Int? = entries.firstOrNull { it.name.equals(raw, ignoreCase = true) }?.labelRes
    }
}

@Serializable
data class Program(
    val id: Int,
    val name: String? = null,
    val year: Int,
    val status: String,
    val duration: Int,
    /** The director published scholarships, so students may open "My scholarship". Absent on older servers. */
    @SerialName("scholarships_visible") val scholarshipsVisible: Boolean? = null,
) {
    /** [unnamed] is the word shown when a program has no name ("Program" in the user's language). */
    fun title(unnamed: String): String = "${name ?: unnamed} · $year"
    val isFinished: Boolean get() = status == "finished"
}

@Serializable
data class User(
    val id: Int,
    val name: String? = null,
    val lastname: String? = null,
    @SerialName("full_name") val fullName: String,
    val email: String,
    val phone: String? = null,
    val address: String? = null,
    val role: Role,
    @SerialName("current_program") val currentProgram: Program? = null,
    // Absent on a server that has not deployed the student batch yet: the app must still sign in.
    @SerialName("avatar_url") val avatarUrl: String? = null,
    val profile: UserProfile? = null,
)

/** The long tail of the web profile form. Every field is optional on the server. */
@Serializable
data class UserProfile(
    val birthdate: String? = null,
    val gender: String? = null,
    @SerialName("us_resident") val usResident: Boolean? = null,
    val insurance: String? = null,
    val university: String? = null,
    @SerialName("banking_information") val bankingInformation: String? = null,
    @SerialName("delivery_place_type") val deliveryPlaceType: String? = null,
    @SerialName("delivery_place") val deliveryPlace: String? = null,
    @SerialName("delivery_address") val deliveryAddress: String? = null,
    @SerialName("delivery_notes") val deliveryNotes: String? = null,
    @SerialName("holder_name") val holderName: String? = null,
    @SerialName("holder_address") val holderAddress: String? = null,
    @SerialName("holder_bank") val holderBank: String? = null,
    @SerialName("holder_account") val holderAccount: String? = null,
    @SerialName("holder_routing") val holderRouting: String? = null,
    @SerialName("holder_notes") val holderNotes: String? = null,
)

@Serializable
data class ProfileOptions(
    val universities: List<String>,
    val insurance: List<Choice>,
    @SerialName("delivery_place_types") val deliveryPlaceTypes: List<Choice>,
) {
    @Serializable
    data class Choice(val value: String, val label: String)
}

@Serializable
data class MyScholarship(val scholarship: ScholarshipRow? = null)

/** `start` / `end` are `YYYY-MM-DDTHH:mm` in the program's local time, without a zone. */
@Serializable
data class AgendaEvent(val id: Int, val title: String, val start: String, val end: String, val mine: Boolean) {
    val startsAt: LocalDateTime? get() = parse(start)
    val endsAt: LocalDateTime? get() = parse(end)

    companion object {
        private val format = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm")
        fun apiString(time: LocalDateTime): String = time.format(format)
        private fun parse(text: String): LocalDateTime? = runCatching { LocalDateTime.parse(text, format) }.getOrNull()
    }
}

@Serializable
data class AgendaResponse(val events: List<AgendaEvent>)

@Serializable
data class Message(val message: String = "")

@Serializable
data class LoginResponse(val token: String, val user: User)

/** Columns of a daily report, in the order the paper form lists them. */
enum class PaymentMethod(val key: String, @StringRes val labelRes: Int) {
    CASH("cash", R.string.cash),
    CHECK("check", R.string.check),
    PAYPAL("paypal", R.string.paypal),
    POSTDATED_CHECKS("postdated_checks", R.string.postdated_checks),
    ONLINE("online", R.string.online),
    CASH_APP("cash_app", R.string.cash_app),
    VENMO("venmo", R.string.venmo),
    ZELLE("zelle", R.string.zelle),
    CREDIT_CARDS("credit_cards", R.string.credit_cards);

    companion object {
        /** Null for a method this version of the app does not know: show the server's key as is. */
        @StringRes
        fun labelRes(key: String?): Int? = entries.firstOrNull { it.key == key }?.labelRes
    }
}

@Serializable
data class Person(val id: Int, val name: String)

@Serializable
enum class DailyStatus {
    @SerialName("pending") PENDING,
    @SerialName("accepted") ACCEPTED,
    @SerialName("denied") DENIED;

    val labelRes: Int
        @StringRes get() = when (this) {
            PENDING -> R.string.pending
            ACCEPTED -> R.string.accepted
            DENIED -> R.string.denied
        }
}

@Serializable
data class Daily(
    val id: Int,
    val date: String,
    val status: DailyStatus,
    val total: Double,
    val methods: Map<String, Double>,
    val leader: Person? = null,
    val student: Person? = null,
) {
    fun amount(method: PaymentMethod): Double = methods[method.key] ?: 0.0
}

@Serializable
data class Book(val id: Int, val title: String, val code: String, val price: Double, val available: Int)

@Serializable
data class CalendarEvent(val id: Int, val title: String, val start: String, val end: String)

@Serializable
data class Home(
    val today: String,
    val program: Program? = null,
    val leaders: List<Person>,
    val books: List<Book>,
    val mine: Mine? = null,
    val events: List<CalendarEvent>,
) {
    @Serializable
    data class Mine(
        val total: Double,
        @SerialName("accepted_total") val acceptedTotal: Double,
        val reports: Int,
        val pending: Int,
        @SerialName("today_report") val todayReport: Daily? = null,
    )
}

@Serializable
data class Dashboard(
    val program: Program,
    val members: Int,
    val total: Double,
    @SerialName("today_total") val todayTotal: Double,
    @SerialName("today_delta_pct") val todayDeltaPct: Int? = null,
    @SerialName("reports_today") val reportsToday: Int,
    @SerialName("pending_reports") val pendingReports: Int,
    @SerialName("active_days") val activeDays: Int,
    @SerialName("avg_per_day") val avgPerDay: Double,
    val projected: Double,
    @SerialName("daily_series") val dailySeries: List<Point>,
    @SerialName("method_mix") val methodMix: List<Mix>,
    @SerialName("top_leaders") val topLeaders: List<Leader>,
) {
    @Serializable
    data class Point(val date: String, val value: Double)

    @Serializable
    data class Mix(val method: String, val value: Double)

    @Serializable
    data class Leader(val name: String, val value: Double)
}

@Serializable
data class DailyReport(
    val date: String,
    val total: Double,
    @SerialName("students_reporting") val studentsReporting: Int,
    val groups: List<Group>,
) {
    @Serializable
    data class Row(
        @SerialName("daily_id") val dailyId: Int,
        val student: String,
        val status: DailyStatus,
        val total: Double,
        val minimum: Double,
    )

    @Serializable
    data class Group(val leader: String, val total: Double, val rows: List<Row>)
}

@Serializable
data class LocationState(
    val sharing: Boolean,
    @SerialName("last_ping_at") val lastPingAt: String? = null,
)

@Serializable
data class Ok(val ok: Boolean = true)

@Serializable
data class LiveMap(val people: List<Member>, val total: Int) {
    @Serializable
    data class Member(
        val id: Int,
        val name: String,
        val role: String? = null,
        val phone: String? = null,
        val sharing: Boolean,
        val lat: Double? = null,
        val lng: Double? = null,
        val at: String? = null,
        val live: Boolean,
    )
}

@Serializable
data class Trail(val points: List<Point>) {
    /** The server sends each trail point as `[lat, lng, iso8601]`. */
    @Serializable(with = PointSerializer::class)
    data class Point(val lat: Double, val lng: Double)

    object PointSerializer : KSerializer<Point> {
        override val descriptor: SerialDescriptor = buildClassSerialDescriptor("Trail.Point")

        override fun deserialize(decoder: Decoder): Point {
            val tuple = (decoder as JsonDecoder).decodeJsonElement().jsonArray
            return Point(tuple[0].jsonPrimitive.double, tuple[1].jsonPrimitive.double)
        }

        override fun serialize(encoder: Encoder, value: Point) = throw UnsupportedOperationException()
    }
}
