package arte.programar.materialfile.filter

import java.io.File

open class CompositeFilter(private val mFilters: List<FileFilter>) : FileFilter {

    override fun accept(f: File): Boolean {
        for (filter in mFilters) {
            if (!filter.accept(f)) {
                return false
            }
        }
        return true
    }
}
