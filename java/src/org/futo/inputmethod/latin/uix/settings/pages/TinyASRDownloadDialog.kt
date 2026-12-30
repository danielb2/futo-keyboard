package org.futo.inputmethod.latin.uix.settings.pages

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import org.futo.inputmethod.engine.GlobalIMEMessage
import org.futo.inputmethod.engine.IMEMessage
import org.futo.inputmethod.latin.uix.setSetting
import org.futo.inputmethod.latin.uix.tinyASRPackNamePreferenceKeyFor
import org.futo.inputmethod.latin.uix.tinyASRPackPreferenceKeyFor
import org.futo.voiceinput.shared.tinyasr.TINYASR_PACKS
import org.futo.voiceinput.shared.tinyasr.TinyASRModelLoader
import org.futo.voiceinput.shared.tinyasr.TinyASRPackSelection
import org.futo.voiceinput.shared.tinyasr.tinyASRSelectionForLocale
import java.util.Locale

private enum class TinyASRDownloadState {
    Idle, Downloading, Done, Error
}

private data class TinyASRLanguageOption(
    val selection: TinyASRPackSelection,
    val displayName: String
)

private fun tinyASRLanguageDisplayName(language: String): String {
    val locale = Locale.forLanguageTag(language)
    val name = locale.getDisplayName()
    val variant = when (language) {
        "zh-Hans" -> "Simplified"
        "zh-Hant" -> "Traditional"
        "no-Bokmål" -> "Bokmål"
        "no-Nynorsk" -> "Nynorsk"
        "uz-Latn" -> "Latin"
        "uz-Cyrl" -> "Cyrillic"
        "ku-Kurmanji" -> "Kurmanji"
        "ku-Sorani" -> "Sorani"
        else -> null
    }
    return when {
        variant != null -> "$name ($variant)"
        name.isBlank() -> language
        else -> "$name ($language)"
    }
}

@Composable
fun TinyASRDownloadDialog(
    locale: Locale,
    onDismissRequest: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val options = remember {
        TINYASR_PACKS.flatMap { pack ->
            pack.languages.map { language ->
                TinyASRLanguageOption(
                    TinyASRPackSelection(pack, language),
                    tinyASRLanguageDisplayName(language)
                )
            }
        }.sortedBy { it.displayName }
    }
    val detected = remember(locale) { tinyASRSelectionForLocale(locale) }
    val defaultOption = remember(options, detected) {
        options.firstOrNull {
            it.selection.pack.fileName == detected?.pack?.fileName &&
                    it.selection.language == detected.language
        } ?: options.firstOrNull { it.selection.language == "en" }
            ?: options.first()
    }
    val selected = remember { mutableStateOf(defaultOption) }
    val state = remember { mutableStateOf(TinyASRDownloadState.Idle) }
    val errorText = remember { mutableStateOf("") }

    fun select(option: TinyASRLanguageOption) {
        selected.value = option
        state.value = TinyASRDownloadState.Idle
        errorText.value = ""
    }

    fun startDownload() {
        state.value = TinyASRDownloadState.Downloading
        errorText.value = ""
        scope.launch {
            try {
                TinyASRModelLoader(selected.value.selection).download(context)
                context.setSetting(
                    tinyASRPackPreferenceKeyFor(locale),
                    selected.value.selection.language
                )
                context.setSetting(
                    tinyASRPackNamePreferenceKeyFor(locale),
                    selected.value.displayName
                )
                GlobalIMEMessage.tryEmit(IMEMessage.ReloadResources)
                state.value = TinyASRDownloadState.Done
            } catch (e: Exception) {
                errorText.value = e.message ?: e.javaClass.simpleName
                state.value = TinyASRDownloadState.Error
            }
        }
    }

    AlertDialog(
        onDismissRequest = {
            if (state.value != TinyASRDownloadState.Downloading) onDismissRequest()
        },
        title = { Text("Download TinyASR language pack") },
        text = {
            Column {
                Text("Language: ${selected.value.displayName}")
                Spacer(modifier = Modifier.height(8.dp))

                if (state.value == TinyASRDownloadState.Downloading) {
                    CircularProgressIndicator()
                    Text("Downloading…", modifier = Modifier.padding(top = 8.dp))
                }
                if (state.value == TinyASRDownloadState.Done) {
                    Text("Downloaded successfully.")
                }
                if (state.value == TinyASRDownloadState.Error) {
                    Text(errorText.value)
                }

                Spacer(modifier = Modifier.height(8.dp))
                LazyColumn(modifier = Modifier.height(280.dp)) {
                    items(options) { option ->
                        TextButton(
                            onClick = { select(option) },
                            enabled = state.value != TinyASRDownloadState.Downloading
                        ) {
                            Text(
                                if (option == selected.value) "✓ ${option.displayName}"
                                else option.displayName
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (state.value == TinyASRDownloadState.Done) {
                        onDismissRequest()
                    } else {
                        startDownload()
                    }
                },
                enabled = state.value != TinyASRDownloadState.Downloading
            ) {
                Text(
                    when (state.value) {
                        TinyASRDownloadState.Idle -> "Download"
                        TinyASRDownloadState.Downloading -> "Downloading…"
                        TinyASRDownloadState.Done -> "Done"
                        TinyASRDownloadState.Error -> "Retry"
                    }
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismissRequest,
                enabled = state.value != TinyASRDownloadState.Downloading
            ) {
                Text("Cancel")
            }
        }
    )
}
