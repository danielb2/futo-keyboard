package org.futo.voiceinput.shared.tinyasr

import androidx.annotation.Keep
import kotlinx.coroutines.withContext
import org.futo.voiceinput.shared.ggml.BailLanguageException
import org.futo.voiceinput.shared.ggml.DecodingMode
import org.futo.voiceinput.shared.ggml.InferenceCancelledException
import org.futo.voiceinput.shared.ggml.InvalidModelException
import org.futo.voiceinput.shared.ggml.ModelInference
import org.futo.voiceinput.shared.ggml.inferenceContext

/** JNI binding for the official TinyASR Rust/C engine. */
@Keep
class TinyASR(
    modelPath: String,
    vadPath: String,
    lidPath: String,
    private val preferredLanguage: String
) : ModelInference {
    private var handle: Long = openNative(modelPath, vadPath, lidPath)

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
    ): String = withContext(inferenceContext) {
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

    override fun cancel() {
        if (handle != 0L) {
            cancelNative(handle)
        }
    }

    override suspend fun close() = withContext(inferenceContext) {
        if (handle != 0L) {
            closeNative(handle)
        }
        handle = 0L
    }

    private external fun openNative(modelPath: String, vadPath: String, lidPath: String): Long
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
}
