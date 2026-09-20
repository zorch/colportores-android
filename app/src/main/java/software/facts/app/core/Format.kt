package software.facts.app.core

import java.text.NumberFormat
import java.time.Duration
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

    private val dayFormat = DateTimeFormatter.ofPattern("EEE, MMM d", Locale.US)
    private val shortDayFormat = DateTimeFormatter.ofPattern("MMM d", Locale.US)

    fun day(apiDay: String): String = date(apiDay)?.format(dayFormat) ?: apiDay

    fun shortDay(apiDay: String): String = date(apiDay)?.format(shortDayFormat) ?: apiDay

    fun relative(iso: String?): String? {
        val instant = runCatching { OffsetDateTime.parse(iso).toInstant() }.getOrNull() ?: return null
        return relative(instant)
    }

    fun relative(instant: Instant, now: Instant = Instant.now()): String {
        val seconds = Duration.between(instant, now).seconds
        return when {
            seconds < 60 -> "just now"
            seconds < 3600 -> plural(seconds / 60, "minute")
            seconds < 86_400 -> plural(seconds / 3600, "hour")
            else -> plural(seconds / 86_400, "day")
        }
    }

    private fun plural(n: Long, unit: String) = "$n $unit${if (n == 1L) "" else "s"} ago"
}
