package cz.jirnec.imaginetosleep.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cz.jirnec.imaginetosleep.BuildConfig
import cz.jirnec.imaginetosleep.R

/** The website: the Czech domain for Czech and Slovak (it shows the page in Czech), otherwise the international one. */
private fun websiteUrl(language: String) =
    if (language == "cs" || language == "sk") "https://usinator.cz" else "https://imaginetosleep.pages.dev"
private const val GITHUB_URL = "https://github.com/necik/ImagineToSleep"

@Composable
private fun Link(label: Int, url: String) {
    val uri = LocalUriHandler.current
    Column(
        Modifier.fillMaxWidth()
            .clickable(role = Role.Button) { runCatching { uri.openUri(url) } }
            .padding(vertical = 6.dp),
    ) {
        Text(stringResource(label), color = Muted, style = MaterialTheme.typography.labelMedium)
        Text(url.removePrefix("https://"), color = Lavender)
    }
}

@Composable
fun AboutScreen(onBack: () -> Unit) = SubScreen(stringResource(R.string.about), onBack) {
    item {
        Column(
            Modifier.fillMaxWidth().padding(top = 72.dp, bottom = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            GlowingMoon()
            Spacer(Modifier.height(20.dp))
            Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineMedium)
            Text(stringResource(R.string.version, BuildConfig.VERSION_NAME), color = Muted)
        }
    }
    item {
        GlassCard {
            Fact(R.string.author, "Jiří Nečas")
            Fact(R.string.license, "GNU GPL 3.0")
            Link(R.string.website, websiteUrl(LocalConfiguration.current.locales[0].language))
            Link(R.string.source_code, GITHUB_URL)
        }
    }
    item { SectionTitle(stringResource(R.string.technique)) }
    item { GlassCard { Text(stringResource(R.string.technique_text), lineHeight = 24.sp) } }
    item { SectionTitle(stringResource(R.string.how_to)) }
    item { GlassCard { HowToSteps() } }
    item { SectionTitle(stringResource(R.string.sources)) }
    item {
        GlassCard {
            Text(stringResource(R.string.sources_text), style = MaterialTheme.typography.bodySmall, lineHeight = 22.sp)
        }
    }
    item { SectionTitle(stringResource(R.string.sound_source)) }
    item {
        GlassCard {
            Text("Stereo rain ambience, brianbaltar, freesound.org (CC0)", style = MaterialTheme.typography.bodySmall)
        }
    }
    item { Hint(stringResource(R.string.privacy)) }
}

@Composable
private fun Fact(label: Int, value: String) = Column(Modifier.padding(vertical = 6.dp)) {
    Text(stringResource(label), color = Muted, style = MaterialTheme.typography.labelMedium)
    Text(value)
}

@Composable
private fun HowToSteps() = Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
    listOf(R.string.how_to_1, R.string.how_to_2, R.string.how_to_3).forEachIndexed { i, text ->
        Row {
            Text("${i + 1}", Modifier.widthIn(min = 20.dp).padding(end = 16.dp), color = Moon, style = MaterialTheme.typography.titleLarge)
            Text(stringResource(text), lineHeight = 24.sp)
        }
    }
}

/** Shown only on the first start. */
@Composable
fun IntroScreen(onDone: () -> Unit) = NightSky {
    Column(
        Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        GlowingMoon()
        Spacer(Modifier.height(28.dp))
        Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(28.dp))
        GlassCard(Modifier.widthIn(max = 420.dp)) { HowToSteps() }
        Spacer(Modifier.height(28.dp))
        Button(onDone, Modifier.widthIn(max = 420.dp).fillMaxWidth().height(60.dp)) {
            Text(stringResource(R.string.got_it), fontSize = 18.sp)
        }
    }
}
