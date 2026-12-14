package edu.iu.luddy.hallrivals

import android.Manifest
import android.content.pm.PackageManager
import android.location.Location
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationAvailability
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private data class HallArea(
    val name: String,
    val latitude: Double,
    val longitude: Double,
    val radiusMeters: Float
)

// Approximate hall centers from OpenStreetMap ways 1508426323, 1026250785, and 1511167316.
// Map data © OpenStreetMap contributors, https://www.openstreetmap.org/copyright
// The radii are app settings in meters.
private val hallAreas = listOf(
    HallArea("Teter", 39.170505, -86.513393, 115f),
    HallArea("McNutt", 39.176445, -86.519919, 100f),
    HallArea("Briscoe", 39.178402, -86.519927, 85f)
)

internal val residenceHallNames = hallAreas.map { it.name }

private const val LOCATION_TIMEOUT_MS = 20_000L

data class HallReading(
    val hallName: String? = null,
    val measuredAt: Long = -1L,
    val message: String = "Use precise location to check nearby halls."
) {
    fun zoneFor(homeHall: String): String = when {
        measuredAt < 0L -> "unknown"
        hallName == null -> "off_campus"
        hallName.equals(homeHall, ignoreCase = true) -> "home"
        else -> "rival"
    }
}

internal fun shouldUseHallReading(
    current: HallReading,
    candidate: HallReading?,
    next: HallReading
): Boolean {
    if (current.measuredAt < 0L || current.hallName == next.hallName) {
        return true
    }
    return candidate != null && candidate.hallName == next.hallName &&
            next.measuredAt - candidate.measuredAt in 1L..LOCATION_TIMEOUT_MS
}

internal fun hallAt(location: Location): String? {
    val distance = FloatArray(1)
    var closestName: String? = null
    var closestDistance = Float.MAX_VALUE
    for (hall in hallAreas) {
        Location.distanceBetween(
            location.latitude, location.longitude, hall.latitude, hall.longitude, distance
        )
        if (distance[0] <= hall.radiusMeters && distance[0] < closestDistance) {
            closestName = hall.name
            closestDistance = distance[0]
        }
    }
    return closestName
}

internal class HallLocation(
    private val activity: ComponentActivity,
    private val onReading: (HallReading) -> Unit
) {
    private val client = LocationServices.getFusedLocationProviderClient(activity)
    private val scope = MainScope()
    private var locationTimeout: Job? = null
    private var visible = false
    private var listening = false
    private var currentReading = HallReading()
    private var candidateReading: HallReading? = null

    private val permissionRequest = activity.registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        if (hasPrecisePermission()) {
            startUpdates()
        } else {
            publishReading(HallReading(message = "Precise location is unavailable."))
        }
    }

    private val callback = object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) {
            if (!visible) return
            val location = result.lastLocation ?: return
            val measuredAt = location.elapsedRealtimeNanos / 1_000_000L
            if (!location.hasAccuracy() || location.accuracy > 35f) {
                reportProblem("Waiting for a more accurate location.")
                return
            }

            val hall = hallAt(location)
            val message = if (hall == null) "Outside the supported hall zones." else "GPS found $hall."
            val next = HallReading(hall, measuredAt, message)
            val candidate = candidateReading
            if (measuredAt <= currentReading.measuredAt ||
                (candidate != null && measuredAt <= candidate.measuredAt)
            ) return

            if (shouldUseHallReading(currentReading, candidate, next)) {
                publishReading(next)
            } else {
                // A single reading in a different hall may be GPS noise.
                candidateReading = next
            }
        }

        override fun onLocationAvailability(availability: LocationAvailability) {
            if (visible && !availability.isLocationAvailable) {
                reportProblem("Waiting for location. Check that device location is on.")
            }
        }
    }

    fun resume() {
        visible = true
        if (hasPrecisePermission()) {
            startUpdates()
        } else {
            publishReading(HallReading())
        }
    }

    fun pause() {
        visible = false
        candidateReading = null
        locationTimeout?.cancel()
        locationTimeout = null
        if (listening) {
            listening = false
            client.removeLocationUpdates(callback)
        }
    }

    fun useLocation() {
        if (hasPrecisePermission()) {
            startUpdates()
        } else {
            permissionRequest.launch(
                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
            )
        }
    }

    private fun hasPrecisePermission(): Boolean = activity.checkSelfPermission(
        Manifest.permission.ACCESS_FINE_LOCATION
    ) == PackageManager.PERMISSION_GRANTED

    private fun reportProblem(message: String) {
        if (locationTimeout == null) {
            // A lost fix pauses scoring. The last confirmed hall is still the baseline for a switch.
            onReading(HallReading(message = message))
        }
    }

    private fun publishReading(reading: HallReading) {
        currentReading = reading
        candidateReading = null
        locationTimeout?.cancel()
        locationTimeout = null

        if (reading.measuredAt >= 0L) {
            locationTimeout = scope.launch {
                delay(LOCATION_TIMEOUT_MS)
                locationTimeout = null
                reportProblem("Waiting for an accurate location.")
            }
        }
        onReading(reading)
    }

    private fun startUpdates() {
        if (!visible || listening) return

        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 5_000L)
            .setMaxUpdateAgeMillis(0L)
            .build()

        if (activity.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            publishReading(HallReading(message = "Precise location is unavailable."))
            return
        }

        listening = true
        reportProblem("Checking your location…")

        try {
            val mainExecutor = ContextCompat.getMainExecutor(activity)
            client.requestLocationUpdates(request, mainExecutor, callback)
                .addOnFailureListener {
                    listening = false
                    if (visible) reportProblem("Location is unavailable right now.")
                }
        } catch (_: SecurityException) {
            listening = false
            publishReading(HallReading(message = "Precise location is unavailable."))
        }
    }
}
