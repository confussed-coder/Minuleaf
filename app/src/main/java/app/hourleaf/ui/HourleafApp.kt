// SPDX-License-Identifier: GPL-3.0-only
package app.hourleaf.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.unit.dp
import app.hourleaf.AppModel
import app.hourleaf.R
import app.hourleaf.core.Kind
import app.hourleaf.core.Rule

private enum class Screen { WELCOME, ACCESS, STATUS, HOME, STATISTICS, SETTINGS, ADD, YOUTUBE, LIMIT, CUSTOM }
private val tabs = listOf(Screen.HOME, Screen.STATISTICS, Screen.SETTINGS)

@Composable
fun HourleafApp(model: AppModel) {
    var page by rememberSaveable { mutableStateOf(if (model.onboarded) Screen.HOME else Screen.WELCOME) }
    var pauseDialog by rememberSaveable { mutableStateOf(false) }
    var deleteDialog by rememberSaveable { mutableStateOf(false) }
    var siteTab by rememberSaveable { mutableStateOf(false) }
    var target by rememberSaveable { mutableStateOf("") }
    var title by rememberSaveable { mutableStateOf("") }
    var mode by rememberSaveable { mutableStateOf(Kind.APP) }
    var minutes by rememberSaveable { mutableIntStateOf(15) }
    var hourly by rememberSaveable { mutableStateOf(true) }
    var daily by rememberSaveable { mutableStateOf<Int?>(null) }
    val tabState = rememberSaveableStateHolder()
    val youtubeTitle = stringResource(R.string.brand_youtube)
    var returnToAdd by rememberSaveable { mutableStateOf(false) }
    val rules = model.ledger.rules
    val youtube = target == YOUTUBE && mode != Kind.SITE
    val selected = rules.firstOrNull { it.target == target && (it.kind == Kind.SITE) == (mode == Kind.SITE) }
    val displayName = when (mode) {
        Kind.SHORTS, Kind.SHORTS_BAN -> stringResource(R.string.brand_shorts)
        else -> title
    }

    fun openTarget(kind: Kind, id: String, name: String, fromAdd: Boolean) {
        val old = rules.firstOrNull { it.target == id && (it.kind == Kind.SITE) == (kind == Kind.SITE) }
        returnToAdd = fromAdd
        target = id
        title = if (kind != Kind.SITE && id == YOUTUBE) youtubeTitle else name
        mode = old?.kind ?: kind
        minutes = if (old == null || old.kind == Kind.SHORTS_BAN) 15 else old.minutes
        hourly = old?.hourlyEnabled ?: true
        daily = old?.dailyMinutes
        page = if (kind != Kind.SITE && id == YOUTUBE) Screen.YOUTUBE else Screen.LIMIT
    }

    fun home() {
        if (!model.onboarded) model.finishOnboarding()
        page = Screen.HOME
        target = ""
        title = ""
        pauseDialog = false
        deleteDialog = false
    }

    fun save() {
        model.put(if (mode == Kind.SHORTS_BAN) Rule(mode, target, displayName, 1)
            else Rule(mode, target, displayName, minutes, hourly, daily))
        home()
    }

    fun beginPause(duration: Long) {
        model.pause(duration)
        home()
    }

    fun back() {
        page = when (page) {
            Screen.STATUS -> if (model.onboarded) Screen.HOME else Screen.ACCESS
            Screen.ACCESS -> if (model.onboarded) Screen.STATUS else Screen.WELCOME
            Screen.ADD, Screen.STATISTICS, Screen.SETTINGS -> Screen.HOME
            Screen.YOUTUBE -> if (returnToAdd) Screen.ADD else Screen.HOME
            Screen.LIMIT -> when {
                youtube -> Screen.YOUTUBE
                returnToAdd -> Screen.ADD
                else -> Screen.HOME
            }
            Screen.CUSTOM -> {
                pauseDialog = true
                Screen.HOME
            }
            else -> page
        }
    }

    LaunchedEffect(page) {
        val needsIcons = when (page) {
            Screen.HOME -> rules.any { it.kind != Kind.SITE }
            Screen.LIMIT, Screen.YOUTUBE -> mode != Kind.SITE
            else -> false
        }
        if (page == Screen.ADD || (needsIcons && model.apps.isEmpty())) {
            model.loadApps()
        }
    }

    BackHandler(enabled = page != Screen.WELCOME && page != Screen.HOME) { back() }
    Surface(Modifier.fillMaxSize(), color = Paper, contentColor = Ink) {
        Box(
            Modifier.fillMaxSize().safeDrawingPadding().imePadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(Modifier.widthIn(max = 580.dp).fillMaxSize()) {
              Box(Modifier.weight(1f).fillMaxWidth()) {
                when (page) {
                    Screen.STATISTICS -> tabState.SaveableStateProvider("stats") { Statistics(model) }
                    Screen.SETTINGS -> Settings(model)
                    Screen.WELCOME -> Welcome { page = Screen.ACCESS }
                    Screen.ACCESS -> Access(
                        back = ::back, later = ::home,
                        settings = {
                            page = Screen.STATUS
                            model.openAccessibility()
                        }
                    )
                    Screen.STATUS -> Status(model, ::back, ::home) {
                        if (model.connected) model.openAccessibility() else page = Screen.ACCESS
                    }
                    Screen.HOME -> Home(
                        model = model,
                        add = {
                            siteTab = false
                            target = ""
                            page = Screen.ADD
                        },
                        edit = { openTarget(it.kind, it.target, it.label, false) },
                        pause = { pauseDialog = true },
                        status = { page = Screen.STATUS }
                    )
                    Screen.ADD -> AddLimit(
                        model = model, back = ::back, siteTab = siteTab, changeTab = { siteTab = it },
                        previousDomain = if (mode == Kind.SITE) target else "",
                        choose = { kind, id, label -> openTarget(kind, id, label, true) }
                    )
                    Screen.YOUTUBE -> YoutubeChoice(
                        model.apps, model.youtubeVersion, mode, selected, ::back, { mode = it },
                        next = { if (mode == Kind.SHORTS_BAN) save() else page = Screen.LIMIT },
                        remove = { deleteDialog = true }
                    )
                    Screen.LIMIT -> LimitEditor(
                        Rule(mode, target, displayName, minutes, hourly, daily), model.apps, selected != null, ::back,
                        { minutes = it }, ::save, { deleteDialog = true }, { hourly = it }, { daily = it }
                    )
                    Screen.CUSTOM -> CustomPause(model.now, ::back, ::beginPause)
                }
              }
              if (page in tabs) PrimaryNavigation(tabs.indexOf(page)) { page = tabs[it] }
            }
        }
    }
    if (pauseDialog && page == Screen.HOME) {
        PauseSheet(
            dismiss = { pauseDialog = false }, start = ::beginPause,
            custom = {
                pauseDialog = false
                page = Screen.CUSTOM
            }
        )
    }
    if (deleteDialog && selected != null) {
        val deleteTitle = stringResource(R.string.delete_title)
        val body = stringResource(R.string.delete_body, selected.label)
        val confirm = stringResource(R.string.delete_confirm)
        val cancel = stringResource(R.string.delete_cancel)
        AlertDialog(
            onDismissRequest = { deleteDialog = false },
            containerColor = CardSurface, titleContentColor = Ink, textContentColor = Muted,
            title = { Text(deleteTitle) },
            text = { Text(body) },
            confirmButton = {
                TextButton(onClick = { model.remove(selected.id); home() }) { Text(confirm, color = Brick) }
            },
            dismissButton = {
                TextButton(onClick = { deleteDialog = false }) { Text(cancel, color = Pine) }
            }
        )
    }
}
