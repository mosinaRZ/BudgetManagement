package ir.hamedan.budgetmanagement.ui.screens.devices

import ir.hamedan.budgetmanagement.platform.environment.AppEnvironment
import ir.hamedan.budgetmanagement.R
import ir.hamedan.budgetmanagement.utils.ErrorMessages
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import android.os.Build
import ir.hamedan.budgetmanagement.BuildConfig
import ir.hamedan.budgetmanagement.data.guest.GuestModeStore
import ir.hamedan.budgetmanagement.data.network.ApiException
import ir.hamedan.budgetmanagement.data.network.DeviceApi
import ir.hamedan.budgetmanagement.data.security.DeviceIdentityStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Only the account's primary (first) device may remove other devices; every other device is
 * view-only. When the server did not flag any primary (an older server), stay permissive and let
 * the server decide, which also enforces the rule.
 */
internal fun canRemoveOtherDevices(devices: List<DeviceApi.Device>, currentDeviceId: String): Boolean =
    devices.none { it.isPrimary } || devices.any { it.id == currentDeviceId && it.isPrimary }

class DevicesViewModel(
    private val deviceApi: DeviceApi,
    private val deviceIdentityStore: DeviceIdentityStore,
    private val guestModeStore: GuestModeStore,
    private val environment: AppEnvironment
) : ViewModel() {
    private val _devices = MutableStateFlow<List<DeviceApi.Device>>(emptyList())
    val devices: StateFlow<List<DeviceApi.Device>> = _devices.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    /** Id of the device whose removal is in flight (drives the per-card progress state). */
    private val _revokingId = MutableStateFlow<String?>(null)
    val revokingId: StateFlow<String?> = _revokingId.asStateFlow()

    /** One-shot confirmation text; the screen shows it and calls [consumeNotice]. */
    private val _notice = MutableStateFlow<String?>(null)
    val notice: StateFlow<String?> = _notice.asStateFlow()

    val currentDeviceId: String = deviceIdentityStore.getOrCreate()

    private val isPersian: Boolean get() = environment.isPersian

    init { refresh() }

    fun refresh() {
        // Guest mode: the only device is this one. Nothing is requested from the server.
        if (guestModeStore.isSessionActive) {
            _devices.value = listOf(localDevice())
            _error.value = null
            return
        }
        if (_isLoading.value) return
        viewModelScope.launch(Dispatchers.IO) {
            _isLoading.value = true
            runCatching { deviceApi.list() }
                .onSuccess { _devices.value = sorted(it); _error.value = null }
                .onFailure { _error.value = message(it) }
            _isLoading.value = false
        }
    }

    /** This installation as the only device of the guest workspace. */
    private fun localDevice(): DeviceApi.Device {
        val now = System.currentTimeMillis()
        return DeviceApi.Device(
            id = currentDeviceId,
            name = Build.MODEL.orEmpty(),
            model = Build.MODEL.orEmpty(),
            platform = "android",
            osVersion = Build.VERSION.RELEASE.orEmpty(),
            appVersion = BuildConfig.VERSION_NAME,
            lastIp = "",
            lastSeenAt = now,
            createdAt = now,
            isPrimary = true
        )
    }

    fun revoke(deviceId: String) {
        // Guest mode has only this device, and it is removed from Settings instead.
        if (guestModeStore.isSessionActive) return
        // Removing this very device would be a sign-out, which is handled in Settings.
        if (deviceId == currentDeviceId || _revokingId.value != null) return
        // Only the primary device may remove others. The server enforces this too; checking here
        // avoids a pointless request and shows a clear message.
        if (!canRemoveOtherDevices(_devices.value, currentDeviceId)) {
            _error.value = environment.text(R.string.devices_view_model_only_the_primary_device_can)
            return
        }
        // The primary (first) device can only be removed from itself. The server enforces this
        // too; checking here just avoids a pointless request and a confusing error.
        if (_devices.value.any { it.id == deviceId && it.isPrimary }) {
            _error.value = environment.text(R.string.devices_view_model_the_primary_device_can_only)
            return
        }
        val removedName = _devices.value.firstOrNull { it.id == deviceId }
            ?.let { it.name.ifBlank { it.model } }
            .orEmpty()
        viewModelScope.launch(Dispatchers.IO) {
            _revokingId.value = deviceId
            val result = runCatching { deviceApi.revoke(deviceId) }

            // The server is the source of truth. Never edit the list locally and assume it worked:
            // always reload it, so the screen can only show a device as gone when it really is.
            val reloaded = runCatching { deviceApi.list() }.getOrNull()
            if (reloaded != null) _devices.value = sorted(reloaded)
            val stillListed = reloaded?.any { it.id == deviceId } ?: false

            val failure = result.exceptionOrNull()
            when {
                // Removed on the server and confirmed by the fresh list.
                failure == null && reloaded != null && !stillListed -> {
                    _error.value = null
                    _notice.value = when {
                        removedName.isBlank() && isPersian -> "دستگاه از حساب حذف شد."
                        removedName.isBlank() -> "Device removed from your account."
                        isPersian -> "«$removedName» از حساب حذف شد و دسترسی‌اش قطع شد."
                        else -> "\"$removedName\" was removed and no longer has access."
                    }
                }
                // The server said "done" but the device is still on the account.
                failure == null && stillListed -> {
                    _error.value = environment.text(R.string.devices_view_model_the_device_could_not_be)
                }
                // Success but the list could not be reloaded: report the request, not a guess.
                failure == null -> {
                    _error.value = null
                    _notice.value = environment.text(R.string.devices_view_model_removal_requested_refresh_the_list)
                }
                (failure as? ApiException)?.statusCode == 404 && reloaded != null && !stillListed -> {
                    _error.value = null // it was already gone (removed from elsewhere)
                }
                else -> _error.value = message(failure)
            }
            _revokingId.value = null
        }
    }

    fun consumeNotice() { _notice.value = null }

    private fun sorted(list: List<DeviceApi.Device>): List<DeviceApi.Device> =
        list.sortedWith(
            compareByDescending<DeviceApi.Device> { it.id == currentDeviceId }
                .thenByDescending { it.isPrimary }
                .thenByDescending { it.lastSeenAt }
        )

    private fun message(error: Throwable): String = ErrorMessages.of(error, isPersian)
}