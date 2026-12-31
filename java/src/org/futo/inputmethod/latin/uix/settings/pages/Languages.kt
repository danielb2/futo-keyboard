package org.futo.inputmethod.latin.uix.settings.pages

import android.view.inputmethod.InputMethodSubtype
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import kotlinx.coroutines.runBlocking
import org.futo.inputmethod.latin.MultilingualBucketSetting
import org.futo.inputmethod.latin.R
import org.futo.inputmethod.latin.Subtypes
import org.futo.inputmethod.latin.SubtypesSetting
import org.futo.inputmethod.latin.uix.FileKind
import org.futo.inputmethod.latin.uix.VOICE_INPUT_ENGINE
import org.futo.inputmethod.latin.uix.VOICE_INPUT_ENGINE_NONE
import org.futo.inputmethod.latin.uix.VOICE_INPUT_ENGINE_TINYASR
import org.futo.inputmethod.latin.uix.VOICE_INPUT_ENGINE_WHISPER
import org.futo.inputmethod.latin.uix.voiceInputEnginePreferenceKeyFor
import org.futo.inputmethod.latin.uix.ResourceHelper
import org.futo.inputmethod.latin.uix.getSetting
import org.futo.inputmethod.latin.uix.setSetting
import org.futo.inputmethod.latin.uix.icon
import org.futo.inputmethod.latin.uix.kindTitle
import org.futo.inputmethod.latin.uix.namePreferenceKeyFor
import org.futo.inputmethod.latin.uix.tinyASRPackNamePreferenceKeyFor
import org.futo.inputmethod.latin.uix.tinyASRPackPreferenceKeyFor
import org.futo.inputmethod.latin.uix.settings.NavigationItemStyle
import org.futo.inputmethod.latin.uix.settings.Route
import org.futo.inputmethod.latin.uix.settings.ScreenTitle
import org.futo.inputmethod.latin.uix.settings.Tip
import org.futo.inputmethod.latin.uix.settings.UserSettingsMenu
import org.futo.inputmethod.latin.uix.settings.pages.modelmanager.openModelImporter
import org.futo.inputmethod.latin.uix.settings.useDataStore
import org.futo.inputmethod.latin.uix.settings.useDataStoreValue
import org.futo.inputmethod.latin.uix.settings.userSettingNavigationItem
import org.futo.inputmethod.latin.uix.theme.Typography
import org.futo.inputmethod.latin.uix.theme.UixThemeWrapper
import org.futo.inputmethod.latin.uix.theme.presets.DynamicDarkTheme
import org.futo.inputmethod.latin.uix.urlEncode
import org.futo.inputmethod.latin.utils.Dictionaries
import org.futo.inputmethod.latin.utils.SubtypeLocaleUtils
import org.futo.voiceinput.shared.tinyasr.TINYASR_PACKS
import org.futo.voiceinput.shared.tinyasr.TinyASRPackSelection
import org.futo.voiceinput.shared.tinyasr.remote
import org.futo.voiceinput.shared.tinyasr.tinyASRSelectionForLocale
import org.futo.inputmethod.latin.xlm.ModelPaths
import org.futo.inputmethod.updates.openURI
import java.util.Locale

private val InputMethodSubtype.layoutSetName
    get() = SubtypeLocaleUtils.getKeyboardLayoutSetName(this)

data class LanguageItem(
    val languageName: String,
    val options: LanguageOptions,
    val layouts: List<Pair<InputMethodSubtype, String>>,
    val inMultilingualBucket: Boolean
)

@Composable
fun LanguageConfigurable(
    kind: FileKind,
    selection: String,
    onSelected: () -> Unit
) {
    Row(
        modifier = Modifier
        .clickable(enabled = true) { onSelected() }
        .padding(start = 16.dp, top = 8.dp, end = 6.dp, bottom = 8.dp)
        .defaultMinSize(0.dp, 50.dp)) {
        Column(
            modifier = Modifier
                .weight(1.0f)
                .align(Alignment.CenterVertically)
        ) {
            Row {
                Icon(
                    painterResource(kind.icon()),
                    contentDescription = null,
                    modifier = Modifier
                        .align(Alignment.CenterVertically)
                        .size(16.dp),
                    tint = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
                )

                Spacer(modifier = Modifier.width(8.dp))

                Text(
                    kind.kindTitle(LocalResources.current),
                    modifier = Modifier.align(Alignment.CenterVertically),
                    style = Typography.Small,
                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                selection,
                style = Typography.Body.RegularMl
            )

        }
        Icon(
            Icons.Default.ArrowForward,
            contentDescription = null,
            modifier = Modifier
                .align(Alignment.CenterVertically)
                .size(44.dp)
                .padding(10.dp)
        )
    }
}

@Composable
fun LayoutConfigurable(
    name: String,
    active: Boolean,
    onDelete: () -> Unit,
    canDelete: Boolean
) {
    Row(
        modifier = Modifier
            .padding(start = 16.dp, end = 6.dp)
            .height(44.dp)
    ) {
        Text(
            name,
            style = Typography.Body.RegularMl,
            modifier = Modifier.align(Alignment.CenterVertically)
        )

        Spacer(modifier = Modifier.weight(1.0f))

        //Switch(checked = active, onCheckedChange = {}, modifier = Modifier.align(Alignment.CenterVertically))
        Spacer(modifier = Modifier.width(8.dp))

        if (canDelete) {
            IconButton(onClick = onDelete, modifier = Modifier.align(Alignment.CenterVertically)) {
                Icon(painterResource(id = R.drawable.trash), contentDescription = null)
            }
        }
    }
}

@Composable
fun ActionableItem(
    icon: Painter,
    text: String,
    color: Color,
    onTrigger: () -> Unit
) {
    TextButton(
        onClick = onTrigger, colors = ButtonColors(
            containerColor = color,
            contentColor = contentColorFor(color),
            disabledContainerColor = color,
            disabledContentColor = contentColorFor(color).copy(alpha = 0.75f)
        ), modifier = Modifier
            .fillMaxWidth()
            .padding(8.dp, 0.dp)
            .height(44.dp)
    ) {
        Row {
            Icon(
                icon,
                contentDescription = null,
                modifier = Modifier.align(Alignment.CenterVertically)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text,
                modifier = Modifier.align(Alignment.CenterVertically),
                style = Typography.Body.Medium
            )
        }
    }
}

@Composable
fun LanguageSurface(
    item: LanguageItem,
    modifier: Modifier = Modifier,
    onConfigurableSelected: (FileKind) -> Unit,
    onLayoutRemoved: (InputMethodSubtype) -> Unit,
    onLayoutAdditionRequested: () -> Unit,
    onLanguageRemoved: () -> Unit,
    onToggleMultilingualBucket: (Boolean) -> Unit
) {
    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Column(
            modifier
                .padding(start = 32.dp, end = 32.dp)
                .widthIn(296.dp, 400.dp)
                .background(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(16.dp)
                )
                .border(
                    1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant,
                    shape = RoundedCornerShape(16.dp)
                )
                .padding(top = 14.dp, bottom = 12.dp)
        ) {
            CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSecondaryContainer) {
                Text(
                    item.languageName,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp),
                    style = Typography.Heading.MediumMl
                )

                if (item.options.dictionary == null) {
                    Tip(stringResource(R.string.language_settings_warning_language_has_no_dict))
                } else {
                    Spacer(modifier = Modifier.height(32.dp))
                }

                LanguageConfigurable(
                    kind = FileKind.VoiceInput,
                    selection = item.options.voiceInputModel
                        ?: stringResource(R.string.language_settings_resource_none)
                ) { onConfigurableSelected(FileKind.VoiceInput) }
                LanguageConfigurable(
                    kind = FileKind.Dictionary,
                    selection = item.options.dictionary
                        ?: stringResource(R.string.language_settings_resource_none)
                ) { onConfigurableSelected(FileKind.Dictionary) }
                LanguageConfigurable(
                    kind = FileKind.Transformer,
                    selection = item.options.transformerModel
                        ?: stringResource(R.string.language_settings_resource_none)
                ) { onConfigurableSelected(FileKind.Transformer) }

                Spacer(modifier = Modifier.height(24.dp))

                Text(
                    stringResource(R.string.language_settings_layouts_of_this_language),
                    modifier = Modifier
                        .padding(start = 16.dp, end = 16.dp),
                    style = Typography.SmallMl,
                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
                )

                Spacer(modifier = Modifier.height(9.dp))

                item.layouts.forEach {
                    LayoutConfigurable(
                        name = it.second,
                        active = true,
                        onDelete = { onLayoutRemoved(it.first) },
                        canDelete = (item.layouts.size > 1)
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                }

                Spacer(modifier = Modifier.height(21.dp))

                Row(Modifier.padding(start = 16.dp, end = 6.dp)) {
                    Text(
                        stringResource(R.string.language_settings_enable_multilingual_typing_for_this_language),
                        modifier = Modifier
                            .weight(1.0f)
                            .align(Alignment.CenterVertically),
                        style = Typography.SmallMl,
                        color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
                    )
                    Checkbox(
                        checked = item.inMultilingualBucket,
                        onCheckedChange = { onToggleMultilingualBucket(it) },
                        modifier = Modifier.align(Alignment.CenterVertically),
                        colors = CheckboxDefaults.colors(
                            checkedColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            uncheckedColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            checkmarkColor = MaterialTheme.colorScheme.secondaryContainer
                        )
                    )
                }


                Spacer(modifier = Modifier.height(21.dp))

                ActionableItem(
                    icon = painterResource(id = R.drawable.plus_circle),
                    text = stringResource(R.string.language_settings_add_layout_for_this_language),
                    color = MaterialTheme.colorScheme.primary,
                    onTrigger = onLayoutAdditionRequested
                )

                Spacer(modifier = Modifier.height(10.dp))

                ActionableItem(
                    icon = painterResource(id = R.drawable.trash),
                    text = stringResource(R.string.language_settings_remove_this_language),
                    color = MaterialTheme.colorScheme.error,
                    onTrigger = onLanguageRemoved
                )
            }
        }
    }
}

@Preview
@Composable
fun LanguageSurfacePreview() {
    UixThemeWrapper(colorScheme = DynamicDarkTheme.obtainColors(LocalContext.current)) {
        LanguageSurface(
            item = LanguageItem(
                languageName = "Language Name",
                options = LanguageOptions(
                    "Model Name",
                    "Model Name",
                    "Model Name"
                ),
                layouts = listOf(
                    InputMethodSubtype.InputMethodSubtypeBuilder().build() to "QWERTY",
                    InputMethodSubtype.InputMethodSubtypeBuilder().build() to "Dvorak"
                ),
                inMultilingualBucket = true
            ),
            onLanguageRemoved = { }, onLayoutRemoved = { }, onConfigurableSelected = { },
            onLayoutAdditionRequested = { }, onToggleMultilingualBucket = { })
    }
}

data class LanguageOptions(
    val voiceInputModel: String?,
    val dictionary: String?,
    val transformerModel: String?
)

data class TinyASRLanguageOption(
    val selection: TinyASRPackSelection,
    val displayName: String
)

private fun tinyASRLanguageName(language: String): String {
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

private fun tinyASRLanguageDisplayName(selection: TinyASRPackSelection): String {
    val languageName = tinyASRLanguageName(selection.language)
    val otherLanguages = selection.pack.languages
        .filterNot { it.equals(selection.language, ignoreCase = true) }
        .joinToString(", ") { tinyASRLanguageName(it) }
    val recommendation = if (selection.pack.fileName == "en-es-it-pt" && selection.language == "en") {
        " — shared English/Spanish/Italian/Portuguese pack"
    } else {
        ""
    }
    val packLanguages = if (otherLanguages.isEmpty()) {
        ""
    } else {
        " (also $otherLanguages)"
    }
    return "$languageName — ${selection.pack.fileName}$packLanguages$recommendation"
}

@Composable
fun ConfirmResourceActionDialog(
    onDismissRequest: () -> Unit,

    onExplore: () -> Unit,
    onDelete: () -> Unit,
    onImport: () -> Unit,

    resourceKind: FileKind,
    isCurrentlySet: Boolean,
    locale: Locale,
    tinyASROptions: List<TinyASRLanguageOption> = emptyList(),
    onExploreTinyASR: (TinyASRLanguageOption) -> Unit = {},
    onImportTinyASR: (TinyASRLanguageOption) -> Unit = {},
    initialTinyASRSelection: TinyASRPackSelection? = null,
    engine: String = VOICE_INPUT_ENGINE_WHISPER,
    onEngineSelected: (String) -> Unit = {}
) {
    val hasBuiltInFallback = if (resourceKind == FileKind.VoiceInput) {
        ResourceHelper.BuiltInVoiceInputFallbacks[locale.language] != null
    } else if (resourceKind == FileKind.Dictionary) {
        Dictionaries.getDictionaryIfExists(LocalContext.current, locale, Dictionaries.DictionaryKind.Any) != null
    } else {
        true
    }

    val expanded = remember { mutableStateOf(false) }
    val selectedTinyASROption = remember(locale, tinyASROptions, initialTinyASRSelection) {
        val detected = initialTinyASRSelection ?: tinyASRSelectionForLocale(locale)
        mutableStateOf(
            tinyASROptions.firstOrNull {
                it.selection.pack.fileName == detected?.pack?.fileName &&
                        it.selection.language == detected.language
            } ?: tinyASROptions.firstOrNull { it.selection.language == "en" }
                ?: tinyASROptions.firstOrNull()
        )
    }

    val expandedEngine = remember { mutableStateOf(false) }
    val selectedEngine = remember(engine) { mutableStateOf(engine) }

    AlertDialog(
        icon = {
            Icon(painterResource(id = resourceKind.icon()), contentDescription = null)
        },
        title = {
            Text(text = "${locale.displayLanguage} - ${resourceKind.kindTitle(LocalResources.current)}")
        },
        text = {
            Column {
            if (isCurrentlySet) {
                Text(
                    text = when (resourceKind) {
                        FileKind.VoiceInput -> stringResource(R.string.language_settings_resource_voice_input_selected)
                        FileKind.Transformer -> stringResource(R.string.language_settings_resource_transformer_selected)
                        FileKind.Dictionary -> stringResource(R.string.language_settings_resource_dictionary_selected)
                        FileKind.Invalid -> ""
                    } + if (!hasBuiltInFallback) {
                        "\n\n" +
                                when (resourceKind) {
                                    FileKind.VoiceInput -> stringResource(R.string.language_settings_resource_voice_input_selected_no_default_warning)
                                    FileKind.Transformer -> stringResource(R.string.language_settings_resource_transformer_selected_no_default_warning)
                                    FileKind.Dictionary -> stringResource(R.string.language_settings_resource_dictionary_selected_no_default_warning)
                                    FileKind.Invalid -> ""
                                }
                    } else {
                        ""
                    }
                )
            } else {
                Text(
                    text = when (resourceKind) {
                        FileKind.VoiceInput -> stringResource(R.string.language_settings_resource_voice_input_selected_unset)
                        FileKind.Transformer -> stringResource(R.string.language_settings_resource_transformer_selected_unset)
                        FileKind.Dictionary -> stringResource(R.string.language_settings_resource_dictionary_selected_unset)
                        FileKind.Invalid -> ""
                    }
                )
            }
                if (resourceKind == FileKind.VoiceInput) {
                    Box {
                        TextButton(onClick = { expandedEngine.value = true }) {
                            Text("Engine: ${when (selectedEngine.value) {
                                VOICE_INPUT_ENGINE_TINYASR -> "TinyASR"
                                VOICE_INPUT_ENGINE_WHISPER -> "Whisper"
                                VOICE_INPUT_ENGINE_NONE -> "Not selected"
                                else -> "Not selected"
                            }}")
                            Icon(
                                imageVector = Icons.Default.KeyboardArrowDown,
                                contentDescription = null,
                                modifier = Modifier.padding(start = 4.dp)
                            )
                        }
                        DropdownMenu(
                            expanded = expandedEngine.value,
                            onDismissRequest = { expandedEngine.value = false }
                        ) {
                            listOf(VOICE_INPUT_ENGINE_WHISPER, VOICE_INPUT_ENGINE_TINYASR).forEach { engineOption ->
                                DropdownMenuItem(
                                    text = { Text(if (engineOption == VOICE_INPUT_ENGINE_TINYASR) "TinyASR" else "Whisper") },
                                    onClick = {
                                        selectedEngine.value = engineOption
                                        expandedEngine.value = false
                                    }
                                )
                            }
                        }
                    }
                }
                if (selectedEngine.value == VOICE_INPUT_ENGINE_TINYASR && tinyASROptions.isNotEmpty()) {
                    Box {
                        TextButton(onClick = { expanded.value = true }) {
                            Text("Language: ${selectedTinyASROption.value?.displayName ?: "Choose language"}")
                            Icon(
                                imageVector = Icons.Default.KeyboardArrowDown,
                                contentDescription = null,
                                modifier = Modifier.padding(start = 4.dp)
                            )
                        }
                        DropdownMenu(
                            expanded = expanded.value,
                            onDismissRequest = { expanded.value = false }
                        ) {
                            tinyASROptions.forEach { option ->
                                DropdownMenuItem(
                                    text = { Text(option.displayName) },
                                    onClick = {
                                        selectedTinyASROption.value = option
                                        expanded.value = false
                                    }
                                )
                            }
                        }
                    }
                    Text(
                        "English, Spanish, Italian, and Portuguese share the en-es-it-pt pack.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        onDismissRequest = {
            onDismissRequest()
        },
        confirmButton = {
            TextButton(onClick = {
                val option = selectedTinyASROption.value
                if (selectedEngine.value == VOICE_INPUT_ENGINE_TINYASR && tinyASROptions.isNotEmpty() && option != null) {
                    onImportTinyASR(option)
                } else {
                    onImport()
                }
            }) {
                Text(
                    if (isCurrentlySet) {
                        stringResource(R.string.language_settings_resource_replace_button)
                    } else {
                        stringResource(R.string.language_settings_resource_import_file_button)
                    }
                )
            }
        },
        dismissButton = {
            if (isCurrentlySet) {
                TextButton(onClick = { onDelete() }) {
                    if (hasBuiltInFallback) {
                        Text(stringResource(R.string.language_settings_resource_revert_to_default_button))
                    } else {
                        Text(stringResource(R.string.language_settings_resource_remove_button))
                    }

                }
            } else {
                TextButton(onClick = {
                    val option = selectedTinyASROption.value
                    if (selectedEngine.value == VOICE_INPUT_ENGINE_TINYASR && tinyASROptions.isNotEmpty() && option != null) {
                        onExploreTinyASR(option)
                    } else {
                        onEngineSelected(selectedEngine.value)
                        onExplore()
                    }
                    onDismissRequest()
                }) {
                    Text(stringResource(R.string.language_settings_resource_explore_online_button))
                }
            }
        }
    )
}


@Composable
fun ConfirmDeleteLanguageDialog(
    onDismissRequest: () -> Unit,
    onDelete: () -> Unit,
    locale: Locale
) {
    AlertDialog(
        icon = {
            Icon(painterResource(id = R.drawable.trash), contentDescription = null)
        },
        title = {
            Text(
                text = stringResource(
                    R.string.language_settings_remove_language_title,
                    locale.displayLanguage
                )
            )
        },
        text = {
            Text(
                text = stringResource(
                    R.string.language_settings_remove_language_body,
                    locale.displayLanguage
                )
            )
        },
        onDismissRequest = {
            onDismissRequest()
        },
        confirmButton = {
            TextButton(onClick = onDelete) {
                Text(stringResource(R.string.language_settings_remove_language_remove_button))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismissRequest) {
                Text(stringResource(R.string.language_settings_remove_language_cancel_button))
            }
        }
    )
}


data class DeleteInfo(
    val locale: Locale,
    val kind: FileKind
)

val LanguageSettingsTop = listOf(
    userSettingNavigationItem(
        title = R.string.language_settings_add_language_button,
        style = NavigationItemStyle.Misc,
        navigateTo = "addLanguage",
    )
)
val LanguageSettingsBottom = listOf(
    userSettingNavigationItem(
        title = R.string.language_settings_import_resource_from_file,
        style = NavigationItemStyle.Misc,
        navigate = { nav ->
            openModelImporter(nav.context)
        },
    ),
    userSettingNavigationItem(
        title = R.string.language_settings_explore_voice_input_models_online,
        style = NavigationItemStyle.Misc,
        navigate = { nav ->
            nav.context.openURI(
                FileKind.VoiceInput.getAddonUrlForLocale(null),
                true
            )
        },
    ),
    userSettingNavigationItem(
        title = R.string.language_settings_explore_dictionaries_online,
        style = NavigationItemStyle.Misc,
        navigate = { nav ->
            nav.context.openURI(
                FileKind.Dictionary.getAddonUrlForLocale(null),
                true
            )
        },
    ),
    userSettingNavigationItem(
        title = R.string.language_settings_explore_transformers_online,
        style = NavigationItemStyle.Misc,
        navigate = { nav ->
            nav.context.openURI(
                FileKind.Transformer.getAddonUrlForLocale(null),
                true
            )
        },
    )
)

val LanguageSettingsLite = UserSettingsMenu(
    title = R.string.language_settings_title,
    navPath = "languages", registerNavPath = false,
    settings = LanguageSettingsTop + listOf(
        userSettingNavigationItem(
            title = R.string.language_settings_manage_languages_title,
            subtitle = R.string.language_settings_manage_languages_subtitle,
            navigateTo = "languages",
            style = NavigationItemStyle.Misc
        )
    ) + LanguageSettingsBottom
)

@Preview(showBackground = true)
@Composable
fun LanguagesScreen(navController: NavHostController = rememberNavController()) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val deleteDialogInfo: MutableState<DeleteInfo?> = remember { mutableStateOf(null) }
    val languageDeleteInfo: MutableState<Locale?> = remember { mutableStateOf(null) }
    val resourceRefresh = remember { mutableIntStateOf(0) }
    val pendingTinyASRBrowserImport =
        remember { mutableStateOf<Pair<Locale, TinyASRPackSelection>?>(null) }
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                resourceRefresh.intValue += 1
                pendingTinyASRBrowserImport.value?.let { (locale, selection) ->
                    pendingTinyASRBrowserImport.value = null
                    openModelImporter(context, locale, selection)
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val inputMethods = useDataStoreValue(SubtypesSetting)
    val inputMethodList = remember(inputMethods, resourceRefresh.intValue) {
        Subtypes.layoutsMappedByLanguage(inputMethods)
    }

    val multilingualBucket = useDataStore(MultilingualBucketSetting)
    val tinyASLLanguageOptions = remember {
        TINYASR_PACKS.flatMap { pack ->
            pack.languages
                .filter { language ->
                    !language.equals("en", ignoreCase = true) || pack.fileName == "en-es-it-pt"
                }
                .map { language ->
                    val selection = TinyASRPackSelection(pack, language)
                    TinyASRLanguageOption(
                        selection,
                        tinyASRLanguageDisplayName(selection)
                    )
                }
        }.sortedBy { it.displayName }
    }

    val inputMethodKeys = remember(inputMethodList) { inputMethodList.keys.toList().sorted() }

    if (deleteDialogInfo.value != null) {
        val info = deleteDialogInfo.value!!
        val engine = ResourceHelper.getVoiceInputEngine(context, info.locale)
        ConfirmResourceActionDialog(
            onDismissRequest = { deleteDialogInfo.value = null },
            onExplore = {
                val exploreUrl = if (info.kind == FileKind.VoiceInput && engine == VOICE_INPUT_ENGINE_TINYASR) {
                    "https://github.com/danielb2/tinyasr/tree/main/models"
                } else {
                    info.kind.getAddonUrlForLocale(info.locale)
                }
                context.openURI(exploreUrl, true)
                deleteDialogInfo.value = null
            },
            onDelete = {
                ResourceHelper.deleteResourceForLanguage(context, info.kind, info.locale)
                resourceRefresh.intValue += 1
                deleteDialogInfo.value = null
            },
            onImport = {
                openModelImporter(context)
                deleteDialogInfo.value = null
            },
            onImportTinyASR = { option ->
                openModelImporter(context, info.locale, option.selection)
                deleteDialogInfo.value = null
            },
            initialTinyASRSelection = ResourceHelper.findTinyASRSelection(context, info.locale),
            engine = engine,
            onEngineSelected = { newEngine ->
                runBlocking {
                    context.setSetting(voiceInputEnginePreferenceKeyFor(info.locale), newEngine)
                }
                resourceRefresh.intValue += 1
            },
            tinyASROptions = if (info.kind == FileKind.VoiceInput) {
                tinyASLLanguageOptions
            } else {
                emptyList()
            },
            onExploreTinyASR = { option ->
                runBlocking {
                    context.setSetting(tinyASRPackPreferenceKeyFor(info.locale), option.selection.language)
                    context.setSetting(tinyASRPackNamePreferenceKeyFor(info.locale), option.selection.pack.fileName)
                    context.setSetting(voiceInputEnginePreferenceKeyFor(info.locale), VOICE_INPUT_ENGINE_TINYASR)
                }
                resourceRefresh.intValue += 1
                pendingTinyASRBrowserImport.value = info.locale to option.selection
                context.openURI(option.selection.pack.remote().url, true)
                deleteDialogInfo.value = null
            },

            resourceKind = info.kind,
            locale = info.locale,
            isCurrentlySet = if (info.kind == FileKind.VoiceInput && engine == VOICE_INPUT_ENGINE_TINYASR) {
                ResourceHelper.tryFindingVoiceInputModelForLocale(context, info.locale) != null
            } else {
                runBlocking {
                    ResourceHelper.findFileForKind(
                        context,
                        info.locale,
                        info.kind
                    )?.exists() == true
                }
            }
        )
    } else if (languageDeleteInfo.value != null) {
        val info = languageDeleteInfo.value!!
        ConfirmDeleteLanguageDialog(
            locale = info,
            onDelete = {
                languageDeleteInfo.value = null

                val keysToRemove = inputMethodKeys.filter { localeString ->
                    Subtypes.getLocale(localeString) == info
                }
                val subtypesToRemove = keysToRemove.flatMap { localeString ->
                    inputMethodList[localeString].orEmpty()
                }
                Subtypes.removeLanguages(context, subtypesToRemove)

                if (keysToRemove.any { multilingualBucket.value.contains(it) }) {
                    multilingualBucket.value.toMutableSet().apply {
                        removeAll(keysToRemove)
                        multilingualBucket.setValue(this)
                    }
                }
            },
            onDismissRequest = {
                languageDeleteInfo.value = null
            }
        )
    }
    LazyColumn(horizontalAlignment = Alignment.CenterHorizontally) {
        item {
            ScreenTitle(
                stringResource(R.string.language_settings_title),
                showBack = true,
                navController
            )
        }

        items(LanguageSettingsTop) {
            it.component()
        }

        items(inputMethodKeys) { localeString ->
            val subtypes = inputMethodList[localeString]!!

            val locale = Subtypes.getLocale(localeString)
            val engine = ResourceHelper.getVoiceInputEngine(context, locale)

            val name = Subtypes.getName(subtypes.first())

            val voiceInputModelName = if (engine == VOICE_INPUT_ENGINE_TINYASR) {
                ResourceHelper.tinyASRModelNameForLocale(context, locale)
            } else {
                ResourceHelper.tryFindingVoiceInputModelForLocale(context, locale)?.let {
                    "${locale.displayLanguage.ifEmpty { locale.language }} (Whisper)"
                }
            }
            val dictionaryName = runBlocking {
                ResourceHelper.findKeyForLocaleAndKind(
                    context,
                    locale,
                    FileKind.Dictionary
                )
            }?.let {
                runBlocking {
                    context.getSetting(
                        FileKind.Dictionary.namePreferenceKeyFor(it),
                        "Dictionary"
                    )
                } + " " + resources.getString(
                    R.string.language_settings_resource_imported_indicator
                )
             } ?: if (Dictionaries.getDictionaryIfExists(context, locale, Dictionaries.DictionaryKind.Any) != null) {
                resources.getString(R.string.language_settings_resource_builtin_dictionary_name)
            } else {
                null
            }

            val transformerName =
                runBlocking { ModelPaths.getModelOptions(context) }.get(locale.language)?.let {
                    it.loadDetails()?.let {
                        it.name + if (it.isUnsupported()) (" " + resources.getString(R.string.language_settings_resource_unsupported_indicator)) else ""
                    }
                }

            val options = LanguageOptions(
                voiceInputModel = voiceInputModelName,
                dictionary = dictionaryName,
                transformerModel = transformerName
            )


            Spacer(modifier = Modifier.height(12.dp))

            LanguageSurface(
                LanguageItem(
                    languageName = name,
                    options = options,
                    layouts = subtypes.map {
                        val name = Subtypes.getLayoutName(context, it.layoutSetName)
                        it to name
                    },
                    inMultilingualBucket = multilingualBucket.value.contains(
                        localeString
                    )
                ),
                onLanguageRemoved = {
                    languageDeleteInfo.value = locale
                },
                onLayoutRemoved = { subtype ->
                    val layoutSetName = subtype.layoutSetName
                    if(layoutSetName.startsWith("custom")) {
                        val i = layoutSetName.substring("custom".length).toIntOrNull()
                        if(i != null) {
                            navController.navigate(Route.DevLayoutEdit(i))
                        }
                    } else {
                        Subtypes.removeLanguage(context, subtype)
                    }
                },
                onConfigurableSelected = { kind ->
                    if (kind == FileKind.Transformer && transformerName != null) {
                        navController.navigate("models")
                    } else {
                        deleteDialogInfo.value = DeleteInfo(locale, kind)
                    }
                },
                onLayoutAdditionRequested = {
                    navController.navigate(Route.AddLayout(locale.toLanguageTag()))
                },
                onToggleMultilingualBucket = { to ->
                    val newSet = multilingualBucket.value.toMutableSet()
                    if (to) {
                        newSet.add(localeString)
                    } else {
                        newSet.remove(localeString)
                    }

                    multilingualBucket.setValue(newSet)
                }
            )

            Spacer(modifier = Modifier.height(12.dp))
        }

        item {
            Spacer(modifier = Modifier.height(32.dp))
            ScreenTitle(stringResource(R.string.language_settings_other_options))
        }
        items(LanguageSettingsBottom) {
            it.component()
        }
    }
}
