// SPDX-License-Identifier: GPL-3.0-only
package app.hourleaf

import android.graphics.PixelFormat
import android.view.WindowManager
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.*
import androidx.savedstate.*
import app.hourleaf.core.Rule
import app.hourleaf.ui.BlockScreen
import app.hourleaf.ui.HourleafTheme

/** Non-focusable so Back, Home, the notification shade and system gestures still work. */
internal class ShieldWindow(
    private val service: GuardService,
    private val back: (Rule) -> Unit,
    private val home: (Rule) -> Unit
) {
    private val windows = service.getSystemService(WindowManager::class.java)
    private var view: ComposeView? = null
    private var owner: WindowOwner? = null
    private var current: Triple<Rule, Long, Boolean>? = null
    val visible get() = view != null

    fun show(rule: Rule, until: Long, daily: Boolean): Boolean {
        if (current == Triple(rule, until, daily) && visible) return true
        dismiss()
        val session = WindowOwner()
        val content = ComposeView(service).apply {
            setViewTreeLifecycleOwner(session)
            setViewTreeSavedStateRegistryOwner(session)
            setViewTreeViewModelStoreOwner(session)
            setContent { HourleafTheme { BlockScreen(rule, until, { home(rule) }, { back(rule) }, daily) } }
        }
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.OPAQUE
        )
        return try {
            session.lifecycle.currentState = Lifecycle.State.RESUMED
            windows.addView(content, params)
            current = Triple(rule, until, daily)
            owner = session
            view = content
            true
        } catch (_: RuntimeException) {
            session.stop()
            false
        }
    }

    fun dismiss() {
        val content = view ?: return
        view = null
        current = null
        runCatching { windows.removeViewImmediate(content) }
        content.disposeComposition()
        owner?.stop()
        owner = null
    }
}

private class WindowOwner : LifecycleOwner, ViewModelStoreOwner, SavedStateRegistryOwner {
    override val lifecycle = LifecycleRegistry(this)
    override val viewModelStore = ViewModelStore()
    private val state = SavedStateRegistryController.create(this)
    override val savedStateRegistry get() = state.savedStateRegistry
    init {
        state.performAttach()
        state.performRestore(null)
    }
    fun stop() {
        lifecycle.currentState = Lifecycle.State.DESTROYED
        viewModelStore.clear()
    }
}
