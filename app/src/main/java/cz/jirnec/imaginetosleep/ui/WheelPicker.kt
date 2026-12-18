package cz.jirnec.imaginetosleep.ui

import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

private const val LOOPS = 1000

/** A number wheel that scrolls endlessly up and down. */
@Composable
fun WheelPicker(
    value: Int,
    count: Int,
    label: String,
    onChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    rowHeight: Dp = 64.dp,
) {
    // The first visible row is one above the selected one.
    val state = rememberLazyListState(count * (LOOPS / 2) + value - 1)
    val selected by remember(count) {
        derivedStateOf {
            val info = state.layoutInfo
            val center = (info.viewportStartOffset + info.viewportEndOffset) / 2
            val item = info.visibleItemsInfo.minByOrNull { abs(it.offset + it.size / 2 - center) }
            (item?.index ?: (state.firstVisibleItemIndex + 1)) % count
        }
    }
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val currentOnChange by rememberUpdatedState(onChange)
    LaunchedEffect(state) {
        snapshotFlow { selected }.distinctUntilChanged().drop(1).collect {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            currentOnChange(it)
        }
    }
    LazyColumn(
        state = state,
        flingBehavior = rememberSnapFlingBehavior(state),
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .width(112.dp)
            .height(rowHeight * 3)
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                drawRect(
                    Brush.verticalGradient(0f to Color.Transparent, 0.35f to Color.Black, 0.65f to Color.Black, 1f to Color.Transparent),
                    blendMode = BlendMode.DstIn,
                )
            }
            .clearAndSetSemantics {
                contentDescription = label
                stateDescription = "$selected"
                progressBarRangeInfo = ProgressBarRangeInfo(selected.toFloat(), 0f..(count - 1f), count - 2)
                setProgress { target ->
                    val delta = target.roundToInt().coerceIn(0, count - 1) - selected
                    scope.launch { state.scrollToItem(state.firstVisibleItemIndex + delta) }
                    true
                }
            },
    ) {
        items(count * LOOPS) { index ->
            Box(Modifier.height(rowHeight), contentAlignment = Alignment.Center) {
                val active = index % count == selected
                Text(
                    "%02d".format(index % count),
                    style = Digits,
                    fontSize = if (active) 56.sp else 38.sp,
                    color = if (active) Color.White else Muted,
                    maxLines = 1,
                )
            }
        }
    }
}
