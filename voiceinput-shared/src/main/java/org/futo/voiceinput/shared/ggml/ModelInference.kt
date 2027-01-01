package org.futo.voiceinput.shared.ggml

/** Common interface for the Whisper and TinyASR recognition backends. */
interface ModelInference {
    suspend fun infer(
        samples: FloatArray,
        prompt: String,
        languages: Array<String>,
        bailLanguages: Array<String>,
        decodingMode: DecodingMode,
        suppressNonSpeechTokens: Boolean,
        partialResultCallback: (String) -> Unit
    ): String

    fun cancel()
    suspend fun close()
}

/** Optional live-audio capability implemented by models that support session streaming. */
interface StreamingModelInference : ModelInference {
    suspend fun stream(
        audio: kotlinx.coroutines.channels.ReceiveChannel<FloatArray>,
        onPartialResult: suspend (String) -> Unit,
        onSilence: suspend (processedSamples: Long, trailingSilenceMs: Long) -> Unit
    ): String
}
