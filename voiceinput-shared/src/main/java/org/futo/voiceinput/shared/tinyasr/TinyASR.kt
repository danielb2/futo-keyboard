package org.futo.voiceinput.shared.tinyasr

import androidx.annotation.Keep
import android.util.Log
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.DelicateCoroutinesApi
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.channels.ReceiveChannel
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.newSingleThreadContext
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.futo.voiceinput.shared.ggml.BailLanguageException
import org.futo.voiceinput.shared.ggml.DecodingMode
import org.futo.voiceinput.shared.ggml.InferenceCancelledException
import org.futo.voiceinput.shared.ggml.InvalidModelException
import org.futo.voiceinput.shared.ggml.StreamingModelInference

@OptIn(DelicateCoroutinesApi::class, ExperimentalCoroutinesApi::class)
private val tinyAsrInferenceContext: CoroutineDispatcher =
    newSingleThreadContext("tinyasr-inference")

@Serializable
internal data class TinyASRWord(val text: String, val join: Boolean = false)

@Serializable
internal data class TinyASREvent(
    val type: String,
    val words: List<TinyASRWord> = emptyList(),
    val open: List<TinyASRWord> = emptyList(),
    val tail: List<TinyASRWord> = emptyList()
)

private val tinyASRJson = Json { ignoreUnknownKeys = true }

internal fun decodeTinyASREvents(json: String): List<TinyASREvent> =
    tinyASRJson.decodeFromString<List<TinyASREvent>>(json)

/** JNI binding for the official TinyASR Rust/C engine. */
@Keep
@OptIn(ExperimentalCoroutinesApi::class)
class TinyASR(
    modelPath: String,
    vadPath: String,
    private val preferredLanguage: String
) : StreamingModelInference {
    private var handle: Long = openNative(modelPath, vadPath)

    init {
        if (handle == 0L) {
            throw InvalidModelException(errorNative())
        }
    }

    override suspend fun infer(
        samples: FloatArray,
        prompt: String,
        languages: Array<String>,
        bailLanguages: Array<String>,
        decodingMode: DecodingMode,
        suppressNonSpeechTokens: Boolean,
        partialResultCallback: (String) -> Unit
    ): String = withContext(tinyAsrInferenceContext) {
        if (handle == 0L) {
            throw IllegalStateException("TinyASR has already been closed, cannot infer")
        }

        val result = inferNative(
            handle,
            samples,
            languages,
            bailLanguages,
            preferredLanguage,
            decodingMode == DecodingMode.BeamSearch5
        ).trim()

        if (result.contains("<>CANCELLED<>")) {
            if (result.contains("flag")) {
                throw InferenceCancelledException()
            } else if (result.contains("lang=")) {
                throw BailLanguageException(result.split("lang=")[1])
            } else {
                throw IllegalStateException("Cancelled for unknown reason")
            }
        }

        partialResultCallback(result)
        result
    }

    override suspend fun stream(
        audio: ReceiveChannel<FloatArray>,
        onPartialResult: suspend (String) -> Unit,
        onSilence: suspend (Long, Long) -> Unit
    ): String = withContext(tinyAsrInferenceContext) {
        if (handle == 0L) throw IllegalStateException("TinyASR has already been closed, cannot stream")
        val session = sessionNewNative(handle, preferredLanguage, 4)
        if (session == 0L) throw InvalidModelException("Could not create TinyASR streaming session")
        Log.i("TinyASRStream", "session started")

        val committed = mutableListOf<TinyASRWord>()
        var partial = emptyList<TinyASRWord>()
        var processedSamples = 0L
        var trailingSilenceSamples = 0L

        fun applyEvents(json: String): Boolean {
            var changed = false
            if (json.isBlank()) return changed
            for (event in decodeTinyASREvents(json)) {
                when (event.type) {
                    "commit" -> {
                        committed.addAll(event.words)
                        partial = emptyList()
                    }
                    "partial" -> partial = event.open + event.tail
                    "replace" -> {
                        committed.clear()
                        committed.addAll(event.words)
                        partial = emptyList()
                    }
                    else -> continue
                }
                changed = true
            }
            return changed
        }

        fun transcript(words: List<TinyASRWord>): String = buildString {
            words.forEach { word ->
                if (isNotEmpty() && !word.join && last() != ' ' && last() != '\n') append(' ')
                append(word.text)
            }
        }.trim()

        try {
            var previous = ""
            var nextProgressLog = 16000L
            for (chunk in audio) {
                ensureActive()
                val events = sessionPushNative(session, chunk)
                val changed = applyEvents(events)
                processedSamples += chunk.size
                if (processedSamples >= nextProgressLog) {
                    Log.i(
                        "TinyASRStream",
                        "session consumed samples=$processedSamples eventBytes=${events.length} changed=$changed"
                    )
                    nextProgressLog += 16000L
                }
                val lastSpeechSample = chunk.indexOfLast { kotlin.math.abs(it) >= 0.01f }
                trailingSilenceSamples = if (lastSpeechSample < 0) {
                    trailingSilenceSamples + chunk.size
                } else {
                    (chunk.size - lastSpeechSample - 1).toLong()
                }
                if (changed) {
                    val current = transcript(committed + partial)
                    if (current != previous) {
                        Log.i("TinyASRStream", "partial produced chars=${current.length}")
                        onPartialResult(current)
                        previous = current
                    }
                }
                onSilence(processedSamples, trailingSilenceSamples * 1000L / 16000L)
            }
            ensureActive()
            applyEvents(sessionFinishNative(session))
            transcript(committed)
        } finally {
            Log.i("TinyASRStream", "session closed after samples=$processedSamples")
            sessionFreeNative(session)
        }
    }

    override fun cancel() {
        if (handle != 0L) {
            cancelNative(handle)
        }
    }

    override suspend fun close() = withContext(tinyAsrInferenceContext) {
        if (handle != 0L) {
            closeNative(handle)
        }
        handle = 0L
    }

    private external fun openNative(modelPath: String, vadPath: String): Long
    private external fun inferNative(
        handle: Long,
        samples: FloatArray,
        languages: Array<String>,
        bailLanguages: Array<String>,
        preferredLanguage: String,
        beamSearch: Boolean
    ): String
    private external fun cancelNative(handle: Long)
    private external fun closeNative(handle: Long)
    private external fun errorNative(): String
    private external fun sessionNewNative(handle: Long, language: String, beam: Int): Long
    private external fun sessionPushNative(handle: Long, samples: FloatArray): String
    private external fun sessionFinishNative(handle: Long): String
    private external fun sessionFreeNative(handle: Long)
}
