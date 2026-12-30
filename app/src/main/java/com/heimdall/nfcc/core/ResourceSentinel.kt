package com.heimdall.nfcc.core

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Build
import android.os.PowerManager
import androidx.core.content.ContextCompat
import com.heimdall.nfcc.model.ResourceSentinelState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.atomic.AtomicBoolean

object ResourceSentinel {
    private val initialized = AtomicBoolean(false)
    private var appContext: Context? = null

    private val _state = MutableStateFlow(ResourceSentinelState())
    val state: StateFlow<ResourceSentinelState> = _state.asStateFlow()

    @Volatile
    private var isMobileData = false

    @Volatile
    private var downstreamKbps = 10_000

    @Volatile
    private var isMeteredConnection = false

    @Volatile
    private var isValidated = true

    fun init(context: Context) {
        if (!initialized.compareAndSet(false, true)) return
        appContext = context.applicationContext

        val connectivity = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        if (connectivity != null) {
            try {
                connectivity.registerDefaultNetworkCallback(object : ConnectivityManager.NetworkCallback() {
                    override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                        updateNetworkCaps(connectivity, caps)
                    }

                    override fun onLost(network: Network) {
                        downstreamKbps = 0
                        isValidated = false
                        recomputeState()
                    }
                })
                val active = connectivity.activeNetwork
                val caps = active?.let { connectivity.getNetworkCapabilities(it) }
                if (caps != null) {
                    updateNetworkCaps(connectivity, caps)
                } else {
                    downstreamKbps = 0
                    isValidated = false
                }
            } catch (_: Exception) {
            }
        }

        val power = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        try {
            ContextCompat.registerReceiver(
                context,
                object : BroadcastReceiver() {
                    override fun onReceive(ctx: Context?, intent: Intent?) {
                        val powerSave = power?.isPowerSaveMode == true
                        _state.value = _state.value.copy(isPowerSaveMode = powerSave)
                    }
                },
                IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED),
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
        } catch (_: Exception) {
        }

        if (power?.isPowerSaveMode == true) {
            _state.value = _state.value.copy(isPowerSaveMode = true)
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && power != null) {
            try {
                power.addThermalStatusListener(ContextCompat.getMainExecutor(context)) { status ->
                    _state.value = _state.value.copy(isThermalThrottled = status >= PowerManager.THERMAL_STATUS_MODERATE)
                }
                if (power.currentThermalStatus >= PowerManager.THERMAL_STATUS_MODERATE) {
                    _state.value = _state.value.copy(isThermalThrottled = true)
                }
            } catch (_: Exception) {
            }
        }

        recomputeState()
    }

    private fun updateNetworkCaps(connectivity: ConnectivityManager, caps: NetworkCapabilities) {
        isMobileData = caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) &&
            !(caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET))
        downstreamKbps = caps.linkDownstreamBandwidthKbps.coerceAtLeast(0)
        isMeteredConnection = connectivity.isActiveNetworkMetered
        isValidated = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        recomputeState()
    }

    fun recomputeState() {
        val override = appContext?.let { AppSettingsPrefs.getMeteredOverride(it) } ?: "auto"
        val isSlow = downstreamKbps in 1..1500
        val isStalled = !isValidated || downstreamKbps in 1..63

        val isMeteredActive: Boolean
        val isUserBypassed: Boolean
        val subtitle: String

        when (override) {
            "enabled" -> {
                isMeteredActive = true
                isUserBypassed = false
                subtitle = "Selalu aktif (menghemat data di semua jaringan)"
            }
            "disabled" -> {
                isMeteredActive = false
                isUserBypassed = isMobileData
                subtitle = if (isMobileData) {
                    "Dilewati: Penggunaan data penuh diizinkan pada Data Seluler"
                } else {
                    "Tidak aktif pada Wi-Fi"
                }
            }
            else -> when {
                isMobileData -> {
                    isMeteredActive = true
                    isUserBypassed = false
                    subtitle = "Aktif otomatis pada Data Seluler (ketuk untuk melewati)"
                }
                isMeteredConnection || isSlow -> {
                    isMeteredActive = true
                    isUserBypassed = false
                    subtitle = "Aktif otomatis pada jaringan terbatas / lambat"
                }
                else -> {
                    isMeteredActive = false
                    isUserBypassed = false
                    subtitle = "Tidak aktif pada Wi-Fi"
                }
            }
        }

        _state.value = _state.value.copy(
            isMeteredActive = isMeteredActive,
            isMobileData = isMobileData,
            isUserBypassed = isUserBypassed,
            isConnectionStalled = isStalled,
            downstreamKbps = downstreamKbps,
            meteredSubtitle = subtitle
        )
    }

    fun onLowMemory() {
        _state.value = _state.value.copy(isLowMemoryMode = true)
    }
}
