package com.discipline.clock.ui

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.discipline.clock.data.AutoUnlockSchedule
import java.time.LocalTime
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.cos

private val WheelRowHeight = 38.dp
private val WheelHeight = 240.dp
private const val WheelCycles = 101
private const val HoursPerDay = 24
private const val MinutesPerHour = 60

@Composable
internal fun ScheduleTimeSheet(schedule: AutoUnlockSchedule, now: LocalTime, sound: Boolean, onDismiss: () -> Unit, onSave: (Int, Int) -> Unit) {
    val hours = rememberLazyListState(HoursPerDay * (WheelCycles / 2) + schedule.hour)
    val minutes = rememberLazyListState(MinutesPerHour * (WheelCycles / 2) + schedule.minute)
    val scope = rememberCoroutineScope()
    var hour by remember { mutableIntStateOf(schedule.hour) }
    var minute by remember { mutableIntStateOf(schedule.minute) }
    LiquidGlassBottomSheet(onDismiss) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
            .padding(start = 19.dp, end = 19.dp, bottom = 22.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("定时自动全解锁", Modifier.weight(1f), fontSize = 20.sp, fontWeight = FontWeight.Bold)
                GlassTextButton(onClick = onDismiss) { Text("关闭", fontSize = 11.sp) }
            }
            Text("到点解除全部应用锁定；选在当前时间之前，则安排到明天。",
                fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Column(Modifier.fillMaxWidth().padding(horizontal = 13.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { Text("小时", fontSize = 11.sp) }
                    Spacer(Modifier.width(18.dp))
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { Text("分钟", fontSize = 11.sp) }
                }
                Box(Modifier.fillMaxWidth().height(WheelHeight), contentAlignment = Alignment.Center) {
                    WheelSelectionGlass(Modifier.fillMaxWidth().height(WheelRowHeight))
                    Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                        TimeWheel(HoursPerDay, hours, "小时", sound, Modifier.weight(1f)) { hour = it }
                        Box(Modifier.width(18.dp), contentAlignment = Alignment.Center) {
                            Text(":", color = MaterialTheme.colorScheme.primary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        }
                        TimeWheel(MinutesPerHour, minutes, "分钟", sound, Modifier.weight(1f)) { minute = it }
                    }
                }
            }
            Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)) {
                listOf(22, 23, 8).forEach { preset ->
                    GlassChoice("${preset.toString().padStart(2, '0')}:00", selected = hour == preset && minute == 0) {
                        scope.launch { hours.animateScrollToItem(hours.nearestWheelIndex(preset, HoursPerDay)) }
                        scope.launch { minutes.animateScrollToItem(minutes.nearestWheelIndex(0, MinutesPerHour)) }
                    }
                }
            }
            Text("将在${if (LocalTime.of(hour, minute) > now) "今天" else "次日"} ${hour.toString().padStart(2, '0')}:${minute.toString().padStart(2, '0')} 自动全解锁",
                fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            GlassButton(
                onClick = { onSave(hours.centeredIndex() % HoursPerDay, minutes.centeredIndex() % MinutesPerHour) },
                enabled = !hours.isScrollInProgress && !minutes.isScrollInProgress,
                modifier = Modifier.fillMaxWidth()
            ) { Text("开始等待") }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TimeWheel(count: Int, state: LazyListState, label: String, sound: Boolean, modifier: Modifier, onSelect: (Int) -> Unit) {
    val view = LocalView.current
    val audio = remember(view) { view.context.getSystemService(android.media.AudioManager::class.java) }
    val currentOnSelect by rememberUpdatedState(onSelect)
    val currentSound by rememberUpdatedState(sound)
    LaunchedEffect(state) {
        var previous = state.centeredIndex()
        snapshotFlow { state.centeredIndex() }.distinctUntilChanged().collect { index ->
            currentOnSelect(index % count)
            if (previous != index) {
                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                if (currentSound) audio?.playSoundEffect(android.media.AudioManager.FX_KEY_CLICK, .12f)
                previous = index
            }
        }
    }
    LazyColumn(
        modifier.fillMaxHeight().semantics { contentDescription = label }, state = state,
        contentPadding = PaddingValues(vertical = (WheelHeight - WheelRowHeight) / 2),
        flingBehavior = rememberSnapFlingBehavior(lazyListState = state),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        items(count * WheelCycles, key = { it }) { index ->
            Box(Modifier.fillMaxWidth().height(WheelRowHeight).graphicsLayer {
                val layout = state.layoutInfo
                val item = layout.visibleItemsInfo.firstOrNull { it.index == index }
                val center = (layout.viewportStartOffset + layout.viewportEndOffset) / 2f
                val distance = if (item == null) 3f else (item.offset + item.size / 2f - center) / item.size
                val depth = abs(distance).coerceAtMost(3f)
                val curvature = cos(depth * .38f)
                cameraDistance = 14f * density
                rotationX = -distance.coerceIn(-3f, 3f) * 19f
                translationY = -distance.coerceIn(-3f, 3f) * depth * density * .8f
                alpha = (1f - depth * .23f).coerceAtLeast(.15f)
                scaleX = .79f + .29f * curvature
                scaleY = .58f + .50f * curvature
            }, contentAlignment = Alignment.Center) {
                Text((index % count).toString().padStart(2, '0'), fontSize = 21.sp,
                    color = MaterialTheme.colorScheme.onSurface, fontFamily = FontFamily.Monospace)
            }
        }
    }
}


private fun LazyListState.centeredIndex(): Int {
    val layout = layoutInfo
    val center = (layout.viewportStartOffset + layout.viewportEndOffset) / 2f
    return layout.visibleItemsInfo.minByOrNull { abs(it.offset + it.size / 2f - center) }?.index
        ?: firstVisibleItemIndex
}

private fun LazyListState.nearestWheelIndex(value: Int, count: Int): Int {
    val current = centeredIndex()
    val candidate = current - current % count + value
    return listOf(candidate - count, candidate, candidate + count)
        .filter { it in 0 until count * WheelCycles }.minBy { abs(it - current) }
}

@Composable
private fun WheelSelectionGlass(modifier: Modifier) {
    val fill = LocalLiquidSkin.current.ink.copy(alpha = .09f)
    Canvas(modifier) {
        // Keep the selected digits over the sheet's diffused background.
        drawRoundRect(fill, cornerRadius = CornerRadius(12.dp.toPx()))
        val inset = 8.dp.toPx()
        val stroke = 1.dp.toPx()
        val edge = Brush.horizontalGradient(listOf(Color.Transparent, Color.White.copy(alpha = .94f), Color.Transparent))
        drawLine(edge, Offset(inset, stroke), Offset(size.width - inset, stroke), stroke)
        drawLine(edge, Offset(inset, size.height - stroke), Offset(size.width - inset, size.height - stroke), stroke,
            alpha = .64f)
    }
}
