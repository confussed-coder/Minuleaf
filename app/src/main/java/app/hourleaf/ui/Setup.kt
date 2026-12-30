// SPDX-License-Identifier: GPL-3.0-only
package app.hourleaf.ui

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import app.hourleaf.R
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.hourleaf.AppModel

@Composable
private fun Detail(icon: ImageVector, label: String) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(17.dp)) {
        Icon(icon, null, Modifier.size(31.dp), tint = Ink)
        Copy(label, color = Ink, size = 18.sp, align = TextAlign.Start, weight = FontWeight.SemiBold)
    }
}

@Composable
internal fun Welcome(start: () -> Unit) {
    Page(null, {}, footer = { Primary(stringResource(R.string.old_start), onClick = start) }) {
        Logo(Modifier.size(154.dp))
        Gap(6.dp)
        Headline(stringResource(R.string.app_name), 45.sp)
        Gap(26.dp)
        Headline(stringResource(R.string.old_tagline), 25.sp)
        Gap(10.dp)
        Copy(stringResource(R.string.old_choose), color = Ink, size = 19.sp)
        Gap(22.dp)
        Column(Modifier.fillMaxWidth().background(Mint, Round).padding(10.dp)) {
            Detail(Icons.Rounded.AccessTime, stringResource(R.string.old_intro_hour))
            Detail(Icons.Rounded.Refresh, stringResource(R.string.old_intro_daily))
            Detail(Icons.Rounded.Pause, stringResource(R.string.old_anytime))
        }
    }
}

@Composable
internal fun Access(back: () -> Unit, later: () -> Unit, settings: () -> Unit) {
    Page(stringResource(R.string.old_access), back, footer = {
        Primary(stringResource(R.string.old_open_settings), onClick = settings)
        Plain(stringResource(R.string.old_later), onClick = later)
    }) {
        Box(Modifier.size(126.dp).background(Foam, CircleShape), contentAlignment = Alignment.Center) {
            Icon(Icons.Outlined.Shield, null, Modifier.size(105.dp), tint = Pine)
            Icon(Icons.Rounded.Eco, null, Modifier.size(46.dp), tint = Pine)
        }
        Gap(12.dp)
        Headline(stringResource(R.string.old_disclosure),
            22.sp, align = TextAlign.Start)
        Gap(8.dp)
        Detail(Icons.Rounded.Smartphone, stringResource(R.string.old_active_app))
        Detail(Icons.Rounded.Public, stringResource(R.string.old_address))
        Detail(Icons.Rounded.SmartDisplay, stringResource(R.string.old_player))
        Gap(8.dp)
        Copy(stringResource(R.string.old_actions),
            color = Ink, size = 16.sp, align = TextAlign.Start)
        Gap(10.dp)
        Copy(stringResource(R.string.old_privacy),
            size = 15.sp, align = TextAlign.Start)
    }
}

@Composable
private fun CheckItem(label: String, detail: String, ok: Boolean = false, go: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 60.dp).clickable(role = Role.Button, onClick = go)
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (ok) {
            Icon(Icons.Rounded.Check, null, Modifier.size(31.dp).background(Lime, CircleShape)
                .padding(3.dp), tint = OnLime)
        } else {
            Icon(Icons.Outlined.Info, null, Modifier.size(31.dp), tint = if (LocalDark.current) Color(0xFFFFBD80) else Color(0xFFA55E00))
        }
        Column(Modifier.weight(1f)) {
            Copy(label, color = Ink, size = 18.sp, weight = FontWeight.Bold, align = TextAlign.Start)
            if (detail.isNotBlank()) {
                Gap(2.dp)
                Copy(detail, size = 14.sp, align = TextAlign.Start)
            }
        }
        Chevron()
    }
}

@Composable
internal fun Status(model: AppModel, back: () -> Unit, home: () -> Unit, access: () -> Unit) {
    Page(stringResource(R.string.old_status), back, footer = { Primary(stringResource(R.string.old_my_limits), onClick = home) }) {
        val active = model.connected
        Column(
            Modifier.fillMaxWidth().background(Deep, RoundedCornerShape(22.dp)).padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            LeafClock(Modifier.size(90.dp))
            Gap(10.dp)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(16.dp).background(if (active) Lime else Color(0xFFFFBD80), CircleShape))
                Spacer(Modifier.width(10.dp))
                Headline(if (active) stringResource(R.string.old_service_on) else stringResource(R.string.old_service_off), 23.sp, Color.White)
            }
            Gap(5.dp)
            Copy(stringResource(R.string.old_device, Build.MODEL, Build.VERSION.RELEASE), color = Color.White, size = 16.sp)
        }
        Gap()
        WhiteCard {
            Column {
                CheckItem(stringResource(R.string.old_accessibility),
                    if (active) stringResource(R.string.old_manage) else stringResource(R.string.old_turn_on),
                    active, access)
                HorizontalDivider(Modifier.padding(horizontal = 14.dp), color = Muted.copy(alpha = .22f))
                CheckItem(stringResource(R.string.old_autostart), model.autostart, go = { model.openAutostart() })
                HorizontalDivider(Modifier.padding(horizontal = 14.dp), color = Muted.copy(alpha = .22f))
                CheckItem(stringResource(R.string.old_battery), model.battery, go = { model.openBattery() })
            }
        }
        if (model.diagnostic.isNotBlank()) {
            Gap(14.dp)
            Note(model.diagnostic)
        }
    }
}
