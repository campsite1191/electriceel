package com.campsite1191.cove.config.prefs.common

import android.content.Context
import com.campsite1191.cove.util.helpers.Helpers
import com.campsite1191.cove.config.prefs.AppPrefs
import com.campsite1191.cove.config.prefs.AppPrefs.ProfileChangeListener
import com.campsite1191.cove.di.AppPrefsEntryPoint

abstract class DataSaverBase(
    context: Context,
    private val persistImmediately: Boolean,
    private val isProfileData: Boolean,
    key: String?
) : DataChangeBase() {
    constructor(context: Context) : this(context, false)

    constructor(context: Context, persistImmediately: Boolean) : this(context, persistImmediately, false)

    /**
     * @param isProfileData each account has its own values (see AppPrefs.PROFILE_DATA_KEYS)
     */
    constructor(context: Context, persistImmediately: Boolean, isProfileData: Boolean) :
        this(context, persistImmediately, isProfileData, null)

    // An entry point: the saved settings are extended by classes Hilt doesn't make (legacy presenters, models), and
    // the app preferences are a singleton of the app graph.
    private val appPrefs = AppPrefsEntryPoint.from(context)
    private val dataKey = key ?: javaClass.simpleName
    private val values = mutableListOf<Any?>()
    private val persistState = PendingSave(this::persistStateInt)
    private val onProfileChangedListener = object : ProfileChangeListener {
        override fun onProfileChanged() {
            this@DataSaverBase.onProfileChanged()
        }

        override fun persistPendingData() {
            persistState.flush()
        }

        override fun onProfileDataSynced(keys: Set<String>) {
            if (keys.contains(dataKey)) {
                this@DataSaverBase.onProfileChanged()
            }
        }
    }

    private fun interface Converter {
        fun convert(input: String): Any?
    }

    init {
        restoreState()

        if (isProfileData) {
            appPrefs.addListener(onProfileChangedListener)
        }
    }

    protected fun getBoolean(index: Int): Boolean = getBoolean(index, false)

    protected fun getBoolean(index: Int, defaultValue: Boolean): Boolean =
        getValue(index, defaultValue, Helpers::parseBoolean)

    protected fun setBoolean(index: Int, value: Boolean) {
        setValue(index, value)
    }

    protected fun getInt(index: Int): Int = getInt(index, -1)

    protected fun getInt(index: Int, defaultValue: Int): Int = getValue(index, defaultValue, Helpers::parseInt)

    protected fun setInt(index: Int, value: Int) {
        setValue(index, value)
    }

    protected fun getString(index: Int, defaultValue: String?): String? =
        getValue(index, defaultValue, Helpers::parseStr)

    protected fun setString(index: Int, value: String?) {
        setValue(index, value)
    }

    @Suppress("UNCHECKED_CAST")
    private fun <T> getValue(index: Int, defaultValue: T, converter: Converter): T {
        if (index >= values.size || values[index] == null) {
            return defaultValue
        }

        val rawValue = values[index]
        return if (rawValue is String) {
            val value = converter.convert(rawValue)
            values[index] = value
            value as T
        } else {
            rawValue as T
        }
    }

    private fun <T> setValue(index: Int, value: T) {
        checkCapacity(index)
        values[index] = value
        persistState()
    }

    private fun checkCapacity(index: Int) {
        val size = values.size
        if (size <= index) { // fill with nulls
            for (i in size..index) {
                values.add(null)
            }
        }
    }

    private fun restoreState() {
        val data = if (isProfileData) appPrefs.getProfileData(dataKey) else appPrefs.getData(dataKey)

        val split = Helpers.splitData(data)

        if (split != null) {
            values.addAll(split.toList())
        }
    }

    fun persistNow() {
        persistState.post()
    }

    private fun persistState() {
        onDataChange()

        if (persistImmediately) {
            persistState.post()
        } else {
            persistState.postDelayed(10_000)
        }
    }

    private fun persistStateInt() {
        val data = Helpers.mergeData(*values.toTypedArray())

        if (isProfileData) {
            appPrefs.setProfileData(dataKey, data)
        } else {
            appPrefs.setData(dataKey, data)
        }
    }

    /**
     * The account (or the per account switch) has changed, the values are the new account's
     */
    private fun onProfileChanged() {
        // Already the new account: a pending save would put the old values there
        persistState.cancel()
        values.clear()
        restoreState()
        onDataChange()
    }
}
