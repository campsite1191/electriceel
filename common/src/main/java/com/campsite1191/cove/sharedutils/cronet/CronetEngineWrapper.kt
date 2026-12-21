package com.campsite1191.cove.sharedutils.cronet

import android.content.Context
import android.util.Log
import androidx.annotation.IntDef
import java.lang.reflect.Field
import java.util.ArrayList
import java.util.Collections
import java.util.regex.Pattern
import org.chromium.net.CronetEngine
import org.chromium.net.CronetProvider

/**
 * A wrapper class for a [CronetEngine].
 */
class CronetEngineWrapper {
    private val cronetEngine: CronetEngine?
    private val cronetEngineSource: Int

    companion object {
        private const val TAG = "CronetEngineWrapper"
        /**
         * Natively bundled Cronet implementation.
         */
        const val SOURCE_NATIVE = 0
        /**
         * Cronet implementation from GMSCore.
         */
        const val SOURCE_GMS = 1
        /**
         * Other (unknown) Cronet implementation.
         */
        const val SOURCE_UNKNOWN = 2
        /**
         * User-provided Cronet engine.
         */
        const val SOURCE_USER_PROVIDED = 3
        /**
         * No Cronet implementation available. Fallback Http provider is used if possible.
         */
        const val SOURCE_UNAVAILABLE = 4
    }

    /**
     * Creates a wrapper for a [CronetEngine] which automatically selects the most suitable
     * [CronetProvider]. Sets wrapper to prefer natively bundled Cronet over GMSCore Cronet
     * if both are available.
     *
     * @param context A context.
     */
    constructor(context: Context?) : this(context, false)

    /**
     * Creates a wrapper for a [CronetEngine] which automatically selects the most suitable
     * [CronetProvider] based on user preference.
     *
     * @param context A context.
     * @param preferGMSCoreCronet Whether Cronet from GMSCore should be preferred over natively
     * bundled Cronet if both are available.
     */
    constructor(context: Context?, preferGMSCoreCronet: Boolean) {
        var cronetEngine: CronetEngine? = null
        var cronetEngineSource = SOURCE_UNAVAILABLE
        val cronetProviders = ArrayList<CronetProvider>(CronetProvider.getAllProviders(context))
        // Remove disabled and fallback Cronet providers from list
        for (i in cronetProviders.size - 1 downTo 0) {
            if (!cronetProviders[i].isEnabled()
                || CronetProvider.PROVIDER_NAME_FALLBACK == cronetProviders[i].getName()
            ) {
                cronetProviders.removeAt(i)
            }
        }
        // Sort remaining providers by type and version.
        val providerComparator = CronetProviderComparator(preferGMSCoreCronet)
        Collections.sort(cronetProviders, providerComparator)
        var i = 0
        while (i < cronetProviders.size && cronetEngine == null) {
            val providerName = cronetProviders[i].getName()
            try {
                // MODIFIED: enable Quic
                //cronetEngine = cronetProviders.get(i).createBuilder().build();
                cronetEngine = cronetProviders[i].createBuilder()
                    .enableQuic(true)
                    .enableHttp2(true)
                    .enableBrotli(true)
                    .build()
                cronetEngineSource = if (providerComparator.isNativeProvider(providerName)) {
                    SOURCE_NATIVE
                } else if (providerComparator.isGMSCoreProvider(providerName)) {
                    SOURCE_GMS
                } else {
                    SOURCE_UNKNOWN
                }
                Log.d(TAG, "CronetEngine built using $providerName")
            } catch (e: SecurityException) {
                Log.w(TAG, "Failed to build CronetEngine. Please check if current process has " +
                    "android.permission.ACCESS_NETWORK_STATE.")
            } catch (e: UnsatisfiedLinkError) {
                Log.w(TAG, "Failed to link Cronet binaries. Please check if native Cronet binaries are " +
                    "bundled into your app.")
            }
            i++
        }
        if (cronetEngine == null) {
            Log.w(TAG, "Cronet not available. Using fallback provider.")
        }
        this.cronetEngine = cronetEngine
        this.cronetEngineSource = cronetEngineSource
    }

    /**
     * Creates a wrapper for an existing CronetEngine.
     *
     * @param cronetEngine An existing CronetEngine.
     */
    constructor(cronetEngine: CronetEngine?) {
        this.cronetEngine = cronetEngine
        this.cronetEngineSource = SOURCE_USER_PROVIDED
    }

    /**
     * Returns the source of the wrapped [CronetEngine].
     *
     * @return A [CronetEngineSource] value.
     */
    @CronetEngineSource
    fun getCronetEngineSource(): Int {
        return cronetEngineSource
    }

    /**
     * Returns the wrapped [CronetEngine].
     *
     * @return The CronetEngine, or null if no CronetEngine is available.
     */
    fun getCronetEngine(): CronetEngine? {
        return cronetEngine
    }

    /**
     * Source of [CronetEngine]. One of [SOURCE_NATIVE], [SOURCE_GMS], [SOURCE_UNKNOWN],
     * [SOURCE_USER_PROVIDED] or [SOURCE_UNAVAILABLE].
     */
    @MustBeDocumented
    @Retention(AnnotationRetention.SOURCE)
    @IntDef(
        CronetEngineWrapper.SOURCE_NATIVE,
        CronetEngineWrapper.SOURCE_GMS,
        CronetEngineWrapper.SOURCE_UNKNOWN,
        CronetEngineWrapper.SOURCE_USER_PROVIDED,
        CronetEngineWrapper.SOURCE_UNAVAILABLE
    )
    annotation class CronetEngineSource

    private class CronetProviderComparator(
        private val preferGMSCoreCronet: Boolean
    ) : Comparator<CronetProvider> {
        private val gmsCoreCronetName: String?

        init {
            // GMSCore CronetProvider classes are only available in some configurations.
            // Thus, we use reflection to copy static name.
            var gmsCoreVersionString: String? = null
            try {
                val cronetProviderInstallerClass =
                    Class.forName("com.google.android.gms.net.CronetProviderInstaller")
                val providerNameField: Field = cronetProviderInstallerClass.getDeclaredField("PROVIDER_NAME")
                gmsCoreVersionString = providerNameField.get(null) as String?
            } catch (e: ClassNotFoundException) {
                // GMSCore CronetProvider not available.
            } catch (e: NoSuchFieldException) {
                // GMSCore CronetProvider not available.
            } catch (e: IllegalAccessException) {
                // GMSCore CronetProvider not available.
            }
            gmsCoreCronetName = gmsCoreVersionString
        }

        override fun compare(providerLeft: CronetProvider, providerRight: CronetProvider): Int {
            val typePreferenceLeft = evaluateCronetProviderType(providerLeft.getName())
            val typePreferenceRight = evaluateCronetProviderType(providerRight.getName())
            if (typePreferenceLeft != typePreferenceRight) {
                return typePreferenceLeft - typePreferenceRight
            }
            return -compareVersionStrings(providerLeft.getVersion(), providerRight.getVersion())
        }

        fun isNativeProvider(providerName: String?): Boolean {
            return CronetProvider.PROVIDER_NAME_APP_PACKAGED == providerName
        }

        fun isGMSCoreProvider(providerName: String?): Boolean {
            return gmsCoreCronetName != null && gmsCoreCronetName == providerName
        }

        /**
         * Convert Cronet provider name into a sortable preference value.
         * Smaller values are preferred.
         */
        private fun evaluateCronetProviderType(providerName: String?): Int {
            if (isNativeProvider(providerName)) {
                return 1
            }
            if (isGMSCoreProvider(providerName)) {
                return if (preferGMSCoreCronet) 0 else 2
            }
            // Unknown provider type.
            return -1
        }

        companion object {
            /**
             * Compares version strings of format "12.123.35.23".
             */
            @JvmStatic
            private fun compareVersionStrings(versionLeft: String?, versionRight: String?): Int {
                if (versionLeft == null || versionRight == null) {
                    return 0
                }
                val versionStringsLeft = Pattern.compile("\\.").split(versionLeft, -1)
                val versionStringsRight = Pattern.compile("\\.").split(versionRight, -1)
                val minLength = minOf(versionStringsLeft.size, versionStringsRight.size)
                for (i in 0 until minLength) {
                    if (versionStringsLeft[i] != versionStringsRight[i]) {
                        try {
                            val versionIntLeft = Integer.parseInt(versionStringsLeft[i])
                            val versionIntRight = Integer.parseInt(versionStringsRight[i])
                            return versionIntLeft - versionIntRight
                        } catch (e: NumberFormatException) {
                            return 0
                        }
                    }
                }
                return 0
            }
        }
    }
}
