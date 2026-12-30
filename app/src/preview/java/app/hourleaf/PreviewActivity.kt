// SPDX-License-Identifier: GPL-3.0-only
package app.hourleaf

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Surface
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import app.hourleaf.stats.Period
import app.hourleaf.stats.StatsReport
import app.hourleaf.ui.HourleafTheme
import app.hourleaf.ui.Paper
import app.hourleaf.ui.PrimaryNavigation
import app.hourleaf.ui.StatisticsContent
import java.time.LocalDate
import java.time.ZoneId

/** Emulator screenshot fixture. Only the separate -PstatisticsPreview APK includes this source. */
class PreviewActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        showExample(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        showExample(intent)
    }

    private fun showExample(request: Intent) {
        val language = if (request.getStringExtra("language") == "EN") Language.EN else Language.RU
        val appearance = if (request.getStringExtra("appearance") == "LIGHT") Appearance.LIGHT else Appearance.DARK
        val model = (application as Hourleaf).model
        model.selectLanguage(language)
        model.selectAppearance(appearance)
        val style = if (appearance == Appearance.DARK) SystemBarStyle.dark(Color.TRANSPARENT)
            else SystemBarStyle.light(Color.TRANSPARENT, 0x66000000)
        enableEdgeToEdge(style, style)

        val period = Period.entries.firstOrNull { it.name == request.getStringExtra("period") } ?: Period.DAY
        val state = request.getStringExtra("state") ?: "saved"
        val today = LocalDate.of(2026, 7, 1)
        val now = today.atTime(18, 50).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val report = example(period, state, today)
        setContent {
            key(language, appearance, period, state) {
                HourleafTheme {
                    Surface(color = Paper) {
                        Column(Modifier.fillMaxSize().safeDrawingPadding()) {
                            Box(Modifier.weight(1f).fillMaxWidth()) {
                                StatisticsContent(report, period, now)
                            }
                            PrimaryNavigation(1) {}
                        }
                    }
                }
            }
        }
    }

    /** Inject reports directly into the UI. No fixture data enters UsageHistory or the ledger. */
    private fun example(period: Period, state: String, today: LocalDate): StatsReport {
        val june = today.minusMonths(1)
        val (start, days, usedMinutes) = when (period) {
            Period.DAY -> Triple(today, 1, 75)
            Period.WEEK -> Triple(june, 7, 645)
            Period.MONTH -> Triple(june, 30, 2_850)
        }
        val end = start.plusDays(days - 1L)
        val usual = days * 120L * MINUTE
        val actual = when (state) {
            "zero" -> usual
            "more" -> usual + 15 * MINUTE
            else -> usedMinutes * MINUTE
        }
        if (state == "collecting") {
            val observed = minOf(days, 3)
            return StatsReport(
                start, end, measuredMs = observed * 75 * MINUTE,
                actualMs = null, usualMs = null, savedMs = null, totalDays = days,
                observedDays = observed, comparedDays = 0, baselineDays = 2, hasGaps = observed < days
            )
        }
        if (state == "gap") {
            // A partial day contributes to measured usage only. Longer periods
            // also contain one completely unobserved day.
            val compared = (days - 2).coerceAtLeast(0)
            val measured = compared * 90 * MINUTE + 23 * MINUTE
            val eligible = compared.takeIf { it > 0 }
            return StatsReport(
                start, end, measuredMs = measured, actualMs = eligible?.times(90 * MINUTE),
                usualMs = eligible?.times(120 * MINUTE), savedMs = eligible?.times(30 * MINUTE),
                totalDays = days, observedDays = compared + 1, comparedDays = compared,
                baselineDays = 3, hasGaps = true
            )
        }
        return StatsReport(
            start, end, measuredMs = actual, actualMs = actual, usualMs = usual, savedMs = usual - actual,
            totalDays = days, observedDays = days, comparedDays = days, baselineDays = 3, hasGaps = false
        )
    }

    private companion object {
        const val MINUTE = 60_000L
    }
}
