package com.campsite1191.cove.media.googlecommon.common.converters.jsonpath.typeadapter

import android.util.Log
import com.jayway.jsonpath.DocumentContext
import com.jayway.jsonpath.ParseContext
import com.jayway.jsonpath.PathNotFoundException
import com.campsite1191.cove.media.googlecommon.common.converters.jsonpath.JsonPath
import com.campsite1191.cove.media.googlecommon.common.converters.jsonpath.JsonPathObj
import com.campsite1191.cove.media.googlecommon.common.helpers.ReflectionHelper
import com.campsite1191.cove.util.helpers.Helpers
import com.campsite1191.cove.media.youtubeapi.videoinfo.V2.FetchStages
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.io.InputStream
import java.lang.reflect.Constructor
import java.lang.reflect.Field
import java.lang.reflect.Type
import java.math.BigDecimal
import java.util.concurrent.ConcurrentHashMap

open class JsonPathTypeAdapter<T>(private val mParser: ParseContext, private val mType: Class<*>) {
    constructor(parser: ParseContext, type: Type) : this(parser, type as Class<*>)

    /**
     * In a fetch of a video's formats (see FetchStages), the read of the response's body and the parse are stages of their own, under
     * the request's: the request's time was the server's, the network's and the parse's in one, and a 0.4-3.1 s TV player request
     * couldn't be told apart (4A6ZHHRE, Q9Z128AF). What's before the body is the connection and the server's answer.
     */
    @Suppress("UNCHECKED_CAST")
    fun read(input: InputStream): T {
        val body = process(input)

        var jsonContent: String? = null

        val jsonPath = getJsonPath(getGenericType())

        if (jsonPath != null) { // annotation on the same collection class
            val parser = mParser.parse(body)
            for (path in jsonPath) {
                try {
                    jsonContent = parser.read<Any>(path).toString()
                    break
                } catch (e: PathNotFoundException) {
                    Log.e(TAG, e.message ?: "null")
                }
            }
        } else { // annotation on field
            val bodySpan = FetchStages.begin(STAGE_BODY)

            try {
                jsonContent = Helpers.toString(body)
            } finally {
                bodySpan.end(if (jsonContent != null) FetchStages.formatBytes(jsonContent.length.toLong()) else null)
            }
        }

        val cost = ParseCost()
        cost.documentBytes = if (jsonContent != null) jsonContent.length.toLong() else 0
        val parseSpan = FetchStages.begin(STAGE_PARSE)
        var result: T? = null

        try {
            result = readType(getGenericType(), jsonContent, cost) as T?
        } finally {
            parseSpan.end(cost.describe())
        }

        //if (result == null) {
        //    // Dump root object
        //    ReflectionHelper.dumpDebugInfo(getGenericType(), jsonContent);
        //}

        return result as T
    }

    /**
     * Enable additional processing like skipping first line etc
     */
    protected open fun process(input: InputStream): InputStream = input

    private fun getGenericType(): Class<*> = mType

    private fun getJsonPath(type: Class<*>): Array<out String>? = getJsonPath(type.annotations)

    /**
     * Where a parse's time went (see read): its document's tree made, and the parts of it each read for the class of a field (see
     * processField). The rest is the fields' paths read and set. A TV player answer of 100-110 KB took 0.8-1.0 s to parse on an Amlogic
     * box, 20-33 KB 0.1-0.3 s (NBFFQG45).
     */
    private class ParseCost {
        var documentNs = -1L
        var parts = 0
        var partsNs = 0L

        /**
         * The fields' paths read, the ones not there (each a PathNotFoundException thrown), and the time the reads took
         */
        var paths = 0
        var missing = 0
        var pathsNs = 0L

        /**
         * Of the document parsed, for the parts' size in the detail
         */
        var documentBytes = 0L

        fun onParsed(tookNs: Long) {
            if (documentNs < 0) {
                documentNs = tookNs
            } else {
                partsNs += tookNs
            }
        }

        /**
         * E.g. "document 120 ms, 230 parts 40 ms (230 KB), 900 paths 300 ms (520 missing)": the rest of the parse's time is the fields'
         * classes made and set. Null for nothing parsed.
         */
        fun describe(): String? {
            if (documentNs < 0) {
                return null
            }

            val result = StringBuilder("document ").append(toMs(documentNs)).append(" ms")

            if (parts > 0) {
                result.append(", ").append(parts).append(" parts ").append(toMs(partsNs)).append(" ms (")
                    .append(Math.round(documentBytes / 1_000f)).append(" KB)")
            }

            if (paths > 0) {
                result.append(", ").append(paths).append(" paths ").append(toMs(pathsNs)).append(" ms (").append(missing)
                    .append(" missing)")
            }

            return result.toString()
        }

        companion object {
            private fun toMs(ns: Long): Long = Math.round(ns / 1_000_000.0)
        }
    }

    /**
     * Of a class read (see readType): its constructor and its fields that have paths, with what they need, got once. Got for each object
     * (every format of a TV player answer, every part of them), the reflection of their fields and annotations was most of a parse's time
     * on a slow box: 0A4V80D1 21:19:12, 969 ms for a 97 KB answer, ~430 ms of it outside the document, the parts and the paths; 27P3799C
     * 1.78 s for 51 KB on a 1.4 GB TV.
     */
    private class ClassInfo(val constructor: Constructor<*>, val fields: List<FieldInfo>)

    private class FieldInfo(val field: Field, val paths: Array<out String>) {
        val isPathObj: Boolean = JsonPathObj::class.java.isAssignableFrom(field.type)

        /**
         * Of a list's items, null for a field that isn't a list of one class
         */
        val itemType: Class<*>? = getItemType(field)

        companion object {
            /**
             * As it was read for each list value: a type it can't tell (e.g. a wildcard) is none, the field's list not read
             */
            private fun getItemType(field: Field): Class<*>? {
                return try {
                    ReflectionHelper.getGenericParamType(field)
                } catch (e: ClassCastException) {
                    null
                }
            }
        }
    }

    companion object {
        private val TAG = JsonPathTypeAdapter::class.java.simpleName

        /**
         * Of a fetch's response (see read): its body read to its end, with its size, then its parse into the result
         */
        private const val STAGE_BODY = "body"
        private const val STAGE_PARSE = "parse"

        private val sClassInfos = ConcurrentHashMap<Class<*>, ClassInfo>()

        private fun getClassInfo(type: Class<*>): ClassInfo {
            val info = sClassInfos[type]

            if (info != null) {
                return info
            }

            val fields = ArrayList<FieldInfo>()

            for (field in ReflectionHelper.getAllFields(type)) {
                val paths = getJsonPath(field.annotations)

                if (paths != null) {
                    field.isAccessible = true
                    fields.add(FieldInfo(field, paths))
                }
            }

            val made = ClassInfo(type.getConstructor(), fields)
            val kept = sClassInfos.putIfAbsent(type, made)

            return kept ?: made
        }

        /**
         * A part of the document, read as the class of a field (see readType) from the document's own tree: it was written out as text and
         * parsed again for each part, and each part of a part again.
         */
        private fun part(jsonVal: Any?, cost: ParseCost): Any? {
            cost.parts++

            return jsonVal
        }

        private fun getJsonPath(annotations: Array<out Annotation>): Array<out String>? {
            for (annotation in annotations) {
                if (annotation is JsonPath) {
                    return annotation.value
                }
            }

            return null
        }
    }

    /**
     * @param json the response's text, or a part of its document (see part)
     */
    private fun readType(type: Class<*>?, json: Any?, cost: ParseCost): Any? {
        if (type == null || json == null) {
            return null
        }

        var obj: Any? = null
        var done = false

        try {
            val info = getClassInfo(type)
            val instance = info.constructor.newInstance()
            obj = instance

            val parseStartNs = System.nanoTime()
            // The document is text; a part is a kotlinx element (see processField), whose text is JSON
            val parser = mParser.parse(if (json is String) json else json.toString())
            cost.onParsed(System.nanoTime() - parseStartNs)

            for (field in info.fields) {
                // At least one field is set
                if (processField(field, instance, type, parser, cost)) {
                    done = true
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }

        return if (done) obj else null
    }

    private fun processField(info: FieldInfo, obj: Any, type: Class<*>, parser: DocumentContext, cost: ParseCost): Boolean {
        //Log.d(TAG, "Processing on thread: %s", Thread.currentThread().getName());

        var done = false
        val field = info.field
        var jsonVal: Any? = null

        for (path in info.paths) {
            val readStartNs = System.nanoTime()
            cost.paths++

            try {
                jsonVal = parser.read(path)
                cost.pathsNs += System.nanoTime() - readStartNs
                break
            } catch (e: PathNotFoundException) {
                cost.pathsNs += System.nanoTime() - readStartNs
                // Counted, not logged: 1600-1900 of a TV player answer's paths aren't there, each one's line made even unwritten
                cost.missing++
            }
        }

        if (jsonVal == null) {
            return false
        }

        try {
            // The parser's provider is json-smart (see RetrofitHelper): primitives need wrapping, and its maps and lists are not
            // written as JSON by their own toString, so the provider serializes them.
            val json = when (jsonVal) {
                is JsonElement -> jsonVal
                is String -> JsonPrimitive(jsonVal)
                is Boolean -> JsonPrimitive(jsonVal)
                is Number -> JsonPrimitive(jsonVal)
                else -> Json.parseToJsonElement(parser.configuration().jsonProvider().toJson(jsonVal))
            }

            if (info.isPathObj) {
                val value = readType(field.type, part(json, cost), cost)
                field.set(obj, value)
            } else if (json is JsonArray) {
                var list: MutableList<Any?>? = null
                val myType = info.itemType

                if (myType == null) {
                    Log.e(TAG, "Please, supply generic field for the list type: $field")
                    return false
                }

                for (jsonObj in json) {
                    val item: Any? = if (jsonObj is JsonPrimitive && jsonObj !is JsonNull) parsePrimitive(jsonObj) else readType(myType, part(jsonObj, cost), cost)

                    if (item != null) {
                        if (list == null) {
                            list = ArrayList()
                        }

                        list.add(item)
                    }
                }

                field.set(obj, list)
            } else if (json is JsonPrimitive && json !is JsonNull) {
                field.set(obj, parsePrimitive(json))
            } else if (json is JsonObject) {
                field.set(obj, readType(field.type, part(json, cost), cost))
            }

            done = field.get(obj) != null // field is set
        } catch (e: IllegalArgumentException) {
            Log.d(TAG, String.format("%s: Incompatible json value found %s. Same path on different types?", field.type.simpleName, jsonVal))
        } catch (e: IllegalAccessException) {
            Log.d(TAG, String.format("%s: Illegal access with value %s.", field.type.simpleName, jsonVal))
        }

        return done
    }

    private fun parsePrimitive(jsonVal: JsonPrimitive): Any {
        val content = jsonVal.content

        // As Gson's primitive read it: a quoted value is a string, then a boolean, then a number (float when it has a point)
        return when {
            jsonVal.isString -> content // String
            content == "true" || content == "false" -> content.toBoolean() // Boolean
            content.contains(".") -> BigDecimal(content).toFloat() // Float
            else -> BigDecimal(content).toInt() // Integer
        }
    }
}
