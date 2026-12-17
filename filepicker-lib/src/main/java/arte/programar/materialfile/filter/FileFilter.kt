package arte.programar.materialfile.filter

import java.io.File
import java.io.Serializable

interface FileFilter : Serializable {
    fun accept(pathname: File): Boolean
}
