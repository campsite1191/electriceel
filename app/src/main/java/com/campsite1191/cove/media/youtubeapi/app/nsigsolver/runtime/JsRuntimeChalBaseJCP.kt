package com.campsite1191.cove.media.youtubeapi.app.nsigsolver.runtime

import android.util.Log
import com.campsite1191.cove.media.youtubeapi.app.nsigsolver.common.CachedData
import com.campsite1191.cove.media.youtubeapi.app.nsigsolver.common.loadScript
import com.campsite1191.cove.media.youtubeapi.app.nsigsolver.provider.ChallengeOutput
import com.campsite1191.cove.media.youtubeapi.app.nsigsolver.provider.JsChallengeProvider
import com.campsite1191.cove.media.youtubeapi.app.nsigsolver.provider.JsChallengeProviderError
import com.campsite1191.cove.media.youtubeapi.app.nsigsolver.provider.JsChallengeProviderRejectedRequest
import com.campsite1191.cove.media.youtubeapi.app.nsigsolver.provider.JsChallengeProviderResponse
import com.campsite1191.cove.media.youtubeapi.app.nsigsolver.provider.JsChallengeRequest
import com.campsite1191.cove.media.youtubeapi.app.nsigsolver.provider.JsChallengeResponse
import com.campsite1191.cove.media.youtubeapi.app.nsigsolver.provider.JsChallengeType
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

internal abstract class JsRuntimeChalBaseJCP : JsChallengeProvider() {
    private val tag = JsRuntimeChalBaseJCP::class.simpleName
    protected val cacheSection = "challenge-solver"

    private val jcpGuideUrl = "https://github.com/yt-dlp/yt-dlp/wiki/YouTube-JS-Challenges"
    private val repository = "yt-dlp/ejs"
    override val supportedTypes = listOf(JsChallengeType.N, JsChallengeType.SIG)
    protected val scriptVersion = "0.0.1"
    protected val libPrefix = "nsigsolver/"

    private val scriptFilenames = mapOf(
        ScriptType.LIB to "${libPrefix}yt.solver.lib.js",
        ScriptType.CORE to "${libPrefix}yt.solver.core.js"
    )

    private val minScriptFilenames = mapOf(
        ScriptType.LIB to "yt.solver.lib.min.js",
        ScriptType.CORE to "yt.solver.core.min.js"
    )

    /**
     * Runs the script in a runtime of its own (see solvePlayer). Not for a provider that solves another way.
     */
    protected open fun runJsRuntime(stdin: String): String = throw UnsupportedOperationException("${this::class.simpleName} solves without a script run of its own")

    override fun realBulkSolve(requests: List<JsChallengeRequest>): Sequence<JsChallengeProviderResponse> = sequence {
        val grouped: Map<String, List<JsChallengeRequest>> = requests.groupBy { it.input.playerUrl }

        for ((playerUrl, groupedRequests) in grouped) {
            val output = solvePlayer(playerUrl, groupedRequests)

            for ((request, responseData) in groupedRequests.zip(output.responses)) {
                if (responseData.type == "error") {
                    yield(JsChallengeProviderResponse(request, null, JsChallengeProviderError(responseData.error ?: "Unknown solver output error")))
                } else {
                    yield(
                        JsChallengeProviderResponse(
                            request,
                            JsChallengeResponse(request.type, ChallengeOutput(responseData.data))
                        )
                    )
                }
            }
        }
    }

    /**
     * The player's challenges solved: the player (or its preprocessed one, cached) and the challenges put in a script that runs in a
     * runtime of its own (see runJsRuntime). A provider that keeps its runtime solves them its own way.
     */
    protected open fun solvePlayer(playerUrl: String, requests: List<JsChallengeRequest>): SolverOutput {
        val data = ie.cache.load(cacheSection, getCacheKey(playerUrl))
        var player = data?.code

        val cached = if (player != null) {
            true
        } else {
            player = getPlayer(playerUrl)
            false
        }

        val stdin = constructStdin(player, cached, requests)
        val output = parseOutput(runJsRuntime(stdin))

        val preprocessed = output.preprocessed_player
        if (preprocessed != null) {
            ie.cache.store(cacheSection, getCacheKey(playerUrl), CachedData(preprocessed))
        }

        return output
    }

    /**
     * Of the solver's output. Throws for none, or an error of the whole run.
     */
    protected fun parseOutput(stdout: String): SolverOutput {
        val output: SolverOutput = try {
            Json.decodeFromString<SolverOutput>(stdout)
        } catch (e: SerializationException) {
            throw JsChallengeProviderError("Cannot parse solver output", e)
        }

        if (output.type == "error") {
            throw JsChallengeProviderError(output.error ?: "Unknown solver output error")
        }

        return output
    }

    /**
     * Of the player's preprocessed one, in the cache
     */
    protected fun getCacheKey(playerUrl: String) = "player:$playerUrl"

    /**
     * The challenges, as the solver takes them: each request's type and its challenges
     */
    protected fun toJsonRequests(requests: List<JsChallengeRequest>): List<JsonChallengeRequest> = requests.map { request ->
        JsonChallengeRequest(
            // TODO: i despise nsig name
            // type = if (request.type.value == "n") "nsig" else request.type.value,
            type = request.type.value,
            challenges = request.input.challenges
        )
    }

    @Serializable
    protected data class JsonChallengeRequest(
        val type: String,
        val challenges: List<String>
    )

    /**
     * What the solver script takes: a player (or its preprocessed one) and the challenges. The fields of the other kind are left
     * out, as the map they replaced left them out.
     */
    @Serializable
    private data class SolverInput(
        val type: String,
        val player: String? = null,
        @SerialName("preprocessed_player") val preprocessedPlayer: String? = null,
        val requests: List<JsonChallengeRequest>,
        @SerialName("output_preprocessed") val outputPreprocessed: Boolean? = null
    )

    private fun constructStdin(player: String, preprocessed: Boolean, requests: List<JsChallengeRequest>): String {
        val jsonRequests = toJsonRequests(requests)
        val data = if (preprocessed) {
            SolverInput(
                type = "preprocessed",
                preprocessedPlayer = player,
                requests = jsonRequests
            )
        } else {
            SolverInput(
                type = "player",
                player = player,
                requests = jsonRequests,
                outputPreprocessed = true
            )
        }
        val jsonData = Json.encodeToString(data)
        return """
        JSON.stringify(jsc($jsonData));
        """
    }

    protected fun constructCommonStdin(): String = """
        ${libScript.code}
        ${coreScript.code}
        "";
        """

    // region: challenge solver script

    private val libScript: Script by lazy {
        getScript(ScriptType.LIB)
    }

    private val coreScript: Script by lazy {
        getScript(ScriptType.CORE)
    }

    /**
     * Of the core script, which extracts a player's solvers as it preprocesses it: a player another one preprocessed (e.g. cached
     * before the app was updated) is preprocessed again, with this one's fixes. Its String#hashCode: the same in every run.
     */
    protected val coreScriptId: String by lazy {
        coreScript.code.hashCode().toString()
    }

    private fun getScript(scriptType: ScriptType): Script {
        for ((_, fromSource) in iterScriptSources()) {
            val script = fromSource(scriptType)
            if (script == null) {
                continue
            }
            if (script.version != scriptVersion) {
                Log.w(
                    tag,
                    "Challenge solver ${scriptType.value} script version ${script.version} " +
                        "is not supported (source: ${script.source.value}, supported version: $scriptVersion)"
                )
            }

            Log.d(
                tag,
                "Using challenge solver ${script.type.value} script v${script.version} " +
                    "(source: ${script.source.value}, variant: ${script.variant.value})"
            )
            return script
        }
        throw JsChallengeProviderRejectedRequest("No usable challenge solver ${scriptType.value} script available")
    }

    protected open fun iterScriptSources(): Sequence<Pair<ScriptSource, (scriptType: ScriptType) -> Script?>> = sequence {
        yieldAll(
            listOf(
                Pair(ScriptSource.CACHE, ::cachedSource),
                Pair(ScriptSource.BUILTIN, ::builtinSource),
                Pair(ScriptSource.WEB, ::webReleaseSource)
            )
        )
    }

    private fun cachedSource(scriptType: ScriptType): Script? {
        val data = ie.cache.load(cacheSection, scriptType.value) ?: return null
        return Script(
            scriptType,
            ScriptVariant.valueOf(data.variant ?: "unknown"),
            ScriptSource.CACHE,
            data.version ?: "unknown",
            data.code
        )
    }

    private fun builtinSource(scriptType: ScriptType): Script? {
        val fileName = scriptFilenames[scriptType] ?: return null
        val code = loadScript(fileName, "Failed to read builtin challenge solver ${scriptType.value}")
        return Script(scriptType, ScriptVariant.UNMINIFIED, ScriptSource.BUILTIN, scriptVersion, code)
    }

    private fun webReleaseSource(scriptType: ScriptType): Script? {
        val fileName = minScriptFilenames[scriptType] ?: return null
        val url = "https://github.com/$repository/releases/download/$scriptVersion/$fileName"
        val code = ie.downloadWebpageWithRetries(url, "[$tag] Failed to download challenge solver ${scriptType.value} script")
        Log.d(tag, "[$tag] Downloading challenge solver ${scriptType.value} script from $url")
        ie.cache.store(cacheSection, scriptType.value, CachedData(code))
        return Script(scriptType, ScriptVariant.MINIFIED, ScriptSource.WEB, scriptVersion, code)
    }

    // endregion: challenge solver script
}
