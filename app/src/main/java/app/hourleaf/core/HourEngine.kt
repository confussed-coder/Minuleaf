// SPDX-License-Identifier: GPL-3.0-only
package app.hourleaf.core

import java.time.Instant
import java.time.ZoneId

private const val MINUTE = 60_000L
private const val HOUR = 60 * MINUTE

enum class Kind { APP, SITE, SHORTS, SHORTS_BAN }

data class Rule(
    val kind: Kind, val target: String, val label: String, val minutes: Int,
    val hourlyEnabled: Boolean = true, val dailyMinutes: Int? = null,
) {
    init {
        require(target.isNotBlank())
        require(minutes in 1..60 || (kind == Kind.SHORTS_BAN && minutes == 0))
        require(dailyMinutes == null || dailyMinutes in 1..1440)
    }

    // The three YouTube modes use the same package and replace each other.
    val id: String = (if (kind == Kind.SITE) "site:" else "app:") + target
    internal val budget: Long get() = minutes * MINUTE
    internal val dayBudget: Long? get() = dailyMinutes?.times(MINUTE)
    internal fun hourlyReached(used: Map<String, Long>) =
        hourlyEnabled && minutes < 60 && (used[id] ?: 0L) >= budget
    internal fun dailyReached(used: Map<String, Long>) =
        dailyMinutes != null && (used[id] ?: 0L) >= dailyMinutes * MINUTE
}

data class ClockSample(val wall: Long, val elapsed: Long, val zone: ZoneId)

data class Ledger(
    val rules: List<Rule> = emptyList(),
    val used: Map<String, Long> = emptyMap(),
    val pauseUntil: Long = 0,
    val nextHour: Long = 0,
    val deadline: Long = 0,
    val active: Set<String> = emptySet(),
    internal val offsetSeconds: Int = 0,
    val dailyUsed: Map<String, Long> = emptyMap(),
    val nextDay: Long = 0L,
    internal val localDay: Long = Long.MIN_VALUE,
)

/**
 * Single-writer state machine. Only the previously observed, unlocked foreground
 * accrues time. A sample at t closes [previous, t) before installing new targets.
 * The owner must send an empty foreground on lock, screen-off, or disconnect.
 */
class HourEngine(initial: Ledger = Ledger()) {
    // A persisted deadline alone cannot prove that the target is still visible.
    var state: Ledger = initial.copy(active = emptySet(), deadline = 0)
        private set
    private var previous: ClockSample? = null

    fun tick(now: ClockSample, foreground: Set<String>): Ledger {
        val old = state
        val last = previous
        val hour = hourAt(now)
        val sameHour = old.nextHour == hour.end && old.offsetSeconds == hour.offset
        val elapsed = if (last == null) 0 else (now.elapsed - last.elapsed).coerceAtLeast(0)
        // Use the monotonic clock for an in-process pause. On a cold start
        // (including reboot), only the persisted wall deadline is meaningful.
        val pauseLeft = when {
            old.pauseUntil == 0L -> 0L
            last == null || now.elapsed < last.elapsed -> old.pauseUntil - now.wall
            else -> old.pauseUntil - last.wall
        }.coerceAtLeast(0)
        val pauseUntil = if (pauseLeft > elapsed) {
            val projected = now.wall + (pauseLeft - elapsed)
            // Ignore sub-tick skew between the two clock reads. This also keeps
            // an imported expiry stable instead of rewriting it on every poll.
            if (kotlin.math.abs(projected - old.pauseUntil) <= 2L) old.pauseUntil else projected
        } else 0L
        val date = Instant.ofEpochMilli(now.wall).atZone(now.zone).toLocalDate()
        val today = date.toEpochDay()
        val midnight = date.atStartOfDay(now.zone).toInstant().toEpochMilli()
        val nextMidnight = date.plusDays(1).atStartOfDay(now.zone).toInstant().toEpochMilli()
        val daily = if (old.localDay == today) old.dailyUsed.toMutableMap() else mutableMapOf()
        val usage = old.used.toMutableMap()
        // A late wake can span hour boundaries. Only today's part is retained.
        // In each hour stop all matching counters at the *first* exhaustion,
        // including the case where a browser and its site match together.
        val charge = if (last == null || last.zone != now.zone && !sameHour) 0L
            else (elapsed - pauseLeft).coerceAtLeast(0L)
        var cursor = (now.wall - charge).coerceAtLeast(midnight)
        var countedHour = old.nextHour
        if (old.active.isNotEmpty() && charge > 0L) {
            val matched = old.rules.filter { it.id in old.active }
            while (cursor < now.wall) {
                val part = if (sameHour || cursor >= hour.start) hour else hourAt(now.copy(wall = cursor))
                if (part.end != countedHour) usage.clear()
                countedHour = part.end
                val stop = minOf(now.wall, part.end)
                var duration = stop - cursor
                for (rule in matched) {
                    if (rule.kind == Kind.SHORTS_BAN) duration = 0
                    if (rule.hourlyEnabled && rule.minutes < 60)
                        duration = minOf(duration, rule.budget - (usage[rule.id] ?: 0L))
                    if (rule.dailyMinutes != null)
                        duration = minOf(duration, rule.dailyMinutes * MINUTE - (daily[rule.id] ?: 0L))
                }
                if (duration > 0L) for (rule in matched) {
                    if (rule.hourlyEnabled) usage.addUsage(rule.id, duration, rule.budget)
                    rule.dayBudget?.let { daily.addUsage(rule.id, duration, it) }
                }
                cursor = stop
            }
        }
        if (countedHour != hour.end || !sameHour && old.nextHour == hour.end) usage.clear()
        previous = now
        val active = old.rules.mapNotNullTo(linkedSetOf()) { it.id.takeIf(foreground::contains) }
        return publish(now, old.copy(
            used = usage, active = active, nextHour = hour.end,
            offsetSeconds = hour.offset, pauseUntil = pauseUntil,
            dailyUsed = daily, localDay = today, nextDay = nextMidnight,
        ))
    }

    fun put(now: ClockSample, rule: Rule): Ledger {
        require(rule.kind == Kind.SHORTS_BAN || rule.hourlyEnabled || rule.dailyMinutes != null)
        val s = tick(now, state.active)
        val index = s.rules.indexOfFirst { it.id == rule.id }
        val changedMode = index >= 0 && s.rules[index].kind != rule.kind
        val rules = s.rules.toMutableList()
        if (index < 0) rules.add(rule) else rules[index] = rule
        return publish(now, s.copy(
            rules = rules,
            // Whole-app viewing and Shorts viewing measure different activity.
            used = if (changedMode) s.used - rule.id else s.used,
            dailyUsed = if (changedMode) s.dailyUsed - rule.id else s.dailyUsed,
            active = if (changedMode) s.active - rule.id else s.active,
        ))
    }

    fun remove(now: ClockSample, id: String): Ledger {
        val s = tick(now, state.active)
        return publish(now, s.copy(
            rules = s.rules.filterNot { it.id == id },
            used = s.used - id, dailyUsed = s.dailyUsed - id, active = s.active - id,
        ))
    }

    fun pause(now: ClockSample, durationMs: Long): Ledger {
        require(durationMs >= 0 && durationMs <= Long.MAX_VALUE - now.wall)
        val s = tick(now, state.active)
        return publish(now, s.copy(pauseUntil = if (durationMs == 0L) 0 else now.wall + durationMs))
    }

    fun blocked(): Rule? {
        val s = state
        if (s.pauseUntil != 0L) return null
        return s.rules.firstOrNull { it.id in s.active && it.kind == Kind.SHORTS_BAN }
            ?: s.rules.firstOrNull { it.id in s.active && it.dailyReached(s.dailyUsed) }
            ?: s.rules.firstOrNull { it.id in s.active && it.hourlyReached(s.used) }
    }

    fun dailyBlocked(): Boolean = blocked()?.let {
        it.kind != Kind.SHORTS_BAN && it.dailyReached(state.dailyUsed)
    } ?: false

    fun blockUntil(): Long {
        val rule = blocked() ?: return 0L
        if (rule.kind == Kind.SHORTS_BAN) return 0L
        return if (rule.dailyReached(state.dailyUsed)) state.nextDay else state.nextHour
    }

    private fun publish(now: ClockSample, s: Ledger): Ledger {
        var wake = when {
            s.pauseUntil > now.wall -> minOf(s.nextHour, s.pauseUntil)
            s.active.isEmpty() -> 0L
            else -> s.nextDay
        }
        if (s.pauseUntil == 0L) {
            for (rule in s.rules) {
                if (rule.id !in s.active || rule.kind == Kind.SHORTS_BAN) continue
                if (rule.dailyReached(s.dailyUsed)) continue
                if (rule.hourlyEnabled) {
                    wake = minOf(wake, s.nextHour)
                    val left = rule.budget - (s.used[rule.id] ?: 0L)
                    if (rule.minutes < 60 && left > 0) wake = minOf(wake, now.wall + left)
                    if (rule.hourlyReached(s.used)) continue
                }
                if (rule.dailyMinutes != null) {
                    val left = rule.dailyMinutes * MINUTE - (s.dailyUsed[rule.id] ?: 0L)
                    if (left > 0) wake = minOf(wake, now.wall + left)
                }
            }
        }
        state = s.copy(deadline = wake)
        return state
    }
}

private fun MutableMap<String, Long>.addUsage(id: String, duration: Long, cap: Long) {
    val previous = get(id) ?: 0L
    if (previous < cap) put(id, minOf(previous + duration, cap))
}

private data class Hour(val start: Long, val end: Long, val offset: Int)

private fun hourAt(now: ClockSample): Hour {
    val rules = now.zone.rules
    val instant = Instant.ofEpochMilli(now.wall)
    val seconds = rules.getOffset(instant).totalSeconds
    val offsetMs = seconds * 1000L
    // Use the actual UTC offset of this occurrence of the hour, including
    // during a fall-back overlap. Some zones change by only half an hour.
    val start = Math.floorDiv(now.wall + offsetMs, HOUR) * HOUR - offsetMs
    val end = start + HOUR
    if (rules.isFixedOffset) return Hour(start, end, seconds)
    val transition = rules.nextTransition(Instant.ofEpochMilli(start - 1))?.instant?.toEpochMilli()
    return when {
        transition == null || transition >= end -> Hour(start, end, seconds)
        transition <= now.wall -> Hour(transition, end, seconds)
        else -> Hour(start, transition, seconds)
    }
}
