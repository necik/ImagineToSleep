package cz.jirnec.imaginetosleep

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.captureRoboImage
import cz.jirnec.imaginetosleep.data.LANGUAGES
import cz.jirnec.imaginetosleep.sleep.SessionState
import cz.jirnec.imaginetosleep.ui.HomeScreen
import cz.jirnec.imaginetosleep.ui.PlayingScreen
import cz.jirnec.imaginetosleep.ui.SleepTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Screenshots for the website (website/img), one set per language:
 * ./gradlew -I C:/android_projects/gradle-home/init.gradle testDebugUnitTest --tests '*WebsiteShots*' -Proborazzi.test.record=true
 * then copy app/build/screenshots/web/ to website/img/.
 */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class WebsiteShots(private val lang: String) {
    @get:Rule val rule = createComposeRule()

    private fun shot(name: String, content: @Composable () -> Unit) {
        RuntimeEnvironment.setQualifiers("$lang-w360dp-h740dp-hdpi")
        rule.setContent { SleepTheme(content) }
        rule.onRoot().captureRoboImage("build/screenshots/web/$name-$lang.png")
    }

    @Test fun home() = shot("home") { HomeScreen(20, false, {}, {}, {}, {}, {}, {}) }

    @Test fun playing() = shot("playing") {
        PlayingScreen(SessionState(1_200_000, 754_000, 8, words = 55, lastWord = CAT.getValue(lang)), SnackbarHostState(), {}, {}, {}, {})
    }

    companion object {
        private val CAT = mapOf(
            "cs" to "kočka", "de" to "Katze", "en" to "cat", "es" to "gato", "fr" to "chat", "it" to "gatto",
            "nl" to "kat", "pl" to "kot", "pt" to "gato", "sk" to "mačka", "uk" to "кіт",
        )

        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun languages() = LANGUAGES.map { arrayOf<Any>(it) }
    }
}
