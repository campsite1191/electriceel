package arte.programar.materialfile.filter

import java.io.File
import java.util.regex.Pattern

open class PatternFilter(
    private val mPattern: Pattern,
    private val mDirectoriesFilter: Boolean
) : FileFilter {

    override fun accept(f: File): Boolean {
        return f.isDirectory && !mDirectoriesFilter || mPattern.matcher(f.name).matches()
    }
}
