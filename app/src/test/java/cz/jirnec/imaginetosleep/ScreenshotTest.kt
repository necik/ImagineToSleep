package cz.jirnec.imaginetosleep

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.captureRoboImage
import cz.jirnec.imaginetosleep.data.BackgroundSound
import cz.jirnec.imaginetosleep.data.Settings
import cz.jirnec.imaginetosleep.data.SleepRecord
import cz.jirnec.imaginetosleep.sleep.SessionState
import cz.jirnec.imaginetosleep.ui.AboutScreen
import cz.jirnec.imaginetosleep.ui.HomeScreen
import cz.jirnec.imaginetosleep.ui.IntroScreen
import cz.jirnec.imaginetosleep.ui.PlayingScreen
import cz.jirnec.imaginetosleep.ui.SettingsScreen
import cz.jirnec.imaginetosleep.ui.SleepTheme
import cz.jirnec.imaginetosleep.ui.StatsScreen
import cz.jirnec.imaginetosleep.ui.VoiceOption
import cz.jirnec.imaginetosleep.ui.WordListScreen
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "cs-w411dp-h891dp-xhdpi")
class ScreenshotTest {
    @get:Rule val rule = createComposeRule()

    private fun shot(name: String, content: @Composable () -> Unit) {
        rule.setContent { SleepTheme(content) }
        rule.onRoot().captureRoboImage("build/screenshots/$name.png")
    }

    /** The largest system font size (200 %), to check that nothing is cut off or overlaps. */
    private fun largeFont(name: String, content: @Composable () -> Unit) {
        RuntimeEnvironment.setFontScale(2f)
        shot("font2_$name", content)
    }

    private val settings = Settings("cs", background = BackgroundSound.RAIN, excluded = mapOf("cs" to setOf("žralok", "pavučina")))
    private val session = SessionState(1_200_000, 754_000, 8, words = 55, lastWord = "kočka")

    @Composable private fun Home() = HomeScreen(20, false, {}, {}, {}, {}, {}, {})

    @Test fun intro() = shot("intro") { IntroScreen {} }
    @Test fun home() = shot("home") { Home() }
    @Test @Config(qualifiers = "en-w320dp-h533dp-hdpi") fun homeSmall() = shot("home_small") { Home() }
    @Test fun playing() = shot("playing") { PlayingScreen(session, SnackbarHostState(), {}, {}, {}, {}) }
    @Test @Config(qualifiers = "cs-w320dp-h533dp-hdpi") fun playingSmall() =
        shot("playing_small") { PlayingScreen(session.copy(paused = true, remainingMs = 5_000_000, totalMs = 7_200_000), SnackbarHostState(), {}, {}, {}, {}) }
    @Test @Config(qualifiers = "cs-w411dp-h1500dp-xhdpi") fun settings() = shot("settings") {
        SettingsScreen(settings, List(5) { VoiceOption("v$it", "CZ", it > 1) }, false, "Speech Services by Google", {}, {}, false, {}, {}, {}, {}, {}, {}, {}, onVoiceApp = {})
    }
    @Test fun stats() = shot("stats") {
        StatsScreen(
            listOf(
                SleepRecord(1, 1_797_460_000_000, 1_200_000, 150, true),
                SleepRecord(2, 1_797_373_000_000, 1_000_000, 122, false),
                SleepRecord(3, 1_797_287_000_000, 4_500_000, 562, true),
            ), "cs", {}, {}, {},
        )
    }
    @Test fun statsEmpty() = shot("stats_empty") { StatsScreen(emptyList(), "cs", {}, {}, {}) }
    @Test @Config(qualifiers = "cs-w411dp-h1200dp-xhdpi") fun about() = shot("about") { AboutScreen {} }
    @Test fun custom() = shot("custom") { WordListScreen(setOf("chalupa u lesa", "Rex", "čtyřkolka"), "cs", {}, {}, {}) }

    // Ukrainian uses the system font instead of Quicksand, which has no Cyrillic.
    @Test @Config(qualifiers = "uk-w411dp-h891dp-xhdpi") fun homeUk() = shot("home_uk") { Home() }
    @Test @Config(qualifiers = "uk-w411dp-h1500dp-xhdpi") fun settingsUk() = shot("settings_uk") {
        SettingsScreen(settings.copy(language = "uk"), List(3) { VoiceOption("v$it", "UA", false) }, false, "RHVoice", {}, {}, false, {}, {}, {}, {}, {}, {}, {})
    }
    @Test @Config(qualifiers = "uk-w411dp-h1200dp-xhdpi") fun aboutUk() = shot("about_uk") { AboutScreen {} }
    @Test @Config(qualifiers = "sk-w411dp-h891dp-xhdpi") fun introSk() = shot("intro_sk") { IntroScreen {} }
    @Test @Config(qualifiers = "pt-w320dp-h533dp-hdpi") fun homeSmallPt() = shot("home_small_pt") { Home() }
    @Test @Config(qualifiers = "nl-w320dp-h533dp-hdpi") fun playingSmallNl() =
        shot("playing_small_nl") { PlayingScreen(session.copy(paused = true), SnackbarHostState(), {}, {}, {}, {}) }
    @Test @Config(qualifiers = "it-w411dp-h891dp-xhdpi") fun statsIt() = shot("stats_it") {
        StatsScreen(listOf(SleepRecord(1, 1_797_460_000_000, 1_200_000, 150, true)), "it", {}, {}, {})
    }

    @Test fun homeLargeFont() = largeFont("home") { Home() }
    @Test @Config(qualifiers = "de-w411dp-h891dp-xhdpi") fun playingLargeFont() =
        largeFont("playing") { PlayingScreen(session, SnackbarHostState(), {}, {}, {}, {}) }
    @Test @Config(qualifiers = "cs-w411dp-h3200dp-xhdpi") fun settingsLargeFont() = largeFont("settings") {
        SettingsScreen(settings, List(5) { VoiceOption("v$it", "CZ", it > 1) }, false, "Speech Services by Google", {}, {}, false, {}, {}, {}, {}, {}, {}, {})
    }
    @Test @Config(qualifiers = "cs-w411dp-h2600dp-xhdpi") fun aboutLargeFont() = largeFont("about") { AboutScreen {} }
    @Test fun introLargeFont() = largeFont("intro") { IntroScreen {} }
    @Test fun statsLargeFont() = largeFont("stats") {
        StatsScreen(listOf(SleepRecord(1, 1_797_460_000_000, 1_200_000, 150, true)), "cs", {}, {}, {})
    }
}
