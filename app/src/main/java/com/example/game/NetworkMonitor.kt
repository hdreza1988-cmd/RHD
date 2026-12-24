package com.example.game

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

class NetworkMonitor(context: Context) {
    private val connectivityManager: ConnectivityManager? =
        runCatching { context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager }
            .getOrNull()

    private val _isOnline = MutableStateFlow(checkCapabilitiesOnline())
    val isOnline: StateFlow<Boolean> = _isOnline.asStateFlow()

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            _isOnline.value = checkCapabilitiesOnline()
        }

        override fun onLost(network: Network) {
            _isOnline.value = checkCapabilitiesOnline()
        }

        override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
            val hasInternet = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            val validated = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
            _isOnline.value = hasInternet && validated
        }
    }

    init {
        val cm = connectivityManager
        if (cm != null) {
            runCatching {
                val request = NetworkRequest.Builder()
                    .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                    .build()
                cm.registerNetworkCallback(request, networkCallback)
            }
        }
    }

    fun checkCapabilitiesOnline(): Boolean {
        val cm = connectivityManager ?: return false
        return runCatching {
            val active = cm.activeNetwork ?: return@runCatching false
            val caps = cm.getNetworkCapabilities(active) ?: return@runCatching false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        }.getOrDefault(false)
    }

    /**
     * Performs a real connectivity verification: checks Android validated network capabilities
     * first, then verifies live HTTPS reachability on Dispatchers.IO so captive/dead Wi-Fi
     * networks fail accurately.
     */
    suspend fun verifyInternetReachable(): Boolean = withContext(Dispatchers.IO) {
        if (!checkCapabilitiesOnline()) {
            _isOnline.value = false
            return@withContext false
        }
        val reachable = runCatching {
            val url = URL("https://clients3.google.com/generate_204")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 4000
                readTimeout = 4000
                requestMethod = "HEAD"
                useCaches = false
                instanceFollowRedirects = false
            }
            try {
                val code = conn.responseCode
                code in 200..399
            } finally {
                conn.disconnect()
            }
        }.getOrDefault(false)

        _isOnline.value = reachable
        reachable
    }

    fun release() {
        runCatching { connectivityManager?.unregisterNetworkCallback(networkCallback) }
    }
}
