// SPDX-License-Identifier: GPL-3.0-only
package app.hourleaf.ui

import android.content.res.Configuration
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import app.hourleaf.Appearance
import app.hourleaf.Hourleaf
import app.hourleaf.resolve
import java.util.Locale
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.res.painterResource
import app.hourleaf.R

internal val LocalDark = staticCompositionLocalOf { false }

@Composable
fun HourleafTheme(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val system = LocalConfiguration.current
    val model = (context.applicationContext as Hourleaf).model
    val language = model.language.resolve(system.locales[0].language)
    val dark = when (model.appearance) {
        Appearance.SYSTEM -> isSystemInDarkTheme()
        Appearance.LIGHT -> false
        Appearance.DARK -> true
    }
    // Apply the same resources to the Activity and the accessibility overlay,
    // without recreating either or mutating the system locale.
    val config = remember(system, language, dark) {
        Configuration(system).apply {
            setLocale(Locale(language))
            uiMode = (uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or
                (if (dark) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO)
        }
    }
    val localized = remember(context, config) { context.createConfigurationContext(config) }
    CompositionLocalProvider(
        LocalDark provides dark, LocalContext provides localized,
        LocalConfiguration provides config, LocalLayoutDirection provides LayoutDirection.Ltr
    ) {
        val colors = if (dark) darkColorScheme() else lightColorScheme()
        MaterialTheme(
            colorScheme = colors.copy(
                primary = Pine, onPrimary = OnPine, secondary = Ink, onSecondary = Paper,
                primaryContainer = Mint, onPrimaryContainer = Ink,
                secondaryContainer = Mint, onSecondaryContainer = Ink,
                background = Paper, surface = Paper, onSurface = Ink, onBackground = Ink,
                surfaceContainer = CardSurface, surfaceVariant = Mint, onSurfaceVariant = Muted,
                surfaceTint = Color.Transparent, error = Brick, outline = Muted
            ),
            content = content
        )
    }
}

@Composable
fun LeafClock(modifier: Modifier = Modifier, dark: Boolean = false) {
    Mark(modifier, 2.22f, dark)
}

@Composable
private fun Mark(modifier: Modifier, scale: Float, dark: Boolean = false) {
    val painter = painterResource(R.drawable.launcher_mark)
    val filter = if (dark) ColorFilter.tint(OnLime) else null
    Canvas(modifier) {
        val side = size.minDimension * scale
        translate((size.width - side) / 2, (size.height - side) / 2) {
            with(painter) { draw(Size(side, side), colorFilter = filter) }
        }
    }
}

@Composable
fun Logo(modifier: Modifier = Modifier) {
    Box(modifier.clip(RoundedCornerShape(24)).background(Color(0xFF005638))) {
        Mark(Modifier.fillMaxSize(), 1.70f)
    }
}

@Composable
internal fun Foliage(modifier: Modifier) {
    Canvas(modifier) {
        val unit = minOf(size.width / 310f, size.height / 185f)
        translate(size.width, size.height) {
            scale(unit, unit, Offset.Zero) {
                fun leaf(base: Offset, tip: Offset, spread: Offset, strength: Float) {
                    val v = tip - base
                    val blade = Path().apply {
                        moveTo(base.x, base.y)
                        fun edge(a: Offset, b: Offset, end: Offset) =
                            cubicTo(a.x, a.y, b.x, b.y, end.x, end.y)
                        edge(base + v * .48f + spread, tip - v * .22f + spread * .67f, tip)
                        edge(tip - v * .67f - spread, base + v * .42f - spread * .6f, base)
                    }
                    drawPath(blade, Brush.linearGradient(
                        listOf(Color(0xFF007A44), Color(0xFF89DF4E)), base, tip
                    ), alpha = strength)
                    drawPath(Path().apply {
                        moveTo(base.x, base.y)
                        val mid = base + v * .55f + spread * .24f
                        quadraticTo(mid.x, mid.y, tip.x, tip.y)
                        val a = tip - v * .67f - spread
                        val b = base + v * .42f - spread * .6f
                        cubicTo(a.x, a.y, b.x, b.y, base.x, base.y)
                    }, Color(0x30004B35))
                }
                leaf(Offset(-43f, 9f), Offset(17f, -111f), Offset(-42f, -9f), .69f)
                leaf(Offset(-44f, 7f), Offset(-122f, -63f), Offset(-13f, 30f), .78f)
                leaf(Offset(-39f, 15f), Offset(31f, -39f), Offset(-11f, -26f), .39f)
                leaf(Offset(-61f, -111f), Offset(-7f, -178f), Offset(-23f, -13f), .71f)
            }
        }
    }
}
