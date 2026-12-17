package cz.jirnec.imaginetosleep.sleep

import android.content.Context
import android.media.AudioAttributes
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import cz.jirnec.imaginetosleep.data.Settings
import java.util.Locale

/**
 * Obal nad systémovým TTS. Síť používá jen tehdy, když si uživatel zvolí online hlas;
 * stahuje ho TTS engine, aplikace sama oprávnění k internetu nepotřebuje.
 */
class Speaker(
    context: Context,
    private val onDone: () -> Unit = {},
    onReady: (Boolean) -> Unit,
) {
    private val main = Handler(Looper.getMainLooper())
    private var ready = false
    private var closed = false

    /** Naposledy zadané slovo, dokud čte online hlas; při výpadku sítě ho přečte offline hlas. */
    private var pendingOnline: Pair<String, Float>? = null
    private var online = false
    private var settings: Settings? = null

    // Callback může přijít ještě během konstruktoru, proto vždy až přes frontu.
    private val tts: TextToSpeech = TextToSpeech(context.applicationContext) { status ->
        main.post {
            if (!closed) {
                ready = status == TextToSpeech.SUCCESS
                if (ready) prepare()
                onReady(ready)
            }
        }
    }

    private fun prepare() {
        tts.setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build()
        )
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String?) = Unit
            override fun onDone(id: String?) { main.post { pendingOnline = null; onDone() } }
            @Deprecated("Deprecated in Java")
            override fun onError(id: String?) { main.post { failed() } }
            override fun onError(id: String?, code: Int) { main.post { failed() } }
            override fun onStop(id: String?, interrupted: Boolean) { main.post { onDone() } }
        })
    }

    private fun failed() {
        val (word, volume) = pendingOnline ?: return onDone()
        pendingOnline = null
        // Až do příštího nastavení už zůstává offline, aby se nečekalo na síť u každého slova.
        if (closed || !configure(settings!!.copy(voices = emptyMap())) || !speak(word, volume)) onDone()
    }

    /** Offline hlasy jsou první. */
    fun voices(lang: String): List<Voice> {
        if (!ready) return emptyList()
        val all = runCatching { tts.voices }.getOrNull().orEmpty().filter {
            it.locale.isLanguage(lang) && (it.isNetworkConnectionRequired ||
                TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED !in it.features.orEmpty())
        }
        // „xx-language“ je u Googlu jen jiný název výchozího hlasu.
        val distinct = all.filterNot { it.name.endsWith("-language") }
        return distinct.ifEmpty { all }.sortedWith(compareBy({ it.isNetworkConnectionRequired }, { it.name }))
    }

    /** @return false, když pro jazyk není žádný použitelný hlas */
    fun configure(s: Settings): Boolean {
        if (!ready) return false
        val locale = Locale.forLanguageTag(if (s.language == "cs") "cs-CZ" else "en-US")
        settings = s
        val all = voices(s.language)
        val offline = all.filterNot { it.isNetworkConnectionRequired }
        val chosen = all.find { it.name == s.voice }
        online = chosen?.isNetworkConnectionRequired == true
        val ok = if (chosen != null) {
            tts.setVoice(chosen) == TextToSpeech.SUCCESS
        } else {
            val supported = tts.setLanguage(locale) >= TextToSpeech.LANG_AVAILABLE
            val default = runCatching { tts.voice }.getOrNull()
            when {
                supported && default?.isNetworkConnectionRequired != true -> true
                offline.isNotEmpty() -> tts.setVoice(offline.first()) == TextToSpeech.SUCCESS
                else -> false
            }
        }
        tts.setSpeechRate(s.rate)
        tts.setPitch(s.pitch)
        return ok
    }

    fun speak(text: String, volume: Float): Boolean {
        val params = Bundle().apply { putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, volume.coerceIn(0f, 1f)) }
        pendingOnline = if (online) text to volume else null
        return ready && tts.speak(text, TextToSpeech.QUEUE_FLUSH, params, "word") == TextToSpeech.SUCCESS
    }

    fun stop() {
        pendingOnline = null
        if (ready) tts.stop()
    }

    fun close() {
        closed = true
        tts.shutdown()
    }

    /** Enginy hlásí jazyk dvoupísmenně („cs“) i třípísmenně („ces“). */
    private fun Locale.isLanguage(lang: String) =
        language == lang || runCatching { isO3Language }.getOrNull() == Locale.forLanguageTag(lang).isO3Language
}
