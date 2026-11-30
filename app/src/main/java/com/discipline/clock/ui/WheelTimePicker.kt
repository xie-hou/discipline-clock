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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.rememberScrollState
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ScheduleTimeSheet(schedule: AutoUnlockSchedule, now: LocalTime, sound: Boolean, onDismiss: () -> Unit, onSave: (Int, Int) -> Unit) {
    val hours = rememberLazyListState(schedule.hour)
    val minutes = rememberLazyListState(schedule.minute)
    val scope = rememberCoroutineScope()
    var hour by remember { mutableIntStateOf(schedule.hour) }
    var minute by remember { mutableIntStateOf(schedule.minute) }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = .94f),
        scrimColor = Color(0x4B252B25)
    ) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
            .padding(start = 19.dp, end = 19.dp, bottom = 22.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("定时自动全解锁", Modifier.weight(1f), fontSize = 20.sp, fontWeight = FontWeight.Bold)
                TextButton(onClick = onDismiss) { Text("关闭", fontSize = 11.sp) }
            }
            Text("到点解除全部应用锁定；选在当前时间之前，则安排到明天。",
                fontSize = 10.sp, color = Color(0xFF62695E))
            Column(Modifier.fillMaxWidth().padding(horizontal = 13.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { Text("小时", fontSize = 11.sp) }
                    Spacer(Modifier.width(18.dp))
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { Text("分钟", fontSize = 11.sp) }
                }
                Box(Modifier.fillMaxWidth().height(160.dp), contentAlignment = Alignment.Center) {
                    Box(Modifier.fillMaxWidth().height(32.dp).background(Color(0x2266785E), RoundedCornerShape(10.dp)))
                    Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                        TimeWheel(24, hours, "小时", sound, Modifier.weight(1f)) { hour = it }
                        Box(Modifier.width(18.dp), contentAlignment = Alignment.Center) {
                            Text(":", color = Color(0xFF354534), fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        }
                        TimeWheel(60, minutes, "分钟", sound, Modifier.weight(1f)) { minute = it }
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)) {
                listOf(22, 23, 8).forEach { preset ->
                    FilterChip(selected = hour == preset && minute == 0, onClick = {
                        scope.launch { hours.animateScrollToItem(preset) }
                        scope.launch { minutes.animateScrollToItem(0) }
                    }, label = { Text("${preset.toString().padStart(2, '0')}:00") })
                }
            }
            Text("将在${if (LocalTime.of(hour, minute) > now) "今天" else "次日"} ${hour.toString().padStart(2, '0')}:${minute.toString().padStart(2, '0')} 自动全解锁",
                fontSize = 11.sp, color = Color(0xFF62695E))
            Button(onClick = { onSave(hour, minute) }, enabled = !hours.isScrollInProgress && !minutes.isScrollInProgress,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF272E27))) { Text("开始等待") }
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
                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                if (currentSound) audio?.playSoundEffect(android.media.AudioManager.FX_KEY_CLICK, .12f)
                previous = index
            }
        }
    }
    LazyColumn(modifier.semantics { contentDescription = label }, state = state,
        contentPadding = PaddingValues(vertical = 64.dp), flingBehavior = rememberSnapFlingBehavior(lazyListState = state), horizontalAlignment = Alignment.CenterHorizontally) {
        items(count, key = { it }) { value ->
            val layout = state.layoutInfo
            val item = layout.visibleItemsInfo.firstOrNull { it.index == value }
            val distance = if (item == null) 2f else abs(item.offset + item.size / 2f - (layout.viewportStartOffset + layout.viewportEndOffset) / 2f) / item.size.coerceAtLeast(1)
            Box(Modifier.fillMaxWidth().height(32.dp).graphicsLayer {
                alpha = (1f - distance * .27f).coerceIn(.12f, 1f)
                scaleX = (1f - distance * .09f).coerceAtLeast(.72f); scaleY = scaleX
                rotationX = (distance * 8f).coerceAtMost(18f)
            }, contentAlignment = Alignment.Center) {
                Text(value.toString().padStart(2, '0'), fontSize = 21.sp, color = MaterialTheme.colorScheme.onSurface, fontFamily = FontFamily.Monospace)
            }
        }
    }
}

@Composable
internal fun InlineUnlockWheel(schedule: AutoUnlockSchedule, sound: Boolean, onSave: (Int, Int) -> Unit) {
    val hours = rememberLazyListState(schedule.hour)
    val minutes = rememberLazyListState(schedule.minute)
    var hour by remember(schedule.hour) { mutableIntStateOf(schedule.hour) }
    var minute by remember(schedule.minute) { mutableIntStateOf(schedule.minute) }
    Column(Modifier.fillMaxWidth().liquidGlass().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("定时全解锁", style = MaterialTheme.typography.titleLarge)
        Text("上下拨动表冠 · 吸附到整分后确认", style = MaterialTheme.typography.bodySmall)
        Box(Modifier.fillMaxWidth().height(200.dp), contentAlignment = Alignment.Center) {
            Box(Modifier.fillMaxWidth().height(40.dp).liquidGlass(12.dp))
            Row(Modifier.fillMaxWidth().height(160.dp), verticalAlignment = Alignment.CenterVertically) {
                TimeWheel(24, hours, "时间", sound, Modifier.weight(1f)) { hour = it }
                Text(":", fontSize = 24.sp)
                TimeWheel(60, minutes, "时间", sound, Modifier.weight(1f)) { minute = it }
            }
        }
        Text("${hour.toString().padStart(2, '0')}:${minute.toString().padStart(2, '0')} · 到点解除全部限制", style = MaterialTheme.typography.bodySmall)
        Button(onClick = { onSave(hour, minute) }, enabled = !hours.isScrollInProgress && !minutes.isScrollInProgress, modifier = Modifier.fillMaxWidth()) { Text("确认自动全解锁时间") }
    }
}
