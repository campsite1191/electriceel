package com.campsite1191.cove.smartyoutubetv2.common.misc

import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

class ZipHelper2 {
    companion object {
        @JvmStatic
        fun zipDirectory(sourceDir: File, zipFile: File) {
            try {
                val zos = ZipOutputStream(FileOutputStream(zipFile))
                zipFileRecursive(zos, sourceDir, sourceDir.name + "/")
                zos.close()
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

        @Throws(Exception::class)
        private fun zipFileRecursive(zos: ZipOutputStream, file: File, base: String) {
            if (file.isDirectory) {
                val children = file.listFiles()
                if (children != null) {
                    for (child in children) {
                        zipFileRecursive(zos, child, base + child.name + "/")
                    }
                }
            } else {
                val fis = FileInputStream(file)
                zos.putNextEntry(ZipEntry(base.substring(0, base.length - 1))) // strip "/" at the end to mark as file
                val buf = ByteArray(8192)
                var len = fis.read(buf)
                while (len > 0) {
                    zos.write(buf, 0, len)
                    len = fis.read(buf)
                }
                fis.close()
                zos.closeEntry()
            }
        }

        @JvmStatic
        fun unzip(zipFile: File, targetRoot: File) {
            try {
                val zis = ZipInputStream(FileInputStream(zipFile))
                val canonicalRoot = targetRoot.canonicalPath + File.separator
                val buffer = ByteArray(8192)

                while (true) {
                    val entry = zis.nextEntry ?: break
                    val out = File(targetRoot, entry.name)

                    val canonicalOut = out.canonicalPath

                    // Zip Slip protection
                    if (!canonicalOut.startsWith(canonicalRoot)) {
                        throw IOException("Blocked Zip Slip entry: " + entry.name)
                    }

                    if (entry.isDirectory) {
                        out.mkdirs()
                    } else {
                        out.getParentFile().mkdirs()
                        val fos = FileOutputStream(out)
                        var len = zis.read(buffer)
                        while (len > 0) {
                            fos.write(buffer, 0, len)
                            len = zis.read(buffer)
                        }
                        fos.close()
                    }
                    zis.closeEntry()
                }
                zis.close()
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

        @JvmStatic
        fun hasRootDir(zipFile: File, rootDir: String): Boolean {
            var result = false

            try {
                val zis = ZipInputStream(FileInputStream(zipFile))
                val prefix = "$rootDir/"

                while (true) {
                    val entry = zis.nextEntry ?: break
                    if (entry.name.startsWith(prefix)) {
                        zis.closeEntry()
                        result = true
                        break
                    }
                    zis.closeEntry()
                }
                zis.close()
            } catch (e: Exception) {
                e.printStackTrace()
            }

            return result
        }
    }
}
