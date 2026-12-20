package com.campsite1191.cove.smartyoutubetv2.common.utils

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
        override fun onAvailable(@NonNull network: Network) {
            sHandler.post { NetworkReturn.onAvailable(this, network) }
        }

        override fun onCapabilitiesChanged(@NonNull network: Network, @NonNull capabilities: NetworkCapabilities) {
            val isValidated = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
            sHandler.post { NetworkReturn.onChanged(this, network, isValidated) }
        }

        override fun onLost(@NonNull network: Network) {
            sHandler.post { NetworkReturn.onLost(this, network) }
        }
    }

    companion object {
        private val sHandler = Handler(Looper.getMainLooper())
        private val sListeners: MutableList<Listener> = ArrayList()
        private var sManager: ConnectivityManager? = null
        private var sCallback: Callback? = null
        // The default network as last known (null: none), and whether it reaches the internet
        private var sNetwork: Network? = null
        private var sIsValidated = false

        /**
         * Told on every return till removed
         */
        @JvmStatic
        fun addListener(context: Context, listener: Listener) {
            if (sListeners.contains(listener)) {
                return
            }

            sListeners.add(listener)

            if (sCallback == null) {
                register(context)
            }
        }

        @JvmStatic
        fun removeListener(listener: Listener) {
            sListeners.remove(listener)

            if (sListeners.isEmpty()) {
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
                sNetwork = if (capabilities != null) network else null
                sIsValidated = capabilities != null && capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
                manager.registerDefaultNetworkCallback(callback)
            } catch (e: RuntimeException) { // e.g. a SecurityException of a vendor's build: no retries, as before
                e.printStackTrace()
                return
            }

            sManager = manager
            sCallback = callback
        }

        private fun unregister() {
            val callback = sCallback ?: return

            try {
                sManager?.unregisterNetworkCallback(callback)
            } catch (e: RuntimeException) { // e.g. not registered any more
                e.printStackTrace()
            }

            sManager = null
            sCallback = null
            sNetwork = null
            sIsValidated = false
        }

        private fun onAvailable(callback: Callback, network: Network) {
            if (callback !== sCallback) { // posted before it was unregistered
                return
            }

            if (network != sNetwork) {
                sNetwork = network
                sIsValidated = false
                notifyListeners()
            }
        }

        private fun onChanged(callback: Callback, network: Network, isValidated: Boolean) {
            if (callback !== sCallback) {
                return
            }

            val isReturn = network != sNetwork || (isValidated && !sIsValidated)
            sNetwork = network
            sIsValidated = isValidated

            if (isReturn) {
                notifyListeners()
            }
        }

        private fun onLost(callback: Callback, network: Network) {
            if (callback !== sCallback) {
                return
            }

            if (network == sNetwork) {
                sNetwork = null
                sIsValidated = false
            }
        }

        private fun notifyListeners() {
            // A copy: a listener may remove itself
            for (listener in ArrayList(sListeners)) {
                listener.onNetworkReturned()
            }
        }
    }
}
