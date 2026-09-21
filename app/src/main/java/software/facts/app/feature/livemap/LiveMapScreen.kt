package software.facts.app.feature.livemap

import androidx.compose.ui.res.stringResource
import software.facts.app.R
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.MapStyleOptions
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapProperties
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.MarkerComposable
import com.google.maps.android.compose.Polyline
import com.google.maps.android.compose.rememberCameraPositionState
import com.google.maps.android.compose.rememberUpdatedMarkerState
import kotlinx.coroutines.delay
import software.facts.app.core.Format
import software.facts.app.core.LiveMap
import software.facts.app.ui.LocalContainer
import software.facts.app.ui.Screen
import software.facts.app.ui.StatusColors
import software.facts.app.ui.relativeTime

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LiveMapScreen() {
    val api = LocalContainer.current.api
    val model = viewModel { LiveMapViewModel(api) }
    val state by model.state.collectAsStateWithLifecycle()
    val camera = rememberCameraPositionState()

    // Same cadence as the web map, and only while this screen is the one on display.
    val lifecycle = LocalLifecycleOwner.current
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                model.refresh()
                delay(30_000)
            }
        }
    }

    Screen(stringResource(R.string.live_map)) { padding ->
        BoxWithConstraints(Modifier.fillMaxSize().padding(padding)) {
            val widthPx = with(LocalDensity.current) { maxWidth.roundToPx() }
            val heightPx = with(LocalDensity.current) { maxHeight.roundToPx() }

            val edge = with(LocalDensity.current) { 48.dp.roundToPx() }

            // Only once: later refreshes must not undo the user's panning.
            LaunchedEffect(state.loaded) {
                val bounds = LiveMapViewModel.frame(state.located.map { LatLng(it.lat!!, it.lng!!) })
                if (state.loaded && bounds != null) camera.move(CameraUpdateFactory.newLatLngBounds(bounds, widthPx, heightPx, edge))
            }

            // The sheet covers the lower part of the map: bring the selected person and their route into what is left.
            val selected = state.selected
            LaunchedEffect(selected?.id, state.trail) {
                if (selected?.lat == null || selected.lng == null) return@LaunchedEffect
                val bounds = LiveMapViewModel.frame(state.trail + LatLng(selected.lat, selected.lng)) ?: return@LaunchedEffect
                camera.animate(CameraUpdateFactory.newLatLngBounds(bounds, edge))
            }

            // Google's map is light by default; in the dark theme it would glare next to the rest of the app.
            val dark = isSystemInDarkTheme()
            val context = LocalContext.current
            val properties = remember(dark) {
                MapProperties(mapStyleOptions = if (dark) MapStyleOptions.loadRawResourceStyle(context, R.raw.map_style_dark) else null)
            }

            GoogleMap(
                modifier = Modifier.fillMaxSize(),
                cameraPositionState = camera,
                properties = properties,
                uiSettings = MapUiSettings(mapToolbarEnabled = false),
                contentPadding = PaddingValues(bottom = if (selected != null) SHEET_HEIGHT else 0.dp),
            ) {
                state.located.forEach { person ->
                    MarkerComposable(
                        person.live,
                        state = rememberUpdatedMarkerState(LatLng(person.lat!!, person.lng!!)),
                        title = person.name,
                        onClick = {
                            model.select(person)
                            true
                        },
                    ) { PersonPin(person.live) }
                }
                if (state.trail.size > 1) {
                    Polyline(points = state.trail, color = Color(0xFF1A73E8), width = with(LocalDensity.current) { 4.dp.toPx() })
                }
            }

            if (state.loaded) {
                Surface(
                    Modifier.align(Alignment.TopCenter).padding(top = 8.dp),
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.92f),
                    shadowElevation = 2.dp,
                ) {
                    Text(
                        if (state.located.isEmpty()) stringResource(R.string.nobody_has_shared_a_location_yet)
                        else stringResource(R.string.live_of_on_the_map, state.liveCount, state.located.size, state.people.size),
                        Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }

    state.selected?.let { person ->
        // No scrim: the map behind the sheet is the point of this screen.
        ModalBottomSheet(onDismissRequest = { model.select(null) }, scrimColor = Color.Transparent) { MemberSheet(person) }
    }
}

/** Roughly what [MemberSheet] covers, so the map can keep its subject above it. */
private val SHEET_HEIGHT = 260.dp

@Composable
private fun PersonPin(live: Boolean) {
    Box(
        Modifier.size(36.dp)
            .background(if (live) StatusColors.accepted else Color(0xFF8A8F8B), CircleShape)
            .border(2.dp, Color.White, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            if (live) Icons.AutoMirrored.Filled.DirectionsWalk else Icons.Default.Place,
            contentDescription = null,
            Modifier.size(22.dp),
            tint = Color.White,
        )
    }
}

@Composable
private fun MemberSheet(person: LiveMap.Member) {
    val context = LocalContext.current
    val seen = relativeTime(person.at)?.let { stringResource(R.string.last_seen, it) } ?: stringResource(R.string.no_location_yet)
    val status = when {
        person.live -> stringResource(R.string.live_now)
        person.sharing -> seen
        else -> stringResource(R.string.sharing_off, seen)
    }

    Column(
        Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(person.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            val color = if (person.live) StatusColors.accepted else MaterialTheme.colorScheme.onSurfaceVariant
            Icon(if (person.live) Icons.Default.Sensors else Icons.Default.Schedule, contentDescription = null, tint = color)
            Text(status, color = color)
        }
        val phone = person.phone.orEmpty()
        if (phone.isNotEmpty()) {
            OutlinedButton(onClick = {
                // ACTION_DIAL opens the dialer with the number filled in: no CALL_PHONE permission needed.
                val number = phone.filter { it.isDigit() || it == '+' }
                context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$number")))
            }) {
                Icon(Icons.Default.Phone, contentDescription = null, Modifier.padding(end = 8.dp).size(18.dp))
                Text(stringResource(R.string.call, phone))
            }
        }
        Text(
            stringResource(R.string.the_blue_line_is_todays_route),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
