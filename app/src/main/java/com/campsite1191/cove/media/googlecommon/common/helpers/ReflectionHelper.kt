package com.campsite1191.cove.media.googlecommon.common.helpers

import android.content.Context
import android.os.Environment
import com.campsite1191.cove.di.GlobalPreferencesEntryPoint
import com.campsite1191.cove.media.googlecommon.common.converters.FieldNullable
import com.campsite1191.cove.util.helpers.AppInfoHelpers
import com.campsite1191.cove.util.helpers.PermissionHelpers
import com.campsite1191.cove.util.prefs.GlobalPreferences
import java.io.File
import java.io.InputStream
import java.lang.reflect.Field
import java.lang.reflect.ParameterizedType
import java.lang.reflect.Type

object ReflectionHelper {
        fun getGenericParamType(field: Field): Class<*>? {
        val params = getGenericParams(field)

        if (params != null && params.size == 1) {
            return params[0] as Class<*>
        }

        return null
    }

        fun getGenericParams(field: Field): Array<Type>? {
        val genericFieldType = field.genericType

        if (genericFieldType is ParameterizedType) {
            return genericFieldType.actualTypeArguments
        }

        return null
    }

        fun isAssignableFrom(field: Field, targetType: Class<*>): Boolean = field.type.isAssignableFrom(targetType)

        fun getAllFields(type: Class<*>): List<Field> {
        var clazz = type
        val result = ArrayList(clazz.declaredFields.toList())

        while (clazz.superclass != null) { // null if superclass is object
            clazz = clazz.superclass
            result.addAll(clazz.declaredFields.toList())
        }

        return result
    }

        fun setField(field: Field, obj: Any?, `val`: Any?) {
        try {
            field.set(obj, `val`)
        } catch (e: IllegalAccessException) {
            e.printStackTrace()
        } catch (e: IllegalArgumentException) {
            e.printStackTrace()
        }
    }

        fun dumpDebugInfo(type: Class<*>, content: String?) {
        dumpDebugInfo(type, content?.byteInputStream())
    }

        fun dumpDebugInfo(type: Class<*>, content: InputStream?) {
        // Thread probably has been interrupted. Do skip.
        if (content == null || !GlobalPreferencesEntryPoint.isInitialized()) {
            return
        }

        val context = GlobalPreferencesEntryPoint.context() ?: return
        val fileName = String.format("%s_%s", type.simpleName, AppInfoHelpers.getAppVersionName(context))

        val filesDir = if (PermissionHelpers.hasStoragePermissions(context)) {
            File(Environment.getExternalStorageDirectory(), "data/${context.packageName}")
        } else {
            context.getExternalFilesDir(null)?.takeIf { it.canWrite() }
                ?: Environment.getExternalStorageDirectory().takeIf { it.canWrite() }?.let { File(it, "files").also { dir -> dir.mkdirs() } }
        } ?: return

        filesDir.walkTopDown()
            .filter { it.isFile && it.name.startsWith(type.simpleName) }
            .forEach { it.delete() }
        val destination = File(filesDir, fileName)
        destination.parentFile?.mkdirs()
        destination.outputStream().use { output -> content.copyTo(output) }

        // NOTE: Send file from crashlytics is useless. All strings are truncated!
        // FirebaseCrashlytics crashlytics = FirebaseCrashlytics.getInstance();
        // crashlytics.log(fileName + ": " + Helpers.toString(content));
        // crashlytics.recordException(new Exception(fileName));
        // crashlytics.sendUnsentReports();
    }

        fun isNullable(field: Field): Boolean {
        for (annotation in field.annotations) {
            if (annotation is FieldNullable) {
                return true
            }
        }

        return false
    }
}
