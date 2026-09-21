package software.facts.app.ui

import android.text.format.DateUtils
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import software.facts.app.R
import software.facts.app.core.Format
import software.facts.app.core.PaymentMethod
import software.facts.app.core.Program
import software.facts.app.core.Role
import java.time.Duration
import java.time.Instant
import java.util.Locale

// Words for values that arrive from the server as keys. Anything this version does not know is shown as sent.

@Composable
fun roleLabel(raw: String?): String =
    Role.labelRes(raw)?.let { stringResource(it) } ?: raw?.replaceFirstChar { it.uppercase() } ?: "—"

@Composable
fun paymentMethodLabel(key: String?): String = PaymentMethod.labelRes(key)?.let { stringResource(it) } ?: key ?: "—"

@Composable
fun Program.displayTitle(): String = title(stringResource(R.string.program))

/** The locale the UI is drawn in, read so composables recompose when the user changes the app's language. */
@Composable
fun uiLocale(): Locale = LocalResources.current.configuration.locales[0]

/** "5 minutes ago" / "hace 5 minutos": the system's own wording, so it follows the phone's language. */
@Composable
fun relativeTime(instant: Instant, now: Instant = Instant.now()): String =
    if (Duration.between(instant, now).seconds < 60) {
        stringResource(R.string.just_now)
    } else {
        DateUtils.getRelativeTimeSpanString(instant.toEpochMilli(), now.toEpochMilli(), DateUtils.MINUTE_IN_MILLIS).toString()
    }

@Composable
fun relativeTime(iso: String?): String? = Format.instant(iso)?.let { relativeTime(it) }
