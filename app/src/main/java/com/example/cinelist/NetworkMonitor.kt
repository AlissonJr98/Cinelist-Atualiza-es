package com.example.cinelist

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

object NetworkMonitor {

    fun estaOnlineAgora(context: Context): Boolean {
        return runCatching {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return true
            val rede = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(rede) ?: return false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        }.getOrDefault(true)
    }

    @Composable
    fun rememberEstadoOnline(): State<Boolean> {
        val context = LocalContext.current.applicationContext
        val onlineState = remember { mutableStateOf(estaOnlineAgora(context)) }

        DisposableEffect(context) {
            val cm = runCatching {
                context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            }.getOrNull()

            if (cm == null) {
                onDispose {}
            } else {
                val callback = object : ConnectivityManager.NetworkCallback() {
                    override fun onAvailable(network: Network) {
                        onlineState.value = true
                    }

                    override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
                        val temInternet = networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                        onlineState.value = temInternet
                    }

                    override fun onLost(network: Network) {
                        onlineState.value = estaOnlineAgora(context)
                    }
                }

                val registrado = runCatching {
                    cm.registerDefaultNetworkCallback(callback)
                    true
                }.getOrDefault(false)

                onDispose {
                    if (registrado) {
                        runCatching { cm.unregisterNetworkCallback(callback) }
                    }
                }
            }
        }

        return onlineState
    }
}
