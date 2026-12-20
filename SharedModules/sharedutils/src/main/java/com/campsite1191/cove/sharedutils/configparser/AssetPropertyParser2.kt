package com.campsite1191.cove.sharedutils.configparser

import android.content.Context
import android.util.Log
import com.campsite1191.cove.sharedutils.helpers.AssetHelper
import java.io.IOException
import java.io.InputStream
import java.util.Properties
import java.util.regex.Pattern

open class AssetPropertyParser2(
    private val mContext: Context?,
    private val mAssetStream: InputStream?
) : ConfigParser {
    private var mProperties: Properties? = null

    constructor(context: Context?, vararg assetName: String) : this(
        context,
        AssetHelper.getAssetMerged(context!!, assetName.asList())
    )

    init {
        initProperties()
    }

    private fun initProperties() {
        if (mProperties != null) {
            return
        }
        try {
            val properties = Properties()
            mProperties = properties
            properties.load(mAssetStream)
        } catch (ex: IOException) {
            Log.e(TAG, ex.message ?: "null")
            throw RuntimeException(ex)
        }
    }

    override fun get(key: String?): String? {
        val properties = mProperties ?: return null

        val value = properties.getProperty(key)

        if (value == null) {
            Log.e(TAG, "$key not found")
        }

        return value
    }

    override fun getBoolean(key: String?): Boolean {
        val value = get(key)
        return value != null && value.toBoolean()
    }

    override fun getArray(key: String?): Array<String>? {
        val properties = mProperties ?: return null

        val names = properties.stringPropertyNames()

        val valArr = ArrayList<String>()

        for (name in names) {
            if (key != null && name.startsWith(key) &&
                name != key // only partial match for arrays
            ) {
                valArr.add(properties.getProperty(name))
            }
        }

        if (valArr.size != 0) {
            return valArr.toTypedArray()
        }

        val arrProp = properties.getProperty(key)

        if (arrProp == null) {
            Log.e(TAG, "$key not found")
            return null
        }

        return Pattern.compile(ARRAY_DELIM_REGEX).split(arrProp)
    }

    companion object {
        private val TAG = AssetPropertyParser2::class.java.simpleName
        private const val ARRAY_DELIM_REGEX = " +"
    }
}
