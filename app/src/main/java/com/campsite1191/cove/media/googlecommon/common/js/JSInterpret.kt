package com.campsite1191.cove.media.googlecommon.common.js

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive

internal object JSInterpret {
    private val MATCHING_PARENS = mapOf('(' to ')', '{' to '}', '[' to ']')
    private val QUOTES = setOf('\'', '"', '/')

    // The interpreter's JSON can write a value without quotes; the lenient parser reads it
    private val json = Json { isLenient = true }

    fun extractFunctionFromCode(argNames: List<String>, code: String): (List<String>) -> String? = { args: List<String> ->
        val fullCode =
            "(function (${argNames.joinToString(separator = ",")}) { $code })(${args.joinToString(separator = ",", prefix = "'", postfix = "'")})"
        V8Runtime.instance().evaluateWithErrors(fullCode)
    }

    /**
     * yt_dlp.jsinterp.JSInterpreter.extract_function_code
     *
     * yt-dlp\yt_dlp\jsinterp.py
     */
    fun extractFunctionCode(jsCode: String, funcName: String): Pair<List<String>, String> {
        val escapedFuncName = Regex.escape(funcName)
        val pattern = Regex(
            """(?xs)
                (?:
                    function\s+$escapedFuncName|
                    [{;,]\s*$escapedFuncName\s*=\s*function|
                    (?:var|const|let)\s+$escapedFuncName\s*=\s*function
                )\s*
                \(([^)]*)\)\s*
                (\{.+\})
            """.trimIndent()
        )
        val match = pattern.find(jsCode)
            ?: throw IllegalStateException("Could not find JS function \"$funcName\"")
        val args = match.groups[1]?.value?.split(",")?.map { it.trim() } ?: emptyList()
        val codeBlock = match.groups[2]?.value ?: ""
        val (code, _) = separateAtParen(codeBlock)
        return Pair(args, code)
    }

    fun interpretExpression(jsCode: String): List<String>? {
        val result = V8Runtime.instance().evaluate("JSON.stringify($jsCode)") ?: return null

        return try {
            val array = json.parseToJsonElement(result) as? JsonArray ?: return null

            // A JSON null stays null, a primitive's text (a number's too) is kept, and an object or an array fails
            @Suppress("UNCHECKED_CAST")
            array.map { element ->
                when (element) {
                    is JsonNull -> null
                    is JsonPrimitive -> element.content
                    else -> return null
                }
            } as List<String>
        } catch (e: SerializationException) {
            null
        }
    }

    /**
     * yt_dlp.jsinterp.JSInterpreter.extract_object
     */
    fun extractObjectCode(jsCode: String, objName: String): String {
        val escapedObjName = Regex.escape(objName)

        val funcNameRegex = """(?:[a-zA-Z$0-9]+|"[a-zA-Z$0-9]+"|'[a-zA-Z$}0-9]+')"""

        val objPattern = Regex(
            """(?x)
                (?<![a-zA-Z$0-9.])$escapedObjName\s*=\s*\{\s*
                    (($funcNameRegex\s*:\s*function\s*\(.*?\)\s*\{.*?\}(?:,\s*)?)*)
                \}\s*;
                """,
            RegexOption.COMMENTS
        )

        val objMatch = objPattern.find(jsCode)
            ?: throw IllegalStateException("Could not find JS function \"$objName\"")

        return objMatch.value
    }

    /**
     * yt_dlp.jsinterp.JSInterpreter._separate_at_paren
     */
    private fun separateAtParen(expr: String, delim: Char? = null): Pair<String, String> {
        val delimiter = delim ?: expr.firstOrNull()?.let { MATCHING_PARENS[it] }
            ?: throw IllegalStateException("No delimiter provided and expression is empty")

        // val separated = separate(expr, delimiter, 1).toList()
        val separated = separate2(expr, delimiter.toString(), 1).toList()
        // val separated = separateOld(expr, delimiter.toString(), 1).toList()
        if (separated.size < 2) {
            if (separated.size == 1) {
                // No matched paren. Probably, we should delete the last paren.
                return separated[0].substring(0, separated[0].length - 1).trim() to ""
            } else {
                throw IllegalStateException("No terminating paren $delimiter in expression $expr")
            }
        }
        // return separated[0].substring(1).trim() to separated[1].trim()
        return separated[0].substring(1, separated[0].length - 1).trim() to separated[1].trim()
    }

    /**
     * yt_dlp.jsinterp.JSInterpreter._separate
     */
    private fun separate2(expr: String, delim: String = ",", maxSplit: Int? = null): Sequence<String> = sequence {
        if (expr.isEmpty()) return@sequence

        val opChars = "+-*/%&|^=<>!,;{}:["
        val delimLen = delim.length - 1
        val counters = MATCHING_PARENS.values.associateWith { 0 }.toMutableMap()
        var start = 0
        var splits = 0
        var pos = 0
        var inQuote: Char? = null
        var escaping = false
        var afterOp: Any? = true
        var inRegexCharGroup = false

        for ((idx, char) in expr.withIndex()) {
            if (inQuote == null && MATCHING_PARENS.containsKey(char)) {
                val close = MATCHING_PARENS[char]
                counters[close!!] = (counters[close] ?: 0) + 1
            } else if (inQuote == null && counters.containsKey(char)) {
                if (counters[char]!! > 0) counters[char] = counters[char]!! - 1
            } else if (!escaping) {
                if (QUOTES.contains(char) && (inQuote == char || inQuote == null)) {
                    if (inQuote != null || afterOp != false || char != '/') {
                        inQuote = if (inQuote != null && !inRegexCharGroup) null else char
                    }
                } else if (inQuote == '/' && (char == '[' || char == ']')) {
                    inRegexCharGroup = char == '['
                }
            }

            escaping = !escaping && inQuote != null && char == '\\'
            val inUnaryOp = (inQuote == null && !inRegexCharGroup && afterOp !is Boolean && char in "-+")
            afterOp = if (inQuote == null && opChars.contains(char)) {
                char
            } else if (char.isWhitespace()) {
                afterOp
            } else {
                false
            }

            if (char != delim[pos] || counters.values.any { it > 0 } || inQuote != null || inUnaryOp) {
                pos = 0
                continue
            } else if (pos != delimLen) {
                pos += 1
                continue
            }

            yield(expr.substring(start, idx - delimLen + 1))
            start = idx + 1
            pos = 0
            splits += 1
            if (maxSplit != null && splits >= maxSplit) break
        }

        yield(expr.substring(start))
    }

    fun searchJson(
        startPattern: Regex,
        content: String,
        endPattern: Regex = Regex(";"),
        containsPattern: Regex = Regex("""\{(?s:.+?)\}""")
    ): String? {
        val jsonRegex = Regex("""(?:${startPattern.pattern})\s*(${containsPattern.pattern})\s*(?:${endPattern.pattern})""")
        val match = jsonRegex.find(content)

        if (match != null && match.groupValues.size == 2) {
            return match.groups[1]?.value
        }

        return null
    }
}
