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
            add(fn("take_screenshot", "Capture a visual screenshot of the current screen on Android 11+ when text labels are not enough (e.g. unlabeled icons, maps, charts). Blocked on sensitive apps."))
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
                    "run_routine",
                    "Run a saved multi-step routine by name (e.g. Sleep Mode, Morning Mode, Work Mode, Busy Focus).",
                    props = mapOf("name" to prop("STRING", "Routine name")),
                    required = listOf("name")
                )
            )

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
