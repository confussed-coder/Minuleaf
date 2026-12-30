// SPDX-License-Identifier: GPL-3.0-only
package app.hourleaf

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.app.KeyguardManager
import android.content.*
import android.media.AudioManager
import android.os.*
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityManager
import android.view.accessibility.AccessibilityWindowInfo
import app.hourleaf.core.*

/**
 * Main-thread event coalescing is independent of the deadline timer. A quiet
 * player may emit no events for the entire duration of the budget.
 */
class GuardService : AccessibilityService() {
    private val handler = Handler(Looper.getMainLooper())
    private val model get() = (application as Hourleaf).model
    private val power by lazy { getSystemService(PowerManager::class.java) }
    private val keyguard by lazy { getSystemService(KeyguardManager::class.java) }
    private val audio by lazy { getSystemService(AudioManager::class.java) }
    private val manager by lazy { getSystemService(AccessibilityManager::class.java) }
    private val shield by lazy { ShieldWindow(this, ::leaveTarget, ::goHome) }
    private var bound = false
    private var screenOff = false
    private var checkingControls = false
    private var pendingCheck = false
    private var launched: String? = null
    private var launchAt = 0L
    private var retry = 0
    private val check = Runnable {
        pendingCheck = false
        evaluate()
    }
    private val wake = Runnable { evaluate() }
    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_SCREEN_OFF -> {
                    // Settle now. The CPU may suspend before a posted check runs.
                    screenOff = true
                    model.observe(emptySet())
                    model.checkpoint()
                    launched = null
                    shield.dismiss()
                }
                Intent.ACTION_SCREEN_ON, Intent.ACTION_USER_PRESENT -> screenOff = false
                Intent.ACTION_TIMEZONE_CHANGED -> java.util.TimeZone.setDefault(null)
                Intent.ACTION_PACKAGE_REPLACED, Intent.ACTION_PACKAGE_ADDED,
                Intent.ACTION_PACKAGE_REMOVED -> model.refreshStatus()
            }
            requestCheck()
        }
    }

    override fun onServiceConnected() {
        if (!bound) {
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_SCREEN_OFF)
                addAction(Intent.ACTION_SCREEN_ON)
                addAction(Intent.ACTION_USER_PRESENT)
                addAction(Intent.ACTION_TIME_CHANGED)
                addAction(Intent.ACTION_TIMEZONE_CHANGED)
            }
            if (Build.VERSION.SDK_INT >= 33) registerReceiver(receiver, filter, RECEIVER_NOT_EXPORTED)
            else registerReceiver(receiver, filter)
            val packages = IntentFilter().apply {
                addAction(Intent.ACTION_PACKAGE_ADDED)
                addAction(Intent.ACTION_PACKAGE_REPLACED)
                addAction(Intent.ACTION_PACKAGE_REMOVED)
                addDataScheme("package")
            }
            if (Build.VERSION.SDK_INT >= 33) registerReceiver(receiver, packages, RECEIVER_NOT_EXPORTED)
            else registerReceiver(receiver, packages)
            bound = true
        }
        screenOff = !power.isInteractive
        model.bind(this)
        requestCheck()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (!bound || event == null || model.ledger.rules.isEmpty()) return
        val content = event.eventType == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED
        if (content) {
            val pkg = event.packageName?.toString()
            if (pkg != YT_PACKAGE && pkg !in BROWSERS) return
            if (model.ledger.rules.none { it.kind == Kind.SITE && pkg in BROWSERS ||
                it.target == pkg && (it.kind == Kind.SHORTS || it.kind == Kind.SHORTS_BAN) }) return
        }
        // Never allow a burst of content changes to postpone a pending check.
        if (!pendingCheck) {
            pendingCheck = true
            handler.postDelayed(check, if (content) 130 else 24)
        }
    }

    internal fun requestCheck() {
        handler.removeCallbacks(check)
        pendingCheck = true
        handler.post(check)
    }

    internal fun verifyConnection(): Boolean {
        val ok = bound && runCatching {
            manager.isEnabled && manager.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
                .any {
                    it.resolveInfo.serviceInfo.packageName == packageName &&
                        it.resolveInfo.serviceInfo.name == javaClass.name
                }
        }.getOrDefault(false)
        if (!ok && bound) disconnect()
        return ok
    }

    private fun usable(): Boolean {
        if (!bound || screenOff || !power.isInteractive || keyguard.isKeyguardLocked) return false
        return when (audio.mode) {
            AudioManager.MODE_IN_CALL, AudioManager.MODE_IN_COMMUNICATION, AudioManager.MODE_RINGTONE -> false
            else -> true
        }
    }

    /** null means the foreground could not yet be resolved, e.g. during a window transition. */
    @Suppress("DEPRECATION")
    private fun activeRules(): Set<String>? {
        checkingControls = false
        // Paused rules are still observed for statistics. HourEngine alone
        // decides whether to charge the budgets or show a blocking screen.
        if (!usable() || model.ledger.rules.isEmpty()) return emptySet()
        val windowsNow = windows
        try {
            val focus = windowsNow.firstOrNull { it.isFocused }
            if (focus != null && focus.type != AccessibilityWindowInfo.TYPE_APPLICATION) return emptySet()
            if (focus?.isInPictureInPictureMode == true) return emptySet()
            val root = if (focus == null) rootInActiveWindow else focus.root
            root ?: return null
            try {
                val pkg = root.packageName?.toString() ?: return null
                if (pkg in model.protected) return emptySet()
                val rules = model.ledger.rules
                val result = mutableSetOf<String>()
                val appRule = rules.firstOrNull { it.kind != Kind.SITE && it.target == pkg }
                if (appRule?.kind == Kind.APP) result.add(appRule.id)
                else if (appRule != null && pkg == YT_PACKAGE) {
                    checkingControls = true
                    if (!Detection.supportedYouTube(model.youtubeVersion)) return null
                    if (Detection.shorts(root, model.youtubeVersion)) result.add(appRule.id)
                }
                if (pkg in BROWSERS && rules.any { it.kind == Kind.SITE }) {
                    checkingControls = true
                    val host = Detection.site(root, pkg)
                    if (host == null && result.isEmpty()) return null
                    if (host != null) rules.filter { it.kind == Kind.SITE && Domains.matches(host, it.target) }
                        .forEach { result.add(it.id) }
                }
                return result
            } finally {
                if (Build.VERSION.SDK_INT < 33) root.recycle()
            }
        } finally {
            if (Build.VERSION.SDK_INT < 33) windowsNow.forEach { it.recycle() }
        }
    }

    private fun foreground(): Set<String>? = try {
        activeRules()
    } catch (_: RuntimeException) {
        // Nodes/windows may be invalidated while a permission dialog opens.
        null
    }

    private fun evaluate() {
        handler.removeCallbacks(wake)
        if (!bound || model.service !== this) return
        val paused = model.ledger.pauseUntil != 0L
        val first = foreground()
        var rule = model.observe(first.orEmpty(), covered = first != null)
        var recheck = paused && model.ledger.pauseUntil == 0L && first.isNullOrEmpty()
        if (rule != null) {
            if (!verifyConnection()) return
            val confirmed = foreground()
            val current = model.observe(confirmed.orEmpty(), covered = confirmed != null)
            rule = current?.takeIf { it == rule && usable() }
            if (rule == null) recheck = true
        }
        if (rule == null) {
            launched = null
            shield.dismiss()
        } else {
            block(rule)
        }
        val ledger = model.ledger
        val now = System.currentTimeMillis()
        val deadline = if (ledger.deadline > 0) (ledger.deadline - now).coerceAtLeast(1L) else Long.MAX_VALUE
        if (first != null) retry = 0
        val poll = when {
            !usable() -> if (power.isInteractive && !keyguard.isKeyguardLocked) 1500L else Long.MAX_VALUE
            recheck -> 80L
            first == null -> if (retry++ < 4) 180L else 1500L
            launched != null && !shield.visible -> 450L
            shield.visible -> 450L
            checkingControls -> 850L
            ledger.active.isNotEmpty() -> 2000L
            ledger.rules.isNotEmpty() -> 30_000L
            else -> Long.MAX_VALUE
        }
        val delay = minOf(deadline, poll)
        if (delay < Long.MAX_VALUE) handler.postDelayed(wake, delay)
    }

    private fun block(rule: Rule) {
        val daily = model.dailyBlocked()
        val until = model.blockUntil()
        if (rule.kind == Kind.APP && !shield.visible) {
            if (launched != rule.id) {
                launched = rule.id
                launchAt = SystemClock.uptimeMillis()
                val intent = Intent(this, BlockActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS)
                    .putExtra("rule", rule.id).putExtra("until", until).putExtra("daily", daily)
                if (runCatching { startActivity(intent) }.isSuccess) return
                launchAt = 0L
            }
            // Some OEMs silently reject background launches. Cover only the
            // still-confirmed target, never a later foreground app.
            if (SystemClock.uptimeMillis() - launchAt < 400L) return
        }
        if (!shield.show(rule, until, daily)) {
            if (rule.id in foreground().orEmpty() && usable()) performGlobalAction(GLOBAL_ACTION_HOME)
        }
    }

    private fun leaveTarget(rule: Rule) {
        if (!verifyConnection()) return
        val current = foreground()
        if (model.observe(current.orEmpty(), current != null) != rule) {
            requestCheck()
            return
        }
        // Keep the cover until a fresh scan confirms we actually left the
        // Shorts player/page. Don't send repeated Back actions to another app.
        performGlobalAction(GLOBAL_ACTION_BACK)
        handler.postDelayed({ if (bound) requestCheck() }, 220)
    }

    private fun goHome(rule: Rule) {
        if (!verifyConnection()) return
        val current = foreground()
        if (model.observe(current.orEmpty(), current != null) == rule) performGlobalAction(GLOBAL_ACTION_HOME)
        requestCheck()
    }

    override fun onInterrupt() { requestCheck() }

    private fun disconnect() {
        if (!bound) return
        bound = false
        handler.removeCallbacksAndMessages(null)
        pendingCheck = false
        launched = null
        shield.dismiss()
        model.unbind(this)
        runCatching { unregisterReceiver(receiver) }
    }

    override fun onUnbind(intent: Intent?): Boolean {
        disconnect()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        disconnect()
        super.onDestroy()
    }
}
