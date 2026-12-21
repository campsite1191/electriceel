package com.campsite1191.cove.sharedutils.helpers

import android.content.Context

import java.io.ByteArrayInputStream
import java.io.IOException
import java.io.InputStream
import java.util.ArrayList
import java.util.Collections

open class AssetHelper {
    companion object {
        @JvmStatic
        private fun appendNewLine(textStream: InputStream?): InputStream? {
            val newLineStream = ByteArrayInputStream("\n".toByteArray())
            return Helpers.appendStream(textStream, newLineStream)
        }

        /**
         * Merge string assets. Silently add new line after each asset.
         */
        @JvmStatic
        fun getAssetMerged(ctx: Context, paths: List<String>?): InputStream? {
            return getAssetMerged(ctx, paths, true)
        }

        @JvmStatic
        private fun getAssetMerged(ctx: Context, paths: List<String>?, newLine: Boolean): InputStream? {
            if (paths == null) {
                return null
            }

            var input: InputStream? = null

            for (path in paths) {
                var asset: InputStream? = getAsset(ctx, path)
                if (newLine)
                    asset = appendNewLine(asset)
                input = Helpers.appendStream(input, asset)
            }
            return input
        }

        @JvmStatic
        fun getAsset(ctx: Context, fileName: String): InputStream? {
            var input: InputStream? = null
            try {
                input = ctx.assets.open(fileName)
            } catch (e: IOException) {
                e.printStackTrace()
            }
            return input
        }

        @JvmStatic
        fun getAssetCSSFilesMerged(ctx: Context, dir: String): InputStream? {
            val assetFiles = getAssetCSSFiles(ctx, dir)
            val assetMerged = getAssetMerged(ctx, assetFiles)

            return assetMerged
        }

        @JvmStatic
        fun getAssetJSFilesMerged(ctx: Context, dir: String): InputStream? {
            val assetFiles = getAssetJSFiles(ctx, dir)
            val assetMerged = getAssetMerged(ctx, assetFiles)

            return assetMerged
        }

        @JvmStatic
        private fun getAssetJSFiles(ctx: Context, dir: String): List<String> {
            return getAssetFiles(ctx, dir, ".js")
        }

        @JvmStatic
        private fun getAssetCSSFiles(ctx: Context, dir: String): List<String> {
            return getAssetFiles(ctx, dir, ".css")
        }

        @JvmStatic
        fun getAssetFiles(ctx: Context, dir: String): List<String> {
            return getAssetFiles(ctx, dir, null)
        }

        @JvmStatic
        private fun getAssetFiles(ctx: Context, dir: String, endsWith: String?): List<String> {
            var list: Array<String>? = null
            val result = ArrayList<String>()
            try {
                list = ctx.assets.list(dir)
                if (list != null && list.size > 0) {
                    // This is a folder
                    for (file in list) {
                        val nestedList = getAssetFiles(ctx, dir + "/" + file, endsWith) // folder???
                        if (nestedList.isNotEmpty()) { // folder???
                            result.addAll(nestedList)
                        } else {
                            // This is a file
                            if (endsWith == null || file.endsWith(endsWith)) {
                                result.add(dir + "/" + file)
                            }
                        }
                    }
                }
            } catch (e: IOException) {
                return Collections.emptyList()
            }

            return result
        }

        @JvmStatic
        fun getAssetDirs(ctx: Context, root: String): List<String> {
            var list: Array<String>? = null
            val result = ArrayList<String>()
            try {
                list = ctx.assets.list(root)
                if (list != null && list.size > 0) {
                    // This is a folder
                    for (file in list) {
                        val nestedList = ctx.assets.list(root + "/" + file)
                        if (nestedList != null && nestedList.size > 0) { // folder???
                            result.add(root + "/" + file)
                        }
                    }
                }
            } catch (e: IOException) {
                return Collections.emptyList()
            }

            return result
        }
    }
}
