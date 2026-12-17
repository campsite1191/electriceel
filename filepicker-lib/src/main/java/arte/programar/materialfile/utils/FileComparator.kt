package arte.programar.materialfile.utils

import java.io.File

open class FileComparator : Comparator<File> {
    override fun compare(f1: File, f2: File): Int {
        if (f1 === f2) {
            return 0
        }
        if (f1.isDirectory && f2.isFile) {
            // Show directories above files
            return -1
        }
        if (f1.isFile && f2.isDirectory) {
            // Show files below directories
            return 1
        }
        // Sort the directories alphabetically
        return f1.name.compareTo(f2.name, ignoreCase = true)
    }
}
