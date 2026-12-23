package com.campsite1191.cove.media.googlecommon.common.helpers

import android.content.Context
import com.campsite1191.cove.di.GlobalPreferencesEntryPoint
import com.campsite1191.cove.media.googlecommon.common.converters.FieldNullable
import com.campsite1191.cove.util.helpers.AppInfoHelpers
import com.campsite1191.cove.util.helpers.FileHelpers
import com.campsite1191.cove.util.helpers.PermissionHelpers
import com.campsite1191.cove.util.prefs.GlobalPreferences
import java.io.File
import java.io.InputStream
import java.lang.reflect.Field
import java.lang.reflect.ParameterizedType
import java.lang.reflect.Type

object ReflectionHelper {
    @JvmStatic
    fun getGenericParamType(field: Field): Class<*>? {
        val params = getGenericParams(field)

        if (params != null && params.size == 1) {
            return params[0] as Class<*>
        }

        return null
    }

    @JvmStatic
    fun getGenericParams(field: Field): Array<Type>? {
        val genericFieldType = field.genericType

        if (genericFieldType is ParameterizedType) {
            return genericFieldType.actualTypeArguments
        }

        return null
    }

    @JvmStatic
    fun isAssignableFrom(field: Field, targetType: Class<*>): Boolean = field.type.isAssignableFrom(targetType)

    @JvmStatic
    fun getAllFields(type: Class<*>): List<Field> {
        var clazz = type
        val result = ArrayList(clazz.declaredFields.toList())

        while (clazz.superclass != null) { // null if superclass is object
            clazz = clazz.superclass
            result.addAll(clazz.declaredFields.toList())
        }

        return result
    }

    @JvmStatic
    fun setField(field: Field, obj: Any?, `val`: Any?) {
        try {
            field.set(obj, `val`)
        } catch (e: IllegalAccessException) {
            e.printStackTrace()
        } catch (e: IllegalArgumentException) {
            e.printStackTrace()
        }
    }

    @JvmStatic
    fun dumpDebugInfo(type: Class<*>, content: String?) {
        dumpDebugInfo(type, FileHelpers.toStream(content))
    }

    @JvmStatic
    fun dumpDebugInfo(type: Class<*>, content: InputStream?) {
        // Thread probably has been interrupted. Do skip.
        if (content == null || !GlobalPreferencesEntryPoint.isInitialized()) {
            return
        }

        val context = GlobalPreferencesEntryPoint.context() ?: return
        val fileName = String.format("%s_%s", type.simpleName, AppInfoHelpers.getAppVersionName(context))

        val filesDir: File?

        if (PermissionHelpers.hasStoragePermissions(context)) {
            filesDir = FileHelpers.getBackupDir(context)
        } else {
            filesDir = FileHelpers.getExternalFilesDir(context)
        }

        FileHelpers.deleteByPrefix(filesDir, type.simpleName)
        val destination = File(filesDir, fileName)
        FileHelpers.streamToFile(content, destination)

        // NOTE: Send file from crashlytics is useless. All strings are truncated!
        // FirebaseCrashlytics crashlytics = FirebaseCrashlytics.getInstance();
        // crashlytics.log(fileName + ": " + Helpers.toString(content));
        // crashlytics.recordException(new Exception(fileName));
        // crashlytics.sendUnsentReports();
    }

    @JvmStatic
    fun isNullable(field: Field): Boolean {
        for (annotation in field.annotations) {
            if (annotation is FieldNullable) {
                return true
            }
        }

        return false
    }
}
