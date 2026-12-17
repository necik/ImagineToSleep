package cz.jirnec.imaginetosleep.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.util.Locale

const val MIN_INTERVAL = 5
const val MAX_INTERVAL = 25
val LANGUAGES = listOf("cs", "en")

/** Nový název: hodnoty z první verze měly jinou (lineární) stupnici. */
private const val BG_VOLUME = "bg_level"

enum class BackgroundSound { NONE, WHITE, BROWN, RAIN }

data class Settings(
    val language: String,
    val durationMin: Int = 20,
    val intervalSec: Int = 8,
    /** Název hlasu TTS pro každý jazyk; chybějící = výchozí. */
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

/** Nastavení. SharedPreferences, protože jazyk je potřeba znát synchronně už při startu aktivity. */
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
            // Jazyk se uloží až po výslovné volbě, do té doby sleduje jazyk telefonu.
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
