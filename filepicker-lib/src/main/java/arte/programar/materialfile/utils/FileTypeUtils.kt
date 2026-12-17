package arte.programar.materialfile.utils

import android.webkit.MimeTypeMap
import java.io.File
import java.io.UnsupportedEncodingException
import java.net.URLEncoder
import arte.programar.materialfile.R

open class FileTypeUtils {

    companion object {
        private val fileTypeExtensions = HashMap<String, FileType>()

        init {
            for (fileType in FileType.values()) {
                for (extension in fileType.extensions) {
                    fileTypeExtensions[extension] = fileType
                }
            }
        }

        @JvmStatic
        fun getFileType(file: File): FileType {
            if (file.isDirectory) {
                return FileType.DIRECTORY
            }

            val fileType = fileTypeExtensions[getExtension(file.name)]
            if (fileType != null) {
                return fileType
            }

            return FileType.FILE
        }

        private fun getExtension(fileName: String): String {
            val encoded = try {
                URLEncoder.encode(fileName, "UTF-8").replace("+", "%20")
            } catch (e: UnsupportedEncodingException) {
                fileName
            }
            return MimeTypeMap.getFileExtensionFromUrl(encoded).lowercase()
        }
    }

    enum class FileType(
        val icon: Int,
        val description: Int,
        vararg extensions: String
    ) {
        DIRECTORY(R.drawable.ic_app_directory, R.string.type_directory),
        FILE(R.drawable.ic_app_file, R.string.type_document),

        APK(R.drawable.ic_app_apk, R.string.type_apk, "apk"),
        CERTIFICATE(R.drawable.ic_app_certificate, R.string.type_certificate, "cer", "der", "pfx", "p12", "arm", "pem"),
        COMPRESS(R.drawable.ic_app_compress, R.string.type_archive, "cab", "7z", "alz", "arj", "bzip2", "bz2", "dmg", "gzip", "gz", "jar", "lz", "lzip", "lzma", "zip", "rar", "tar", "tgz"),
        WORD(R.drawable.ic_app_document, R.string.type_word, "doc", "docm", "docx", "dot", "mcw", "rtf", "pages", "odt", "ott"),
        DRAWING(R.drawable.ic_app_drawing, R.string.type_drawing, "ai", "cdr", "dfx", "eps", "svg", "stl", "wmf", "emf", "art", "xar"),
        JSON(R.drawable.ic_app_json, R.string.type_json, "json"),
        IMAGE(R.drawable.ic_app_image, R.string.type_image, "bmp", "gif", "ico", "jpeg", "jpg", "pcx", "png", "psd", "tga", "tiff", "tif", "xcf"),
        MUSIC(R.drawable.ic_app_music, R.string.type_music, "aiff", "aif", "wav", "flac", "m4a", "wma", "amr", "mp2", "mp3", "wma", "aac", "mid", "m3u"),
        PDF(R.drawable.ic_app_pdf, R.string.type_pdf, "pdf"),
        PRESENTATION(R.drawable.ic_app_presentation, R.string.type_power_point, "pptx", "keynote", "ppt", "pps", "pot", "odp", "otp"),
        SPREADSHEET(R.drawable.ic_app_spreadsheet, R.string.type_excel, "xls", "xlk", "xlsb", "xlsm", "xlsx", "xlr", "xltm", "xlw", "numbers", "ods", "ots"),
        VIDEO(R.drawable.ic_app_video, R.string.type_video, "avi", "mov", "wmv", "mkv", "3gp", "f4v", "flv", "mp4", "mpeg", "webm");

        private val extensionsArray: Array<String> = arrayOf(*extensions)

        val extensions: Array<String>
            get() = extensionsArray
    }
}
