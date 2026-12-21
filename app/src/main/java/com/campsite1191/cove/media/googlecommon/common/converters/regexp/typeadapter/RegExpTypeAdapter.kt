package com.campsite1191.cove.media.googlecommon.common.converters.regexp.typeadapter

import android.util.Log
import com.jayway.jsonpath.PathNotFoundException
import com.campsite1191.cove.media.googlecommon.common.converters.regexp.RegExp
import com.campsite1191.cove.media.googlecommon.common.helpers.ReflectionHelper
import com.campsite1191.cove.sharedutils.helpers.Helpers
import java.io.InputStream
import java.lang.reflect.Field
import java.lang.reflect.Type
import java.util.regex.Pattern

class RegExpTypeAdapter<T> {
    private val mType: Class<*>

    constructor(type: Class<*>) {
        mType = type
    }

    constructor(type: Type) {
        mType = type as Class<*>
    }

    private fun getGenericType(): Class<*> = mType

    @Suppress("UNCHECKED_CAST")
    fun read(input: InputStream): T {
        // Can't use Scanner(is) here. Because pattern should be matched multiple times.
        val regExpContent = Helpers.toString(input)

        return readType(getGenericType(), regExpContent) as T
    }

    private fun readType(type: Class<*>?, regExpContent: String?): Any? {
        if (type == null || regExpContent == null) {
            return null
        }

        var obj: Any? = null
        var done = false
        var unset = false

        try {
            val constructor = type.getConstructor()
            obj = constructor.newInstance()

            val fields = ReflectionHelper.getAllFields(type)

            for (field in fields) {
                field.isAccessible = true
                val regExp = getRegExp(field) ?: continue

                var regExpVal: String? = null

                for (path in regExp) {
                    try {
                        val pattern = Pattern.compile(path)
                        val matcher = pattern.matcher(regExpContent)

                        if (matcher.find()) {
                            regExpVal = if (matcher.groupCount() >= 1) matcher.group(1) else matcher.group(0) // all match
                        }

                        // Match found
                        if (regExpVal != null) {
                            break
                        }
                    } catch (e: PathNotFoundException) {
                        Log.e(TAG, "${type.simpleName}: ${e.message}")
                    }
                }

                if (regExpVal == null && !ReflectionHelper.isNullable(field)) {
                    unset = true // at least one required field is unset
                    continue
                }

                field.set(obj, regExpVal)

                done = true // at least one field is set
            }
        } catch (e: Exception) {
            unset = true // at least one field is unset
            e.printStackTrace()
        }

        if (unset) {
            ReflectionHelper.dumpDebugInfo(type, regExpContent)
        }

        return if (done) obj else null
    }

    private fun getRegExp(type: Class<*>): Array<out String>? {
        return getRegExp(type.annotations)
    }

    private fun getRegExp(field: Field): Array<out String>? {
        return getRegExp(field.annotations)
    }

    private fun getRegExp(annotations: Array<out Annotation>): Array<out String>? {
        for (annotation in annotations) {
            if (annotation is RegExp) {
                return annotation.value
            }
        }

        return null
    }

    companion object {
        private val TAG = RegExpTypeAdapter::class.java.simpleName
    }
}
