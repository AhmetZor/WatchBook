package com.example.watchbook.utils

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

@Singleton
class NetworkMonitor @Inject constructor(
    @param:ApplicationContext private val context: Context
) {
	private val connectivityManager: ConnectivityManager =
		context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

	private val _isOnline = MutableStateFlow(checkIsOnline())
	val isOnline: StateFlow<Boolean> = _isOnline

	private val callback = object : ConnectivityManager.NetworkCallback() {
		override fun onAvailable(network: Network) {
			_isOnline.value = checkIsOnline()
		}

		override fun onLost(network: Network) {
			_isOnline.value = checkIsOnline()
		}
	}

	init {
		// Register for default network changes
		try {
			connectivityManager.registerDefaultNetworkCallback(callback)
		} catch (_: Exception) {
			// In rare cases on specific OEM devices this can throw; fall back to polling via initial state only
		}
	}

	private fun checkIsOnline(): Boolean {
		val network = connectivityManager.activeNetwork ?: return false
		val caps = connectivityManager.getNetworkCapabilities(network) ?: return false
		return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
			caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
	}
}












