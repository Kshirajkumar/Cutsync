package com.example.core

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities

enum class NetworkCondition {
    NORMAL,
    SLOW,
    OFFLINE,
}

object NetworkMonitor {

    @androidx.annotation.VisibleForTesting
    internal var forceOnlineForTests: Boolean? = null

    @androidx.annotation.VisibleForTesting
    internal var forceFastNetworkForTests: Boolean? = null

    fun isOnline(context: Context): Boolean {
        forceOnlineForTests?.let { return it }
        return try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return true
            val activeNetwork = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(activeNetwork) ?: return false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        } catch (_: Exception) {
            true
        }
    }

    fun isUnmeteredOrFast(context: Context): Boolean {
        forceFastNetworkForTests?.let { return it }
        return try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return true
            val activeNetwork = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(activeNetwork) ?: return false
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) ||
                caps.linkDownstreamBandwidthKbps >= 5_000
        } catch (_: Exception) {
            true
        }
    }
}
