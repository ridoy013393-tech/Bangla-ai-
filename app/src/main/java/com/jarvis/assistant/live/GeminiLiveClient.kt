package com.jarvis.assistant.live

import android.util.Base64
import com.google.gson.Gson
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.jarvis.assistant.tools.ToolDeclarations
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

interface LiveSocketListener {
    fun onSetupComplete()
    fun onAudioChunk(pcm24k: ByteArray)
    fun onInterrupted()
    fun onTurnComplete()
    fun onToolCall(callId: String, name: String, args: JsonObject)
    fun onGoAway()
    fun onError(message: String, transient: Boolean)
    fun onClosed(code: Int, reason: String)
}

/**
 * Low-latency OkHttp WebSocket client for Gemini Live bidirectional audio & tool calls.
 * Handles both text and binary UTF-8 JSON frames and surfaces auth/setup HTTP & close codes.
 */
class GeminiLiveClient(
    private val httpClient: OkHttpClient = defaultHttpClient()
) {
    private val gson = Gson()
    @Volatile
    private var webSocket: WebSocket? = null
    private val closingByClient = AtomicBoolean(false)

    fun connect(
        apiKey: String,
        voiceName: String,
        systemInstruction: String,
        includeTools: Boolean,
        listener: LiveSocketListener
    ) {
        closingByClient.set(false)
        val url = "${JarvisConstants.LIVE_WS_BASE}?key=${apiKey.trim()}"
        val request = Request.Builder().url(url).build()

        webSocket = httpClient.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(ws: WebSocket, response: Response) {
                val setup = buildSetupPayload(voiceName, systemInstruction, includeTools)
                ws.send(gson.toJson(setup))
            }

            override fun onMessage(ws: WebSocket, text: String) {
                handleJsonMessage(text, listener)
            }

            override fun onMessage(ws: WebSocket, bytes: ByteString) {
                // Gemini Live often sends UTF-8 JSON in binary WebSocket frames
                handleJsonMessage(bytes.utf8(), listener)
            }

            override fun onClosing(ws: WebSocket, code: Int, reason: String) {
                ws.close(code, reason)
                if (!closingByClient.get()) {
                    val detail = when {
                        code == 1007 -> "setup invalid (1007)"
                        code == 1008 -> "auth rejected (1008)"
                        reason.isNotBlank() -> "$code ${reason.take(40)}"
                        else -> "closed ($code)"
                    }
                    if (code != 1000) {
                        listener.onError(detail, transient = code == 1006 || code == 1011 || code == 1013)
                    }
                    listener.onClosed(code, reason)
                }
            }

            override fun onClosed(ws: WebSocket, code: Int, reason: String) {
                if (!closingByClient.get()) {
                    listener.onClosed(code, reason)
                }
            }

            override fun onFailure(ws: WebSocket, t: Throwable, response: Response?) {
                if (closingByClient.get()) return
                val httpCode = response?.code
                val msg = when (httpCode) {
                    401 -> "unauthorized (401)"
                    403 -> "forbidden (403)"
                    404 -> "model unavailable (404)"
                    429 -> "rate limited (429)"
                    null -> t.message?.take(48)?.lowercase() ?: "connection failed"
                    else -> "http $httpCode"
                }
                val transient = httpCode == null || httpCode == 429 || httpCode >= 500
                listener.onError(msg, transient)
            }
        })
    }

    fun sendPcmAudio(pcm16k: ByteArray) {
        val ws = webSocket ?: return
        val encoded = Base64.encodeToString(pcm16k, Base64.NO_WRAP)
        val audioObj = JsonObject().apply {
            addProperty("mimeType", "audio/pcm;rate=16000")
            addProperty("data", encoded)
        }
        val realtimeInput = JsonObject().apply {
            add("audio", audioObj)
        }
        val root = JsonObject().apply {
            add("realtimeInput", realtimeInput)
        }
        ws.send(gson.toJson(root))
    }

    fun sendImageFrame(jpegBytes: ByteArray) {
        val ws = webSocket ?: return
        val encoded = Base64.encodeToString(jpegBytes, Base64.NO_WRAP)
        val videoObj = JsonObject().apply {
            addProperty("mimeType", "image/jpeg")
            addProperty("data", encoded)
        }
        val realtimeInput = JsonObject().apply {
            add("video", videoObj)
        }
        val root = JsonObject().apply {
            add("realtimeInput", realtimeInput)
        }
        ws.send(gson.toJson(root))
    }

    fun sendUserText(text: String, endOfTurn: Boolean = true) {
        val ws = webSocket ?: return
        val part = JsonObject().apply { addProperty("text", text) }
        val turn = JsonObject().apply {
            addProperty("role", "user")
            add("parts", JsonArray().apply { add(part) })
        }
        val clientContent = JsonObject().apply {
            add("turns", JsonArray().apply { add(turn) })
            addProperty("turnComplete", endOfTurn)
        }
        val root = JsonObject().apply { add("clientContent", clientContent) }
        ws.send(gson.toJson(root))
    }

    fun sendToolResponse(callId: String, name: String, responseObj: JsonObject) {
        val ws = webSocket ?: return
        val fnResp = JsonObject().apply {
            addProperty("id", callId)
            addProperty("name", name)
            add("response", responseObj)
        }
        val toolResp = JsonObject().apply {
            add("functionResponses", JsonArray().apply { add(fnResp) })
        }
        val root = JsonObject().apply { add("toolResponse", toolResp) }
        ws.send(gson.toJson(root))
    }

    fun close() {
        closingByClient.set(true)
        try {
            webSocket?.close(1000, "bye")
        } catch (_: Exception) {
        }
        webSocket = null
    }

    private fun handleJsonMessage(raw: String, listener: LiveSocketListener) {
        val root = try {
            gson.fromJson(raw, JsonObject::class.java)
        } catch (_: Exception) {
            return
        } ?: return

        if (root.has("setupComplete")) {
            listener.onSetupComplete()
            return
        }

        if (root.has("goAway")) {
            listener.onGoAway()
            return
        }

        if (root.has("serverContent")) {
            val sc = root.getAsJsonObject("serverContent")
            if (sc.has("interrupted") && sc.get("interrupted").asBoolean) {
                listener.onInterrupted()
            }
            if (sc.has("modelTurn")) {
                val modelTurn = sc.getAsJsonObject("modelTurn")
                val parts = modelTurn.getAsJsonArray("parts")
                if (parts != null) {
                    for (el in parts) {
                        val part = el.asJsonObject
                        if (part.has("inlineData")) {
                            val inline = part.getAsJsonObject("inlineData")
                            val data = inline.get("data")?.asString
                            if (!data.isNullOrEmpty()) {
                                val bytes = Base64.decode(data, Base64.DEFAULT)
                                listener.onAudioChunk(bytes)
                            }
                        }
                    }
                }
            }
            if (sc.has("turnComplete") && sc.get("turnComplete").asBoolean) {
                listener.onTurnComplete()
            }
        }

        if (root.has("toolCall")) {
            val toolCall = root.getAsJsonObject("toolCall")
            val calls = toolCall.getAsJsonArray("functionCalls")
            if (calls != null) {
                for (el in calls) {
                    val c = el.asJsonObject
                    val id = c.get("id")?.asString ?: ""
                    val name = c.get("name")?.asString ?: continue
                    val args = if (c.has("args") && c.get("args").isJsonObject) {
                        c.getAsJsonObject("args")
                    } else {
                        JsonObject()
                    }
                    listener.onToolCall(id, name, args)
                }
            }
        }
    }

    private fun buildSetupPayload(
        voiceName: String,
        systemInstruction: String,
        includeTools: Boolean
    ): JsonObject {
        val prebuilt = JsonObject().apply { addProperty("voiceName", voiceName) }
        val voiceConfig = JsonObject().apply { add("prebuiltVoiceConfig", prebuilt) }
        val speechConfig = JsonObject().apply { add("voiceConfig", voiceConfig) }

        val genConfig = JsonObject().apply {
            add("responseModalities", JsonArray().apply { add("AUDIO") })
            add("speechConfig", speechConfig)
        }

        val aad = JsonObject().apply {
            addProperty("disabled", false)
            addProperty("silenceDurationMs", 600)
        }
        val realtimeInputConfig = JsonObject().apply {
            add("automaticActivityDetection", aad)
        }

        val sysInst = JsonObject().apply {
            add("parts", JsonArray().apply {
                add(JsonObject().apply { addProperty("text", systemInstruction) })
            })
        }

        val setup = JsonObject().apply {
            addProperty("model", JarvisConstants.MODEL_ID)
            add("generationConfig", genConfig)
            add("systemInstruction", sysInst)
            add("realtimeInputConfig", realtimeInputConfig)
            add("inputAudioTranscription", JsonObject())
            if (includeTools) {
                add("tools", ToolDeclarations.buildToolsArray())
            }
        }

        return JsonObject().apply { add("setup", setup) }
    }

    companion object {
        fun defaultHttpClient(): OkHttpClient = OkHttpClient.Builder()
            .readTimeout(0, TimeUnit.MILLISECONDS)
            .connectTimeout(10, TimeUnit.SECONDS)
            .pingInterval(20, TimeUnit.SECONDS)
            .build()

        /**
         * Opens a real Gemini Live WebSocket, waits up to 9s for setupComplete, closes, and returns "ok" or "failed".
         */
        fun testKeyBlocking(apiKey: String, voiceName: String): String {
            if (apiKey.isBlank()) return "failed"
            val latch = CountDownLatch(1)
            val ok = AtomicBoolean(false)
            val client = GeminiLiveClient()
            client.connect(
                apiKey = apiKey,
                voiceName = voiceName,
                systemInstruction = "Respond briefly.",
                includeTools = false,
                listener = object : LiveSocketListener {
                    override fun onSetupComplete() {
                        ok.set(true)
                        latch.countDown()
                    }
                    override fun onAudioChunk(pcm24k: ByteArray) {}
                    override fun onInterrupted() {}
                    override fun onTurnComplete() {}
                    override fun onToolCall(callId: String, name: String, args: JsonObject) {}
                    override fun onGoAway() { latch.countDown() }
                    override fun onError(message: String, transient: Boolean) { latch.countDown() }
                    override fun onClosed(code: Int, reason: String) { latch.countDown() }
                }
            )
            try {
                latch.await(JarvisConstants.KEY_TEST_TIMEOUT_MS, TimeUnit.MILLISECONDS)
            } finally {
                client.close()
            }
            return if (ok.get()) "ok" else "failed"
        }
    }
}
