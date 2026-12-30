// SPDX-License-Identifier: GPL-3.0-only
package app.hourleaf.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import app.hourleaf.R
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.hourleaf.AppModel
import app.hourleaf.core.Kind
import app.hourleaf.core.Rule

@Composable
internal fun Home(
    model: AppModel, add: () -> Unit, edit: (Rule) -> Unit, pause: () -> Unit, status: () -> Unit
) {
    val ledger = model.ledger
    val paused = ledger.pauseUntil > model.now
    Column(Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    val width = maxWidth.value / LocalDensity.current.fontScale
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        if (width > 220) {
                            Logo(Modifier.size(if (width > 312) 58.dp else 44.dp))
                            Spacer(Modifier.width(10.dp))
                        }
                        Headline(stringResource(R.string.app_name), if (width > 245) 30.sp else 23.sp,
                            modifier = Modifier.weight(1f), align = TextAlign.Start)
                        if (!paused) {
                            val label = width >= 294
                            Row(
                                Modifier.heightIn(min = 48.dp).clip(CircleShape).background(if (LocalDark.current) Mint else Foam)
                                    .clickable(role = Role.Button, onClick = pause)
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.Pause, if (label) null else stringResource(R.string.old_pause), Modifier.size(24.dp), tint = Ink)
                                if (label) Copy(stringResource(R.string.old_pause), color = Ink, size = 16.sp, weight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
            item {
                Gap(6.dp)
                SummaryCard(model, paused, status)
                if (paused) {
                    Gap(12.dp)
                    Primary(stringResource(R.string.old_resume)) { model.pause(0L) }
                }
                if (!model.connected) {
                    Gap(12.dp)
                    WhiteCard(onClick = status) {
                        Row(Modifier.fillMaxWidth().padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Info, null, tint = Brick)
                            Copy(stringResource(R.string.old_check_access), Modifier.weight(1f).padding(horizontal = 10.dp),
                                Ink, 16.sp, TextAlign.Start, FontWeight.Bold)
                            Chevron()
                        }
                    }
                }
            }
            item {
                Gap(3.dp)
                Headline(stringResource(R.string.old_limits), size = 28.sp, modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
                    align = TextAlign.Start)
            }
            if (ledger.rules.isEmpty()) {
                item {
                    Column(
                        Modifier.fillMaxWidth().background(Mint, Round).padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(Icons.Rounded.AccessTime, null, Modifier.size(42.dp), tint = Pine)
                        Gap(10.dp)
                        Copy(stringResource(R.string.old_empty),
                            color = Ink)
                    }
                }
            }
            items(ledger.rules, key = { it.id }) { rule ->
                RuleCard(model, rule, ledger.used[rule.id] ?: 0L) { edit(rule) }
            }
        }
        Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp)) {
            Primary(stringResource(R.string.old_add), icon = Icons.Rounded.Add, onClick = add)
        }
    }
}

@Composable
private fun SummaryCard(model: AppModel, paused: Boolean, status: () -> Unit) {
    val ledger = model.ledger
    val primary = if (paused) OnLime else Color(0xFFFFFDF7)
    val gradient = when {
        paused -> listOf(Lime, Color(0xFFCEFC89))
        LocalDark.current -> listOf(Deep, Color(0xFF003D2D))
        else -> listOf(Pine, Deep)
    }
    val hourly = ledger.rules.any { it.kind != Kind.SHORTS_BAN && it.hourlyEnabled }
    val daily = ledger.rules.any { it.kind != Kind.SHORTS_BAN && it.dailyMinutes != null }
    val state = when {
        !model.connected -> stringResource(R.string.old_off)
        paused -> stringResource(R.string.old_paused)
        else -> stringResource(R.string.old_on)
    }
    val main = when {
        paused -> countdown(ledger.pauseUntil - model.now)
        hourly -> localTime(ledger.nextHour)
        daily -> localTime(ledger.nextDay)
        else -> null
    }
    val caption = when {
        paused -> stringResource(R.string.old_paused_until, localTime(ledger.pauseUntil))
        hourly -> stringResource(R.string.old_reset)
        daily -> stringResource(R.string.old_reset_daily)
        ledger.rules.isEmpty() -> stringResource(R.string.old_status)
        else -> stringResource(R.string.old_all_blocked)
    }
    BoxWithConstraints(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Brush.linearGradient(gradient))
            .clickable(role = Role.Button, onClickLabel = stringResource(R.string.old_status), onClick = status)
    ) {
        if (!paused) Foliage(Modifier.matchParentSize().padding(start = maxWidth * .42f).alpha(.58f))
        val effectiveWidth = (maxWidth.value - 34f) / LocalDensity.current.fontScale
        val showLogo = effectiveWidth >= 245
        val logoSize = (maxWidth * .36f).coerceAtMost(155.dp)
        val font = ((effectiveWidth * (if (showLogo) .59f else .99f)) /
            (if (main != null && main.length > 5) 4.65f else 2.7f)).coerceAtMost(72f)
        Column(Modifier.fillMaxWidth().padding(horizontal = 17.dp, vertical = 14.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                if (paused && model.connected) {
                    Icon(Icons.Rounded.Pause, null, Modifier.size(22.dp), tint = primary)
                } else {
                    val dot = when {
                        paused -> OnLime
                        !model.connected -> Color(0xFFFFBD80)
                        else -> Lime
                    }
                    Box(Modifier.size(14.dp).background(dot, CircleShape))
                }
                Spacer(Modifier.width(9.dp))
                Copy(state, Modifier.weight(1f), primary, 19.sp, TextAlign.Start, FontWeight.Bold)
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, Modifier.size(22.dp), tint = primary.copy(alpha = .8f))
            }
            Gap(1.dp)
            Row(
                Modifier.fillMaxWidth().heightIn(min = 100.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(Modifier.weight(1f)) {
                    if (main != null) {
                        Text(main, color = primary, fontSize = font.sp, lineHeight = (font * 1.08f).sp,
                            letterSpacing = (-1).sp, fontWeight = FontWeight.Black, maxLines = 1)
                    }
                    Copy(caption, color = primary, size = if (main != null) 16.sp else 21.sp,
                        align = TextAlign.Start, weight = if (main != null) FontWeight.Medium else FontWeight.Bold)
                }
                if (showLogo) LeafClock(Modifier.size(logoSize), dark = paused)
            }
        }
    }
}

@Composable
private fun RuleCard(model: AppModel, rule: Rule, used: Long, edit: () -> Unit) {
    WhiteCard(onClick = edit) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = if (rule.dailyMinutes == null) Alignment.CenterVertically else Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            TargetIcon(rule, model.apps, if (rule.dailyMinutes == null) 54.dp else 46.dp)
            Column(Modifier.weight(1f)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Copy(rule.label, color = Ink, size = 21.sp, weight = FontWeight.ExtraBold,
                            align = TextAlign.Start)
                        if (rule.kind == Kind.SHORTS_BAN) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Outlined.Lock, null, Modifier.size(19.dp), tint = Muted)
                                Spacer(Modifier.width(6.dp))
                                Copy(stringResource(R.string.old_banned), size = 16.sp, align = TextAlign.Start)
                            }
                        }
                    }
                    Chevron()
                }
                if (rule.kind != Kind.SHORTS_BAN) {
                    if (rule.hourlyEnabled) {
                        UsageBar(stringResource(R.string.old_this_hour), used, rule.minutes)
                    }
                    rule.dailyMinutes?.let { daily ->
                        if (rule.hourlyEnabled) Gap(9.dp)
                        UsageBar(stringResource(R.string.old_today), model.ledger.dailyUsed[rule.id] ?: 0L, daily)
                    }
                }
            }
        }
    }
}

@Composable
private fun UsageBar(period: String, used: Long, minutes: Int) {
    val budget = minutes * 60_000L
    val left = (budget - used).coerceAtLeast(0L)
    val progress = (used.toFloat() / budget).coerceIn(0f, 1f)
    val fill = if (LocalDark.current) listOf(Lime, Color(0xFFC9FF89))
        else listOf(Pine, Color(0xFF008346))
    Copy(stringResource(R.string.old_usage, period, compactTime(used), compactTime(budget)),
        size = 15.sp, color = Ink, align = TextAlign.Start, weight = FontWeight.SemiBold)
    Copy(stringResource(R.string.old_left, compactTime(left, remaining = true)), size = 14.sp, align = TextAlign.Start)
    Gap(6.dp)
    Box(Modifier.fillMaxWidth().height(10.dp).clip(CircleShape).background(Foam)
        .clearAndSetSemantics { }) {
        Box(Modifier.fillMaxHeight().fillMaxWidth(progress).clip(CircleShape)
            .background(Brush.horizontalGradient(fill)))
    }
}

@Composable
private fun compactTime(ms: Long, remaining: Boolean = false): String {
    // Round what is left up, and what was spent down, using the same units.
    val seconds = (ms + if (remaining) 999L else 0L) / 1000L
    val minutes = seconds / 60L
    return when {
        seconds in 1..59 -> stringResource(R.string.old_short_seconds, seconds)
        minutes < 60 && seconds % 60 != 0L -> stringResource(R.string.old_min_sec, minutes, seconds % 60)
        minutes < 60 -> stringResource(R.string.old_short_minutes, minutes)
        minutes % 60L == 0L -> stringResource(R.string.old_short_hours, minutes / 60L)
        else -> stringResource(R.string.old_hours_mins, minutes / 60L, minutes % 60L)
    }
}
