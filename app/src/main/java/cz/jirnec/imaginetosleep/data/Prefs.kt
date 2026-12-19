package cz.jirnec.imaginetosleep.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.util.Locale

const val MIN_INTERVAL = 5
const val MAX_INTERVAL = 25
/** Languages of the app and the words: code, the language's own name and the voice locale tried first. */
val LANGUAGES = listOf("cs", "de", "en", "es", "fr", "it", "nl", "pl", "pt", "sk", "uk")
val LANGUAGE_NAMES = mapOf(
    "cs" to "Čeština", "de" to "Deutsch", "en" to "English",
    "es" to "Español", "fr" to "Français", "it" to "Italiano",
    "nl" to "Nederlands", "pl" to "Polski", "pt" to "Português",
    "sk" to "Slovenčina", "uk" to "Українська",
)
val VOICE_LOCALES = mapOf(
    "cs" to "cs-CZ", "de" to "de-DE", "en" to "en-US",
    "es" to "es-ES", "fr" to "fr-FR", "it" to "it-IT",
    "nl" to "nl-NL", "pl" to "pl-PL", "pt" to "pt-BR",
    "sk" to "sk-SK", "uk" to "uk-UA",
)

/** New key: values from the first version used a different (linear) scale. */
private const val BG_VOLUME = "bg_level"

enum class BackgroundSound { NONE, WHITE, BROWN, RAIN }

data class Settings(
    val language: String,
    val durationMin: Int = 20,
    val intervalSec: Int = 8,
    /** TTS voice name per language; missing = default. */
    val voices: Map<String, String> = emptyMap(),
    val rate: Float = 0.9f,
    val pitch: Float = 1f,
    val volume: Float = 1f,
    val fadeOut: Boolean = true,
    val background: BackgroundSound = BackgroundSound.NONE,
    val backgroundVolume: Float = 0.25f,
    val custom: Map<String, Set<String>> = emptyMap(),
    val excluded: Map<String, Set<String>> = emptyMap(),
    val introSeen: Boolean = false,
) {
    val voice get() = voices[language]
    val customWords get() = custom[language].orEmpty()
    val excludedWords get() = excluded[language].orEmpty()
}

/** Settings. SharedPreferences, because the language must be known synchronously when the activity starts. */
class Prefs(context: Context) {
    private val sp: SharedPreferences = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private val deckSp: SharedPreferences = context.getSharedPreferences("deck", Context.MODE_PRIVATE)
    private val _settings = MutableStateFlow(load())
    val settings: StateFlow<Settings> = _settings
    val current get() = _settings.value

    private fun load(): Settings {
        val lang = sp.getString("language", null)
            ?: Locale.getDefault().language.takeIf { it in LANGUAGES } ?: "en"
        val d = Settings(lang)
        return Settings(
            language = lang,
            durationMin = sp.getInt("duration", d.durationMin),
            intervalSec = sp.getInt("interval", d.intervalSec).coerceIn(MIN_INTERVAL, MAX_INTERVAL),
            voices = LANGUAGES.mapNotNull { l -> sp.getString("voice_$l", null)?.let { l to it } }.toMap(),
            rate = sp.getFloat("rate", d.rate),
            pitch = sp.getFloat("pitch", d.pitch),
            volume = sp.getFloat("volume", d.volume),
            fadeOut = sp.getBoolean("fade", d.fadeOut),
            background = runCatching { BackgroundSound.valueOf(sp.getString("bg", "NONE")!!) }
                .getOrDefault(BackgroundSound.NONE),
            backgroundVolume = sp.getFloat(BG_VOLUME, d.backgroundVolume),
            custom = LANGUAGES.associateWith { sp.getStringSet("custom_$it", null)?.toSet().orEmpty() },
            excluded = LANGUAGES.associateWith { sp.getStringSet("excluded_$it", null)?.toSet().orEmpty() },
            introSeen = sp.getBoolean("intro", false),
        )
    }

    fun update(change: (Settings) -> Settings) {
        val old = current
        val s = change(old)
        _settings.value = s
        sp.edit().apply {
            // The language is stored only after an explicit choice; until then it follows the phone language.
            if (s.language != old.language) putString("language", s.language)
            putInt("duration", s.durationMin)
            putInt("interval", s.intervalSec)
            LANGUAGES.forEach { putString("voice_$it", s.voices[it]) }
            putFloat("rate", s.rate)
            putFloat("pitch", s.pitch)
            putFloat("volume", s.volume)
            putBoolean("fade", s.fadeOut)
            putString("bg", s.background.name)
            putFloat(BG_VOLUME, s.backgroundVolume)
            s.custom.forEach { (l, w) -> putStringSet("custom_$l", w) }
            s.excluded.forEach { (l, w) -> putStringSet("excluded_$l", w) }
            putBoolean("intro", s.introSeen)
        }.apply()
    }

    fun setExcluded(lang: String, word: String, excluded: Boolean) = update {
        val set = it.excluded[lang].orEmpty()
        it.copy(excluded = it.excluded + (lang to if (excluded) set + word else set - word))
    }

    fun addCustom(lang: String, word: String) = update {
        it.copy(
            custom = it.custom + (lang to it.custom[lang].orEmpty() + word),
            excluded = it.excluded + (lang to it.excluded[lang].orEmpty() - word),
        )
    }

    fun removeCustom(lang: String, word: String) = update {
        it.copy(custom = it.custom + (lang to it.custom[lang].orEmpty() - word))
    }

    fun loadUsed(lang: String): List<String> =
        deckSp.getString(lang, null)?.split('\n')?.filter { it.isNotEmpty() }.orEmpty()

    fun saveUsed(lang: String, used: List<String>) =
        deckSp.edit().putString(lang, used.joinToString("\n")).apply()
}
