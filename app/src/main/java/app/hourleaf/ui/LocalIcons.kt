// SPDX-License-Identifier: GPL-3.0-only
package app.hourleaf.ui

import androidx.compose.material.icons.Icons
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

// Keep the few extra glyphs we need on the same 24 dp grid as Material Icons Core.
private val tint = SolidColor(Color.Black)
private fun glyph(name: String, draw: ImageVector.Builder.() -> Unit) =
    ImageVector.Builder("Hourleaf.$name", 24.dp, 24.dp, 24f, 24f).apply(draw).build()

private fun ImageVector.Builder.outline(width: Float = 1.8f, draw: PathBuilder.() -> Unit) {
    path(stroke = tint, strokeLineWidth = width, strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round) { draw() }
}

private fun PathBuilder.rim() {
    moveTo(12f, 2.4f)
    curveTo(17.3f, 2.4f, 21.6f, 6.7f, 21.6f, 12f)
    curveTo(21.6f, 17.3f, 17.3f, 21.6f, 12f, 21.6f)
    curveTo(6.7f, 21.6f, 2.4f, 17.3f, 2.4f, 12f)
    curveTo(2.4f, 6.7f, 6.7f, 2.4f, 12f, 2.4f)
    close()
}

private val clockIcon = glyph("Clock") {
    outline {
        rim()
        moveTo(12f, 6.5f)
        lineTo(12f, 12f)
        lineTo(16.1f, 14.3f)
    }
}

private val globeIcon = glyph("Globe") {
    outline(1.45f) {
        rim()
        moveTo(12f, 2.4f)
        curveTo(6.2f, 5f, 6.2f, 19f, 12f, 21.6f)
        curveTo(17.8f, 19f, 17.8f, 5f, 12f, 2.4f)
        close()
        moveTo(3.2f, 8.8f)
        lineTo(20.8f, 8.8f)
        moveTo(3.2f, 15.2f)
        lineTo(20.8f, 15.2f)
    }
}

private val shieldIcon = glyph("Shield") {
    outline(1.65f) {
        moveTo(12f, 2f)
        curveTo(9.4f, 3.8f, 6.8f, 4.7f, 4f, 5.2f)
        lineTo(4f, 10.1f)
        curveTo(4f, 15.9f, 7.2f, 19.7f, 12f, 22f)
        curveTo(16.8f, 19.7f, 20f, 15.9f, 20f, 10.1f)
        lineTo(20f, 5.2f)
        curveTo(17.2f, 4.7f, 14.6f, 3.8f, 12f, 2f)
        close()
    }
}

private val leafIcon = glyph("Leaf") {
    path(fill = tint) {
        moveTo(4.4f, 17.1f)
        curveTo(.8f, 8.9f, 8.7f, 4.5f, 21f, 2.7f)
        curveTo(21.5f, 12.4f, 16.9f, 19.8f, 7.3f, 18.5f)
        lineTo(5.8f, 21.8f)
        lineTo(4.4f, 21.8f)
        curveTo(5.7f, 16.1f, 9.2f, 11.6f, 15.4f, 8.1f)
        curveTo(10.2f, 9.5f, 6.4f, 12.7f, 4.4f, 17.1f)
        close()
    }
}

private val pauseIcon = glyph("Pause") {
    outline(3.7f) {
        moveTo(7.7f, 5.3f)
        lineTo(7.7f, 18.7f)
        moveTo(16.3f, 5.3f)
        lineTo(16.3f, 18.7f)
    }
}

private val minusIcon = glyph("Minus") {
    outline(2.3f) {
        moveTo(5f, 12f)
        lineTo(19f, 12f)
    }
}

private val appsIcon = glyph("Apps") {
    outline(4f) {
        for (x in 5..19 step 7) for (y in 5..19 step 7) {
            moveTo(x.toFloat(), y - .2f)
            lineTo(x.toFloat(), y + .2f)
        }
    }
}

private val phoneIcon = glyph("Phone") {
    outline(2.1f) {
        moveTo(8f, 2f)
        lineTo(16f, 2f)
        curveTo(18f, 2f, 19f, 3f, 19f, 5f)
        lineTo(19f, 19f)
        curveTo(19f, 21f, 18f, 22f, 16f, 22f)
        lineTo(8f, 22f)
        curveTo(6f, 22f, 5f, 21f, 5f, 19f)
        lineTo(5f, 5f)
        curveTo(5f, 3f, 6f, 2f, 8f, 2f)
        close()
        moveTo(11f, 18.5f)
        lineTo(13f, 18.5f)
    }
}

private val playerIcon = glyph("Player") {
    outline(2.1f) {
        moveTo(6f, 4.5f)
        lineTo(18f, 4.5f)
        curveTo(21f, 4.5f, 22f, 6f, 22f, 8.5f)
        lineTo(22f, 15.5f)
        curveTo(22f, 18f, 21f, 19.5f, 18f, 19.5f)
        lineTo(6f, 19.5f)
        curveTo(3f, 19.5f, 2f, 18f, 2f, 15.5f)
        lineTo(2f, 8.5f)
        curveTo(2f, 6f, 3f, 4.5f, 6f, 4.5f)
        close()
    }
    path(fill = tint) {
        moveTo(9.6f, 7.7f)
        lineTo(16.8f, 12f)
        lineTo(9.6f, 16.3f)
        close()
    }
}

internal val Icons.Outlined.Shield: ImageVector get() = shieldIcon
internal val Icons.Rounded.AccessTime: ImageVector get() = clockIcon
internal val Icons.Rounded.Apps: ImageVector get() = appsIcon
internal val Icons.Rounded.Eco: ImageVector get() = leafIcon
internal val Icons.Rounded.Pause: ImageVector get() = pauseIcon
internal val Icons.Rounded.Public: ImageVector get() = globeIcon
internal val Icons.Rounded.Remove: ImageVector get() = minusIcon
internal val Icons.Rounded.SmartDisplay: ImageVector get() = playerIcon
internal val Icons.Rounded.Smartphone: ImageVector get() = phoneIcon
