// SPDX-License-Identifier: GPL-3.0-only
package app.hourleaf.core

import java.time.Instant
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HourEngineTest {
    private val minute = 60_000L
    private val start = Instant.parse("2026-03-20T14:00:00Z").toEpochMilli()
    private var wall = start
    private var elapsed = 500_000L
    private var zone = ZoneId.of("UTC")
    private val now get() = ClockSample(wall, elapsed, zone)
    private var engine = HourEngine()
    private val app = Rule(Kind.APP, "example.video", "Video", 40)
    private val shorts = Rule(Kind.SHORTS, "com.google.android.youtube", "Shorts", 10)

    private fun advance(ms: Long) {
        wall += ms
        elapsed += ms
    }

    private fun visible(vararg rules: Rule): Ledger =
        engine.tick(now, rules.mapTo(linkedSetOf()) { it.id })

    private fun spent(rule: Rule = app): Long = engine.state.used[rule.id] ?: 0L

    private fun restart() {
        engine = HourEngine(decodeLedger(engine.state.encode()))
    }

    @Test fun visitsAccumulateAndTheDeadlineAloneInterruptsContinuousViewing() {
        engine.put(now, app)
        assertEquals(start + 40 * minute, visible(app).deadline)
        advance(20 * minute)
        visible()
        assertEquals(20 * minute, spent())
        advance(10 * minute)
        val wake = visible(app).deadline
        assertEquals(start + 50 * minute, wake)
        // No intermediate event is needed. The service wakes at this deadline.
        advance(wake - wall)
        visible(app)
        assertEquals(app, engine.blocked())
        assertEquals(40 * minute, spent())
        visible()
        advance(5 * minute)
        assertEquals(start + 60 * minute, visible(app).deadline)
        assertEquals(app, engine.blocked())
        advance(5 * minute)
        visible(app)
        assertNull(engine.blocked())
        assertEquals(0L, spent())
    }

    @Test fun uninterruptedSessionSplitsAtHourEvenIfWakeIsLate() {
        advance(58 * minute)
        engine.put(now, app)
        val split = visible(app).deadline
        assertEquals(start + 60 * minute, split)
        val onTime = HourEngine(engine.state)
        onTime.tick(now, setOf(app.id))
        advance(2 * minute - 1)
        onTime.tick(now, setOf(app.id))
        assertEquals(2 * minute - 1, onTime.state.used[app.id])
        advance(1)
        onTime.tick(now, setOf(app.id))
        assertTrue(onTime.state.used.isEmpty())
        advance(3 * minute)
        onTime.tick(now, setOf(app.id))
        visible(app)
        assertEquals(3 * minute, spent())
        assertEquals(onTime.state, engine.state)
    }

    @Test fun lockOtherAppsAndPermissionLossAllCloseTheSession() {
        engine.put(now, app)
        visible(app)
        advance(7_500L)
        visible()
        advance(12 * minute)
        engine.tick(now, setOf("app:unselected"))
        assertTrue(engine.state.active.isEmpty())
        advance(8 * minute)
        visible(app)
        assertEquals(7_500L, spent())
        advance(3_200L)
        visible()
        advance(22 * minute)
        visible(app)
        assertEquals(10_700L, spent())
        assertNull(engine.blocked())
    }

    @Test fun exhaustedPauseExpiresWhileStillWatchingAndSurvivesHourChange() {
        engine.put(now, app)
        advance(10 * minute)
        visible(app)
        advance(40 * minute)
        val pause = engine.pause(now, 5 * minute)
        assertNull(engine.blocked())
        assertEquals(start + 55 * minute, pause.deadline)
        advance(5 * minute)
        visible(app)
        assertEquals(app, engine.blocked())
        assertEquals(40 * minute, spent())
        engine.pause(now, 7 * minute)
        advance(5 * minute)
        assertEquals(start + 62 * minute, visible(app).deadline)
        assertEquals(0L, spent())
        advance(3 * minute)
        visible(app)
        assertNull(engine.blocked())
        assertEquals(minute, spent())
    }

    @Test fun pauseDoesNotChargeAndCanEndEarly() {
        engine.put(now, app)
        visible(app)
        advance(5 * minute)
        engine.pause(now, 20 * minute)
        advance(3 * minute)
        assertEquals(wall + 35 * minute, engine.pause(now, 0).deadline)
        advance(2 * minute)
        visible(app)
        assertEquals(7 * minute, spent())
    }

    @Test fun oneMinuteLimitAndRestartDuringBlock() {
        val one = app.copy(minutes = 1)
        engine.put(now, one)
        visible(one)
        advance(minute - 1)
        assertEquals(wall + 1, visible(one).deadline)
        assertNull(engine.blocked())
        advance(1)
        visible(one)
        assertEquals(one, engine.blocked())
        restart()
        assertTrue(engine.state.active.isEmpty())
        advance(4 * minute)
        visible(one)
        assertEquals(one, engine.blocked())
        assertEquals(minute, spent())
    }

    @Test fun sixtyMinutesNeverBlocksEvenWithClockCorrections() {
        val allHour = app.copy(minutes = 60)
        engine.put(now, allHour)
        assertEquals(start + 60 * minute, visible(allHour).deadline)
        advance(59 * minute)
        visible(allHour)
        wall -= minute
        advance(minute)
        visible(allHour)
        assertEquals(60 * minute, spent())
        assertNull(engine.blocked())
        advance(minute)
        visible(allHour)
        assertEquals(0L, spent())
    }

    @Test fun budgetChangesKeepSpentTimeAndDeleteRemovesIt() {
        engine.put(now, app)
        visible(app)
        advance(15 * minute)
        val reduced = app.copy(minutes = 10)
        engine.put(now, reduced)
        assertEquals(reduced, engine.blocked())
        advance(2 * minute)
        engine.put(now, app)
        assertEquals(15 * minute, spent())
        assertEquals(wall + 25 * minute, engine.state.deadline)
        assertNull(engine.blocked())
        engine.remove(now, app.id)
        assertTrue(engine.state.rules.isEmpty())
        assertTrue(engine.state.active.isEmpty())
        assertEquals(0L, spent())
        assertEquals(0L, engine.state.deadline)
    }

    @Test fun rebootKeepsPauseAndSpentBudgetWithoutChargingDowntime() {
        engine.put(now, app)
        visible(app)
        advance(5 * minute)
        engine.pause(now, 8 * minute)
        restart()
        advance(6 * minute)
        elapsed = 500L
        assertEquals(start + 13 * minute, visible(app).pauseUntil)
        assertEquals(5 * minute, spent())
        advance(3 * minute)
        visible(app)
        assertEquals(6 * minute, spent())
        restart()
        advance(15 * minute)
        visible(app)
        assertEquals(6 * minute, spent())
        restart()
        advance(35 * minute)
        visible(app)
        assertEquals(0L, spent())
    }

    @Test fun shortsAndRegularVideosAreIndependentAndBanDoesNotExpire() {
        engine.put(now, shorts)
        repeat(2) {
            visible()
            advance(10 * minute)
            visible(shorts)
            advance(5 * minute)
        }
        visible(shorts)
        assertEquals(10 * minute, spent(shorts))
        assertEquals(shorts, engine.blocked())
        visible()
        assertNull(engine.blocked())
        val ban = shorts.copy(kind = Kind.SHORTS_BAN, minutes = 0)
        engine.put(now, ban)
        assertEquals(listOf(ban), engine.state.rules)
        visible(ban)
        assertEquals(ban, engine.blocked())
        advance(31 * minute)
        visible(ban)
        assertEquals(ban, engine.blocked())
        engine.pause(now, minute)
        assertNull(engine.blocked())
        advance(minute)
        visible(ban)
        assertEquals(ban, engine.blocked())
        visible()
        assertNull(engine.blocked())
        val whole = shorts.copy(kind = Kind.APP, label = "YouTube")
        engine.put(now, whole)
        assertEquals(listOf(whole), engine.state.rules)
        visible(whole)
        assertNull(engine.blocked())
    }

    @Test fun browserAndSiteHaveIndependentBudgetsAndEarliestWakeWins() {
        val browser = app.copy(target = "com.android.chrome")
        val site = Rule(Kind.SITE, "reddit.com", "reddit.com", 5)
        engine.put(now, browser)
        engine.put(now, site)
        assertEquals(wall + 5 * minute, visible(browser, site).deadline)
        advance(5 * minute)
        visible(browser, site)
        assertEquals(site, engine.blocked())
        visible(browser)
        assertNull(engine.blocked())
        advance(10 * minute)
        visible(browser)
        assertEquals(15 * minute, spent(browser))
        assertEquals(5 * minute, spent(site))
        visible(browser, site)
        assertEquals(site, engine.blocked())
    }

    @Test fun repeatedLocalHourIsANewBudget() {
        // Both instants show 01:xx in New York, in distinct offsets.
        zone = ZoneId.of("America/New_York")
        wall = Instant.parse("2025-11-02T05:30:00Z").toEpochMilli()
        engine.put(now, app)
        assertEquals(wall + 30 * minute, visible(app).deadline)
        advance(20 * minute)
        visible(app)
        assertEquals(20 * minute, spent())
        advance(12 * minute)
        visible(app)
        assertEquals(2 * minute, spent())
        assertEquals(wall + 58 * minute, engine.state.nextHour)
    }

    @Test fun zoneChangeUsesNewLocalHourAndPauseDurationUsesElapsedClock() {
        engine.put(now, app)
        visible(app)
        advance(5 * minute)
        engine.pause(now, 5 * minute)
        advance(minute)
        wall += 2 * minute
        assertEquals(wall + 4 * minute, visible(app).pauseUntil)
        assertEquals(5 * minute, spent())
        zone = ZoneId.of("Asia/Kathmandu")
        visible(app)
        // At 14:08 UTC, Kathmandu shows 19:53.
        assertEquals(wall + 7 * minute, engine.state.nextHour)
        assertEquals(0L, spent())
        advance(5 * minute)
        visible(app)
        assertEquals(minute, spent())
    }

    @Test fun serializationOmitsLiveForegroundAndRejectsBadData() {
        val local = app.copy(label = "Приложение")
        engine.put(now, local)
        visible(local)
        advance(400L)
        visible(local)
        val encoded = engine.state.encode()
        assertEquals(engine.state.copy(active = emptySet()), decodeLedger(encoded))
        assertEquals(Ledger(), decodeLedger("%%%"))
        assertEquals(Ledger(), decodeLedger(encoded.dropLast(5)))
    }

    @Test fun invalidLimitsAreRejected() {
        assertTrue(runCatching { app.copy(minutes = 0) }.isFailure)
        assertTrue(runCatching { app.copy(minutes = 61) }.isFailure)
        assertTrue(runCatching { engine.pause(now, -1) }.isFailure)
    }
}
