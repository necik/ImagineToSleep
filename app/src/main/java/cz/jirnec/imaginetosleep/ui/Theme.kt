package cz.jirnec.imaginetosleep.ui

import android.content.res.Resources
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cz.jirnec.imaginetosleep.R
import kotlin.random.Random

val Moon = Color(0xFFFFE3B0)
val Lavender = Color(0xFFB9B4FF)
val Periwinkle = Color(0xFF8C93F0)
val Muted = Color(0xFFA9ABCB)
private val Night = Color(0xFF0B0D1F)

private val colors = darkColorScheme(
    primary = Lavender,
    onPrimary = Color(0xFF17163A),
    primaryContainer = Color(0xFF3A3775),
    onPrimaryContainer = Color(0xFFE6E3FF),
    secondary = Moon,
    onSecondary = Color(0xFF3A2A08),
    secondaryContainer = Color(0xFF37386A),
    onSecondaryContainer = Color(0xFFE9E8FF),
    background = Night,
    onBackground = Color(0xFFECECFA),
    surface = Night,
    onSurface = Color(0xFFECECFA),
    surfaceVariant = Color(0xFF2A2C50),
    onSurfaceVariant = Muted,
    surfaceContainerHigh = Color(0xFF1D1F40),
    surfaceContainerHighest = Color(0xFF2A2C50),
    outline = Color(0xFF5C5F8A),
    outlineVariant = Color(0xFF2E3058),
)

/** The rounded Quicksand font (SIL OFL) for headings and the main button. */
@OptIn(ExperimentalTextApi::class)
private val Quicksand = FontFamily(
    listOf(FontWeight.Medium, FontWeight.Bold).map {
        Font(R.font.quicksand, it, variationSettings = FontVariation.Settings(FontVariation.weight(it.weight)))
    }
)

/** Quicksand has no Cyrillic, so Ukrainian uses the system font. */
private fun hasQuicksand(language: String) = language != "uk"

/** Font for headings and the main button in the current app language. */
val Rounded: FontFamily
    @Composable get() =
        if (hasQuicksand(LocalConfiguration.current.locales[0].language)) Quicksand else FontFamily.Default

private fun typography(font: FontFamily) = Typography().run {
    copy(
        headlineMedium = headlineMedium.copy(fontFamily = font, fontWeight = FontWeight.Medium),
        titleLarge = titleLarge.copy(fontFamily = font, fontWeight = FontWeight.Medium),
    )
}

/** Large tabular digits so the countdown does not jump around. */
val Digits = TextStyle(fontWeight = FontWeight.ExtraLight, fontFeatureSettings = "tnum")

@Composable
fun SleepTheme(content: @Composable () -> Unit) {
    val font = Rounded
    MaterialTheme(colorScheme = colors, typography = remember(font) { typography(font) }) {
        CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onBackground, content = content)
    }
}

/** Night sky. While reading it is dimmed almost to black. */
@Composable
fun NightSky(dim: Boolean = false, stars: Boolean = true, content: @Composable BoxScope.() -> Unit) {
    val sky = if (dim) listOf(Color(0xFF0D0E22), Color(0xFF070814), Color(0xFF030309))
    else listOf(Color(0xFF2A2858), Color(0xFF14163A), Color(0xFF0A0B1C))
    val points = remember {
        val r = Random(7)
        List(45) { Triple(Offset(r.nextFloat(), r.nextFloat() * 0.32f), 0.5f + r.nextFloat(), r.nextFloat()) }
    }
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(sky))) {
        // Only in the upper part of the sky, so the stars do not disturb the text.
        if (stars) Canvas(Modifier.fillMaxSize()) {
            points.forEach { (pos, radius, light) ->
                drawCircle(
                    Color.White.copy(alpha = (0.12f + light * 0.5f) * if (dim) 0.35f else 1f),
                    radius * 1.1.dp.toPx(),
                    Offset(pos.x * size.width, pos.y * size.height),
                )
            }
        }
        content()
    }
}

@Composable
fun GlassCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(28.dp)
    Column(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Color.White.copy(alpha = 0.06f))
            .border(1.dp, Color.White.copy(alpha = 0.08f), shape)
            .padding(20.dp),
        content = content,
    )
}

@Composable
fun SectionTitle(text: String) = Text(
    text,
    Modifier.padding(start = 8.dp, top = 12.dp),
    color = Moon,
    style = MaterialTheme.typography.titleSmall,
)

fun formatClock(ms: Long): String {
    val s = (ms + 999) / 1000
    return if (s >= 3600) "%d:%02d:%02d".format(s / 3600, s / 60 % 60, s % 60) else "%d:%02d".format(s / 60, s % 60)
}

fun formatDuration(res: Resources, ms: Long): String {
    val min = (ms / 60_000).toInt()
    return when {
        min >= 60 && min % 60 > 0 -> res.getString(R.string.duration_h_min, min / 60, min % 60)
        min >= 60 -> "${min / 60} h"
        min > 0 -> res.getString(R.string.duration_min, min)
        else -> res.getString(R.string.duration_s, (ms / 1000).toInt())
    }
}
