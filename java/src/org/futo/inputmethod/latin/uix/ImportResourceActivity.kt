package org.futo.inputmethod.latin.uix

import android.content.Context
import android.content.Intent
import android.content.res.Resources
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.util.Log
import android.view.inputmethod.InputMethodSubtype
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.futo.inputmethod.engine.GlobalIMEMessage
import org.futo.inputmethod.engine.IMEMessage
import org.futo.inputmethod.latin.Dictionary
import org.futo.inputmethod.latin.R
import org.futo.inputmethod.latin.ReadOnlyBinaryDictionary
import org.futo.inputmethod.latin.Subtypes
import org.futo.inputmethod.latin.SubtypesSetting
import org.futo.inputmethod.latin.localeFromString
import org.futo.inputmethod.latin.uix.actions.BugInfo
import org.futo.inputmethod.latin.uix.actions.BugViewerState
import org.futo.inputmethod.latin.uix.actions.DebugLabel
import org.futo.inputmethod.latin.uix.settings.NavigationItem
import org.futo.inputmethod.latin.uix.settings.NavigationItemStyle
import org.futo.inputmethod.latin.uix.settings.ScreenTitle
import org.futo.inputmethod.latin.uix.settings.ScreenTitleWithIcon
import org.futo.inputmethod.latin.uix.settings.ScrollableList
import org.futo.inputmethod.latin.uix.settings.Tip
import org.futo.inputmethod.latin.uix.settings.pages.DevAutoAcceptThemeImport
import org.futo.inputmethod.latin.uix.settings.useDataStore
import org.futo.inputmethod.latin.uix.theme.StatusBarColorSetter
import org.futo.inputmethod.latin.uix.theme.ThemeOption
import org.futo.inputmethod.latin.uix.theme.UixThemeWrapper
import org.futo.inputmethod.latin.uix.theme.ZipThemes
import org.futo.inputmethod.latin.uix.theme.getThemeOption
import org.futo.inputmethod.latin.uix.theme.orDefault
import org.futo.inputmethod.latin.utils.Dictionaries
import org.futo.inputmethod.latin.utils.SubtypeLocaleUtils
import org.futo.inputmethod.latin.utils.ZipFileHelper
import org.futo.inputmethod.latin.xlm.BASE_MODEL_NAME
import org.futo.inputmethod.latin.xlm.DEPRECATED_MODEL_NAME
import org.futo.inputmethod.latin.xlm.MODEL_OPTION_KEY
import org.futo.inputmethod.latin.xlm.ModelPaths
import org.futo.inputmethod.updates.openURI
import org.futo.voiceinput.shared.BUILTIN_ENGLISH_MODEL
import org.futo.voiceinput.shared.types.ModelFileFile
import org.futo.voiceinput.shared.types.ModelLoader
import org.futo.voiceinput.shared.types.unreferencedModels
import org.futo.voiceinput.shared.tinyasr.TINYASR_PACKS
import org.futo.voiceinput.shared.tinyasr.TinyASRPack
import org.futo.voiceinput.shared.tinyasr.TinyASRPackSelection
import org.futo.voiceinput.shared.tinyasr.TinyASRRemoteFile
import org.futo.voiceinput.shared.tinyasr.importTinyASRFile
import org.futo.voiceinput.shared.tinyasr.remote
import org.futo.voiceinput.shared.tinyasr.tinyASRRemoteFileForName
import org.futo.voiceinput.shared.tinyasr.TinyASRModelLoader
import org.futo.voiceinput.shared.tinyasr.tinyASRSelectionForLocale
import org.futo.voiceinput.shared.tinyasr.tinyASRSelectionForLanguage
import java.io.BufferedReader
import java.io.File
import java.io.InputStream
import java.io.InputStreamReader
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.charset.Charset
import java.security.MessageDigest
import java.util.Locale


data class InputLanguage(
    val tag: String,
    val name: String,
    val inputMethodSubtype: InputMethodSubtype
)

fun getActiveLanguages(context: Context): List<InputLanguage> {
    SubtypeLocaleUtils.init(context)
    return context.getSettingBlocking(SubtypesSetting)
        .let { Subtypes.layoutsMappedByLanguage(it) }
        .map {
        InputLanguage(
            it.value.first().locale,
            Subtypes.getName(it.value.first()),
            it.value.first()
        )
    }
}


fun FileKind.preferenceKeyFor(locale: String): Preferences.Key<String> {
    assert(this != FileKind.Invalid)
    val locale = locale.replace("#", "H")
    return stringPreferencesKey("resource_${name}_${locale}")
}

fun FileKind.namePreferenceKeyFor(locale: String): Preferences.Key<String> {
    assert(this != FileKind.Invalid)
    val locale = locale.replace("#", "H")
    return stringPreferencesKey("resourcename_${name}_${locale}")
}

@Composable
fun SettingsImportScreen(
    metadata: SettingsExporter.CfgFileMetadata,
    onApply: () -> Unit,
    onCancel: () -> Unit,
) {
    val importing = remember { mutableStateOf(false) }
    ScrollableList {
        ScreenTitle(title = stringResource(R.string.resource_importer_import_title, stringResource(R.string.file_kind_cfg_backup)))

        if(importing.value) {
            Box(modifier = Modifier
                    .fillMaxWidth()
                    .padding(32.dp)
            ) {
                CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
            }
            Text(stringResource(R.string.resource_importer_importing_cfg), textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(16.dp, 8.dp))
        } else {
            if(metadata.isNewer) {
                Tip("⚠\uFE0F " + stringResource(R.string.resource_importer_warning_cfg_backup_newer_version))
            }
            Text(stringResource(R.string.resource_importer_file_info, metadata.dateExported.toString()),
                modifier = Modifier.padding(16.dp, 8.dp))
            Text(stringResource(R.string.resource_importer_warning_cfg_backup_is_destructive2),
                modifier = Modifier.padding(16.dp, 8.dp))
            Spacer(modifier = Modifier.height(32.dp))
            NavigationItem(
                title = stringResource(R.string.resource_importer_import_button),
                style = NavigationItemStyle.MiscNoArrow,
                navigate = {
                    onApply()
                    importing.value = true
                }
            )
            NavigationItem(
                title = stringResource(R.string.resource_importer_cancel_button),
                style = NavigationItemStyle.MiscNoArrow,
                navigate = {
                    onCancel()
                }
            )
        }
    }
}

@Composable
fun ImportScreen(
    fileKind: FileKindAndInfo,
    onApply: (FileKindAndInfo, InputMethodSubtype) -> Unit,
    onCancel: () -> Unit,
    error: String = ""
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val importing = remember { mutableStateOf(false) }
    val importingLanguage = remember { mutableStateOf("") }
    ScrollableList {
        ScreenTitleWithIcon(title = stringResource(R.string.resource_importer_import_title, fileKind.kind.kindTitle(resources)), painter = painterResource(id = fileKind.kind.icon()))
        if (error.isNotEmpty()) {
            Text(error, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(16.dp, 8.dp))
        }

        if(fileKind.kind == FileKind.Invalid) {
            if(fileKind.invalidKindHint == InvalidFileHint.ImportedWordListInsteadOfDict) {
                Text(stringResource(R.string.resource_importer_error_wordlist_1))
                Tip(stringResource(R.string.resource_importer_error_wordlist_2))
            } else {
                Text(stringResource(R.string.resource_importer_error_invalid_fiile))
            }

            NavigationItem(
                title = stringResource(R.string.resource_importer_cancel_button),
                style = NavigationItemStyle.MiscNoArrow,
                navigate = {
                    onCancel()
                }
            )
        } else {
            fileKind.name?.let {
                Text(stringResource(R.string.resource_importer_file_info, it), modifier = Modifier.padding(16.dp, 8.dp))
                Spacer(modifier = Modifier.height(32.dp))
            }

            if(importing.value && error.isEmpty()) {
                Box(modifier = Modifier
                    .fillMaxWidth()
                    .padding(32.dp)) {
                    CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                }
                Text(stringResource(R.string.resource_importer_importing, importingLanguage.value), textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            } else {
                Text(
                    stringResource(R.string.resource_importer_select_language),
                    modifier = Modifier.padding(16.dp, 8.dp)
                )

                val languages = getActiveLanguages(context).let {
                    if(fileKind.locale != null) {
                        it.filter { it.tag.lowercase() == fileKind.locale.lowercase() || it.tag.split("_")[0].lowercase() == fileKind.locale.split("_")[0].lowercase() }.let {
                            if(it.isEmpty()) {
                                Tip("⚠\uFE0F " +
                                    stringResource(
                                        R.string.resource_importer_warning_language_missing,
                                        fileKind.locale
                                    ))
                                getActiveLanguages(context)
                            } else {
                                it
                            }
                        }
                    } else {
                        it
                    }
                }

                languages.forEach {
                    NavigationItem(
                        title = "${it.name} (${it.tag})",
                        style = NavigationItemStyle.Misc,
                        navigate = {
                            importing.value = true
                            importingLanguage.value = it.name
                            onApply(fileKind, it.inputMethodSubtype)
                        }
                    )
                }
            }
        }
    }
}

enum class FileKind {
    VoiceInput,
    Transformer,
    Dictionary,
    Invalid;

    fun getAddonUrlForLocale(locale: Locale?): String {
        return when(this) {
            VoiceInput -> "https://keyboard.futo.tech/voice-input-models?locale=${locale?.toLanguageTag() ?: ""}"
            Transformer -> "https://keyboard.futo.tech/models?locale=${locale?.toLanguageTag() ?: ""}"
            Dictionary -> "https://keyboard.futo.tech/dictionaries?locale=${locale?.toLanguageTag() ?: ""}"
            Invalid -> "https://keyboard.futo.tech/"
        }
    }
}

fun FileKind.kindTitle(resources: Resources): String {
    return resources.getString(when(this) {
        FileKind.VoiceInput -> R.string.file_kind_voice_input_model
        FileKind.Transformer -> R.string.file_kind_transformer_model
        FileKind.Dictionary -> R.string.file_kind_dictionary
        FileKind.Invalid -> R.string.file_kind_invalid_file
    })
}

fun FileKind.icon(): Int {
    return when(this) {
        FileKind.VoiceInput -> R.drawable.mic
        FileKind.Transformer -> R.drawable.cpu
        FileKind.Dictionary -> R.drawable.book
        FileKind.Invalid -> R.drawable.close
    }
}

fun FileKind.extension(): String {
    return when(this) {
        FileKind.VoiceInput -> ".bin"
        FileKind.Transformer -> ".gguf"
        FileKind.Dictionary -> ".dict"
        FileKind.Invalid -> ""
    }
}

enum class InvalidFileHint {
    ImportedWordListInsteadOfDict
}

data class FileKindAndInfo(
    val kind: FileKind,
    val name: String?,
    val locale: String?,
    val forceLocale: String? = null,
    val invalidKindHint: InvalidFileHint? = null
)

private fun parseDictionaryMetadataKV(inputStream: InputStream): Map<String, String>? {
    while (inputStream.available() > 0) {
        val v = inputStream.read()
        if(v == -1) {
            return null
        } else if (v == 'd'.code) {
            if (inputStream.read() == 'a'.code
                && inputStream.read() == 't'.code
                && inputStream.read() == 'e'.code
                && inputStream.read() == 0x1F
            ) {
                break
            } else {
                continue
            }
        }
    }

    val readUntilSeparator = {
        val codes: MutableList<Int> = mutableListOf()
        while(true) {
            val v = inputStream.read()
            if(v == -1) {
                break
            } else if(v == 0x1F) {
                break
            } else if(v == 0) {
                // 3 byte character
                // not 100% sure it's correct to compare to 0 here, but seems to work usually
                val v1 = v
                val v2 = inputStream.read()
                val v3 = inputStream.read()

                // sanity check
                if(v2 == -1 || v3 == -1 || v2 == 0x1F || v3 == 0x1F) break

                codes.add((v1 shl 16) or (v2 shl 8) or (v3))
            } else {
                codes.add(v)
            }
        }

        String(codes.toIntArray(), 0, codes.size)
    }

    val keyValueList = mutableMapOf(
        "date" to readUntilSeparator()
    )

    while(true) {
        val key = readUntilSeparator()
        val value = readUntilSeparator()

        if(key.isBlank() || value.isBlank()) {
            break
        }

        keyValueList[key] = value

        if(key == "version") {
            break
        }
    }

    return keyValueList
}

data class DetectedUserDictFile(
    val kind: String,
    val name: String,
    val locale: Locale,
    val encoding: Charset?,
    val offset: Int = 0
)

private fun detectJapaneseUserDictInner(
    firstLine: String,
    inputStream: InputStream, // this is already positioned at the start of next line
    charset: Charset? // if null, it's either UTF-8 or SHIFT_JIS. otherwise it may be set to UTF-16LE, UTF-16BE, UTF-8
): DetectedUserDictFile? {
    val l = firstLine.lowercase()

    val msIme = l.startsWith("!microsoft ime")
    val tango = l.startsWith("!!atok_tango_text_header")
    val gboard = l.startsWith("#gboard dictionary version:1")
    if(!msIme && !tango && !gboard) return null

    val lines = mutableListOf<String>()
    val charset = charset ?: run {
        // Guess charset if we don't already know from BOM. Defaults to UTF-8 unless an encoding error is encountered.
        val bytes = inputStream.readBytes()

        val utf8 = Charset.forName("UTF-8")
        val shift = Charset.forName("Shift_JIS")

        var guess = utf8

        try {
            guess.newDecoder().decode(ByteBuffer.wrap(bytes))
        }catch(e: Exception) {
            guess = shift
        }

        try {
            val decoded = guess.newDecoder().decode(ByteBuffer.wrap(bytes))
            lines.addAll(decoded.toString().split('\n'))
        } catch(e: Exception) {
            Log.e("JapaneseDictionaryImport", "Failed to decode file with neither UTF-8 nor SHIFT_JIS, rejecting file as illegal!")
            return null
        }

        guess
    }

    // read 10 lines if not filled in already during guess
    if(lines.isEmpty()) {
        val reader = BufferedReader(InputStreamReader(inputStream, charset!!))
        for (i in 0..10) {
            lines += reader.readLine() ?: break
        }
    }

    val kind = when {
        msIme -> "msime"
        tango -> "tango"
        else -> "gboard"
    }

    val name = when {
        msIme -> {
            lines.firstOrNull { it.startsWith("!user dictionary name:", ignoreCase = true) }
                ?.substringAfter(':')
                ?.trim()
                    ?: lines.firstOrNull { it.startsWith("!output file name:", ignoreCase = true) }
                        ?.substringAfter(':')
                        ?.trim()
                    ?: "msime"
        }
        tango -> {
            lines.firstOrNull { it.startsWith("!!対象辞書;", ignoreCase = true) }
                ?.substringAfter(';')
                ?.trim()
                ?: "tango"
        }
        else -> "Gboard"
    }

    return DetectedUserDictFile(kind, name, Locale.JAPANESE, charset)
}

internal fun detectJapaneseUserDict(inputStream: InputStream): DetectedUserDictFile? {
    val header = ByteArray(4)
    inputStream.read(header)

    // charset to offset
    val encodingAndOffset = when {
        (header[0] == 0xFF.toByte() && header[1] == 0xFE.toByte()) -> Charset.forName("UTF-16LE") to 2
        (header[0] == 0xFE.toByte() && header[1] == 0xFF.toByte()) -> Charset.forName("UTF-16BE") to 2
        (header[0] == 0xEF.toByte() && header[1] == 0xBB.toByte() && header[2] == 0xBF.toByte())
                -> Charset.forName("UTF-8") to 3

        else -> {
            // will detect either UTF-8 or SHIFT_JIS later
            null to 0
        }
    }

    // read only the first line to confirm it's a dictionary file
    // We want to avoid reading the full thing into memory until we're sure it's a dictionary,
    // in case user supplied garbage
    val firstLine = mutableListOf(header)
    while(true) {
        val nextByte = inputStream.read().toByte()
        firstLine.add(byteArrayOf(nextByte))
        if(nextByte == 0x0A.toByte()) break

        // First line should never exceed 500 bytes
        if(firstLine.size > 500) return null
    }

    // tail byte
    if(encodingAndOffset.first?.name() == "UTF-16LE") firstLine.add(byteArrayOf(inputStream.read().toByte()))

    val firstLineData = firstLine.reduce { s, t -> s + t }.let {
        it.copyOfRange(encodingAndOffset.second, it.size)
    }

    if(encodingAndOffset.first == null && !firstLineData.all { it > 0x00 && it <= 0x7F }) return null
    val firstLineBb = ByteBuffer.wrap(firstLineData)

    val firstLineStr = try {
        (encodingAndOffset.first ?: Charset.forName("ASCII")).newDecoder().decode(firstLineBb).toString()
    } catch(e: Exception) {
        return null
    }
    return detectJapaneseUserDictInner(firstLineStr, inputStream, encodingAndOffset.first)?.copy(offset = encodingAndOffset.second)
}

fun determineFileKind(inputStream: InputStream): FileKindAndInfo {
    val array = ByteArray(4)
    inputStream.read(array)

    val voiceInputMagic = 0x6c6d6767.toUInt()
    val transformerMagic = 0x47475546.toUInt()
    val dictionaryMagic = 0x9bc13afe.toUInt()
    val mozcMagic = 0xef4d4f5a.toUInt()

    val magic = ByteBuffer.wrap(array).getInt().toUInt()

    return when {
        magic == voiceInputMagic -> FileKindAndInfo(FileKind.VoiceInput, null, null)
        magic == transformerMagic -> FileKindAndInfo(FileKind.Transformer, null, null)
        magic == mozcMagic -> {
            FileKindAndInfo(
                FileKind.Dictionary,
                // TODO: Dont hardcode name? No metadata in file to tell name, but we could try hashing etc
                name = "日本語辞書",
                locale = "ja"
            )
        }
        magic == dictionaryMagic -> {
            val metadata = parseDictionaryMetadataKV(inputStream)

            FileKindAndInfo(
                FileKind.Dictionary,
                name = metadata?.get("description"),
                locale = metadata?.get("locale")
            )
        }

        (magic == 0x1f8b0808.toUInt()) || (magic == 0x1f8b0800.toUInt()) || (magic == 0x64696374.toUInt()) ->
            FileKindAndInfo(FileKind.Invalid, null, null, invalidKindHint = InvalidFileHint.ImportedWordListInsteadOfDict)

        else -> FileKindAndInfo(FileKind.Invalid, null, null)
    }
}

object ResourceHelper {
    val BuiltInVoiceInputFallbacks = mapOf(
        "en" to BUILTIN_ENGLISH_MODEL
    )

    private fun localePreferenceKeys(
        locale: Locale,
        additionalLocaleStrings: Set<String> = emptySet()
    ): List<String> {
        val country = locale.country
        val language = locale.language
        return buildList {
            add(locale.toString())
            add(locale.toLanguageTag().replace('-', '_'))
            add(language)
            add("${language}_${country.ifEmpty { language }}")
            add("${language.lowercase()}_${country.ifEmpty { language }.uppercase()}")
            addAll(additionalLocaleStrings)
        }.filter { it.isNotBlank() }.distinct()
    }

    private fun activeLocaleStrings(subtypeStrings: Set<String>): Map<Locale, Set<String>> {
        val result = mutableMapOf<Locale, MutableSet<String>>()
        subtypeStrings.forEach { serializedSubtype ->
            val localeString = serializedSubtype.substringBefore(':')
            val locale = Subtypes.getLocale(localeString)
            result.getOrPut(locale) { mutableSetOf() }.add(localeString)
        }
        return result
    }

    private fun activeLocaleStringsForLocale(context: Context, locale: Locale): Set<String> {
        return context.getSettingBlocking(SubtypesSetting)
            .map { it.substringBefore(':') }
            .filter { Subtypes.getLocale(it) == locale }
            .toSet()
    }

    private fun preferenceKeysForLocale(
        context: Context,
        locale: Locale,
        additionalLocaleStrings: Set<String> = emptySet()
    ): List<String> {
        return localePreferenceKeys(
            locale, additionalLocaleStrings + activeLocaleStringsForLocale(context, locale)
        )
    }

    private fun activeLocales(context: Context): List<Locale> {
        return activeLocaleStrings(context.getSettingBlocking(SubtypesSetting)).keys.toList()
    }

    private fun resourceEntriesForLocale(
        context: Context,
        locale: Locale,
        kind: FileKind,
        additionalLocaleStrings: Set<String> = emptySet()
    ): List<Pair<String, String>> {
        return preferenceKeysForLocale(context, locale, additionalLocaleStrings).mapNotNull { key ->
            val value = context.getSetting(kind.preferenceKeyFor(key), "")
            if (value.isBlank()) null else key to value
        }
    }

    private fun resolveResourceEntry(
        context: Context,
        locale: Locale,
        kind: FileKind,
        additionalLocaleStrings: Set<String> = emptySet()
    ): Pair<String, String>? {
        return preferenceKeysForLocale(context, locale, additionalLocaleStrings).firstNotNullOfOrNull { key ->
            val value = context.getSetting(kind.preferenceKeyFor(key), "")
            if (value.isBlank()) null else key to value
        }
    }

    private fun remainingPreferenceKeys(
        remainingSubtypeStrings: Set<String>
    ): Set<String> {
        return activeLocaleStrings(remainingSubtypeStrings).flatMap { (locale, localeStrings) ->
            localePreferenceKeys(locale, localeStrings)
        }.toSet()
    }

    private fun clearResourcePreferences(
        context: Context,
        locale: Locale,
        kind: FileKind,
        additionalLocaleStrings: Set<String> = emptySet(),
        remainingSubtypeStrings: Set<String>? = null
    ) {
        val remainingKeys = remainingSubtypeStrings?.let(::remainingPreferenceKeys).orEmpty()
        preferenceKeysForLocale(context, locale, additionalLocaleStrings)
            .filter { it !in remainingKeys }
            .forEach { key ->
                context.setSettingBlocking(kind.preferenceKeyFor(key), "")
                context.setSettingBlocking(kind.namePreferenceKeyFor(key), "")
            }
    }

    private fun clearVoiceInputPreferences(
        context: Context,
        locale: Locale,
        additionalLocaleStrings: Set<String> = emptySet(),
        remainingSubtypeStrings: Set<String>? = null
    ) {
        val remainingKeys = remainingSubtypeStrings?.let(::remainingPreferenceKeys).orEmpty()
        preferenceKeysForLocale(context, locale, additionalLocaleStrings)
            .filter { it !in remainingKeys }
            .forEach { key ->
                context.setSettingBlocking(voiceInputEnginePreferenceKeyFor(key), VOICE_INPUT_ENGINE_NONE)
                context.setSettingBlocking(tinyASRPackPreferenceKeyFor(key), "")
                context.setSettingBlocking(tinyASRPackNamePreferenceKeyFor(key), "")
            }
    }

    private fun deleteTinyASRPackFiles(context: Context, selection: TinyASRPackSelection) {
        val directory = File(context.filesDir, "tinyasr")
        val remote = selection.pack.remote()
        listOf(
            File(directory, remote.outputName),
            File(directory, remote.outputName + ".sha256"),
            File(directory, remote.fileName + ".download"),
            File(directory, remote.fileName + ".import"),
            File(directory, remote.outputName + ".download")
        ).forEach { it.delete() }
    }

    private fun deleteImportedFilesForRemovedLanguage(
        context: Context,
        locale: Locale,
        kind: FileKind,
        additionalLocaleStrings: Set<String>,
        remainingSubtypeStrings: Set<String>
    ) {
        val otherValues = activeLocaleStrings(remainingSubtypeStrings).mapNotNull { (otherLocale, localeStrings) ->
            resolveResourceEntry(context, otherLocale, kind, localeStrings)?.second
        }.toSet()

        val removedValues = resourceEntriesForLocale(context, locale, kind, additionalLocaleStrings)
            .map { it.second }
        unreferencedModels(removedValues, otherValues).forEach { value ->
            File(context.getExternalFilesDir(null), value).delete()
        }
        clearResourcePreferences(
            context, locale, kind, additionalLocaleStrings, remainingSubtypeStrings
        )
    }

    private fun deleteTinyASRPackForRemovedLanguage(
        context: Context,
        locale: Locale,
        additionalLocaleStrings: Set<String>,
        remainingSubtypeStrings: Set<String>
    ) {
        val selection = findTinyASRSelection(context, locale, additionalLocaleStrings) ?: return
        val remainingPacks = activeLocaleStrings(remainingSubtypeStrings).mapNotNull { (otherLocale, localeStrings) ->
            if (getVoiceInputEngine(context, otherLocale, localeStrings) == VOICE_INPUT_ENGINE_TINYASR) {
                findTinyASRSelection(context, otherLocale, localeStrings)?.pack?.fileName
            } else {
                null
            }
        }.toSet()
        if (unreferencedModels(setOf(selection.pack.fileName), remainingPacks).isNotEmpty()) {
            deleteTinyASRPackFiles(context, selection)
        }
    }

    private fun deleteTransformerForRemovedLanguage(
        context: Context,
        locale: Locale,
        remainingSubtypeStrings: Set<String>
    ) {
        val activeLocales = activeLocaleStrings(remainingSubtypeStrings).keys
        if (activeLocales.any { it.language == locale.language }) return

        val options = context.getSetting(MODEL_OPTION_KEY)
        val prefix = "${locale.language}:"
        val removedOptions = options.filter { it.startsWith(prefix) }
        if (removedOptions.isEmpty()) return

        val remainingOptions = options.filterNot { it.startsWith(prefix) }.toMutableSet()
        if (locale.language == "en" && remainingOptions.none { it.startsWith("en:") }) {
            remainingOptions.add("en:$BASE_MODEL_NAME")
        }
        context.setSettingBlocking(MODEL_OPTION_KEY.key, remainingOptions)
        val remainingModels = remainingOptions.map { it.substringAfter(':', "") }.toSet()
        unreferencedModels(
            removedOptions.map { it.substringAfter(':', "") }, remainingModels
        ).forEach { modelName ->
            if (modelName != BASE_MODEL_NAME && modelName != DEPRECATED_MODEL_NAME) {
                File(ModelPaths.getModelDirectory(context), "$modelName.gguf").delete()
            }
        }
        runBlocking { ModelPaths.signalReloadModels() }
    }

    fun deleteResourcesForRemovedLanguage(
        context: Context,
        locale: Locale,
        additionalLocaleStrings: Set<String> = emptySet(),
        remainingSubtypeStrings: Set<String> = context.getSettingBlocking(SubtypesSetting)
    ) {
        deleteImportedFilesForRemovedLanguage(
            context, locale, FileKind.VoiceInput, additionalLocaleStrings, remainingSubtypeStrings
        )
        deleteImportedFilesForRemovedLanguage(
            context, locale, FileKind.Dictionary, additionalLocaleStrings, remainingSubtypeStrings
        )
        deleteTinyASRPackForRemovedLanguage(
            context, locale, additionalLocaleStrings, remainingSubtypeStrings
        )
        deleteTransformerForRemovedLanguage(context, locale, remainingSubtypeStrings)
        clearResourcePreferences(
            context, locale, FileKind.Transformer, additionalLocaleStrings, remainingSubtypeStrings
        )
        clearVoiceInputPreferences(
            context, locale, additionalLocaleStrings, remainingSubtypeStrings
        )
        GlobalIMEMessage.tryEmit(IMEMessage.ReloadResources)
    }

    fun findKeyForLocaleAndKind(context: Context, locale: Locale, kind: FileKind): String? {
        return preferenceKeysForLocale(context, locale).firstNotNullOfOrNull { key ->
            context.getSetting(kind.preferenceKeyFor(key), "").ifEmpty { null }?.let { key }
        }
    }

    fun findFileForKind(context: Context, locale: Locale, kind: FileKind): File? {
        val key = findKeyForLocaleAndKind(context, locale, kind) ?: return null

        val settingValue: String = context.getSetting(kind.preferenceKeyFor(key), "")

        val file = File(context.getExternalFilesDir(null), settingValue)

        if(!file.exists()) {
            return null
        }

        return file
    }

    fun findTinyASRSelection(
        context: Context,
        locale: Locale,
        additionalLocaleStrings: Set<String> = emptySet()
    ): TinyASRPackSelection? {
        val selectedLanguage = preferenceKeysForLocale(context, locale, additionalLocaleStrings).firstNotNullOfOrNull { key ->
            context.getSetting(tinyASRPackPreferenceKeyFor(key), "").ifEmpty { null }
        }
        val selectedPackName = preferenceKeysForLocale(context, locale, additionalLocaleStrings)
            .firstNotNullOfOrNull { key ->
                context.getSetting(tinyASRPackNamePreferenceKeyFor(key), "").ifEmpty { null }
            }
        val selectedPack = selectedPackName?.let { name ->
            TINYASR_PACKS.firstOrNull { it.fileName.equals(name, ignoreCase = true) }
        }
        if (selectedPack != null && selectedLanguage != null) {
            return TinyASRPackSelection(
                selectedPack,
                selectedPack.languages.firstOrNull { it.equals(selectedLanguage, ignoreCase = true) }
                    ?: selectedPack.languages.first()
            )
        }
        return selectedLanguage?.let { tinyASRSelectionForLanguage(it) }
            ?: tinyASRSelectionForLocale(locale)
    }

    fun getVoiceInputEngine(
        context: Context,
        locale: Locale,
        additionalLocaleStrings: Set<String> = emptySet()
    ): String {
        val preferred = preferenceKeysForLocale(context, locale, additionalLocaleStrings).firstNotNullOfOrNull { key ->
            context.getSetting(voiceInputEnginePreferenceKeyFor(key), "").ifEmpty { null }
        } ?: ""
        if (preferred == VOICE_INPUT_ENGINE_NONE) return VOICE_INPUT_ENGINE_NONE
        if (preferred.isNotEmpty()) return preferred

        val tinyASRSelection = findTinyASRSelection(context, locale, additionalLocaleStrings)
        return if (tinyASRSelection != null && TinyASRModelLoader(tinyASRSelection).exists(context)) {
            VOICE_INPUT_ENGINE_TINYASR
        } else {
            VOICE_INPUT_ENGINE_WHISPER
        }
    }

    fun tryFindingVoiceInputModelForLocale(context: Context, locale: Locale): ModelLoader? {
        val engine = getVoiceInputEngine(context, locale)
        if (engine == VOICE_INPUT_ENGINE_NONE) return null
        if (engine == VOICE_INPUT_ENGINE_TINYASR) {
            val selection = findTinyASRSelection(context, locale) ?: return null
            return TinyASRModelLoader(selection).takeIf { it.exists(context) }
        }

        val file = runBlocking { findFileForKind(context, locale, FileKind.VoiceInput) }
            ?: return BuiltInVoiceInputFallbacks[locale.language]

        return ModelFileFile(R.string.settings_external_model_name, file)
    }

    fun tinyASRModelNameForLocale(context: Context, locale: Locale): String? {
        if (getVoiceInputEngine(context, locale) != VOICE_INPUT_ENGINE_TINYASR) return null
        val selection = findTinyASRSelection(context, locale) ?: return null
        if (!TinyASRModelLoader(selection).exists(context)) return null

        val languageName = Locale.forLanguageTag(selection.language).getDisplayName()
            .ifEmpty { selection.language }
        return "$languageName (TinyASR)"
    }

    private fun languageForPack(
        pack: TinyASRPack,
        locale: Locale,
        preferredLanguage: String? = null
    ): String? {
        val detectedLanguage = tinyASRSelectionForLocale(locale)?.language
        return pack.languages.firstOrNull { language ->
            language.equals(preferredLanguage, ignoreCase = true) ||
                    language.equals(detectedLanguage, ignoreCase = true) ||
                    language.equals(locale.language, ignoreCase = true) ||
                    language.equals(locale.toLanguageTag(), ignoreCase = true)
        }
    }

    private fun setTinyASRSelection(context: Context, locale: Locale, selection: TinyASRPackSelection) {
        val subtypeLocaleStrings = context.getSettingBlocking(SubtypesSetting)
            .map { it.substringBefore(':') }
            .filter { Subtypes.getLocale(it) == locale }
            .toSet()
        (preferenceKeysForLocale(context, locale) + subtypeLocaleStrings).distinct().forEach { key ->
            context.setSettingBlocking(tinyASRPackPreferenceKeyFor(key), selection.language)
            context.setSettingBlocking(tinyASRPackNamePreferenceKeyFor(key), selection.pack.fileName)
            context.setSettingBlocking(voiceInputEnginePreferenceKeyFor(key), VOICE_INPUT_ENGINE_TINYASR)
        }
    }

    fun selectTinyASRImport(
        context: Context,
        remote: TinyASRRemoteFile,
        locale: Locale? = null,
        selection: TinyASRPackSelection? = null
    ) {
        val pack = TINYASR_PACKS.firstOrNull {
            it.remoteFileName.equals(remote.fileName, ignoreCase = true)
        } ?: return

        if (locale != null && selection != null) {
            val language = languageForPack(pack, locale, selection.language) ?: pack.languages.first()
            setTinyASRSelection(context, locale, TinyASRPackSelection(pack, language))
            return
        }

        val locales = locale?.let { listOf(it) } ?: activeLocales(context)
        val localesWithSavedSelection = locales.filter { locale ->
            preferenceKeysForLocale(context, locale).any { key ->
                val selectedLanguage = context.getSetting(tinyASRPackPreferenceKeyFor(key), "")
                selectedLanguage.isNotEmpty() &&
                        tinyASRSelectionForLanguage(selectedLanguage)?.pack?.fileName == pack.fileName
            }
        }
        val targetLocales = localesWithSavedSelection.ifEmpty {
            locales.filter { languageForPack(pack, it) != null }
        }

        targetLocales.forEach { locale ->
            val preferredLanguage = preferenceKeysForLocale(context, locale).firstNotNullOfOrNull { key ->
                context.getSetting(tinyASRPackPreferenceKeyFor(key), "").ifEmpty { null }
            }
            val language = languageForPack(pack, locale, preferredLanguage) ?: pack.languages.first()
            setTinyASRSelection(context, locale, TinyASRPackSelection(pack, language))
        }
    }

    fun tryOpeningCustomMainDictionaryForLocale(context: Context, locale: Locale): ReadOnlyBinaryDictionary? {
        val file = runBlocking { findFileForKind(context, locale, FileKind.Dictionary) } ?: return null

        return ReadOnlyBinaryDictionary(
            file.absolutePath,
            0,
            file.length(),
            false,
            locale,
            Dictionary.TYPE_MAIN
        )
    }

    fun deleteResourceForLanguage(context: Context, kind: FileKind, locale: Locale) {
        val remainingSubtypeStrings = context.getSettingBlocking(SubtypesSetting).filter { serializedSubtype ->
            Subtypes.getLocale(serializedSubtype.substringBefore(':')) != locale
        }.toSet()

        when (kind) {
            FileKind.VoiceInput -> {
                deleteImportedFilesForRemovedLanguage(
                    context, locale, kind, emptySet(), remainingSubtypeStrings
                )
                if (getVoiceInputEngine(context, locale) == VOICE_INPUT_ENGINE_TINYASR) {
                    deleteTinyASRPackForRemovedLanguage(
                        context, locale, emptySet(), remainingSubtypeStrings
                    )
                }
                clearVoiceInputPreferences(
                    context, locale, remainingSubtypeStrings = remainingSubtypeStrings
                )
            }
            FileKind.Dictionary -> {
                deleteImportedFilesForRemovedLanguage(
                    context, locale, kind, emptySet(), remainingSubtypeStrings
                )
            }
            FileKind.Transformer -> {
                deleteTransformerForRemovedLanguage(context, locale, remainingSubtypeStrings)
                clearResourcePreferences(
                    context, locale, kind, remainingSubtypeStrings = remainingSubtypeStrings
                )
            }
            FileKind.Invalid -> Unit
        }

        GlobalIMEMessage.tryEmit(IMEMessage.ReloadResources)
    }
}

// format: relativepath:locale
//  jawords1.txt:ja
//  ja_JPwords1.txt:ja_JP
val ImportedUserDictFilesSetting = SettingsKey(
    stringSetPreferencesKey("imported_user_dict_files"),
    setOf()
)

fun getImportedUserDictFilesForLocale(context: Context, locale: Locale?): List<Pair<File, String>> {
    val setting = context.getSetting(ImportedUserDictFilesSetting)
    return setting.filter {
        locale == null || (localeFromString(it.split(':', limit = 2)[1]).language == locale.language)
    }.map {
        val file = it.split(':', limit = 2)[0]
        val name = file.split(' ', limit = 2)[0]

        File(context.getExternalFilesDir(null), file) to name
    }
}

suspend fun removeImportedUserDictFile(context: Context, value: Pair<File, String>) {
    val setting = context.getSetting(ImportedUserDictFilesSetting).filter {
        !it.startsWith(value.first.name)
    }.toSet()
    value.first.delete()
    context.setSetting(ImportedUserDictFilesSetting.key, setting)
    GlobalIMEMessage.tryEmit(IMEMessage.ReloadResources)
}

sealed class ItemBeingImported {
    data class LanguageResource(val v: FileKindAndInfo) : ItemBeingImported()
    data class SettingsBackup(val v: SettingsExporter.CfgFileMetadata) : ItemBeingImported()
    data class UserDictFile(val v: DetectedUserDictFile) : ItemBeingImported()
    data class CustomTheme(val v: ZipThemes.ThemeMetadataResult) : ItemBeingImported()
    data class TinyASR(val remote: TinyASRRemoteFile) : ItemBeingImported()
}

class ImportResourceActivity : ComponentActivity() {
    companion object {
        const val EXTRA_IMPORT_LOCALE = "org.futo.inputmethod.latin.uix.IMPORT_LOCALE"
        const val EXTRA_IMPORT_TINYASR_PACK = "org.futo.inputmethod.latin.uix.IMPORT_TINYASR_PACK"
        const val EXTRA_IMPORT_TINYASR_LANGUAGE = "org.futo.inputmethod.latin.uix.IMPORT_TINYASR_LANGUAGE"
    }

    private val themeOption: MutableState<ThemeOption?> = mutableStateOf(null)
    private val itemBeingImported: MutableState<ItemBeingImported?> = mutableStateOf(null)
    private var uri: Uri? = null
    private var importLocale: Locale? = null
    private var importPack: TinyASRPackSelection? = null
    private var tinyASRImportJob: Job? = null
    private var resourceImportJob: Job? = null
    private val tinyASRImportError: MutableState<String> = mutableStateOf("")

    private fun normalizeFilename(name: String) = name.replace("/", "_").replace(":", "_").replace(" ", "_")

    private fun applyUserDictSetting(data: DetectedUserDictFile, inputMethodSubtype: InputMethodSubtype) {
        val locale = inputMethodSubtype.locale

        val contentResolver = applicationContext.contentResolver
        val openReader = {
            contentResolver.openInputStream(uri!!)!!.apply {
                read(ByteArray(data.offset))
            }.bufferedReader(data.encoding!!)
        }

        // 1. Compute filename
        val md = MessageDigest.getInstance("SHA-1")
        val utfCharSet = Charset.forName("UTF-8")
        openReader().use { inputStream ->
            val buffer = CharArray(8192)
            var read = inputStream.read(buffer)
            while(read > 0) {
                val str = String(buffer, 0, read)
                md.update(utfCharSet.encode(str))
                read = inputStream.read(buffer)
            }
        }

        @OptIn(ExperimentalStdlibApi::class)
        val digest = md.digest().toHexString()
        val fileName = "${normalizeFilename(data.name)} $locale $digest.txt"

        // 2. Copy file
        val outputFile = File(applicationContext.getExternalFilesDir(null), fileName)
        if(outputFile.exists()) { outputFile.delete() }

        openReader().use { inputStream ->
            outputFile.outputStream().bufferedWriter().use { outputStream ->
                inputStream.copyTo(outputStream)
            }
        }

        // 3. Update reference
        lifecycleScope.launch {
            withContext(Dispatchers.IO) {
                val currSetting = applicationContext.getSetting(ImportedUserDictFilesSetting)
                val updatedSetting = currSetting + setOf(
                    "$fileName:$locale"
                )
                applicationContext.setSetting(
                    ImportedUserDictFilesSetting.key,
                    updatedSetting
                )
            }

            GlobalIMEMessage.tryEmit(IMEMessage.ReloadResources)
            finish()
        }
    }

    private fun copyImportToFile(importUri: Uri, outputFile: File) {
        val parent = outputFile.parentFile ?: throw IOException("Invalid output directory")
        val uniqueId = System.nanoTime()
        val temporaryFile = File(parent, "${outputFile.name}.$uniqueId.import")
        val backupFile = File(parent, "${outputFile.name}.$uniqueId.backup")
        try {
            contentResolver.openInputStream(importUri)?.use { inputStream ->
                temporaryFile.outputStream().buffered().use { outputStream ->
                    inputStream.copyTo(outputStream, 1024)
                }
            } ?: throw IOException("Could not open imported file")

            if (outputFile.exists() && !outputFile.renameTo(backupFile)) {
                throw IOException("Could not replace ${outputFile.name}")
            }
            if (!temporaryFile.renameTo(outputFile)) {
                if (backupFile.exists()) backupFile.renameTo(outputFile)
                throw IOException("Could not move imported file into place")
            }
            backupFile.delete()
        } finally {
            temporaryFile.delete()
            if (!outputFile.exists() && backupFile.exists()) backupFile.renameTo(outputFile)
        }
    }

    private fun applySetting(fileKind: FileKindAndInfo, inputMethodSubtype: InputMethodSubtype) {
        val item = itemBeingImported.value
        if(item is ItemBeingImported.UserDictFile) {
            return applyUserDictSetting(item.v, inputMethodSubtype)
        }

        if(item == null) return

        val locale = fileKind.forceLocale ?: inputMethodSubtype.locale
        val importUri = uri ?: return
        val sanitizedLocaleForFilename = locale.replace("#", "H")
        val outputFileName = "${fileKind.kind.name.lowercase()}_$sanitizedLocaleForFilename${fileKind.kind.extension()}"

        resourceImportJob?.cancel()
        resourceImportJob = lifecycleScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    if (fileKind.kind == FileKind.Transformer) {
                        val outputFile = File(ModelPaths.getModelDirectory(applicationContext), outputFileName)
                        copyImportToFile(importUri, outputFile)
                        val language = localeFromString(locale).language
                        ModelPaths.updateModelOption(applicationContext, language, outputFile)
                    } else {
                        val outputFile = File(applicationContext.getExternalFilesDir(null), outputFileName)
                        copyImportToFile(importUri, outputFile)

                        applicationContext.setSetting(
                            fileKind.kind.preferenceKeyFor(locale),
                            outputFileName
                        )
                        if (fileKind.kind == FileKind.VoiceInput) {
                            applicationContext.setSetting(
                                voiceInputEnginePreferenceKeyFor(locale),
                                VOICE_INPUT_ENGINE_WHISPER
                            )
                            applicationContext.setSetting(
                                voiceInputEnginePreferenceKeyFor(localeFromString(locale)),
                                VOICE_INPUT_ENGINE_WHISPER
                            )
                        }
                        fileKind.name?.let {
                            applicationContext.setSetting(
                                fileKind.kind.namePreferenceKeyFor(locale),
                                it
                            )
                        }
                    }
                }
                GlobalIMEMessage.tryEmit(IMEMessage.ReloadResources)
                finish()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                tinyASRImportError.value = e.message ?: e.javaClass.simpleName
            }
        }
    }


    @Composable
    private fun InnerScreen() = itemBeingImported.value.let { item -> when(item) {
        is ItemBeingImported.CustomTheme -> {
            ScrollableList {
                ScreenTitleWithIcon(
                    stringResource(R.string.theme_customizer_import_custom_theme_menu_title),
                    painterResource(R.drawable.themes)
                )

                val errors = item.v.config?.errors ?: ""
                if(item.v.meta.isNewer || errors.isNotEmpty()) {
                    Tip("⚠\uFE0F " + stringResource(R.string.theme_settings_warning_newer_version))
                }

                if(errors.isNotEmpty()) {
                    Text("${errors}", style = DebugLabel)
                }

                if(item.v.config == null) {
                    Text("Error parsing theme:\n" + (item.v.error ?: "?"))

                    Button(onClick = {
                        finish()
                    }) {
                        Text("Close")
                    }
                } else {
                    Text(
                        stringResource(
                            R.string.theme_customizer_import_custom_theme_name_text,
                            item.v.config.name
                        )
                    )

                    Text(
                        stringResource(
                            R.string.theme_customizer_import_custom_theme_author_text,
                            item.v.config.author
                        )
                    )

                    Button(onClick = {
                        getInputStream()?.use {
                            ZipThemes.importTheme(applicationContext, it, item.v)
                        }
                        finish()
                    }) {
                        Text(stringResource(R.string.resource_importer_import_button))
                    }
                }
            }
        }
        is ItemBeingImported.TinyASR -> {
            ScrollableList {
                ScreenTitle(title = "Import TinyASR model")
                Text("File: ${item.remote.fileName}")
                if (tinyASRImportError.value.isNotEmpty()) {
                    Text(tinyASRImportError.value)
                }
                Button(onClick = {
                    importTinyASR(item)
                }) {
                    Text("Import")
                }
                Button(onClick = { finish() }) {
                    Text("Cancel")
                }
            }
        }
        is ItemBeingImported.LanguageResource -> {
            ImportScreen(
                fileKind = item.v,
                onApply = { fileKind, inputMethodSubtype ->
                    applySetting(
                        fileKind,
                        inputMethodSubtype
                    )
                },
                onCancel = { finish() },
                error = tinyASRImportError.value
            )
        }
        is ItemBeingImported.SettingsBackup -> {
            SettingsImportScreen(
                metadata = item.v,
                onApply = {
                    lifecycleScope.launch {
                        withContext(Dispatchers.IO) {
                            contentResolver.openInputStream(uri!!)!!.use {
                                SettingsExporter.loadSettings(
                                    this@ImportResourceActivity,
                                    it,
                                    true
                                )
                            }
                        }
                        withContext(Dispatchers.Main) {
                            finish()
                        }
                    }
                },
                onCancel = {
                    finish()
                }
            )
        }
        is ItemBeingImported.UserDictFile -> {
            val pseudoKind = FileKindAndInfo(FileKind.Dictionary, name = item.v.name, locale = item.v.locale.toString())
            ImportScreen(
                fileKind = pseudoKind,
                onApply = { fileKind, inputMethodSubtype ->
                    applySetting(
                        fileKind,
                        inputMethodSubtype
                    )
                },
                onCancel = { finish() },
                error = tinyASRImportError.value
            )
        }
        null -> {
            val pseudoKind = FileKindAndInfo(FileKind.Invalid, null, null)
            ImportScreen(
                fileKind = pseudoKind,
                onApply = { fileKind, inputMethodSubtype ->
                    applySetting(
                        fileKind,
                        inputMethodSubtype
                    )
                },
                onCancel = { finish() }
            )
        }
    } }

    private fun updateContent() {
        setContent {
            themeOption.value?.let { themeOption ->
                val themeIdx = useDataStore(key = THEME_KEY.key, default = themeOption.key)
                val theme: ThemeOption = getThemeOption(this, themeIdx.value) ?: themeOption
                UixThemeWrapper(theme.obtainColors(LocalContext.current)) {
                    StatusBarColorSetter()
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.background
                    ) {
                        Box(Modifier.safeDrawingPadding()) {
                            InnerScreen()
                        }
                    }
                }
            }
        }
    }

    private fun getInputStream(): InputStream? = try {
        uri?.let { contentResolver.openInputStream(it) }
    } catch(e: Exception) {
        null
    }

    private fun getDisplayName(): String? {
        val currentUri = uri ?: return null
        contentResolver.query(
            currentUri,
            arrayOf(OpenableColumns.DISPLAY_NAME),
            null,
            null,
            null
        )?.use { cursor ->
            val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (index >= 0 && cursor.moveToFirst()) {
                return cursor.getString(index)
            }
        }
        return currentUri.lastPathSegment
    }

    private fun detectChineseDict(input: InputStream): String? {
        var name: String? = null
        var version: Int? = null

        val success = ZipFileHelper.parseSafe(input,
            "FUTOKeyboard_ChineseDictionary_Name" to {
                name = it.decodeToString().trim()
            },
            "FUTOKeyboard_ChineseDictionary_Version" to {
                version = it.decodeToString().trim().toInt()
            }
        )

        if(name == null || version == null || !success) return null

        return name
    }

    private fun detectItemBeingImported(): ItemBeingImported? {
        val tinyASRRemote = tinyASRRemoteFileForName(getDisplayName() ?: "")
        val isGzip = getInputStream()?.use { input ->
            input.read() == 0x1f && input.read() == 0x8b
        } == true
        if (tinyASRRemote != null && isGzip) {
            return ItemBeingImported.TinyASR(tinyASRRemote)
        }

        val languageResource = getInputStream()?.use { determineFileKind(it) }
        if(languageResource != null && languageResource.kind != FileKind.Invalid) return ItemBeingImported.LanguageResource(languageResource)

        val chineseDictionary = getInputStream()?.use { detectChineseDict(it) }
        if(chineseDictionary != null) return ItemBeingImported.LanguageResource(FileKindAndInfo(
            FileKind.Dictionary, name=chineseDictionary, locale="zh", forceLocale = "zh"
        ))

        val settingsBackup = getInputStream()?.use { SettingsExporter.getCfgFileMetadata(it) }
        if(settingsBackup != null) return ItemBeingImported.SettingsBackup(settingsBackup)

        val userDictFile = getInputStream()?.use { detectJapaneseUserDict(it) }
        if(userDictFile != null) return ItemBeingImported.UserDictFile(userDictFile)

        val customTheme = getInputStream()?.use { ZipThemes.getMetadata(it) }
        if(customTheme != null) return ItemBeingImported.CustomTheme(customTheme)

        return null
    }

    private fun importTinyASR(item: ItemBeingImported.TinyASR) {
        tinyASRImportJob?.cancel()
        val importUri = uri ?: return
        tinyASRImportJob = lifecycleScope.launch {
            try {
                importTinyASRFile(applicationContext, importUri, item.remote)
                if (uri != importUri) return@launch
                ResourceHelper.selectTinyASRImport(
                    applicationContext, item.remote, importLocale, importPack
                )
                GlobalIMEMessage.tryEmit(IMEMessage.ReloadResources)
                finish()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (uri == importUri) {
                    tinyASRImportError.value = e.message ?: e.javaClass.simpleName
                }
            }
        }
    }

    private fun handleIntent(intent: Intent) {
        val newUri = intent.data ?: return
        tinyASRImportJob?.cancel()
        resourceImportJob?.cancel()
        uri = newUri
        importLocale = intent.getStringExtra(EXTRA_IMPORT_LOCALE)?.let { localeFromString(it) }
        val packFileName = intent.getStringExtra(EXTRA_IMPORT_TINYASR_PACK)
        val language = intent.getStringExtra(EXTRA_IMPORT_TINYASR_LANGUAGE)
        importPack = packFileName?.let { fileName ->
            TINYASR_PACKS.firstOrNull { it.fileName.equals(fileName, ignoreCase = true) }?.let { pack ->
                TinyASRPackSelection(pack, language ?: pack.languages.first())
            }
        }
        tinyASRImportError.value = ""
        itemBeingImported.value = detectItemBeingImported()

        val item = itemBeingImported.value
        if (item is ItemBeingImported.TinyASR) {
            importTinyASR(item)
        }
        if(item is ItemBeingImported.CustomTheme && DevAutoAcceptThemeImport) {
            if(item.v.config == null) {
                BugViewerState.pushBug(BugInfo(
                    name = "your custom theme (invalid metadata)",
                    details = item.v.error ?: "Unknown error",
                ))
                BugViewerState.triggerOpen()
            } else {
                getInputStream()?.use {
                    ZipThemes.importTheme(applicationContext, it, item.v)
                }
            }
            finish()
            return
        }
        updateContent()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val key = getSetting(THEME_KEY)
        this.themeOption.value = getThemeOption(this, key).orDefault(this)
        handleIntent(intent)

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                updateContent()
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }
}

object MissingDictionaryHelper {
    sealed class DictCheckResult {
        object CheckFailed : DictCheckResult()
        object DontShowDictNotice : DictCheckResult()
        data class ShowDictNotice(val locale: Locale, val dismissalSetting: SettingsKey<Int>) : DictCheckResult()
    }
    fun checkIfDictInstalled(context: Context): DictCheckResult {
        if(context.isDeviceLocked) return DictCheckResult.CheckFailed

        val locale = Subtypes.getLocale(Subtypes.getActiveSubtype(context))
        val hasImportedDict = ResourceHelper.findKeyForLocaleAndKind(
            context,
            locale,
            FileKind.Dictionary
        ) != null
        val hasBuiltInDict = Dictionaries.getDictionaryIfExists(context, locale, Dictionaries.DictionaryKind.Any) != null

        // These languages have an automatic prompt to download the right file on keyboard.futo.tech
        val langsWithDownloadableDictionaries = setOf(
            "ar", "hy", "as", "bn", "eu", "be", "bg", "ca", "hr", "cs", "da", "nl", "en", "eo", "fi",
            "fr", "gl", "ka", "de", "gom", "el", "gu", "he", "iw", "hi", "hu", "it", "kn", "ks", "lv",
            "lt", "lb", "mai", "ml", "mr", "nb", "or", "pl", "pt", "pa", "ro", "ru", "sa", "sat", "sr",
            "sd", "sl", "es", "sv", "ta", "te", "tok", "tcy", "tr", "uk", "ur", "af", "ar", "bn", "bg",
            "cs", "fr", "de", "he", "id", "it", "kab", "kk", "pms", "ru", "sk", "es", "uk", "vi",
            "ja", "zh"
        )

        // Typing is severely broken in these languages without the dictionary, it is vital that this message
        // is shown every time until the user downloads the dictionary
        val undismissableLanguages = setOf("ja", "zh")

        val dismissalSetting = SettingsKey(
            intPreferencesKey("dictionary_notice_dismiss_${locale.language}"),
            0
        )

        if(
            !hasImportedDict &&
            !hasBuiltInDict &&
            langsWithDownloadableDictionaries.contains(locale.language) &&
            (context.getSetting(dismissalSetting) < 15 || undismissableLanguages.contains(locale.language))
        ) {
            return DictCheckResult.ShowDictNotice(locale, dismissalSetting)
        }

        return DictCheckResult.DontShowDictNotice
    }

    class NoDictionaryNotice(
        val dismissalSetting: SettingsKey<Int>,
        val locale: Locale,
        val string: String,
        val resetNotice: () -> Unit) : ImportantNotice {
        @Composable
        override fun getText(): String {
            return string
        }

        override fun onDismiss(context: Context, auto: Boolean) {
            resetNotice()
            context.setSettingBlocking(dismissalSetting.key,
                context.getSetting(dismissalSetting) + if(auto) 1 else 5)
        }

        override fun onOpen(context: Context) {
            resetNotice()
            context.openURI(FileKind.Dictionary.getAddonUrlForLocale(locale), true)
        }
    }
}
