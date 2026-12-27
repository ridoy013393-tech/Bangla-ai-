package com.jarvis.assistant.audio

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.NoiseSuppressor
import android.os.Process
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.sqrt

/**
 * Captures 16 kHz, mono, 16-bit PCM on an urgent-audio thread in 20 ms chunks (640 bytes).
 * Prefers VOICE_COMMUNICATION with automatic fallback to MIC, enables AEC/NS when available,
 * and suppresses upstream sending for the initial mute window so start chimes do not echo.
 */
class MicRecorder(
    private val muteInitialMs: Long = 180L,
    private val onChunk: (pcmBytes: ByteArray, level: Float) -> Unit,
    private val onError: (String) -> Unit
) {
    private val running = AtomicBoolean(false)
    @Volatile
    private var workerThread: Thread? = null
    @Volatile
    private var audioRecord: AudioRecord? = null
    @Volatile
    private var aec: AcousticEchoCanceler? = null
    @Volatile
    private var ns: NoiseSuppressor? = null

    fun start(): Boolean {
        if (!running.compareAndSet(false, true)) return true

        val record = openBestAudioRecord()
        if (record == null) {
            running.set(false)
            onError("microphone unavailable")
            return false
        }

        try {
            record.startRecording()
            if (record.recordingState != AudioRecord.RECORDSTATE_RECORDING) {
                record.release()
                running.set(false)
                onError("microphone failed to start")
                return false
            }
        } catch (_: Exception) {
            record.release()
            running.set(false)
            onError("microphone failed to start")
            return false
        }

        audioRecord = record
        enableAudioEffects(record.audioSessionId)

        val startTimeMs = System.currentTimeMillis()
        val thread = Thread({
            Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO)
            val chunk = ByteArray(CHUNK_BYTES)
            while (running.get()) {
                val read = try {
                    record.read(chunk, 0, chunk.size)
                } catch (_: Exception) {
                    -1
                }
                if (read > 0) {
                    val elapsed = System.currentTimeMillis() - startTimeMs
                    if (elapsed >= muteInitialMs) {
                        val copy = if (read == chunk.size) chunk.clone() else chunk.copyOf(read)
                        val level = computeNormalizedRms(copy)
                        onChunk(copy, level)
                    }
                } else if (read < 0 && running.get()) {
                    onError("microphone read error")
                    break
                }
            }
        }, "jarvis-mic-recorder")
        workerThread = thread
        thread.start()
        return true
    }

    fun stop() {
        if (!running.compareAndSet(true, false)) return
        val record = audioRecord
        audioRecord = null
        try {
            record?.stop()
        } catch (_: Exception) {
        }
        try {
            workerThread?.join(400)
        } catch (_: InterruptedException) {
            Thread.currentThread().interrupt()
        }
        workerThread = null

        try {
            aec?.release()
            ns?.release()
        } catch (_: Exception) {
        }
        aec = null
        ns = null

        try {
            record?.release()
        } catch (_: Exception) {
        }
    }

    @SuppressLint("MissingPermission")
    private fun openBestAudioRecord(): AudioRecord? {
        val minBuf = AudioRecord.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        if (minBuf <= 0) return null
        val bufferSize = maxOf(minBuf * 2, CHUNK_BYTES * 8)

        val sources = intArrayOf(
            MediaRecorder.AudioSource.VOICE_COMMUNICATION,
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
                try {
                    candidate?.release()
                } catch (_: Exception) {
                }
            }
        }
        return null
    }

    private fun enableAudioEffects(sessionId: Int) {
        try {
            if (AcousticEchoCanceler.isAvailable()) {
                aec = AcousticEchoCanceler.create(sessionId)?.apply { enabled = true }
            }
        } catch (_: Exception) {
        }
        try {
            if (NoiseSuppressor.isAvailable()) {
                ns = NoiseSuppressor.create(sessionId)?.apply { enabled = true }
            }
        } catch (_: Exception) {
        }
    }

    companion object {
        const val SAMPLE_RATE = 16000
        const val CHUNK_BYTES = 640 // 20 ms at 16 kHz, 16-bit mono

        fun computeNormalizedRms(pcm: ByteArray): Float {
            if (pcm.size < 2) return 0f
            var sumSq = 0.0
            var samples = 0
            var i = 0
            while (i + 1 < pcm.size) {
                val low = pcm[i].toInt() and 0xFF
                val high = pcm[i + 1].toInt()
                val sample = (high shl 8) or low
                val norm = sample / 32768.0
                sumSq += norm * norm
                samples++
                i += 2
            }
            if (samples == 0) return 0f
            val rms = sqrt(sumSq / samples).toFloat()
            return (rms * 4.5f).coerceIn(0f, 1f)
        }
    }
}
