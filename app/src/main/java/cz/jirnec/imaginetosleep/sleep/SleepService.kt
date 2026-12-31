package cz.jirnec.imaginetosleep.sleep

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.os.PowerManager
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import cz.jirnec.imaginetosleep.MainActivity
import cz.jirnec.imaginetosleep.R
import cz.jirnec.imaginetosleep.app
import cz.jirnec.imaginetosleep.data.BackgroundSound
import cz.jirnec.imaginetosleep.data.Settings
import cz.jirnec.imaginetosleep.data.SleepRecord
import cz.jirnec.imaginetosleep.data.StatsDao
import cz.jirnec.imaginetosleep.localized
import cz.jirnec.imaginetosleep.widget.SleepWidget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class SessionState(
    val totalMs: Long,
    val remainingMs: Long,
    val intervalSec: Int,
    val paused: Boolean = false,
    val words: Int = 0,
    val lastWord: String? = null,
)

enum class SleepError { NO_VOICE }

/** Saves one session to the statistics as it goes, so the record survives even if the app is killed. */
private class Recorder(private val dao: StatsDao) {
    private val startedAt = System.currentTimeMillis()
    private val lock = Mutex()
    private var id = 0L

    fun save(s: SessionState, completed: Boolean) {
        if (s.words == 0) return
        val record = SleepRecord(0, startedAt, s.totalMs - s.remainingMs, s.words, completed)
        scope.launch {
            lock.withLock { if (id == 0L) id = dao.insert(record) else dao.update(record.copy(id = id)) }
        }
    }

    private companion object {
        /** Lives with the process: the end of the service must not cancel the last write. */
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    }
}

/** Foreground service: reads words even with the screen off. */
class SleepService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var settings: Settings
    private lateinit var audio: AudioManager
    private var speaker: Speaker? = null
    private var noise: NoisePlayer? = null
    private var loop: Job? = null
    private var ttsTimeout: Job? = null
    private var recorder: Recorder? = null
    private var wakeLock: PowerManager.WakeLock? = null

    private val focus by lazy {
        AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            .setOnAudioFocusChangeListener { }
            .build()
    }

    private val noisyReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = setPaused(true)
    }

    override fun attachBaseContext(base: Context) =
        super.attachBaseContext(base.localized(base.app.prefs.current.language))

    override fun onBind(intent: Intent?) = null

    override fun onCreate() {
        super.onCreate()
        instance = this
        audio = getSystemService(AudioManager::class.java)
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL, getString(R.string.channel_name), NotificationManager.IMPORTANCE_LOW)
                .apply { setShowBadge(false) }
        )
        ContextCompat.registerReceiver(
            this, noisyReceiver, IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val session = _state.value
        when (intent?.action) {
            ACTION_START -> if (session != null) goForeground() else start()
            ACTION_TOGGLE -> if (session != null) { goForeground(); finish(false) } else start()
            ACTION_PAUSE -> if (session != null) setPaused(!session.paused) else stopSelf()
            ACTION_STOP -> if (session != null) finish(false) else stopSelf()
            else -> if (session == null) stopSelf()
        }
        return START_NOT_STICKY
    }

    private fun start() {
        settings = app.prefs.current
        val total = settings.durationMin.coerceAtLeast(1) * 60_000L
        error.value = null
        _state.value = SessionState(total, total, settings.intervalSec)
        if (!goForeground()) {
            _state.value = null
            stopSelf()
            return
        }
        // An empty word set (e.g. started from the widget): nothing to read. The app shows why.
        if (app.words.active(settings.language).isEmpty()) {
            finish(false)
            return
        }
        recorder = Recorder(app.stats)
        SleepWidget.refresh(this)
        wakeLock = getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "ImagineToSleep:session")
            .apply { setReferenceCounted(false) }
        holdWakeLock(true)
        openSpeaker { ok ->
            ttsTimeout?.cancel()
            if (ok) {
                if (settings.background != BackgroundSound.NONE) {
                    noise = NoisePlayer(this, settings.background).apply { setPaused(_state.value?.paused == true) }
                }
                loop = scope.launch { run() }
            } else fail()
        }
        ttsTimeout = scope.launch {
            delay(TTS_TIMEOUT_MS)
            fail()
        }
    }

    private fun fail() {
        error.value = SleepError.NO_VOICE
        finish(false)
    }

    private fun openSpeaker(onResult: (Boolean) -> Unit) {
        speaker?.close()
        speaker = Speaker(this, onDone = { audio.abandonAudioFocusRequest(focus) }) { ready ->
            if (_state.value != null) onResult(ready && speaker?.configure(settings) == true)
        }
    }

    private suspend fun run() {
        var last = SystemClock.elapsedRealtime()
        // The first word comes shortly after the start, not after a whole interval.
        var sinceWord = settings.intervalSec * 1000L - FIRST_WORD_DELAY_MS
        while (true) {
            delay(TICK_MS)
            val now = SystemClock.elapsedRealtime()
            val dt = now - last
            last = now
            val old = _state.value ?: return
            if (old.paused) continue
            if (audio.mode != AudioManager.MODE_NORMAL) { // ringing or in a call
                setPaused(true)
                continue
            }
            val s = old.copy(remainingMs = (old.remainingMs - dt).coerceAtLeast(0))
            sinceWord += dt
            _state.value = s
            if (s.remainingMs == 0L) {
                finish(true)
                return
            }
            val fade = if (settings.fadeOut) fadeProgress(s.remainingMs, s.totalMs) else 1f
            noise?.setVolume(settings.backgroundVolume * fade)
            if (sinceWord >= s.intervalSec * 1000L && s.remainingMs > LAST_WORD_MARGIN_MS) {
                sinceWord %= s.intervalSec * 1000L // carry the remainder so the interval does not drift
                sayNext(s)
            }
        }
    }

    private fun sayNext(s: SessionState) {
        val word = app.words.next(settings.language) ?: return
        val volume = settings.volume * if (settings.fadeOut) speechFade(s.remainingMs, s.totalMs) else 1f
        audio.requestAudioFocus(focus)
        if (speaker?.speak(word, volume) == true) {
            val spoken = s.copy(words = s.words + 1, lastWord = word)
            _state.value = spoken
            recorder?.save(spoken, false)
        } else {
            // The system may have killed the engine; a new one reads the next word.
            audio.abandonAudioFocusRequest(focus)
            openSpeaker { }
        }
    }

    fun setPaused(paused: Boolean) {
        val s = _state.value ?: return
        if (s.paused == paused) return
        _state.value = s.copy(paused = paused)
        if (paused) speaker?.stop()
        noise?.setPaused(paused)
        holdWakeLock(!paused)
        goForeground()
    }

    fun setInterval(seconds: Int) {
        _state.value = _state.value?.copy(intervalSec = seconds)
    }

    private fun holdWakeLock(hold: Boolean) {
        val lock = wakeLock ?: return
        val s = _state.value
        if (hold && s != null) lock.acquire(s.remainingMs + 60_000) else if (lock.isHeld) lock.release()
    }

    private fun finish(completed: Boolean) {
        val s = _state.value ?: return
        recorder?.save(s, completed)
        _state.value = null
        ttsTimeout?.cancel()
        release()
        SleepWidget.refresh(this)
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
        loop?.cancel()
        loop = null
    }

    private fun release() {
        speaker?.close()
        speaker = null
        noise?.stop()
        noise = null
        audio.abandonAudioFocusRequest(focus)
        wakeLock?.let { if (it.isHeld) it.release() }
        wakeLock = null
    }

    override fun onDestroy() {
        finish(false)
        instance = null
        unregisterReceiver(noisyReceiver)
        scope.cancel()
        super.onDestroy()
    }

    // --- notification ---

    private fun goForeground() = runCatching {
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q)
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK else 0
        ServiceCompat.startForeground(this, NOTIFICATION_ID, notification(), type)
    }.isSuccess

    private fun notification(): Notification {
        val s = _state.value
        val paused = s?.paused == true
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
        )
        fun action(name: String) = PendingIntent.getService(
            this, 0, Intent(this, SleepService::class.java).setAction(name), PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_moon)
            .setContentTitle(getString(if (paused) R.string.notif_paused else R.string.notif_running))
            .setContentIntent(open)
            .setOngoing(true)
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setCategory(NotificationCompat.CATEGORY_TRANSPORT)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setShowWhen(!paused)
            .setWhen(System.currentTimeMillis() + (s?.remainingMs ?: 0))
            .setUsesChronometer(!paused)
            .setChronometerCountDown(!paused)
            .addAction(0, getString(if (paused) R.string.resume else R.string.pause), action(ACTION_PAUSE))
            .addAction(0, getString(R.string.stop), action(ACTION_STOP))
            .build()
    }

    companion object {
        const val ACTION_TOGGLE = "cz.jirnec.imaginetosleep.TOGGLE"
        private const val ACTION_START = "cz.jirnec.imaginetosleep.START"
        private const val ACTION_PAUSE = "cz.jirnec.imaginetosleep.PAUSE"
        private const val ACTION_STOP = "cz.jirnec.imaginetosleep.STOP"
        private const val CHANNEL = "sleep"
        private const val NOTIFICATION_ID = 1
        private const val TICK_MS = 200L
        private const val FIRST_WORD_DELAY_MS = 2_000L
        private const val LAST_WORD_MARGIN_MS = 2_000L
        private const val TTS_TIMEOUT_MS = 15_000L

        private val _state = MutableStateFlow<SessionState?>(null)
        val state: StateFlow<SessionState?> = _state
        val error = MutableStateFlow<SleepError?>(null)

        /** The running service within the process, set in onCreate/onDestroy. */
        var instance: SleepService? = null
            private set

        fun start(context: Context) = ContextCompat.startForegroundService(
            context, Intent(context, SleepService::class.java).setAction(ACTION_START),
        )

        fun cancel() { instance?.finish(false) }
    }
}
