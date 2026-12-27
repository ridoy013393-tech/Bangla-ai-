package com.jarvis.assistant.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Context
import android.graphics.Path
import android.os.Bundle
import android.os.Handler
import android.os.HandlerThread
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.jarvis.assistant.tools.ScreenInspector
import com.jarvis.assistant.tools.ScreenSnapshot
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * AccessibilityService providing screen element inspection and controlled taps/typing/scrolls
 * on its dedicated HandlerThread.
 */
class JarvisAccessibilityService : AccessibilityService() {

    private var inspectorThread: HandlerThread? = null
    private var inspectorHandler: Handler? = null

    @Volatile
    private var lastSnapshot: ScreenSnapshot? = null

    override fun onServiceConnected() {
        super.onServiceConnected()
        val thread = HandlerThread("jarvis-screen-inspector").apply { start() }
        inspectorThread = thread
        inspectorHandler = Handler(thread.looper)
        instance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Screen snapshots are pulled on demand via ToolDispatcher.
    }

    override fun onInterrupt() {
        // Nothing continuous to interrupt.
    }

    override fun onDestroy() {
        instance = null
        inspectorThread?.quitSafely()
        inspectorThread = null
        inspectorHandler = null
        super.onDestroy()
    }

    fun getLastSnapshot(): ScreenSnapshot? = lastSnapshot

    fun captureSnapshot(): ScreenSnapshot? {
        val handler = inspectorHandler ?: return null
        val latch = CountDownLatch(1)
        var result: ScreenSnapshot? = null
        val dm = resources.displayMetrics
        handler.post {
            try {
                result = ScreenInspector.inspect(rootInActiveWindow, dm.widthPixels, dm.heightPixels)
                lastSnapshot = result
            } catch (_: Exception) {
                result = null
            } finally {
                latch.countDown()
            }
        }
        latch.await(2, TimeUnit.SECONDS)
        return result
    }

    fun isKeyboardOpen(): Boolean {
        return try {
            windows.any { it.type == android.view.accessibility.AccessibilityWindowInfo.TYPE_INPUT_METHOD }
        } catch (_: Exception) {
            false
        }
    }

    fun performTap(node: AccessibilityNodeInfo, longPress: Boolean): Boolean {
        val action = if (longPress) {
            AccessibilityNodeInfo.ACTION_LONG_CLICK
        } else {
            AccessibilityNodeInfo.ACTION_CLICK
        }

        var current: AccessibilityNodeInfo? = node
        var depth = 0
        while (current != null && depth < 4) {
            val supported = if (longPress) current.isLongClickable else current.isClickable
            if (supported && current.performAction(action)) return true
            current = current.parent
            depth++
        }

        val rect = android.graphics.Rect()
        node.getBoundsInScreen(rect)
        if (rect.width() <= 0 || rect.height() <= 0) return false
        return dispatchTapGesture(rect.exactCenterX(), rect.exactCenterY(), longPress)
    }

    fun performTypeText(
        node: AccessibilityNodeInfo,
        text: String,
        clearFirst: Boolean,
        submit: Boolean
    ): Boolean {
        node.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
        if (clearFirst) {
            val clearArgs = Bundle().apply {
                putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, "")
            }
            node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, clearArgs)
        }
        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
        }
        val ok = node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
        if (ok && submit) {
            try {
                node.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_IME_ENTER.id)
            } catch (_: Exception) {
            }
        }
        return ok
    }

    fun performScroll(direction: String, amount: String): Boolean {
        val dm = resources.displayMetrics
        val w = dm.widthPixels.toFloat()
        val h = dm.heightPixels.toFloat()
        val factor = when (amount.lowercase()) {
            "small" -> 0.25f
            "large" -> 0.65f
            else -> 0.45f
        }
        val cx = w * 0.5f
        val cy = h * 0.5f
        val dx = w * factor * 0.5f
        val dy = h * factor * 0.5f

        val (startX, startY, endX, endY) = when (direction.lowercase()) {
            "up" -> listOf(cx, cy - dy, cx, cy + dy)
            "left" -> listOf(cx - dx, cy, cx + dx, cy)
            "right" -> listOf(cx + dx, cy, cx - dx, cy)
            else -> listOf(cx, cy + dy, cx, cy - dy) // down
        }

        val path = Path().apply {
            moveTo(startX, startY)
            lineTo(endX, endY)
        }
        val stroke = GestureDescription.StrokeDescription(path, 0, 260)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        return dispatchGesture(gesture, null, null)
    }

    fun performPressKey(key: String): Boolean {
        return when (key.lowercase()) {
            "back" -> performGlobalAction(GLOBAL_ACTION_BACK)
            "home" -> performGlobalAction(GLOBAL_ACTION_HOME)
            "recents" -> performGlobalAction(GLOBAL_ACTION_RECENTS)
            "notifications" -> performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS)
            "enter" -> {
                val focused = rootInActiveWindow?.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
                if (focused != null) {
                    focused.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_IME_ENTER.id)
                } else {
                    false
                }
            }
            else -> false
        }
    }

    private fun dispatchTapGesture(x: Float, y: Float, longPress: Boolean): Boolean {
        val path = Path().apply { moveTo(x, y) }
        val duration = if (longPress) 600L else 60L
        val stroke = GestureDescription.StrokeDescription(path, 0, duration)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        return dispatchGesture(gesture, null, null)
    }

    companion object {
        @Volatile
        var instance: JarvisAccessibilityService? = null
            private set

        fun isEnabled(context: Context): Boolean {
            if (instance != null) return true
            val expected = "${context.packageName}/${JarvisAccessibilityService::class.java.canonicalName}"
            val enabled = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ) ?: return false
            return enabled.split(':').any { it.equals(expected, ignoreCase = true) }
        }
    }
}
