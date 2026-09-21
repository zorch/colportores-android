package software.facts.app.core

import java.text.NumberFormat
import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

object Format {
    fun money(value: Double): String = NumberFormat.getCurrencyInstance(Locale.US).format(value)

    /** API days are plain calendar dates (no time zone). */
    fun apiDay(date: LocalDate): String = date.toString()

    fun date(apiDay: String): LocalDate? = runCatching { LocalDate.parse(apiDay) }.getOrNull()

    private val dayFormat get() = DateTimeFormatter.ofPattern("EEE, MMM d", Locale.getDefault())
    private val shortDayFormat get() = DateTimeFormatter.ofPattern("MMM d", Locale.getDefault())

    fun day(apiDay: String): String = date(apiDay)?.format(dayFormat) ?: apiDay

    fun shortDay(apiDay: String): String = date(apiDay)?.format(shortDayFormat) ?: apiDay

    fun instant(iso: String?): Instant? = runCatching { OffsetDateTime.parse(iso).toInstant() }.getOrNull()
}
