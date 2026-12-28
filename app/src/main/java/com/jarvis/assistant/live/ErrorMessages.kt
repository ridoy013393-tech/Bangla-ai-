package com.jarvis.assistant.live

/**
 * Translates raw WebSocket/HTTP/system errors into clear, human-readable bilingual messages.
 */
object ErrorMessages {
    fun friendly(raw: String, isBn: Boolean): String {
        val lower = raw.lowercase()
        return when {
            "401" in lower || "1008" in lower || "unauthorized" in lower || "auth rejected" in lower ->
                if (isBn) "API কী সঠিক নয় — সেটিংসে গিয়ে কী চেক করুন" else "Invalid API key — check it in Settings"
            "403" in lower || "forbidden" in lower ->
                if (isBn) "API কী-তে পারমিশন নেই বা ব্লক করা আছে" else "API key access denied (403)"
            "429" in lower || "rate limit" in lower || "quota" in lower ->
                if (isBn) "আজকের ফ্রি সীমা শেষ — কিছুক্ষণ পর চেষ্টা করুন" else "Rate limit / quota reached — try again soon"
            "404" in lower || "model unavailable" in lower ->
                if (isBn) "মডেল পাওয়া যাচ্ছে না — অ্যাপ আপডেট চেক করুন" else "Model unavailable (404) — check for updates"
            "1007" in lower || "setup invalid" in lower ->
                if (isBn) "সংযোগ সেটআপে সমস্যা হয়েছে — আবার চেষ্টা করুন" else "Connection setup error — please retry"
            "unknownhost" in lower || "timeout" in lower || "connection failed" in lower || "unable to resolve" in lower ->
                if (isBn) "ইন্টারনেট সংযোগ নেই — অফলাইন কমান্ড ব্যবহার করুন" else "No internet — offline commands still work"
            else -> raw
        }
    }
}
