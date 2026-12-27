package com.jarvis.assistant.data

data class JarvisVoice(
    val name: String,
    val isFemale: Boolean
)

object JarvisVoices {
    const val DEFAULT_VOICE = "Kore"

    val ALL: List<JarvisVoice> = listOf(
        JarvisVoice("Aoede", isFemale = true),
        JarvisVoice("Charon", isFemale = false),
        JarvisVoice("Kore", isFemale = true),
        JarvisVoice("Fenrir", isFemale = false),
        JarvisVoice("Puck", isFemale = false),
        JarvisVoice("Leda", isFemale = true),
        JarvisVoice("Orus", isFemale = false),
        JarvisVoice("Zephyr", isFemale = true)
    )

    val NAMES: Set<String> = ALL.map { it.name }.toSet()

    fun normalize(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val match = ALL.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) }
        return match?.name
    }
}
