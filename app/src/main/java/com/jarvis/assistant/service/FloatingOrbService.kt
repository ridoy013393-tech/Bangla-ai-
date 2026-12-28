package com.jarvis.assistant.service

import android.annotation.SuppressLint
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.TextView
import com.jarvis.assistant.JarvisApplication
import com.jarvis.assistant.data.OrbState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Draggable mini Jarvis Orb overlay shown on top of other apps when SYSTEM_ALERT_WINDOW is granted.
 * Tap toggles a live voice session; long-press hides the bubble cleanly.
 */
class FloatingOrbService : Service() {

    private var windowManager: WindowManager? = null
    private var rootView: FrameLayout? = null
    private var orbBg: GradientDrawable? = null
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    @SuppressLint("ClickableViewAccessibility")
    override fun onCreate() {
        super.onCreate()
        if (!canDrawOverlays(this)) {
            stopSelf()
            return
        }

        val wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        windowManager = wm
        val sizePx = dp(52)

        val bg = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(Color.parseColor("#E60F1115"))
            setStroke(dp(2), Color.parseColor("#FF4CE0A8"))
        }
        orbBg = bg

        val label = TextView(this).apply {
            text = "J"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
            gravity = Gravity.CENTER
            paint.isFakeBoldText = true
        }

        val container = FrameLayout(this).apply {
            background = bg
            elevation = dp(8).toFloat()
            contentDescription = "Jarvis floating assistant"
            addView(label, FrameLayout.LayoutParams(sizePx, sizePx))
        }

        val overlayType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val params = WindowManager.LayoutParams(
            sizePx,
            sizePx,
            overlayType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = dp(16)
            y = dp(260)
        }

        var initialX = 0
        var initialY = 0
        var touchX = 0f
        var touchY = 0f
        var downTime = 0L
        var moved = false

        container.setOnTouchListener { _: View, event: MotionEvent ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    touchX = event.rawX
                    touchY = event.rawY
                    downTime = System.currentTimeMillis()
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - touchX).toInt()
                    val dy = (event.rawY - touchY).toInt()
                    if (abs(dx) > 10 || abs(dy) > 10) moved = true
                    params.x = initialX + dx
                    params.y = initialY + dy
                    try {
                        wm.updateViewLayout(container, params)
                    } catch (_: Exception) {
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    val elapsed = System.currentTimeMillis() - downTime
                    if (!moved) {
                        if (elapsed > 650L) {
                            (application as? JarvisApplication)?.controller?.setFloatingOrbEnabled(false)
                            stopSelf()
                        } else {
                            (application as? JarvisApplication)?.controller?.toggleLiveSession()
                        }
                    }
                    true
                }
                else -> false
            }
        }

        try {
            wm.addView(container, params)
            rootView = container
        } catch (_: Exception) {
            stopSelf()
            return
        }

        val controller = (application as? JarvisApplication)?.controller ?: return
        serviceScope.launch {
            combine(controller.orbState, controller.prefs.busyModeEnabled) { st, busy -> st to busy }
                .collect { (st, busy) ->
                    val stroke = when {
                        st == OrbState.LISTENING -> Color.parseColor("#FF4CE0A8")
                        st == OrbState.SPEAKING -> Color.WHITE
                        st == OrbState.THINKING -> Color.parseColor("#FF80BFFF")
                        busy -> Color.parseColor("#FFFFB74D")
                        else -> Color.parseColor("#FF525866")
                    }
                    orbBg?.setStroke(dp(2), stroke)
                }
        }
    }

    override fun onDestroy() {
        serviceScope.cancel()
        try {
            rootView?.let { windowManager?.removeView(it) }
        } catch (_: Exception) {
        }
        rootView = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun dp(value: Int): Int = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP,
        value.toFloat(),
        resources.displayMetrics
    ).toInt()

    companion object {
        fun canDrawOverlays(context: Context): Boolean {
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                Settings.canDrawOverlays(context)
            } else {
                true
            }
        }

        fun start(context: Context) {
            if (!canDrawOverlays(context)) return
            try {
                context.startService(Intent(context, FloatingOrbService::class.java))
            } catch (_: Exception) {
            }
        }

        fun stop(context: Context) {
            try {
                context.stopService(Intent(context, FloatingOrbService::class.java))
            } catch (_: Exception) {
            }
        }
    }
}
