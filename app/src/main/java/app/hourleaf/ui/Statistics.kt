// SPDX-License-Identifier: GPL-3.0-only
package app.hourleaf.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.hourleaf.AppModel
import app.hourleaf.R
import app.hourleaf.stats.Period
import app.hourleaf.stats.StatsReport
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.abs

@Composable
fun Statistics(model: AppModel) {
    var period by rememberSaveable { mutableStateOf(Period.DAY) }
    // A null anchor follows the local calendar across midnight and zone changes.
    var anchor by rememberSaveable { mutableStateOf<Long?>(null) }
    val now by remember(model) { derivedStateOf { model.now / 5_000L * 5_000L } }
    val zone = ZoneId.systemDefault()
    val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
    val date = anchor?.let(LocalDate::ofEpochDay)?.coerceAtMost(today) ?: today
    val report = remember(model, period, date, now, zone, model.ledger.rules, model.connected) {
        model.report(period, date)
    }
    StatisticsContent(report, period, now, onPeriod = {
        if (it != period) {
            period = it
            anchor = null
        }
    }, onDate = {
        val currentStart = when (period) {
            Period.DAY -> today
            Period.WEEK -> today.minusDays(today.dayOfWeek.value - 1L)
            Period.MONTH -> today.withDayOfMonth(1)
        }
        anchor = if (it >= currentStart) null else it.toEpochDay()
    })
}

@Composable
internal fun StatisticsContent(
    report: StatsReport,
    period: Period,
    now: Long,
    onPeriod: (Period) -> Unit = {},
    onDate: (LocalDate) -> Unit = {}
) {
    var explaining by rememberSaveable { mutableStateOf(false) }
    val local = Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault())
    val comparison = report.savedMs != null && report.actualMs != null &&
        report.usualMs != null && report.comparedDays > 0
    val scroll = rememberScrollState()
    Column(
        Modifier.fillMaxSize().verticalScroll(scroll).padding(horizontal = 12.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Headline(stringResource(R.string.stats_title), 34.sp,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 7.dp), align = TextAlign.Start)
        Gap(15.dp)
        PeriodPicker(period, onPeriod)
        DateControls(report, period, local, onDate)
        if (comparison) Savings(report.savedMs!!, period)
        else Collecting(report.baselineDays)
        Gap(14.dp)
        UsageTotals(report, comparison, period == Period.DAY && report.end == local.toLocalDate())
        if (period != Period.DAY || report.hasGaps || report.measuredMs == null) {
            Gap(12.dp)
            Coverage(report, comparison, period != Period.DAY)
        }
        Gap(16.dp)
        Surface(
            onClick = { explaining = true },
            modifier = Modifier.fillMaxWidth(),
            shape = Round, color = CardSurface.copy(alpha = .65f),
            border = BorderStroke(1.dp, Muted.copy(alpha = .23f))
        ) {
            Row(
                Modifier.heightIn(min = 54.dp).padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(Icons.Rounded.Info, null, Modifier.size(25.dp), tint = Ink)
                Copy(stringResource(R.string.stats_how), Modifier.weight(1f), Ink, 17.sp,
                    TextAlign.Start, FontWeight.SemiBold)
                Chevron()
            }
        }
    }
    if (explaining) CalculationDialog { explaining = false }
}

@Composable
private fun PeriodPicker(selected: Period, onSelect: (Period) -> Unit) {
    val dark = LocalDark.current
    val choices = listOf(Period.DAY to R.string.stats_day, Period.WEEK to R.string.stats_week,
        Period.MONTH to R.string.stats_month)
    BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 3.dp)) {
        val effectiveWidth = maxWidth.value / LocalDensity.current.fontScale
        val stacked = effectiveWidth < 225
        val shape = if (stacked) Round else CircleShape
        val group = Modifier.fillMaxWidth().clip(shape).selectableGroup()
            .background(if (dark) CardSurface else Mint)
            .border(1.dp, Muted.copy(alpha = if (dark) .24f else .05f), shape).padding(4.dp)
        @Composable
        fun item(pair: Pair<Period, Int>, modifier: Modifier) {
            val active = pair.first == selected
            Box(
                modifier.heightIn(min = 48.dp).clip(CircleShape)
                    .background(if (active) Pine else Color.Transparent)
                    .selectable(active, role = Role.Tab, onClick = { onSelect(pair.first) })
                    .padding(vertical = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Copy(stringResource(pair.second), color = if (active) OnPine else Ink,
                    size = if (effectiveWidth < 295 && !stacked) 15.sp else 18.sp,
                    weight = if (active) FontWeight.ExtraBold else FontWeight.SemiBold)
            }
        }
        if (stacked) {
            Column(group) { choices.forEach { item(it, Modifier.fillMaxWidth()) } }
        } else {
            Row(group, verticalAlignment = Alignment.CenterVertically) {
                choices.forEachIndexed { index, pair ->
                    if (index > 0) Box(Modifier.padding(horizontal = 3.dp).size(1.dp, 20.dp)
                        .background(Muted.copy(alpha = .38f)))
                    item(pair, Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun DateControls(report: StatsReport, period: Period, local: ZonedDateTime, onDate: (LocalDate) -> Unit) {
    val locale = LocalConfiguration.current.locales[0]
        ?.takeIf { it.language == "ru" || it.language == "en" } ?: Locale.ENGLISH
    val today = local.toLocalDate()
    val start = report.start
    val end = report.end
    val current = end == today
    val cutoff = stringResource(R.string.stats_cutoff,
        local.format(DateTimeFormatter.ofPattern(stringResource(R.string.stats_clock_format), locale)))
    val dayPattern = if (start.year != today.year || end.year != today.year)
        R.string.stats_day_year_format else R.string.stats_day_format
    val day = DateTimeFormatter.ofPattern(stringResource(dayPattern), locale)
    val label = when {
        period == Period.MONTH -> {
            val month = start.month.getDisplayName(TextStyle.FULL_STANDALONE, locale)
                .replaceFirstChar { it.titlecase(locale) }
            if (start.year == today.year) month
            else stringResource(R.string.stats_month_with_year, month, start.year)
        }
        period == Period.DAY && current -> cutoff
        start == end -> start.format(day)
        start.month == end.month -> {
            val range = stringResource(R.string.stats_week_in_month, start.dayOfMonth, end.dayOfMonth,
                start.month.getDisplayName(TextStyle.FULL, locale))
            if (start.year == today.year) range else stringResource(R.string.stats_with_year, range, start.year)
        }
        else -> stringResource(R.string.stats_range, start.format(day), end.format(day))
    }
    val (prevText, nextText) = when (period) {
        Period.DAY -> R.string.stats_prev_day to R.string.stats_next_day
        Period.WEEK -> R.string.stats_prev_week to R.string.stats_next_week
        Period.MONTH -> R.string.stats_prev_month to R.string.stats_next_month
    }
    Row(Modifier.fillMaxWidth().padding(start = 8.dp).heightIn(min = 54.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(vertical = 6.dp).semantics(mergeDescendants = true) {}) {
            Copy(label, color = if (LocalDark.current) Muted else Ink,
                size = 18.sp, weight = FontWeight.SemiBold, align = TextAlign.Start)
            if (current && period != Period.DAY) Copy(cutoff, size = 15.sp, align = TextAlign.Start)
        }
        IconButton(onClick = { onDate(start.minusDays(1)) }, modifier = Modifier.size(48.dp)) {
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, stringResource(prevText),
                Modifier.size(30.dp).rotate(180f), tint = Ink)
        }
        IconButton(onClick = { onDate(end.plusDays(1)) }, enabled = end < today, modifier = Modifier.size(48.dp)) {
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, stringResource(nextText),
                Modifier.size(30.dp), tint = if (end < today) Ink else Muted.copy(alpha = .36f))
        }
    }
}

@Composable
private fun duration(ms: Long?): String {
    if (ms == null) return stringResource(R.string.stats_unmeasured)
    val minutes = (ms + 30_000L) / 60_000L
    return when {
        ms in 1L..59_999L -> stringResource(R.string.stats_under_minute)
        minutes < 60 -> stringResource(R.string.stats_minutes, minutes)
        minutes % 60 == 0L -> stringResource(R.string.stats_hours, minutes / 60)
        else -> stringResource(R.string.stats_hours_minutes, minutes / 60, minutes % 60)
    }
}

@Composable
private fun Savings(saved: Long, period: Period) {
    // The report has already combined signed differences. Round only that result.
    val rounded = (abs(saved) + 30_000L) / 60_000L * 60_000L
    val amount = when {
        rounded == 0L -> stringResource(R.string.stats_about)
        saved < 0 -> stringResource(R.string.stats_more_amount, duration(rounded))
        else -> stringResource(R.string.stats_approx, duration(rounded))
    }
    val caption = when {
        saved < 0L && rounded > 0L -> R.string.stats_more
        period == Period.WEEK -> R.string.stats_week_caption
        period == Period.MONTH -> R.string.stats_month_caption
        rounded == 0L -> R.string.stats_about_caption
        else -> R.string.stats_day_caption
    }
    Box(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF006240), Color(0xFF00452F))))
            .semantics(mergeDescendants = true) {}
    ) {
        Foliage(Modifier.matchParentSize())
        Column(
            Modifier.fillMaxWidth().heightIn(min = if (period == Period.DAY) 190.dp else 165.dp)
                .padding(horizontal = 18.dp, vertical = 17.dp),
            verticalArrangement = Arrangement.Center
        ) {
            if (saved > 0L && rounded > 0L) {
                Headline(stringResource(R.string.stats_saved), 28.sp, Color.White,
                    Modifier.fillMaxWidth(.90f), TextAlign.Start)
                Gap(4.dp)
            }
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val style = LocalTextStyle.current.copy(
                    fontSize = 60.sp, fontWeight = FontWeight.Black, letterSpacing = (-1).sp
                )
                val width = rememberTextMeasurer().measure(amount, style, softWrap = false).size.width
                val font = (60f * constraints.maxWidth * .95f / width.coerceAtLeast(1)).coerceIn(28f, 60f)
                Text(amount, color = Lime, style = style.copy(fontSize = font.sp, lineHeight = (font * 1.1f).sp))
            }
            Gap(6.dp)
            Copy(stringResource(caption), Modifier.fillMaxWidth(.82f), Color(0xFFF0F9E9),
                18.sp, TextAlign.Start, FontWeight.SemiBold)
        }
    }
}

@Composable
private fun UsageTotals(report: StatsReport, comparison: Boolean, today: Boolean) {
    val subset = comparison && report.comparedDays < report.observedDays
    val measured = duration(report.measuredMs)
    val actual = duration(report.actualMs)
    val separate = subset || comparison && measured != actual
    Surface(
        Modifier.fillMaxWidth().padding(horizontal = 2.dp), shape = Round, color = CardSurface,
        shadowElevation = if (LocalDark.current) 0.dp else 1.dp
    ) {
        Column(Modifier.padding(horizontal = 17.dp)) {
            Metric(if (today) R.string.stats_today else R.string.stats_used, measured)
            if (comparison) {
                if (separate) {
                    HorizontalDivider(color = Muted.copy(alpha = .25f))
                    Metric(if (subset) R.string.stats_compared_used else R.string.stats_cutoff_used, actual)
                }
                HorizontalDivider(color = Muted.copy(alpha = .25f))
                Metric(if (subset) R.string.stats_compared_usual else R.string.stats_usual,
                    duration(report.usualMs))
            }
        }
    }
}

@Composable
private fun Metric(label: Int, value: String) {
    BoxWithConstraints(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}) {
        val valueWidth = maxWidth * .54f
        if (maxWidth.value / LocalDensity.current.fontScale < 250) {
            Column(Modifier.padding(vertical = 12.dp)) {
                Copy(stringResource(label), color = Muted, align = TextAlign.Start)
                Copy(value, color = Ink, size = 21.sp, align = TextAlign.Start, weight = FontWeight.ExtraBold)
            }
        } else {
            Row(
                Modifier.heightIn(min = 55.dp).padding(vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Copy(stringResource(label), Modifier.weight(1f), Ink, 19.sp, TextAlign.Start, FontWeight.SemiBold)
                Copy(value, Modifier.widthIn(max = valueWidth), Ink, 20.sp,
                    TextAlign.End, FontWeight.ExtraBold)
            }
        }
    }
}

@Composable
private fun Coverage(report: StatsReport, comparison: Boolean, showCount: Boolean) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)
            .semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (report.hasGaps || report.measuredMs == null) {
            Icon(Icons.Rounded.Info, null, Modifier.size(24.dp), tint = Muted)
        } else {
            Icon(Icons.Rounded.Check, null,
                Modifier.size(24.dp).border(2.dp, Pine, CircleShape).padding(3.dp), tint = Pine)
        }
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            if (showCount) {
                Copy(stringResource(R.string.stats_coverage, report.observedDays, report.totalDays),
                    color = Ink, align = TextAlign.Start)
                if (comparison && report.comparedDays < report.observedDays) {
                    Copy(stringResource(R.string.stats_compared_count, report.comparedDays, report.totalDays),
                        size = 16.sp, align = TextAlign.Start)
                }
            }
            if (report.measuredMs == null || report.hasGaps) {
                Copy(stringResource(if (report.measuredMs == null) R.string.stats_no_observations
                    else R.string.stats_gap), size = 15.sp, align = TextAlign.Start)
            }
        }
    }
}

@Composable
private fun CalculationDialog(close: () -> Unit) {
    val heading = stringResource(R.string.stats_how)
    val closeLabel = stringResource(R.string.stats_close)
    val help = listOf(R.string.stats_help_usage, R.string.stats_help_baseline, R.string.stats_help_cutoff,
        R.string.stats_help_savings, R.string.stats_help_estimate).associateWith { stringResource(it) }
    AlertDialog(
        onDismissRequest = close,
        title = { Headline(heading, 22.sp, align = TextAlign.Start) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(13.dp)) {
                help.forEach { (id, label) ->
                    Copy(label, size = 16.sp, align = TextAlign.Start,
                        color = if (id == R.string.stats_help_estimate) Ink else Muted)
                }
            }
        },
        containerColor = CardSurface,
        confirmButton = {
            TextButton(onClick = close) {
                Copy(closeLabel, color = Pine, weight = FontWeight.Bold)
            }
        }
    )
}

@Composable
private fun Collecting(baselineDays: Int) {
    val days = baselineDays.coerceIn(0, 3)
    Seedling(days, Modifier.widthIn(max = 206.dp).fillMaxWidth(.90f).aspectRatio(1f))
    Gap(4.dp)
    Headline(stringResource(if (days < 3) R.string.stats_collecting else R.string.stats_cannot_compare), 28.sp)
    if (days < 3) {
        Gap(7.dp)
        Copy(stringResource(R.string.stats_need_days), color = Ink, size = 16.sp)
    }
    Gap(13.dp)
    Row(horizontalArrangement = Arrangement.spacedBy(11.dp)) {
        repeat(3) { index ->
            Box(Modifier.size(16.dp).background(if (index < days) Pine else Foam, CircleShape))
        }
    }
    Gap(7.dp)
    Copy(stringResource(R.string.stats_progress, days), size = 16.sp, weight = FontWeight.SemiBold)
}

/** The ring and dots show the same number of qualifying days, from zero to three. */
@Composable
private fun Seedling(days: Int, modifier: Modifier) {
    val dark = LocalDark.current
    val track = if (dark) Color(0xFF427A45) else Color(0xFFB7DFBC)
    val accent = if (dark) Lime else Color(0xFF168353)
    Canvas(modifier) {
        scale(size.minDimension / 240f, pivot = Offset.Zero) {
            val center = Offset(120f, 120f)
            drawCircle(Brush.radialGradient(
                listOf(Color(0x5531A73A), Color(0x272DAF4D), Color.Transparent), center, 120f
            ), 120f, center)
            // Soil, soft rim light and the seedling's shadow.
            drawPath(Path().apply {
                moveTo(58f, 195f)
                cubicTo(85f, 168f, 155f, 168f, 182f, 195f)
                cubicTo(150f, 232f, 90f, 232f, 58f, 195f)
                close()
            }, Brush.verticalGradient(listOf(Color(0xFF53923B), Color(0xFF125B32), Color(0xFF003B2B)),
                171f, 213f))
            drawOval(Brush.radialGradient(listOf(Color(0x85043924), Color.Transparent),
                Offset(120f, 180f), 18f), Offset(102f, 177f), Size(36f, 7f))
            val greens = listOf(Color(0xFFD8FF69), Color(0xFF98D945), Color(0xFF3B8A2C))
            drawPath(Path().apply {
                moveTo(124f, 137f)
                cubicTo(109f, 96f, 149f, 72f, 181f, 72f)
                cubicTo(184f, 112f, 162f, 131f, 124f, 137f)
                close()
            }, Brush.linearGradient(greens, Offset(157f, 71f), Offset(143f, 140f)))
            drawPath(Path().apply {
                moveTo(124f, 137f)
                cubicTo(133f, 114f, 166f, 87f, 181f, 72f)
                cubicTo(183f, 114f, 162f, 131f, 124f, 137f)
                close()
            }, Color(0x242B7014))
            drawPath(Path().apply {
                moveTo(114f, 147f)
                cubicTo(82f, 143f, 61f, 132f, 60f, 102f)
                cubicTo(93f, 99f, 119f, 116f, 114f, 147f)
                close()
            }, Brush.linearGradient(greens, Offset(76f, 99f), Offset(98f, 149f)))
            drawPath(Path().apply {
                moveTo(117f, 180f)
                cubicTo(117f, 154f, 114f, 142f, 77f, 114f)
                cubicTo(99f, 126f, 112f, 135f, 120f, 151f)
                cubicTo(124f, 125f, 146f, 103f, 166f, 86f)
                cubicTo(130f, 127f, 122f, 138f, 123f, 180f)
                cubicTo(121f, 182f, 119f, 182f, 117f, 180f)
                close()
            }, Brush.verticalGradient(listOf(Color(0xFF91C73E), Color(0xFF398132), Color(0xFF85BC35)),
                89f, 181f))
            val stroke = Stroke(width = 17f, cap = StrokeCap.Round)
            val origin = Offset(21f, 21f)
            val ring = Size(198f, 198f)
            drawArc(track, -41f, 342f, false, origin, ring, style = stroke)
            if (days > 0) drawArc(accent, -41f, 342f * days / 3f, false, origin, ring, style = stroke)
        }
    }
}
