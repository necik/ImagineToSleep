package cz.jirnec.imaginetosleep.sleep

import android.content.Context
import android.media.AudioAttributes
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings.Secure
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import cz.jirnec.imaginetosleep.data.Settings
import cz.jirnec.imaginetosleep.data.VOICE_LOCALES
import java.util.Locale

/**
 * Wrapper around the system TTS. The network is used only when the user picks an online voice;
 * the TTS engine handles that, the app itself needs no internet permission.
 */
class Speaker(
    context: Context,
    private val onDone: () -> Unit = {},
    onReady: (Boolean) -> Unit,
) {
    private val app = context.applicationContext
    private val main = Handler(Looper.getMainLooper())
    private var ready = false
    private var closed = false

    /** The last word given while an online voice is reading; if the network fails, an offline voice reads it. */
    private var pendingOnline: Pair<String, Float>? = null
    private var online = false
    private var settings: Settings? = null

    // The callback may arrive while the constructor is still running, so it always goes through the queue.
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
        // Stays offline until the next configure, so it does not wait for the network on every word.
        if (closed || !configure(settings!!.copy(voices = emptyMap())) || !speak(word, volume)) onDone()
    }

    /** Package of the speech engine in use. */
    fun enginePackage(): String? = if (!ready) null else runCatching { tts.defaultEngine }.getOrNull()

    /** Display name of the speech engine in use (the phone's preferred engine), if the system tells. */
    fun engineName(): String? = if (!ready) null else runCatching {
        tts.engines.find { it.name == tts.defaultEngine }?.label?.takeIf { it.isNotBlank() }
    }.getOrNull()

    /**
     * The engine chosen in the phone's settings, if it is not the one reading. Samsung's engine lets only
     * selected apps use it (One UI 7 and later); Android then silently connects to another engine.
     */
    fun blockedEngineName(): String? = if (!ready) null else runCatching {
        val preferred = Secure.getString(app.contentResolver, Secure.TTS_DEFAULT_SYNTH)
        if (preferred.isNullOrBlank() || preferred == tts.defaultEngine) null
        else app.packageManager.getApplicationInfo(preferred, 0).loadLabel(app.packageManager).toString()
    }.getOrNull()

    /** Offline voices come first. */
    fun voices(lang: String): List<Voice> {
        if (!ready) return emptyList()
        val usable = runCatching { tts.voices }.getOrNull().orEmpty().filter {
            it.isNetworkConnectionRequired || TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED !in it.features.orEmpty()
        }
        // Some online engines (ElevenReader) have multilingual voices labelled with one language only,
        // but say they speak the language: then their online voices are offered.
        val all = usable.filter { it.locale.isLanguage(lang) }.ifEmpty {
            if (runCatching { tts.isLanguageAvailable(voiceLocale(lang)) }.getOrDefault(-1) >= TextToSpeech.LANG_AVAILABLE)
                usable.filter { it.isNetworkConnectionRequired }
            else emptyList()
        }
        // At Google, "xx-language" is just another name for the default voice.
        val distinct = all.filterNot { it.name.endsWith("-language") }
        return distinct.ifEmpty { all }.sortedWith(compareBy({ it.isNetworkConnectionRequired }, { it.name }))
    }

    /** @return false if there is no usable voice for the language */
    fun configure(s: Settings): Boolean {
        if (!ready) return false
        val locale = voiceLocale(s.language)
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

    private fun voiceLocale(lang: String) = Locale.forLanguageTag(VOICE_LOCALES[lang] ?: "en-US")

    /** Engines report the language with two letters ("cs") or three ("ces"). */
    private fun Locale.isLanguage(lang: String) =
        language == lang || runCatching { isO3Language }.getOrNull() == Locale.forLanguageTag(lang).isO3Language
}
