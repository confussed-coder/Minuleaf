// SPDX-License-Identifier: GPL-3.0-only
package app.hourleaf.core

import android.graphics.Rect
import android.os.Build
import android.view.accessibility.AccessibilityNodeInfo

/** Call only with a fresh foreground root and an active rule for this package. */
object Detection {
    private const val YOUTUBE = "com.google.android.youtube"
    private val browsers = setOf("com.android.chrome", "com.brave.browser")

    fun site(root: AccessibilityNodeInfo, pkg: String): String? {
        if (pkg !in browsers || root.packageName?.toString() != pkg) return null
        return try {
            root.withVisible(pkg, "url_bar") { bars ->
                val bar = bars.singleOrNull() ?: return@withVisible null
                if (!bar.isEditable && bar.className?.toString() != "android.widget.EditText") {
                    return@withVisible null
                }
                readDomain(
                    focused = bar.isFocused,
                    sensitive = bar.isPassword || bar.isShowingHintText,
                    switchingTabs = root.withVisible(pkg, "tab_list_recycler_view") { it.isNotEmpty() }
                ) { bar.text }
            }
        } catch (_: RuntimeException) {
            // A navigation or permission change can invalidate a previously active window.
            null
        }
    }

    internal fun readDomain(
        focused: Boolean,
        sensitive: Boolean,
        switchingTabs: Boolean,
        readAddress: () -> CharSequence?
    ): String? {
        if (focused || sensitive || switchingTabs) return null
        return readAddress()?.toString()?.let(Domains::normalize)
    }

    // This is a candidate layout, not a guarantee about any specific YouTube build.
    // Unknown versions are intentionally ignored until their player can be checked.
    private val reelLayout = Regex("""(?:20|21)\.[0-9]{1,2}\.[0-9]+(?:\.[0-9]+)?""")
    fun supportedYouTube(version: String): Boolean = reelLayout.matches(version)

    fun shorts(root: AccessibilityNodeInfo, version: String): Boolean {
        if (root.packageName?.toString() != YOUTUBE || !supportedYouTube(version)) return false
        return try {
            val window = Rect().also(root::getBoundsInScreen)
            if (window.isEmpty) return false
            val area = window.width().toLong() * window.height()
            isPlayer(version) { id ->
                root.withVisible(YOUTUBE, id) { nodes ->
                    nodes.any { node ->
                        val bounds = Rect().also(node::getBoundsInScreen)
                        bounds.intersect(window) &&
                            coversPlayer(bounds.width().toLong() * bounds.height(), area)
                    }
                }
            }
        } catch (_: RuntimeException) {
            false
        }
    }

    internal fun coversPlayer(visibleArea: Long, windowArea: Long): Boolean =
        windowArea > 0 && visibleArea >= windowArea * 0.55

    // Two independent large player surfaces. A shelf, tab, title or ordinary
    // portrait video is never positive evidence. Stop probing as soon as possible.
    internal fun isPlayer(version: String, hasSurface: (String) -> Boolean): Boolean {
        if (!supportedYouTube(version)) return false
        val pager = hasSurface("reel_recycler")
        val page = hasSurface("reel_player_page_container")
        if (pager == page) return pager
        return hasSurface("reel_watch_fragment_root")
    }

    /** Own only nodes returned by this lookup. The caller owns the root. */
    @Suppress("DEPRECATION")
    private inline fun <T> AccessibilityNodeInfo.withVisible(
        pkg: String,
        id: String,
        action: (List<AccessibilityNodeInfo>) -> T
    ): T {
        val fullId = "$pkg:id/$id"
        val nodes = findAccessibilityNodeInfosByViewId(fullId).orEmpty()
        try {
            return action(nodes.filter {
                it.isVisibleToUser && it.windowId == windowId &&
                    it.packageName?.toString() == pkg && it.viewIdResourceName == fullId
            })
        } finally {
            if (Build.VERSION.SDK_INT < 33) nodes.forEach { it.recycle() }
        }
    }
}
