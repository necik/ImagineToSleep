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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import cz.jirnec.imaginetosleep.R
import cz.jirnec.imaginetosleep.data.BackgroundSound
import cz.jirnec.imaginetosleep.data.LANGUAGES
import cz.jirnec.imaginetosleep.data.LANGUAGE_NAMES
import cz.jirnec.imaginetosleep.data.Settings
import cz.jirnec.imaginetosleep.data.WordSet
import kotlin.math.roundToInt

/** A voice to choose; the country is shown only where there are several. */
data class VoiceOption(val id: String, val country: String, val online: Boolean)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    s: Settings,
    voices: List<VoiceOption>,
    noVoice: Boolean,
    engine: String?,
    onChange: ((Settings) -> Settings) -> Unit,
    onSample: () -> Unit,
    backgroundPlaying: Boolean,
    onBackgroundSample: () -> Unit,
    onStopBackground: () -> Unit,
    onInstallVoice: () -> Unit,
    onTtsSettings: () -> Unit,
    onExcludedWords: () -> Unit,
    onBack: () -> Unit,
    listState: LazyListState = rememberLazyListState(),
    /** The phone's preferred engine, if it refuses this app and another one reads instead (Samsung). */
    blockedEngine: String? = null,
    /** Opens the recommended speech app in Google Play; null hides the tip (it is already in use). */
    onVoiceApp: (() -> Unit)? = null,
    sets: List<WordSet> = emptyList(),
    /** Number of words in the default set of the language. */
    defaultWords: Int = 0,
    onOpenSet: (String) -> Unit = {},
    onNewSet: () -> Unit = {},
    onImportSet: () -> Unit = {},
) = SubScreen(stringResource(R.string.settings), onBack, listState = listState) {
    item { SectionTitle(stringResource(R.string.language)) }
    item {
        GlassCard {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LANGUAGES.forEach { code ->
                    Choice(LANGUAGE_NAMES.getValue(code), s.language == code) { onChange { it.copy(language = code) } }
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
            if (engine != null) {
                Text(stringResource(R.string.voice_engine), color = Muted, style = MaterialTheme.typography.labelMedium)
                Text(engine)
                if (blockedEngine != null) Hint(stringResource(R.string.voice_engine_blocked, blockedEngine, engine))
            }
            Hint(stringResource(R.string.voice_engine_hint))
            FilledTonalButton(onTtsSettings, Modifier.padding(top = 8.dp, bottom = 12.dp)) {
                Icon(Icons.Rounded.RecordVoiceOver, null, Modifier.padding(end = 8.dp))
                Text(stringResource(R.string.tts_settings))
            }
            if (onVoiceApp != null) {
                Hint(stringResource(R.string.voice_tip))
                TextButton(onVoiceApp, Modifier.padding(bottom = 8.dp)) { Text(stringResource(R.string.voice_tip_open)) }
            }
            val hasOffline = voices.any { !it.online }
            if (noVoice) {
                Text(stringResource(R.string.no_voice), color = Moon)
                if (voices.isNotEmpty()) Hint(stringResource(R.string.choose_online_voice))
                TextButton(onInstallVoice) { Text(stringResource(R.string.install_voice)) }
            }
            // With online voices only, there is no default offline voice to offer.
            if (voices.size > 1 || voices.isNotEmpty() && !hasOffline) {
                val showCountry = voices.map { it.country }.filter { it.isNotBlank() }.distinct().size > 1
                val selected = voices.find { it.id == s.voice }
                // Start scrolled to the chosen voice so it is visible (item 0 is the default voice).
                val row = rememberLazyListState(initialFirstVisibleItemIndex = voices.indexOf(selected).coerceAtLeast(0))
                LazyRow(state = row, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (hasOffline) item {
                        Choice(stringResource(R.string.voice_default_offline), selected == null) {
                            onChange { it.copy(voices = it.voices - it.language) }
                            onSample()
                        }
                    }
                    itemsIndexed(voices) { i, v ->
                        val name = stringResource(R.string.voice_n, i + 1)
                        val kind = stringResource(if (v.online) R.string.voice_online else R.string.voice_offline)
                        val label = listOfNotNull(name, v.country.takeIf { showCountry && it.isNotBlank() }, kind).joinToString(" · ")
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
            FilledTonalButton(onSample) {
                Icon(Icons.AutoMirrored.Rounded.VolumeUp, null, Modifier.padding(end = 8.dp))
                Text(stringResource(R.string.sample))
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
            val active = s.wordSet?.takeIf { id -> sets.any { it.id == id } }
            SetRow(stringResource(R.string.default_set), defaultWords, active == null, { onChange { it.copy(wordSet = null) } })
            sets.forEach { set ->
                SetRow(set.name, set.words.size, active == set.id, { onChange { it.copy(wordSet = set.id) } }) { onOpenSet(set.id) }
            }
            FlowRow(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(onNewSet) {
                    Icon(Icons.Rounded.Add, null, Modifier.padding(end = 8.dp))
                    Text(stringResource(R.string.new_set))
                }
                FilledTonalButton(onImportSet) {
                    Icon(Icons.Rounded.FileDownload, null, Modifier.padding(end = 8.dp))
                    Text(stringResource(R.string.import_file))
                }
            }
        }
    }
    item { Hint(stringResource(R.string.set_hint)) }
    item { GlassCard { LinkRow(R.string.excluded_words, s.excludedWords.size, onExcludedWords) } }
}

/** A word set to choose; user sets have an edit button. */
@Composable
private fun SetRow(name: String, count: Int, selected: Boolean, onSelect: () -> Unit, onEdit: (() -> Unit)? = null) = Row(
    Modifier.fillMaxWidth().selectable(selected, role = Role.RadioButton, onClick = onSelect).padding(vertical = 2.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    RadioButton(selected, null, Modifier.padding(end = 12.dp))
    Column(Modifier.weight(1f)) {
        Text(name)
        Text(pluralStringResource(R.plurals.n_words, count, count), color = Muted, style = MaterialTheme.typography.bodySmall)
    }
    if (onEdit != null) IconButton(onEdit) { Icon(Icons.Rounded.Edit, stringResource(R.string.edit_set, name), tint = Lavender) }
    else Spacer(Modifier.size(48.dp))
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
