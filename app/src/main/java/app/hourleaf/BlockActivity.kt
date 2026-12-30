// SPDX-License-Identifier: GPL-3.0-only
package app.hourleaf

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.*
import app.hourleaf.core.Kind
import app.hourleaf.ui.BlockScreen
import app.hourleaf.ui.HourleafTheme
import kotlinx.coroutines.delay

/** A separate task lets ordinary players receive onPause. No overlay permission or media controls. */
class BlockActivity : ComponentActivity() {
    private val model get() = (application as Hourleaf).model

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        recreate()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val dark = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        enableEdgeToEdge(dark, dark)
        val id = intent.getStringExtra("rule")
        val end = intent.getLongExtra("until", 0L)
        val daily = intent.getBooleanExtra("daily", false)
        val rule = model.ledger.rules.firstOrNull { it.id == id && it.kind == Kind.APP }
        if (rule == null || !model.connected || end <= System.currentTimeMillis()) {
            finish()
            return
        }
        setContent {
            HourleafTheme {
                BackHandler { home() }
                LaunchedEffect(Unit) {
                    while (true) {
                        val state = model.ledger
                        val reached = if (daily) state.nextDay == end && rule.dailyReached(state.dailyUsed)
                            else state.nextHour == end && rule.hourlyReached(state.used)
                        if (!model.connected || state.pauseUntil != 0L || !reached ||
                            end <= System.currentTimeMillis() || rule !in state.rules) {
                            finish()
                            break
                        }
                        delay(250)
                    }
                }
                BlockScreen(rule, end, ::home, ::home, daily)
            }
        }
    }

    private fun home() {
        runCatching { startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        finishAndRemoveTask()
    }
}
