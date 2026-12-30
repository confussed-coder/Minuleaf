// SPDX-License-Identifier: GPL-3.0-only
package app.hourleaf.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import app.hourleaf.R
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.*
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PauseSheet(dismiss: () -> Unit, start: (Long) -> Unit, custom: () -> Unit) {
    var selected by rememberSaveable { mutableIntStateOf(15) }
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    // A Material dialog owns a new Android view with the device's locale.
    // Read all strings in the parent composition with the app's override.
    val brand = stringResource(R.string.app_name)
    val heading = stringResource(R.string.old_all_paused)
    val scope = stringResource(R.string.old_scope)
    val customTitle = stringResource(R.string.old_custom)
    val begin = stringResource(R.string.old_begin)
    val labels = listOf(5, 15, 30, 60).associateWith {
        pluralStringResource(R.plurals.old_minutes_value, it, it)
    }
    ModalBottomSheet(onDismissRequest = dismiss, sheetState = state, containerColor = Paper) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding()
                .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Copy(brand, color = Pine, size = 16.sp, weight = FontWeight.Bold)
            Gap(6.dp)
            Headline(heading, 29.sp, modifier = Modifier.widthIn(max = 300.dp))
            Gap(10.dp)
            Copy(scope, size = 16.sp)
            Gap(20.dp)
            Column(Modifier.fillMaxWidth().selectableGroup(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf(listOf(5, 15), listOf(30, 60)).forEach { pair ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        pair.forEach { minutes ->
                            val on = selected == minutes
                            Box(
                                Modifier.weight(1f).heightIn(min = 64.dp).clip(Round)
                                    .background(if (on) Pine else Mint)
                                    .selectable(on, role = Role.RadioButton) { selected = minutes }
                                    .padding(horizontal = 8.dp, vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Copy(labels.getValue(minutes),
                                    color = if (on) OnPine else Ink,
                                    size = 20.sp, weight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
            Gap(14.dp)
            OutlinedButton(
                onClick = custom, shape = Round, modifier = Modifier.fillMaxWidth().heightIn(min = 57.dp),
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp)
            ) {
                Icon(Icons.Rounded.AccessTime, null, Modifier.size(27.dp), tint = Ink)
                Spacer(Modifier.width(14.dp))
                Copy(customTitle, Modifier.weight(1f), Ink, 19.sp, TextAlign.Start, FontWeight.Bold)
                Chevron()
            }
            Gap(14.dp)
            Primary(begin) { start(selected * 60_000L) }
        }
    }
}

private fun LazyListState.centerIndex(rowPixels: Int): Int =
    firstVisibleItemIndex + 2 + if (firstVisibleItemScrollOffset * 2 > rowPixels) 1 else 0

@Composable
internal fun CustomPause(now: Long, back: () -> Unit, start: (Long) -> Unit) {
    val hourState = rememberLazyListState(initialFirstVisibleItemIndex = 24 * 1000 - 2)
    val minuteState = rememberLazyListState(initialFirstVisibleItemIndex = 60 * 1000 + 20 - 2)
    val rowHeight = (62f * LocalDensity.current.fontScale.coerceIn(1f, 1.35f)).dp
    val px = with(LocalDensity.current) { rowHeight.roundToPx() }
    val hour by remember(px) { derivedStateOf { hourState.centerIndex(px) } }
    val minute by remember(px) { derivedStateOf { minuteState.centerIndex(px) } }
    val duration = (hour % 24 * 60 + minute % 60) * 60_000L
    val end = now + duration
    val zone = ZoneId.systemDefault()
    val tomorrow = Instant.ofEpochMilli(now).atZone(zone).toLocalDate() !=
        Instant.ofEpochMilli(end).atZone(zone).toLocalDate()
    val ready = duration > 0 && !hourState.isScrollInProgress && !minuteState.isScrollInProgress
    Page(stringResource(R.string.old_custom_pause), back, footer = {
        Primary(stringResource(R.string.old_begin), enabled = ready) { start(duration) }
    }) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Wheel(stringResource(R.string.old_hours), hourState, hour, 24, rowHeight, Modifier.weight(1f))
            Text(stringResource(R.string.old_separator), Modifier.padding(start = 6.dp, end = 6.dp, top = 36.dp), color = Ink,
                fontSize = 42.sp, fontWeight = FontWeight.Black)
            Wheel(stringResource(R.string.old_minutes), minuteState, minute, 60, rowHeight, Modifier.weight(1f))
        }
        Gap(23.dp)
        Icon(Icons.Rounded.AccessTime, null, Modifier.size(49.dp), tint = Pine)
        Gap(7.dp)
        if (duration == 0L) {
            Copy(stringResource(R.string.old_minimum), color = Brick)
        } else {
            val endLabel = if (tomorrow) R.string.old_pause_tomorrow else R.string.old_pause_end
            Copy(stringResource(endLabel, localTime(end)), color = Ink, size = 19.sp, weight = FontWeight.SemiBold)
        }
        Gap(12.dp)
        Copy(stringResource(R.string.old_scope), size = 15.sp)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Wheel(
    label: String, state: LazyListState, selected: Int, modulus: Int, rowHeight: Dp, modifier: Modifier
) {
    val scope = rememberCoroutineScope()
    fun moveTo(index: Int) {
        scope.launch { state.animateScrollToItem((index - 2).coerceIn(0, modulus * 2000 - 5)) }
    }
    val value = selected % modulus
    val currentLabel = two(value)
    val increase = stringResource(R.string.old_increase)
    val decrease = stringResource(R.string.old_decrease)
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Copy(label, color = Ink, size = 19.sp, weight = FontWeight.Bold)
        Gap(14.dp)
        Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp), color = CardSurface,
            shadowElevation = 3.dp) {
            BoxWithConstraints(
                Modifier.fillMaxWidth().height(rowHeight * 5).clearAndSetSemantics {
                    contentDescription = label
                    stateDescription = currentLabel
                    progressBarRangeInfo = ProgressBarRangeInfo(value.toFloat(), 0f..(modulus - 1f), modulus - 2)
                    setProgress { requested ->
                        val next = requested.roundToInt().coerceIn(0, modulus - 1)
                        if (next != value) moveTo(selected - value + next)
                        next != value
                    }
                    customActions = listOf(
                        CustomAccessibilityAction(increase) { moveTo(selected + 1); true },
                        CustomAccessibilityAction(decrease) { moveTo(selected - 1); true }
                    )
                }.onKeyEvent {
                    if (it.type != KeyEventType.KeyDown) false
                    else when (it.key) {
                        Key.DirectionUp -> { moveTo(selected - 1); true }
                        Key.DirectionDown -> { moveTo(selected + 1); true }
                        else -> false
                    }
                }.focusable(), contentAlignment = Alignment.Center
            ) {
                val typeSize = minOf(
                    46f, minOf(maxWidth.value * .63f, rowHeight.value * .8f) / LocalDensity.current.fontScale
                )
                Box(Modifier.fillMaxWidth().padding(horizontal = 4.dp)
                    .height(rowHeight * 1.03f).background(if (LocalDark.current) Lime else Color(0xFFD8FABF), Round))
                LazyColumn(
                    Modifier.fillMaxSize(), state = state, flingBehavior = rememberSnapFlingBehavior(state)
                ) {
                    items(modulus * 2000) { index ->
                        val on = index == selected
                        Box(Modifier.fillMaxWidth().height(rowHeight).clickable { moveTo(index) },
                            contentAlignment = Alignment.Center) {
                            Copy(two(index % modulus), color = if (on) OnLime else Muted,
                                size = (if (on) typeSize else typeSize * .65f).sp, weight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
