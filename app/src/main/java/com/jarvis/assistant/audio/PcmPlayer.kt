package com.jarvis.assistant.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.Process
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

/**
 * Low-latency 24 kHz mono 16-bit PCM player with generation counter for instant barge-in interruption.
 */
class PcmPlayer(
    private val onLevel: (Float) -> Unit = {},
    private val onSpeakingChanged: (Boolean) -> Unit = {}
) {
    private data class AudioChunk(val generation: Int, val pcm: ByteArray)

    private val queue = LinkedBlockingQueue<AudioChunk>()
    private val generation = AtomicInteger(0)
    private val running = AtomicBoolean(false)
    private val isSpeaking = AtomicBoolean(false)

    @Volatile
    private var audioTrack: AudioTrack? = null
    @Volatile
    private var workerThread: Thread? = null
    @Volatile
    private var lastAudioAtMs: Long = 0L

    fun start() {
        if (!running.compareAndSet(false, true)) return

        val minBuf = AudioTrack.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(SAMPLE_RATE / 5 * 2)

        val builder = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(SAMPLE_RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setTransferMode(AudioTrack.MODE_STREAM)
            .setBufferSizeInBytes(minBuf * 2)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            builder.setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
        }

        val track = builder.build()
        audioTrack = track
        track.play()

        val thread = Thread({
            Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO)
            while (running.get()) {
                val item = try {
                    queue.poll(120, TimeUnit.MILLISECONDS)
                } catch (_: InterruptedException) {
                    null
                }
                if (item == null) {
                    if (isSpeaking.get() && System.currentTimeMillis() - lastAudioAtMs > 280L) {
                        if (isSpeaking.compareAndSet(true, false)) {
                            onLevel(0f)
                            onSpeakingChanged(false)
                        }
                    }
                    continue
                }
                if (item.generation != generation.get()) continue

                if (isSpeaking.compareAndSet(false, true)) {
                    onSpeakingChanged(true)
                }
                lastAudioAtMs = System.currentTimeMillis()
                val level = MicRecorder.computeNormalizedRms(item.pcm)
                onLevel(level)

                try {
                    track.write(item.pcm, 0, item.pcm.size)
                } catch (_: Exception) {
                    // Ignore write failures during rapid teardown/flush
                }
            }
        }, "jarvis-pcm-player")
        workerThread = thread
        thread.start()
    }

    fun enqueue(pcmBytes: ByteArray) {
        if (!running.get() || pcmBytes.isEmpty()) return
        queue.offer(AudioChunk(generation.get(), pcmBytes))
    }

    fun hasPendingAudio(): Boolean = queue.isNotEmpty() || isSpeaking.get()

    fun currentGeneration(): Int = generation.get()

    fun interrupt() {
        generation.incrementAndGet()
        queue.clear()
        val track = audioTrack
        if (track != null) {
            try {
                track.pause()
                track.flush()
                track.play()
            } catch (_: Exception) {
            }
        }
        if (isSpeaking.compareAndSet(true, false)) {
            onLevel(0f)
            onSpeakingChanged(false)
        }
    }

    fun stop() {
        if (!running.compareAndSet(true, false)) return
        generation.incrementAndGet()
        queue.clear()
        try {
            workerThread?.join(400)
        } catch (_: InterruptedException) {
            Thread.currentThread().interrupt()
        }
        workerThread = null

        val track = audioTrack
        audioTrack = null
        try {
            track?.pause()
            track?.flush()
            track?.stop()
            track?.release()
        } catch (_: Exception) {
        }
        if (isSpeaking.compareAndSet(true, false)) {
            onLevel(0f)
            onSpeakingChanged(false)
        }
    }

    companion object {
        const val SAMPLE_RATE = 24000
    }
}
