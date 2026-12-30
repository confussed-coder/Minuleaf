// SPDX-License-Identifier: GPL-3.0-only
package app.hourleaf.core

import java.time.Instant
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DailyLimitTest {
    private val minute = 60_000L
    private val hour = 60 * minute
    private val start = Instant.parse("2026-03-20T14:00:00Z").toEpochMilli()
    private val midnight = start + 10 * hour
    private var wall = start
    private var elapsed = 120_000L
    private var zone = ZoneId.of("UTC")
    private val now get() = ClockSample(wall, elapsed, zone)
    private var engine = HourEngine()
    private val video = Rule(Kind.APP, "example.video", "Видео", 40)
    private val daily = video.copy(hourlyEnabled = false, dailyMinutes = 15)
    private val both = video.copy(minutes = 10, dailyMinutes = 15)
    private val site = Rule(Kind.SITE, "reddit.com", "reddit.com", 20)
    private val shorts = Rule(Kind.SHORTS, "com.google.android.youtube", "Shorts", 10)

    private fun advance(duration: Long) {
        wall += duration
        elapsed += duration
    }

    private fun visible(vararg rules: Rule): Ledger =
        engine.tick(now, rules.mapTo(linkedSetOf()) { it.id })

    private fun dailySpent(rule: Rule = video) = engine.state.dailyUsed[rule.id] ?: 0L
    private fun hourSpent(rule: Rule = video) = engine.state.used[rule.id] ?: 0L

    private fun restart() {
        engine = HourEngine(decodeLedger(engine.state.encode()))
    }

    @Test fun v1FixtureKeepsHourUsageTargetsBanAndAbsolutePause() {
        // Frozen v1 bytes, independent of the current encoder. 2026-03-20 UTC,
        // hour ends at 15:00, pause ends at 14:35. Three different target kinds.
        val v1 = "AAAAAQAAAZ0LwqmAAAAAAAAAAZ0Lq8YgAAABnQurxiAAAAADAANBUFAADWV4YW1wbGUudmlkZW8ACtCS" +
            "0LjQtNC10L4AAAAoAAAAAAAW42AABFNJVEUACnJlZGRpdC5jb20ACnJlZGRpdC5jb20AAAAUAAAAAAAEk+AA" +
            "ClNIT1JUU19CQU4AGmNvbS5nb29nbGUuYW5kcm9pZC55b3V0dWJlAAZTaG9ydHMAAAAAAAAAAAAAAAA="
        val imported = decodeLedger(v1)
        assertEquals(3, imported.rules.size)
        assertEquals(video, imported.rules[0])
        assertEquals(site, imported.rules[1])
        assertEquals(Kind.SHORTS_BAN, imported.rules[2].kind)
        assertTrue(imported.rules.take(2).all { it.hourlyEnabled && it.dailyMinutes == null })
        assertEquals(start + 35 * minute, imported.pauseUntil)
        assertEquals(start + hour, imported.nextHour)
        assertTrue(imported.dailyUsed.isEmpty())
        advance(30 * minute)
        engine = HourEngine(imported)
        visible(video)
        restart()
        visible(video)
        advance(5 * minute)
        assertEquals(start + 50 * minute, visible(video).deadline)
        assertEquals(25 * minute, hourSpent())
        assertEquals(5 * minute, hourSpent(site))
        advance(15 * minute)
        visible(video)
        assertEquals(video, engine.blocked())
        assertFalse(engine.dailyBlocked())
        assertEquals(start + hour, engine.blockUntil())
        assertEquals(0L, dailySpent())
        visible(shorts)
        assertEquals(Kind.SHORTS_BAN, engine.blocked()?.kind)
    }

    @Test fun dailyOnlyWakesWithoutEventsAndSurvivesHourChangeRestartAndReentry() {
        val one = daily.copy(dailyMinutes = 1)
        engine.put(now, one)
        visible(one)
        advance(30_000L)
        visible()
        advance(hour)
        assertEquals(wall + 30_000L, visible(one).deadline)
        advance(30_000L)
        visible(one)
        assertEquals(one, engine.blocked())
        assertTrue(engine.dailyBlocked())
        assertEquals(midnight, engine.blockUntil())
        assertEquals(0L, hourSpent())
        restart()
        assertTrue(engine.state.active.isEmpty())
        advance(hour)
        visible(one)
        assertEquals(one, engine.blocked())
        assertEquals(minute, dailySpent())
        visible()
        advance(midnight - wall)
        visible(one)
        assertNull(engine.blocked())
        assertEquals(0L, engine.blockUntil())
        assertEquals(0L, dailySpent())
    }

    @Test fun earlierHourBlockFreezesDailyUntilHourResetThenDailyWins() {
        engine.put(now, both)
        assertEquals(start + 10 * minute, visible(both).deadline)
        advance(10 * minute)
        visible(both)
        assertEquals(both, engine.blocked())
        assertFalse(engine.dailyBlocked())
        assertEquals(start + hour, engine.blockUntil())
        // The covered app remains the foreground target behind the block UI.
        advance(50 * minute)
        assertEquals(wall + 5 * minute, visible(both).deadline)
        assertEquals(10 * minute, dailySpent())
        assertEquals(0L, hourSpent())
        assertNull(engine.blocked())
        advance(5 * minute)
        visible(both)
        assertTrue(engine.dailyBlocked())
        assertEquals(midnight, engine.blockUntil())
        advance(2 * minute)
        visible(both)
        assertEquals(5 * minute, hourSpent())
        assertEquals(15 * minute, dailySpent())
    }

    @Test fun simultaneousExhaustionUsesTheLaterReset() {
        val simultaneous = both.copy(dailyMinutes = 10)
        engine.put(now, simultaneous)
        visible(simultaneous)
        advance(10 * minute)
        visible(simultaneous)
        assertTrue(engine.dailyBlocked())
        assertEquals(midnight, engine.blockUntil())
        advance(50 * minute)
        visible(simultaneous)
        assertTrue(engine.dailyBlocked())
        assertEquals(0L, hourSpent())
        assertEquals(10 * minute, dailySpent())
    }

    @Test fun continuousViewingAcrossHourAndMidnightSplitsBothWindows() {
        advance(58 * minute)
        engine.put(now, both)
        visible(both)
        advance(5 * minute)
        visible()
        assertEquals(3 * minute, hourSpent())
        assertEquals(5 * minute, dailySpent())
        advance(midnight - wall - 2 * minute)
        assertEquals(midnight, visible(both).deadline)
        advance(5 * minute)
        visible(both)
        assertEquals(3 * minute, hourSpent())
        assertEquals(3 * minute, dailySpent())
        assertEquals(midnight + 24 * hour, engine.state.nextDay)
    }

    @Test fun pauseTemporarilyReleasesDailyBlockAndCrossesMidnight() {
        val short = daily.copy(dailyMinutes = 3)
        advance(midnight - wall - 10 * minute)
        engine.put(now, short)
        visible(short)
        advance(3 * minute)
        visible(short)
        assertTrue(engine.dailyBlocked())
        engine.pause(now, 2 * minute)
        assertNull(engine.blocked())
        assertFalse(engine.dailyBlocked())
        advance(2 * minute)
        visible(short)
        assertTrue(engine.dailyBlocked())
        engine.pause(now, 7 * minute)
        advance(5 * minute)
        visible(short)
        assertEquals(0L, dailySpent())
        assertEquals(wall + 2 * minute, engine.state.pauseUntil)
        advance(3 * minute)
        visible(short)
        assertEquals(minute, dailySpent())
        assertNull(engine.blocked())
    }

    @Test fun newlyEnabledBudgetStartsAtZeroAndTogglingOnlyPausesItsCounter() {
        engine.put(now, video)
        visible(video)
        advance(10 * minute)
        engine.put(now, video.copy(dailyMinutes = 20))
        assertEquals(0L, dailySpent())
        advance(5 * minute)
        engine.put(now, daily.copy(dailyMinutes = 20))
        assertEquals(5 * minute, dailySpent())
        assertEquals(15 * minute, hourSpent())
        advance(5 * minute)
        engine.put(now, video)
        assertEquals(10 * minute, dailySpent())
        assertEquals(15 * minute, hourSpent())
        advance(3 * minute)
        visible()
        restart()
        engine.put(now, video.copy(dailyMinutes = 20))
        assertEquals(18 * minute, hourSpent())
        assertEquals(10 * minute, dailySpent())
        assertEquals(wall + 10 * minute, visible(video).deadline)
    }

    @Test fun rebootPreservesActivePauseAndDailySpendingWithoutChargingDowntime() {
        engine.put(now, daily)
        visible(daily)
        advance(5 * minute)
        engine.pause(now, 10 * minute)
        restart()
        advance(7 * minute)
        elapsed = 100L
        assertEquals(wall + 3 * minute, visible(daily).pauseUntil)
        advance(5 * minute)
        visible(daily)
        assertEquals(7 * minute, dailySpent())
        assertEquals(wall + 8 * minute, engine.state.deadline)
        assertEquals(daily, engine.state.rules.single())
    }

    @Test fun editingPreservesDailyUseAndRemovingDeletesBothCounters() {
        engine.put(now, both)
        visible(both)
        advance(8 * minute)
        engine.put(now, both.copy(dailyMinutes = 5))
        assertTrue(engine.dailyBlocked())
        engine.put(now, both)
        assertNull(engine.blocked())
        assertEquals(8 * minute, dailySpent())
        assertEquals(8 * minute, hourSpent())
        engine.remove(now, both.id)
        assertTrue(engine.state.dailyUsed.isEmpty())
        assertTrue(engine.state.used.isEmpty())
        assertTrue(engine.state.rules.isEmpty())
    }

    @Test fun sitesAppsAndShortsHaveSeparateCountersAndTheBanHasNoBudget() {
        val web = site.copy(hourlyEnabled = false, dailyMinutes = 4)
        val clips = shorts.copy(hourlyEnabled = false, dailyMinutes = 5)
        listOf(web, clips, daily).forEach { engine.put(now, it) }
        visible(daily, web)
        advance(4 * minute)
        visible(daily, web)
        assertEquals(web, engine.blocked())
        visible(clips)
        advance(3 * minute)
        visible() // ordinary YouTube
        advance(20 * minute)
        visible(clips)
        advance(2 * minute)
        visible(clips)
        assertEquals(clips, engine.blocked())
        assertEquals(4 * minute, dailySpent(web))
        assertEquals(4 * minute, dailySpent(daily))
        assertEquals(5 * minute, dailySpent(clips))
        val ban = shorts.copy(kind = Kind.SHORTS_BAN, minutes = 0)
        engine.put(now, ban)
        visible(ban)
        assertEquals(ban, engine.blocked())
        assertFalse(engine.dailyBlocked())
        assertEquals(0L, dailySpent(ban))
        advance(midnight - wall)
        visible(ban)
        assertEquals(ban, engine.blocked())
    }

    @Test fun manualClockChangeUsesElapsedAndZoneChangeResetsOnlyAtANewDate() {
        engine.put(now, daily)
        visible(daily)
        advance(5 * minute)
        visible(daily)
        wall += 2 * hour
        advance(minute)
        visible()
        assertEquals(6 * minute, dailySpent())
        zone = ZoneId.of("Asia/Kathmandu")
        visible()
        assertEquals(midnight - 345 * minute, engine.state.nextDay)
        assertEquals(6 * minute, dailySpent())
        zone = ZoneId.of("Asia/Tokyo")
        visible()
        assertEquals(0L, dailySpent())
        assertEquals(midnight + 15 * hour, engine.state.nextDay)
    }

    @Test fun dailyCapIs24ElapsedHoursEvenOnLongDayAndResetsAtLocalMidnight() {
        val full = daily.copy(dailyMinutes = 1440)
        zone = ZoneId.of("America/New_York")
        wall = Instant.parse("2026-03-08T05:00:00Z").toEpochMilli()
        engine.put(now, full)
        assertEquals(wall + 23 * hour, visible(full).nextDay)
        advance(23 * hour)
        visible()
        assertEquals(0L, dailySpent())
        wall = Instant.parse("2026-11-01T04:00:00Z").toEpochMilli()
        assertEquals(wall + 25 * hour, visible(full).nextDay)
        assertEquals(wall + 24 * hour, engine.state.deadline)
        advance(24 * hour + 45 * minute)
        visible(full)
        assertEquals(full, engine.blocked())
        assertEquals(wall + 15 * minute, engine.blockUntil())
        advance(15 * minute)
        visible(full)
        assertEquals(0L, dailySpent())
    }

    @Test fun dailyBoundsAndAtLeastOneEnabledBudget() {
        assertTrue(runCatching { daily.copy(dailyMinutes = 0) }.isFailure)
        assertTrue(runCatching { daily.copy(dailyMinutes = 1441) }.isFailure)
        assertTrue(runCatching { engine.put(now, daily.copy(dailyMinutes = null)) }.isFailure)
    }
}
