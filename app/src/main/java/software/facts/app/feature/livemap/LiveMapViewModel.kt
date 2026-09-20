package software.facts.app.feature.livemap

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.LatLngBounds
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import software.facts.app.core.ApiClient
import software.facts.app.core.LiveMap
import kotlin.math.max

data class LiveMapState(
    val people: List<LiveMap.Member> = emptyList(),
    val loaded: Boolean = false,
    val selected: LiveMap.Member? = null,
    val trail: List<LatLng> = emptyList(),
) {
    val located: List<LiveMap.Member> get() = people.filter { it.lat != null && it.lng != null }

    val summary: String
        get() = if (located.isEmpty()) "Nobody has shared a location yet"
        else "${people.count { it.live }} live · ${located.size} of ${people.size} on the map"
}

class LiveMapViewModel(private val api: ApiClient) : ViewModel() {
    private val _state = MutableStateFlow(LiveMapState())
    val state: StateFlow<LiveMapState> = _state

    suspend fun refresh() {
        val map = runCatching { api.call { liveMap() } }.getOrNull() ?: return
        _state.update { it.copy(people = map.people, loaded = true) }
    }

    fun select(person: LiveMap.Member?) {
        _state.update { it.copy(selected = person, trail = emptyList()) }
        if (person == null) return
        viewModelScope.launch {
            val trail = runCatching { api.call { trail(person.id) } }.getOrNull() ?: return@launch
            _state.update { if (it.selected?.id == person.id) it.copy(trail = trail.points.map { p -> LatLng(p.lat, p.lng) }) else it }
        }
    }

    companion object {
        /** Frames everyone, but never tighter than ~1.5 km: one person on the map must not zoom to building level. */
        fun frame(points: List<LatLng>, minSpanDegrees: Double = 0.015): LatLngBounds? {
            if (points.isEmpty()) return null
            val south = points.minOf { it.latitude }
            val north = points.maxOf { it.latitude }
            val west = points.minOf { it.longitude }
            val east = points.maxOf { it.longitude }
            val latSpan = max((north - south) * 1.4, minSpanDegrees)
            val lngSpan = max((east - west) * 1.4, minSpanDegrees)
            val center = LatLng((south + north) / 2, (west + east) / 2)
            return LatLngBounds(
                LatLng(center.latitude - latSpan / 2, center.longitude - lngSpan / 2),
                LatLng(center.latitude + latSpan / 2, center.longitude + lngSpan / 2),
            )
        }
    }
}
