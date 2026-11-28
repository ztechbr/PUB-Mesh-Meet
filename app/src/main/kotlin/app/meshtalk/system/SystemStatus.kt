package app.meshtalk.system

import android.Manifest
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/** contracts/ui-screens.md "Global status states", most important first. */
enum class SystemIssue { PLAY_SERVICES_MISSING, PERMISSIONS_MISSING, RADIOS_OFF, STORAGE_LOW }

/** research.md R8: runtime permissions Nearby Connections needs on each API level. */
object MeshPermissions {
    fun requiredForMesh(sdk: Int = Build.VERSION.SDK_INT): List<String> = buildList {
        add(Manifest.permission.ACCESS_FINE_LOCATION)
        if (sdk >= Build.VERSION_CODES.S) {
            add(Manifest.permission.BLUETOOTH_SCAN)
            add(Manifest.permission.BLUETOOTH_ADVERTISE)
            add(Manifest.permission.BLUETOOTH_CONNECT)
        }
        if (sdk >= Build.VERSION_CODES.TIRAMISU) add(Manifest.permission.NEARBY_WIFI_DEVICES)
    }

    /** Everything to ask for during onboarding, including notifications. */
    fun toRequest(sdk: Int = Build.VERSION.SDK_INT): List<String> = buildList {
        addAll(requiredForMesh(sdk))
        if (sdk >= Build.VERSION_CODES.TIRAMISU) add(Manifest.permission.POST_NOTIFICATIONS)
    }

    fun missingForMesh(context: Context): List<String> = requiredForMesh().filter {
        ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED
    }
}

@Singleton
class SystemStatusMonitor @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private companion object {
        const val STORAGE_LOW_BYTES = 50L * 1024 * 1024
    }

    private val _issue = MutableStateFlow<SystemIssue?>(null)
    val issue: StateFlow<SystemIssue?> = _issue.asStateFlow()

    fun refresh(): SystemIssue? {
        val issue = when {
            !playServicesAvailable() -> SystemIssue.PLAY_SERVICES_MISSING
            MeshPermissions.missingForMesh(context).isNotEmpty() -> SystemIssue.PERMISSIONS_MISSING
            !bluetoothOn() || !locationOnIfNeeded() -> SystemIssue.RADIOS_OFF
            storageLow() -> SystemIssue.STORAGE_LOW
            else -> null
        }
        _issue.value = issue
        return issue
    }

    fun bluetoothOn(): Boolean =
        context.getSystemService(BluetoothManager::class.java)?.adapter?.isEnabled == true

    /** Location services must be on for Nearby on Android 12L and older (research.md R8). */
    fun locationOnIfNeeded(): Boolean {
        if (Build.VERSION.SDK_INT > Build.VERSION_CODES.S_V2) return true
        val lm = context.getSystemService(LocationManager::class.java) ?: return false
        return LocationManagerCompat.isLocationEnabled(lm)
    }

    /** T067: under 50 MB free. */
    fun storageLow(): Boolean = runCatching {
        android.os.StatFs(context.filesDir.path).availableBytes < STORAGE_LOW_BYTES
    }.getOrDefault(false)

    private fun playServicesAvailable(): Boolean =
        GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(context) == ConnectionResult.SUCCESS
}
