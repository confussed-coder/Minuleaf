// SPDX-License-Identifier: GPL-3.0-only
package app.hourleaf.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import app.hourleaf.R
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.hourleaf.AppModel
import app.hourleaf.InstalledApp
import app.hourleaf.core.Detection
import app.hourleaf.core.Domains
import app.hourleaf.core.Kind
import app.hourleaf.core.Rule

@Composable
private fun Tabs(siteTab: Boolean, changeTab: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().background(Foam, Round).selectableGroup()) {
        listOf(stringResource(R.string.old_app), stringResource(R.string.old_site)).forEachIndexed { index, option ->
            val isSite = index == 1
            val selected = isSite == siteTab
            Box(
                Modifier.weight(if (isSite) .45f else .55f).heightIn(min = 50.dp)
                    .clip(Round).background(if (selected) Pine else Color.Transparent)
                    .selectable(selected, role = Role.Tab) { changeTab(isSite) }
                    .padding(horizontal = 4.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Copy(option, color = if (selected) OnPine else Ink, size = 17.sp, weight = FontWeight.Bold)
            }
        }
    }
}

@Composable
internal fun AddLimit(
    model: AppModel, back: () -> Unit, siteTab: Boolean, changeTab: (Boolean) -> Unit,
    previousDomain: String, choose: (Kind, String, String) -> Unit
) {
    val focus = LocalFocusManager.current
    // Neither the search text nor the raw URL belongs in saved instance state.
    var query by remember { mutableStateOf("") }
    var url by remember { mutableStateOf(previousDomain) }
    var submitted by remember { mutableStateOf(false) }
    val domain = remember(url) { Domains.normalize(url) }
    val apps = model.apps
    val filtered = remember(query, apps) {
        val term = query.trim()
        if (term.isEmpty()) apps else apps.filter {
            it.label.contains(term, ignoreCase = true) || it.pkg.contains(term, ignoreCase = true)
        }
    }
    fun submit() {
        submitted = true
        if (domain != null) {
            focus.clearFocus()
            choose(Kind.SITE, domain, domain)
        }
    }
    @Composable fun Header() {
        Top(stringResource(R.string.old_add), back)
        Gap(10.dp)
        Tabs(siteTab) {
            focus.clearFocus()
            changeTab(it)
        }
        Gap(22.dp)
    }
    if (siteTab) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).heightIn(min = maxHeight)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Header()
                    Headline(stringResource(R.string.old_website), 24.sp, align = TextAlign.Start)
                    Gap(16.dp)
                    OutlinedTextField(
                        url, {
                            url = it
                            submitted = false
                        },
                        modifier = Modifier.fillMaxWidth(), placeholder = { Text(stringResource(R.string.old_example)) },
                        shape = Round, singleLine = true,
                        leadingIcon = { Icon(Icons.Rounded.Public, null, tint = Pine) },
                        isError = submitted && domain == null,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done,
                            autoCorrectEnabled = false
                        ),
                        keyboardActions = KeyboardActions(onDone = { submit() })
                    )
                    Gap(7.dp)
                    when {
                        submitted && domain == null -> Copy(stringResource(R.string.old_domain_error),
                            color = Brick, size = 16.sp, align = TextAlign.Start)
                        domain != null -> Copy(stringResource(R.string.old_domain_hint, domain), size = 16.sp, align = TextAlign.Start)
                        else -> Copy(stringResource(R.string.old_include), size = 16.sp)
                    }
                    Gap(24.dp)
                    Note(stringResource(R.string.old_browser_note))
                    Gap(20.dp)
                }
                Primary(stringResource(R.string.old_choose_time), enabled = url.isNotBlank(), onClick = ::submit)
            }
        }
    } else {
        LazyColumn(
            Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)
        ) {
            item {
                Header()
                OutlinedTextField(
                    query, { query = it }, modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text(stringResource(R.string.old_search)) }, shape = Round,
                    singleLine = true,
                    leadingIcon = { Icon(Icons.Rounded.Search, null) },
                    trailingIcon = if (query.isBlank()) null else {
                        { IconButton(onClick = { query = "" }) { Icon(Icons.Rounded.Close, stringResource(R.string.old_clear)) } }
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
                    colors = OutlinedTextFieldDefaults.colors(
                        unfocusedContainerColor = if (LocalDark.current) CardSurface else Color(0xFFF0F4F1),
                        unfocusedBorderColor = Muted.copy(alpha = .7f)
                    )
                )
                Gap(22.dp)
            }
            if (filtered.isEmpty()) {
                item {
                    if (apps.isEmpty()) {
                        Note(stringResource(R.string.old_apps_empty))
                        Plain(stringResource(R.string.old_refresh)) { model.loadApps() }
                    } else Note(stringResource(R.string.old_no_results))
                }
            }
            itemsIndexed(filtered, key = { _, app -> app.pkg }) { i, app ->
                val edgeTop = if (i == 0) 18.dp else 0.dp
                val edgeBottom = if (i == filtered.lastIndex) 18.dp else 0.dp
                val shape = RoundedCornerShape(edgeTop, edgeTop, edgeBottom, edgeBottom)
                val existing = model.ledger.rules.any { it.kind != Kind.SITE && it.target == app.pkg }
                Column(Modifier.fillMaxWidth().clip(shape).background(CardSurface)) {
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 68.dp)
                            .clickable(role = Role.Button) {
                                focus.clearFocus()
                                choose(Kind.APP, app.pkg, app.label)
                            }.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        TargetIcon(Rule(Kind.APP, app.pkg, app.label, 15), listOf(app), 48.dp)
                        Column(Modifier.weight(1f)) {
                            Copy(app.label, color = Ink, size = 20.sp, align = TextAlign.Start,
                                weight = FontWeight.Bold)
                            if (existing) Copy(stringResource(R.string.old_edit), size = 14.sp, align = TextAlign.Start)
                        }
                        Chevron()
                    }
                    if (i < filtered.lastIndex) HorizontalDivider(Modifier.padding(horizontal = 14.dp),
                        color = Muted.copy(alpha = .2f))
                }
            }
            item {
                Gap()
                Copy(stringResource(R.string.old_excluded),
                    Modifier.fillMaxWidth(), size = 14.sp)
            }
        }
    }
}

@Composable
internal fun YoutubeChoice(
    apps: List<InstalledApp>, version: String, selected: Kind, existing: Rule?, back: () -> Unit,
    select: (Kind) -> Unit, next: () -> Unit, remove: () -> Unit
) {
    val youtubeName = stringResource(R.string.brand_youtube)
    Page(youtubeName, back, footer = {
        Primary(if (selected == Kind.SHORTS_BAN) stringResource(R.string.old_save) else stringResource(R.string.old_choose_time), onClick = next)
        if (existing != null) Plain(stringResource(R.string.old_remove), Brick, remove)
    }) {
        TargetIcon(Rule(Kind.APP, YOUTUBE, youtubeName, 15), apps, 112.dp)
        Gap(14.dp)
        Headline(stringResource(R.string.old_choose_target), 29.sp)
        Gap(22.dp)
        Column(Modifier.fillMaxWidth().selectableGroup(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            listOf(
                Kind.APP to stringResource(R.string.old_all_youtube),
                Kind.SHORTS to stringResource(R.string.old_shorts_limit),
                Kind.SHORTS_BAN to stringResource(R.string.old_ban)
            ).forEach { (kind, label) ->
                val on = kind == selected
                Surface(
                    Modifier.fillMaxWidth().then(if (on) Modifier.border(2.dp, Pine, Round) else Modifier),
                    color = if (on) Mint else CardSurface, shape = Round, shadowElevation = if (on) 0.dp else 2.dp
                ) {
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 68.dp)
                            .selectable(on, role = Role.RadioButton) { select(kind) }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        RadioButton(on, onClick = null,
                            colors = RadioButtonDefaults.colors(selectedColor = Pine, unselectedColor = Ink))
                        Copy(label, color = Ink, size = 19.sp, align = TextAlign.Start, weight = FontWeight.Bold)
                    }
                }
            }
        }
        Gap(18.dp)
        Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Check, null, Modifier.size(29.dp).background(Pine, CircleShape)
                .padding(3.dp), tint = if (LocalDark.current) OnLime else Lime)
            Copy(if (selected == Kind.APP) stringResource(R.string.old_includes_shorts)
                else stringResource(R.string.old_excludes_shorts), color = Ink, size = 17.sp, align = TextAlign.Start)
        }
        if (selected != Kind.APP) {
            Gap(10.dp)
            if (Detection.supportedYouTube(version)) {
                Copy(stringResource(R.string.old_experimental, version),
                    size = 14.sp)
            } else {
                val issue = if (version.isBlank()) stringResource(R.string.old_unknown_version)
                    else stringResource(R.string.old_unsupported, version)
                Copy(stringResource(R.string.old_not_blocking, issue), color = Brick, size = 15.sp)
            }
        }
        if (existing != null && existing.kind != selected) {
            Gap(8.dp)
            Note(stringResource(R.string.old_replace))
        }
    }
}
