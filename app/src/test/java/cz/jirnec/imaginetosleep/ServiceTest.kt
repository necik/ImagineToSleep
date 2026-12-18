package cz.jirnec.imaginetosleep

import android.content.Intent
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import cz.jirnec.imaginetosleep.sleep.SleepService
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowTextToSpeech
import java.time.Duration

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ServiceTest {
    private val app = ApplicationProvider.getApplicationContext<App>()
    private val looper get() = shadowOf(Looper.getMainLooper())

    private fun launch(): SleepService {
        ShadowTextToSpeech.addLanguageAvailability(java.util.Locale.US)
        ShadowTextToSpeech.addLanguageAvailability(java.util.Locale.forLanguageTag("cs-CZ"))
        val c = Robolectric.buildService(SleepService::class.java, Intent(SleepService.ACTION_TOGGLE))
        c.create().startCommand(0, 1)
        looper.idle()
        shadowOf(ShadowTextToSpeech.getLastTextToSpeechInstance()).onInitListener.onInit(0)
        looper.idle()
        return c.get()
    }

    private fun pass(seconds: Long) = repeat(seconds.toInt() * 5) { looper.idleFor(Duration.ofMillis(200)) }

    /** Lets the database writes, which hop between threads, finish. */
    private fun settle() = repeat(60) { Thread.sleep(20); looper.idle() }

    private fun records() = runBlocking { app.stats.all().first() }

    @Test fun wholeSession() {
        app.prefs.update { it.copy(durationMin = 1, intervalSec = 10) }
        val service = launch()
        assertNotNull(SleepService.state.value)
        pass(3)
        assertEquals(1, SleepService.state.value!!.words)
        assertTrue(SleepService.state.value!!.lastWord in app.words.active(app.prefs.current.language))

        // Pause stops both the time and the words.
        service.setPaused(true)
        val frozen = SleepService.state.value!!
        pass(30)
        assertEquals(frozen, SleepService.state.value)
        service.setPaused(false)

        // An interval change applies at once and is not written to the settings.
        service.setInterval(5)
        pass(25)
        assertTrue("${SleepService.state.value}", SleepService.state.value!!.words in 5..6)
        assertEquals(10, app.prefs.current.intervalSec)

        pass(40)
        assertNull(SleepService.state.value)
        settle()
        val r = records().single()
        assertTrue(r.completed)
        assertEquals(60_000L, r.playedMs)
        assertTrue("$r", r.words in 10..13)
    }

    @Test fun cancelledSessionIsRecorded() {
        val before = records().size
        app.prefs.update { it.copy(durationMin = 20, intervalSec = 8) }
        launch()
        pass(12)
        SleepService.cancel()
        settle()
        assertNull(SleepService.state.value)
        assertEquals(before + 1, records().size)
        assertFalse(records().first().completed)
    }
}
