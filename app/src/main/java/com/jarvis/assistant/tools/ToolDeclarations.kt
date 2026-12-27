package com.jarvis.assistant.tools

import com.google.gson.JsonArray
import com.google.gson.JsonObject

/**
 * Exact 16 functionDeclarations sent in the Gemini Live setup payload.
 */
object ToolDeclarations {

    fun buildToolsArray(): JsonArray {
        val declarations = JsonArray().apply {
            add(fn("inspect_screen", "Read the current screen elements and foreground app."))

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
                    props = mapOf(
                        "key" to prop("STRING", "back, home, recents, notifications, enter")
                    ),
                    required = listOf("key")
                )
            )

            add(
                fn(
                    "wait",
                    "Wait briefly while a screen finishes loading.",
                    props = mapOf(
                        "ms" to prop("INTEGER", "Milliseconds to wait (100..3000)")
                    ),
                    required = listOf("ms")
                )
            )

            add(
                fn(
                    "open_app",
                    "Launch an installed app by its visible name.",
                    props = mapOf(
                        "app_name" to prop("STRING", "App name such as YouTube, Camera, Settings")
                    ),
                    required = listOf("app_name")
                )
            )

            add(
                fn(
                    "open_url",
                    "Open an http or https URL in the default browser or matching app.",
                    props = mapOf(
                        "url" to prop("STRING", "Full http or https URL")
                    ),
                    required = listOf("url")
                )
            )

            add(
                fn(
                    "media_control",
                    "Control active media playback without opening an app.",
                    props = mapOf(
                        "action" to prop("STRING", "play, pause, toggle, next, previous, stop")
                    ),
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
                    props = mapOf(
                        "on" to prop("BOOLEAN", "True to enable flashlight, false to turn off")
                    ),
                    required = listOf("on")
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
                    "set_voice",
                    "Switch Jarvis voice (Aoede, Charon, Kore, Fenrir, Puck, Leda, Orus, Zephyr).",
                    props = mapOf(
                        "name" to prop("STRING", "Target voice name")
                    ),
                    required = listOf("name")
                )
            )

            add(
                fn(
                    "task_done",
                    "Call once when a phone task has been verified complete.",
                    props = mapOf(
                        "summary" to prop("STRING", "One short sentence summarizing what was done")
                    ),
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
