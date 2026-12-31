package cz.jirnec.imaginetosleep.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cz.jirnec.imaginetosleep.R

@Composable
fun HomeScreen(
    durationMin: Int,
    noVoice: Boolean,
    onDuration: (Int) -> Unit,
    onStart: () -> Unit,
    onSettings: () -> Unit,
    onStats: () -> Unit,
    onAbout: () -> Unit,
    onInstallVoice: () -> Unit,
    /** The engine has online voices only; one can be chosen in the settings. */
    onlineVoices: Boolean = false,
    /** Name of the active user word set; null for the default words. */
    wordSet: String? = null,
    /** The active word set has no words, so reading cannot start. */
    noWords: Boolean = false,
) = NightSky {
    Column(Modifier.fillMaxSize().safeDrawingPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.app_name),
                Modifier.padding(start = 12.dp).weight(1f),
                style = MaterialTheme.typography.titleLarge,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            ToolbarIcon(Icons.Outlined.BarChart, R.string.stats, onStats)
            ToolbarIcon(Icons.Outlined.Settings, R.string.settings, onSettings)
            ToolbarIcon(Icons.Outlined.Info, R.string.about, onAbout)
        }
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            // On a short screen (or in landscape) the time picker takes priority,
            // and a missing voice warning is more important than the moon.
            if (LocalConfiguration.current.screenHeightDp >= 640) {
                if (!noVoice) {
                    GlowingMoon()
                    Spacer(Modifier.height(24.dp))
                }
                Text(
                    stringResource(R.string.tagline),
                    color = Muted,
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.bodyLarge,
                )
                Spacer(Modifier.height(28.dp))
            }
            GlassCard(Modifier.widthIn(max = 420.dp)) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LabeledWheel(durationMin / 60, 13, R.string.hours) { onDuration(it * 60 + durationMin % 60) }
                    Text(":", Modifier.padding(bottom = 30.dp), style = Digits, fontSize = 44.sp, color = Muted)
                    LabeledWheel(durationMin % 60, 60, R.string.minutes) { onDuration(durationMin / 60 * 60 + it) }
                }
            }
            if (wordSet != null && !noWords) {
                Spacer(Modifier.height(14.dp))
                Text(
                    stringResource(R.string.active_set, wordSet),
                    color = Muted,
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            if (noWords) {
                Spacer(Modifier.height(16.dp))
                GlassCard(Modifier.widthIn(max = 420.dp)) {
                    Text(stringResource(R.string.set_empty_warning), color = Moon)
                }
            }
            if (noVoice) {
                Spacer(Modifier.height(16.dp))
                GlassCard(Modifier.widthIn(max = 420.dp)) {
                    Text(stringResource(R.string.no_voice), color = Moon)
                    if (onlineVoices) Hint(stringResource(R.string.online_voice_in_settings))
                    TextButton(onInstallVoice, Modifier.align(Alignment.End)) { Text(stringResource(R.string.install_voice)) }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
        SleepButton(
            enabled = durationMin > 0 && !noWords,
            onClick = onStart,
            modifier = Modifier.padding(horizontal = 24.dp).padding(top = 8.dp, bottom = 28.dp).widthIn(max = 420.dp),
        )
    }
}

@Composable
private fun ToolbarIcon(icon: ImageVector, label: Int, onClick: () -> Unit) =
    IconButton(onClick) { Icon(icon, stringResource(label), tint = MaterialTheme.colorScheme.onBackground) }

@Composable
private fun LabeledWheel(value: Int, count: Int, label: Int, onChange: (Int) -> Unit) =
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        WheelPicker(value, count, stringResource(label), onChange)
        Spacer(Modifier.height(8.dp))
        Text(stringResource(label), color = Muted, style = MaterialTheme.typography.labelLarge)
    }

@Composable
fun GlowingMoon(size: Int = 84) = Icon(
    painterResource(R.drawable.ic_moon),
    contentDescription = null,
    tint = Moon,
    modifier = Modifier
        .drawBehind {
            drawCircle(
                Brush.radialGradient(listOf(Moon.copy(alpha = 0.22f), Color.Transparent), radius = this.size.width),
                radius = this.size.width,
            )
        }
        .size(size.dp),
)

@Composable
private fun SleepButton(enabled: Boolean, onClick: () -> Unit, modifier: Modifier) = Box(
    modifier
        .fillMaxWidth()
        .height(76.dp)
        .alpha(if (enabled) 1f else 0.4f)
        .clip(CircleShape)
        .background(Brush.horizontalGradient(listOf(Lavender, Periwinkle)))
        .clickable(enabled, role = Role.Button, onClick = onClick),
    contentAlignment = Alignment.Center,
) {
    Text(
        stringResource(R.string.fall_asleep),
        color = MaterialTheme.colorScheme.onPrimary,
        fontFamily = Rounded,
        fontWeight = FontWeight.Bold,
        fontSize = 30.sp,
    )
}
