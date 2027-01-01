package com.jarvis.assistant.service

import android.annotation.SuppressLint
import android.app.Service
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.jarvis.assistant.JarvisApplication
import com.jarvis.assistant.dictation.SmartDictationEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs

/**
 * Floating draggable Smart Voice Dictation pill drawn over any app (WhatsApp, Chrome, Notes, etc.).
 * - Tap the mic icon to START continuous speech listening.
 * - Tap again to STOP -> Gemini AI fixes self-corrections & translates -> inserts right into the active text box.
 * - Tap the language badge to quickly cycle target output language (Auto, বাংলা, EN, AR, HI).
 * - Long-press anywhere on the pill to hide it cleanly.
 */
class FloatingDictationService : Service() {

    private enum class DictationPhase { IDLE, LISTENING, POLISHING }

    private val mainHandler = Handler(Looper.getMainLooper())
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var windowManager: WindowManager? = null
    private var pillContainer: LinearLayout? = null
    private var pillBg: GradientDrawable? = null
    private var micIcon: ImageView? = null
    private var langBadge: TextView? = null
    private var previewToastView: TextView? = null
    private var pillParams: WindowManager.LayoutParams? = null
    private var previewParams: WindowManager.LayoutParams? = null

    private var speechRecognizer: SpeechRecognizer? = null
    private var phase: DictationPhase = DictationPhase.IDLE
    private var sessionActive: Boolean = false
    private val accumulatedSegments = StringBuilder()
    private var latestPartialText: String = ""
    private var hidePreviewRunnable: Runnable? = null

    @SuppressLint("ClickableViewAccessibility")
    override fun onCreate() {
        super.onCreate()
        if (!FloatingOrbService.canDrawOverlays(this)) {
            stopSelf()
            return
        }

        val controller = (application as? JarvisApplication)?.controller
        if (controller == null) {
            stopSelf()
            return
        }

        val wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        windowManager = wm

        val bg = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(28).toFloat()
            setColor(Color.parseColor("#EB0D1117"))
            setStroke(dp(1.5f), Color.parseColor("#FF4CE0A8"))
        }
        pillBg = bg

        val mic = ImageView(this).apply {
            setImageResource(android.R.drawable.ic_btn_speak_now)
            setColorFilter(Color.parseColor("#FF4CE0A8"))
            scaleType = ImageView.ScaleType.CENTER_INSIDE
            contentDescription = "Voice typing microphone"
        }
        micIcon = mic

        val badgeBg = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(16).toFloat()
            setColor(Color.parseColor("#26FFFFFF"))
        }

        val badge = TextView(this).apply {
            text = SmartDictationEngine.badgeForTarget(
                controller.prefs.dictationTargetLang.value,
                controller.prefs.dictationCustomLang.value
            )
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            paint.isFakeBoldText = true
            gravity = Gravity.CENTER
            background = badgeBg
            setPadding(dp(8), dp(4), dp(8), dp(4))
            contentDescription = "Switch output language"
        }
        langBadge = badge

        val pill = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = bg
            elevation = dp(10).toFloat()
            setPadding(dp(10), dp(6), dp(8), dp(6))
            addView(mic, LinearLayout.LayoutParams(dp(34), dp(34)))
            addView(
                badge,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    marginStart = dp(4)
                }
            )
        }

        val overlayType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val dm = resources.displayMetrics
        val pParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = (dm.widthPixels - dp(104)).coerceAtLeast(dp(12))
            y = (dm.heightPixels * 0.52f).toInt()
        }
        pillParams = pParams

        // Compact floating preview banner (shown only while speaking / polishing / feedback)
        val previewBg = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(14).toFloat()
            setColor(Color.parseColor("#E6101520"))
            setStroke(dp(1), Color.parseColor("#554CE0A8"))
        }
        val preview = TextView(this).apply {
            background = previewBg
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            setPadding(dp(14), dp(8), dp(14), dp(8))
            maxWidth = (dm.widthPixels * 0.80f).toInt()
            maxLines = 2
            ellipsize = android.text.TextUtils.TruncateAt.START
            visibility = View.GONE
            elevation = dp(8).toFloat()
        }
        previewToastView = preview

        val pvParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = dp(92)
        }
        previewParams = pvParams

        attachDragAndTapHandlers(pill, badge, wm, pParams, controller)

        try {
            wm.addView(pill, pParams)
            pillContainer = pill
            wm.addView(preview, pvParams)
        } catch (_: Exception) {
            stopSelf()
            return
        }

        // Keep language badge synced with Settings changes
        serviceScope.launch {
            combine(
                controller.prefs.dictationTargetLang,
                controller.prefs.dictationCustomLang
            ) { code, custom -> SmartDictationEngine.badgeForTarget(code, custom) }
                .collect { badgeText -> langBadge?.text = badgeText }
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun attachDragAndTapHandlers(
        pill: LinearLayout,
        badge: TextView,
        wm: WindowManager,
        params: WindowManager.LayoutParams,
        controller: com.jarvis.assistant.service.JarvisController
    ) {
        var initialX = 0
        var initialY = 0
        var touchX = 0f
        var touchY = 0f
        var downTime = 0L
        var moved = false

        val dragListener = View.OnTouchListener { view: View, event: MotionEvent ->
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
                        wm.updateViewLayout(pill, params)
                    } catch (_: Exception) {
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (moved) {
                        snapToNearestEdge(wm, pill, params)
                    } else {
                        val elapsed = System.currentTimeMillis() - downTime
                        if (elapsed > 680L) {
                            stopDictationSession(insertResult = false)
                            controller.setDictationEnabled(false)
                            stopSelf()
                        } else if (view === badge) {
                            val next = SmartDictationEngine.nextQuickTargetCode(
                                controller.prefs.dictationTargetLang.value
                            )
                            controller.prefs.setDictationTargetLang(next)
                            val opt = SmartDictationEngine.findTargetOption(next)
                            val isBn = controller.prefs.uiLanguage.value != "en"
                            val label = if (isBn) opt.labelBn else opt.labelEn
                            showPreview("→ $label", autoHideMs = 1500L)
                        } else {
                            onMicTapped()
                        }
                    }
                    true
                }
                else -> false
            }
        }

        pill.setOnTouchListener(dragListener)
        badge.setOnTouchListener(dragListener)
    }

    private fun snapToNearestEdge(wm: WindowManager, view: View, params: WindowManager.LayoutParams) {
        val dm = resources.displayMetrics
        val viewWidth = view.width.takeIf { it > 0 } ?: dp(92)
        val centerX = params.x + viewWidth / 2
        val margin = dp(10)
        params.x = if (centerX < dm.widthPixels / 2) {
            margin
        } else {
            (dm.widthPixels - viewWidth - margin).coerceAtLeast(margin)
        }
        params.y = params.y.coerceIn(dp(64), (dm.heightPixels - dp(120)).coerceAtLeast(dp(64)))
        try {
            wm.updateViewLayout(view, params)
        } catch (_: Exception) {
        }
    }

    private fun onMicTapped() {
        when (phase) {
            DictationPhase.IDLE -> startDictationSession()
            DictationPhase.LISTENING -> stopDictationSession(insertResult = true)
            DictationPhase.POLISHING -> Unit // Wait briefly for active AI polish to finish
        }
    }

    private fun startDictationSession() {
        val controller = (application as? JarvisApplication)?.controller ?: return
        val isBn = controller.prefs.uiLanguage.value != "en"

        if (!controller.hasMicPermission()) {
            showPreview(
                if (isBn) "মাইক্রোফোন পারমিশন দিন (Settings)" else "Grant Microphone permission",
                autoHideMs = 2600L
            )
            return
        }

        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            showPreview(
                if (isBn) "ফোনে Google Speech সার্ভিস চালু নেই" else "Speech service unavailable",
                autoHideMs = 2800L
            )
            return
        }

        serviceScope.launch {
            val micOk = controller.acquireMicForDictation()
            if (!micOk) {
                showPreview(
                    if (isBn) "আগে চলমান ভয়েস কল/অ্যাসিস্ট্যান্ট বন্ধ করুন" else "Stop active voice session first",
                    autoHideMs = 2600L
                )
                return@launch
            }

            accumulatedSegments.clear()
            latestPartialText = ""
            sessionActive = true
            setPhase(DictationPhase.LISTENING)
            showPreview(if (isBn) "🎤 শুনছি... বলা শেষে আবার ট্যাপ করুন" else "🎤 Listening... tap again when done", autoHideMs = null)
            startListeningCycle()
        }
    }

    private fun startListeningCycle() {
        val controller = (application as? JarvisApplication)?.controller ?: return
        mainHandler.post {
            if (!sessionActive) return@post
            try {
                destroyRecognizer()
                val recognizer = SpeechRecognizer.createSpeechRecognizer(this)
                speechRecognizer = recognizer
                recognizer.setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) = Unit
                    override fun onBeginningOfSpeech() = Unit
                    override fun onRmsChanged(rmsdB: Float) = Unit
                    override fun onBufferReceived(buffer: ByteArray?) = Unit
                    override fun onEndOfSpeech() = Unit

                    override fun onError(error: Int) {
                        if (!sessionActive) return
                        when (error) {
                            SpeechRecognizer.ERROR_NO_MATCH,
                            SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> {
                                // Restart seamlessly so user can pause while thinking
                                mainHandler.postDelayed({
                                    if (sessionActive) startListeningCycle()
                                }, 180L)
                            }
                            SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> {
                                mainHandler.postDelayed({
                                    if (sessionActive) startListeningCycle()
                                }, 350L)
                            }
                            else -> {
                                val isBn = controller.prefs.uiLanguage.value != "en"
                                if (accumulatedSegments.isNotEmpty() || latestPartialText.isNotBlank()) {
                                    stopDictationSession(insertResult = true)
                                } else {
                                    sessionActive = false
                                    destroyRecognizer()
                                    controller.releaseMicFromDictation()
                                    setPhase(DictationPhase.IDLE)
                                    showPreview(
                                        if (isBn) "শোনা যায়নি (Error $error)" else "Mic error ($error)",
                                        autoHideMs = 2200L
                                    )
                                }
                            }
                        }
                    }

                    override fun onResults(results: Bundle?) {
                        val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        val heard = matches?.firstOrNull()?.trim().orEmpty()
                        if (heard.isNotEmpty()) {
                            appendSegment(heard)
                        }
                        latestPartialText = ""
                        if (sessionActive) {
                            showPreview("🎤 ${accumulatedSegments.toString().takeLast(90)}", autoHideMs = null)
                            mainHandler.postDelayed({
                                if (sessionActive) startListeningCycle()
                            }, 160L)
                        }
                    }

                    override fun onPartialResults(partialResults: Bundle?) {
                        val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        val partial = matches?.firstOrNull()?.trim().orEmpty()
                        if (partial.isNotEmpty()) {
                            latestPartialText = partial
                            val combined = buildString {
                                if (accumulatedSegments.isNotEmpty()) {
                                    append(accumulatedSegments.toString()).append(" ")
                                }
                                append(partial)
                            }
                            showPreview("🎤 ${combined.takeLast(90)}", autoHideMs = null)
                        }
                    }

                    override fun onEvent(eventType: Int, params: Bundle?) = Unit
                })

                val sourceLang = controller.prefs.dictationSourceLang.value
                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, sourceLang)
                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                    putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 2200L)
                    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1800L)
                }
                recognizer.startListening(intent)
            } catch (_: Exception) {
                sessionActive = false
                destroyRecognizer()
                controller.releaseMicFromDictation()
                setPhase(DictationPhase.IDLE)
                showPreview("Speech init failed", autoHideMs = 2200L)
            }
        }
    }

    private fun appendSegment(text: String) {
        val cleaned = text.trim()
        if (cleaned.isEmpty()) return
        if (accumulatedSegments.isNotEmpty()) {
            accumulatedSegments.append(" ")
        }
        accumulatedSegments.append(cleaned)
    }

    private fun stopDictationSession(insertResult: Boolean) {
        val controller = (application as? JarvisApplication)?.controller ?: return
        val isBn = controller.prefs.uiLanguage.value != "en"

        sessionActive = false
        val partialSnapshot = latestPartialText
        latestPartialText = ""
        try {
            speechRecognizer?.stopListening()
        } catch (_: Exception) {
        }
        destroyRecognizer()
        controller.releaseMicFromDictation()

        if (partialSnapshot.isNotBlank()) {
            appendSegment(partialSnapshot)
        }
        val rawText = accumulatedSegments.toString().trim()
        accumulatedSegments.clear()

        if (!insertResult || rawText.isEmpty()) {
            setPhase(DictationPhase.IDLE)
            if (insertResult) {
                showPreview(if (isBn) "কোনো কথা পাওয়া যায়নি" else "Nothing heard", autoHideMs = 1800L)
            } else {
                hidePreview()
            }
            return
        }

        setPhase(DictationPhase.POLISHING)
        showPreview(if (isBn) "✨ ঠিক করছি..." else "✨ Polishing...", autoHideMs = null)

        val apiKey = controller.prefs.getApiKey()
        val targetLang = controller.prefs.dictationTargetLang.value
        val customLang = controller.prefs.dictationCustomLang.value
        val smartCorrect = controller.prefs.dictationSmartCorrect.value
        val tone = controller.prefs.dictationTone.value
        val clipboardFallback = controller.prefs.dictationClipboardFallback.value

        serviceScope.launch {
            val result = withContext(Dispatchers.IO) {
                SmartDictationEngine.polishAndTranslateBlocking(
                    apiKey = apiKey,
                    rawTranscript = rawText,
                    targetCode = targetLang,
                    customLanguage = customLang,
                    smartCorrect = smartCorrect,
                    tone = tone,
                    onApiCall = { controller.prefs.recordApiCall() }
                )
            }

            setPhase(DictationPhase.IDLE)
            val finalText = result.text.trim()
            if (finalText.isEmpty()) {
                showPreview(if (isBn) "টেক্সট তৈরি হয়নি" else "Empty result", autoHideMs = 2000L)
                return@launch
            }

            val a11y = JarvisAccessibilityService.instance
            if (a11y != null) {
                val insertStatus = a11y.insertDictatedText(finalText, allowClipboardFallback = clipboardFallback)
                val feedback = when (insertStatus) {
                    JarvisAccessibilityService.DictationInsertResult.INSERTED ->
                        if (isBn) "✓ বসানো হয়েছে" else "✓ Inserted"
                    JarvisAccessibilityService.DictationInsertResult.PASTED_VIA_CLIPBOARD ->
                        if (isBn) "✓ পেস্ট করা হয়েছে" else "✓ Pasted"
                    JarvisAccessibilityService.DictationInsertResult.COPIED_ONLY ->
                        if (isBn) "কপি হয়েছে — ইনপুট বক্সে পেস্ট করুন" else "Copied — paste in input box"
                    JarvisAccessibilityService.DictationInsertResult.BLOCKED_APP ->
                        if (isBn) "সুরক্ষিত/পাসওয়ার্ড বক্সে টাইপ করা হয় না" else "Skipped protected field"
                    JarvisAccessibilityService.DictationInsertResult.NO_FOCUSED_FIELD ->
                        if (isBn) "আগে লেখার বক্সে ট্যাপ করুন" else "Tap a text box first"
                    JarvisAccessibilityService.DictationInsertResult.FAILED ->
                        if (isBn) "টাইপ করা যায়নি" else "Could not insert"
                }
                showPreview(
                    if (result.errorNote == "no_api_key") "$feedback (অফলাইন)" else feedback,
                    autoHideMs = 2400L
                )
            } else if (clipboardFallback) {
                copyToClipboard(finalText)
                showPreview(
                    if (isBn) "কপি হয়েছে (সরাসরি টাইপ করতে Accessibility চালু করুন)" else "Copied (enable Accessibility for auto-type)",
                    autoHideMs = 3000L
                )
            } else {
                Toast.makeText(this@FloatingDictationService, finalText, Toast.LENGTH_SHORT).show()
                hidePreview()
            }
            controller.recordExternalAction("voice_dictation", result.usedAi)
        }
    }

    private fun copyToClipboard(text: String) {
        try {
            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("Jarvis Dictation", text))
        } catch (_: Exception) {
        }
    }

    private fun setPhase(next: DictationPhase) {
        phase = next
        mainHandler.post {
            when (next) {
                DictationPhase.IDLE -> {
                    pillBg?.setColor(Color.parseColor("#EB0D1117"))
                    pillBg?.setStroke(dp(1.5f), Color.parseColor("#FF4CE0A8"))
                    micIcon?.setColorFilter(Color.parseColor("#FF4CE0A8"))
                }
                DictationPhase.LISTENING -> {
                    pillBg?.setColor(Color.parseColor("#F0082B20"))
                    pillBg?.setStroke(dp(2.5f), Color.parseColor("#FF4CE0A8"))
                    micIcon?.setColorFilter(Color.WHITE)
                }
                DictationPhase.POLISHING -> {
                    pillBg?.setColor(Color.parseColor("#F010203A"))
                    pillBg?.setStroke(dp(2.5f), Color.parseColor("#FF60A5FA"))
                    micIcon?.setColorFilter(Color.parseColor("#FF93C5FD"))
                }
            }
        }
    }

    private fun showPreview(message: String, autoHideMs: Long?) {
        mainHandler.post {
            hidePreviewRunnable?.let { mainHandler.removeCallbacks(it) }
            val tv = previewToastView ?: return@post
            tv.text = message
            tv.visibility = View.VISIBLE
            if (autoHideMs != null) {
                val r = Runnable { tv.visibility = View.GONE }
                hidePreviewRunnable = r
                mainHandler.postDelayed(r, autoHideMs)
            }
        }
    }

    private fun hidePreview() {
        mainHandler.post {
            hidePreviewRunnable?.let { mainHandler.removeCallbacks(it) }
            previewToastView?.visibility = View.GONE
        }
    }

    private fun destroyRecognizer() {
        try {
            speechRecognizer?.destroy()
        } catch (_: Exception) {
        }
        speechRecognizer = null
    }

    override fun onDestroy() {
        sessionActive = false
        hidePreviewRunnable?.let { mainHandler.removeCallbacks(it) }
        destroyRecognizer()
        (application as? JarvisApplication)?.controller?.releaseMicFromDictation()
        serviceScope.cancel()
        try {
            pillContainer?.let { windowManager?.removeView(it) }
        } catch (_: Exception) {
        }
        try {
            previewToastView?.let { windowManager?.removeView(it) }
        } catch (_: Exception) {
        }
        pillContainer = null
        previewToastView = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun dp(value: Number): Int = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP,
        value.toFloat(),
        resources.displayMetrics
    ).toInt()

    companion object {
        fun start(context: Context) {
            if (!FloatingOrbService.canDrawOverlays(context)) return
            try {
                context.startService(Intent(context, FloatingDictationService::class.java))
            } catch (_: Exception) {
            }
        }

        fun stop(context: Context) {
            try {
                context.stopService(Intent(context, FloatingDictationService::class.java))
            } catch (_: Exception) {
            }
        }
    }
}
