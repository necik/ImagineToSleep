package cz.jirnec.imaginetosleep.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import cz.jirnec.imaginetosleep.R
import cz.jirnec.imaginetosleep.data.SleepRecord
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

@Composable
fun StatsScreen(
    records: List<SleepRecord>,
    language: String,
    onDelete: (Long) -> Unit,
    onClear: () -> Unit,
    onBack: () -> Unit,
) {
    val res = LocalContext.current.resources
    var confirm by rememberSaveable { mutableStateOf(false) }
    val locale = Locale.forLanguageTag(language)
    val date = when (language) {
        "cs", "sk" -> DateTimeFormatter.ofPattern("EEEE d. M. yyyy", locale)
        "en" -> DateTimeFormatter.ofPattern("EEEE, MMM d, yyyy", locale)
        else -> DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(locale)
    }
    val time = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale)

    SubScreen(stringResource(R.string.stats), onBack, actions = {
        if (records.isNotEmpty()) IconButton({ confirm = true }) {
            Icon(Icons.Rounded.DeleteSweep, stringResource(R.string.clear_all))
        }
    }) {
        if (records.isEmpty()) item {
            Column(Modifier.fillMaxWidth().padding(top = 96.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                GlowingMoon(64)
                Spacer(Modifier.height(32.dp))
                Text(stringResource(R.string.stats_empty), color = Muted, textAlign = TextAlign.Center)
            }
        } else {
            item {
                GlassCard {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Total("${records.size}", R.string.stats_sessions)
                        Total(formatDuration(res, records.sumOf { it.playedMs }), R.string.stats_total)
                        Total("${records.sumOf { it.words }}", R.string.stats_words)
                    }
                }
            }
            items(records, key = { it.id }) { r ->
                val start = Instant.ofEpochMilli(r.startedAt).atZone(ZoneId.systemDefault())
                GlassCard(Modifier.animateItem()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(date.format(start).replaceFirstChar { it.titlecase(locale) })
                            Hint(
                                time.format(start) + "  ·  " + formatDuration(res, r.playedMs) + "  ·  " +
                                    pluralStringResource(R.plurals.n_words, r.words, r.words)
                            )
                            Text(
                                stringResource(if (r.completed) R.string.completed else R.string.cancelled),
                                Modifier.padding(top = 4.dp),
                                color = if (r.completed) Moon else Muted,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        IconButton({ onDelete(r.id) }) {
                            Icon(Icons.Rounded.Close, stringResource(R.string.delete), tint = Muted)
                        }
                    }
                }
            }
        }
    }
    // Texts are read here: the dialog window has its own context, which may not have the app language.
    val question = stringResource(R.string.clear_confirm)
    val yes = stringResource(R.string.clear_all)
    val no = stringResource(R.string.cancel)
    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false },
        text = { Text(question) },
        confirmButton = { TextButton({ confirm = false; onClear() }) { Text(yes) } },
        dismissButton = { TextButton({ confirm = false }) { Text(no) } },
    )
}

@Composable
private fun Total(value: String, label: Int) = Column(horizontalAlignment = Alignment.CenterHorizontally) {
    Text(value, style = MaterialTheme.typography.headlineMedium, color = Lavender)
    Text(stringResource(label), color = Muted, style = MaterialTheme.typography.labelMedium)
}
