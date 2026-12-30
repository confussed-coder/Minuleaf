// SPDX-License-Identifier: GPL-3.0-only
package app.hourleaf.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.hourleaf.InstalledApp
import app.hourleaf.R
import app.hourleaf.core.Kind
import app.hourleaf.core.Rule
import java.time.Instant
import java.time.ZoneId

internal val OnLime = Color(0xFF103C2D)
internal val Ink: Color @Composable get() = if (LocalDark.current) Color(0xFFF9F7F1) else OnLime
internal val Pine: Color @Composable get() = if (LocalDark.current) Lime else Color(0xFF005638)
internal val OnPine: Color @Composable get() = if (LocalDark.current) OnLime else Color.White
internal val Deep: Color @Composable get() = if (LocalDark.current) Color(0xFF005536) else Color(0xFF00452F)
internal val Lime: Color @Composable get() = if (LocalDark.current) Color(0xFFBDFA71) else Color(0xFFBBFA6D)
internal val Mint: Color @Composable get() = if (LocalDark.current) Color(0xFF183B2E) else Color(0xFFDBF6E4)
internal val Foam: Color @Composable get() = if (LocalDark.current) Color(0xFF25543F) else Color(0xFFB7F1D1)
internal val Paper: Color @Composable get() = if (LocalDark.current) Color(0xFF091411) else Color(0xFFF7F9F4)
internal val CardSurface: Color @Composable get() = if (LocalDark.current) Color(0xFF162722) else Color.White
internal val Muted: Color @Composable get() = if (LocalDark.current) Color(0xFFC1D3C8) else Color(0xFF475F56)
internal val Brick: Color @Composable get() = if (LocalDark.current) Color(0xFFFFAF99) else Color(0xFFAC3216)
internal val Round = RoundedCornerShape(18.dp)
internal const val YOUTUBE = "com.google.android.youtube"

@Composable
internal fun localTime(millis: Long): String {
    val time = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault())
    return stringResource(R.string.old_clock, time.hour, time.minute)
}

@Composable
internal fun two(i: Int) = stringResource(R.string.old_wheel_value, i)

@Composable
internal fun countdown(ms: Long): String {
    val total = ((ms.coerceAtLeast(0L) + 999L) / 1000L).toInt()
    return if (total >= 3600) stringResource(R.string.old_long_clock, total / 3600, total / 60 % 60, total % 60)
    else stringResource(R.string.old_clock, total / 60, total % 60)
}

@Composable
internal fun minutesLabel(n: Int) = pluralStringResource(R.plurals.old_minute_unit, n)

@Composable
internal fun Headline(
    text: String, size: TextUnit = 27.sp, color: Color = Ink,
    modifier: Modifier = Modifier, align: TextAlign = TextAlign.Center
) {
    Text(text, modifier.semantics { heading() }, color,
        fontWeight = FontWeight.ExtraBold, fontSize = size, lineHeight = size * 1.15f,
        letterSpacing = (-0.5).sp, textAlign = align)
}

@Composable
internal fun Copy(
    text: String, modifier: Modifier = Modifier, color: Color = Muted, size: TextUnit = 17.sp,
    align: TextAlign = TextAlign.Center, weight: FontWeight = FontWeight.Medium
) {
    Text(text, modifier, color, fontSize = size, lineHeight = size * 1.3f,
        textAlign = align, fontWeight = weight, letterSpacing = 0.sp)
}

@Composable
internal fun Primary(
    title: String, enabled: Boolean = true, icon: ImageVector? = null, onClick: () -> Unit
) {
    Button(onClick, Modifier.fillMaxWidth().heightIn(min = 60.dp), enabled = enabled,
        colors = ButtonDefaults.buttonColors(containerColor = Pine, contentColor = OnPine),
        shape = Round, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 13.dp)
    ) {
        if (icon != null) {
            Icon(icon, null, Modifier.size(26.dp))
            Spacer(Modifier.width(6.dp))
        }
        Copy(title, color = LocalContentColor.current, size = 21.sp, weight = FontWeight.Bold)
    }
}

@Composable
internal fun Plain(title: String, color: Color = Pine, onClick: () -> Unit) {
    TextButton(onClick, Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
        Copy(title, color = color, size = 19.sp, weight = FontWeight.Bold)
    }
}

@Composable
internal fun Gap(amount: Dp = 16.dp) = Spacer(Modifier.height(amount))

@Composable
internal fun Chevron() {
    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, Modifier.size(28.dp), tint = Ink)
}

@Composable
internal fun WhiteCard(
    modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable () -> Unit
) {
    Surface(
        modifier.fillMaxWidth(), color = CardSurface, shape = Round, shadowElevation = 2.dp
    ) {
        Box(if (onClick == null) Modifier else Modifier.clickable(role = Role.Button, onClick = onClick)) {
            content()
        }
    }
}

@Composable
internal fun Note(text: String, icon: ImageVector = Icons.Rounded.Info) {
    Row(Modifier.fillMaxWidth().background(Mint, Round).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(icon, null, Modifier.size(25.dp), tint = Pine)
        Copy(text, color = Ink, size = 15.sp, align = TextAlign.Start)
    }
}

@Composable
internal fun Top(title: String, back: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = back, modifier = Modifier.size(48.dp)) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.old_back), Modifier.size(30.dp), tint = Ink)
        }
        Headline(title, modifier = Modifier.padding(start = 4.dp), align = TextAlign.Start)
    }
}

/** Leave actions at the bottom when there is room. At large font sizes every part stays reachable. */
@Composable
internal fun Page(
    title: String?, back: () -> Unit,
    footer: @Composable ColumnScope.() -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).heightIn(min = maxHeight)
                .padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.SpaceBetween
        ) {
            if (title != null) Top(title, back) else Gap(6.dp)
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, content = content)
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Gap()
                footer()
            }
        }
    }
}

@Composable
internal fun TargetIcon(rule: Rule, apps: List<InstalledApp>, size: Dp, large: Boolean = false) {
    val bitmap = remember(rule.target, apps) { apps.firstOrNull { it.pkg == rule.target }?.icon }
    val square = Modifier.size(size)
    when {
        rule.kind == Kind.SITE -> {
            val surface = if (large) square.background(Foam, CircleShape) else square
            Icon(Icons.Rounded.Public, null, surface.padding(if (large) size * .15f else 2.dp), tint = Ink)
        }
        rule.kind == Kind.SHORTS || rule.kind == Kind.SHORTS_BAN -> Icon(
            Icons.Rounded.SmartDisplay, null,
            square.background(Mint, RoundedCornerShape(22)).padding(size * .12f), tint = Pine
        )
        bitmap != null -> Image(bitmap.asImageBitmap(), null, square.clip(RoundedCornerShape(22)))
        rule.target == YOUTUBE -> Icon(Icons.Rounded.SmartDisplay, null, square, tint = Pine)
        else -> Icon(Icons.Rounded.Apps, null, square, tint = Pine)
    }
}
