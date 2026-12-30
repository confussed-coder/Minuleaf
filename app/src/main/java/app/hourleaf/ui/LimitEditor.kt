// SPDX-License-Identifier: GPL-3.0-only
package app.hourleaf.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import app.hourleaf.R
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.key.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.hourleaf.InstalledApp
import app.hourleaf.core.Kind
import app.hourleaf.core.Rule
import kotlin.math.*

@Composable
internal fun LimitEditor(
    rule: Rule, apps: List<InstalledApp>, editing: Boolean, back: () -> Unit,
    change: (Int) -> Unit, save: () -> Unit, remove: () -> Unit,
    hourlyChanged: (Boolean) -> Unit, dailyChanged: (Int?) -> Unit
) {
    val minutes = rule.minutes
    val daily = rule.dailyMinutes
    var rememberedDay by rememberSaveable(rule.id) { mutableIntStateOf(daily ?: 60) }
    val valid = rule.hourlyEnabled || daily != null
    Page(stringResource(if (editing) R.string.old_edit else R.string.old_daily_limits), back, footer = {
        Primary(stringResource(R.string.old_save), enabled = valid, onClick = save)
        if (editing) Plain(stringResource(R.string.old_remove), Brick, remove)
    }) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            TargetIcon(rule, apps, 52.dp, large = true)
            Headline(rule.label, 24.sp, align = TextAlign.Start)
        }
        if (rule.kind == Kind.SHORTS) {
            Gap(6.dp)
            Copy(stringResource(R.string.old_shorts_only), size = 15.sp)
        }
        Gap(12.dp)
        PeriodSwitch(R.string.old_limit, R.string.old_hourly_reset, rule.hourlyEnabled, hourlyChanged)
        if (rule.hourlyEnabled) {
            Row(
                Modifier.widthIn(max = if (daily == null) 392.dp else 328.dp).fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                StepButton(-1, R.string.old_less, minutes > 1) { change((minutes - 1).coerceAtLeast(1)) }
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    MinuteDial(minutes, change)
                }
                StepButton(1, R.string.old_more, minutes < 60) { change((minutes + 1).coerceAtMost(60)) }
            }
            Copy(stringResource(R.string.old_range), size = 15.sp)
        }
        Gap(12.dp)
        PeriodSwitch(R.string.old_daily, R.string.old_daily_reset, daily != null) { enabled ->
            if (daily != null) rememberedDay = daily
            dailyChanged(if (enabled) rememberedDay else null)
        }
        if (daily != null) {
            Gap(10.dp)
            DailyPicker(daily) { value ->
                rememberedDay = value
                dailyChanged(value)
            }
            Gap(6.dp)
            Copy(stringResource(R.string.old_daily_range), size = 15.sp)
        }
        if (!valid) {
            Gap(14.dp)
            Copy(stringResource(R.string.old_pick_one), color = Brick)
        }
    }
}

@Composable
private fun PeriodSwitch(title: Int, note: Int, enabled: Boolean, change: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(if (enabled) Mint else CardSurface, Round)
            .toggleable(value = enabled, role = Role.Switch, onValueChange = change)
            .padding(horizontal = 14.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Column(Modifier.weight(1f)) {
            Copy(stringResource(title), color = Ink, size = 18.sp, weight = FontWeight.Bold, align = TextAlign.Start)
            Copy(stringResource(note), size = 14.sp, align = TextAlign.Start)
        }
        Switch(
            checked = enabled, onCheckedChange = null,
            colors = SwitchDefaults.colors(checkedThumbColor = OnPine, checkedTrackColor = Pine)
        )
    }
}

@Composable
private fun StepButton(step: Int, description: Int, enabled: Boolean, change: () -> Unit) {
    val color = Ink.copy(alpha = if (enabled) 1f else .35f)
    IconButton(
        onClick = change, enabled = enabled,
        modifier = Modifier.size(48.dp).border(2.dp, color, CircleShape)
    ) {
        Icon(if (step < 0) Icons.Rounded.Remove else Icons.Rounded.Add,
            stringResource(description), Modifier.size(28.dp), tint = color)
    }
}

@Composable
private fun DailyPicker(total: Int, change: (Int) -> Unit) {
    @Composable fun Field(hours: Boolean, modifier: Modifier) {
        val step = if (hours) 60 else 1
        val amount = if (hours) total / 60 else total % 60
        Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
            Copy(stringResource(if (hours) R.string.old_hours else R.string.old_minutes),
                color = Ink, weight = FontWeight.SemiBold)
            Gap(4.dp)
            Row(verticalAlignment = Alignment.CenterVertically) {
                StepButton(-1, if (hours) R.string.old_daily_less_hour else R.string.old_daily_less_min,
                    if (hours) total >= 60 else total > 1) { change((total - step).coerceAtLeast(1)) }
                Copy(two(amount), Modifier.weight(1f), color = Ink, size = 25.sp, weight = FontWeight.Bold)
                StepButton(1, if (hours) R.string.old_daily_more_hour else R.string.old_daily_more_min,
                    total < 1440) { change((total + step).coerceAtMost(1440)) }
            }
        }
    }
    BoxWithConstraints(Modifier.widthIn(max = 390.dp).fillMaxWidth()) {
        if (maxWidth.value < 210f + 72f * LocalDensity.current.fontScale) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Field(true, Modifier.fillMaxWidth())
                Field(false, Modifier.fillMaxWidth())
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Field(true, Modifier.weight(1f))
                Field(false, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun MinuteDial(minutes: Int, change: (Int) -> Unit) {
    val limitLabel = stringResource(R.string.old_limit)
    val selectedLabel = pluralStringResource(R.plurals.old_minutes_value, minutes, minutes)
    val latest by rememberUpdatedState(change)
    val current by rememberUpdatedState(minutes)
    BoxWithConstraints(
        Modifier.widthIn(max = 320.dp).fillMaxWidth(.90f).aspectRatio(1f)
            .clearAndSetSemantics {
                contentDescription = limitLabel
                stateDescription = selectedLabel
                progressBarRangeInfo = ProgressBarRangeInfo(minutes.toFloat(), 1f..60f, steps = 58)
                setProgress { requested ->
                    val next = requested.roundToInt().coerceIn(1, 60)
                    if (next != minutes) change(next)
                    next != minutes
                }
            }
            .onKeyEvent {
                val step = when (it.key) {
                    Key.DirectionRight, Key.DirectionUp -> 1
                    Key.DirectionLeft, Key.DirectionDown -> -1
                    else -> 0
                }
                if (step != 0 && it.type == KeyEventType.KeyDown) {
                    change((minutes + step).coerceIn(1, 60))
                    true
                } else false
            }
            .focusable()
            .pointerInput(Unit) {
                awaitEachGesture {
                    val first = awaitFirstDown(requireUnconsumed = true)
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val radius = minOf(size.width, size.height) * .42f
                    val distance = (first.position - center).getDistance()
                    if (abs(distance - radius) > max(26.dp.toPx(), radius * .26f)) {
                        return@awaitEachGesture // The middle remains available to scroll the page.
                    }
                    fun asMinute(point: Offset): Int {
                        val v = point - center
                        val turns = atan2(v.x, -v.y) / (2 * PI)
                        return (((turns + 1) % 1) * 60).roundToInt().let { if (it == 0) 60 else it }
                    }
                    first.consume()
                    var value = asMinute(first.position)
                    if (value != current) latest(value)
                    while (true) {
                        val changeEvent = awaitPointerEvent().changes.firstOrNull { it.id == first.id } ?: break
                        if (!changeEvent.pressed || changeEvent.isConsumed) break
                        changeEvent.consume()
                        if ((changeEvent.position - center).getDistance() < radius * .45f) continue
                        val requested = asMinute(changeEvent.position)
                        // Clamp drags at the seam. A new tap can still select any minute directly.
                        val next = when {
                            value > 50 && requested < 10 -> 60
                            value < 10 && requested > 50 -> 1
                            else -> requested
                        }
                        if (value != next) {
                            value = next
                            latest(next)
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        val dark = LocalDark.current
        val track = if (dark) listOf(Foam, Mint) else listOf(Color(0xFFA8F1C7), Color(0xFFC9F7DE))
        val active = if (dark) listOf(Lime, Color(0xFFD2FD93)) else listOf(Pine, Color(0xFF007242))
        val thumb = Lime
        Canvas(Modifier.fillMaxSize()) {
            val side = size.minDimension
            val r = side * .42f
            val stroke = Stroke(width = side * .079f, cap = StrokeCap.Round)
            drawCircle(
                Brush.verticalGradient(track),
                radius = r, style = stroke
            )
            drawArc(
                brush = Brush.linearGradient(active),
                startAngle = -90f, sweepAngle = minutes * 6f, useCenter = false,
                topLeft = center - Offset(r, r), size = Size(2 * r, 2 * r), style = stroke
            )
            val angle = minutes * PI / 30
            val point = center + Offset(r * sin(angle).toFloat(), -r * cos(angle).toFloat())
            drawCircle(Color.Black.copy(alpha = .15f), side * .073f, point + Offset(0f, 3.dp.toPx()))
            if (dark) drawCircle(OnLime, side * .076f, point)
            drawCircle(thumb, side * .068f, point)
        }
        val scale = LocalDensity.current.fontScale
        val numberSize = (maxWidth.value * .305f).coerceAtMost(maxWidth.value * .40f / scale)
        val labelSize = (maxWidth.value * .107f).coerceAtMost(maxWidth.value * .14f / scale)
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(stringResource(R.string.old_number, minutes), color = Ink, fontSize = numberSize.sp, lineHeight = numberSize.sp,
                fontWeight = FontWeight.Black, letterSpacing = (-2).sp)
            Text(minutesLabel(minutes), color = Ink, fontSize = labelSize.sp, lineHeight = labelSize.sp,
                fontWeight = FontWeight.ExtraBold)
        }
    }
}
