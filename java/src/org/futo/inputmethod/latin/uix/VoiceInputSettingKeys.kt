package org.futo.inputmethod.latin.uix

import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import java.util.Locale

val ENABLE_SOUND = SettingsKey(
    key = booleanPreferencesKey("enable_sounds"),
    default = true
)

val VERBOSE_PROGRESS = SettingsKey(
    key = booleanPreferencesKey("verbose_progress"),
    default = false
)

val ENABLE_ENGLISH = SettingsKey(
    key = booleanPreferencesKey("enable_english"),
    default = true
)

val ENABLE_MULTILINGUAL = SettingsKey(
    key = booleanPreferencesKey("enable_multilingual"),
    default = false
)

val DISALLOW_SYMBOLS = SettingsKey(
    key = booleanPreferencesKey("disallow_symbols"),
    default = true
)

val PREFER_BLUETOOTH = SettingsKey(
    key = booleanPreferencesKey("prefer_bluetooth_recording"),
    default = false
)

val CAN_EXPAND_SPACE = SettingsKey(
    key = booleanPreferencesKey("can_expand_space"),
    default = true
)

val AUDIO_FOCUS = SettingsKey(
    key = booleanPreferencesKey("request_audio_focus"),
    default = true
)

val USE_VAD_AUTOSTOP = SettingsKey(
    key = booleanPreferencesKey("use_vad_autostop"),
    default = true
)

val ENGLISH_MODEL_INDEX = SettingsKey(
    key = intPreferencesKey("english_model_index"),
    default = 0
)

val MULTILINGUAL_MODEL_INDEX = SettingsKey(
    key = intPreferencesKey("multilingual_model_index"),
    default = 1
)

val LANGUAGE_TOGGLES = SettingsKey(
    key = stringSetPreferencesKey("enabled_languages"),
    default = setOf()
)

val USE_PERSONAL_DICT = SettingsKey(
    key = booleanPreferencesKey("use_personal_dict_voice_input"),
    default = true
)

val ANIMATE_BUBBLE = SettingsKey(
    key = booleanPreferencesKey("animate_bubble"),
    default = true
)

const val VOICE_INPUT_ENGINE_WHISPER = "whisper"
const val VOICE_INPUT_ENGINE_TINYASR = "tinyasr"
/** Internal state used after removal; this is not an engine dropdown option. */
const val VOICE_INPUT_ENGINE_NONE = "none"

val VOICE_INPUT_ENGINE = SettingsKey(
    key = stringPreferencesKey("voice_input_engine"),
    default = VOICE_INPUT_ENGINE_WHISPER
)

fun tinyASRPackPreferenceKeyFor(locale: String) = stringPreferencesKey(
    "tinyasr_pack_${locale.replace("#", "H")}"
)

fun tinyASRPackPreferenceKeyFor(locale: Locale) = tinyASRPackPreferenceKeyFor(locale.toString())

fun tinyASRPackNamePreferenceKeyFor(locale: String) = stringPreferencesKey(
    "tinyasr_pack_name_${locale.replace("#", "H")}"
)

fun tinyASRPackNamePreferenceKeyFor(locale: Locale) = tinyASRPackNamePreferenceKeyFor(locale.toString())

fun voiceInputEnginePreferenceKeyFor(locale: String) = stringPreferencesKey(
    "voice_input_engine_${locale.replace("#", "H")}"
)

fun voiceInputEnginePreferenceKeyFor(locale: Locale) = voiceInputEnginePreferenceKeyFor(locale.toString())