// SPDX-License-Identifier: GPL-3.0-only
package app.hourleaf

import android.app.Application
import android.app.ActivityManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.content.res.Configuration
import android.os.Build
import android.os.PowerManager
import android.os.SystemClock
import android.provider.Settings
import android.telecom.TelecomManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.*
import androidx.core.content.edit
import androidx.core.graphics.drawable.toBitmap
import androidx.core.net.toUri
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import app.hourleaf.core.*
import app.hourleaf.ui.HourleafApp
import app.hourleaf.ui.HourleafTheme
import app.hourleaf.ui.LocalDark
import app.hourleaf.stats.Period
import app.hourleaf.stats.StatsReport
import app.hourleaf.stats.UsageHistory
import kotlinx.coroutines.*
import java.text.Collator
import java.time.ZoneId
import java.time.LocalDate
import java.util.Locale

class Hourleaf : Application() {
    val model by lazy { AppModel(this) }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: android.os.Bundle?) {
        super.onCreate(savedInstanceState)
        val model = (application as Hourleaf).model
        val style = SystemBarStyle.light(android.graphics.Color.TRANSPARENT, 0x66000000)
        enableEdgeToEdge(style, style)
        setContent {
            HourleafTheme {
                val dark = LocalDark.current
                SideEffect {
                    WindowCompat.getInsetsController(window, window.decorView).apply {
                        isAppearanceLightStatusBars = !dark
                        isAppearanceLightNavigationBars = !dark
                    }
                }
                HourleafApp(model)
            }
        }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.RESUMED) {
                model.refreshStatus()
                while (isActive) {
                    model.refreshTime()
                    delay(500)
                }
            }
        }
    }
}

data class InstalledApp(val pkg: String, val label: String, val icon: Bitmap)

internal const val YT_PACKAGE = "com.google.android.youtube"
internal val BROWSERS = setOf("com.android.chrome", "com.brave.browser")
internal fun sample() = ClockSample(System.currentTimeMillis(), SystemClock.elapsedRealtime(), ZoneId.systemDefault())

/** All mutations, including service callbacks, run on the application main thread. */
class AppModel(private val app: Application) {
    private val prefs = app.getSharedPreferences("limits", Context.MODE_PRIVATE)
    private val metrics = app.getSharedPreferences("statistics", Context.MODE_PRIVATE)
    private val history = UsageHistory.restore(metrics.all.mapNotNull { (k, v) ->
        (v as? String)?.let { k to it }
    }.toMap())
    private var lastCheckpoint = 0L
    private val engine = HourEngine(decodeLedger(prefs.getString("ledger", null).orEmpty()))
    private val background = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val pm = app.packageManager
    // The old release had a Russian-only interface. A stored choice always wins.
    private val existing = prefs.contains("onboarded") || prefs.contains("ledger") ||
        runCatching { pm.getPackageInfo(app.packageName, 0).let { it.lastUpdateTime > it.firstInstallTime } }
            .getOrDefault(false)
    var language by mutableStateOf(languageForInstall(prefs.getString("language", null), existing))
        private set
    var appearance by mutableStateOf(Appearance.entries.firstOrNull {
        it.name.equals(prefs.getString("appearance", null), ignoreCase = true)
    } ?: Appearance.SYSTEM)
        private set
    init {
        if (!prefs.contains("language")) prefs.edit { putString("language", language.name) }
    }

    fun selectLanguage(choice: Language) {
        if (language == choice) return
        language = choice
        prefs.edit { putString("language", choice.name) }
        refreshStatus()
        if (apps.isNotEmpty()) loadApps()
    }

    fun selectAppearance(choice: Appearance) {
        appearance = choice
        prefs.edit { putString("appearance", choice.name) }
    }

    private fun localizedContext(): Context {
        val config = Configuration(app.resources.configuration)
        config.setLocale(Locale(language.resolve(config.locales[0].language)))
        return app.createConfigurationContext(config)
    }

    fun report(period: Period, date: LocalDate): StatsReport = history.report(period, date, sample())
    internal fun dailyBlocked() = engine.dailyBlocked()
    internal fun blockUntil() = engine.blockUntil()
    private var scan: Job? = null
    private var lastSave = 0L
    private var saved = engine.state
    internal var service: GuardService? = null
        private set
    var ledger by mutableStateOf(engine.tick(sample(), emptySet()))
        private set
    var now by mutableLongStateOf(System.currentTimeMillis())
        private set
    var connected by mutableStateOf(false)
        private set
    var onboarded by mutableStateOf(prefs.getBoolean("onboarded", false))
        private set
    var apps by mutableStateOf(emptyList<InstalledApp>())
        private set
    var diagnostic by mutableStateOf("")
        private set
    var battery by mutableStateOf("")
        private set
    private val xiaomi = listOf(Build.MANUFACTURER, Build.BRAND).any {
        it.lowercase(Locale.ROOT) in setOf("xiaomi", "poco", "redmi")
    }
    var autostart by mutableStateOf("")
        private set
    internal var youtubeVersion = ""
        private set
    internal var protected = essentialPackages()
        private set

    private fun essentialPackages(): Set<String> = buildSet {
        addAll(listOf(
            app.packageName, "android", "com.android.systemui", "com.android.settings",
            "com.android.phone", "com.android.incallui", "com.android.emergency",
            "com.android.contacts", "com.android.dialer", "com.google.android.dialer",
            "com.google.android.apps.safetyhub", "com.google.android.permissioncontroller",
            "com.android.permissioncontroller", "com.android.packageinstaller",
            "com.google.android.packageinstaller", "com.miui.packageinstaller",
            "com.miui.securitycenter", "com.miui.home", "com.miui.securitycore",
            "com.samsung.android.dialer", "com.samsung.android.incallui", "com.samsung.android.app.telephonyui"
        ))
        listOf(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),
            Intent(Intent.ACTION_DIAL), Intent(Settings.ACTION_SETTINGS)
        ).forEach { intent ->
            pm.queryIntentActivities(intent, PackageManager.MATCH_ALL).forEach { add(it.activityInfo.packageName) }
        }
        runCatching { app.getSystemService(TelecomManager::class.java)?.defaultDialerPackage }
            .getOrNull()?.let { add(it) }
    }

    internal fun refreshStatus() {
        val resources = localizedContext().resources
        autostart = resources.getString(if (xiaomi) R.string.startup_xiaomi else R.string.startup_other)
        protected = essentialPackages()
        youtubeVersion = runCatching { pm.getPackageInfo(YT_PACKAGE, 0).versionName }.getOrNull().orEmpty()
        val excluded = app.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(app.packageName)
        val restricted = Build.VERSION.SDK_INT >= 28 && app.getSystemService(ActivityManager::class.java).isBackgroundRestricted
        battery = resources.getString(when {
            restricted -> R.string.battery_restricted
            excluded -> R.string.battery_excluded
            else -> R.string.battery_normal
        })
        val yt = when {
            youtubeVersion.isEmpty() -> resources.getString(R.string.youtube_missing)
            Detection.supportedYouTube(youtubeVersion) -> resources.getString(R.string.youtube_experimental, youtubeVersion)
            else -> resources.getString(R.string.youtube_unsupported, youtubeVersion)
        }
        diagnostic = resources.getString(R.string.diagnostic_summary, yt)
        service?.verifyConnection()
    }

    fun finishOnboarding() {
        onboarded = true
        prefs.edit { putBoolean("onboarded", true) }
    }

    fun loadApps() {
        if (scan?.isActive == true) return
        val excluded = protected
        val locale = localizedContext().resources.configuration.locales[0]
        scan = background.launch {
            apps = withContext(Dispatchers.IO) {
                val byName = Collator.getInstance(locale)
                pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
                    .distinctBy { it.activityInfo.packageName }
                    .filter { it.activityInfo.packageName !in excluded && it.activityInfo.enabled }
                    .mapNotNull { item ->
                        runCatching {
                            val pkg = item.activityInfo.packageName
                            val label = item.loadLabel(pm).toString().trim().ifBlank { pkg }
                            val icon = item.loadIcon(pm).toBitmap(144, 144, Bitmap.Config.ARGB_8888)
                            InstalledApp(pkg, label, icon)
                        }.getOrNull()
                    }.sortedWith { a, b -> byName.compare(a.label, b.label) }
            }
        }
    }

    internal fun bind(guard: GuardService) {
        service = guard
        connected = true
        refreshStatus()
    }

    internal fun unbind(guard: GuardService) {
        if (service != guard) return
        service = null
        connected = false
        observe(emptySet(), covered = false)
        checkpoint()
    }

    internal fun refreshTime() {
        now = System.currentTimeMillis()
        // A UI clock update is not an accessibility observation.
        if (service == null || ledger.active.isEmpty()) update(engine.tick(sample(), emptySet()))
    }

    internal fun observe(ids: Set<String>, covered: Boolean = connected): Rule? {
        val clock = sample()
        now = clock.wall
        val previous = ledger
        val next = engine.tick(clock, ids)
        val blocked = engine.blocked()
        history.observe(clock, next.rules, ids, covered, blocked != null)
        if (previous.active != next.active || clock.elapsed - lastCheckpoint >= 15_000L ||
            previous.nextDay != next.nextDay || previous.pauseUntil != next.pauseUntil ||
            (blocked != null && previous != next)) checkpoint()
        update(next)
        return blocked
    }

    internal fun checkpoint() {
        val changes = history.takeChanges()
        if (changes.isNotEmpty()) metrics.edit {
            changes.forEach { (key, value) -> putString(key, value) }
        }
        lastCheckpoint = SystemClock.elapsedRealtime()
    }

    private fun update(next: Ledger, force: Boolean = false) {
        ledger = next
        // Flush immediately on entry/exit, expiry and configuration changes.
        // A continuous session needs only a small periodic checkpoint.
        val elapsed = SystemClock.elapsedRealtime()
        if (force || next.nextHour != saved.nextHour || next.nextDay != saved.nextDay ||
            next.pauseUntil != saved.pauseUntil ||
            next.active != saved.active || (next.deadline == 0L) != (saved.deadline == 0L) ||
            ((next.used != saved.used || next.dailyUsed != saved.dailyUsed) &&
                (elapsed - lastSave >= 2000L || engine.blocked() != null))) {
            prefs.edit { putString("ledger", next.encode()) }
            saved = next
            lastSave = elapsed
        }
    }

    fun put(rule: Rule) {
        if (rule.kind != Kind.SITE && rule.target in protected) return
        changeTargets { engine.put(it, rule) }
    }

    fun remove(id: String) {
        changeTargets { engine.remove(it, id) }
    }

    private fun changeTargets(edit: (ClockSample) -> Ledger) {
        val at = sample()
        val next = edit(at)
        history.observe(at, next.rules, emptySet(), connected, false)
        checkpoint()
        update(next, true)
        service?.requestCheck()
    }

    fun pause(durationMs: Long) {
        update(engine.pause(sample(), durationMs), true)
        service?.requestCheck()
    }

    private fun details() = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, ("package:" + app.packageName).toUri())
    fun openAccessibility() = launchSettings(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
    fun openBattery() = launchSettings(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS), details())
    fun openAutostart() {
        if (xiaomi) {
            launchSettings(Intent().setComponent(ComponentName("com.miui.securitycenter",
                "com.miui.permcenter.autostart.AutoStartManagementActivity")), details())
        } else launchSettings(details())
    }

    private fun launchSettings(vararg choices: Intent) {
        for (intent in choices.asList() + Intent(Settings.ACTION_SETTINGS)) {
            if (runCatching { app.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess) return
        }
        Toast.makeText(app, localizedContext().getString(R.string.manual_settings), Toast.LENGTH_LONG).show()
    }
}
