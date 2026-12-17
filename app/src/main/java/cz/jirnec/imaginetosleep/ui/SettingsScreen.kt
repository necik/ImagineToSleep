package cz.jirnec.imaginetosleep.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import cz.jirnec.imaginetosleep.R
import cz.jirnec.imaginetosleep.data.BackgroundSound
import cz.jirnec.imaginetosleep.data.Settings
import kotlin.math.roundToInt

/** Hlas k výběru; země se ukazuje jen tam, kde jich je víc. */
data class VoiceOption(val id: String, val country: String, val online: Boolean)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    s: Settings,
    voices: List<VoiceOption>,
    noVoice: Boolean,
    onChange: ((Settings) -> Settings) -> Unit,
    onSample: () -> Unit,
    backgroundPlaying: Boolean,
    onBackgroundSample: () -> Unit,
    onStopBackground: () -> Unit,
    onInstallVoice: () -> Unit,
    onTtsSettings: () -> Unit,
    onCustomWords: () -> Unit,
    onExcludedWords: () -> Unit,
    onBack: () -> Unit,
) = SubScreen(stringResource(R.string.settings), onBack) {
    item { SectionTitle(stringResource(R.string.language)) }
    item {
        GlassCard {
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                listOf("cs" to "Čeština", "en" to "English").forEachIndexed { i, (code, name) ->
                    SegmentedButton(
                        selected = s.language == code,
                        onClick = { onChange { it.copy(language = code) } },
                        shape = SegmentedButtonDefaults.itemShape(i, 2),
                        colors = SegmentedButtonDefaults.colors(inactiveContainerColor = Color.Transparent),
                    ) { Text(name) }
                }
            }
            Hint(stringResource(R.string.language_hint))
        }
    }
    item { SectionTitle(stringResource(R.string.reading)) }
    item {
        GlassCard {
            IntervalSlider(s.intervalSec) { v -> onChange { it.copy(intervalSec = v) } }
            Spacer(Modifier.height(8.dp))
            Row(
                Modifier.fillMaxWidth()
                    .toggleable(s.fadeOut, role = Role.Switch) { v -> onChange { it.copy(fadeOut = v) } },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(stringResource(R.string.fade_out))
                    Hint(stringResource(R.string.fade_out_hint))
                }
                Switch(s.fadeOut, null)
            }
        }
    }
    item { SectionTitle(stringResource(R.string.voice)) }
    item {
        GlassCard {
            if (noVoice) {
                Text(stringResource(R.string.no_voice), color = Moon)
                TextButton(onInstallVoice) { Text(stringResource(R.string.install_voice)) }
            }
            if (voices.size > 1) {
                val showCountry = voices.distinctBy { it.country }.size > 1
                val selected = voices.find { it.id == s.voice }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        Choice(stringResource(R.string.voice_default_offline), selected == null) {
                            onChange { it.copy(voices = it.voices - it.language) }
                            onSample()
                        }
                    }
                    itemsIndexed(voices) { i, v ->
                        val name = stringResource(R.string.voice_n, i + 1)
                        val kind = stringResource(if (v.online) R.string.voice_online else R.string.voice_offline)
                        val label = listOfNotNull(name, v.country.takeIf { showCountry }, kind).joinToString(" · ")
                        Choice(label, v == selected) {
                            onChange { it.copy(voices = it.voices + (it.language to v.id)) }
                            onSample()
                        }
                    }
                }
                Hint(stringResource(R.string.voice_hint))
                Spacer(Modifier.height(12.dp))
            }
            PercentSlider(R.string.rate, s.rate, 0.5f..1.5f, onSample) { v -> onChange { it.copy(rate = v) } }
            PercentSlider(R.string.pitch, s.pitch, 0.5f..1.5f, onSample) { v -> onChange { it.copy(pitch = v) } }
            PercentSlider(R.string.volume, s.volume, 0.1f..1f, onSample) { v -> onChange { it.copy(volume = v) } }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(onSample) {
                    Icon(Icons.AutoMirrored.Rounded.VolumeUp, null, Modifier.padding(end = 8.dp))
                    Text(stringResource(R.string.sample))
                }
                TextButton(onTtsSettings) { Text(stringResource(R.string.tts_settings)) }
            }
        }
    }
    item { SectionTitle(stringResource(R.string.background)) }
    item {
        GlassCard {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    BackgroundSound.NONE to R.string.bg_none,
                    BackgroundSound.RAIN to R.string.bg_rain,
                    BackgroundSound.BROWN to R.string.bg_brown,
                    BackgroundSound.WHITE to R.string.bg_white,
                ).forEach { (kind, label) ->
                    Choice(stringResource(label), s.background == kind) {
                        onChange { it.copy(background = kind) }
                        onBackgroundSample()
                    }
                }
            }
            if (s.background != BackgroundSound.NONE) {
                Spacer(Modifier.height(8.dp))
                PercentSlider(R.string.volume, s.backgroundVolume, 0.05f..1f) { v ->
                    onChange { it.copy(backgroundVolume = v) }
                    onBackgroundSample()
                }
                FilledTonalButton(if (backgroundPlaying) onStopBackground else onBackgroundSample) {
                    Icon(
                        if (backgroundPlaying) Icons.Rounded.Stop else Icons.AutoMirrored.Rounded.VolumeUp,
                        null, Modifier.padding(end = 8.dp),
                    )
                    Text(stringResource(if (backgroundPlaying) R.string.stop_sample else R.string.sample))
                }
            }
        }
    }
    item { SectionTitle(stringResource(R.string.words)) }
    item {
        GlassCard {
            LinkRow(R.string.custom_words, s.customWords.size, onCustomWords)
            LinkRow(R.string.excluded_words, s.excludedWords.size, onExcludedWords)
        }
    }
}

@Composable
private fun Choice(label: String, selected: Boolean, onClick: () -> Unit) =
    FilterChip(selected, onClick, { Text(label) })

@Composable
private fun PercentSlider(
    label: Int,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onDone: () -> Unit = {},
    onChange: (Float) -> Unit,
) = LabeledSlider(stringResource(label), value, range, "${(value * 100).roundToInt()} %", onDone, onChange)

@Composable
private fun LinkRow(label: Int, count: Int, onClick: () -> Unit) = Row(
    Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 12.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    Text(stringResource(label), Modifier.weight(1f))
    Text(pluralStringResource(R.plurals.n_words, count, count), color = Muted)
    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = Muted)
}

@Composable
fun Hint(text: String) = Text(
    text,
    Modifier.padding(top = 4.dp),
    color = Muted,
    style = MaterialTheme.typography.bodySmall,
)
