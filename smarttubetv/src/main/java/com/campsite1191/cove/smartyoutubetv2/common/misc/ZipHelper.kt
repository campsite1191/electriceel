package com.campsite1191.cove.smartyoutubetv2.common.misc

import com.campsite1191.cove.sharedutils.helpers.Helpers

import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

class ZipHelper {
    companion object {
        @JvmStatic
        fun zipFolder(sourceFolder: File, zipFile: File, backupPatterns: Array<String>): Boolean {
            return try {
                ZipOutputStream(BufferedOutputStream(FileOutputStream(zipFile))).use { zipOut ->
                    zipFolderRecursive(sourceFolder, sourceFolder, zipOut, backupPatterns)
                    true
                }
            } catch (e: IOException) {
                e.printStackTrace()
                false
            }
        }

        @Throws(IOException::class)
        private fun zipFolderRecursive(rootFolder: File, currentFile: File, zipOut: ZipOutputStream, backupPatterns: Array<String>) {
            val entryName = rootFolder.toURI().relativize(currentFile.toURI()).path

            if (currentFile.isDirectory) {
                if (entryName.isNotEmpty()) {
                    zipOut.putNextEntry(ZipEntry("$entryName/"))
                    zipOut.closeEntry()
                }
                val children = currentFile.listFiles()
                if (children != null) {
                    for (child in children) {
                        if (Helpers.endsWithAny(child.name, *backupPatterns))
                            zipFolderRecursive(rootFolder, child, zipOut, backupPatterns)
                    }
                }
            } else {
                zipOut.putNextEntry(ZipEntry(entryName))
                FileInputStream(currentFile).use { input ->
                    val buffer = ByteArray(1024)
                    var length = input.read(buffer)
                    while (length >= 0) {
                        zipOut.write(buffer, 0, length)
                        length = input.read(buffer)
                    }
                }
                zipOut.closeEntry()
            }
        }

        @JvmStatic
        fun unzipToFolder(zipFile: File, outputFolder: File): Boolean {
            if (!outputFolder.exists()) {
                outputFolder.mkdirs()
            }

            return try {
                ZipInputStream(BufferedInputStream(FileInputStream(zipFile))).use { zipIn ->
                    val canonicalOutputPath = outputFolder.canonicalPath + File.separator
                    while (true) {
                        val entry = zipIn.nextEntry ?: break
                        val filePath = File(outputFolder, entry.name)

                        val canonicalFilePath = filePath.canonicalPath

                        // Zip Slip protection
                        if (!canonicalFilePath.startsWith(canonicalOutputPath)) {
                            throw IOException("Blocked Zip Slip entry: " + entry.name)
                        }

                        if (entry.isDirectory) {
                            filePath.mkdirs()
                        } else {
                            val parent = filePath.getParentFile()
                            if (parent != null) {
                                parent.mkdirs()
                            }
                            FileOutputStream(filePath).use { output ->
                                val buffer = ByteArray(1024)
                                var length = zipIn.read(buffer)
                                while (length > 0) {
                                    output.write(buffer, 0, length)
                                    length = zipIn.read(buffer)
                                }
                            }
                        }
                        zipIn.closeEntry()
                    }
                    true
                }
            } catch (e: IOException) {
                e.printStackTrace()
                false
            }
        }

        @JvmStatic
        fun hasDirectories(zipFile: File): Boolean {
            try {
                ZipInputStream(BufferedInputStream(FileInputStream(zipFile))).use { zipIn ->
                    while (true) {
                        val entry = zipIn.nextEntry ?: break
                        val name = entry.name

                        if (entry.isDirectory || name.contains("/")) {
                            return true
                        }

                        zipIn.closeEntry()
                    }
                }
            } catch (e: IOException) {
                e.printStackTrace()
            }

            return false
        }
    }
}
