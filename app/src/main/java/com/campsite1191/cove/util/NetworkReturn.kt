package com.campsite1191.cove.util

import android.content.Context
import android.net.ConnectivityManager
import android.net.ConnectivityManager.NetworkCallback
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Handler
import android.os.Looper
import androidx.annotation.NonNull

/**
 * Tells its listeners, on the main thread, that the network came back: the device has a default network again after it had none
 * (or another one), or the one it has passed Android's check that it reaches the internet. For the images that failed without one,
 * e.g. on a TV just woken up, before its Wi-Fi is up: they're loaded again then.<br></br>
 * The network of the moment the first listener is added is no return: a load that failed with it waits for the next one, so a
 * load that fails for another reason isn't tried again and again.<br></br>
 * Registered with the system while it has listeners only. Used on the main thread only.
 */
class NetworkReturn private constructor() {
    fun interface Listener {
        fun onNetworkReturned()
    }

    /**
     * On the system's thread: the changes go to the main one, in their order
     */
    private class Callback : NetworkCallback() {
        /**
         * Before Android 8 not always followed by the capabilities
         */
        override fun onAvailable(network: Network) {
            handler.post { NetworkReturn.onAvailable(this, network) }
        }

        override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
            val isValidated = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
            handler.post { NetworkReturn.onChanged(this, network, isValidated) }
        }

        override fun onLost(network: Network) {
            handler.post { NetworkReturn.onLost(this, network) }
        }
    }

    companion object {
        private val handler = Handler.createAsync(Looper.getMainLooper())
        private val listeners: MutableList<Listener> = ArrayList()
        private var connectivityManager: ConnectivityManager? = null
        private var networkCallback: Callback? = null

        // The default network as last known (null: none), and whether it reaches the internet
        private var currentNetwork: Network? = null
        private var networkValidated = false

        /**
         * Told on every return till removed
         */
        fun addListener(context: Context, listener: Listener) {
            if (listeners.contains(listener)) {
                return
            }

            listeners.add(listener)

            if (networkCallback == null) {
                register(context)
            }
        }

        fun removeListener(listener: Listener) {
            listeners.remove(listener)

            if (listeners.isEmpty()) {
                unregister()
            }
        }

        private fun register(context: Context) {
            val manager = context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager

            if (manager == null) {
                return
            }

            val callback = Callback()

            try {
                // The network of now, which the callback reports first: no return
                val network = manager.activeNetwork
                val capabilities = if (network != null) manager.getNetworkCapabilities(network) else null
                currentNetwork = if (capabilities != null) network else null
                networkValidated = capabilities != null && capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
                manager.registerDefaultNetworkCallback(callback)
            } catch (e: RuntimeException) { // e.g. a SecurityException of a vendor's build: no retries, as before
                e.printStackTrace()
                return
            }

            connectivityManager = manager
            networkCallback = callback
        }

        private fun unregister() {
            val callback = networkCallback ?: return

            try {
                connectivityManager?.unregisterNetworkCallback(callback)
            } catch (e: RuntimeException) { // e.g. not registered any more
                e.printStackTrace()
            }

            connectivityManager = null
            networkCallback = null
            currentNetwork = null
            networkValidated = false
        }

        private fun onAvailable(callback: Callback, network: Network) {
            if (callback !== networkCallback) { // posted before it was unregistered
                return
            }

            if (network != currentNetwork) {
                currentNetwork = network
                networkValidated = false
                notifyListeners()
            }
        }

        private fun onChanged(callback: Callback, network: Network, isValidated: Boolean) {
            if (callback !== networkCallback) {
                return
            }

            val isReturn = network != currentNetwork || (isValidated && !networkValidated)
            currentNetwork = network
            networkValidated = isValidated

            if (isReturn) {
                notifyListeners()
            }
        }

        private fun onLost(callback: Callback, network: Network) {
            if (callback !== networkCallback) {
                return
            }

            if (network == currentNetwork) {
                currentNetwork = null
                networkValidated = false
            }
        }

        private fun notifyListeners() {
            // A copy: a listener may remove itself
            for (listener in ArrayList(listeners)) {
                listener.onNetworkReturned()
            }
        }
    }
}
