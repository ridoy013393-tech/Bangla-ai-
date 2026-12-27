package com.jarvis.assistant.live

object JarvisConstants {
    const val MODEL_ID = "models/gemini-3.1-flash-live-preview"
    const val LIVE_WS_BASE =
        "wss://generativelanguage.googleapis.com/ws/google.ai.generativelanguage.v1beta.GenerativeService.BidiGenerateContent"

    val WAKE_PHRASES: Set<String> = setOf("hey jarvis", "ok jarvis", "jarvis")

    const val SILENCE_TIMEOUT_MS = 10_000L
    const val MIC_MUTE_AFTER_CHIME_MS = 180L
    const val KEY_TEST_TIMEOUT_MS = 9_000L
    const val MAX_RECONNECT_RETRIES = 2
}
