// SPDX-License-Identifier: GPL-3.0-only
package app.hourleaf.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.hourleaf.AppModel
import app.hourleaf.Appearance
import app.hourleaf.BuildConfig
import app.hourleaf.Language
import app.hourleaf.R

private enum class Symbol { MONITOR, SUN, MOON, GLOBE, SPEECH }

@Composable
internal fun Settings(model: AppModel) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Headline(stringResource(R.string.tab_settings), 34.sp,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 7.dp), align = TextAlign.Start)
        Gap(15.dp)
        PreferenceGroup(R.string.appearance, Symbol.MOON) {
            Choice(R.string.option_system, Symbol.MONITOR, model.appearance == Appearance.SYSTEM) {
                model.selectAppearance(Appearance.SYSTEM)
            }
            Separator()
            Choice(R.string.option_light, Symbol.SUN, model.appearance == Appearance.LIGHT) {
                model.selectAppearance(Appearance.LIGHT)
            }
            Separator()
            Choice(R.string.option_dark, Symbol.MOON, model.appearance == Appearance.DARK) {
                model.selectAppearance(Appearance.DARK)
            }
        }
        Gap(14.dp)
        PreferenceGroup(R.string.language, Symbol.GLOBE) {
            Choice(R.string.option_system, Symbol.MONITOR, model.language == Language.SYSTEM) {
                model.selectLanguage(Language.SYSTEM)
            }
            Separator()
            Choice(R.string.language_ru, Symbol.SPEECH, model.language == Language.RU) {
                model.selectLanguage(Language.RU)
            }
            Separator()
            Choice(R.string.language_en, Symbol.SPEECH, model.language == Language.EN) {
                model.selectLanguage(Language.EN)
            }
        }
        Gap(26.dp)
        Copy(stringResource(R.string.version_name, BuildConfig.VERSION_NAME), size = 16.sp)
    }
}

@Composable
private fun PreferenceGroup(title: Int, symbol: Symbol, choices: @Composable ColumnScope.() -> Unit) {
    WhiteCard {
        Column(Modifier.fillMaxWidth().padding(13.dp)) {
            Row(
                Modifier.fillMaxWidth().padding(start = 9.dp, end = 6.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                SettingIcon(symbol, Modifier.size(29.dp))
                Headline(stringResource(title), 23.sp, align = TextAlign.Start)
            }
            Gap(12.dp)
            val surface = if (LocalDark.current) Color(0xFF1C332B) else Paper
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(15.dp)).background(surface).selectableGroup(),
                content = choices
            )
        }
    }
}

@Composable
private fun Choice(label: Int, symbol: Symbol, selected: Boolean, choose: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 55.dp)
            .selectable(selected, role = Role.RadioButton, onClick = choose)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(15.dp)
    ) {
        SettingIcon(symbol, Modifier.size(25.dp))
        Copy(stringResource(label), Modifier.weight(1f), Ink, 19.sp, TextAlign.Start,
            if (selected) FontWeight.Bold else FontWeight.Medium)
        RadioButton(selected, onClick = null,
            colors = RadioButtonDefaults.colors(selectedColor = Pine, unselectedColor = Muted))
    }
}

@Composable
private fun Separator() {
    HorizontalDivider(Modifier.padding(horizontal = 15.dp), color = Muted.copy(alpha = .24f))
}

@Composable
private fun SettingIcon(symbol: Symbol, modifier: Modifier) {
    val ink = Ink
    if (symbol == Symbol.GLOBE) {
        Icon(Icons.Rounded.Public, null, modifier, tint = ink)
        return
    }
    Canvas(modifier) {
        val stroke = Stroke(width = 1.8f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        scale(size.minDimension / 24f, pivot = Offset.Zero) {
            fun line(x1: Float, y1: Float, x2: Float, y2: Float) =
                drawLine(ink, Offset(x1, y1), Offset(x2, y2), stroke.width, StrokeCap.Round)
            when (symbol) {
                Symbol.MONITOR -> {
                    drawRoundRect(ink, Offset(2f, 3f), Size(20f, 14f), CornerRadius(2f), style = stroke)
                    line(12f, 17f, 12f, 21f)
                    line(8f, 21f, 16f, 21f)
                }
                Symbol.SUN -> {
                    drawCircle(ink, 5f, Offset(12f, 12f), style = stroke)
                    repeat(8) { i -> rotate(i * 45f, Offset(12f, 12f)) { line(12f, 1.5f, 12f, 4f) } }
                }
                Symbol.MOON -> {
                    val crescent = Path().apply {
                        moveTo(13.5f, 2.4f)
                        cubicTo(8f, 1.4f, 2.5f, 6f, 2.5f, 12f)
                        cubicTo(2.5f, 17.4f, 6.7f, 21.5f, 12f, 21.5f)
                        cubicTo(16.7f, 21.5f, 20.3f, 18.3f, 21.5f, 14.4f)
                        cubicTo(14.5f, 16.8f, 9.5f, 8.5f, 13.5f, 2.4f)
                        close()
                    }
                    drawPath(crescent, ink, style = stroke)
                }
                Symbol.SPEECH -> {
                    val bubble = Path().apply {
                        moveTo(6f, 3.5f)
                        lineTo(18f, 3.5f)
                        cubicTo(21f, 3.5f, 22f, 5f, 22f, 7.5f)
                        lineTo(22f, 14f)
                        cubicTo(22f, 17f, 20f, 18f, 18f, 18f)
                        lineTo(10f, 18f)
                        lineTo(5f, 21.5f)
                        lineTo(5f, 18f)
                        cubicTo(3f, 17.6f, 2f, 16f, 2f, 14f)
                        lineTo(2f, 7.5f)
                        cubicTo(2f, 5f, 3f, 3.5f, 6f, 3.5f)
                        close()
                    }
                    drawPath(bubble, ink, style = stroke)
                    line(7f, 9f, 17f, 9f)
                    line(7f, 13f, 13f, 13f)
                }
                Symbol.GLOBE -> Unit
            }
        }
    }
}
