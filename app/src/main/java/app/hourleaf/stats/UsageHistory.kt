// SPDX-License-Identifier: GPL-3.0-only
package app.hourleaf.stats

import app.hourleaf.core.ClockSample
import app.hourleaf.core.Rule
import java.io.IOException
import java.time.DateTimeException
import java.time.Instant
import java.time.LocalDate
import kotlin.math.abs

enum class Period { DAY, WEEK, MONTH }

data class StatsReport(
    val start: LocalDate,
    val end: LocalDate,
    val measuredMs: Long?,
    val actualMs: Long?,
    val usualMs: Long?,
    val savedMs: Long?,
    val totalDays: Int,
    val observedDays: Int,
    val comparedDays: Int,
    val baselineDays: Int,
    val hasGaps: Boolean,
)

/** Single-writer companion to HourEngine. Foreground membership is never persisted. */
class UsageHistory {
    private data class Observation(
        val at: ClockSample,
        val targets: String?,
        val covered: Boolean,
        val using: Boolean,
    )

    private var last: Observation? = null
    private var previousRules: List<Rule> = emptyList()
    private val days = mutableMapOf<LocalDate, DayUsage>()
    private val dirty = mutableSetOf<LocalDate>()

    /** A sample closes the preceding interval before installing its new foreground. */
    fun observe(now: ClockSample, rules: List<Rule>, active: Set<String>, covered: Boolean, blocked: Boolean) {
        settle(now)
        val targets = if (rules == previousRules) last?.targets else {
            previousRules = rules.toList()
            targetSet(rules)
        }
        // A paused target remains observable. Any matching target counts once.
        val using = !blocked && active.isNotEmpty() && rules.any { it.id in active }
        last = Observation(now, targets, covered, using)
    }

    /** Merge only these ISO-date keys into private storage, retaining older dates. */
    fun takeChanges(): Map<String, String> {
        val changes = dirty.associate { it.toString() to days.getValue(it).encode() }
        dirty.clear()
        return changes
    }

    /** A report projects the open interval onto copies, never shifting a checkpoint. */
    private fun settle(now: ClockSample, projection: MutableMap<LocalDate, DayUsage>? = null) {
        val old = last ?: return
        val from = old.at
        val elapsed = now.elapsed - from.elapsed
        val wall = now.wall - from.wall
        if (wall == 0L && elapsed == 0L && from.zone == now.zone) return

        fun edit(date: LocalDate, targets: String): DayUsage {
            if (projection != null) {
                return projection.getOrPut(date) { days[date]?.snapshot() ?: DayUsage(targets) }
            }
            dirty.add(date)
            return days.getOrPut(date) { DayUsage(targets) }
        }

        // A manual time jump, reboot or zone change makes wall labels ambiguous.
        // Retain genuine elapsed usage, without turning a wall jump into activity.
        val discontinuity = elapsed < 0 || wall < 0 || abs(wall - elapsed) > 1_000 || from.zone != now.zone
        if (discontinuity) {
            val before = from.localDate()
            val after = now.localDate()
            for ((day, data) in days) {
                if (day in minOf(before, after)..maxOf(before, after)) edit(day, data.targets).invalidate()
            }
        }
        val targets = old.targets ?: return
        if (!old.covered || elapsed < 0) return
        var cursor = from.wall
        val finish = if (discontinuity) cursor + elapsed else now.wall
        var remaining = if (old.using) elapsed else 0L
        while (cursor < finish) {
            val date = Instant.ofEpochMilli(cursor).atZone(from.zone).toLocalDate()
            val midnight = date.atStartOfDay(from.zone).toInstant().toEpochMilli()
            val next = date.plusDays(1).atStartOfDay(from.zone).toInstant().toEpochMilli()
            val end = minOf(next, finish)
            val portion = if (end == finish) remaining else minOf(remaining, end - cursor)
            // A repeated/missing local hour has no unambiguous minute-for-minute peer.
            val regular = !discontinuity && next - midnight == DAY_MS.toLong()
            edit(date, targets).append(
                targets, (cursor - midnight).toInt().coerceAtMost(DAY_MS),
                (end - midnight).toInt().coerceAtMost(DAY_MS), portion, regular,
            )
            remaining -= portion
            cursor = end
        }
    }

    fun report(period: Period, date: LocalDate, now: ClockSample): StatsReport {
        val local = Instant.ofEpochMilli(now.wall).atZone(now.zone)
        val today = local.toLocalDate()
        val selected = minOf(date, today)
        val start = when (period) {
            Period.DAY -> selected
            Period.WEEK -> selected.minusDays(selected.dayOfWeek.value - 1L)
            Period.MONTH -> selected.withDayOfMonth(1)
        }
        val end = minOf(today, when (period) {
            Period.DAY -> selected
            Period.WEEK -> start.plusDays(6)
            Period.MONTH -> start.withDayOfMonth(start.lengthOfMonth())
        })
        val projected = mutableMapOf<LocalDate, DayUsage>()
        settle(now, projected)
        fun usage(day: LocalDate): DayUsage? = projected[day] ?: days[day]

        var measured = 0L
        var observed = 0
        var actual = 0L
        var scaledUsual = 0L
        var compared = 0
        var progress = 0
        var gaps = false
        val total = (end.toEpochDay() - start.toEpochDay()).toInt() + 1
        for (index in 0 until total) {
            val day = start.plusDays(index.toLong())
            val record = usage(day)
            if (record != null) {
                observed++
                measured += record.measured
            }
            val current = day == today
            val targets = if (current && last != null) last?.targets else record?.targets
            val cutoff = if (current) local.hour * 60 + local.minute else DAY_MINUTES
            val refs = (1L..7L).mapNotNull { offset ->
                usage(day.minusDays(offset))?.takeIf { it.complete && it.targets == targets }
            }
            if (day == end) progress = minOf(3, refs.size)
            val through = if (current) (local.toLocalTime().toNanoOfDay() / 1_000_000).toInt() else DAY_MS
            if (record == null || !record.reliable || record.through != through || record.targets != targets) {
                if (through > 0 || record != null) gaps = true
                continue
            }
            if (refs.size < 3 || cutoff == 0) continue
            compared++
            actual += record.until(cutoff)
            // LCM(3,4,5,6,7) keeps rolling means exact. Round the period only once.
            scaledUsual += refs.sumOf { it.until(cutoff) } * (420L / refs.size)
        }
        val usual = (scaledUsual + 210L) / 420L
        return StatsReport(
            start = start, end = end, measuredMs = measured.takeIf { observed > 0 },
            actualMs = actual.takeIf { compared > 0 }, usualMs = usual.takeIf { compared > 0 },
            savedMs = (usual - actual).takeIf { compared > 0 },
            totalDays = total, observedDays = observed, comparedDays = compared,
            baselineDays = progress, hasGaps = gaps,
        )
    }

    companion object {
        /** No interval before the next observation is assumed to have been covered. */
        fun restore(days: Map<String, String>): UsageHistory {
            val history = UsageHistory()
            for ((key, raw) in days) {
                try {
                    val date = LocalDate.parse(key)
                    history.days[date] = DayUsage.decode(raw)
                } catch (_: DateTimeException) {
                    // A malformed key does not discard other days.
                } catch (_: IllegalArgumentException) {
                    // Corrupt or unknown versions mean absent observations.
                } catch (_: IOException) {
                    // A partial checkpoint cannot establish coverage.
                }
            }
            return history
        }
    }
}

private fun ClockSample.localDate(): LocalDate = Instant.ofEpochMilli(wall).atZone(zone).toLocalDate()
