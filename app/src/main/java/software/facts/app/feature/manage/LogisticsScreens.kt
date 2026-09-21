package software.facts.app.feature.manage

import androidx.compose.ui.res.stringResource
import software.facts.app.R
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

private val momentFormat get() = DateTimeFormatter.ofPattern("MMM d, h:mm a", Locale.getDefault())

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
    val upcoming = stringResource(R.string.upcoming)
    val done = stringResource(R.string.done)
    CrudScreen(
        title = stringResource(R.string.flights),
        loadKey = "flights",
        load = { flights().flights },
        items = { it },
        itemId = Flight::id,
        describe = { stringResource(R.string.the_flight_of, it.student ?: stringResource(R.string.an_unassigned_traveler)) },
        empty = EmptyCopy(Icons.Default.Flight, stringResource(R.string.no_flights), stringResource(R.string.track_who_flies_in_and_out)),
        onBack = onBack,
        addLabel = stringResource(R.string.new_flight),
        delete = { deleteFlight(it.id) },
        groups = { flights -> listOf(upcoming to flights.filter { !it.isDone }, done to flights.filter { it.isDone }) },
        rowActions = { flight, run ->
            if (!flight.isDone) {
                IconButton(onClick = { run { finishFlight(flight.id) } }) {
                    Icon(Icons.Default.Check, contentDescription = stringResource(R.string.mark_the_flight_of_as_done, flight.student ?: stringResource(R.string.this_traveler)), tint = StatusColors.accepted)
                }
            }
        },
        form = { _, flight, onClose -> FlightForm(flight, onClose) },
    ) { flight ->
        TitledRow(
            flight.student ?: stringResource(R.string.no_student_assigned),
            listOf(
                listOfNotNull(flight.airline, flight.flightNumber, flight.airport).filter { it.isNotEmpty() }.joinToString(" · "),
                moment(flight.arrivalConference)?.let { stringResource(R.string.arrives, it.format(momentFormat)) }.orEmpty(),
                moment(flight.departureConference)?.let { stringResource(R.string.leaves, it.format(momentFormat)) }.orEmpty(),
            ),
        )
    }
}

/** API key → label, in travel order. */
private val legs = listOf(
    "departure_home" to R.string.leaves_home,
    "arrival_conference" to R.string.arrives_at_the_program,
    "departure_conference" to R.string.leaves_the_program,
    "arrival_home" to R.string.arrives_home,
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
        title = if (flight == null) stringResource(R.string.new_flight) else stringResource(R.string.edit_flight),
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
            ChoiceRow(stringResource(R.string.traveler), studentId, members.map { it.id to it.name }, none = true) { studentId = it }
        }
        FormField(stringResource(R.string.airline), airline, { airline = it }, capitalization = KeyboardCapitalization.Words)
        FormField(stringResource(R.string.airport), airport, { airport = it.uppercase() }, capitalization = KeyboardCapitalization.Characters)
        FormField(stringResource(R.string.flight_number), number, { number = it.uppercase() }, capitalization = KeyboardCapitalization.Characters)
        FormField(stringResource(R.string.cost_usd), amount, { amount = it }, KeyboardType.Decimal, KeyboardCapitalization.None, ImeAction.Done)
        Section {
            ChoiceRow(
                stringResource(R.string.type), type,
                listOf("roundtrip" to stringResource(R.string.round_trip), "oneway" to stringResource(R.string.one_way), "oneway-to-conference" to stringResource(R.string.one_way_to_the_program)),
            ) { type = it }
        }
        Section(stringResource(R.string.schedule)) {
            legs.forEachIndexed { index, (key, label) ->
                if (index > 0) RowDivider()
                val time = times[key]
                SwitchRow(stringResource(label), time != null) { on ->
                        if (on) times[key] = LocalDateTime.now().truncatedTo(ChronoUnit.HOURS).plusHours(1) else times.remove(key)
                    }
                if (time != null) {
                    DateRow(stringResource(R.string.date), time.toLocalDate(), allowFuture = true) { times[key] = LocalDateTime.of(it, time.toLocalTime()) }
                    TimeRow(stringResource(R.string.time), time.toLocalTime()) { times[key] = LocalDateTime.of(time.toLocalDate(), it) }
                }
            }
        }
    }
}

// Van rentals

@Composable
fun RentalsScreen(onBack: () -> Unit) {
    CrudScreen(
        title = stringResource(R.string.van_rentals),
        loadKey = "rentals",
        load = { rentals().rentals },
        items = { it },
        itemId = Rental::id,
        describe = { stringResource(R.string.the_rental_to, it.customer) },
        empty = EmptyCopy(Icons.Default.Key, stringResource(R.string.no_rentals), stringResource(R.string.vans_lent_or_rented_to_other)),
        onBack = onBack,
        addLabel = stringResource(R.string.new_rental),
        delete = { deleteRental(it.id) },
        form = { _, rental, onClose -> RentalForm(rental, onClose) },
    ) { rental ->
        TitledRow(rental.customer, listOf("${rental.van ?: stringResource(R.string.van)} · ${Format.day(rental.fromDate)} → ${Format.day(rental.toDate)}"), rental.amount)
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
        title = if (rental == null) stringResource(R.string.new_rental) else stringResource(R.string.edit_rental),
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
        Section(footer = stringResource(R.string.add_a_van_first_manage_vans).takeIf { vans?.isEmpty() == true }) {
            ChoiceRow(stringResource(R.string.van), vanId, vans.orEmpty().map { it.id to it.name }, placeholder = stringResource(R.string.choose)) { vanId = it }
        }
        FormField(stringResource(R.string.customer), customer, { customer = it }, capitalization = KeyboardCapitalization.Words)
        FormField(stringResource(R.string.department), department, { department = it })
        FormField(stringResource(R.string.location), location, { location = it }, capitalization = KeyboardCapitalization.Words)
        Section {
            DateRow(stringResource(R.string.from), from, allowFuture = true) {
                from = it
                if (to < it) to = it
            }
            RowDivider()
            DateRow(stringResource(R.string.to), to, allowFuture = true) { to = maxOf(it, from) }
        }
        FormField(stringResource(R.string.amount_usd), amount, { amount = it }, KeyboardType.Decimal, KeyboardCapitalization.None)
        FormField(stringResource(R.string.fuel), fuel, { fuel = it })
        FormField(stringResource(R.string.notes), notes, { notes = it }, imeAction = ImeAction.Done)
    }
}

// Online orders

@Composable
fun OnlineOrdersScreen(onBack: () -> Unit) {
    CrudScreen(
        title = stringResource(R.string.online_orders),
        loadKey = "online-orders",
        load = { onlineOrders().orders },
        items = { it },
        itemId = OnlineOrder::id,
        describe = { stringResource(R.string.the_order_of, it.customer) },
        empty = EmptyCopy(Icons.Default.LocalShipping, stringResource(R.string.no_online_orders), stringResource(R.string.book_orders_shipped_from_the_conference)),
        onBack = onBack,
        addLabel = stringResource(R.string.new_order),
        delete = { deleteOrder(it.id) },
        form = { _, order, onClose -> OrderForm(order, onClose) },
    ) { order ->
        TitledRow(
            order.customer,
            listOf(order.books, listOfNotNull(Format.day(order.date), order.trackingNumber?.takeIf { it.isNotBlank() }?.let { stringResource(R.string.tracking, it) }).joinToString(" · ")),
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
        title = if (order == null) stringResource(R.string.new_order) else stringResource(R.string.edit_order),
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
            FormField(stringResource(R.string.customer), customer, { customer = it }, capitalization = KeyboardCapitalization.Words)
            FormField(stringResource(R.string.shipping_address), address, { address = it }, capitalization = KeyboardCapitalization.Words)
            FormField(stringResource(R.string.books_e_g_2_gc_1), books, { books = it })
            FormField(stringResource(R.string.amount_usd), amount, { amount = it }, KeyboardType.Decimal, KeyboardCapitalization.None)
        }
        Section { DateRow(stringResource(R.string.date), date, allowFuture = true) { date = it } }
        FormField(stringResource(R.string.tracking_number), tracking, { tracking = it }, capitalization = KeyboardCapitalization.None, imeAction = ImeAction.Done)
    }
}
