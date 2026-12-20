package cz.jirnec.imaginetosleep

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.speech.tts.TextToSpeech
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import cz.jirnec.imaginetosleep.data.BackgroundSound
import cz.jirnec.imaginetosleep.data.Settings
import cz.jirnec.imaginetosleep.sleep.NoisePlayer
import cz.jirnec.imaginetosleep.sleep.SleepService
import cz.jirnec.imaginetosleep.sleep.Speaker
import cz.jirnec.imaginetosleep.ui.AboutScreen
import cz.jirnec.imaginetosleep.ui.HomeScreen
import cz.jirnec.imaginetosleep.ui.IntroScreen
import cz.jirnec.imaginetosleep.ui.PlayingScreen
import cz.jirnec.imaginetosleep.ui.SettingsScreen
import cz.jirnec.imaginetosleep.ui.SleepTheme
import cz.jirnec.imaginetosleep.ui.StatsScreen
import cz.jirnec.imaginetosleep.ui.VoiceOption
import cz.jirnec.imaginetosleep.ui.WordListScreen
import cz.jirnec.imaginetosleep.widget.SleepWidget
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class Screen { INTRO, HOME, PLAYING, SETTINGS, STATS, ABOUT, CUSTOM, EXCLUDED }

class MainActivity : ComponentActivity() {

    /** TTS for previews and the voice list; alive only while the activity is visible. */
    private var speaker: Speaker? = null
    private var preview by mutableStateOf<NoisePlayer?>(null)
    private var previewEnd: Job? = null
    private var voices by mutableStateOf(emptyList<VoiceOption>())
    private var noVoice by mutableStateOf(false)
    private var engine by mutableStateOf<String?>(null)
    private var blockedEngine by mutableStateOf<String?>(null)
    private var voiceAppInUse by mutableStateOf(false)
    private var voiceRefresh: Job? = null
    private lateinit var shownLanguage: String

    // Reading starts whatever the answer; the notification is only an extra convenience.
    private val askNotifications =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { SleepService.start(this) }

    override fun attachBaseContext(base: Context) {
        shownLanguage = base.app.prefs.current.language
        super.attachBaseContext(base.localized(shownLanguage))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(SystemBarStyle.dark(Color.TRANSPARENT), SystemBarStyle.dark(Color.TRANSPARENT))
        setContent { SleepTheme { Root() } }
    }

    override fun onStart() {
        super.onStart()
        // Voices may have been added in the system settings, so the engine is opened again.
        speaker = Speaker(this) { ready ->
            engine = speaker?.engineName()
            blockedEngine = speaker?.blockedEngineName()
            voiceAppInUse = speaker?.enginePackage() == VOICE_APP
            if (!ready) noVoice = true
            else voiceRefresh = lifecycleScope.launch {
                // Setting a language makes some engines (Google) download its voices only now,
                // so the list is read again for a while until they appear.
                repeat(VOICE_CHECKS) {
                    loadVoices()
                    if (voices.any { !it.online } && !noVoice) return@launch
                    delay(VOICE_CHECK_MS)
                }
            }
        }
    }

    private fun loadVoices() {
        val s = app.prefs.current
        noVoice = speaker?.configure(s) != true
        voices = speaker?.voices(s.language).orEmpty().map { VoiceOption(it.name, it.locale.country, it.isNetworkConnectionRequired) }
        if (!noVoice) SleepService.error.value = null
    }

    override fun onStop() {
        voiceRefresh?.cancel()
        stopPreview()
        speaker?.close()
        speaker = null
        SleepWidget.refresh(this) // the duration or language may have changed
        super.onStop()
    }

    private fun update(change: (Settings) -> Settings) {
        app.prefs.update(change)
        if (app.prefs.current.language != shownLanguage) recreate()
    }

    private fun sample() {
        stopPreview()
        val s = app.prefs.current
        val word = app.words.active(s.language).randomOrNull() ?: return
        speaker?.run { if (configure(s)) speak(word, s.volume) }
    }

    /** A short preview of the background sound; every further change extends it. */
    private fun sampleBackground() {
        val s = app.prefs.current
        if (preview?.kind != s.background) stopPreview()
        if (s.background == BackgroundSound.NONE) return
        val player = preview ?: NoisePlayer(this, s.background).also { preview = it }
        player.setVolume(s.backgroundVolume)
        previewEnd?.cancel()
        previewEnd = lifecycleScope.launch { delay(PREVIEW_MS); stopPreview() }
    }

    private fun stopPreview() {
        previewEnd?.cancel()
        preview?.stop()
        preview = null
    }

    private fun startSleep() {
        speaker?.stop()
        stopPreview()
        val needsPermission = Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        if (needsPermission) askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
        else SleepService.start(this)
    }

    private fun openFirst(vararg actions: String) {
        actions.any { runCatching { startActivity(Intent(it)) }.isSuccess }
    }

    private fun installVoice() = openFirst(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA, TTS_SETTINGS)
    private fun ttsSettings() = openFirst(TTS_SETTINGS, android.provider.Settings.ACTION_SETTINGS)

    /** The recommended speech app in Google Play (the store app, or the web page without it). */
    private fun voiceApp() {
        listOf("market://details?id=$VOICE_APP", "https://play.google.com/store/apps/details?id=$VOICE_APP")
            .any { runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(it))) }.isSuccess }
    }

    @Composable
    private fun Root() {
        val s by app.prefs.settings.collectAsStateWithLifecycle()
        val session by SleepService.state.collectAsStateWithLifecycle()
        val error by SleepService.error.collectAsStateWithLifecycle()
        var screen by rememberSaveable { mutableStateOf(Screen.HOME) }
        // Settings keep their scroll position while the word lists are open; a new visit from home starts at the top.
        var settingsVisit by rememberSaveable { mutableIntStateOf(0) }
        val settingsList = rememberSaveable(settingsVisit, saver = LazyListState.Saver) { LazyListState() }
        val snackbar = remember { SnackbarHostState() }
        val scope = rememberCoroutineScope()

        BackHandler(session == null && screen != Screen.HOME) {
            stopPreview()
            screen = if (screen == Screen.CUSTOM || screen == Screen.EXCLUDED) Screen.SETTINGS else Screen.HOME
        }

        // The last state is kept so the playing screen does not vanish during the closing crossfade.
        val lastSession = remember { mutableStateOf(session) }
        session?.let { lastSession.value = it }

        val view = when {
            session != null -> Screen.PLAYING
            !s.introSeen -> Screen.INTRO
            else -> screen
        }
        Crossfade(view, animationSpec = tween(400), label = "screen") { shown ->
            when (shown) {
                Screen.INTRO -> IntroScreen { update { it.copy(introSeen = true) } }
                Screen.HOME -> HomeScreen(
                    durationMin = s.durationMin,
                    noVoice = noVoice || error != null,
                    onDuration = { v -> update { it.copy(durationMin = v) } },
                    onStart = ::startSleep,
                    onSettings = { settingsVisit++; screen = Screen.SETTINGS },
                    onStats = { screen = Screen.STATS },
                    onAbout = { screen = Screen.ABOUT },
                    onInstallVoice = ::installVoice,
                    onlineVoices = voices.isNotEmpty() && voices.none { !it.online },
                )
                Screen.PLAYING -> lastSession.value?.let { state ->
                    PlayingScreen(
                        state = state,
                        snackbar = snackbar,
                        onPause = { SleepService.instance?.setPaused(!state.paused) },
                        onCancel = { SleepService.cancel() },
                        onInterval = { SleepService.instance?.setInterval(it) },
                        onNeverAgain = {
                            state.lastWord?.let { word ->
                                val lang = s.language
                                app.prefs.setExcluded(lang, word, true)
                                scope.launch {
                                    snackbar.currentSnackbarData?.dismiss()
                                    val result = snackbar.showSnackbar(
                                        getString(R.string.word_removed, word), getString(R.string.undo),
                                        duration = SnackbarDuration.Short,
                                    )
                                    if (result == SnackbarResult.ActionPerformed) app.prefs.setExcluded(lang, word, false)
                                }
                            }
                        },
                    )
                }
                Screen.SETTINGS -> SettingsScreen(
                    s, voices, noVoice, engine,
                    onChange = ::update,
                    onSample = ::sample,
                    backgroundPlaying = preview != null,
                    onBackgroundSample = ::sampleBackground,
                    onStopBackground = ::stopPreview,
                    onInstallVoice = ::installVoice,
                    onTtsSettings = ::ttsSettings,
                    onCustomWords = { screen = Screen.CUSTOM },
                    onExcludedWords = { screen = Screen.EXCLUDED },
                    blockedEngine = blockedEngine,
                    onVoiceApp = if (voiceAppInUse) null else ::voiceApp,
                    onBack = { stopPreview(); screen = Screen.HOME },
                    listState = settingsList,
                )
                Screen.STATS -> {
                    val records by remember { app.stats.all() }.collectAsStateWithLifecycle(null)
                    StatsScreen(
                        records ?: return@Crossfade, s.language,
                        onDelete = { id -> lifecycleScope.launch { app.stats.delete(id) } },
                        onClear = { lifecycleScope.launch { app.stats.clear() } },
                        onBack = { screen = Screen.HOME },
                    )
                }
                Screen.ABOUT -> AboutScreen { screen = Screen.HOME }
                Screen.CUSTOM -> WordListScreen(
                    s.customWords, s.language,
                    onAdd = { app.prefs.addCustom(s.language, it) },
                    onRemove = { app.prefs.removeCustom(s.language, it) },
                    onBack = { screen = Screen.SETTINGS },
                )
                Screen.EXCLUDED -> WordListScreen(
                    s.excludedWords, s.language,
                    onAdd = null,
                    onRemove = { app.prefs.setExcluded(s.language, it, false) },
                    onBack = { screen = Screen.SETTINGS },
                )
            }
        }
    }

    private companion object {
        const val PREVIEW_MS = 10_000L
        const val VOICE_CHECKS = 30
        const val VOICE_CHECK_MS = 2_000L
        const val TTS_SETTINGS = "com.android.settings.TTS_SETTINGS"
        /** BookFusion Voice: free, natural offline voices (Supertonic) for many languages. */
        const val VOICE_APP = "com.bookfusion.voice"
    }
}
