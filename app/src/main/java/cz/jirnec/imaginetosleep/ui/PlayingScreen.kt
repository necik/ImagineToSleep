package cz.jirnec.imaginetosleep.ui

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cz.jirnec.imaginetosleep.R
import cz.jirnec.imaginetosleep.data.MAX_INTERVAL
import cz.jirnec.imaginetosleep.data.MIN_INTERVAL
import cz.jirnec.imaginetosleep.sleep.SessionState
import kotlin.math.roundToInt

/** Deliberately dim and without the spoken word, so there is no reason to look at the screen. */
@Composable
fun PlayingScreen(
    state: SessionState,
    snackbar: SnackbarHostState,
    onPause: () -> Unit,
    onCancel: () -> Unit,
    onInterval: (Int) -> Unit,
    onNeverAgain: () -> Unit,
) = NightSky(dim = true) {
    Column(
        Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        TimeRing(state)
        Spacer(Modifier.height(40.dp))
        Row(Modifier.widthIn(max = 420.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(
                onCancel,
                Modifier.weight(1f).height(60.dp),
                contentPadding = ButtonDefaults.TextButtonContentPadding,
            ) { IconLabel(Icons.Rounded.Close, R.string.stop) }
            FilledTonalButton(
                onPause,
                Modifier.weight(1f).height(60.dp),
                contentPadding = ButtonDefaults.TextButtonContentPadding,
            ) {
                if (state.paused) IconLabel(Icons.Rounded.PlayArrow, R.string.resume)
                else IconLabel(Icons.Rounded.Pause, R.string.pause)
            }
        }
        Spacer(Modifier.height(28.dp))
        GlassCard(Modifier.widthIn(max = 420.dp)) {
            IntervalSlider(state.intervalSec, onInterval)
            Text(
                stringResource(R.string.only_this_session),
                color = Muted,
                style = MaterialTheme.typography.bodySmall,
            )
        }
        Spacer(Modifier.height(12.dp))
        val hasWord = state.lastWord != null
        TextButton(onNeverAgain, Modifier.alpha(if (hasWord) 1f else 0.4f), enabled = hasWord) {
            Text(stringResource(R.string.never_again))
        }
    }
    SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).safeDrawingPadding())
}

@Composable
private fun IconLabel(icon: ImageVector, label: Int) {
    Icon(icon, null, Modifier.size(22.dp))
    Spacer(Modifier.width(6.dp))
    Text(stringResource(label), fontSize = 15.sp, maxLines = 1)
}

@Composable
private fun TimeRing(state: SessionState) = Box(Modifier.size(280.dp), contentAlignment = Alignment.Center) {
    val fraction = state.remainingMs.toFloat() / state.totalMs
    val ring = Brush.linearGradient(listOf(Lavender, Periwinkle.copy(alpha = 0.7f)))
    Canvas(Modifier.fillMaxSize().alpha(if (state.paused) 0.4f else 0.85f)) {
        val width = 8.dp.toPx()
        val area = Size(size.width - width, size.height - width)
        val origin = Offset(width / 2, width / 2)
        drawArc(Color.White.copy(alpha = 0.07f), 0f, 360f, false, origin, area, style = Stroke(width))
        drawArc(ring, -90f, 360f * fraction, false, origin, area, style = Stroke(width, cap = StrokeCap.Round))
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            formatClock(state.remainingMs),
            style = Digits,
            fontSize = if (state.remainingMs >= 3_600_000) 56.sp else 72.sp,
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = if (state.paused) 0.5f else 0.85f),
        )
        Text(
            stringResource(if (state.paused) R.string.paused else R.string.remaining),
            color = if (state.paused) Moon else Muted,
        )
    }
}

@Composable
fun IntervalSlider(seconds: Int, onChange: (Int) -> Unit) = LabeledSlider(
    label = stringResource(R.string.seconds_per_word),
    value = seconds.toFloat(),
    range = MIN_INTERVAL.toFloat()..MAX_INTERVAL.toFloat(),
    text = stringResource(R.string.seconds_value, seconds),
    onChange = { onChange(it.roundToInt()) },
)

@Composable
fun LabeledSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    text: String,
    onDone: () -> Unit = {},
    onChange: (Float) -> Unit,
) = Column {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Text(text, color = Lavender, style = MaterialTheme.typography.titleMedium)
    }
    Slider(value, onChange, valueRange = range, onValueChangeFinished = onDone)
}
