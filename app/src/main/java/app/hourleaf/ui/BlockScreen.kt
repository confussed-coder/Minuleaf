// SPDX-License-Identifier: GPL-3.0-only
package app.hourleaf.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import app.hourleaf.R
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.hourleaf.core.Kind
import app.hourleaf.core.Rule
import kotlinx.coroutines.delay

@Composable
internal fun BlockScreen(
    rule: Rule, until: Long, onHome: () -> Unit, onBack: () -> Unit, daily: Boolean = false
) {
    val permanent = rule.kind == Kind.SHORTS_BAN
    val shorts = permanent || rule.kind == Kind.SHORTS
    val site = rule.kind == Kind.SITE
    val title = when {
        permanent -> stringResource(R.string.old_blocked_shorts)
        daily && shorts -> stringResource(R.string.old_exhausted_day_shorts)
        daily -> stringResource(R.string.old_exhausted_day)
        shorts -> stringResource(R.string.old_exhausted_shorts)
        else -> stringResource(R.string.old_exhausted)
    }
    val text = if (shorts) stringResource(R.string.old_regular)
        else stringResource(R.string.old_available, rule.label, localTime(until))
    BoxWithConstraints(Modifier.fillMaxSize().background(
        Brush.verticalGradient(if (LocalDark.current) listOf(Color(0xFF003122), Color(0xFF001911))
            else listOf(Color(0xFF003B2B), Color(0xFF002218)))
    ), contentAlignment = Alignment.TopCenter) {
        val compact = maxHeight < 640.dp
        val available = (maxWidth.value.coerceAtMost(500f) - 36f) / LocalDensity.current.fontScale
        Canvas(Modifier.fillMaxWidth().height(270.dp).align(Alignment.BottomCenter)) {
            scale(size.width / 400f, size.height / 270f, androidx.compose.ui.geometry.Offset.Zero) {
                val leaves = Path().apply {
                    moveTo(11f, 190f)
                    cubicTo(17f, 104f, 25f, 61f, 117f, 48f)
                    cubicTo(100f, 148f, 40f, 109f, 11f, 190f)
                    moveTo(12f, 190f)
                    cubicTo(51f, 138f, 88f, 132f, 133f, 152f)
                    cubicTo(68f, 207f, 67f, 159f, 12f, 190f)
                    moveTo(321f, 192f)
                    cubicTo(273f, 52f, 326f, 9f, 416f, 5f)
                    cubicTo(423f, 121f, 302f, 59f, 321f, 192f)
                    moveTo(321f, 192f)
                    cubicTo(304f, 129f, 273f, 108f, 222f, 128f)
                    cubicTo(259f, 173f, 288f, 149f, 321f, 192f)
                }
                drawPath(leaves, Brush.verticalGradient(listOf(Color(0x8841BB5F), Color.Transparent), 35f, 215f))
            }
        }
        Column(
            Modifier.widthIn(max = 500.dp).fillMaxSize().safeDrawingPadding()
                .verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.weight(1f))
            LeafClock(Modifier.size(if (compact) 117.dp else 182.dp))
            Spacer(Modifier.height(4.dp))
            Copy(stringResource(R.string.app_name), color = Lime, size = 17.sp, weight = FontWeight.Bold)
            Spacer(Modifier.height(14.dp))
            Headline(title, if (compact) 29.sp else 36.sp, Color.White)
            Spacer(Modifier.height(12.dp))
            Copy(text, color = Color.White, size = 20.sp)
            if (!permanent) {
                var left by remember(until) { mutableLongStateOf(until - System.currentTimeMillis()) }
                LaunchedEffect(until) {
                    while (left > 0) {
                        delay(250)
                        left = until - System.currentTimeMillis()
                    }
                }
                Spacer(Modifier.height(22.dp))
                val timer = countdown(left)
                val timerSize = minOf(if (compact) 53f else 73f, available / if (timer.length > 5) 4.65f else 2.85f)
                Headline(timer, timerSize.sp, Lime)
                Copy(if (shorts) stringResource(R.string.old_until, localTime(until))
                    else stringResource(R.string.old_remaining), color = Color.White, size = 19.sp)
            }
            Spacer(Modifier.weight(2f))
            Spacer(Modifier.height(24.dp))
            Button(
                onClick = if (shorts || site) onBack else onHome,
                shape = Round, modifier = Modifier.fillMaxWidth().heightIn(min = 65.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Lime, contentColor = OnLime),
                contentPadding = PaddingValues(12.dp)
            ) {
                if (shorts || site) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, null)
                    Spacer(Modifier.width(9.dp))
                }
                Text(
                    when {
                        shorts -> stringResource(R.string.old_back_youtube)
                        site -> stringResource(R.string.old_back_browser)
                        else -> stringResource(R.string.old_home)
                    },
                    fontWeight = FontWeight.Bold, fontSize = 21.sp, lineHeight = 25.sp,
                    textAlign = TextAlign.Center
                )
            }
            if (shorts || site) {
                TextButton(onClick = onHome, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.old_home), color = Color.White, fontSize = 17.sp)
                }
            }
        }
    }
}
