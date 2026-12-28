package com.jarvis.assistant.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Path
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.HandlerThread
import android.provider.Settings
import android.view.Display
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.jarvis.assistant.tools.BlockedApps
import com.jarvis.assistant.tools.ScreenInspector
import com.jarvis.assistant.tools.ScreenSnapshot
import java.io.ByteArrayOutputStream
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * AccessibilityService providing screen inspection, Android 11+ screenshot vision capture,
 * and controlled tap/type/scroll/key actions on its dedicated HandlerThread.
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
        // Snapshots are pulled on demand via ToolDispatcher.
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

    /**
     * Captures and saves a real screenshot to the device Screenshots gallery (Android 9+ / API 28+).
     * Zero storage permissions needed — Android handles saving, preview, and notification.
     */
    fun takeAndSaveSystemScreenshot(): Boolean {
        val currentPkg = rootInActiveWindow?.packageName?.toString()
        if (BlockedApps.isPackageBlocked(currentPkg)) return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            performGlobalAction(GLOBAL_ACTION_TAKE_SCREENSHOT)
        } else {
            false
        }
    }

    /**
     * Returns true if the active screen currently contains any password input field.
     */
    private fun hasPasswordField(node: AccessibilityNodeInfo?, depth: Int = 0): Boolean {
        if (node == null || depth > 14) return false
        if (node.isPassword && node.isVisibleToUser) return true
        val count = node.childCount
        for (i in 0 until count) {
            if (hasPasswordField(node.getChild(i), depth + 1)) return true
        }
        return false
    }

    /**
     * Captures a compressed JPEG screenshot on Android 11+ for Gemini Live vision.
     * Strictly refuses to capture blocked banking/payment/password apps or password screens.
     */
    fun captureScreenshotJpeg(maxWidth: Int = 720, quality: Int = 68): ByteArray? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return null
        val root = rootInActiveWindow
        val currentPkg = root?.packageName?.toString()
        if (BlockedApps.isPackageBlocked(currentPkg)) return null
        if (hasPasswordField(root)) return null

        val latch = CountDownLatch(1)
        var jpegBytes: ByteArray? = null

        try {
            takeScreenshot(
                Display.DEFAULT_DISPLAY,
                mainExecutor,
                object : TakeScreenshotCallback {
                    override fun onSuccess(result: ScreenshotResult) {
                        try {
                            val hwBitmap = Bitmap.wrapHardwareBuffer(
                                result.hardwareBuffer,
                                result.colorSpace
                            )
                            result.hardwareBuffer.close()
                            if (hwBitmap != null) {
                                val soft = hwBitmap.copy(Bitmap.Config.ARGB_8888, false)
                                hwBitmap.recycle()
                                if (soft != null) {
                                    val scaled = if (soft.width > maxWidth) {
                                        val ratio = maxWidth.toFloat() / soft.width.toFloat()
                                        val targetH = (soft.height * ratio).toInt().coerceAtLeast(1)
                                        Bitmap.createScaledBitmap(soft, maxWidth, targetH, true).also {
                                            if (it !== soft) soft.recycle()
                                        }
                                    } else {
                                        soft
                                    }
                                    val baos = ByteArrayOutputStream()
                                    scaled.compress(Bitmap.CompressFormat.JPEG, quality, baos)
                                    scaled.recycle()
                                    jpegBytes = baos.toByteArray()
                                }
                            }
                        } catch (_: Exception) {
                            jpegBytes = null
                        } finally {
                            latch.countDown()
                        }
                    }

                    override fun onFailure(errorCode: Int) {
                        latch.countDown()
                    }
                }
            )
            latch.await(3, TimeUnit.SECONDS)
        } catch (_: Exception) {
            return null
        }
        return jpegBytes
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
        if (ok && submit && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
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
            else -> listOf(cx, cy + dy, cx, cy - dy)
        }

        val path = Path().apply {
            moveTo(startX, startY)
            lineTo(endX, endY)
        }
        val stroke = GestureDescription.StrokeDescription(path, 0, 260)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        return dispatchGesture(gesture, null, null)
    }

    fun performPressKey(key: String): Boolean = performScreenAction(key)

    fun performScreenAction(action: String): Boolean {
        return when (action.trim().lowercase()) {
            "back" -> performGlobalAction(GLOBAL_ACTION_BACK)
            "home" -> performGlobalAction(GLOBAL_ACTION_HOME)
            "recents" -> performGlobalAction(GLOBAL_ACTION_RECENTS)
            "notifications" -> performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS)
            "quick_settings" -> performGlobalAction(GLOBAL_ACTION_QUICK_SETTINGS)
            "power_dialog" -> performGlobalAction(GLOBAL_ACTION_POWER_DIALOG)
            "split_screen" -> performGlobalAction(GLOBAL_ACTION_TOGGLE_SPLIT_SCREEN)
            "lock_screen" -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN)
            } else {
                false
            }
            "enter" -> performKeyboardAction("enter")
            else -> false
        }
    }

    fun performKeyboardAction(action: String): Boolean {
        val focused = rootInActiveWindow?.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
        return when (action.trim().lowercase()) {
            "enter", "submit", "search" -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && focused != null) {
                    focused.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_IME_ENTER.id)
                } else {
                    false
                }
            }
            "clear", "clear_text" -> {
                if (focused == null) return false
                val clearArgs = Bundle().apply {
                    putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, "")
                }
                focused.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, clearArgs)
            }
            "backspace" -> {
                if (focused == null) return false
                val current = focused.text?.toString().orEmpty()
                if (current.isEmpty()) return false
                val next = current.dropLast(1)
                val args = Bundle().apply {
                    putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, next)
                }
                focused.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
            }
            "select_all" -> {
                if (focused == null) return false
                val len = focused.text?.length ?: return false
                val args = Bundle().apply {
                    putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_START_INT, 0)
                    putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_END_INT, len)
                }
                focused.performAction(AccessibilityNodeInfo.ACTION_SET_SELECTION, args)
            }
            "copy" -> focused?.performAction(AccessibilityNodeInfo.ACTION_COPY) ?: false
            "paste" -> focused?.performAction(AccessibilityNodeInfo.ACTION_PASTE) ?: false
            "cut" -> focused?.performAction(AccessibilityNodeInfo.ACTION_CUT) ?: false
            "hide_keyboard" -> performGlobalAction(GLOBAL_ACTION_BACK)
            else -> false
        }
    }

    fun performTapCoordinates(xPercent: Float, yPercent: Float, longPress: Boolean): Boolean {
        val dm = resources.displayMetrics
        val x = (xPercent.coerceIn(0f, 100f) / 100f) * dm.widthPixels.toFloat()
        val y = (yPercent.coerceIn(0f, 100f) / 100f) * dm.heightPixels.toFloat()
        return dispatchTapGesture(x, y, longPress)
    }

    fun performSwipeCoordinates(
        startXPct: Float,
        startYPct: Float,
        endXPct: Float,
        endYPct: Float,
        durationMs: Long = 280L
    ): Boolean {
        val dm = resources.displayMetrics
        val sx = (startXPct.coerceIn(0f, 100f) / 100f) * dm.widthPixels.toFloat()
        val sy = (startYPct.coerceIn(0f, 100f) / 100f) * dm.heightPixels.toFloat()
        val ex = (endXPct.coerceIn(0f, 100f) / 100f) * dm.widthPixels.toFloat()
        val ey = (endYPct.coerceIn(0f, 100f) / 100f) * dm.heightPixels.toFloat()
        val path = Path().apply {
            moveTo(sx, sy)
            lineTo(ex, ey)
        }
        val stroke = GestureDescription.StrokeDescription(path, 0, durationMs.coerceIn(80L, 1200L))
        return dispatchGesture(GestureDescription.Builder().addStroke(stroke).build(), null, null)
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
