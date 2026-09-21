package software.facts.app.feature.manage

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Flight
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import software.facts.app.core.AgendaEvent
import software.facts.app.core.Flight
import software.facts.app.core.Format
import software.facts.app.core.Member
import software.facts.app.core.OnlineOrder
import software.facts.app.core.Rental
import software.facts.app.core.Van
import software.facts.app.feature.today.parseAmount
import software.facts.app.ui.ChoiceRow
import software.facts.app.ui.CrudScreen
import software.facts.app.ui.DateRow
import software.facts.app.ui.EmptyCopy
import software.facts.app.ui.FormField
import software.facts.app.ui.LocalContainer
import software.facts.app.ui.RowDivider
import software.facts.app.ui.Section
import software.facts.app.ui.SectionRow
import software.facts.app.ui.StatusColors
import software.facts.app.ui.SubmitForm
import software.facts.app.ui.SwitchRow
import software.facts.app.ui.TimeRow
import java.math.BigDecimal
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

// Flights, van rentals and online orders are the same screen: list → tap to edit → delete → "+".
// A PATCH always sends the whole form, like the web.

private val momentFormat = DateTimeFormatter.ofPattern("MMM d, h:mm a", Locale.US)

private fun moment(text: String?): LocalDateTime? =
    text?.let { runCatching { LocalDateTime.parse(it, DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm")) }.getOrNull() }

private fun plain(amount: Double): String = if (amount == 0.0) "" else BigDecimal.valueOf(amount).stripTrailingZeros().toPlainString()

@Composable
private fun RowScope.TitledRow(title: String, lines: List<String>, amount: Double? = null) {
    Column(Modifier.weight(1f).padding(vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(title, fontWeight = FontWeight.SemiBold)
        lines.filter { it.isNotBlank() }.forEach {
            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
    if (amount != null) Text(Format.money(amount))
}

// Flights

@Composable
fun FlightsScreen(onBack: () -> Unit) {
    CrudScreen(
        title = "Flights",
        loadKey = "flights",
        load = { flights().flights },
        items = { it },
        itemId = Flight::id,
        describe = { "the flight of ${it.student ?: "an unassigned traveler"}" },
        empty = EmptyCopy(Icons.Default.Flight, "No flights", "Track who flies in and out, and when to pick them up."),
        onBack = onBack,
        addLabel = "New flight",
        delete = { deleteFlight(it.id) },
        groups = { flights -> listOf("Upcoming" to flights.filter { !it.isDone }, "Done" to flights.filter { it.isDone }) },
        rowActions = { flight, run ->
            if (!flight.isDone) {
                IconButton(onClick = { run { finishFlight(flight.id) } }) {
                    Icon(Icons.Default.Check, contentDescription = "Mark the flight of ${flight.student ?: "this traveler"} as done", tint = StatusColors.accepted)
                }
            }
        },
        form = { _, flight, onClose -> FlightForm(flight, onClose) },
    ) { flight ->
        TitledRow(
            flight.student ?: "No student assigned",
            listOf(
                listOfNotNull(flight.airline, flight.flightNumber, flight.airport).filter { it.isNotEmpty() }.joinToString(" · "),
                moment(flight.arrivalConference)?.let { "Arrives ${it.format(momentFormat)}" }.orEmpty(),
                moment(flight.departureConference)?.let { "Leaves ${it.format(momentFormat)}" }.orEmpty(),
            ),
        )
    }
}

/** API key → label, in travel order. */
private val legs = listOf(
    "departure_home" to "Leaves home",
    "arrival_conference" to "Arrives at the program",
    "departure_conference" to "Leaves the program",
    "arrival_home" to "Arrives home",
)

@Composable
private fun FlightForm(flight: Flight?, onClose: (saved: Boolean) -> Unit) {
    val api = LocalContainer.current.api
    val members by produceState(emptyList<Member>()) { value = runCatching { api.call { members() }.members }.getOrDefault(emptyList()) }
    var studentId by remember { mutableStateOf(flight?.studentId) }
    var airline by remember { mutableStateOf(flight?.airline.orEmpty()) }
    var airport by remember { mutableStateOf(flight?.airport.orEmpty()) }
    var number by remember { mutableStateOf(flight?.flightNumber.orEmpty()) }
    var type by remember { mutableStateOf(if (flight == null) "roundtrip" else flight.flightType) }
    var amount by remember { mutableStateOf(plain(flight?.amount ?: 0.0)) }
    val times = remember {
        mutableStateMapOf<String, LocalDateTime>().apply {
            mapOf(
                "departure_home" to flight?.departureHome, "arrival_conference" to flight?.arrivalConference,
                "departure_conference" to flight?.departureConference, "arrival_home" to flight?.arrivalHome,
            ).forEach { (key, text) -> moment(text)?.let { put(key, it) } }
        }
    }

    SubmitForm(
        title = if (flight == null) "New flight" else "Edit flight",
        canSave = airline.isNotBlank() && airport.isNotBlank() && parseAmount(amount) != null,
        onClose = onClose,
        save = {
            val body = JsonObject(buildMap<String, JsonElement> {
                put("student_id", studentId?.let(::JsonPrimitive) ?: JsonNull)
                put("airline", JsonPrimitive(airline.trim()))
                put("airport", JsonPrimitive(airport.trim()))
                put("flight_number", JsonPrimitive(number.trim()))
                put("flight_type", type?.let(::JsonPrimitive) ?: JsonNull)
                put("amount", JsonPrimitive(parseAmount(amount) ?: 0.0))
                legs.forEach { (key, _) -> put(key, times[key]?.let { JsonPrimitive(AgendaEvent.apiString(it)) } ?: JsonNull) }
            })
            if (flight == null) createFlight(body) else updateFlight(flight.id, body)
        },
    ) {
        Section {
            ChoiceRow("Traveler", studentId, members.map { it.id to it.name }, none = true) { studentId = it }
        }
        FormField("Airline", airline, { airline = it }, capitalization = KeyboardCapitalization.Words)
        FormField("Airport", airport, { airport = it.uppercase() }, capitalization = KeyboardCapitalization.Characters)
        FormField("Flight number", number, { number = it.uppercase() }, capitalization = KeyboardCapitalization.Characters)
        FormField("Cost (USD)", amount, { amount = it }, KeyboardType.Decimal, KeyboardCapitalization.None, ImeAction.Done)
        Section {
            ChoiceRow(
                "Type", type,
                listOf("roundtrip" to "Round trip", "oneway" to "One way", "oneway-to-conference" to "One way to the program"),
            ) { type = it }
        }
        Section("Schedule") {
            legs.forEachIndexed { index, (key, label) ->
                if (index > 0) RowDivider()
                val time = times[key]
                SwitchRow(label, time != null) { on ->
                        if (on) times[key] = LocalDateTime.now().truncatedTo(ChronoUnit.HOURS).plusHours(1) else times.remove(key)
                    }
                if (time != null) {
                    DateRow("Date", time.toLocalDate(), allowFuture = true) { times[key] = LocalDateTime.of(it, time.toLocalTime()) }
                    TimeRow("Time", time.toLocalTime()) { times[key] = LocalDateTime.of(time.toLocalDate(), it) }
                }
            }
        }
    }
}

// Van rentals

@Composable
fun RentalsScreen(onBack: () -> Unit) {
    CrudScreen(
        title = "Van rentals",
        loadKey = "rentals",
        load = { rentals().rentals },
        items = { it },
        itemId = Rental::id,
        describe = { "the rental to ${it.customer}" },
        empty = EmptyCopy(Icons.Default.Key, "No rentals", "Vans lent or rented to other departments."),
        onBack = onBack,
        addLabel = "New rental",
        delete = { deleteRental(it.id) },
        form = { _, rental, onClose -> RentalForm(rental, onClose) },
    ) { rental ->
        TitledRow(rental.customer, listOf("${rental.van ?: "Van"} · ${Format.day(rental.fromDate)} → ${Format.day(rental.toDate)}"), rental.amount)
    }
}

@Composable
private fun RentalForm(rental: Rental?, onClose: (saved: Boolean) -> Unit) {
    val api = LocalContainer.current.api
    val vans by produceState<List<Van>?>(null) { value = runCatching { api.call { vans() }.vans }.getOrDefault(emptyList()) }
    var vanId by remember { mutableStateOf(rental?.vanId) }
    var customer by remember { mutableStateOf(rental?.customer.orEmpty()) }
    var department by remember { mutableStateOf(rental?.department.orEmpty()) }
    var location by remember { mutableStateOf(rental?.location.orEmpty()) }
    var fuel by remember { mutableStateOf(rental?.fuel.orEmpty()) }
    var notes by remember { mutableStateOf(rental?.notes.orEmpty()) }
    var from by remember { mutableStateOf(rental?.fromDate?.let(Format::date) ?: LocalDate.now()) }
    var to by remember { mutableStateOf(rental?.toDate?.let(Format::date) ?: LocalDate.now().plusDays(1)) }
    var amount by remember { mutableStateOf(plain(rental?.amount ?: 0.0)) }

    SubmitForm(
        title = if (rental == null) "New rental" else "Edit rental",
        canSave = vanId != null && customer.isNotBlank() && location.isNotBlank() && parseAmount(amount) != null,
        onClose = onClose,
        save = {
            val body = buildJsonObject {
                put("van_id", vanId)
                put("customer", customer.trim())
                put("location", location.trim())
                put("department", department.trim())
                put("fuel", fuel.trim())
                put("notes", notes.trim())
                put("from_date", Format.apiDay(from))
                put("to_date", Format.apiDay(maxOf(to, from))) // the server rejects a rental that ends before it starts
                put("amount", parseAmount(amount) ?: 0.0)
            }
            if (rental == null) createRental(body) else updateRental(rental.id, body)
        },
    ) {
        Section(footer = "Add a van first (Manage › Vans).".takeIf { vans?.isEmpty() == true }) {
            ChoiceRow("Van", vanId, vans.orEmpty().map { it.id to it.name }, placeholder = "Choose…") { vanId = it }
        }
        FormField("Customer", customer, { customer = it }, capitalization = KeyboardCapitalization.Words)
        FormField("Department", department, { department = it })
        FormField("Location", location, { location = it }, capitalization = KeyboardCapitalization.Words)
        Section {
            DateRow("From", from, allowFuture = true) {
                from = it
                if (to < it) to = it
            }
            RowDivider()
            DateRow("To", to, allowFuture = true) { to = maxOf(it, from) }
        }
        FormField("Amount (USD)", amount, { amount = it }, KeyboardType.Decimal, KeyboardCapitalization.None)
        FormField("Fuel", fuel, { fuel = it })
        FormField("Notes", notes, { notes = it }, imeAction = ImeAction.Done)
    }
}

// Online orders

@Composable
fun OnlineOrdersScreen(onBack: () -> Unit) {
    CrudScreen(
        title = "Online orders",
        loadKey = "online-orders",
        load = { onlineOrders().orders },
        items = { it },
        itemId = OnlineOrder::id,
        describe = { "the order of ${it.customer}" },
        empty = EmptyCopy(Icons.Default.LocalShipping, "No online orders", "Book orders shipped from the conference."),
        onBack = onBack,
        addLabel = "New order",
        delete = { deleteOrder(it.id) },
        form = { _, order, onClose -> OrderForm(order, onClose) },
    ) { order ->
        TitledRow(
            order.customer,
            listOf(order.books, listOfNotNull(Format.day(order.date), order.trackingNumber?.takeIf { it.isNotBlank() }?.let { "Tracking $it" }).joinToString(" · ")),
            order.amount,
        )
    }
}

@Composable
private fun OrderForm(order: OnlineOrder?, onClose: (saved: Boolean) -> Unit) {
    var customer by remember { mutableStateOf(order?.customer.orEmpty()) }
    var address by remember { mutableStateOf(order?.address.orEmpty()) }
    var books by remember { mutableStateOf(order?.books.orEmpty()) }
    var amount by remember { mutableStateOf(order?.let { BigDecimal.valueOf(it.amount).stripTrailingZeros().toPlainString() }.orEmpty()) }
    var date by remember { mutableStateOf(order?.date?.let(Format::date) ?: LocalDate.now()) }
    var tracking by remember { mutableStateOf(order?.trackingNumber.orEmpty()) }

    SubmitForm(
        title = if (order == null) "New order" else "Edit order",
        canSave = customer.isNotBlank() && address.isNotBlank() && books.isNotBlank() && amount.isNotBlank() && parseAmount(amount) != null,
        onClose = onClose,
        save = {
            val body = buildJsonObject {
                put("customer", customer.trim())
                put("address", address.trim())
                put("books", books.trim())
                put("amount", parseAmount(amount) ?: 0.0)
                put("date", Format.apiDay(date))
                put("tracking_number", tracking.trim())
            }
            if (order == null) createOrder(body) else updateOrder(order.id, body)
        },
    ) {
        Column(Modifier.padding(top = 8.dp)) {
            FormField("Customer", customer, { customer = it }, capitalization = KeyboardCapitalization.Words)
            FormField("Shipping address", address, { address = it }, capitalization = KeyboardCapitalization.Words)
            FormField("Books (e.g. 2 GC, 1 SC)", books, { books = it })
            FormField("Amount (USD)", amount, { amount = it }, KeyboardType.Decimal, KeyboardCapitalization.None)
        }
        Section { DateRow("Date", date, allowFuture = true) { date = it } }
        FormField("Tracking number", tracking, { tracking = it }, capitalization = KeyboardCapitalization.None, imeAction = ImeAction.Done)
    }
}
