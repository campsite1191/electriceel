package arte.programar.materialfile.utils

import android.content.Context
import android.util.Log
import androidx.annotation.Nullable
import androidx.core.content.ContextCompat
import java.io.File
import java.util.Locale
import arte.programar.materialfile.filter.FileFilter

open class FileUtils {

    companion object {
        const val FILE_PATH_SEPARATOR = "/"

        @JvmStatic
        fun getFileList(directory: File, filter: FileFilter?): List<File> {
            val files = directory.listFiles { file -> filter?.accept(file) ?: true }

            if (files == null) {
                return ArrayList()
            }

            return files.sortedWith(FileComparator())
        }

        @Nullable
        @JvmStatic
        fun getParentOrNull(file: File): File? {
            if (file.parent == null) {
                return null
            }
            return file.parentFile
        }

        @JvmStatic
        fun isParent(maybeChild: File, possibleParent: File): Boolean {
            if (!possibleParent.exists() || !possibleParent.isDirectory) {
                return false
            }

            var child: File? = maybeChild
            while (child != null) {
                if (child == possibleParent) {
                    return true
                }
                child = child.parentFile
            }

            return false
        }

        @Nullable
        @JvmStatic
        fun getFile(context: Context, path: String?): File? {
            val filesDir = ContextCompat.getExternalFilesDirs(context, null)[0]

            if (filesDir == null) { // storage device is unavailable
                return null
            }

            val npath = path ?: ""
            var absolutePath = filesDir.path
            if (absolutePath.contains("/Android/data")) {
                val index = absolutePath.indexOf("/Android/data")
                val storage = absolutePath.substring(0, index) +
                    (if (npath.isNotEmpty()) FILE_PATH_SEPARATOR else "")
                absolutePath = String.format(Locale.getDefault(), "%s%s", storage, npath)
            }

            Log.d("TAG", absolutePath)
            return File(absolutePath)
        }
    }
}
