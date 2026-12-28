package com.jarvis.assistant.tools

import android.content.Context
import com.google.gson.JsonObject
import com.jarvis.assistant.data.JarvisLocalStore
import com.jarvis.assistant.data.JarvisPreferences
import com.jarvis.assistant.data.JarvisProStore
import com.jarvis.assistant.data.JarvisVoices
import com.jarvis.assistant.service.JarvisAccessibilityService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withTimeoutOrNull
import java.util.ArrayDeque
import java.util.concurrent.atomic.AtomicBoolean

data class ToolLogEntry(val timestampMs: Long, val tool: String, val ok: Boolean)

/**
 * Routes all Gemini Live tools (screen control, vision screenshot, coordinate gestures,
 * direct system tools, notifications, calendar, notes, memory, reminders, diagnostics,
 * live weather/prayer/search, clipboard, and routines) with safety guards.
 */
class ToolDispatcher(
    context: Context,
    localStore: JarvisLocalStore,
    private val onTaskStatus: (String?) -> Unit,
    private val onVoiceChangeRequested: (String) -> Unit,
    private val onScreenshotCaptured: (ByteArray) -> Unit = {},
    private val onScreenVisionChanged: (Boolean) -> Unit = {},
    private val prefs: JarvisPreferences? = null,
    private val proStore: JarvisProStore = JarvisProStore(context),
    private val tasksChatStore: com.jarvis.assistant.data.JarvisTasksAndChatStore = com.jarvis.assistant.data.JarvisTasksAndChatStore(context)
) {
    private val appContext = context.applicationContext
    private val directTools = DirectTools(context)
    val extraTools = ExtraDeviceTools(context, localStore, directTools, prefs)
    private val systemProTools = SystemProTools(context, localStore, proStore)
    private val liveInfoTools = LiveInfoTools(context)

    private val cancelFlag = AtomicBoolean(false)
    private val recentLog = ArrayDeque<ToolLogEntry>()
    private val _logsFlow = MutableStateFlow<List<ToolLogEntry>>(emptyList())
    val logsFlow: StateFlow<List<ToolLogEntry>> = _logsFlow.asStateFlow()

    private var stepCount = 0
    private var lastActionKey = ""
    private var repeatCount = 0

    fun resetTaskBudget() {
        cancelFlag.set(false)
        stepCount = 0
        lastActionKey = ""
        repeatCount = 0
    }

    fun cancelCurrentTask() {
        cancelFlag.set(true)
        onTaskStatus(null)
    }

    fun getRecentLogs(): List<ToolLogEntry> = synchronized(recentLog) { recentLog.toList() }

    suspend fun dispatch(name: String, args: JsonObject): JsonObject {
        if (cancelFlag.get() && name != "task_done") {
            return DirectTools.err("cancelled", "Task was stopped by the user.")
        }

        val isScreenTool = name in setOf(
            "inspect_screen", "take_screenshot", "tap", "tap_coordinates",
            "swipe_coordinates", "type_text", "scroll", "press_key", "wait"
        )
        if (isScreenTool) {
            stepCount++
            if (stepCount > STEP_BUDGET) {
                onTaskStatus(null)
                return DirectTools.err("step_limit", "Reached $STEP_BUDGET-step limit. Stop and tell the user where you got to.")
            }
            val actionKey = "$name:${args.optString("number")}:${args.optString("direction")}"
            if (actionKey == lastActionKey) {
                repeatCount++
                if (repeatCount >= STUCK_THRESHOLD) {
                    return DirectTools.err("stuck", "Same action repeated 3 times. Try something different or ask the user.")
                }
            } else {
                lastActionKey = actionKey
                repeatCount = 1
            }
            onTaskStatus("working: $name")
        }

        val result = withTimeoutOrNull(TOOL_TIMEOUT_MS) {
            executeInternal(name, args)
        } ?: DirectTools.err("timeout", "Tool timed out after ${TOOL_TIMEOUT_MS / 1000} seconds.")

        val ok = result.get("ok")?.asBoolean == true
        recordLog(name, ok)
        return result
    }

    private fun executeInternal(name: String, args: JsonObject): JsonObject {
        return when (name) {
            "inspect_screen" -> handleInspect()
            "take_screenshot" -> handleScreenshot(args.optBoolean("save_to_gallery", false))
            "set_screen_vision" -> handleSetScreenVision(args.optBoolean("on", true))
            "tap" -> handleTap(args)
            "type_text" -> handleTypeText(args)
            "scroll" -> handleScroll(args)
            "press_key" -> handlePressKey(args)
            "wait" -> handleWait(args)
            "tap_coordinates" -> handleTapCoordinates(args)
            "swipe_coordinates" -> handleSwipeCoordinates(args)
            "open_app" -> handleOpenApp(args.optString("app_name"))
            "open_url" -> directTools.openUrl(args.optString("url"))
            "media_control" -> directTools.mediaControl(args.optString("action"))
            "set_volume" -> directTools.setVolume(
                percent = args.optIntOrNull("percent"),
                direction = args.optString("direction").ifBlank { null }
            )
            "set_flashlight" -> directTools.setFlashlight(args.optBoolean("on", false))
            "set_brightness" -> extraTools.setBrightness(args.optInt("percent", 50))
            "set_dnd" -> extraTools.setDnd(args.optBoolean("on", true))
            "set_ringer_mode" -> extraTools.setRingerMode(args.optString("mode", "normal"))
            "open_system_panel" -> extraTools.openSystemPanel(args.optString("panel", "settings"))
            "set_alarm" -> directTools.setAlarm(
                hour = args.optInt("hour", 7),
                minute = args.optInt("minute", 0),
                label = args.optString("label").ifBlank { null }
            )
            "set_timer" -> directTools.setTimer(
                seconds = args.optInt("seconds", 60),
                label = args.optString("label").ifBlank { null }
            )
            "search_contacts" -> extraTools.searchContacts(args.optString("query"))
            "call_contact" -> directTools.callContact(
                nameOrNumber = args.optString("name"),
                userConfirmed = args.optBoolean("user_confirmed", false)
            )
            "send_sms" -> extraTools.sendSms(
                recipient = args.optString("recipient"),
                message = args.optString("message"),
                userConfirmed = args.optBoolean("user_confirmed", false)
            )
            "draft_whatsapp" -> handleDraftWhatsApp(
                recipient = args.optString("recipient"),
                message = args.optString("message"),
                userConfirmed = args.optBoolean("user_confirmed", false)
            )
            "read_notifications" -> extraTools.readNotifications(
                limit = args.optInt("limit", 8),
                appFilter = args.optString("app_filter").ifBlank { null }
            )
            "reply_notification" -> extraTools.replyNotification(
                id = args.optString("id"),
                message = args.optString("message"),
                userConfirmed = args.optBoolean("user_confirmed", false)
            )
            "read_calendar_events" -> extraTools.readCalendarEvents(args.optInt("limit", 10))
            "create_calendar_event" -> extraTools.createCalendarEvent(
                title = args.optString("title"),
                startMillis = args.optLongOrNull("start_millis"),
                durationMinutes = args.optInt("duration_minutes", 60),
                notes = args.optString("notes").ifBlank { null }
            )
            "save_note" -> extraTools.saveNote(args.optString("text"))
            "list_notes" -> extraTools.listNotes()
            "delete_note" -> extraTools.deleteNote(
                id = args.optString("id"),
                userConfirmed = args.optBoolean("user_confirmed", false)
            )
            "add_todo" -> {
                val t = args.optString("text")
                if (t.isBlank()) DirectTools.err("invalid_args", "Task text is empty.")
                else {
                    val saved = tasksChatStore.addTodo(t)
                    DirectTools.ok("Added task '${saved.text}'.")
                }
            }
            "list_todos" -> {
                val arr = com.google.gson.JsonArray()
                tasksChatStore.todos.value.forEach { t ->
                    arr.add(JsonObject().apply {
                        addProperty("id", t.id)
                        addProperty("text", t.text)
                        addProperty("done", t.done)
                    })
                }
                JsonObject().apply { addProperty("ok", true); add("todos", arr) }
            }
            "toggle_todo" -> {
                val ok = tasksChatStore.toggleTodo(args.optString("target"))
                if (ok) DirectTools.ok("Updated task.") else DirectTools.err("not_found", "Task not found.")
            }
            "delete_todo" -> {
                val ok = tasksChatStore.deleteTodo(args.optString("target"))
                if (ok) DirectTools.ok("Task deleted.") else DirectTools.err("not_found", "Task not found.")
            }
            "add_shopping_item" -> {
                val n = args.optString("name")
                if (n.isBlank()) DirectTools.err("invalid_args", "Item name is empty.")
                else {
                    val saved = tasksChatStore.addShoppingItem(n)
                    DirectTools.ok("Added '${saved.name}' to shopping list.")
                }
            }
            "list_shopping_items" -> {
                val arr = com.google.gson.JsonArray()
                tasksChatStore.shopping.value.forEach { s ->
                    arr.add(JsonObject().apply {
                        addProperty("id", s.id)
                        addProperty("name", s.name)
                        addProperty("bought", s.bought)
                    })
                }
                JsonObject().apply { addProperty("ok", true); add("items", arr) }
            }
            "remove_shopping_item" -> {
                val ok = tasksChatStore.removeShoppingItem(args.optString("target"))
                if (ok) DirectTools.ok("Removed from shopping list.") else DirectTools.err("not_found", "Item not found.")
            }
            "get_morning_briefing" -> handleMorningBriefing()
            "read_clipboard" -> extraTools.readClipboard()
            "copy_to_clipboard" -> extraTools.copyToClipboard(args.optString("text"))
            "keyboard_action" -> handleKeyboardAction(args.optString("action"))
            "screen_action" -> handleScreenAction(args.optString("action"))
            "set_busy_mode" -> extraTools.setBusyMode(
                on = args.optBoolean("on", true),
                customMessage = args.optString("message").ifBlank { null }
            )
            "set_auto_reply" -> extraTools.setAutoReply(
                on = args.optBoolean("on", true),
                template = args.optString("template").ifBlank { null }
            )
            "keep_replying_to" -> handleKeepReplyingTo(
                sender = args.optString("sender"),
                on = args.optBoolean("on", true),
                note = args.optString("note").ifBlank { null }
            )
            "list_active_chats" -> handleListActiveChats()
            "list_routines" -> extraTools.listRoutines()
            "create_routine" -> extraTools.createRoutine(
                name = args.optString("name"),
                rawSteps = args.optString("steps")
            )
            "schedule_auto_handle" -> extraTools.scheduleAutoHandle(
                label = args.optString("label").ifBlank { null },
                startHour = args.optInt("start_hour", 8),
                startMinute = args.optInt("start_minute", 0),
                endHour = args.optInt("end_hour", 13),
                endMinute = args.optInt("end_minute", 0),
                handleCalls = args.optBoolean("handle_calls", true),
                handleMessages = args.optBoolean("handle_messages", true),
                enableDnd = args.optBoolean("enable_dnd", false),
                customMessage = args.optString("message").ifBlank { null }
            )
            "list_schedules" -> extraTools.listSchedules()
            "delete_schedule" -> extraTools.deleteSchedule(args.optString("id"))
            "run_routine" -> extraTools.runRoutine(args.optString("name"))
            "set_wallpaper" -> systemProTools.openWallpaperChooser()
            "get_device_status" -> systemProTools.getDeviceStatusJson()
            "get_app_usage" -> systemProTools.getAppUsageJson(args.optString("app_filter").ifBlank { null })
            "get_recent_calls" -> systemProTools.getRecentCallsJson(
                limit = args.optInt("limit", 8),
                missedOnly = args.optBoolean("missed_only", false)
            )
            "read_recent_sms" -> systemProTools.readRecentSmsJson(
                limit = args.optInt("limit", 8),
                senderFilter = args.optString("sender_filter").ifBlank { null }
            )
            "get_activity_digest" -> systemProTools.getActivityDigestJson(args.optInt("hours", 8))
            "remember_fact" -> {
                val k = args.optString("key")
                val v = args.optString("value")
                if (k.isBlank() || v.isBlank()) DirectTools.err("invalid_args", "Provide key and value.")
                else {
                    val saved = proStore.saveMemory(k, v)
                    DirectTools.ok("Remembered '${saved.key}': ${saved.value}")
                }
            }
            "recall_memory" -> {
                val arr = com.google.gson.JsonArray()
                proStore.memories.value.forEach { m ->
                    arr.add(JsonObject().apply {
                        addProperty("id", m.id)
                        addProperty("key", m.key)
                        addProperty("value", m.value)
                    })
                }
                JsonObject().apply { addProperty("ok", true); add("memories", arr) }
            }
            "forget_fact" -> {
                val ok = proStore.deleteMemory(args.optString("id"))
                if (ok) DirectTools.ok("Memory deleted.") else DirectTools.err("not_found", "Memory not found.")
            }
            "create_reminder" -> {
                val explicit = args.optLongOrNull("timestamp_ms")
                val delayMin = args.optInt("delay_minutes", 30)
                val ts = explicit ?: (System.currentTimeMillis() + delayMin.coerceIn(1, 10_080) * 60_000L)
                systemProTools.createAndScheduleReminder(args.optString("text"), ts)
            }
            "list_reminders" -> {
                val arr = com.google.gson.JsonArray()
                proStore.reminders.value.filterNot { it.fired }.forEach { r ->
                    arr.add(JsonObject().apply {
                        addProperty("id", r.id)
                        addProperty("text", r.text)
                        addProperty("trigger_at_ms", r.triggerAtMs)
                    })
                }
                JsonObject().apply { addProperty("ok", true); add("reminders", arr) }
            }
            "delete_reminder" -> {
                val id = args.optString("id")
                systemProTools.cancelReminderAlarm(id)
                val ok = proStore.deleteReminder(id)
                if (ok) DirectTools.ok("Reminder deleted.") else DirectTools.err("not_found", "Reminder not found.")
            }
            "get_weather" -> liveInfoTools.getWeather(
                cityOverride = args.optString("city").ifBlank { null },
                defaultCity = prefs?.defaultCity?.value ?: "Dhaka"
            )
            "get_prayer_times" -> liveInfoTools.getPrayerTimes(
                cityOverride = args.optString("city").ifBlank { null },
                defaultCity = prefs?.defaultCity?.value ?: "Dhaka"
            )
            "web_search" -> liveInfoTools.webSearch(
                query = args.optString("query"),
                preferBengali = prefs?.uiLanguage?.value != "en"
            )
            "run_security_check" -> {
                val report = com.jarvis.assistant.security.DeviceSecurityScanner.runSecurityCheck(appContext)
                prefs?.setLastSecurityCheckMs(report.checkedAtMs)
                com.jarvis.assistant.security.DeviceSecurityScanner.toSecurityCheckJson(report)
            }
            "get_spy_risk_report" -> {
                val risks = com.jarvis.assistant.security.DeviceSecurityScanner.buildSpyRiskReport(appContext)
                com.jarvis.assistant.security.DeviceSecurityScanner.toSpyRiskJson(risks)
            }
            "audit_sideloaded_apps" -> {
                val apps = com.jarvis.assistant.security.DeviceSecurityScanner.auditInstalledApps(appContext)
                com.jarvis.assistant.security.DeviceSecurityScanner.toAuditJson(apps)
            }
            "check_app_virustotal_hash" -> {
                val pkg = args.optString("package_name").trim()
                val vtKey = prefs?.getVirusTotalApiKey().orEmpty()
                if (pkg.isBlank()) {
                    DirectTools.err("invalid_args", "Package name is required.")
                } else if (vtKey.isBlank()) {
                    DirectTools.err("missing_vt_key", "Ask the user to add their own VirusTotal API key inside the Security screen.")
                } else {
                    val hash = com.jarvis.assistant.security.DeviceSecurityScanner.computeApkSha256(appContext, pkg)
                        ?: return DirectTools.err("hash_failed", "Could not compute SHA-256 hash for $pkg.")
                    val res = com.jarvis.assistant.security.DeviceSecurityScanner.checkHashWithVirusTotal(hash, vtKey)
                    JsonObject().apply {
                        addProperty("ok", res.ok)
                        addProperty("package", pkg)
                        addProperty("sha256", res.sha256)
                        addProperty("malicious", res.malicious)
                        addProperty("suspicious", res.suspicious)
                        addProperty("harmless", res.harmless)
                        addProperty("undetected", res.undetected)
                        addProperty("message", res.message)
                    }
                }
            }
            "uninstall_app" -> {
                val pkg = args.optString("package_name").trim()
                val confirmed = args.optBoolean("user_confirmed", false)
                if (pkg.isBlank()) {
                    DirectTools.err("invalid_args", "Package name is required.")
                } else if (!confirmed) {
                    DirectTools.err("needs_confirmation", "Ask the user clearly if they want to open Android's uninstall dialog for $pkg first.")
                } else {
                    val ok = com.jarvis.assistant.security.DeviceSecurityScanner.openUninstallDialog(appContext, pkg)
                    if (ok) DirectTools.ok("Opened Android's uninstall dialog for $pkg so you can confirm removal.")
                    else DirectTools.err("uninstall_failed", "Could not open uninstall dialog for $pkg.")
                }
            }
            "open_play_protect" -> {
                val ok = com.jarvis.assistant.security.DeviceSecurityScanner.openPlayProtect(appContext)
                if (ok) DirectTools.ok("Opened Google Play Protect for a full scan.")
                else DirectTools.err("unavailable", "Could not open Play Protect on this device.")
            }
            "set_voice" -> handleSetVoice(args.optString("name"))
            "task_done" -> {
                resetTaskBudget()
                onTaskStatus(null)
                DirectTools.ok(args.optString("summary").ifBlank { "done" })
            }
            else -> DirectTools.err("unknown_tool", "Unknown tool: $name")
        }
    }

    private fun handleInspect(): JsonObject {
        val svc = JarvisAccessibilityService.instance
            ?: return DirectTools.err("accessibility_off", "Phone control is off. Ask the user to enable it in settings.")
        val snap = svc.captureSnapshot()
            ?: return DirectTools.err("inspect_failed", "Could not read screen.")
        if (BlockedApps.isPackageBlocked(snap.packageName)) {
            return DirectTools.err("blocked_app", "This app is blocked for safety. Ask the user to do this step.")
        }
        return snapshotJson(svc, snap, screenChanged = true)
    }

    private fun handleScreenshot(saveToGallery: Boolean): JsonObject {
        val svc = JarvisAccessibilityService.instance
            ?: return DirectTools.err("accessibility_off", "Phone control is off. Ask the user to enable Accessibility for Jarvis in Settings.")
        if (saveToGallery) {
            val saved = svc.takeAndSaveSystemScreenshot()
            return if (saved) {
                DirectTools.ok("Screenshot saved to your Screenshots gallery.")
            } else {
                DirectTools.err("screenshot_failed", "Could not save screenshot (blocked app or Android version below 9).")
            }
        }
        val jpeg = svc.captureScreenshotJpeg()
            ?: return DirectTools.err("screenshot_unavailable", "Visual screenshot unavailable or blocked on this sensitive/password screen (requires Android 11+).")
        onScreenshotCaptured(jpeg)
        return DirectTools.ok("Screenshot captured and sent for visual inspection.")
    }

    private fun handleSetScreenVision(on: Boolean): JsonObject {
        val p = prefs ?: return DirectTools.err("unavailable", "Preferences unavailable.")
        if (on && JarvisAccessibilityService.instance == null) {
            return DirectTools.err("accessibility_off", "Enable Jarvis Phone Control (Accessibility) first so I can see the screen.")
        }
        p.setScreenVisionEnabled(on)
        onScreenVisionChanged(on)
        return DirectTools.ok(
            if (on) "Live full-screen vision is now ON. I can see the screen while we talk (banking/password screens are skipped)."
            else "Live full-screen vision is now OFF."
        )
    }

    private fun handleKeepReplyingTo(sender: String, on: Boolean, note: String?): JsonObject {
        val p = prefs ?: return DirectTools.err("unavailable", "Preferences unavailable.")
        val cleaned = sender.trim()
        if (cleaned.isEmpty()) return DirectTools.err("invalid_args", "Tell me which contact name to keep replying to.")
        if (on) {
            p.addKeepReplyingContact(cleaned, note)
            return DirectTools.ok("Continuous smart auto-reply turned ON for '$cleaned'. I will keep replying to their messages contextually (OTPs and banking apps are always skipped).")
        } else {
            p.removeKeepReplyingContact(cleaned)
            return DirectTools.ok("Stopped continuous auto-reply for '$cleaned'.")
        }
    }

    private fun handleListActiveChats(): JsonObject {
        val p = prefs ?: return DirectTools.err("unavailable", "Preferences unavailable.")
        val arr = com.google.gson.JsonArray()
        p.keepReplyingContacts.value.forEach { arr.add(it) }
        return JsonObject().apply {
            addProperty("ok", true)
            add("contacts", arr)
            addProperty("note", p.keepReplyingNote.value)
        }
    }

    private fun handleDraftWhatsApp(recipient: String, message: String, userConfirmed: Boolean): JsonObject {
        if (!userConfirmed) {
            return DirectTools.err("needs_confirmation", "Confirm drafting WhatsApp message to '$recipient' first.")
        }
        val cleaned = recipient.trim()
        val digits = cleaned.filter { it.isDigit() }
        val encodedMsg = android.net.Uri.encode(message.trim())
        return try {
            val intent = if (digits.length >= 8) {
                android.content.Intent(
                    android.content.Intent.ACTION_VIEW,
                    android.net.Uri.parse("https://api.whatsapp.com/send?phone=$digits&text=$encodedMsg")
                ).apply { addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK) }
            } else {
                android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    setPackage("com.whatsapp")
                    putExtra(android.content.Intent.EXTRA_TEXT, message.trim())
                    addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
            appContext.startActivity(intent)
            DirectTools.ok("Opened WhatsApp with your drafted message ready to review and send.")
        } catch (_: Exception) {
            DirectTools.err("whatsapp_unavailable", "Could not open WhatsApp.")
        }
    }

    private fun handleMorningBriefing(): JsonObject {
        val weather = liveInfoTools.getWeather(null, prefs?.defaultCity?.value ?: "Dhaka")
        val events = extraTools.readCalendarEventItems(limit = 5, daysAhead = 1)
        val openTodos = tasksChatStore.todos.value.filterNot { it.done }.take(6).map { it.text }
        val activeReminders = proStore.reminders.value.filterNot { it.fired }.take(5).map { it.text }
        val calls = systemProTools.getRecentCallsJson(limit = 4, missedOnly = true)
        return JsonObject().apply {
            addProperty("ok", true)
            add("weather", weather)
            add("today_events", com.google.gson.JsonArray().apply { events.forEach { add(it.title) } })
            add("open_todos", com.google.gson.JsonArray().apply { openTodos.forEach { add(it) } })
            add("reminders", com.google.gson.JsonArray().apply { activeReminders.forEach { add(it) } })
            add("missed_calls", calls)
        }
    }

    private fun handleOpenApp(appName: String): JsonObject {
        val result = directTools.openApp(appName)
        if (result.get("ok")?.asBoolean != true) return result
        val svc = JarvisAccessibilityService.instance ?: return result
        // Wait briefly for the target app to appear and attach its elements so Jarvis can
        // continue multi-step tasks autonomously without pausing to ask the user.
        Thread.sleep(750L)
        val snap = svc.captureSnapshot() ?: return result
        if (BlockedApps.isPackageBlocked(snap.packageName)) return result
        return result.apply {
            addProperty("app", snap.packageName)
            addProperty("title", snap.title)
            addProperty("elements", snap.formattedText)
        }
    }

    private fun handleTap(args: JsonObject): JsonObject {
        val svc = JarvisAccessibilityService.instance
            ?: return DirectTools.err("accessibility_off", "Phone control is off.")
        val last = svc.getLastSnapshot()
            ?: return DirectTools.err("stale_screen", "Call inspect_screen first.")
        if (BlockedApps.isPackageBlocked(last.packageName)) {
            return DirectTools.err("blocked_app", "This app is blocked for safety.")
        }

        val currentCheck = svc.captureSnapshot()
            ?: return DirectTools.err("stale_screen", "Could not read screen. Call inspect_screen again.")

        val num = args.optInt("number", -1)
        val expectedLabel = args.optString("label")
        val element = if (currentCheck.signature == last.signature) {
            currentCheck.elements.firstOrNull { it.number == num }
        } else {
            // Tolerate minor dynamic changes (clock tick, badge, animation) when exact label matches
            currentCheck.elements.firstOrNull {
                it.number == num && expectedLabel.isNotBlank() && it.label.equals(expectedLabel, ignoreCase = true)
            } ?: currentCheck.elements.firstOrNull {
                expectedLabel.isNotBlank() && it.label.equals(expectedLabel, ignoreCase = true)
            }
        } ?: return DirectTools.err("stale_screen", "Screen changed. Call inspect_screen again.")

        if (expectedLabel.isNotBlank() && !element.label.equals(expectedLabel, ignoreCase = true)) {
            return DirectTools.err("label_mismatch", "Element [$num] label is '${element.label}', not '$expectedLabel'.")
        }

        val confirmed = args.optBoolean("user_confirmed", false)
        if (BlockedApps.requiresConfirmation(element.label) && !confirmed) {
            return DirectTools.err("needs_confirmation", "Ask the user to confirm before tapping '${element.label}'.")
        }

        val longPress = args.optString("mode").equals("long_press", ignoreCase = true)
        val acted = svc.performTap(element.nodeRef, longPress)
        if (!acted) {
            return DirectTools.err("tap_failed", "Could not tap '${element.label}'.")
        }

        val settled = awaitSettle(svc, last.signature)
        return snapshotJson(svc, settled.first, settled.second)
    }

    private fun handleTypeText(args: JsonObject): JsonObject {
        val svc = JarvisAccessibilityService.instance
            ?: return DirectTools.err("accessibility_off", "Phone control is off.")
        val last = svc.getLastSnapshot()
            ?: return DirectTools.err("stale_screen", "Call inspect_screen first.")
        if (BlockedApps.isPackageBlocked(last.packageName)) {
            return DirectTools.err("blocked_app", "This app is blocked for safety.")
        }

        val currentCheck = svc.captureSnapshot()
            ?: return DirectTools.err("stale_screen", "Could not read screen. Call inspect_screen again.")

        val num = args.optInt("number", -1)
        val expectedLabel = args.optString("label")
        val text = args.optString("text")
        val submit = args.optBoolean("submit", false)
        val clearFirst = args.optBoolean("clear_first", false)

        val element = if (currentCheck.signature == last.signature) {
            currentCheck.elements.firstOrNull { it.number == num }
        } else {
            currentCheck.elements.firstOrNull {
                it.isEditable && expectedLabel.isNotBlank() && it.label.equals(expectedLabel, ignoreCase = true)
            } ?: currentCheck.elements.firstOrNull { it.number == num && it.isEditable }
        } ?: return DirectTools.err("stale_screen", "Screen changed. Call inspect_screen again.")

        if (expectedLabel.isNotBlank() && !element.label.equals(expectedLabel, ignoreCase = true)) {
            return DirectTools.err("label_mismatch", "Element [$num] label mismatch.")
        }
        if (BlockedApps.isSensitiveField(element.isPassword, element.label)) {
            return DirectTools.err("blocked_text", "Cannot type passwords, PINs, or CVVs. Ask the user to type it.")
        }
        if (BlockedApps.containsLuhnCardNumber(text)) {
            return DirectTools.err("blocked_text", "Cannot type payment card numbers.")
        }

        val ok = svc.performTypeText(element.nodeRef, text, clearFirst, submit)
        if (!ok) return DirectTools.err("type_failed", "Could not enter text.")

        val settled = awaitSettle(svc, last.signature)
        return snapshotJson(svc, settled.first, settled.second)
    }

    private fun handleScroll(args: JsonObject): JsonObject {
        val svc = JarvisAccessibilityService.instance
            ?: return DirectTools.err("accessibility_off", "Phone control is off.")
        val before = svc.captureSnapshot()
        if (before != null && BlockedApps.isPackageBlocked(before.packageName)) {
            return DirectTools.err("blocked_app", "This app is blocked for safety.")
        }
        val ok = svc.performScroll(args.optString("direction", "down"), args.optString("amount", "normal"))
        if (!ok) return DirectTools.err("scroll_failed", "Could not scroll.")
        val settled = awaitSettle(svc, before?.signature.orEmpty())
        return snapshotJson(svc, settled.first, settled.second)
    }

    private fun handlePressKey(args: JsonObject): JsonObject {
        val svc = JarvisAccessibilityService.instance
            ?: return DirectTools.err("accessibility_off", "Phone control is off.")
        val beforeSig = svc.getLastSnapshot()?.signature.orEmpty()
        val ok = svc.performPressKey(args.optString("key"))
        if (!ok) return DirectTools.err("key_failed", "Could not press key.")
        val settled = awaitSettle(svc, beforeSig)
        return snapshotJson(svc, settled.first, settled.second)
    }

    private fun handleKeyboardAction(action: String): JsonObject {
        val svc = JarvisAccessibilityService.instance
            ?: return DirectTools.err("accessibility_off", "Phone control is off.")
        val ok = svc.performKeyboardAction(action)
        return if (ok) DirectTools.ok("Keyboard action '$action' done.")
        else DirectTools.err("keyboard_failed", "Could not run keyboard action '$action'.")
    }

    private fun handleScreenAction(action: String): JsonObject {
        val svc = JarvisAccessibilityService.instance
            ?: return DirectTools.err("accessibility_off", "Phone control is off.")
        val ok = svc.performScreenAction(action)
        return if (ok) DirectTools.ok("Screen action '$action' done.")
        else DirectTools.err("screen_action_failed", "Could not run screen action '$action'.")
    }

    private fun handleWait(args: JsonObject): JsonObject {
        val svc = JarvisAccessibilityService.instance
            ?: return DirectTools.err("accessibility_off", "Phone control is off.")
        val ms = args.optInt("ms", 500).coerceIn(100, 3000)
        Thread.sleep(ms.toLong())
        val snap = svc.captureSnapshot()
            ?: return DirectTools.err("inspect_failed", "Could not read screen.")
        return snapshotJson(svc, snap, screenChanged = false)
    }

    private fun handleTapCoordinates(args: JsonObject): JsonObject {
        val svc = JarvisAccessibilityService.instance
            ?: return DirectTools.err("accessibility_off", "Phone control is off.")
        val before = svc.captureSnapshot()
        if (before != null && BlockedApps.isPackageBlocked(before.packageName)) {
            return DirectTools.err("blocked_app", "This app is blocked for safety.")
        }
        val x = args.optFloat("x_percent", 50f)
        val y = args.optFloat("y_percent", 50f)
        val longPress = args.optString("mode").equals("long_press", ignoreCase = true)
        val ok = svc.performTapCoordinates(x, y, longPress)
        if (!ok) return DirectTools.err("tap_failed", "Coordinate tap failed.")
        val settled = awaitSettle(svc, before?.signature.orEmpty())
        return snapshotJson(svc, settled.first, settled.second)
    }

    private fun handleSwipeCoordinates(args: JsonObject): JsonObject {
        val svc = JarvisAccessibilityService.instance
            ?: return DirectTools.err("accessibility_off", "Phone control is off.")
        val before = svc.captureSnapshot()
        if (before != null && BlockedApps.isPackageBlocked(before.packageName)) {
            return DirectTools.err("blocked_app", "This app is blocked for safety.")
        }
        val ok = svc.performSwipeCoordinates(
            startXPct = args.optFloat("start_x", 50f),
            startYPct = args.optFloat("start_y", 75f),
            endXPct = args.optFloat("end_x", 50f),
            endYPct = args.optFloat("end_y", 25f),
            durationMs = args.optInt("duration_ms", 280).toLong()
        )
        if (!ok) return DirectTools.err("swipe_failed", "Swipe failed.")
        val settled = awaitSettle(svc, before?.signature.orEmpty())
        return snapshotJson(svc, settled.first, settled.second)
    }

    private fun handleSetVoice(rawName: String): JsonObject {
        val normalized = JarvisVoices.normalize(rawName)
            ?: return DirectTools.err(
                "invalid_voice",
                "Choose one of: ${JarvisVoices.NAMES.joinToString(", ")}"
            )
        onVoiceChangeRequested(normalized)
        return DirectTools.ok("Voice switched to $normalized.")
    }

    private fun awaitSettle(svc: JarvisAccessibilityService, beforeSig: String): Pair<ScreenSnapshot, Boolean> {
        Thread.sleep(300)
        val start = System.currentTimeMillis()
        var current = svc.captureSnapshot() ?: return Pair(
            ScreenSnapshot("", "", "", emptyList(), true, false, false, "(no screen)"),
            false
        )
        var lastSig = current.signature
        var stableSince = System.currentTimeMillis()

        while (System.currentTimeMillis() - start < 1500L) {
            Thread.sleep(100)
            val next = svc.captureSnapshot() ?: break
            if (next.signature != lastSig) {
                lastSig = next.signature
                stableSince = System.currentTimeMillis()
                current = next
            } else if (System.currentTimeMillis() - stableSince >= 250L) {
                current = next
                break
            }
        }
        return Pair(current, current.signature != beforeSig)
    }

    private fun snapshotJson(
        svc: JarvisAccessibilityService,
        snap: ScreenSnapshot,
        screenChanged: Boolean
    ): JsonObject = JsonObject().apply {
        addProperty("ok", true)
        addProperty("screen_changed", screenChanged)
        addProperty("app", snap.packageName)
        addProperty("package", snap.packageName)
        addProperty("title", snap.title)
        addProperty("keyboard_open", svc.isKeyboardOpen())
        addProperty("loading", snap.loading)
        addProperty("elements", snap.formattedText)
    }

    fun recordExternalAction(tool: String, ok: Boolean) = recordLog(tool, ok)

    private fun recordLog(tool: String, ok: Boolean) {
        synchronized(recentLog) {
            if (recentLog.size >= MAX_LOG_ENTRIES) recentLog.removeLast()
            recentLog.addFirst(ToolLogEntry(System.currentTimeMillis(), tool, ok))
            _logsFlow.value = recentLog.toList()
        }
    }

    private fun JsonObject.optString(key: String, default: String = ""): String {
        val el = get(key) ?: return default
        return if (el.isJsonNull) default else el.asString
    }

    private fun JsonObject.optInt(key: String, default: Int): Int {
        val el = get(key) ?: return default
        return if (el.isJsonNull) default else try { el.asInt } catch (_: Exception) { default }
    }

    private fun JsonObject.optIntOrNull(key: String): Int? {
        val el = get(key) ?: return null
        return if (el.isJsonNull) null else try { el.asInt } catch (_: Exception) { null }
    }

    private fun JsonObject.optLongOrNull(key: String): Long? {
        val el = get(key) ?: return null
        return if (el.isJsonNull) null else try { el.asLong } catch (_: Exception) { null }
    }

    private fun JsonObject.optBoolean(key: String, default: Boolean): Boolean {
        val el = get(key) ?: return default
        return if (el.isJsonNull) default else try { el.asBoolean } catch (_: Exception) { default }
    }

    private fun JsonObject.optFloat(key: String, default: Float): Float {
        val el = get(key) ?: return default
        return if (el.isJsonNull) default else try { el.asFloat } catch (_: Exception) { default }
    }

    companion object {
        private const val STEP_BUDGET = 40
        private const val STUCK_THRESHOLD = 3
        private const val TOOL_TIMEOUT_MS = 8000L
        private const val MAX_LOG_ENTRIES = 50
    }
}
