// SPDX-License-Identifier: GPL-3.0-only
package app.hourleaf.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.hourleaf.R

@Composable
internal fun PrimaryNavigation(selected: Int, onSelect: (Int) -> Unit) {
    val labels = listOf(R.string.tab_home, R.string.tab_statistics, R.string.tab_settings)
    Surface(shape = RoundedCornerShape(topStart = 25.dp, topEnd = 25.dp),
        color = if (LocalDark.current) Color(0xFF11221C) else Paper, shadowElevation = 6.dp) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val labelSize = (maxWidth.value / 26.5f / LocalDensity.current.fontScale)
                .coerceIn(9f, 16f).sp
            Row(Modifier.fillMaxWidth().selectableGroup().padding(horizontal = 10.dp, vertical = 9.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                labels.forEachIndexed { index, id ->
                    val current = index == selected
                    val tint = if (current) OnLime else Ink
                    Column(
                        Modifier.weight(1f).clip(RoundedCornerShape(24.dp))
                            .background(if (current) Lime else Color.Transparent)
                            .selectable(current, role = Role.Tab) { onSelect(index) }
                            .heightIn(min = 64.dp).padding(vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        if (index == 1) {
                            Canvas(Modifier.size(29.dp)) {
                                for (i in 0..2) {
                                    val x = size.width * (.21f + .29f * i)
                                    drawLine(tint, Offset(x, size.height * .83f),
                                        Offset(x, size.height * (.61f - .22f * i)),
                                        size.width * .15f, StrokeCap.Round)
                                }
                            }
                        } else Icon(if (index == 0) Icons.Rounded.Home else Icons.Rounded.Settings,
                            contentDescription = null, modifier = Modifier.size(29.dp), tint = tint)
                        Spacer(Modifier.height(2.dp))
                        Text(stringResource(id), color = tint, fontSize = labelSize,
                            lineHeight = labelSize * 1.22f, fontWeight = if (current) FontWeight.Bold else FontWeight.Medium)
                    }
                }
            }
        }
    }
}
