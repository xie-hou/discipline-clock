package com.discipline.clock.ui

import android.view.HapticFeedbackConstants
import android.view.SoundEffectConstants
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ScheduleTimeSheet(schedule: AutoUnlockSchedule, now: LocalTime, onDismiss: () -> Unit, onSave: (Int, Int) -> Unit) {
    val hours = rememberLazyListState(schedule.hour)
    val minutes = rememberLazyListState(schedule.minute)
    val scope = rememberCoroutineScope()
    var hour by remember { mutableIntStateOf(schedule.hour) }
    var minute by remember { mutableIntStateOf(schedule.minute) }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = MaterialTheme.colorScheme.surface.copy(alpha = .98f)) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("定时全解锁", style = MaterialTheme.typography.headlineSmall)
            Text("滑动选择时间，到点自动关闭全局管控", style = MaterialTheme.typography.bodySmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(22, 23, 8).forEach { preset ->
                    FilterChip(selected = hour == preset && minute == 0, onClick = {
                        scope.launch { hours.animateScrollToItem(preset) }
                        scope.launch { minutes.animateScrollToItem(0) }
                    }, label = { Text("${preset.toString().padStart(2, '0')}:00") })
                }
            }
            Box(Modifier.fillMaxWidth().height(220.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.fillMaxWidth().height(44.dp).background(MaterialTheme.colorScheme.primary.copy(alpha = .09f), RoundedCornerShape(12.dp)))
                Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                    TimeWheel(24, hours, "小时", Modifier.weight(1f)) { hour = it }
                    Text(":", fontSize = 28.sp)
                    TimeWheel(60, minutes, "分钟", Modifier.weight(1f)) { minute = it }
                }
            }
            Text("将在${if (LocalTime.of(hour, minute) > now) "今天" else "次日"} ${hour.toString().padStart(2, '0')}:${minute.toString().padStart(2, '0')} 自动完全解锁", style = MaterialTheme.typography.bodyMedium)
            Button(onClick = { onSave(hour, minute) }, enabled = !hours.isScrollInProgress && !minutes.isScrollInProgress, modifier = Modifier.fillMaxWidth()) { Text("保存并开启") }
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TimeWheel(count: Int, state: LazyListState, label: String, modifier: Modifier, onSelect: (Int) -> Unit) {
    val view = LocalView.current
    val currentOnSelect by rememberUpdatedState(onSelect)
    // Padding places both endpoints exactly at the viewport centre, with no sentinel rows.
    fun nearest(): Int {
        val layout = state.layoutInfo
        val center = (layout.viewportStartOffset + layout.viewportEndOffset) / 2
        return layout.visibleItemsInfo.minByOrNull { abs(it.offset + it.size / 2 - center) }?.index ?: state.firstVisibleItemIndex
    }
    LaunchedEffect(state) {
        var previous = nearest()
        snapshotFlow { nearest() }.distinctUntilChanged().collect { index ->
            currentOnSelect(index)
            if (previous != index) {
                repeat(abs(index - previous)) {
                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    view.playSoundEffect(SoundEffectConstants.CLICK)
                }
                previous = index
            }
        }
    }
    LazyColumn(modifier.semantics { contentDescription = label }, state = state,
        contentPadding = PaddingValues(vertical = 88.dp), flingBehavior = rememberSnapFlingBehavior(lazyListState = state), horizontalAlignment = Alignment.CenterHorizontally) {
        items(count, key = { it }) { value ->
            val layout = state.layoutInfo
            val item = layout.visibleItemsInfo.firstOrNull { it.index == value }
            val distance = if (item == null) 2f else abs(item.offset + item.size / 2f - (layout.viewportStartOffset + layout.viewportEndOffset) / 2f) / item.size.coerceAtLeast(1)
            Box(Modifier.fillMaxWidth().height(44.dp).graphicsLayer {
                alpha = (1f - distance * .32f).coerceIn(.18f, 1f)
                scaleX = (1f - distance * .08f).coerceAtLeast(.8f); scaleY = scaleX
                rotationX = (distance * 8f).coerceAtMost(18f)
            }, contentAlignment = Alignment.Center) {
                Text(value.toString().padStart(2, '0'), fontSize = 30.sp, fontFamily = FontFamily.Monospace)
            }
        }
    }
}
