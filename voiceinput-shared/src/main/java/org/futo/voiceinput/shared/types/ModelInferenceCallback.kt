package org.futo.voiceinput.shared.types

enum class InferenceState {
    ExtractingMel, LoadingModel, DownloadingModel, Encoding, DecodingLanguage, SwitchingModel, DecodingStarted
}

interface ModelInferenceCallback {
    fun updateStatus(state: InferenceState)
    fun languageDetected(language: Language)
    fun partialResult(string: String)
}