// SPDX-License-Identifier: GPL-3.0-only
package app.hourleaf.stats

import app.hourleaf.core.ClockSample
import app.hourleaf.core.Kind
import app.hourleaf.core.Rule
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Base64
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UsageHistoryTest {
    private val minute = 60_000L
    private val hour = 60 * minute
    private val day = 24 * hour
    private val monday = LocalDate.of(2026, 6, 1)
    private val video = Rule(Kind.APP, "private.video", "Моё видео", 45)
    private val site = Rule(Kind.SITE, "private.example", "Мой сайт", 30)
    private val shorts = Rule(Kind.SHORTS, "com.google.android.youtube", "Shorts", 10)
    private var rules = listOf(video)
    private var history = UsageHistory()
    private var zone = ZoneId.of("UTC")
    private var wall = monday.atStartOfDay(zone).toInstant().toEpochMilli()
    private var elapsed = 3_000L
    private val now get() = ClockSample(wall, elapsed, zone)
    private val today get() = Instant.ofEpochMilli(wall).atZone(zone).toLocalDate()

    private fun advance(duration: Long) {
        wall += duration
        elapsed += duration
    }

    private fun observe(using: Boolean = false, covered: Boolean = true, blocked: Boolean = false) {
        val matches = if (using) rules.map { it.id }.toSet() else emptySet()
        history.observe(now, rules, matches, covered, blocked)
    }

    private fun report(period: Period = Period.DAY, date: LocalDate = today) =
        history.report(period, date, now)

    private fun complete(usageMs: Long) {
        observe(using = true)
        advance(usageMs)
        observe()
        advance(day - usageMs)
        observe()
    }

    private fun priorDays(vararg minutes: Int) {
        wall -= minutes.size * day
        for (used in minutes) complete(used * minute)
    }

    @Test fun noHistoryAndVerifiedZeroDifferFromMissingCoverage() {
        assertNull(report().measuredMs)
        rules = emptyList()
        observe()
        advance(hour)
        assertNull(report().measuredMs)
        rules = listOf(video)
        observe()
        advance(hour)
        val partial = report()
        assertEquals(0L, partial.measuredMs)
        assertNull(partial.actualMs)
        assertNull(partial.savedMs)
        assertEquals(1, partial.observedDays)
        assertTrue(partial.hasGaps)
        advance(22 * hour)
        observe()
        advance(hour)
        assertEquals(0L, report().measuredMs)
        assertFalse(report().hasGaps)
        assertEquals(0, report().baselineDays)
    }

    @Test fun minimumHistoryThenDailySaving() {
        repeat(3) { count ->
            complete(120 * minute)
            val previous = report(date = today.minusDays(1))
            assertEquals(count, previous.baselineDays)
            assertEquals(120 * minute, previous.measuredMs)
            assertNull(previous.savedMs)
        }
        complete(75 * minute)
        val result = report(date = today.minusDays(1))
        assertEquals(3, result.baselineDays)
        assertEquals(120 * minute, result.usualMs)
        assertEquals(75 * minute, result.actualMs)
        assertEquals(45 * minute, result.savedMs)
    }

    @Test fun weekSumsEachRollingMeanBeforeRounding() {
        // The extra 75 minutes on the oldest day compensate for the 75
        // minutes lost from Sunday's rolling reference on Saturday.
        priorDays(195, 120, 120, 120, 120, 120, 120)
        repeat(5) { complete(120 * minute) }
        complete(45 * minute)
        complete(0)
        val result = report(Period.WEEK, monday.plusDays(2))
        assertEquals(monday, result.start)
        assertEquals(monday.plusDays(6), result.end)
        assertEquals(7, result.comparedDays)
        assertEquals(14 * hour, result.usualMs)
        assertEquals(10 * hour + 45 * minute, result.actualMs)
        assertEquals(3 * hour + 15 * minute, result.savedMs)
    }

    @Test fun fullCalendarMonthUsesAllThirtyIndependentDailyComparisons() {
        // Choose prior dates so the 30 rolling means total exactly 60 hours.
        priorDays(0, 120, 120, 120, 120, 120, 420)
        repeat(23) { complete(120 * minute) }
        complete(90 * minute)
        repeat(6) { complete(0) }
        val result = report(Period.MONTH, monday)
        assertEquals(monday.plusDays(29), result.end)
        assertEquals(30, result.comparedDays)
        assertEquals(60 * hour, result.usualMs)
        assertEquals(47 * hour + 30 * minute, result.actualMs)
        assertEquals(12 * hour + 30 * minute, result.savedMs)
    }

    @Test fun signedDifferencesCanCancelAndDoNotClampNegativeDays() {
        priorDays(75, 120, 120, 120, 120, 120, 165)
        complete(75 * minute)
        observe(using = true)
        advance(135 * minute)
        // At 02:15 the 165-minute reference must be clipped too. Finish
        // the session and compare at 03:00 to include every reference.
        assertEquals(-1_157_143L, report().savedMs)
        observe()
        advance(45 * minute)
        assertEquals(45 * minute, report(date = monday).savedMs)
        assertEquals(-15 * minute, report().savedMs)
        val week = report(Period.WEEK)
        assertEquals(2, week.totalDays)
        assertEquals(2, week.observedDays)
        assertEquals(2, week.comparedDays)
        assertEquals(30 * minute, week.savedMs)
    }

    @Test fun fractionalMeansAreRoundedOnceAcrossDays() {
        wall -= 3 * day
        complete(1L)
        repeat(3) { complete(0) }
        advance(hour)
        // Monday's 1/3 ms + Tuesday's 1/4 ms is over half a millisecond.
        assertEquals(0L, report(date = monday).savedMs)
        assertEquals(0L, report().savedMs)
        assertEquals(1L, report(Period.WEEK).savedMs)
    }

    @Test fun todayComparesOnlyCompletedMinutesAndShowsMeasuredUsageImmediately() {
        repeat(3) {
            observe()
            advance(8 * hour)
            observe(using = true)
            advance(hour)
            observe()
            advance(10 * hour)
            observe(using = true)
            advance(hour)
            observe()
            advance(4 * hour)
        }
        observe()
        advance(8 * hour)
        observe(using = true)
        advance(45 * minute + 42_500L)
        val result = report()
        assertEquals(45 * minute + 42_500L, result.measuredMs)
        assertEquals(45 * minute, result.actualMs)
        assertEquals(45 * minute, result.usualMs)
        assertEquals(0L, result.savedMs)
        assertEquals(result, report())
        observe()
        assertEquals(result, report())
    }

    @Test fun matchingMultipleTargetsCountsOnceEvenOnPauseAndBlockedTimeIsExcluded() {
        rules = listOf(video, site, shorts)
        observe(using = true)
        advance(15 * minute)
        observe(using = true, blocked = true)
        advance(10 * minute)
        // During a pause the same matching IDs are observable without a shield.
        observe(using = true, blocked = false)
        advance(8 * minute)
        observe() // locked or an unrelated foreground
        advance(15 * minute)
        assertEquals(23 * minute, report().measuredMs)
        assertFalse(report().hasGaps)
    }

    @Test fun losingPermissionInvalidatesOnlyAffectedDates() {
        priorDays(120, 120, 120)
        complete(75 * minute)
        observe(covered = false)
        advance(day)
        observe(using = true)
        advance(90 * minute)
        observe()
        advance(2 * hour)
        assertNull(report(date = monday.plusDays(1)).measuredMs)
        val week = report(Period.WEEK)
        assertEquals(3, week.totalDays)
        assertEquals(2, week.comparedDays)
        assertEquals(2, week.observedDays)
        assertEquals(165 * minute, week.actualMs)
        assertEquals(120 * minute + 435 * minute / 4, week.usualMs)
        assertTrue(week.hasGaps)
        observe(covered = false)
        advance(1L)
        observe()
        advance(minute)
        assertNull(report().savedMs)
        assertEquals(90 * minute, report().measuredMs)
        assertEquals(75 * minute, report(Period.WEEK).actualMs)
        assertEquals(165 * minute, report(Period.WEEK).measuredMs)
    }

    @Test fun checkpointRestoreNeverBillsDowntimeAndOnlyWritesChangedDates() {
        rules = listOf(video, site)
        priorDays(120, 120, 120)
        observe(using = true)
        advance(15 * minute)
        observe(using = true)
        val saved = history.takeChanges()
        assertEquals(4, saved.size)
        assertTrue(history.takeChanges().isEmpty())
        for (record in saved.values) {
            val text = String(Base64.getDecoder().decode(record), Charsets.ISO_8859_1)
            assertFalse(text.contains(site.target))
            assertFalse(text.contains(video.target))
        }
        history = UsageHistory.restore(saved + mapOf("unrelated" to "", "1970-01-01" to "broken"))
        assertEquals(0L, report().savedMs)
        advance(5 * minute)
        elapsed = 200L // reboot
        observe(using = true)
        advance(3 * minute)
        observe()
        assertEquals(18 * minute, report().measuredMs)
        assertNull(report().savedMs)
        assertTrue(report().hasGaps)
        assertEquals(setOf(monday.toString()), history.takeChanges().keys)
    }

    @Test fun mixedSetsNeverBecomeBaselinesAndOlderDaysExpireAfterSevenDates() {
        priorDays(60, 60)
        observe()
        advance(12 * hour)
        rules = listOf(site)
        observe()
        advance(12 * hour)
        rules = listOf(video)
        observe()
        advance(hour)
        assertEquals(2, report().baselineDays)
        assertNull(report().savedMs)
        advance(23 * hour)
        observe()
        advance(hour)
        assertEquals(3, report().baselineDays)
        assertEquals(40 * minute, report().savedMs)
        observe(covered = false)
        advance(8 * day)
        observe()
        advance(hour)
        assertEquals(0, report().baselineDays)
        assertNull(report().savedMs)
    }

    @Test fun changingMinutesOrderLabelsAndShortsEnforcementKeepsTheSameSet() {
        rules = listOf(site, shorts, video)
        priorDays(120, 120, 120)
        rules = listOf(
            shorts.copy(kind = Kind.SHORTS_BAN, minutes = 0),
            video.copy(minutes = 5, label = "Updated", dailyMinutes = 25),
            site.copy(minutes = 60, hourlyEnabled = false, dailyMinutes = 30),
        )
        observe()
        advance(3 * hour)
        assertEquals(120 * minute, report().savedMs)
        rules = listOf(shorts.copy(kind = Kind.APP), video, site)
        observe()
        advance(hour)
        assertNull(report().savedMs)
        assertEquals(0, report().baselineDays)
        assertTrue(report().hasGaps)
    }

    @Test fun midnightSplitsForegroundAndCalendarNavigationStopsAtToday() {
        wall = Instant.parse("2024-12-31T23:59:30Z").toEpochMilli()
        observe(using = true)
        advance(3 * minute)
        assertEquals(30_000L, report(date = today.minusDays(1)).measuredMs)
        assertEquals(150_000L, report().measuredMs)
        assertFalse(report().hasGaps)
        assertEquals(3 * minute, report(Period.WEEK).measuredMs)
        assertEquals(LocalDate.of(2024, 12, 30), report(Period.WEEK).start)
        assertEquals(1, report(Period.MONTH).totalDays)
        assertEquals(29, report(Period.MONTH, LocalDate.of(2024, 2, 1)).totalDays)
        assertEquals(today, report(Period.WEEK, today.plusMonths(2)).end)
    }

    @Test fun clockJumpsAndZoneChangeRetainOnlyElapsedUsageAndInvalidateComparisons() {
        priorDays(120, 120, 120)
        observe(using = true)
        advance(5 * minute)
        wall += hour
        observe(using = true)
        assertEquals(5 * minute, report().measuredMs)
        assertTrue(report().hasGaps)
        assertNull(report().savedMs)
        wall -= minute
        advance(2 * minute)
        observe()
        assertEquals(7 * minute, report().measuredMs)
        advance(day)
        observe(using = true)
        zone = ZoneId.of("Asia/Kathmandu")
        advance(hour)
        observe()
        assertEquals(hour, report().measuredMs)
        assertTrue(report().hasGaps)
    }

    @Test fun repeatedHourKeepsBothVisitsWithoutSupplyingAnAmbiguousReference() {
        zone = ZoneId.of("America/New_York")
        wall = Instant.parse("2025-11-02T04:00:00Z").toEpochMilli()
        observe()
        advance(hour)
        observe(using = true)
        advance(2 * hour)
        observe()
        advance(22 * hour)
        observe()
        advance(hour)
        val repeated = report(date = today.minusDays(1))
        assertEquals(2 * hour, repeated.measuredMs)
        assertTrue(repeated.hasGaps)
        assertEquals(0, report().baselineDays)
    }
}
