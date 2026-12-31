package cz.jirnec.imaginetosleep

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.OpenableColumns
import android.speech.tts.TextToSpeech
import android.widget.Toast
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
import androidx.compose.runtime.LaunchedEffect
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
import cz.jirnec.imaginetosleep.data.WordRepository
import cz.jirnec.imaginetosleep.data.WordSets
import cz.jirnec.imaginetosleep.sleep.NoisePlayer
import cz.jirnec.imaginetosleep.sleep.SleepService
import cz.jirnec.imaginetosleep.sleep.Speaker
import cz.jirnec.imaginetosleep.ui.AboutScreen
import cz.jirnec.imaginetosleep.ui.HomeScreen
import cz.jirnec.imaginetosleep.ui.IntroScreen
import cz.jirnec.imaginetosleep.ui.NameDialog
import cz.jirnec.imaginetosleep.ui.PlayingScreen
import cz.jirnec.imaginetosleep.ui.SettingsScreen
import cz.jirnec.imaginetosleep.ui.SleepTheme
import cz.jirnec.imaginetosleep.ui.StatsScreen
import cz.jirnec.imaginetosleep.ui.VoiceOption
import cz.jirnec.imaginetosleep.ui.WordListScreen
import cz.jirnec.imaginetosleep.ui.WordSetScreen
import cz.jirnec.imaginetosleep.widget.SleepWidget
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream

private enum class Screen { INTRO, HOME, PLAYING, SETTINGS, STATS, ABOUT, WORD_SET, EXCLUDED }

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
    /** The set a picked file is imported into; null = a new set named after the file. */
    private var importTarget: String? = null
    private var exportSet: String? = null
    /** A set to open once it has been created from a file. */
    private var createdSet by mutableStateOf<String?>(null)

    private val importFile = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) importWords(uri, importTarget)
    }
    private val exportFile = registerForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        val set = app.wordSets[exportSet]
        if (uri != null && set != null) runCatching {
            contentResolver.openOutputStream(uri, "wt")!!.use { it.write(WordSets.export(set)) }
        }.onSuccess { toast(getString(R.string.export_done)) }
    }

    // Reading starts whatever the answer; the notification is only an extra convenience.
    private val askNotifications =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { SleepService.start(this) }

    override fun attachBaseContext(base: Context) {
        shownLanguage = base.app.prefs.current.language
        super.attachBaseContext(base.localized(shownLanguage))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        importTarget = savedInstanceState?.getString(KEY_IMPORT)
        exportSet = savedInstanceState?.getString(KEY_EXPORT)
        enableEdgeToEdge(SystemBarStyle.dark(Color.TRANSPARENT), SystemBarStyle.dark(Color.TRANSPARENT))
        setContent { SleepTheme { Root() } }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(KEY_IMPORT, importTarget)
        outState.putString(KEY_EXPORT, exportSet)
    }

    private fun toast(text: String) = Toast.makeText(this, text, Toast.LENGTH_LONG).show()

    private fun pickFile(target: String?) {
        importTarget = target
        runCatching { importFile.launch(arrayOf("text/*", "application/octet-stream")) }
    }

    private fun importWords(uri: Uri, target: String?) {
        val words = runCatching { WordSets.parse(readLimited(uri)) }.getOrNull()
        when {
            words == null -> toast(getString(R.string.import_failed))
            words.isEmpty() -> toast(getString(R.string.import_empty))
            else -> {
                val id = target?.takeIf { app.wordSets[it] != null } ?: app.wordSets.create(fileName(uri)).id.also { id ->
                    app.prefs.update { it.copy(wordSet = id) }
                    createdSet = id
                }
                val result = app.wordSets.add(id, words)
                toast(getString(R.string.import_done, result.added, result.skipped))
            }
        }
    }

    /** The file's bytes; a file too big for a word list is refused. */
    private fun readLimited(uri: Uri): ByteArray = contentResolver.openInputStream(uri)!!.use { input ->
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        while (true) {
            val n = input.read(buffer)
            if (n < 0) break
            out.write(buffer, 0, n)
            check(out.size() <= MAX_IMPORT_BYTES)
        }
        out.toByteArray()
    }

    private fun fileName(uri: Uri): String = runCatching {
        contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)!!.use { c ->
            c.moveToFirst()
            c.getString(0).substringBeforeLast('.').trim()
        }
    }.getOrNull()?.takeIf { it.isNotEmpty() }?.take(WordSets.MAX_LENGTH) ?: getString(R.string.new_set)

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
        val sets by app.wordSets.sets.collectAsStateWithLifecycle()
        val activeSet = sets.firstOrNull { it.id == s.wordSet }
        var openSet by rememberSaveable { mutableStateOf<String?>(null) }
        var naming by rememberSaveable { mutableStateOf(false) }

        createdSet?.let { id ->
            LaunchedEffect(id) {
                openSet = id
                screen = Screen.WORD_SET
                createdSet = null
            }
        }

        BackHandler(session == null && screen != Screen.HOME) {
            stopPreview()
            screen = if (screen == Screen.WORD_SET || screen == Screen.EXCLUDED) Screen.SETTINGS else Screen.HOME
        }

        if (naming) NameDialog(R.string.new_set, R.string.create, "", { naming = false }) { name ->
            naming = false
            val set = app.wordSets.create(name)
            app.prefs.update { it.copy(wordSet = set.id) }
            openSet = set.id
            screen = Screen.WORD_SET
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
                    wordSet = activeSet?.name,
                    noWords = activeSet?.words?.isEmpty() == true,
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
                                // In a user set the word is deleted from it; default words are only hidden.
                                val setId = activeSet?.id
                                if (setId != null) app.wordSets.remove(setId, word) else app.prefs.setExcluded(lang, word, true)
                                scope.launch {
                                    snackbar.currentSnackbarData?.dismiss()
                                    val result = snackbar.showSnackbar(
                                        getString(R.string.word_removed, word), getString(R.string.undo),
                                        duration = SnackbarDuration.Short,
                                    )
                                    if (result == SnackbarResult.ActionPerformed) {
                                        if (setId != null) app.wordSets.add(setId, listOf(word)) else app.prefs.setExcluded(lang, word, false)
                                    }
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
                    onExcludedWords = { screen = Screen.EXCLUDED },
                    blockedEngine = blockedEngine,
                    onVoiceApp = if (voiceAppInUse) null else ::voiceApp,
                    onBack = { stopPreview(); screen = Screen.HOME },
                    listState = settingsList,
                    sets = sets,
                    defaultWords = remember(s.language, s.excludedWords) { app.words.defaultWords(s.language).size },
                    onOpenSet = { openSet = it; screen = Screen.WORD_SET },
                    onNewSet = { naming = true },
                    onImportSet = { pickFile(null) },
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
                Screen.WORD_SET -> {
                    val set = sets.firstOrNull { it.id == openSet }
                    if (set == null) LaunchedEffect(Unit) { screen = Screen.SETTINGS }
                    else WordSetScreen(
                        set, s.language,
                        onAdd = { app.wordSets.add(set.id, listOf(it)) },
                        onRemove = { app.wordSets.remove(set.id, it) },
                        onRename = { app.wordSets.rename(set.id, it) },
                        onDelete = {
                            app.wordSets.delete(set.id)
                            app.prefs.forgetUsed(WordRepository.deckKey(set.id))
                            if (s.wordSet == set.id) app.prefs.update { it.copy(wordSet = null) }
                            screen = Screen.SETTINGS
                        },
                        onImport = { pickFile(set.id) },
                        onExport = {
                            exportSet = set.id
                            runCatching { exportFile.launch("${set.name}.txt") }
                        },
                        onBack = { screen = Screen.SETTINGS },
                    )
                }
                Screen.EXCLUDED -> WordListScreen(
                    s.excludedWords, s.language,
                    onRestore = { app.prefs.setExcluded(s.language, it, false) },
                    onBack = { screen = Screen.SETTINGS },
                )
            }
        }
    }

    private companion object {
        const val PREVIEW_MS = 10_000L
        const val MAX_IMPORT_BYTES = 2 * 1024 * 1024
        const val KEY_IMPORT = "import_target"
        const val KEY_EXPORT = "export_set"
        const val VOICE_CHECKS = 30
        const val VOICE_CHECK_MS = 2_000L
        const val TTS_SETTINGS = "com.android.settings.TTS_SETTINGS"
        /** BookFusion Voice: free, natural offline voices (Supertonic) for many languages. */
        const val VOICE_APP = "com.bookfusion.voice"
    }
}
