package arte.programar.materialfile.filter

import java.io.File

open class HiddenFilter : FileFilter {

    override fun accept(f: File): Boolean = !f.isHidden
}
