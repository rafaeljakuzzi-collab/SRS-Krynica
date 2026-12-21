package app.nexus.ui.language

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.nexus.core.settings.SettingsRepository
import app.nexus.ui.components.ActionQueue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job

private const val SETTING = "language"

/** [systemLanguage] is a code such as "pl". It decides the language until the user chooses one. */
class LanguageStore(private val settings: SettingsRepository, scope: CoroutineScope, systemLanguage: String) {
    private val systemChoice = languageOf(systemLanguage)
    private val stringsByLanguage = Language.entries.associateWith(::Strings)

    /** Null until the stored choice is loaded. */
    var language by mutableStateOf<Language?>(null)
        private set
    val strings: Strings get() = stringsByLanguage.getValue(language ?: systemChoice)
    val error: Throwable? get() = actions.error

    private val actions = ActionQueue(scope) { if (language == null) language = systemChoice }

    init {
        actions.launch { language = settings.get(SETTING)?.let(::languageOf) }
    }

    fun choose(choice: Language): Job = actions.launch {
        language = choice
        settings.set(SETTING, choice.code)
    }

    fun dismissError() = actions.dismissError()
}

/** English for every language that NEXUS does not speak. */
fun languageOf(code: String): Language = Language.entries.find { it.code == code } ?: Language.English
