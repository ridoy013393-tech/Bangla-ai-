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

    @Volatile
    private var lastFocusedEditable: AccessibilityNodeInfo? = null

    enum class DictationInsertResult {
        INSERTED,
        PASTED_VIA_CLIPBOARD,
        COPIED_ONLY,
        NO_FOCUSED_FIELD,
        BLOCKED_APP,
        FAILED
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        val thread = HandlerThread("jarvis-screen-inspector").apply { start() }
        inspectorThread = thread
        inspectorHandler = Handler(thread.looper)
        instance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        val pkg = event.packageName?.toString()
        if (pkg == packageName) return
        if (event.eventType == AccessibilityEvent.TYPE_VIEW_FOCUSED ||
            event.eventType == AccessibilityEvent.TYPE_VIEW_TEXT_SELECTION_CHANGED
        ) {
            try {
                val src = event.source
                if (src != null && src.isEditable && !src.isPassword && !BlockedApps.isPackageBlocked(pkg)) {
                    lastFocusedEditable = src
                }
            } catch (_: Exception) {
            }
        }
    }

    override fun onInterrupt() {
        // Nothing continuous to interrupt.
    }

    override fun onDestroy() {
        instance = null
        lastFocusedEditable = null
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

    /**
     * Inserts dictated text cleanly into whichever text field the user is focused on
     * (WhatsApp, Messenger, Chrome/browser websites, Notes, etc.).
     * Never types into blocked banking/payment apps or password inputs.
     */
    fun insertDictatedText(text: String, allowClipboardFallback: Boolean = true): DictationInsertResult {
        val cleanText = text.trim()
        if (cleanText.isEmpty()) return DictationInsertResult.FAILED

        val activeRoot = try { rootInActiveWindow } catch (_: Exception) { null }
        val activePkg = activeRoot?.packageName?.toString()
        if (BlockedApps.isPackageBlocked(activePkg)) {
            return DictationInsertResult.BLOCKED_APP
        }

        val targetNode = findActiveEditableNode(activeRoot)
        if (targetNode == null) {
            if (allowClipboardFallback) {
                copyToClipboard(cleanText)
                return DictationInsertResult.COPIED_ONLY
            }
            return DictationInsertResult.NO_FOCUSED_FIELD
        }

        val targetPkg = targetNode.packageName?.toString()
        if (BlockedApps.isPackageBlocked(targetPkg) || targetNode.isPassword) {
            return DictationInsertResult.BLOCKED_APP
        }

        // Preserve existing non-hint text and append cleanly with a space
        val isHint = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            targetNode.isShowingHintText
        } else {
            false
        }
        val existingRaw = if (isHint) "" else targetNode.text?.toString().orEmpty()
        val combined = when {
            existingRaw.isBlank() -> cleanText
            existingRaw.endsWith(" ") || existingRaw.endsWith("\n") -> "$existingRaw$cleanText"
            else -> "$existingRaw $cleanText"
        }

        try {
            targetNode.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
            val args = Bundle().apply {
                putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, combined)
            }
            val setOk = targetNode.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
            if (setOk) {
                try {
                    val end = combined.length
                    val selArgs = Bundle().apply {
                        putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_START_INT, end)
                        putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_END_INT, end)
                    }
                    targetNode.performAction(AccessibilityNodeInfo.ACTION_SET_SELECTION, selArgs)
                } catch (_: Exception) {
                }
                return DictationInsertResult.INSERTED
            }
        } catch (_: Exception) {
        }

        // Fallback for WebViews / browser editors that reject ACTION_SET_TEXT
        if (allowClipboardFallback) {
            copyToClipboard(cleanText)
            val pasted = try {
                targetNode.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
                targetNode.performAction(AccessibilityNodeInfo.ACTION_PASTE)
            } catch (_: Exception) {
                false
            }
            return if (pasted) DictationInsertResult.PASTED_VIA_CLIPBOARD
            else DictationInsertResult.COPIED_ONLY
        }
        return DictationInsertResult.FAILED
    }

    private fun findActiveEditableNode(activeRoot: AccessibilityNodeInfo?): AccessibilityNodeInfo? {
        // 1. Direct input focus in active window
        val focused = try { activeRoot?.findFocus(AccessibilityNodeInfo.FOCUS_INPUT) } catch (_: Exception) { null }
        if (focused != null && focused.isEditable && focused.isVisibleToUser && focused.packageName?.toString() != packageName) {
            return focused
        }
        // 2. Scan interactive windows (handles split-screen, overlays, Chrome WebViews)
        try {
            for (win in windows) {
                if (win.type != android.view.accessibility.AccessibilityWindowInfo.TYPE_APPLICATION) continue
                val winRoot = win.root ?: continue
                if (winRoot.packageName?.toString() == packageName) continue
                val winFocus = winRoot.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
                if (winFocus != null && winFocus.isEditable && winFocus.isVisibleToUser) {
                    return winFocus
                }
            }
        } catch (_: Exception) {
        }
        // 3. Previously remembered editable node (e.g. if overlay touch shifted focus briefly)
        val cached = lastFocusedEditable
        if (cached != null) {
            try {
                if (cached.refresh() && cached.isEditable && cached.isVisibleToUser &&
                    cached.packageName?.toString() != packageName
                ) {
                    return cached
                }
            } catch (_: Exception) {
            }
        }
        return null
    }

    private fun copyToClipboard(text: String) {
        try {
            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
            cm.setPrimaryClip(android.content.ClipData.newPlainText("Jarvis Dictation", text))
        } catch (_: Exception) {
        }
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
