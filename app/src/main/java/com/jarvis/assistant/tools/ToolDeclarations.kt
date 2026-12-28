package com.jarvis.assistant.tools

import com.google.gson.JsonArray
import com.google.gson.JsonObject

/**
 * All Gemini Live functionDeclarations: screen automation, vision, notifications,
 * direct device controls, calendar, notes, clipboard, routines, voice, and task completion.
 */
object ToolDeclarations {

    fun buildToolsArray(): JsonArray {
        val declarations = JsonArray().apply {
            // Core screen tools
            add(fn("inspect_screen", "Read the current screen elements and foreground app."))
            add(
                fn(
                    "take_screenshot",
                    "Capture the current screen. Set save_to_gallery=true when the user asks to take/save a screenshot to their phone gallery (Android 9+). Otherwise sends the screenshot privately for visual inspection (Android 11+). Blocked on sensitive/password apps.",
                    props = mapOf(
                        "save_to_gallery" to prop("BOOLEAN", "True to capture and save a real screenshot to the phone's Screenshots gallery")
                    )
                )
            )
            add(
                fn(
                    "set_screen_vision",
                    "Turn continuous full-screen live vision on or off so Jarvis can see the entire screen in real time during this call (automatically skips banking/password screens).",
                    props = mapOf(
                        "on" to prop("BOOLEAN", "True to watch the screen live, false to stop watching")
                    ),
                    required = listOf("on")
                )
            )
            add(
                fn(
                    "tap",
                    "Tap an element from the latest inspect_screen list by number and exact label.",
                    props = mapOf(
                        "number" to prop("INTEGER", "Element number from latest screen list"),
                        "label" to prop("STRING", "Exact label of the element"),
                        "mode" to prop("STRING", "tap or long_press (default tap)"),
                        "user_confirmed" to prop("BOOLEAN", "True only after explicit user confirmation for risky actions")
                    ),
                    required = listOf("number", "label")
                )
            )
            add(
                fn(
                    "type_text",
                    "Type text into an editable element from the latest screen list.",
                    props = mapOf(
                        "number" to prop("INTEGER", "Element number from latest screen list"),
                        "label" to prop("STRING", "Exact label of the element"),
                        "text" to prop("STRING", "Text to type"),
                        "submit" to prop("BOOLEAN", "Press enter/search action after typing"),
                        "clear_first" to prop("BOOLEAN", "Clear existing text before typing")
                    ),
                    required = listOf("number", "label", "text")
                )
            )
            add(
                fn(
                    "scroll",
                    "Scroll the current screen.",
                    props = mapOf(
                        "direction" to prop("STRING", "down, up, left, or right"),
                        "amount" to prop("STRING", "small, normal, or large")
                    ),
                    required = listOf("direction")
                )
            )
            add(
                fn(
                    "press_key",
                    "Press a system navigation or keyboard key.",
                    props = mapOf("key" to prop("STRING", "back, home, recents, notifications, enter")),
                    required = listOf("key")
                )
            )
            add(
                fn(
                    "wait",
                    "Wait briefly while a screen finishes loading.",
                    props = mapOf("ms" to prop("INTEGER", "Milliseconds to wait (100..3000)")),
                    required = listOf("ms")
                )
            )
            add(
                fn(
                    "tap_coordinates",
                    "Tap a screen position by percentage (0..100) after calling take_screenshot for unlabeled icons/buttons.",
                    props = mapOf(
                        "x_percent" to prop("NUMBER", "Horizontal position from left (0..100)"),
                        "y_percent" to prop("NUMBER", "Vertical position from top (0..100)"),
                        "mode" to prop("STRING", "tap or long_press (default tap)")
                    ),
                    required = listOf("x_percent", "y_percent")
                )
            )
            add(
                fn(
                    "swipe_coordinates",
                    "Swipe from one screen percentage point to another.",
                    props = mapOf(
                        "start_x" to prop("NUMBER", "Start X percent (0..100)"),
                        "start_y" to prop("NUMBER", "Start Y percent (0..100)"),
                        "end_x" to prop("NUMBER", "End X percent (0..100)"),
                        "end_y" to prop("NUMBER", "End Y percent (0..100)"),
                        "duration_ms" to prop("INTEGER", "Swipe duration ms (default 280)")
                    ),
                    required = listOf("start_x", "start_y", "end_x", "end_y")
                )
            )

            // Direct device tools
            add(
                fn(
                    "open_app",
                    "Launch an installed app by its visible name.",
                    props = mapOf("app_name" to prop("STRING", "App name such as YouTube, Camera, Settings")),
                    required = listOf("app_name")
                )
            )
            add(
                fn(
                    "open_url",
                    "Open an http or https URL in the default browser or matching app.",
                    props = mapOf("url" to prop("STRING", "Full http or https URL")),
                    required = listOf("url")
                )
            )
            add(
                fn(
                    "media_control",
                    "Control active media playback without opening an app.",
                    props = mapOf("action" to prop("STRING", "play, pause, toggle, next, previous, stop")),
                    required = listOf("action")
                )
            )
            add(
                fn(
                    "set_volume",
                    "Adjust media volume by percent (0..100) or direction (up/down/mute).",
                    props = mapOf(
                        "percent" to prop("INTEGER", "Target volume percent 0 to 100"),
                        "direction" to prop("STRING", "up, down, or mute")
                    )
                )
            )
            add(
                fn(
                    "set_flashlight",
                    "Turn the device flashlight on or off.",
                    props = mapOf("on" to prop("BOOLEAN", "True to enable flashlight, false to turn off")),
                    required = listOf("on")
                )
            )
            add(
                fn(
                    "set_brightness",
                    "Set screen brightness percentage (0..100).",
                    props = mapOf("percent" to prop("INTEGER", "Target brightness 0 to 100")),
                    required = listOf("percent")
                )
            )
            add(
                fn(
                    "set_dnd",
                    "Turn Do Not Disturb mode on or off.",
                    props = mapOf("on" to prop("BOOLEAN", "True for DND on, false for off")),
                    required = listOf("on")
                )
            )
            add(
                fn(
                    "set_ringer_mode",
                    "Change phone ringer mode.",
                    props = mapOf("mode" to prop("STRING", "normal, vibrate, or silent")),
                    required = listOf("mode")
                )
            )
            add(
                fn(
                    "open_system_panel",
                    "Open a quick Android settings panel.",
                    props = mapOf("panel" to prop("STRING", "wifi, internet, bluetooth, volume, nfc, display, settings")),
                    required = listOf("panel")
                )
            )
            add(
                fn(
                    "set_alarm",
                    "Create an alarm using the Clock app.",
                    props = mapOf(
                        "hour" to prop("INTEGER", "Hour in 24-hour format (0..23)"),
                        "minute" to prop("INTEGER", "Minute (0..59)"),
                        "label" to prop("STRING", "Optional alarm label")
                    ),
                    required = listOf("hour", "minute")
                )
            )
            add(
                fn(
                    "set_timer",
                    "Start a countdown timer using the Clock app.",
                    props = mapOf(
                        "seconds" to prop("INTEGER", "Duration in seconds"),
                        "label" to prop("STRING", "Optional timer label")
                    ),
                    required = listOf("seconds")
                )
            )
            add(
                fn(
                    "search_contacts",
                    "Search contacts by name to find their phone number.",
                    props = mapOf("query" to prop("STRING", "Name to search")),
                    required = listOf("query")
                )
            )
            add(
                fn(
                    "call_contact",
                    "Call a contact by name or phone number.",
                    props = mapOf(
                        "name" to prop("STRING", "Contact name or phone number"),
                        "user_confirmed" to prop("BOOLEAN", "True after user explicitly confirmed calling")
                    ),
                    required = listOf("name")
                )
            )
            add(
                fn(
                    "send_sms",
                    "Send or draft an SMS message. Always confirm recipient and text first.",
                    props = mapOf(
                        "recipient" to prop("STRING", "Contact name or phone number"),
                        "message" to prop("STRING", "SMS message text"),
                        "user_confirmed" to prop("BOOLEAN", "True only after explicit user confirmation")
                    ),
                    required = listOf("recipient", "message")
                )
            )
            add(
                fn(
                    "draft_whatsapp",
                    "Open WhatsApp with a pre-filled message draft to a contact or phone number. Always confirm recipient and text with the user first.",
                    props = mapOf(
                        "recipient" to prop("STRING", "Contact name or phone number (with country code if available)"),
                        "message" to prop("STRING", "Message text to draft"),
                        "user_confirmed" to prop("BOOLEAN", "True only after explicit user confirmation")
                    ),
                    required = listOf("recipient", "message")
                )
            )

            // Notifications
            add(
                fn(
                    "read_notifications",
                    "Read recent incoming notifications when the user asks.",
                    props = mapOf(
                        "limit" to prop("INTEGER", "Max notifications to return (default 8)"),
                        "app_filter" to prop("STRING", "Optional app name filter like WhatsApp")
                    )
                )
            )
            add(
                fn(
                    "reply_notification",
                    "Reply to a recent notification by id. Always confirm with user first.",
                    props = mapOf(
                        "id" to prop("STRING", "Notification id from read_notifications"),
                        "message" to prop("STRING", "Reply text"),
                        "user_confirmed" to prop("BOOLEAN", "True only after explicit user confirmation")
                    ),
                    required = listOf("id", "message")
                )
            )

            // Calendar
            add(
                fn(
                    "read_calendar_events",
                    "Read upcoming calendar events.",
                    props = mapOf("limit" to prop("INTEGER", "Max events to return (default 10)"))
                )
            )
            add(
                fn(
                    "create_calendar_event",
                    "Create a calendar event.",
                    props = mapOf(
                        "title" to prop("STRING", "Event title"),
                        "start_millis" to prop("INTEGER", "Start timestamp in epoch ms (optional, defaults to +1 hour)"),
                        "duration_minutes" to prop("INTEGER", "Duration in minutes (default 60)"),
                        "notes" to prop("STRING", "Optional description")
                    ),
                    required = listOf("title")
                )
            )

            // Notes, clipboard & routines
            add(
                fn(
                    "save_note",
                    "Save a quick note locally.",
                    props = mapOf("text" to prop("STRING", "Note text")),
                    required = listOf("text")
                )
            )
            add(fn("list_notes", "List saved local notes."))
            add(
                fn(
                    "delete_note",
                    "Delete a saved note by id.",
                    props = mapOf(
                        "id" to prop("STRING", "Note id from list_notes"),
                        "user_confirmed" to prop("BOOLEAN", "True after user confirmation")
                    ),
                    required = listOf("id")
                )
            )
            add(
                fn(
                    "add_todo",
                    "Add a task to the user's to-do list.",
                    props = mapOf("text" to prop("STRING", "Task description")),
                    required = listOf("text")
                )
            )
            add(fn("list_todos", "List tasks on the user's to-do list."))
            add(
                fn(
                    "toggle_todo",
                    "Mark a to-do task done or undone by id or matching text.",
                    props = mapOf("target" to prop("STRING", "Task id or text")),
                    required = listOf("target")
                )
            )
            add(
                fn(
                    "delete_todo",
                    "Delete a to-do task by id or exact text.",
                    props = mapOf("target" to prop("STRING", "Task id or text")),
                    required = listOf("target")
                )
            )
            add(
                fn(
                    "add_shopping_item",
                    "Add an item to the user's shopping list.",
                    props = mapOf("name" to prop("STRING", "Item name")),
                    required = listOf("name")
                )
            )
            add(fn("list_shopping_items", "List items on the shopping list."))
            add(
                fn(
                    "remove_shopping_item",
                    "Remove an item from the shopping list by id or name.",
                    props = mapOf("target" to prop("STRING", "Item id or name")),
                    required = listOf("target")
                )
            )
            add(fn("get_morning_briefing", "Fetch today's morning briefing: live weather, upcoming calendar events, open to-do tasks, active reminders, and missed calls."))
            add(fn("read_clipboard", "Read the current text from the clipboard."))
            add(
                fn(
                    "copy_to_clipboard",
                    "Copy text to the clipboard.",
                    props = mapOf("text" to prop("STRING", "Text to copy")),
                    required = listOf("text")
                )
            )
            add(
                fn(
                    "keyboard_action",
                    "Control the active input field / keyboard.",
                    props = mapOf("action" to prop("STRING", "enter, clear_text, backspace, select_all, copy, paste, cut, hide_keyboard")),
                    required = listOf("action")
                )
            )
            add(
                fn(
                    "screen_action",
                    "Perform a global Android screen control action.",
                    props = mapOf("action" to prop("STRING", "back, home, recents, notifications, quick_settings, power_dialog, split_screen, lock_screen")),
                    required = listOf("action")
                )
            )
            add(
                fn(
                    "set_busy_mode",
                    "Turn Busy Mode on or off so Jarvis handles incoming calls with a busy message.",
                    props = mapOf(
                        "on" to prop("BOOLEAN", "True to enable busy mode, false to disable"),
                        "message" to prop("STRING", "Optional custom busy message")
                    ),
                    required = listOf("on")
                )
            )
            add(
                fn(
                    "set_auto_reply",
                    "Turn automatic replies for WhatsApp/chat notifications on or off.",
                    props = mapOf(
                        "on" to prop("BOOLEAN", "True to enable auto-reply, false to disable"),
                        "template" to prop("STRING", "Optional fallback reply template")
                    ),
                    required = listOf("on")
                )
            )
            add(
                fn(
                    "keep_replying_to",
                    "Start or stop continuous contextual AI auto-replies for a specific contact (e.g. 'keep replying to Rahul' / 'রাহুলকে রিপ্লাই দিতে থাকো'). Works across WhatsApp, Messenger, imo, Telegram, SMS even if global auto-reply is off.",
                    props = mapOf(
                        "sender" to prop("STRING", "Contact/sender name to keep replying to"),
                        "on" to prop("BOOLEAN", "True to start continuous replying, false to stop"),
                        "note" to prop("STRING", "Optional persona or topic instruction (e.g. 'be polite, tell them I am traveling')")
                    ),
                    required = listOf("sender", "on")
                )
            )
            add(fn("list_active_chats", "List contacts that currently have continuous auto-reply turned on."))
            add(fn("list_routines", "List saved voice routines."))
            add(
                fn(
                    "create_routine",
                    "Create a new multi-step voice routine.",
                    props = mapOf(
                        "name" to prop("STRING", "Routine name"),
                        "steps" to prop("STRING", "Comma-separated steps: busy_on, busy_off, auto_reply_on, auto_reply_off, dnd_on, dnd_off, silent, vibrate, ring, mute, unmute, vol_30, bright_50, flash_on, flash_off, media_pause, lock")
                    ),
                    required = listOf("name", "steps")
                )
            )
            add(
                fn(
                    "schedule_auto_handle",
                    "Schedule Jarvis to automatically handle incoming calls and SMS/WhatsApp/Messenger/imo messages between a start and end time (24h format, e.g. 8:00 to 13:00).",
                    props = mapOf(
                        "label" to prop("STRING", "Short name like Morning Busy or Office"),
                        "start_hour" to prop("INTEGER", "Start hour in 24h format (0..23)"),
                        "start_minute" to prop("INTEGER", "Start minute (0..59, default 0)"),
                        "end_hour" to prop("INTEGER", "End hour in 24h format (0..23)"),
                        "end_minute" to prop("INTEGER", "End minute (0..59, default 0)"),
                        "handle_calls" to prop("BOOLEAN", "Handle incoming calls during this window (default true)"),
                        "handle_messages" to prop("BOOLEAN", "Auto-reply to chat/SMS notifications during this window (default true)"),
                        "enable_dnd" to prop("BOOLEAN", "Optional DND flag (default false)"),
                        "message" to prop("STRING", "Optional custom busy/reply message")
                    ),
                    required = listOf("start_hour", "end_hour")
                )
            )
            add(fn("list_schedules", "List all saved auto-handling time schedules."))
            add(
                fn(
                    "delete_schedule",
                    "Delete a saved auto-handling schedule by id.",
                    props = mapOf("id" to prop("STRING", "Schedule id from list_schedules")),
                    required = listOf("id")
                )
            )
            add(
                fn(
                    "run_routine",
                    "Run a saved multi-step routine by name (e.g. Sleep Mode, Morning Mode, Work Mode, Busy Focus).",
                    props = mapOf("name" to prop("STRING", "Routine name")),
                    required = listOf("name")
                )
            )

            // Pro system, diagnostics, logs, wallpaper & digest
            add(fn("set_wallpaper", "Open wallpaper chooser or guide user to pick a photo from Jarvis Home Wallpaper button."))
            add(fn("get_device_status", "Get real battery %, charging, temperature, RAM, free storage, network, ringer, and DND state."))
            add(
                fn(
                    "get_app_usage",
                    "Get today's screen time per app (e.g. TikTok, YouTube, WhatsApp).",
                    props = mapOf("app_filter" to prop("STRING", "Optional app name filter"))
                )
            )
            add(
                fn(
                    "get_recent_calls",
                    "Read recent phone call log entries.",
                    props = mapOf(
                        "limit" to prop("INTEGER", "Max calls to return (default 8)"),
                        "missed_only" to prop("BOOLEAN", "True to show only missed calls")
                    )
                )
            )
            add(
                fn(
                    "read_recent_sms",
                    "Read recent non-sensitive SMS inbox messages (OTPs are skipped automatically).",
                    props = mapOf(
                        "limit" to prop("INTEGER", "Max messages (default 8)"),
                        "sender_filter" to prop("STRING", "Optional sender filter")
                    )
                )
            )
            add(
                fn(
                    "get_activity_digest",
                    "Get summary of calls and messages handled automatically in the last N hours.",
                    props = mapOf("hours" to prop("INTEGER", "Lookback window in hours (default 8)"))
                )
            )

            // Long-term personal memory
            add(
                fn(
                    "remember_fact",
                    "Remember a durable personal preference, contact relation, habit, or fact across sessions.",
                    props = mapOf(
                        "key" to prop("STRING", "Short topic like 'home_city', 'office_hours', 'mom_name'"),
                        "value" to prop("STRING", "Fact to remember")
                    ),
                    required = listOf("key", "value")
                )
            )
            add(fn("recall_memory", "List all remembered personal facts."))
            add(
                fn(
                    "forget_fact",
                    "Delete a remembered fact by id or key.",
                    props = mapOf("id" to prop("STRING", "Memory id or key")),
                    required = listOf("id")
                )
            )

            // Exact voice reminders
            add(
                fn(
                    "create_reminder",
                    "Schedule an exact alarm reminder that notifies and speaks aloud.",
                    props = mapOf(
                        "text" to prop("STRING", "What to remind the user about"),
                        "delay_minutes" to prop("INTEGER", "Minutes from now (e.g. 30)"),
                        "timestamp_ms" to prop("INTEGER", "Optional exact epoch ms timestamp")
                    ),
                    required = listOf("text")
                )
            )
            add(fn("list_reminders", "List saved reminders."))
            add(
                fn(
                    "delete_reminder",
                    "Delete a saved reminder by id.",
                    props = mapOf("id" to prop("STRING", "Reminder id")),
                    required = listOf("id")
                )
            )

            // Free live internet tools
            add(
                fn(
                    "get_weather",
                    "Get live current weather and today's forecast for the user's location or a named city.",
                    props = mapOf("city" to prop("STRING", "Optional city name like Dhaka, Chittagong, Kolkata"))
                )
            )
            add(
                fn(
                    "get_prayer_times",
                    "Get today's Islamic prayer times (Fajr, Dhuhr, Asr, Maghrib, Isha, Sunrise).",
                    props = mapOf("city" to prop("STRING", "Optional city name"))
                )
            )
            add(
                fn(
                    "web_search",
                    "Search live public answers (DuckDuckGo / Wikipedia) without opening a browser.",
                    props = mapOf("query" to prop("STRING", "Search query")),
                    required = listOf("query")
                )
            )

            // Security & audit tools
            add(fn("run_security_check", "Check phone security posture: screen lock, security patch date, USB debugging, developer options, and basic root signs."))
            add(fn("get_spy_risk_report", "List apps with accessibility, device admin, or notification access and explain why each access can be risky."))
            add(fn("audit_sideloaded_apps", "Flag sideloaded apps that request SMS, mic, camera, or overlay permissions. Always refer to them as 'risky', never 'virus'."))
            add(
                fn(
                    "check_app_virustotal_hash",
                    "Check an app's APK SHA-256 hash against VirusTotal using the user's own API key. Sends only the hash, never the APK file.",
                    props = mapOf("package_name" to prop("STRING", "Android package name to check")),
                    required = listOf("package_name")
                )
            )
            add(
                fn(
                    "uninstall_app",
                    "Open Android's uninstall confirmation dialog for a risky app ONLY after the user explicitly agrees.",
                    props = mapOf(
                        "package_name" to prop("STRING", "Android package name to uninstall"),
                        "user_confirmed" to prop("BOOLEAN", "True only after explicit user agreement")
                    ),
                    required = listOf("package_name")
                )
            )
            add(fn("open_play_protect", "Open Google Play Protect so the user can run a full scan."))

            // Meta tools
            add(
                fn(
                    "set_voice",
                    "Switch Jarvis voice (Aoede, Charon, Kore, Fenrir, Puck, Leda, Orus, Zephyr).",
                    props = mapOf("name" to prop("STRING", "Target voice name")),
                    required = listOf("name")
                )
            )
            add(
                fn(
                    "task_done",
                    "Call once when a phone task has been verified complete.",
                    props = mapOf("summary" to prop("STRING", "One short sentence summarizing what was done")),
                    required = listOf("summary")
                )
            )
        }

        val toolObj = JsonObject().apply {
            add("functionDeclarations", declarations)
        }
        return JsonArray().apply { add(toolObj) }
    }

    private fun fn(
        name: String,
        description: String,
        props: Map<String, JsonObject> = emptyMap(),
        required: List<String> = emptyList()
    ): JsonObject {
        return JsonObject().apply {
            addProperty("name", name)
            addProperty("description", description)
            if (props.isNotEmpty()) {
                val params = JsonObject().apply {
                    addProperty("type", "OBJECT")
                    val propertiesObj = JsonObject()
                    for ((k, v) in props) propertiesObj.add(k, v)
                    add("properties", propertiesObj)
                    if (required.isNotEmpty()) {
                        val req = JsonArray()
                        required.forEach { req.add(it) }
                        add("required", req)
                    }
                }
                add("parameters", params)
            }
        }
    }

    private fun prop(type: String, description: String): JsonObject = JsonObject().apply {
        addProperty("type", type)
        addProperty("description", description)
    }
}
