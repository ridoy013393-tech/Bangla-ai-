package com.jarvis.assistant.wake

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import com.google.gson.Gson
import com.google.gson.JsonObject
import com.jarvis.assistant.live.JarvisConstants
import org.vosk.Model
import org.vosk.Recognizer
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Offline Vosk wake word detector constrained strictly to WAKE_PHRASES + [unk].
 * Ignores partial results completely and fires only on finalized exact matches.
 */
class WakeWordEngine(
    private val context: Context,
    private val onWakeDetected: (String) -> Unit
) {
    private val gson = Gson()
    private val running = AtomicBoolean(false)

    @Volatile
    private var model: Model? = null
    @Volatile
    private var recognizer: Recognizer? = null
    @Volatile
    private var audioRecord: AudioRecord? = null
    @Volatile
    private var workerThread: Thread? = null
    @Volatile
    private var sensitivityLevel: String = "normal"
    @Volatile
    private var batterySaverEnabled: Boolean = false

    fun configure(sensitivity: String, batterySaver: Boolean) {
        sensitivityLevel = sensitivity.lowercase()
        batterySaverEnabled = batterySaver
    }

    fun start(): Boolean {
        if (!running.compareAndSet(false, true)) return true

        val loadedModel = model ?: VoskModelLoader.loadModel(context).also { model = it }
        if (loadedModel == null) {
            running.set(false)
            return false
        }

        val grammar = """["hey jarvis","ok jarvis","jarvis","[unk]"]"""
        val rec = try {
            Recognizer(loadedModel, SAMPLE_RATE.toFloat(), grammar)
        } catch (_: Exception) {
            running.set(false)
            return false
        }

        val record = openWakeAudioRecord()
        if (record == null) {
            try { rec.close() } catch (_: Exception) {}
            running.set(false)
            return false
        }

        try {
            record.startRecording()
            if (record.recordingState != AudioRecord.RECORDSTATE_RECORDING) {
                record.release()
                rec.close()
                running.set(false)
                return false
            }
        } catch (_: Exception) {
            try { record.release() } catch (_: Exception) {}
            try { rec.close() } catch (_: Exception) {}
            running.set(false)
            return false
        }

        recognizer = rec
        audioRecord = record

        val thread = Thread({
            val buffer = ByteArray(BUFFER_BYTES)
            while (running.get()) {
                val read = try {
                    record.read(buffer, 0, buffer.size)
                } catch (_: Exception) {
                    -1
                }
                if (read <= 0) continue

                // Skip silent chunks based on sensitivity to reduce CPU/battery and false triggers
                val rms = computeRms16(buffer, read)
                val threshold = when (sensitivityLevel) {
                    "low" -> 620.0
                    "high" -> 160.0
                    else -> 320.0
                }
                if (rms < threshold) {
                    if (batterySaverEnabled) {
                        try { Thread.sleep(45L) } catch (_: InterruptedException) { break }
                    }
                    continue
                }

                val accepted = try {
                    rec.acceptWaveForm(buffer, read)
                } catch (_: Exception) {
                    false
                }
                // Ignore partialResult completely; fire only on finalized exact matches
                if (accepted) {
                    val resultJson = try {
                        rec.result
                    } catch (_: Exception) {
                        null
                    }
                    val text = parseText(resultJson)
                    if (text in JarvisConstants.WAKE_PHRASES) {
                        onWakeDetected(text)
                        break
                    }
                }
            }
        }, "jarvis-wake-word")
        workerThread = thread
        thread.start()
        return true
    }

    /**
     * Synchronously stops & releases AudioRecord and closes Recognizer BEFORE live mic starts.
     */
    fun stopSync() {
        if (!running.compareAndSet(true, false)) return
        val record = audioRecord
        audioRecord = null
        try {
            record?.stop()
        } catch (_: Exception) {
        }
        try {
            workerThread?.join(500)
        } catch (_: InterruptedException) {
            Thread.currentThread().interrupt()
        }
        workerThread = null
        try {
            record?.release()
        } catch (_: Exception) {
        }
        val rec = recognizer
        recognizer = null
        try {
            rec?.close()
        } catch (_: Exception) {
        }
    }

    fun releaseModel() {
        stopSync()
        val m = model
        model = null
        try {
            m?.close()
        } catch (_: Exception) {
        }
    }

    private fun parseText(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        return try {
            val obj = gson.fromJson(raw, JsonObject::class.java)
            obj?.get("text")?.asString?.trim()?.lowercase().orEmpty()
        } catch (_: Exception) {
            ""
        }
    }

    private fun computeRms16(buffer: ByteArray, length: Int): Double {
        var sum = 0.0
        val samples = length / 2
        if (samples == 0) return 0.0
        var i = 0
        while (i + 1 < length) {
            val lo = buffer[i].toInt() and 0xFF
            val hi = buffer[i + 1].toInt()
            val sample = ((hi shl 8) or lo).toShort().toDouble()
            sum += sample * sample
            i += 2
        }
        return kotlin.math.sqrt(sum / samples)
    }

    @SuppressLint("MissingPermission")
    private fun openWakeAudioRecord(): AudioRecord? {
        val minBuf = AudioRecord.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        if (minBuf <= 0) return null
        val bufferSize = maxOf(minBuf * 2, BUFFER_BYTES * 4)
        val sources = intArrayOf(
            MediaRecorder.AudioSource.VOICE_RECOGNITION,
            MediaRecorder.AudioSource.MIC
        )
        for (source in sources) {
            var candidate: AudioRecord? = null
            try {
                candidate = AudioRecord(
                    source,
                    SAMPLE_RATE,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    bufferSize
                )
                if (candidate.state == AudioRecord.STATE_INITIALIZED) {
                    return candidate
                }
                candidate.release()
            } catch (_: Exception) {
                try { candidate?.release() } catch (_: Exception) {}
            }
        }
        return null
    }

    companion object {
        private const val SAMPLE_RATE = 16000
        private const val BUFFER_BYTES = 4096
    }
}
